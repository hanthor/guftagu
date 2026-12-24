package app.guftagu

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.AtomicFile
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.io.File

class GuftaguApp : Application() {
    val content by lazy { Content { name -> assets.open(name).bufferedReader().use { it.readText() } } }
    val dictionary = lazy { Dictionary(assets.open("dictionary/words.tsv").bufferedReader().use { it.readText() }) }
    val words by lazy { Words(assets.open("urdu.txt").bufferedReader().use { it.readText() }) }
    /** How packs are fetched; tests put their own here. */
    var fetch: (String) -> java.io.InputStream = ::https
    val packs by lazy { Packs(File(filesDir, "packs"), { id -> runCatching { assets.open("times/$id.txt").bufferedReader().use { it.readText() } }.getOrNull() }) { fetch(it) }.also { p -> kotlin.concurrent.thread { p.load() } } }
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
        speaker = Speaker(this) { app.store.settings.voice }
        listener = Listener(this)
        voiceNote = VoiceNote(this)
        clips = ClipPlayer(this)
        if (savedInstanceState == null) follow(intent)
        Reminder(this).schedule()
        setContent {
            val set = app.store.settings
            val urduScript = set.urduOnly && !set.appInHi
            CompositionLocalProvider(LocalSpeaker provides speaker, LocalClips provides clips, LocalTongue provides Tongue(app.words, set.urduOnly, set.appInHi),
                LocalLayoutDirection provides if (urduScript) LayoutDirection.Rtl else LayoutDirection.Ltr) { GuftaguTheme(FONTS) {
                // The pages open now, one on top of the other; none is the home tabs.
                var trail by rememberSaveable { mutableStateOf("") }
                val held = rememberSaveableStateHolder()
                val route = trail.substringAfterLast('\n')
                val go = { to: String -> trail = if (trail.isEmpty()) to else "$trail\n$to" }
                val env = remember {
                    Env(app.content, app.store, speaker, listener, voiceNote, clips, app.downloads, app.packs, app.post, AndroidPhone(this, app.packs), app.dictionary, ::withMic) {
                        speaker.stop(); clips.stop()
                        // A page starts afresh next time; the one beneath is as it was left.
                        held.removeState(trail); trail = trail.substringBeforeLast('\n', "")
                    }.also { this@MainActivity.env = it }
                }
                LaunchedEffect(asked) {
                    val to = asked ?: return@LaunchedEffect
                    env.asked.clear()
                    speaker.stop(); clips.stop()
                    held.removeState(trail)
                    if (to == "progress") { env.tab = 3; trail = "" } else trail = to
                    asked = null
                }
                CompositionLocalProvider(LocalAsk provides env::ask) {
                env.asked.lastOrNull()?.let { WordPage(env, it) { env.asked.clear(); env.tab = 2; env.section = MINE; held.removeState(trail); trail = "" } }
                if (!app.store.settings.welcomed) Welcome(env) { app.store.update { it.copy(welcomed = true) } }
                else if (route.isEmpty()) held.SaveableStateProvider("") { Home(env, go) }
                else {
                    BackHandler { env.back() }
                    val arg = route.substringAfter(':', "")
                    held.SaveableStateProvider(trail) {
                        when (route.substringBefore(':')) {
                            "review" -> ReviewScreen(env)
                            "day" -> DayScreen(env, go)
                            "about" -> Welcome(env, first = false, done = env.back)
                            "nudges" -> NudgeScreen(env)
                            "talk" -> DialogueScreen(env, env.content.dialogues.first { it.id == arg })
                            "story" -> StoryScreen(env, env.content.stories.first { it.id == arg })
                            "clip" -> env.clip(arg)?.let { ClipScreen(env, it) } ?: Page("Real voices", env) { Quiet("One moment…") }
                            "show" -> ShowScreen(env, env.content.shows.first { it.id == arg })
                            "videos" -> VideosScreen(env, go)
                            "video" -> VideoScreen(env, arg.substringBefore('@'), arg.substringAfter('@').toInt())
                            "scene" -> SceneScreen(env, arg)
                            "course" -> CourseScreen(env, go)
                            "unit" -> UnitScreen(env, env.content.course.first { it.id == arg }, go)
                            "word" -> WordScreen(env, arg)
                            "phrases" -> env.content.course.first { it.id == arg }.let { u -> DeckScreen(env, Deck(u.id, u.title, "", u.goal, u.phrases.map { env.content.phrases.getValue(it) })) }
                            "library" -> if (arg.isEmpty()) LibraryScreen(env, "", go) else ThemeScreen(env, arg, go)
                            "all" -> LibraryScreen(env, arg, go)
                            "look" -> LookUpScreen(env)
                            "places" -> PlacesScreen(env)
                            "deva", "script" -> LessonScreen(env, Script.entries.first { it.id == route.substringBefore(':') }, arg.toInt())
                            "letters" -> LettersScreen(env, Script.valueOf(arg))
                            "lines" -> LinesScreen(env, Script.valueOf(arg))
                            "topic" -> TopicScreen(env, arg.toInt(), go)
                            "tell" -> TellScreen(env, app.store.told[arg.toIntOrNull()], go)
                            "told" -> ToldScreen(env, arg.toInt(), go)
                            "round" -> RoundScreen(env, arg, go)
                            "rounds" -> RoundsScreen(env, go)
                            "tellings" -> TellingsScreen(env, go)
                            "deck" -> DeckScreen(env, env.content.decks.first { it.id == arg })
                        }
                    }
                }
                }
            } }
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

    override fun onStop() { super.onStop(); speaker.stop(); listener.cancel(); voiceNote.stop(); clips.stop() }
}

@Composable fun Home(env: Env, open: (String) -> Unit) {
    Scaffold(bottomBar = {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            listOf("Today" to Icons.Filled.WbSunny, "Reading" to Icons.AutoMirrored.Filled.MenuBook, "Library" to Icons.Filled.LocalLibrary, "Progress" to Icons.Filled.Insights).forEachIndexed { i, (label, icon) ->
                NavigationBarItem(env.tab == i, { env.tab = i }, { Icon(icon, null) }, label = { Text(tr(label)) })
            }
        }
    }) { pad ->
        val m = Modifier.padding(pad)
        when (env.tab) { 0 -> Today(env, m, open); 1 -> ReadingTab(env, m, open); 2 -> Library(env, m, open); else -> ProgressTab(env, m, open) }
    }
}
