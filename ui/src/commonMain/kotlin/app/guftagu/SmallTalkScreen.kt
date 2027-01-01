package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * The first minutes of a meeting: today's date, time and weather, then a new question for both, whose answer the learner notes, and then an older one, if one is due.
 * [reads] is how the helper reads, or null when they have a phone of their own. It is then told what is being asked through [changed]: the question, and whether it comes again; blank at the end.
 * With [more] they chat on, and have had the date and the weather already.
 */
@Composable internal fun SmallTalkScreen(env: Env, title: String, reads: String?, audioFirst: Boolean = false, listenOnly: Boolean = env.settings.listenOnly, more: Boolean = false, changed: (String, Boolean) -> Unit = { _, _ -> }, done: () -> Unit) {
    val s = env.store; val notes = env.smallNotes
    // Before anything else, what day it is.
    var today by rememberSaveable { mutableStateOf(!more && When.opens(s) && env.content.numbers.isNotEmpty()) }
    if (today) return TodayOpening(env, title, reads, audioFirst, listenOnly, { changed(it, false) }) { today = false }
    var ask by rememberSaveable { mutableStateOf(SmallTalk.next(s)) }
    // Chosen before anything is noted today.
    val older = rememberSaveable { SmallTalk.due(notes.all, s.day())?.ask ?: "" }
    var again by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }
    // As text, so that it outlives a turn of the phone.
    var drawn by rememberSaveable { mutableStateOf("") }
    fun read() = SketchData.decode(drawn)?.strokes.orEmpty()
    val strokes = remember(drawn) { read() }
    var drawing by rememberSaveable { mutableStateOf(false) }
    var meaning by remember(ask, again) { mutableStateOf(false) }; var look by rememberSaveable(again) { mutableStateOf(false) }
    val id = if (again) older else ask
    // A few minutes, and then something to do. Both questions share them, and nothing is cut off.
    val since = rememberSaveable { now() }; var long by rememberSaveable { mutableStateOf(false) }
    if (AfterChat.due(s) && !long) LaunchedEffect(Unit) { delay((AfterChat.CHAT * 1000L - (now() - since)).coerceAtLeast(0)); long = true }
    val question = SmallTalk.question(id)!!
    val helper = SmallTalk.helper(id, again, listenOnly)!!

    fun keep() { if (!again) { val l = Learned(ask, s.day(), note, read()); if (!l.empty) { SmallTalk.use(ask, s); notes.keep(l) } } }
    fun over() { changed("", false); done() }
    fun next() {
        env.speaker.stop()
        if (again) { notes.recalled(older, s.day()); over(); return }
        SmallTalk.use(ask, s); keep()
        if (older.isEmpty()) over() else again = true
    }
    fun draw(all: List<SketchStroke>) { drawn = if (all.isEmpty()) "" else SketchData.encode(SketchData(strokes = all)) }
    // What was noted stays, though they left without going on.
    DisposableEffect(Unit) { onDispose { keep() } }
    CountTime(s, id, 300)
    LaunchedEffect(id, again) { delay(300); changed(id, again) }
    LaunchedEffect(id, again, audioFirst) { if (audioFirst && env.speaker.available) env.speaker.say(helper) }

    Page(title, env, bottom = {
        Primary("Next", onClick = ::next)
        if (!again) TextButton({ env.speaker.stop(); SmallTalk.use(ask, s); notes.forget(ask); note = ""; drawn = ""; drawing = false; ask = SmallTalk.next(s) }, Modifier.fillMaxWidth()) { Text(tr("Another question")) }
    }) {
        if (long) Panel(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, MaterialTheme.colorScheme.secondaryContainer) { Text(tr("That's five minutes of chat. Tap Next when you're ready: there's something to do.")) }
        if (reads != null) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(Say.HELPER.read(reads), style = MaterialTheme.typography.labelLarge)
            Helper(helper, reads, true)
            Hear(env, helper, reads)
        }
        Panel {
            Text(tr("You"), style = MaterialTheme.typography.labelLarge); Text(env.gist(SmallTalk.learner(again, listenOnly)), style = MaterialTheme.typography.titleMedium)
            if (meaning) { Scripts(question, env.settings, big = false); Listen(env, question) }
            else TextButton({ meaning = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("What did they ask?")) }
            if (again) {
                if (!look) TextButton({ look = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show my note")) }
                else notes.all.find { it.ask == older }?.let { Noted(it) }
            }
        }
        if (!again) {
            Panel {
                Text(tr("What did you learn about them?"), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(note, { note = it.take(SmallTalk.LETTERS) }, Modifier.fillMaxWidth().testTag("smallnote"), label = { Text(tr("A few words")) })
                if (!drawing) TextButton({ drawing = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Draw it")) }
                Quiet("You'll be asked about it another day. It stays on this device only, and out of every backup.")
            }
            if (drawing) {
                Look(4f / 3) { SketchCanvas(SketchData(strokes = strokes), onAddStroke = { draw(strokes + it) }) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ draw(strokes.dropLast(1)) }, Modifier.weight(1f), enabled = strokes.isNotEmpty()) { Text(tr("Undo")) }
                    OutlinedButton({ draw(emptyList()) }, Modifier.weight(1f), enabled = strokes.isNotEmpty()) { Text(tr("Clear")) }
                }
            }
        }
    }
}

@Composable private fun Noted(l: Learned) {
    if (l.note.isNotEmpty()) Text(l.note, style = MaterialTheme.typography.bodyLarge)
    if (l.drawing.isNotEmpty()) SketchCanvas(SketchData(strokes = l.drawing), Modifier.widthIn(max = 320.dp), interactive = false)
}

/** The same minutes on the helper's own phone, with nothing but what to say. The learner goes on when they have made their note. */
@Composable internal fun SmallTalkHelper(env: Env, title: String, line: Line, reads: String, end: String, onEnd: () -> Unit) = Page(title, env, bottom = { TextButton(onEnd, Modifier.fillMaxWidth()) { Text(end) } }) {
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(Say.HELPER.read(reads), style = MaterialTheme.typography.labelLarge)
        Helper(line, reads, true)
        Hear(env, line, reads)
    }
}

/** The way to what was noted, once there is something. */
@Composable internal fun SmallNotesEntry(env: Env, open: (String) -> Unit) {
    val n = env.smallNotes.all.size
    if (n > 0) Entry("What you've learned about people", null, tr("Notes so far: %d", n), false) { open(SmallTalk.PAGE) }
}

/** Everything the learner has noted, to look back at or remove. */
@Composable fun SmallNotesScreen(env: Env) = Page("What you've learned about people", env) {
    var sure by remember { mutableStateOf("") }
    Quiet("These notes stay on this device only, and out of every backup.")
    if (env.smallNotes.all.isEmpty()) Quiet("No notes yet. Each meeting with a guide opens with a question.")
    env.smallNotes.all.forEach { l -> key(l.ask) { Panel {
        Text(SmallTalk.question(l.ask)?.let(env::gist).orEmpty(), style = MaterialTheme.typography.titleMedium)
        Noted(l)
        TextButton({ if (sure == l.ask) env.smallNotes.forget(l.ask) else sure = l.ask }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (sure == l.ask) "Tap again to remove it" else "Remove")) }
    } } }
}
