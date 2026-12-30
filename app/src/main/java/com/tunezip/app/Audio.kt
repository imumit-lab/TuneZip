package com.tunezip.app

import android.media.*
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteOrder
import kotlin.math.*

data class AudioInfo(val durationUs: Long, val bitrate: Int, val lossy: Boolean, val risky: Boolean)

// Akışlı yeniden örnekleme (pencereli sinc) ve kanal karıştırma
private class Resampler(val inRate: Int, val outRate: Int, val channels: Int) {
    private val cutoff = min(1.0, outRate.toDouble() / inRate) * 0.95
    private val half = ceil(16 / cutoff).toInt()
    private var buf = FloatArray(half * channels)
    private var pos = half.toDouble()
    // Süzgeç değerleri bir kez hesaplanır, sonra tablodan okunur
    private val table = FloatArray(half * 512 + 1) { i ->
        val x = i / 512.0
        val s = if (i == 0) 1.0 else sin(PI * cutoff * x) / (PI * cutoff * x)
        (s * cutoff * (0.5 + 0.5 * cos(PI * x / half))).toFloat()
    }

    fun process(input: FloatArray, last: Boolean): FloatArray {
        if (inRate == outRate) return input
        buf += input
        if (last) buf += FloatArray(half * channels)
        val frames = buf.size / channels
        val step = inRate.toDouble() / outRate
        var out = FloatArray(((frames / step).toInt() + 2) * channels)
        var n = 0
        while (pos + half < frames) {
            val center = pos.toInt()
            for (c in 0 until channels) {
                var sum = 0f
                for (i in center - half + 1..center + half) {
                    val x = abs(i - pos)
                    if (x >= half) continue
                    sum += buf[i * channels + c] * table[(x * 512 + 0.5).toInt()]
                }
                out[n++] = sum
            }
            pos += step
        }
        val drop = (pos.toInt() - half).coerceIn(0, frames)
        buf = buf.copyOfRange(drop * channels, buf.size)
        pos -= drop
        return out.copyOf(n)
    }
}

private fun MediaFormat.int(key: String, fallback: Int) = if (containsKey(key)) getInteger(key) else fallback

// format: AAC, Opus, FLAC. rate = 0 ise kaynak hızı korunur
fun transcode(source: File, out: File, format: String, kbps: Int, rate: Int, channels: Int, cap: Boolean): AudioInfo {
    val extractor = MediaExtractor()
    var decoder: MediaCodec? = null
    var encoder: MediaCodec? = null
    var muxer: MediaMuxer? = null
    var raw: RandomAccessFile? = null
    try {
        extractor.setDataSource(source.path)
        val track = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/")
        } ?: error("Ses izi bulunamadı")
        extractor.selectTrack(track)
        val input = extractor.getTrackFormat(track)
        val mime = input.getString(MediaFormat.KEY_MIME)!!
        val duration = if (input.containsKey(MediaFormat.KEY_DURATION)) input.getLong(MediaFormat.KEY_DURATION) else 0L
        val lossy = mime !in listOf("audio/raw", "audio/flac", "audio/alac")
        val sourceKbps = input.int(MediaFormat.KEY_BIT_RATE,
            if (duration > 0) (source.length() * 8_000_000 / duration).toInt() else 0) / 1000
        val target = if (cap && lossy && sourceKbps >= 32) min(kbps, sourceKbps) else kbps
        val hiRes = input.int("bits-per-sample", 16) > 16

        val dec = MediaCodec.createDecoderByType(mime).also { decoder = it }
        dec.configure(input, null, null, 0)
        dec.start()

        var inRate = input.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var inChannels = input.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var float = false
        var outRate = 0
        var resampler: Resampler? = null
        var muxTrack = -1
        var written = 0L
        var encoderDone = false
        val info = MediaCodec.BufferInfo()
        val encInfo = MediaCodec.BufferInfo()

        fun drain(wait: Long) {
            val enc = encoder ?: return
            while (!encoderDone) {
                val i = enc.dequeueOutputBuffer(encInfo, wait)
                if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    muxer?.let { muxTrack = it.addTrack(enc.outputFormat); it.start() }
                } else if (i >= 0) {
                    val b = enc.getOutputBuffer(i)!!
                    if (encInfo.size > 0) {
                        b.position(encInfo.offset); b.limit(encInfo.offset + encInfo.size)
                        val file = raw
                        if (file != null) {
                            val bytes = ByteArray(encInfo.size); b.get(bytes); file.write(bytes)
                        } else if (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                            muxer!!.writeSampleData(muxTrack, b, encInfo)
                        }
                    }
                    enc.releaseOutputBuffer(i, false)
                    if (encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) encoderDone = true
                } else if (i == MediaCodec.INFO_TRY_AGAIN_LATER) return
            }
        }

        fun open() {
            outRate = if (rate == 0) inRate else rate
            if (format == "Opus") outRate = 48000
            if (format == "AAC") outRate = min(outRate, 48000)
            val type = when (format) { "AAC" -> "audio/mp4a-latm"; "Opus" -> "audio/opus"; else -> "audio/flac" }
            val f = MediaFormat.createAudioFormat(type, outRate, channels)
            f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 65536)
            if (format == "FLAC") f.setInteger(MediaFormat.KEY_FLAC_COMPRESSION_LEVEL, 5)
            else f.setInteger(MediaFormat.KEY_BIT_RATE, target * 1000)
            if (format == "AAC") f.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            val enc = MediaCodec.createEncoderByType(type).also { encoder = it }
            enc.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            enc.start()
            when (format) {
                "AAC" -> muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                "Opus" -> muxer = MediaMuxer(out.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG)
                else -> raw = RandomAccessFile(out, "rw")
            }
            resampler = Resampler(inRate, outRate, channels)
        }

        fun feed(samples: FloatArray, end: Boolean) {
            val enc = encoder!!
            var at = 0
            var last = false
            while (!last) {
                val i = enc.dequeueInputBuffer(10_000)
                if (i >= 0) {
                    val b = enc.getInputBuffer(i)!!.order(ByteOrder.nativeOrder())
                    b.clear()
                    val count = min(samples.size - at, b.capacity() / 2 / channels * channels)
                    for (k in at until at + count) b.putShort((samples[k] * 32768f).roundToInt().coerceIn(-32768, 32767).toShort())
                    val time = written * 1_000_000 / outRate
                    written += count / channels
                    at += count
                    val done = at >= samples.size
                    enc.queueInputBuffer(i, 0, count * 2, time, if (done && end) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                    last = done
                }
                drain(0)
            }
        }

        // Kaynak kanalları hedefe indirger (çok kanallıda ilk iki kanal kullanılır)
        fun mix(a: FloatArray): FloatArray {
            if (inChannels == channels) return a
            val frames = a.size / inChannels
            return FloatArray(frames * channels) { k ->
                val base = k / channels * inChannels
                if (channels == 1) (a[base] + a[base + min(1, inChannels - 1)]) / 2
                else a[base + min(k % channels, inChannels - 1)]
            }
        }

        var inputDone = false
        var outputDone = false
        while (!outputDone) {
            if (!inputDone) {
                val i = dec.dequeueInputBuffer(10_000)
                if (i >= 0) {
                    val size = extractor.readSampleData(dec.getInputBuffer(i)!!, 0)
                    if (size < 0) {
                        dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        dec.queueInputBuffer(i, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val i = dec.dequeueOutputBuffer(info, 10_000)
            if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                val f = dec.outputFormat
                inRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                inChannels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                float = f.int(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT) == AudioFormat.ENCODING_PCM_FLOAT
            } else if (i >= 0) {
                val b = dec.getOutputBuffer(i)!!.order(ByteOrder.nativeOrder())
                b.position(info.offset); b.limit(info.offset + info.size)
                val samples = if (float) b.asFloatBuffer().let { s -> FloatArray(s.remaining()) { s.get() } }
                else b.asShortBuffer().let { s -> FloatArray(s.remaining()) { s.get() / 32768f } }
                val end = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                dec.releaseOutputBuffer(i, false)
                if (encoder == null) open()
                val ready = resampler!!.process(mix(samples), end)
                if (ready.isNotEmpty() || end) feed(ready, end)
                outputDone = end
            }
        }
        var tries = 0
        while (!encoderDone && tries++ < 1000) drain(10_000)
        check(encoderDone && written > 0) { "Kodlama tamamlanamadı" }
        // Yarım kalan dosyayı başarılı sayma
        check(duration == 0L || written * 1_000_000 / outRate >= duration - 1_000_000) { "Çıktı eksik kaldı" }

        // FLAC başlığına toplam örnek sayısını yaz (süre doğru görünsün)
        raw?.let {
            it.seek(21)
            val first = it.read() and 0xF0
            it.seek(21)
            it.write(first or (written shr 32).toInt())
            it.writeInt(written.toInt())
        }
        muxer?.stop()
        return AudioInfo(duration, target, lossy, hiRes || inChannels > 2)
    } finally {
        runCatching { decoder?.release() }
        runCatching { encoder?.release() }
        runCatching { muxer?.release() }
        runCatching { raw?.close() }
        extractor.release()
    }
}
