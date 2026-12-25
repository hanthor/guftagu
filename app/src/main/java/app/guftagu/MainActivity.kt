package app.guftagu

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.AtomicFile
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import java.io.File

class GuftaguApp : Application() {
    val content by lazy { Content { name -> assets.open("${Language.folder()}/$name").bufferedReader().use { it.readText() } } }
    val dictionary = lazy { Dictionary(assets.open("${Language.folder()}/dictionary/words.tsv").bufferedReader().use { it.readText() }) }
    val words by lazy { Words(assets.open("${Language.folder()}/urdu.txt").bufferedReader().use { it.readText() }) }
    /** How packs are fetched; tests put their own here. */
    var fetch: (String) -> java.io.InputStream = ::https
    val packs by lazy { Packs(File(filesDir, "packs"), { id -> runCatching { assets.open("${Language.folder()}/times/$id.txt").bufferedReader().use { it.readText() } }.getOrNull() }) { fetch(it) }.also { p -> kotlin.concurrent.thread { p.load() } } }
    private fun net() = getSystemService(android.net.ConnectivityManager::class.java)
    val downloads by lazy {
        val known = if (BuildConfig.CATALOG.isEmpty()) null else runCatching { assets.open("catalog.json").bufferedReader().use { it.readText() } }.getOrNull()
        Downloads(packs, BuildConfig.CATALOG, File(noBackupFilesDir, "downloads.json"), known, titles = runCatching { assets.open("titles.txt").bufferedReader().use { it.readText() } }.getOrNull(),
            unmetered = { net().run { activeNetwork != null && !isActiveNetworkMetered } }, mobile = { net().run { activeNetwork != null && isActiveNetworkMetered } })
            .also { d -> kotlin.concurrent.thread { packs.load(); d.load() } }
    }
    /** Where votes on recordings go; tests put their own here before anything asks. */
    var votesAt = VOTES
    val post by lazy {
        val file = File(noBackupFilesDir, "votes.json")
        Post(Votes(runCatching { file.readText() }.getOrNull()) { json -> runCatching { AtomicFile(file).run { val o = startWrite(); try { o.write(json.encodeToByteArray()); finishWrite(o) } catch (e: Exception) { failWrite(o) } } } }, store) { votesAt }
    }
    /** What plays on the listening shelf, for [ShelfService]. */
    var shelf: ShelfRun? = null
    /** The date, as days since 1970; tests put their own here to live through many. */
    var today: () -> Long = ::deviceDay
    val store by lazy {
        val file = AtomicFile(File(filesDir, "progress.json"))
        Store(runCatching { file.readFully().decodeToString() }.getOrNull(), { today() }) { json ->
            val out = file.startWrite()
            try { out.write(json.encodeToByteArray()); file.finishWrite(out) } catch (e: Exception) { file.failWrite(out) }
        }
    }
}

class MainActivity : ComponentActivity() {
    private var afterMic: (() -> Unit)? = null
    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) afterMic?.invoke() else listener.problem = "The microphone isn't allowed. Turn it on in the phone's app settings."
        afterMic = null
    }
    internal lateinit var speaker: Speaker
    private lateinit var listener: Listener
    private lateinit var voiceNote: VoiceNote
    private lateinit var clips: ClipPlayer
    internal lateinit var env: Env
    /** Where a tapped notification leads, until the screen has gone there. */
    private var asked by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as GuftaguApp
        speaker = Speaker(this, { app.content.language.voices }) { app.store.settings.voice }
        listener = Listener(this)
        voiceNote = VoiceNote(this)
        clips = ClipPlayer(this)
        if (savedInstanceState == null) follow(intent)
        Reminder(this).schedule()
        setContent {
            Practice(app.words, FONTS, asked, { asked = null }, { NudgeScreen(it) }) { back ->
                Env(app.content, app.store, speaker, listener, voiceNote, clips, app.downloads, app.packs, app.post, AndroidPhone(this, app.packs), app.dictionary, ::withMic, back).also { env = it }
            }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); follow(intent) }

    private fun follow(intent: Intent) {
        Reminder(this).opened(intent.getIntExtra(Reminder.KIND, 0))
        val to = intent.getStringExtra(Reminder.ROUTE) ?: return
        val app = application as GuftaguApp
        val known = when (to.substringBefore(':')) { "", "review", "progress", "clip" -> true; "talk" -> app.content.dialogues.any { "talk:${it.id}" == to }; else -> false }
        if (known) asked = to
    }

    private fun withMic(action: () -> Unit) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) action()
        else { afterMic = action; askMic.launch(Manifest.permission.RECORD_AUDIO) }
    }

    override fun onStart() {
        super.onStart()
        val app = application as GuftaguApp
        app.store.settings.let { app.downloads.wake(it.keepUp, it.placesOff) }
        app.post.go()
    }

    override fun onResume() {
        super.onResume()
        // A voice may have been installed while we were away.
        if (speaker.voice == Voice.NONE || speaker.silent) speaker.connect()
    }

    override fun onStop() { super.onStop(); speaker.stop(); listener.cancel(); voiceNote.stop(); if (!::env.isInitialized || !env.shelf.on) clips.stop() }
}
