package com.tunezip.app

import android.content.Context
import android.os.ParcelFileDescriptor
import com.kyant.taglib.Picture
import com.kyant.taglib.TagLib
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.Normalizer

fun appPrefs(context: Context) = context.getSharedPreferences("xlmusic", Context.MODE_PRIVATE)

private val variantWords = Regex("cover|slowed|reverb|sped ?up|speed ?up|nightcore|remix|acoustic|akustik|instrumental|live", RegexOption.IGNORE_CASE)
private val bracket = Regex("[(\\[]([^)\\]]*)[)\\]]")

private data class Parsed(val query: String, val variant: String)

private fun parseName(fileName: String): Parsed {
    var name = fileName.substringBeforeLast('.').replace('_', ' ')
    name = name.replace(Regex("\\((?:MP3|M4A|OPUS) ?\\d+ ?K\\)", RegexOption.IGNORE_CASE), "")
    val variants = bracket.findAll(name).map { it.groupValues[1].trim() }.filter { variantWords.containsMatchIn(it) }.toMutableList()
    var query = bracket.replace(name, " ")
    Regex("\\b(slowed|sped up|speed up|nightcore)\\b.*$", RegexOption.IGNORE_CASE).find(query)?.let {
        variants += it.value.trim(); query = query.removeRange(it.range)
    }
    query = query.replace(Regex("^\\d{1,2}[ .-]+"), "").replace(Regex("\\s+"), " ").trim()
    return Parsed(query, variants.joinToString(", "))
}

private fun words(text: String) = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}"), "").replace('ı', 'i').split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.toSet()

private fun tagsOf(file: File) = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    .use { TagLib.getMetadata(it.dup().detachFd(), true) }

// iTunes'da dosya adına göre arar; yalnızca eksik etiketleri ve kapağı ekler. Eşleşme adını döndürür.
fun enrich(target: File, fileName: String, seconds: Double): String? {
    val parsed = parseName(fileName)
    val query = words(parsed.query)
    if (query.isEmpty()) return null
    fun get(url: String) = (URL(url).openConnection() as HttpURLConnection).run {
        connectTimeout = 10000; readTimeout = 10000
        try { inputStream.use { it.readBytes() } } finally { disconnect() }
    }
    val json = JSONObject(String(get("https://itunes.apple.com/search?media=music&entity=song&limit=15&country=TR&term=" +
        URLEncoder.encode(parsed.query, "UTF-8"))))
    val results = json.getJSONArray("results")
    var best: JSONObject? = null
    var bestScore = 0.0
    for (i in 0 until results.length()) {
        val r = results.getJSONObject(i)
        val title = words(bracket.replace(r.optString("trackName"), " "))
        val all = title + words(r.optString("artistName"))
        if (title.isEmpty()) continue
        val titleHit = title.count { it in query }.toDouble() / title.size
        val recall = query.count { it in all }.toDouble() / query.size
        if (titleHit < 0.6 || recall < 0.6) continue
        val close = seconds > 0 && kotlin.math.abs(r.optLong("trackTimeMillis") / 1000.0 - seconds) < 5
        val score = titleHit + recall * 2 + if (close) 0.5 else 0.0
        if (score > bestScore) { bestScore = score; best = r }
    }
    val hit = best ?: return null

    val current = tagsOf(target)
    val tags = HashMap<String, Array<String>>(current?.propertyMap ?: emptyMap())
    fun put(key: String, value: String) { if (value.isNotBlank() && tags[key].isNullOrEmpty()) tags[key] = arrayOf(value) }
    val title = hit.optString("trackName")
    put("TITLE", if (parsed.variant.isNotEmpty() && !variantWords.containsMatchIn(title)) "$title (${parsed.variant})" else title)
    // Cover kayıtlarında şarkıcı ve albüm orijinalden farklıdır
    if (!parsed.variant.contains("cover", true)) {
        put("ARTIST", hit.optString("artistName"))
        put("ALBUM", hit.optString("collectionName"))
    }
    put("GENRE", hit.optString("primaryGenreName"))
    put("DATE", hit.optString("releaseDate").take(4))
    ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_WRITE).use { TagLib.savePropertyMap(it.dup().detachFd(), tags) }
    if (current?.pictures.isNullOrEmpty()) runCatching {
        val art = get(hit.getString("artworkUrl100").replace("100x100", "600x600"))
        ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_WRITE).use {
            TagLib.savePictures(it.dup().detachFd(), arrayOf(Picture(art, "", "Front Cover", "image/jpeg")))
        }
    }
    return hit.optString("artistName") + " - " + title
}

// Ayardaki düzene göre yeni dosya adı; kapalıysa asıl ad
fun outputName(context: Context, tagged: File, fileName: String): String {
    val original = fileName.substringBeforeLast('.')
    val mode = appPrefs(context).getString("rename", "off")
    if (mode == "off") return original
    val parsed = parseName(fileName)
    val tags = runCatching { tagsOf(tagged)?.propertyMap }.getOrNull()
    val parts = parsed.query.split(" - ", limit = 2)
    var title = tags?.get("TITLE")?.firstOrNull() ?: parts.last()
    val artist = tags?.get("ARTIST")?.firstOrNull() ?: parts.takeIf { it.size > 1 }?.first().orEmpty()
    if (parsed.variant.isNotEmpty() && !variantWords.containsMatchIn(title)) title += " (${parsed.variant})"
    val name = when {
        artist.isEmpty() || mode == "title" -> title
        mode == "artistTitle" -> "$artist - $title"
        else -> "$title - $artist"
    }
    return name.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().take(120).ifEmpty { original }
}
