package com.tunezip.app

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.asImageBitmap
import com.kyant.taglib.TagLib
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import android.content.Context
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import android.content.Intent
import android.os.Environment
import android.provider.Settings
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import android.graphics.Bitmap
import android.graphics.Canvas
import java.io.ByteArrayOutputStream
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.media.MediaScannerConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Look.load(this)
        // Fotoğraflardaki konum bilgisini sıfırlanmadan okuyabilmek için
        if (Build.VERSION.SDK_INT >= 29 &&
            checkSelfPermission("android.permission.ACCESS_MEDIA_LOCATION") != 0
        ) {
            val read = if (Build.VERSION.SDK_INT >= 33) "android.permission.READ_MEDIA_IMAGES"
            else "android.permission.READ_EXTERNAL_STORAGE"
            requestPermissions(arrayOf(read, "android.permission.ACCESS_MEDIA_LOCATION"), 1)
        }
        setContent {
            val light = Look.theme.value == "Açık"
            // Durum çubuğu simgeleri telefonun değil uygulamanın temasına uysun
            LaunchedEffect(light) {
                val clear = android.graphics.Color.TRANSPARENT
                val bar = if (light) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear)
                enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
            }
            MaterialTheme(colorScheme = Look.scheme()) {
                Surface(Modifier.fillMaxSize()) { XLDroidApp() }
            }
        }
    }
}

data class Palette(val name: String, val main: Color, val dim: Color, val pale: Color)

// Arayüz dili: seçilen metni verir
private fun tr(turkish: String, english: String) = if (Look.isTurkish()) turkish else english

// Tema, renk ve dil seçimi; uygulama kapansa da hatırlanır
object Look {
    val themes = listOf("Siyah", "Gri", "Açık")
    val palettes = listOf(
        Palette("Apple Müzik Pembesi", Color(0xFFFA2D48), Color(0xFF5C1724), Color(0xFFFFD9DE)),
        Palette("İndigo", Color(0xFF6366F1), Color(0xFF2E2F66), Color(0xFFE0E1FF)),
        Palette("Yeşil", Color(0xFF15803D), Color(0xFF14462A), Color(0xFFD5F5DF)),
        Palette("Turkuaz", Color(0xFF0F766E), Color(0xFF12433F), Color(0xFFCFF3EE)),
        Palette("Turuncu", Color(0xFFC2410C), Color(0xFF5A2A12), Color(0xFFFFE2D1)),
        Palette("Pembe", Color(0xFFBE185D), Color(0xFF5A1735), Color(0xFFFFDAE8))
    )
    val theme = mutableStateOf("Siyah")
    val palette = mutableIntStateOf(0)
    val language = mutableStateOf("auto")

    fun isTurkish() = language.value == "tr" ||
            (language.value == "auto" && java.util.Locale.getDefault().language == "tr")

    private fun prefs(context: Context) = context.getSharedPreferences("look", Context.MODE_PRIVATE)

    fun load(context: Context) {
        theme.value = prefs(context).getString("theme", "Siyah") ?: "Siyah"
        palette.intValue = prefs(context).getInt("palette", 0).coerceIn(0, palettes.lastIndex)
        language.value = prefs(context).getString("language", "auto") ?: "auto"
    }

    fun save(context: Context) {
        prefs(context).edit().putString("theme", theme.value).putInt("palette", palette.intValue)
            .putString("language", language.value).apply()
    }

    fun scheme(): ColorScheme {
        val p = palettes[palette.intValue]
        if (theme.value == "Açık") return lightColorScheme(
            primary = p.main, onPrimary = Color.White,
            primaryContainer = p.pale, onPrimaryContainer = Color(0xFF18181B),
            secondaryContainer = p.pale, onSecondaryContainer = Color(0xFF18181B),
            background = Color.White, surface = Color.White,
            surfaceContainer = Color(0xFFF1F1F4), surfaceContainerHigh = Color(0xFFEBEBEF),
            surfaceContainerHighest = Color(0xFFE4E4E9),
            onBackground = Color(0xFF18181B), onSurface = Color(0xFF18181B)
        )
        val gray = theme.value == "Gri"
        val base = if (gray) Color(0xFF141418) else Color.Black
        return darkColorScheme(
            primary = p.main, onPrimary = Color.White,
            primaryContainer = p.dim, onPrimaryContainer = Color.White,
            secondaryContainer = p.dim, onSecondaryContainer = Color.White,
            background = base, surface = base,
            surfaceContainer = if (gray) Color(0xFF222229) else Color(0xFF17171C),
            surfaceContainerHigh = Color(0xFF26262E), surfaceContainerHighest = Color(0xFF32323B),
            onBackground = Color(0xFFF4F4F5), onSurface = Color(0xFFF4F4F5)
        )
    }
}

// Ekran dönse ya da uygulama arka plana geçse de durum korunur
object Runner {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val files = mutableStateListOf<Picked>()
    val log = mutableStateListOf<String>()
    val done = mutableStateListOf<Uri>()
    val message = mutableStateOf("")
    val folder = mutableStateOf<Uri?>(null)
    val nextToSource = mutableStateOf(false)
    val running = mutableStateOf(false)
    val progress = mutableFloatStateOf(0f)
    @Volatile var cancel = false
}

class ConvertService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "xldroid:convert")
            .apply { acquire(6 * 60 * 60 * 1000L) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("convert", tr("Dönüştürme", "Conversion"), NotificationManager.IMPORTANCE_LOW)
        )
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(1, notification)
        }
        if (!Runner.running.value) stopSelf()
        return START_NOT_STICKY
    }

    private fun buildNotification(): Notification {
        val percent = (Runner.progress.floatValue * 100).toInt()
        return Notification.Builder(this, "convert")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("TuneZip • " + tr("%$percent", "$percent%"))
            .setContentText(Runner.message.value)
            .setProgress(100, percent, false)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .build()
    }

    // Aynı numarayla yeniden göndermek var olan bildirimi günceller
    fun refresh() {
        getSystemService(NotificationManager::class.java).notify(1, buildNotification())
    }

    override fun onDestroy() {
        wakeLock?.takeIf { it.isHeld }?.release()
        instance = null
        super.onDestroy()
    }

    companion object {
        var instance: ConvertService? = null
    }
}

data class Picked(val uri: Uri, val name: String, val size: Long)

private fun tabNames() = listOf(
    tr("Girdi", "Input"), tr("Format", "Format"), tr("Dönüştür", "Convert")
)
private val icons = listOf(
    "M9 18V5l8-2v7M9 18a3 3 0 1 1-6 0a3 3 0 1 1 6 0M18 14v7M14.5 17.5h7",
    "M4 10v4M8 6v12M12 3v18M16 7v10M20 10v4",
    "M4 10a8 8 0 0 1 14-4l2 2M20 4v4h-4M20 14a8 8 0 0 1-14 4l-2-2M4 20v-4h4"
).map { path ->
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(addPathNodes(path), stroke = SolidColor(Color.White), strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round)
        .build()
}

private data class SimpleGoal(
    val key: String, val format: String, val bitrate: Float,
    val sample: String, val channels: String, val detail: String
)

private data class CleanerItem(val path: String, val size: Long, val keep: Boolean, val uri: Uri, val group: String)

// Eksik bilgilerin listesi; dosya okunamazsa null
private fun missingTags(context: Context, uri: Uri): List<String>? = runCatching {
    val r = android.media.MediaMetadataRetriever()
    try {
        r.setDataSource(context, uri)
        fun empty(key: Int) = r.extractMetadata(key).isNullOrBlank()
        buildList {
            if (empty(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE)) add(tr("ad", "title"))
            if (empty(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST)) add(tr("sanatçı", "artist"))
            if (empty(android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM)) add(tr("albüm", "album"))
            if (r.embeddedPicture == null) add(tr("kapak", "artwork"))
        }
    } finally { r.release() }
}.getOrNull()

private fun loadCover(context: Context, uri: Uri): androidx.compose.ui.graphics.ImageBitmap? = runCatching {
    val r = android.media.MediaMetadataRetriever()
    try {
        r.setDataSource(context, uri)
        r.embeddedPicture?.let { bytes ->
            val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            options.inSampleSize = maxOf(1, minOf(options.outWidth, options.outHeight) / 192)
            options.inJustDecodeBounds = false
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
        }
    } finally { r.release() }
}.getOrNull()

private val rowCache = HashMap<String, Pair<androidx.compose.ui.graphics.ImageBitmap?, List<String>?>>()

private fun durationSeconds(context: Context, uri: Uri): Double = runCatching {
    val r = android.media.MediaMetadataRetriever()
    try {
        r.setDataSource(context, uri)
        (r.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toDouble() ?: 0.0) / 1000
    } finally { r.release() }
}.getOrDefault(0.0)

// Gerçek süreye göre tahmin; süre okunamayan dosya aynı boyutta sayılır
private fun estimateOutputMb(files: List<Picked>, seconds: Map<Uri, Double>, format: String, bitrate: Float, qualityCap: Boolean): Double {
    return files.sumOf { f ->
        val length = seconds[f.uri] ?: 0.0
        val ext = f.name.substringAfterLast('.', "").lowercase()
        val sourceKbps = if (length > 0) f.size * 8 / length / 1000 else 0.0
        val bytes = when {
            length <= 0 -> f.size.toDouble()
            format == "FLAC" -> if (ext == "flac") f.size.toDouble() else if (ext == "wav") f.size * 0.62 else length * 1411000 / 8 * 0.62
            else -> {
                val lossy = ext != "wav" && ext != "flac"
                val target = if (qualityCap && lossy) minOf(bitrate.toDouble(), sourceKbps) else bitrate.toDouble()
                length * target * 1000 / 8
            }
        }
        bytes / 1048576.0
    }
}

@Composable
private fun InfoBox(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp), content = content
    )
}

@Composable
fun XLDroidApp() {
    var tab by remember { mutableIntStateOf(0) }
    val files = Runner.files
    var simple by remember { mutableStateOf(false) }
    var simpleGoal by remember { mutableIntStateOf(1) }
    var format by remember { mutableStateOf("AAC") }
    var quality by remember { mutableFloatStateOf(256f) }
    var sample by remember { mutableStateOf("44.1 kHz") }
    var channels by remember { mutableStateOf("Stereo") }
    var lossless by remember { mutableStateOf(false) }
    var keepExif by remember { mutableStateOf(true) }
    var delete by remember { mutableStateOf(false) }
    var qualityCap by remember { mutableStateOf(true) }
    var outputOptions by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf("Kaynak adı") }
    var conflict by remember { mutableStateOf("(1) ekle") }
    var message by Runner.message
    var folder by Runner.folder
    var nextToSource by Runner.nextToSource
    var running by Runner.running
    var progress by Runner.progress
    val log = Runner.log
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val coverResults = remember { mutableStateMapOf<String, Boolean>() }
    val appliedMetadata = remember { mutableStateMapOf<String, Boolean>() }
    var metadataWorking by remember { mutableStateOf(false) }
    var proposalOpen by remember { mutableStateOf(false) }
    var attachMetadata by remember { mutableStateOf(false) }
    var metadataNote by remember { mutableStateOf(tr("Kapak ve etiketleri bulmak için düğmeyi kullan.", "Use the button to find artwork and tags.")) }
    var gainSummary by remember { mutableStateOf("") }

    val goals = listOf(
        SimpleGoal("small", "Opus", 64f, "48 kHz", "Stereo", tr("En küçük dosyaları hedefler; kalite kaybı hissedilebilir.", "Targets the smallest files; quality loss may be noticeable.")),
        SimpleGoal("balanced", "Opus", 128f, "48 kHz", "Stereo", tr("Küçük dosya ve iyi müzik kalitesi için önerilen seçim.", "Recommended balance of file size and music quality.")),
        SimpleGoal("quality", "AAC", 256f, "44.1 kHz", "Stereo", tr("Daha yüksek kalite ve geniş cihaz uyumluluğu.", "Higher quality and broad device compatibility.")),
        SimpleGoal("lossless", "FLAC", 256f, "44.1 kHz", "Stereo", tr("Ses kalitesinden ödün vermez; dosyalar daha büyük kalır.", "Preserves audio quality; files remain larger."))
    )
    fun applyGoal(index: Int) {
        val g = goals[index]
        simpleGoal = index; format = g.format; quality = g.bitrate
        sample = g.sample; channels = g.channels
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch("android.permission.POST_NOTIFICATIONS")
    }
    var compact by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    val scrollWatcher = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -4f) compact = true else if (available.y > 4f) compact = false
                return Offset.Zero
            }
        }
    }
    var askCount by remember { mutableIntStateOf(0) }
    var dontAsk by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val fresh = uris.distinct().filter { u -> files.none { it.uri == u } }
        fresh.forEach { uri ->
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) files.add(Picked(uri,
                    c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)),
                    c.getLong(c.getColumnIndexOrThrow(OpenableColumns.SIZE))))
            }
        }
        // Arama kapalıysa ve hem albümü hem kapağı eksik şarkı geldiyse sor
        val prefs = appPrefs(context)
        if (!prefs.getBoolean("online", false) && prefs.getBoolean("askOnline", true)) scope.launch {
            askCount = withContext(Dispatchers.IO) {
                fresh.count { u ->
                    val m = missingTags(context, u)
                    m != null && tr("albüm", "album") in m && tr("kapak", "artwork") in m
                }
            }
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> if (uri != null) folder = uri }

    fun start() {
        val target = folder
        if (files.isEmpty()) { message = tr("Önce müzik ekle", "Add music first"); return }
        if (target == null && !nextToSource) { message = tr("Önce kayıt klasörü seç", "Choose a save folder first"); return }
        val list = files.toList()
        val mode = format
        val q = quality.toInt()
        val hz = if (lossless) 0 else (sample.substringBefore(' ').toFloat() * 1000).toInt()
        val count = if (channels == "Mono") 1 else 2
        val cap = qualityCap
        val suffix = naming == "Kalite eki"
        val unique = conflict == "Benzersiz ad"
        Runner.done.clear()
        if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
            message = tr("Dosya tarihlerini korumak için izni açıp tekrar başlat", "Allow the permission to keep file dates, then start again")
            context.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + context.packageName)))
            return
        }
        val beside = nextToSource
        val remove = delete
        running = true; progress = 0f; log.clear(); gainSummary = ""
        Runner.cancel = false
        val app = context.applicationContext
        app.startForegroundService(Intent(app, ConvertService::class.java))
        Runner.scope.launch {
            var ok = 0
            val done = mutableListOf<Pair<Picked, Result>>()
            list.forEachIndexed { i, f ->
                if (Runner.cancel) return@forEachIndexed
                message = "${i + 1}/${list.size}: ${f.name}"
                ConvertService.instance?.refresh()
                val line = withContext(Dispatchers.IO) {
                    try {
                        val result = convert(app, f, target, beside, mode, q, hz, count, cap, suffix, unique)
                        done.add(f to result); ok++; Runner.done.add(f.uri)
                        "✓ ${f.name}: %.2f → %.2f MB".format(f.size / 1048576.0, result.size / 1048576.0) + result.note
                    } catch (t: Throwable) { "✕ ${f.name}: ${t.message ?: t.javaClass.simpleName}" }
                }
                log.add(line); progress = (i + 1f) / list.size
                ConvertService.instance?.refresh()
            }
            val cancelled = Runner.cancel
            if (cancelled) {
                val removed = withContext(Dispatchers.IO) { done.count { (_, r) -> deleteOutput(app, r.target) } }
                log.clear()
                message = tr("İptal edildi: $removed/${done.size} çıktı silindi, orijinaller duruyor", "Cancelled: $removed/${done.size} outputs deleted, originals kept")
            } else {
                var summary = tr("Bitti: $ok/${list.size} başarılı", "Done: $ok/${list.size} succeeded")
                if (done.isNotEmpty()) {
                    val before = done.sumOf { it.first.size } / 1048576.0
                    val after = done.sumOf { it.second.size } / 1048576.0
                    gainSummary = "%.1f MB → %.1f MB • %.1f MB kazanım".format(before, after, (before - after).coerceAtLeast(0.0))
                }
                if (remove) {
                    val deleted = withContext(Dispatchers.IO) {
                        done.filter { (f, r) -> r.safeToDelete && runCatching { DocumentsContract.deleteDocument(app.contentResolver, f.uri) }.getOrDefault(false) }.map { it.first }
                    }
                    files.removeAll(deleted)
                    summary += tr(" • ${deleted.size} orijinal silindi, ${done.size - deleted.size} korundu", " • ${deleted.size} originals deleted, ${done.size - deleted.size} kept")
                }
                message = summary
            }
            running = false
            ConvertService.instance?.stopSelf()
        }
    }

    if (askCount > 0) {
        fun answer(enable: Boolean) {
            appPrefs(context).edit().apply {
                if (enable) putBoolean("online", true)
                if (dontAsk) putBoolean("askOnline", false)
            }.apply()
            askCount = 0
        }
        AlertDialog(
            onDismissRequest = { askCount = 0 },
            title = { Text(tr("Eksik bilgiler var", "Missing info")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("$askCount şarkıda albüm ve kapak eksik. İnternetten etiket ve kapak bulma açılsın mı?",
                        "Tracks missing both album and artwork: $askCount. Turn on online tag and artwork search?"))
                    Text(tr("Arama dönüştürme sırasında yapılır; dosya adı Apple iTunes'a gönderilir. Açık kaldığı sürece tüm şarkılar için geçerlidir.",
                        "Search runs during conversion; the file name is sent to Apple iTunes. While on, it applies to all tracks."), fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth().clickable { dontAsk = !dontAsk }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(dontAsk, { dontAsk = it })
                        Text(tr("Bir daha sorma", "Don't ask again"))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { answer(true) }) { Text(tr("Aç", "Turn on")) } },
            dismissButton = { TextButton(onClick = { answer(false) }) { Text(tr("Şimdi değil", "Not now")) } }
        )
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("TuneZip", Modifier.weight(1f), fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                IconButton(onClick = { settings = true }) { Text("⚙", fontSize = 26.sp) }
            }
            Text(tr("${files.size} parça • %.1f MB", "${files.size} tracks • %.1f MB").format(files.sumOf { it.size } / 1048576.0), fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
            AnimatedContent(tab, Modifier.weight(1f).nestedScroll(scrollWatcher), transitionSpec = {
                val d = if (targetState > initialState) 1 else -1
                (slideInHorizontally { d * it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -d * it / 3 } + fadeOut())
            }, label = "page") { page ->
                // Liste yalnızca ekranda görünen satırları çizer
                if (page == 0) androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { BigButton(tr("+  Müzik Ekle", "+  Add Music")) { picker.launch(arrayOf("audio/*")) } }
                    if (files.isNotEmpty()) item { TextButton(onClick = { files.clear(); coverResults.clear(); appliedMetadata.clear() }) { Text(tr("Temizle", "Clear")) } }
                    items(files.size, key = { files[it].uri.toString() }) { index ->
                        val f = files[index]
                        val enter = remember { androidx.compose.animation.core.Animatable(0f) }
                        LaunchedEffect(Unit) {
                            enter.animateTo(1f, androidx.compose.animation.core.tween(280, delayMillis = if (index < 10) index * 35 else 0))
                        }
                        Box(Modifier.animateItem().graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * 48.dp.toPx() }) {
                            // Dosyanın kendi içindeki kapak (null = okunuyor veya yok)
                            val cacheKey = f.uri.toString() + Look.isTurkish()
                            val info by produceState(rowCache[cacheKey], cacheKey) {
                                if (value == null) value = withContext(Dispatchers.IO) {
                                    loadCover(context, f.uri) to missingTags(context, f.uri)
                                }.also { rowCache[cacheKey] = it }
                            }
                            val cover = info?.first
                            val missing = info?.second
                            val fade = remember { androidx.compose.animation.core.Animatable(0f) }
                            LaunchedEffect(cover) { if (cover != null) fade.animateTo(1f, androidx.compose.animation.core.tween(350)) }
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer).padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (cover == null) Text("♫", fontWeight = FontWeight.Bold)
                                    else androidx.compose.foundation.Image(
                                        cover, null, Modifier.size(56.dp).graphicsLayer { alpha = fade.value },
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                    )
                                }
                                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                    Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    missing?.let { m ->
                                        Text(
                                            if (m.isEmpty()) tr("✓ Etiket ve kapak tam", "✓ Tags and artwork complete")
                                            else tr("Eksik: ", "Missing: ") + m.joinToString(", "),
                                            fontSize = 11.sp,
                                            color = if (m.isEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                androidx.compose.animation.AnimatedVisibility(f.uri in Runner.done, enter = androidx.compose.animation.scaleIn() + fadeIn()) {
                                    Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = { files.remove(f); coverResults.remove(f.uri.toString()) }) { Text("✕") }
                            }
                        }
                    }
                } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (page) {
                        1 -> {
                            Toggle(tr("Basit mod", "Simple mode"), simple) { on -> simple = on; if (on) applyGoal(1) }
                            AnimatedContent(simple, label = "mode") { easy ->
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (easy) {
                                        Text(tr("İstediğin sonucu seç", "Choose your desired result"), fontSize = 12.sp)
                                        val labels = listOf(tr("En küçük", "Smallest"), tr("Önerilen", "Recommended"), tr("Kaliteli", "Quality"), tr("Kayıpsız", "Lossless"))
                                        Chips(labels, labels[simpleGoal]) { label -> applyGoal(labels.indexOf(label)) }
                                        InfoBox {
                                            Text("Otomatik seçilen: $format" + if (format != "FLAC") " · ${quality.toInt()} kbps" else " · Kayıpsız", fontWeight = FontWeight.Bold)
                                            Text(goals[simpleGoal].detail, fontSize = 12.sp)
                                        }
                                    } else {
                                        Text(tr("Çıktı formatı", "Output format"), fontSize = 12.sp)
                                        Chips(if (Build.VERSION.SDK_INT >= 29) listOf("AAC", "Opus", "FLAC") else listOf("AAC", "FLAC"), format) { format = it }
                                        // FLAC'ta bit hızı kapanırken açıklaması açılır
                                        Column {
                                            val grow = expandVertically(spring(dampingRatio = 0.7f, stiffness = 400f)) + fadeIn()
                                            val shrink = shrinkVertically(spring(stiffness = 400f)) + fadeOut()
                                            AnimatedVisibility(visible = format != "FLAC", enter = grow, exit = shrink) {
                                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Text(tr("Bit hızı (kbps)", "Bitrate (kbps)"), fontSize = 12.sp)
                                                    if (appPrefs(context).getBoolean("slider", true)) BitrateSlider(quality.toInt()) { quality = it.toFloat() }
                                                    else {
                                                        Chips(listOf("32", "48", "64", "96", "128"), quality.toInt().toString()) { quality = it.toFloat() }
                                                        Chips(listOf("160", "192", "256", "320"), quality.toInt().toString()) { quality = it.toFloat() }
                                                    }
                                                }
                                            }
                                            AnimatedVisibility(visible = format == "FLAC", enter = grow, exit = shrink) {
                                                Text(tr("FLAC kayıpsız sıkıştırma kullanır.", "FLAC uses lossless compression."), fontSize = 12.sp)
                                            }
                                        }
                                        AnimatedVisibility(
                                            visible = !lossless,
                                            enter = expandVertically(spring(dampingRatio = 0.7f, stiffness = 400f)) + fadeIn(),
                                            exit = shrinkVertically(spring(stiffness = 400f)) + fadeOut()
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Text(tr("Örnekleme hızı", "Sample rate"), fontSize = 12.sp)
                                                Chips(listOf("44.1 kHz", "48 kHz", "96 kHz"), sample) { sample = it }
                                            }
                                        }
                                        Text(tr("Kanal", "Channels"), fontSize = 12.sp)
                                        Chips(listOf("Mono", "Stereo"), channels) { channels = it }
                                        Toggle(tr("Kaynak örnekleme hızını koru", "Keep source sample rate"), lossless) { lossless = it }
                                    }
                                }
                            }
                            val inputMb = files.sumOf { it.size } / 1048576.0
                            val list = files.toList()
                            val seconds by produceState(emptyMap<Uri, Double>(), list) {
                                value = withContext(Dispatchers.IO) { list.associate { it.uri to durationSeconds(context, it.uri) } }
                            }
                            val outputMb by androidx.compose.animation.core.animateFloatAsState(
                                estimateOutputMb(list, seconds, format, quality, qualityCap).toFloat(), label = "size")
                            val saving = if (inputMb > 0) ((inputMb - outputMb) / inputMb * 100).roundToInt() else 0
                            InfoBox {
                                Text(tr("Tahmini boyut: %.1f MB → yaklaşık %.1f MB", "Estimated size: %.1f MB → about %.1f MB").format(inputMb, outputMb), fontWeight = FontWeight.Bold)
                                Text(if (saving >= 0) tr("Yaklaşık %$saving küçülme", "About $saving% smaller") else tr("Yaklaşık %${-saving} büyüme", "About ${-saving}% larger"), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            }
                            Toggle(tr("Orijinali sil", "Delete original"), delete) { delete = it }
                        }
                        else -> {
                            if (attachMetadata) InfoBox {
                                Text(tr("Etiket/kapak yazma henüz hazır değil", "Writing tags and artwork is not ready yet"), fontWeight = FontWeight.Bold)
                                Text(tr("Bu öneriler şimdilik çıktılara eklenmiyor.", "These suggestions are not added to outputs yet."), fontSize = 12.sp)
                            }
                            if (Build.VERSION.SDK_INT >= 30) Toggle(tr("Kaynağın yanına kaydet", "Save next to source"), nextToSource) { if (!running) nextToSource = it }
                            OutlinedButton(onClick = { folderPicker.launch(null) }, enabled = !running, modifier = Modifier.fillMaxWidth()) {
                                Text(if (folder == null) tr("Kayıt klasörü seç", "Choose save folder") else tr("Klasör: ", "Folder: ") + folder?.lastPathSegment)
                            }
                            if (format != "FLAC") Toggle(tr("Kaynak kalitesini aşma", "Do not exceed source quality"), qualityCap) { qualityCap = it }
                            // Menü yaylanarak açılır, ok da birlikte döner
                            Column {
                                val turn by animateFloatAsState(if (outputOptions) 180f else 0f, spring(0.6f, 400f), label = "arrow")
                                OutlinedButton(onClick = { outputOptions = !outputOptions }, modifier = Modifier.fillMaxWidth()) {
                                    Text(tr("Çıktı adlandırma", "Output naming"))
                                    Box(
                                        Modifier.padding(start = 10.dp).size(28.dp).clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(chevronIcon, null, Modifier.size(22.dp).graphicsLayer { rotationZ = turn },
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                    }
                                }
                                AnimatedVisibility(
                                    visible = outputOptions,
                                    enter = expandVertically(spring(dampingRatio = 0.7f, stiffness = 400f)) +
                                            slideInVertically { -it / 4 } + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Chips(listOf("Kaynak adı", "Kalite eki"), naming, label = { if (it == "Kaynak adı") tr(it, "Source name") else tr(it, "Quality suffix") }) { naming = it }
                                        Chips(listOf("(1) ekle", "Benzersiz ad"), conflict, label = { if (it == "(1) ekle") tr(it, "Add (1)") else tr(it, "Unique name") }) { conflict = it }
                                    }
                                }
                            }
                            BigButton(if (running) tr("Dönüştürülüyor…", "Converting…") else tr("▶  Dönüştürmeyi Başlat", "▶  Start Conversion")) { if (!running) start() }
                            if (running) OutlinedButton(
                                onClick = { Runner.cancel = true; message = tr("Eldeki dosya bitince duracak…", "Stopping after the current file…"); ConvertService.instance?.refresh() },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(tr("İptal", "Cancel")) }
                            Text(message.ifEmpty { tr("Hazır", "Ready") })
                            val smooth by androidx.compose.animation.core.animateFloatAsState(progress, label = "progress")
                            LinearProgressIndicator(progress = { smooth }, modifier = Modifier.fillMaxWidth().height(10.dp))
                            if (gainSummary.isNotEmpty()) InfoBox { Text(tr("Toplam kazanım", "Total savings"), fontWeight = FontWeight.Bold); Text(gainSummary) }
                            log.forEach { Text(it, fontSize = 12.sp) }
                        }
                    }
                    Spacer(Modifier.navigationBarsPadding().height(88.dp))
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp)) {
            Dock(tab, compact) { tab = it; compact = false }
        }
        AnimatedVisibility(
            visible = settings,
            enter = slideInHorizontally { it } + fadeIn(), exit = slideOutHorizontally { it } + fadeOut()
        ) { SettingsPage { settings = false } }
    }
}

@Composable
private fun BigButton(text: String, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().height(72.dp)) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun BitrateSlider(value: Int, onChange: (Int) -> Unit) {
    val steps = listOf(32, 48, 64, 96, 128, 160, 192, 256, 320)
    val index = steps.indices.minByOrNull { kotlin.math.abs(steps[it] - value) } ?: 0
    var drag by remember { mutableStateOf<Float?>(null) }
    val position by androidx.compose.animation.core.animateFloatAsState(
        drag ?: index.toFloat(),
        if (drag != null) androidx.compose.animation.core.snap() else androidx.compose.animation.core.spring(0.7f, 350f),
        label = "thumb"
    )
    val change by androidx.compose.runtime.rememberUpdatedState(onChange)
    val current by androidx.compose.runtime.rememberUpdatedState(index)
    fun select(i: Int) = change(steps[i.coerceIn(0, steps.lastIndex)])
    val ring = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val dot = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    val hole = MaterialTheme.colorScheme.surfaceContainer

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Sayı artarken yukarı, azalırken aşağı kayar
        AnimatedContent(steps[index], transitionSpec = {
            val d = if (targetState > initialState) 1 else -1
            (slideInVertically { d * it } + fadeIn()) togetherWith (slideOutVertically { -d * it } + fadeOut())
        }, label = "kbps") { n ->
            Text("$n kbps", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp).clip(CircleShape).background(hole).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { select(current - 1) }) { Text("−", fontSize = 30.sp, color = Color(0xFFD93A2B)) }
            androidx.compose.foundation.Canvas(
                Modifier.weight(1f).height(60.dp)
                    .pointerInput(Unit) {
                        val edge = 15.dp.toPx()
                        detectTapGestures { p -> select(((p.x - edge) / (size.width - 2 * edge) * steps.lastIndex).roundToInt()) }
                    }
                    .pointerInput(Unit) {
                        val edge = 15.dp.toPx()
                        fun at(x: Float) = ((x - edge) / (size.width - 2 * edge) * steps.lastIndex).coerceIn(0f, steps.lastIndex.toFloat())
                        fun move(x: Float) { drag = at(x); select(at(x).roundToInt()) }
                        detectHorizontalDragGestures(
                            onDragStart = { move(it.x) },
                            onDragEnd = { drag = null },
                            onDragCancel = { drag = null }
                        ) { input, _ -> input.consume(); move(input.position.x) }
                    }
            ) {
                val edge = 15.dp.toPx()
                val y = size.height / 2
                val gap = (size.width - 2 * edge) / steps.lastIndex
                drawRoundRect(track, androidx.compose.ui.geometry.Offset(0f, y - 11.dp.toPx()),
                    androidx.compose.ui.geometry.Size(size.width, 22.dp.toPx()),
                    androidx.compose.ui.geometry.CornerRadius(11.dp.toPx()))
                steps.indices.forEach { drawCircle(dot, 5.dp.toPx(), androidx.compose.ui.geometry.Offset(edge + it * gap, y)) }
                val thumb = androidx.compose.ui.geometry.Offset(edge + position * gap, y)
                val radius = if (drag != null) 16.dp.toPx() else 13.dp.toPx()
                drawCircle(hole, radius, thumb)
                drawCircle(ring, radius, thumb, style = androidx.compose.ui.graphics.drawscope.Stroke(4.dp.toPx()))
            }
            TextButton(onClick = { select(current + 1) }) { Text("+", fontSize = 28.sp, color = Color(0xFF43A047)) }
        }
    }
}

@Composable
private fun Chips(
    options: List<String>, selected: String, label: (String) -> String = { it }, onSelect: (String) -> Unit
) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().height(44.dp)) {
        val gap = 2.dp
        val width = (maxWidth - gap * (options.size - 1)) / options.size
        val index = options.indexOf(selected)
        val x by androidx.compose.animation.core.animateDpAsState(
            (width + gap) * index.coerceAtLeast(0),
            androidx.compose.animation.core.spring(dampingRatio = 0.75f, stiffness = 400f), label = "pill"
        )
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            options.forEach { _ ->
                Box(Modifier.width(width).height(44.dp).clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer))
            }
        }
        if (index >= 0) Box(Modifier.offset(x = x).width(width).height(44.dp).clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.primary))
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            options.forEach { o ->
                val color by androidx.compose.animation.animateColorAsState(
                    if (o == selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, label = "text")
                Box(Modifier.width(width).height(44.dp).clip(RoundedCornerShape(22.dp)).clickable { onSelect(o) },
                    contentAlignment = Alignment.Center) {
                    Text(label(o), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, color = color)
                }
            }
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

// Alt dock ve ayar kartları OpenStream'den (MIT, Ivor) uyarlandı
@Composable
private fun Dock(selected: Int, compact: Boolean, onSelect: (Int) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    // Parmak gezdirirken sekme önizlenir, bırakınca açılır
    var scrub by remember { mutableStateOf<Int?>(null) }
    val names = tabNames()
    val index = scrub ?: selected

    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
    val longest = with(LocalDensity.current) {
        names.maxOf { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width }.toDp()
    }
    val closed = if (compact) 54.dp else 58.dp
    val open = if (compact) 54.dp else (longest + 66.dp).coerceIn(100.dp, 200.dp)
    val openWeight = open / closed
    val total = names.size - 1 + openWeight

    // Vurgunun iki ucu: öndeki hızlı, arkadaki yavaş; böylece esneyerek kayar
    var previous by remember { mutableIntStateOf(index) }
    var forward by remember { mutableStateOf(true) }
    if (index != previous) {
        forward = index > previous
        previous = index
    }
    val quick = spring<Float>(dampingRatio = 0.75f, stiffness = 700f)
    val slow = spring<Float>(dampingRatio = 0.75f, stiffness = 260f)
    val left by animateFloatAsState(index / total, if (forward) slow else quick, label = "start")
    val right by animateFloatAsState((index + openWeight) / total, if (forward) quick else slow, label = "end")
    val across by animateDpAsState(closed * (names.size - 1) + open, spring(0.8f, 400f), label = "width")
    val height by animateDpAsState(if (compact) 44.dp else 52.dp, spring(0.8f, 400f), label = "height")
    val highlight = MaterialTheme.colorScheme.primary

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 8.dp
    ) {
        Row(
            Modifier.padding(6.dp).width(across.coerceAtLeast(0.dp)).height(height.coerceAtLeast(40.dp))
                .drawBehind {
                    val from = minOf(left, right) * size.width
                    val to = maxOf(left, right) * size.width
                    drawRoundRect(highlight, Offset(from, 0f), Size(to - from, size.height), CornerRadius(size.height / 2f))
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { scrub = current },
                        onDragEnd = {
                            val target = scrub
                            scrub = null
                            if (target != null) select(target)
                        },
                        onDragCancel = { scrub = null }
                    ) { change, _ ->
                        change.consume()
                        val next = (change.position.x / size.width * names.size).toInt().coerceIn(0, names.lastIndex)
                        if (next != scrub) {
                            scrub = next
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            names.forEachIndexed { i, name ->
                val on = i == index
                val weight by animateFloatAsState(if (on) openWeight else 1f, quick, label = "tab")
                val tint by animateColorAsState(
                    if (on) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    label = "tint"
                )
                Row(
                    Modifier.weight(weight.coerceAtLeast(0.1f)).fillMaxHeight().clip(CircleShape)
                        .selectable(
                            selected = on,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab
                        ) {
                            if (i != current) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            select(i)
                        },
                    Arrangement.Center, Alignment.CenterVertically
                ) {
                    Icon(icons[i], name, Modifier.size(24.dp), tint = tint)
                    AnimatedVisibility(
                        visible = on && !compact,
                        enter = expandHorizontally() + fadeIn(),
                        exit = shrinkHorizontally() + fadeOut()
                    ) {
                        Text(name, Modifier.padding(start = 8.dp), color = tint, style = style,
                            maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

private fun lineIcon(path: String) =
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(addPathNodes(path), stroke = SolidColor(Color.White), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round)
        .build()

private val themeIcon = lineIcon("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18M12 3v18M12 7l6 3M12 12l8 3")
private val colorIcon = lineIcon("M12 3C12 3 5 10.5 5 14.5a7 7 0 0 0 14 0C19 10.5 12 3 12 3z")
private val languageIcon = lineIcon("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18M3 12h18M12 3c3 3 3 15 0 18M12 3c-3 3-3 15 0 18")

@Composable
private fun SettingsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var section by remember { mutableStateOf(0) }
    BackHandler { if (section == 0) onBack() else section = 0 }
    var cleanerFolder by remember { mutableStateOf<String?>(null) }
    val cleanerItems = remember { mutableStateListOf<CleanerItem>() }
    var cleanerConfirm by remember { mutableStateOf(false) }
    var cleanerResult by remember { mutableStateOf("") }
    val cleanerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            cleanerFolder = uri.lastPathSegment ?: uri.toString()
            cleanerItems.clear()
            cleanerConfirm = false
            cleanerResult = tr("Taranıyor…", "Scanning…")
            scope.launch {
                val found = withContext(Dispatchers.IO) { runCatching { findSameNames(context, uri) }.getOrNull() }
                found?.let { cleanerItems.addAll(it) }
                cleanerResult = when {
                    found == null -> tr("Klasör okunamadı", "Could not read folder")
                    found.isEmpty() -> tr("Aynı isimli müzik yok", "No duplicate names")
                    else -> tr("Silmek istediklerine dokun. Her isimden en az biri kalmalı.", "Tap the ones to delete. Keep at least one of each.")
                }
            }
        }
    }
    Surface(Modifier.fillMaxSize()) {
        AnimatedContent(section, transitionSpec = {
            val d = if (targetState > initialState) 1 else -1
            (slideInHorizontally { d * it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -d * it / 3 } + fadeOut())
        }, label = "settings") { page ->
            Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = { if (section == 0) onBack() else section = 0 }) { Text("←", fontSize = 26.sp) }
                Text(listOf(tr("Ayarlar", "Settings"), tr("Görünüm", "Appearance"), tr("Dil", "Language"), tr("Araçlar", "Tools"), tr("Hakkında", "About"))[page], Modifier.padding(vertical = 12.dp), fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                when (page) {
                    0 -> {
                        val items = listOf(
                            Triple(themeIcon, tr("Görünüm", "Appearance"), tr("Tema ve renk", "Theme and color")),
                            Triple(languageIcon, tr("Dil", "Language"), tr("Uygulama dili", "App language")),
                            Triple(toolsIcon, tr("Araçlar", "Tools"), tr("Etiket, ad, temizleyici", "Tags, names, cleaner")),
                            Triple(aboutIcon, tr("Hakkında", "About"), tr("TuneZip", "TuneZip"))
                        )
                        if (appPrefs(context).getBoolean("grid", true)) items.chunked(2).forEachIndexed { row, pair ->
                            Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEachIndexed { col, item ->
                                    Column(Modifier.weight(1f).height(140.dp).clip(RoundedCornerShape(24.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                        .clickable { section = row * 2 + col + 1 }.padding(16.dp),
                                        verticalArrangement = Arrangement.SpaceBetween) {
                                        Icon(item.first, null, Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
                                        Column {
                                            Text(item.second, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                            Text(item.third, fontSize = 11.sp, maxLines = 2)
                                        }
                                    }
                                }
                            }
                        } else items.forEachIndexed { i, item -> CategoryCard(item.first, item.second, item.third) { section = i + 1 } }
                    }
                    1 -> {
                        var slider by remember { mutableStateOf(appPrefs(context).getBoolean("slider", true)) }
                        Toggle(tr("Bit hızını kaydırıcıyla seç", "Pick bitrate with a slider"), slider) {
                            slider = it; appPrefs(context).edit().putBoolean("slider", it).apply()
                        }
                        var grid by remember { mutableStateOf(appPrefs(context).getBoolean("grid", true)) }
                        Toggle(tr("Ayarları kutucuk olarak göster", "Show settings as tiles"), grid) {
                            grid = it; appPrefs(context).edit().putBoolean("grid", it).apply()
                        }
                        Column(Modifier.clip(RoundedCornerShape(24.dp)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            SettingCard(themeIcon, tr("Tema", "Theme")) {
                                Chips(Look.themes, Look.theme.value, label = { if (it == "Siyah") tr(it, "Black") else if (it == "Gri") tr(it, "Gray") else tr(it, "Light") }) { Look.theme.value = it; Look.save(context) }
                            }
                            SettingCard(colorIcon, tr("Renk", "Color")) {
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                    Look.palettes.forEachIndexed { i, p ->
                                        Box(Modifier.size(42.dp).clip(CircleShape).background(p.main).clickable(onClickLabel = p.name) { Look.palette.intValue = i; Look.save(context) }, contentAlignment = Alignment.Center) {
                                            if (i == Look.palette.intValue) Text("✓", color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        SettingCard(languageIcon, tr("Uygulama dili", "App language")) {
                            Chips(listOf("auto", "tr", "en"), Look.language.value, label = { if (it == "tr") "Türkçe" else if (it == "en") "English" else tr("Sistem", "System") }) { Look.language.value = it; Look.save(context) }
                        }
                    }
                    3 -> {
                        var online by remember { mutableStateOf(appPrefs(context).getBoolean("online", false)) }
                        var rename by remember { mutableStateOf(appPrefs(context).getString("rename", "off") ?: "off") }
                        SettingCard(musicIcon, tr("Etiket ve ad", "Tags and names")) {
                            Toggle(tr("İnternetten etiket ve kapak bul", "Find tags and artwork online"), online) {
                                online = it; appPrefs(context).edit().putBoolean("online", it).apply()
                            }
                            Text(tr("Açıkken dosya adı Apple iTunes aramasına gönderilir.", "When on, the file name is sent to Apple iTunes search."), fontSize = 12.sp)
                            Text(tr("Çıktı dosyasının adı", "Output file name"), fontSize = 12.sp)
                            val labels: (String) -> String = {
                                when (it) {
                                    "off" -> tr("Aynı kalsın", "Keep")
                                    "title" -> tr("Şarkı", "Title")
                                    "artistTitle" -> tr("Sanatçı - Şarkı", "Artist - Title")
                                    else -> tr("Şarkı - Sanatçı", "Title - Artist")
                                }
                            }
                            val choose: (String) -> Unit = { rename = it; appPrefs(context).edit().putString("rename", it).apply() }
                            Chips(listOf("off", "title"), rename, labels, choose)
                            Chips(listOf("artistTitle", "titleArtist"), rename, labels, choose)
                        }
                        SettingCard(themeIcon, tr("Müzik temizleyici", "Music cleaner")) {
                            Text(tr("Aynı isme sahip müzikleri seçtiğin klasörde bulur. Klasör seçilmeden tarama yapılmaz.", "Finds music with the same name in a selected folder. No scan starts until a folder is chosen."), fontSize = 12.sp)
                            InfoBox {
                                Text(tr("Not: Bu araç dosyaları ismine göre siler.", "Note: This tool deletes files by name."), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(tr("Ses içeriğini dinlemez veya karşılaştırmaz. Aynı isimli farklı kayıtlar da aynı gruba girebilir.", "It does not listen to or compare audio. Different recordings with the same name can be grouped."), fontSize = 12.sp)
                            }
                            Text(if (cleanerFolder == null) tr("Henüz klasör seçilmedi", "No folder selected") else tr("Klasör: ", "Folder: ") + cleanerFolder, fontSize = 12.sp)
                            OutlinedButton(onClick = { cleanerPicker.launch(null) }, modifier = Modifier.fillMaxWidth()) { Text(tr("Klasör seç", "Choose folder")) }
                            if (cleanerFolder != null) {
                                cleanerItems.forEachIndexed { index, item ->
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                                        cleanerItems[index] = item.copy(keep = !item.keep); cleanerConfirm = false
                                    }.padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(item.path + " · %.1f MB".format(item.size / 1048576.0), Modifier.weight(1f), fontSize = 12.sp)
                                        Text(if (item.keep) tr("Koru", "Keep") else tr("Sil", "Delete"), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                                    }
                                }
                                val removeCount = cleanerItems.count { !it.keep }
                                if (!cleanerConfirm) {
                                    Button(onClick = { cleanerConfirm = true }, modifier = Modifier.fillMaxWidth(),
                                        enabled = removeCount > 0 && cleanerItems.groupBy { it.group }.values.all { g -> g.any { it.keep } }) { Text(tr("$removeCount dosyayı temizle", "Clean $removeCount files")) }
                                } else {
                                    Text(tr("$removeCount dosya silinecek. Onaylıyor musun?", "$removeCount files will be deleted. Confirm?"), fontSize = 12.sp)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { cleanerConfirm = false }, Modifier.weight(1f)) { Text(tr("Vazgeç", "Cancel")) }
                                        Button(onClick = {
                                            val targets = cleanerItems.filter { !it.keep }
                                            cleanerConfirm = false
                                            scope.launch {
                                                val deleted = withContext(Dispatchers.IO) {
                                                    targets.filter { runCatching { DocumentsContract.deleteDocument(context.contentResolver, it.uri) }.getOrDefault(false) }
                                                }
                                                cleanerItems.removeAll(deleted.toSet())
                                                cleanerResult = tr("${deleted.size}/${targets.size} dosya silindi.", "${deleted.size}/${targets.size} files deleted.")
                                            }
                                        }, Modifier.weight(1f)) { Text(tr("Onayla", "Confirm")) }
                                    }
                                }
                                if (cleanerResult.isNotEmpty()) Text(cleanerResult, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            }
                        }
                    }
                    else -> {
                        SettingCard(musicIcon, "TuneZip 1.0") {
                            Text(tr("Müziklerini AAC, Opus veya FLAC'a dönüştürür; etiket ve kapağı korur. Tüm işlem telefonunda yapılır.",
                                "Converts your music to AAC, Opus or FLAC and keeps tags and artwork. Everything runs on your phone."), fontSize = 13.sp)
                        }
                        SettingCard(aboutIcon, tr("Teşekkürler", "Credits")) {
                            Text("TagLib (LGPL 2.1 / MPL 1.1)\nKyant0/taglib (Apache 2.0)", fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

private val chevronIcon = lineIcon("M6 9l6 6l6-6")
private val toolsIcon = lineIcon("M4 7h16M10 7V4h4v3M6 7l1 13h10l1-13M10 11v5M14 11v5")
private val aboutIcon = lineIcon("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18M12 11v6M12 7v1")
private val musicIcon = lineIcon("M9 18V5l11-2v13M9 18a3 3 0 1 1-6 0a3 3 0 1 1 6 0M20 16a3 3 0 1 1-6 0a3 3 0 1 1 6 0")

@Composable
private fun CategoryCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
        .clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("›", fontSize = 24.sp)
    }
}

// Seçilen klasörü alt klasörleriyle tarar; aynı ada sahip müzikleri döndürür
private fun findSameNames(context: Context, tree: Uri): List<CleanerItem> {
    val audio = setOf("mp3", "m4a", "aac", "flac", "wav", "opus", "ogg")
    val all = mutableListOf<CleanerItem>()
    val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_SIZE)
    fun walk(id: String, path: String) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, id)
        context.contentResolver.query(children, columns, null, null, null)?.use {
            while (it.moveToNext()) {
                val child = it.getString(0)
                val name = it.getString(1)
                if (it.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) walk(child, "$path$name/")
                else if (name.substringAfterLast('.', "").lowercase() in audio) all += CleanerItem(
                    path + name, it.getLong(3), true, DocumentsContract.buildDocumentUriUsingTree(tree, child),
                    name.substringBeforeLast('.').lowercase()
                )
            }
        }
    }
    walk(DocumentsContract.getTreeDocumentId(tree), "")
    return all.groupBy { it.group }.values.filter { it.size > 1 }.flatten()
}

@Composable
private fun GroupLabel(title: String) {
    Text(title, Modifier.padding(start = 16.dp, bottom = 8.dp), color = MaterialTheme.colorScheme.primary,
        fontSize = 14.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun SettingCard(icon: ImageVector, title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
            Text(title, Modifier.padding(start = 14.dp), fontSize = 16.sp)
        }
        content()
    }
}

data class Result(val size: Int, val note: String, val target: Uri, val safeToDelete: Boolean)

private val exifTags = listOf(
    ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED,
    ExifInterface.TAG_OFFSET_TIME_ORIGINAL, ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
    ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_EXPOSURE_TIME,
    ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, ExifInterface.TAG_FOCAL_LENGTH, ExifInterface.TAG_FLASH,
    ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF,
    ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF,
    ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF,
    ExifInterface.TAG_ARTIST, ExifInterface.TAG_COPYRIGHT, ExifInterface.TAG_IMAGE_DESCRIPTION
)

// Etiketleri 1x1 boyutlu geçici bir JPEG'e yazıp ham EXIF (TIFF) verisini alır
private fun pathOf(uri: Uri): String? {
    if (uri.scheme == "file") return uri.path
    if (uri.authority != "com.android.externalstorage.documents") return null
    val (volume, relative) = DocumentsContract.getDocumentId(uri).split(":", limit = 2)
    val root = if (volume == "primary") Environment.getExternalStorageDirectory().path else "/storage/$volume"
    return "$root/$relative"
}

// Seçilen kaynağın gerçek dosya yolunu bulur (bulunamazsa null)
private fun sourcePath(context: Context, uri: Uri): String? = runCatching {
    pathOf(uri) ?: run {
        val id = DocumentsContract.getDocumentId(uri)
        if (id.startsWith("raw:")) return@run id.removePrefix("raw:")
        // Medya ve İndirilenler seçicileri yol yerine kayıt numarası verir
        val number = id.substringAfter(':').toLongOrNull() ?: return@run null
        val known = uri.authority == "com.android.providers.media.documents" ||
                (uri.authority == "com.android.providers.downloads.documents" && id.startsWith("msf:"))
        if (!known) return@run null
        context.contentResolver.query(
            MediaStore.Files.getContentUri("external"), arrayOf(MediaStore.MediaColumns.DATA),
            "_id=?", arrayOf(number.toString()), null
        )?.use { if (it.moveToFirst()) it.getString(0) else null }
    }
}.getOrNull()

// Var olan dosyanın üzerine yazmamak için boş bir ad bulur
private fun freeFile(dir: File, base: String, ext: String): File {
    var file = File(dir, "$base.$ext")
    var i = 1
    while (file.exists()) file = File(dir, "$base (${i++}).$ext")
    return file
}

private fun deleteOutput(context: Context, uri: Uri): Boolean = runCatching {
    if (uri.scheme == "file") {
        val path = uri.path!!
        File(path).delete().also { MediaScannerConnection.scanFile(context, arrayOf(path), null, null) }
    } else DocumentsContract.deleteDocument(context.contentResolver, uri)
}.getOrDefault(false)

// Kaynaktaki etiket ve kapakları çıktıya yazar; hepsi okunup doğrulanırsa true döner
private fun copyTags(source: File, target: File): Boolean {
    fun <T> use(file: File, mode: Int, block: (Int) -> T): T =
        android.os.ParcelFileDescriptor.open(file, mode).use { block(it.dup().detachFd()) }
    val read = android.os.ParcelFileDescriptor.MODE_READ_ONLY
    val write = android.os.ParcelFileDescriptor.MODE_READ_WRITE

    val meta = use(source, read) { TagLib.getMetadata(it, true) } ?: return false
    val tags = HashMap(meta.propertyMap).apply { remove("LENGTH"); remove("ENCODERSETTINGS"); remove("ENCODING") }
    if (tags.isNotEmpty()) use(target, write) { TagLib.savePropertyMap(it, tags) }
    if (meta.pictures.isNotEmpty()) use(target, write) { TagLib.savePictures(it, meta.pictures) }

    if (tags.isEmpty() && meta.pictures.isEmpty()) return true
    val result = use(target, read) { TagLib.getMetadata(it, true) } ?: return false
    return result.propertyMap.keys.containsAll(tags.keys) && result.pictures.size >= meta.pictures.size
}

private fun convert(
    context: Context, file: Picked, folder: Uri?, nextToSource: Boolean, format: String,
    kbps: Int, rate: Int, channels: Int, cap: Boolean, suffix: Boolean, unique: Boolean
): Result {
    val resolver = context.contentResolver
    val input = File.createTempFile("src_", "." + file.name.substringAfterLast('.', "bin"), context.cacheDir)
    val (ext, mime) = when (format) { "AAC" -> "m4a" to "audio/mp4"; "Opus" -> "opus" to "audio/ogg"; else -> "flac" to "audio/flac" }
    val temp = File.createTempFile("out", ".$ext", context.cacheDir)
    try {
        resolver.openInputStream(file.uri)?.use { i -> input.outputStream().use { i.copyTo(it) } }
            ?: error(tr("Dosya okunamadı", "Could not read file"))
        val audio = transcode(input, temp, format, kbps, rate, channels, cap)
        // Kopyalanamayan etiket/kapak varsa orijinal silinmez
        val tagsCopied = runCatching { copyTags(input, temp) }.getOrDefault(false)

        var found = ""
        if (appPrefs(context).getBoolean("online", false)) found = runCatching {
            enrich(temp, file.name, audio.durationUs / 1e6)?.let { tr(" • bulundu: ", " • matched: ") + it }
                ?: tr(" • eşleşme bulunamadı", " • no match")
        }.getOrDefault(tr(" • internet araması başarısız", " • online search failed"))
        var base = outputName(context, temp, file.name)
        if (suffix) base += if (format == "FLAC") "_FLAC" else "_${audio.bitrate}k"
        if (unique) base += "_" + System.currentTimeMillis()
        val sourceDir = if (nextToSource) sourcePath(context, file.uri)?.let { File(it).parentFile } else null
        val target = if (sourceDir != null) Uri.fromFile(freeFile(sourceDir, base, ext)) else {
            val tree = folder ?: error(tr("Kaynak klasör bulunamadı, bir kayıt klasörü seç", "Source folder not found, choose a save folder"))
            val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            DocumentsContract.createDocument(resolver, parent, mime, "$base.$ext") ?: error(tr("Dosya oluşturulamadı", "Could not create file"))
        }
        try {
            resolver.openOutputStream(target)?.use { o -> temp.inputStream().use { it.copyTo(o) } }
                ?: error(tr("Yazılamadı", "Could not write"))
        } catch (t: Throwable) { deleteOutput(context, target); throw t }

        var note = if (nextToSource && sourceDir == null) tr(" • seçili klasöre kaydedildi", " • saved to the selected folder") else ""
        val date = resolver.query(file.uri, arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null)
            ?.use { if (it.moveToFirst()) it.getLong(0) else 0L } ?: 0L
        val path = pathOf(target)
        if (date <= 0L || path == null || !File(path).setLastModified(date)) note += tr(" • tarih korunamadı", " • date not preserved")
        if (sourceDir != null && path != null) MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
        note += found
        if (!tagsCopied) note += tr(" • etiket/kapak tam aktarılamadı", " • tags/cover not fully transferred")
        return Result(temp.length().toInt(), note, target, tagsCopied && !audio.risky)
    } finally { input.delete(); temp.delete() }
}
