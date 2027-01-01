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
    private val language = LanguageFolder { name -> assets.open("${Language.folder()}/$name").bufferedReader().use { it.readText() } }
    val content get() = language.content
    val dictionary get() = language.dictionary
    val words get() = language.words
    /** How packs are fetched; tests put their own here. */
    var fetch: (String) -> java.io.InputStream = ::https
    val packs by lazy { Packs(File(filesDir, "packs"), { id -> runCatching { assets.open("${Language.folder()}/times/$id.txt").bufferedReader().use { it.readText() } }.getOrNull() }) { fetch(it) }.also { p -> kotlin.concurrent.thread { p.load() } } }
    private fun net() = getSystemService(android.net.ConnectivityManager::class.java)
    val downloads by lazy {
        val known = if (BuildConfig.CATALOG.isEmpty()) null else runCatching { assets.open("catalog.json").bufferedReader().use { it.readText() } }.getOrNull()
        Downloads(packs, BuildConfig.CATALOG, File(noBackupFilesDir, "downloads.json"), known, titles = runCatching { assets.open("titles.txt").bufferedReader().use { it.readText() } }.getOrNull(),
            unmetered = { net().run { activeNetwork != null && !isActiveNetworkMetered } }, mobile = { net().run { activeNetwork != null && isActiveNetworkMetered } })
            .also { d -> kotlin.concurrent.thread { packs.load(); d.load(); if (content.language.course) content.art } }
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
    val cloudBackup by lazy { AndroidCloudBackup(this) }
    val store by lazy {
        val file = AtomicFile(File(filesDir, "progress.json"))
        Store(runCatching { file.readFully().decodeToString() }.getOrNull(), { today() }) { json ->
            val out = file.startWrite()
            try { out.write(json.encodeToByteArray()); file.finishWrite(out) } catch (e: Exception) { file.failWrite(out) }
            if (cloudBackup.linkedName != null) cloudBackup.scheduleAutoSync(json, today())
        }
    }
    // Lazy so cold start and users who never pair pay zero native-library cost.
    val privateLibrary by lazy { AndroidPrivateLibrary(this) }
    /** What the learner notes about the people they talk to: about somebody else, so it stays out of every backup. */
    val smallNotes by lazy { apart("smalltalk.json") { saved, write -> SmallNotes(saved, write) } }
    /** Whom the learner has met, kept in the same way. */
    val people by lazy { apart("people.json") { saved, write -> People(saved, write) } }
    /** What the learner notes about their own week, kept in the same way. */
    val week by lazy { apart("week.json") { saved, write -> MyWeek(saved, write) } }
    /** Which stories may be told to others and who has heard them, kept in the same way. */
    val passed by lazy { apart("passed.json") { saved, write -> PassedOn(saved, write) } }
    /** The groups the learner belongs to, kept in the same way. */
    val groups by lazy { apart("groups.json") { saved, write -> MyGroups(saved, write) } }
    /** What the learner noted while they watched something, kept in the same way. */
    val sights by lazy { apart("noticing.json") { saved, write -> Sights(saved, write) } }
    /** Which photos belong to which shared day, kept in the same way, and the photos themselves. */
    val photos by lazy { apart("photos.json") { saved, write -> DayPhotos(saved, write) } }
    val photoFiles by lazy { PhotoFiles(File(noBackupFilesDir, "photos")) }
    /** The learner's journal, each page written to somebody, kept in the same way. */
    val journal by lazy { apart("journal.json") { saved, write -> MyJournal(saved, write) } }
    /** Something kept in a file of its own that no backup takes: what the file holds, and how to write it. */
    private fun <T> apart(name: String, make: (String?, (String) -> Unit) -> T): T {
        val file = AtomicFile(File(noBackupFilesDir, name))
        return make(runCatching { file.readFully().decodeToString() }.getOrNull()) { json ->
            runCatching { val out = file.startWrite(); try { out.write(json.encodeToByteArray()); file.finishWrite(out) } catch (e: Exception) { file.failWrite(out) } }
        }
    }
    val peerTransport by lazy { IrohTransport(this, privateLibrary) }
    var peerTransportOverride: PeerTransport? = null
    val transcriber by lazy { SherpaTranscriber(this) }
    val storyRecorder by lazy { StoryRecorder(this) }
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
    /** Staged audio shared from another app via ACTION_SEND. */
    private var incomingImport by mutableStateOf<AudioImport?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as GuftaguApp
        speaker = Speaker(this, { app.content.language.voices }, { app.store.settings.pakistani }) { app.store.settings.voice }
        listener = Listener(this, { app.store.settings.pakistani }) { app.store.settings.hindiFirst }
        voiceNote = VoiceNote(this)
        clips = ClipPlayer(this)
        if (savedInstanceState == null) follow(intent)
        Reminder(this).schedule()
        setContent {
            Practice(
                app.words,
                FONTS,
                asked,
                { asked = null },
                { NudgeScreen(it) },
                incomingImport = incomingImport,
                onConsumedImport = { incomingImport = null },
            ) { back ->
                Env(
                    app.content,
                    app.store,
                    speaker,
                    listener,
                    voiceNote,
                    clips,
                    app.downloads,
                    app.packs,
                    app.post,
                    AndroidPhone(this, app.packs, app.cloudBackup) { app.today() },
                    app.dictionary,
                    ::withMic,
                    back,
                    privateLibrary = app.privateLibrary,
                    peerTransport = app.peerTransportOverride ?: app.peerTransport,
                    transcriber = app.transcriber,
                    storyRecorder = app.storyRecorder,
                    smallNotes = app.smallNotes,
                    people = app.people,
                    week = app.week,
                    passed = app.passed,
                    groups = app.groups,
                    journal = app.journal,
                    photos = app.photos,
                    sights = app.sights,
                ).also { env = it }
            }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); follow(intent) }

    @Suppress("DEPRECATION")
    private fun follow(intent: Intent) {
        if (intent.action == Intent.ACTION_SEND && (intent.type?.startsWith("audio/") == true || intent.type == "application/ogg")) {
            val uri = if (android.os.Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)
            } else {
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            if (uri != null) {
                val app = application as GuftaguApp
                kotlin.concurrent.thread(name = "guftagu-share-import") {
                    val res = app.privateLibrary.stageImport(uri, contentResolver)
                    res.onSuccess { imp -> runOnUiThread { incomingImport = imp } }
                }
                return
            }
        }
        Reminder(this).opened(intent.getIntExtra(Reminder.KIND, 0))
        val to = intent.getStringExtra(Reminder.ROUTE) ?: return
        val app = application as GuftaguApp
        val known = when (to.substringBefore(':')) { "", "review", "progress", "profile", "clip" -> true; "talk" -> app.content.dialogues.any { "talk:${it.id}" == to }; else -> false }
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

    override fun onStop() {
        super.onStop()
        listener.cancel(); voiceNote.stop()
        if (!::env.isInitialized || !env.shelf.on) { speaker.stop(); clips.stop() }
        if (::env.isInitialized && env.peerTransport.state == PeerConnectionState.LISTENING) env.peerTransport.stop()
    }
}
