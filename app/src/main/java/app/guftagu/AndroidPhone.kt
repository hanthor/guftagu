package app.guftagu

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.speech.tts.TextToSpeech
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

val FONTS = Fonts(FontFamily(Font(R.font.noto_nastaliq)), FontFamily(Font(R.font.mukta), Font(R.font.mukta_bold, FontWeight.Bold)))

/** Android's file pickers, share sheet and settings, for the shared screens. [context] is the activity they open from. */
class AndroidPhone(
    private val context: Context,
    private val packs: Packs,
    private val cloudBackup: AndroidCloudBackup? = null,
    private val today: () -> Long = ::deviceDay,
) : Phone {
    @Composable override fun saver(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) done(runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text().encodeToByteArray()) } }.isSuccess)
        }
        return launcher::launch
    }

    @Composable override fun opener(done: (String?) -> Unit): () -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) done(runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }.getOrNull())
        }
        return { launcher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
    }

    @Composable override fun packer(picked: (install: () -> Unit) -> Unit): () -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) picked { context.contentResolver.openInputStream(uri)!!.use { packs.install(it) } }
        }
        return { launcher.launch(arrayOf("application/zip", "application/octet-stream")) }
    }

    /** If the screen went dark, a recording would stop. */
    @Composable override fun StayAwake(on: Boolean) { val v = LocalView.current; DisposableEffect(on) { v.keepScreenOn = on; onDispose { v.keepScreenOn = false } } }

    private val images = android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(64)
    override fun image(path: String): androidx.compose.ui.graphics.ImageBitmap? {
        val key = "${Language.folder()}/$path"
        synchronized(images) { images.get(key) }?.let { return it }
        return runCatching { context.assets.open(key).use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
            ?.also { bmp -> synchronized(images) { images.put(key, bmp) } }
    }

    override val carries get() = true
    override fun carry(run: ShelfRun) {
        (context.applicationContext as GuftaguApp).shelf = run
        // Without it the shelf still plays, but only while the app is open.
        runCatching { context.startForegroundService(Intent(context, ShelfService::class.java)) }
    }
    override val plays get() = true
    /** Only for YouTube's player, and gone with it. The page can't call the app or read the phone's files, and what the player stored is cleared. */
    @SuppressLint("SetJavaScriptEnabled")
    @Composable override fun Player(w: Watching, page: String, modifier: Modifier) {
        LaunchedEffect(w) { w.follow() }
        val made = remember(page) { runCatching {
            WebView(context).apply {
                settings.run {
                    javaScriptEnabled = true; allowFileAccess = false; allowContentAccess = false; setGeolocationEnabled(false)
                    // The learner's tap was on the app's own button.
                    mediaPlaybackRequiresUserGesture = false
                }
                setBackgroundColor(Color.BLACK)
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        if (!request.isForMainFrame) return false
                        if (request.url.scheme == "https") runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                        return true
                    }
                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean { w.run = { _, answer -> answer(YouTube.FAILED) }; return true }
                }
                loadDataWithBaseURL(YouTube.APP, page, "text/html", "utf-8", null)
            }
        }.getOrNull() }
        // A phone may have no browser view, or be updating it.
        if (made == null) { LaunchedEffect(page) { w.run = { _, answer -> answer(YouTube.FAILED) } }; return }
        AndroidView({ made }, modifier)
        DisposableEffect(made) {
            w.run = { call, answer -> made.evaluateJavascript(call, answer) }
            val life = (context as? ComponentActivity)?.lifecycle
            // Nothing plays on while the learner is elsewhere.
            val watch = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_STOP) { made.evaluateJavascript(YouTube.REST, null); made.onPause() } else if (e == Lifecycle.Event.ON_START) made.onResume() }
            life?.addObserver(watch)
            onDispose {
                life?.removeObserver(watch); w.run = null
                (made.parent as? ViewGroup)?.removeView(made); made.destroy()
                CookieManager.getInstance().removeAllCookies(null)
            }
        }
    }

    override fun share(text: String) = runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }.isSuccess
    override fun copy(text: String) = context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Guftagu", text))

    override fun lookUp(word: String): (() -> Unit)? {
        val ask = Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain").putExtra(Intent.EXTRA_PROCESS_TEXT, word).putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        if (context.packageManager.queryIntentActivities(ask, 0).isEmpty()) return null
        return { context.startActivity(Intent.createChooser(ask, null)) }
    }

    override fun installVoice() {
        runCatching { context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
            .onFailure { runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) } }
    }

    override fun remind() = Reminder(context).schedule()

    override val canPair: Boolean = true
    override val canImportAudio: Boolean = true

    @Composable override fun audioPicker(picked: (AudioImport?, String?) -> Unit): () -> Unit {
        val lib = (context.applicationContext as? GuftaguApp)?.privateLibrary
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null || lib == null) return@rememberLauncherForActivityResult
            kotlin.concurrent.thread(name = "guftagu-import-pick") {
                val res = lib.stageImport(uri, context.contentResolver)
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    res.fold(
                        onSuccess = { picked(it, null) },
                        onFailure = { picked(null, it.message ?: "Could not open that audio file.") },
                    )
                }
            }
        }
        return { launcher.launch(arrayOf("audio/*", "application/ogg")) }
    }

    override fun qrBitmap(text: String, sizePx: Int) = renderQrBitmap(text, sizePx)

    @Composable override fun QrScanner(onScanned: (String) -> Unit, onCancel: () -> Unit, modifier: Modifier) {
        AndroidQrScanner(onScanned, onCancel, modifier)
    }

    override val canLinkCloudBackup: Boolean get() = cloudBackup != null
    override val linkedBackupName: String? get() = cloudBackup?.linkedName
    override val lastCloudSyncDay: Long get() = cloudBackup?.lastSyncDay ?: 0L

    @Composable override fun cloudLinker(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit {
        val backup = cloudBackup ?: return { done(false) }
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) done(backup.link(uri, text(), today()))
        }
        return launcher::launch
    }

    override fun syncCloudBackup(text: String): Boolean = cloudBackup?.writeNow(text, today()) ?: false
    override fun readCloudBackup(): String? = cloudBackup?.readLinked()
    override fun unlinkCloudBackup() { cloudBackup?.unlink() }
    override val cloudBackupHint: String get() = "Your progress stays on this device. Save or link a file in Google Drive or Files to back up and sync across devices — no account needed."
    override val cloudLinkLabel: String get() = "Link Google Drive or cloud file"
}
