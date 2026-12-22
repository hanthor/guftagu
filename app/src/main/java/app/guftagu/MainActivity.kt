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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import java.io.File

class GuftaguApp : Application() {
    val content by lazy { Content { name -> assets.open(name).bufferedReader().use { it.readText() } } }
    val words by lazy { Words(assets.open("urdu.txt").bufferedReader().use { it.readText() }) }
    val packs by lazy { Packs(File(filesDir, "packs")).also { p -> kotlin.concurrent.thread { p.load() } } }
    val store by lazy {
        val file = AtomicFile(File(filesDir, "progress.json"))
        Store(runCatching { file.readFully().decodeToString() }.getOrNull()) { json ->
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
    private lateinit var speaker: Speaker
    private lateinit var listener: Listener
    private lateinit var voiceNote: VoiceNote
    private lateinit var clips: ClipPlayer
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
            CompositionLocalProvider(LocalTongue provides Tongue(app.words, set.urduOnly, set.appInHi),
                LocalLayoutDirection provides if (urduScript) LayoutDirection.Rtl else LayoutDirection.Ltr) { GuftaguTheme {
                var route by rememberSaveable { mutableStateOf("") }
                val env = remember {
                    Env(app.content, app.store, speaker, listener, voiceNote, clips, app.packs, ::withMic) { speaker.stop(); clips.stop(); route = "" }
                }
                LaunchedEffect(asked) {
                    val to = asked ?: return@LaunchedEffect
                    speaker.stop(); clips.stop()
                    if (to == "progress") { env.tab = 3; route = "" } else route = to
                    asked = null
                }
                if (!app.store.settings.welcomed) Welcome(env)
                else if (route.isEmpty()) Home(env) { route = it }
                else {
                    BackHandler { env.back() }
                    val arg = route.substringAfter(':', "")
                    key(route) {
                        when (route.substringBefore(':')) {
                            "review" -> ReviewScreen(env)
                            "nudges" -> NudgeScreen(env)
                            "talk" -> DialogueScreen(env, env.content.dialogues.first { it.id == arg })
                            "story" -> StoryScreen(env, env.content.stories.first { it.id == arg })
                            "clip" -> env.clip(arg)?.let { ClipScreen(env, it) } ?: Page("Real voices", env) { Quiet("One moment…") }
                            "show" -> ShowScreen(env, env.content.shows.first { it.id == arg })
                            "course" -> CourseScreen(env) { route = it }
                            "unit" -> UnitScreen(env, env.content.course.first { it.id == arg }) { route = it }
                            "phrases" -> env.content.course.first { it.id == arg }.let { u -> DeckScreen(env, Deck(u.id, u.title, "", u.goal, u.phrases.map { env.content.phrases.getValue(it) })) }
                            "library" -> LibraryScreen(env) { route = it }
                            "deva", "script" -> LessonScreen(env, Script.entries.first { it.id == route.substringBefore(':') }, arg.toInt())
                            "letters" -> LettersScreen(env, Script.valueOf(arg))
                            "lines" -> LinesScreen(env, Script.valueOf(arg))
                            "topic" -> TopicScreen(env, arg.toInt())
                            "deck" -> DeckScreen(env, env.content.decks.first { it.id == arg })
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
