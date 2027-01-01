package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

internal const val LOOK_TOGETHER = "Look back together"
private const val LOOK_BACK = "A short look back"
private const val OVER_TIME = "A minute of you, over the months"
/** Where a minute is recorded until it's kept. */
private const val TAKE = "minute"

@Composable internal fun LookBackEntry(env: Env, open: (String) -> Unit) = Entry(LOOK_BACK, null, tr("After a session: what went well, what next, and now and then a minute of you"), false, Pic(env, "friends")) { open(LookBack.PAGE) }
@Composable internal fun MinutesEntry(env: Env, open: (String) -> Unit) = Entry(OVER_TIME, null, tr("The same question each time, to hear how far you've come"), false, Pic(env, "speaking")) { open(LookBack.MINUTES) }

/** What the two of them wanted to do this time, if they said so. */
@Composable internal fun Wanted(env: Env) { val next = LookBack.wanted(env.store)
    if (next.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Text(tr("Last time you wanted to do this next"), style = MaterialTheme.typography.titleMedium); Written(next) } }

/** The last minutes of a session, in whichever language they like. With [two] the guide has a phone of their own, which tells them what to do. */
@Composable internal fun LookBackScreen(env: Env, two: Boolean, open: (String) -> Unit) {
    val s = env.store; val reads = guideLetters(env.settings); val before = remember { s.looks[s.day()] }
    var well by rememberSaveable { mutableStateOf(before?.well.orEmpty()) }; var next by rememberSaveable { mutableStateOf(before?.next.orEmpty()) }
    val since = rememberSaveable { now() }; var left by rememberSaveable { mutableIntStateOf(LookBack.MOST) }
    // Settled now: the panel stays once the minute is recorded.
    val minute = rememberSaveable { LookBack.due(s) || LookBack.today(s) != null }; var recording by remember { mutableStateOf(false) }
    val keep by rememberUpdatedState { LookBack.keep(s, well, next) }
    // What was noted stays, though they left without finishing.
    DisposableEffect(Unit) { LookBack.met(s); onDispose { keep() } }
    LaunchedEffect(Unit) { while (left > 0) { delay(1000); left = minOf(left - 1, LookBack.MOST - ((now() - since) / 1000).toInt()).coerceAtLeast(0) } }
    LaunchedEffect(Unit) { if (!two && env.settings.guideReads == EAR && env.speaker.available) env.speaker.say(LookBack.GUIDE) }
    CountTime(s, left == 0, LookBack.MOST)
    Page(LOOK_BACK, env, bottom = { Primary("Finish", enabled = !recording) { env.speaker.stop(); keep(); LookBack.finish(s); env.back() } }) {
        Text(tr("Use any language you both know."), style = MaterialTheme.typography.bodyLarge)
        Quiet(if (left > 0) tr("Five minutes at most. Left: %s", clock(left.toFloat())) else "That's five minutes. Finish here, or go back to the language.")
        if (!two) Panel(color = MaterialTheme.colorScheme.primaryContainer) { Text(Say.HELPER.read(reads), style = MaterialTheme.typography.labelLarge); Helper(LookBack.GUIDE, reads, false); Hear(env, LookBack.GUIDE, reads) }
        Wanted(env)
        LookBack.QUESTIONS.forEach { (id, q) -> key(id) { Panel {
            Text(env.gist(q), style = MaterialTheme.typography.titleMedium)
            if (!env.settings.urduOnly) Scripts(q, env.settings, big = false, english = false); Listen(env, q)
            when (id) {
                "well" -> Note(well, "well") { well = it }
                "next" -> { Note(next, "next") { next = it }; Quiet("You'll see it when you next sit down together.") }
                else -> Quiet("Your guide says it for you. One or two things are enough.")
            }
        } } }
        Quiet("This stays with your progress on this phone and in your backups. Leave out names and anything private.")
        if (minute) { Minute(env) { recording = it }; if (!recording && LookBack.minutes(s).size > 1) MinutesEntry(env) { env.clips.stop(); open(it) } }
    }
}
@Composable private fun Note(text: String, tag: String, change: (String) -> Unit) =
    OutlinedTextField(text, { change(it.take(LookBack.LETTERS)) }, Modifier.fillMaxWidth().testTag("look-$tag"), textStyle = freeText(), label = { Text(tr("A few words")) })

/** Recording the minute of this session, or hearing it once it's there. [busy] is told while it is being recorded. */
@Composable private fun Minute(env: Env, busy: (Boolean) -> Unit) {
    val s = env.store; val v = env.voiceNote; val mine = LookBack.today(s); val line = env.you(LookBack.ASK.line)
    var since by remember { mutableLongStateOf(0L) }; var seconds by remember { mutableIntStateOf(0) }; var failed by remember { mutableStateOf(false) }; val running = since > 0
    fun stop() {
        // The button and the end of the minute may both call this, and only the first of them counts.
        if (since == 0L) return
        val took = (now() - since) / 1000f; since = 0; busy(false)
        v.stopRecording()
        // Another try on the same day takes the place of the first.
        val t = mine?.copy(seconds = took.coerceIn(1f, LookBack.MINUTE.toFloat()), marks = emptyList(), text = "", byPhone = false, fixes = emptyList(), said = emptyList(), far = 0f) ?: LookBack.minute(s, took)
        if (!v.keep(TAKE, t.file)) { failed = true; return }
        s.tell(t); s.finish("tell")
    }
    fun start() = env.withMic { env.speaker.stop(); env.clips.stop(); v.delete(TAKE); failed = !v.record(TAKE); if (!failed) { seconds = 0; since = now(); busy(true) } }
    env.phone.StayAwake(running)
    DisposableEffect(Unit) { onDispose { v.stop(); env.clips.stop() } }
    // Another app may take over the microphone, which ends the recording but doesn't lose it.
    if (running) LaunchedEffect(Unit) { while (v.recording && seconds < LookBack.MINUTE) { delay(200); seconds = ((now() - since) / 1000).toInt() }; stop() }
    Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(tr("A minute of you"), style = MaterialTheme.typography.titleMedium)
        Quiet("Every few sessions, the same question. Months from now you'll hear how far you've come.")
        Scripts(line, env.settings, big = false); if (!running) Listen(env, line)
        if (running) Text(clock(seconds.toFloat()), style = MaterialTheme.typography.headlineMedium)
        if (failed) Quiet("Nothing was recorded. Try again, and check that no other app is using the microphone.")
        if (running) Button({ stop() }, Modifier.fillMaxWidth()) { Icon(Icons.Filled.Stop, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Stop recording")) }
        else {
            if (mine != null) key(mine.seconds) { Mine(env, mine) }
            OutlinedButton({ start() }, Modifier.fillMaxWidth()) { Icon(Icons.Filled.Mic, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr(if (mine != null) "Record again" else "Record your minute")) }
        }
        Quiet("The recording stays on this phone until you delete it.")
    }
}

/** All the minutes: the first and the latest to compare, and those in between. */
@Composable internal fun MinutesScreen(env: Env, open: (String) -> Unit) = Page(OVER_TIME, env) {
    val s = env.store; val all = LookBack.minutes(s); DisposableEffect(Unit) { onDispose { env.clips.stop() } }
    Text(env.gist(env.you(LookBack.ASK.line)), style = MaterialTheme.typography.titleMedium)
    if (all.isEmpty()) Quiet("Nothing here yet. At the end of a session with your guide, you talk for a minute.")
    else {
        @Composable fun one(t: Telling, title: String) = key(t.id) { Panel { Text(tr(title), style = MaterialTheme.typography.titleMedium); Quiet(whenSaid(env, t)); Mine(env, t); TextButton({ env.clips.stop(); open("told:${t.id}") }, contentPadding = PaddingValues(0.dp)) { Text(tr("Listen closely, or delete it")) } } }
        one(all.first(), "The first time")
        if (all.size > 1) { one(all.last(), "The latest"); Quiet("Listen for what comes more easily now. No score, just you.") } else Quiet("After a few more sessions there's another, and you can hear both.")
        if (all.size > 2) { Text(tr("In between"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge); all.drop(1).dropLast(1).reversed().forEach { t -> Entry(whenSaid(env, t), null, "", false) { env.clips.stop(); open("told:${t.id}") } } }
    }
    Quiet("They stay on this phone until you delete them, and phone backups leave them out.")
}
