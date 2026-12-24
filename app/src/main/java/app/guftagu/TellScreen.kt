package app.guftagu

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Keeps the screen lit while the learner talks: if it went dark, the recording would stop. */
@Composable fun StayAwake(on: Boolean) { val v = LocalView.current; DisposableEffect(on) { v.keepScreenOn = on; onDispose { v.keepScreenOn = false } } }

private fun Env.about(t: Telling?) = you((content.topics.getOrNull(t?.topic ?: -1) ?: Telling.DAY).line)
/** "Mon · 1:20" for the past week, and how long ago for older ones. */
@Composable private fun whenSaid(env: Env, t: Telling): String {
    val ago = env.store.day() - t.day
    val day = if (ago == 0L) tr("Today") else if (ago < 7) tr(LocalDate.ofEpochDay(t.day).dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)) else tr("%d days ago", ago)
    return day + " · " + clock(t.seconds)
}
/** The learner's recording as a clip, so that the same player can play it. */
private fun Env.clip(t: Telling) = Clip("mine-${t.id}", 0, "", "", "", t.seconds, emptyList(), emptyList(), emptyList(), emptyList(), file = voiceNote.path(t.file))

@Composable private fun Mine(env: Env, t: Telling) =
    if (env.voiceNote.has(t.file)) PlayBar(env, remember(t.id, t.seconds) { env.clip(t) }) else Quiet("This recording isn't on the phone any more.")

/** The card for this in the Library, with what has been recorded so far. */
@Composable fun TellCard(env: Env, open: (String) -> Unit) {
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr("Tell me about your day"), style = MaterialTheme.typography.titleLarge)
        Text(tr("Talk for a minute or two, listen back, and get help from any AI assistant if you like."), style = MaterialTheme.typography.bodyMedium)
        Button({ open("tell") }) { Text(tr("Start talking")) }
        if (env.store.told.isNotEmpty()) TextButton({ open("tellings") }, contentPadding = PaddingValues(0.dp)) { Text(tr("Recordings of you")) }
    }
}

/** Offers to tell yesterday's story again. */
@Composable fun TellAgain(env: Env, open: (String) -> Unit) {
    val s = env.store
    val t = Telling.again(s.told.values, s.day()) ?: return
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr("Say it again?"), style = MaterialTheme.typography.titleMedium)
        Text(env.gist(env.about(t)), style = MaterialTheme.typography.bodyLarge)
        Quiet("You talked about this last time. Tell it once more, and then hear both.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ open("tell:${t.id}") }) { Text(tr("Tell it again")) }
            TextButton({ s.tell(t.copy(rest = true)) }) { Text(tr("No, thank you")) }
        }
    }
}

/** Talking against no clock but one's own. [again] is an earlier telling to repeat. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun TellScreen(env: Env, again: Telling?, open: (String) -> Unit) {
    val s = env.store
    val v = env.voiceNote
    val topic = env.content.topics.getOrNull(again?.topic ?: -1) ?: Telling.DAY
    val line = env.you(topic.line)
    var since by remember { mutableLongStateOf(0L) }
    var seconds by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val running = since > 0
    CountTime(s, running, 300)
    StayAwake(running)
    DisposableEffect(Unit) { onDispose { v.stop() } }
    LaunchedEffect(Unit) { env.teach("tell"); if (env.teaching) env.speaker.say(line, after = true) }
    fun stop() {
        val long = (System.currentTimeMillis() - since) / 1000f; since = 0
        v.stopRecording()
        val id = (s.told.keys.maxOrNull() ?: 0) + 1
        val t = Telling(id, s.day(), long.coerceIn(1f, Telling.MOST.toFloat()), again?.topic ?: -1, first = again?.let { if (it.first > 0) it.first else it.id } ?: 0)
        if (!v.keep(TELL, t.file)) { failed = true; return }
        s.tell(t); s.finish("tell"); env.back(); open("told:$id")
    }
    // Another app may take over the screen, which ends the recording but doesn't lose it.
    if (running) LaunchedEffect(Unit) { while (v.recording && seconds < Telling.MOST) { delay(200); seconds = ((System.currentTimeMillis() - since) / 1000).toInt() }; stop() }
    Page(if (topic === Telling.DAY) "Tell me about your day" else "Speak at length", env, bottom = {
        if (running) Primary("I've finished", Icons.Filled.Stop) { stop() }
        else Primary("Start talking", Icons.Filled.Mic) { env.withMic { env.speaker.stop(); v.delete(TELL); failed = !v.record(TELL); if (!failed) { seconds = 0; since = System.currentTimeMillis() } } }
    }) {
        // While they talk, the clock stays in sight on a small screen.
        if (!running) Panel { Scripts(line, s.settings); Listen(env, line) }
        Text(clock(seconds.toFloat()), Modifier.fillMaxWidth(), fontSize = 64.sp, lineHeight = 72.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontFamily = Mukta,
            color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        if (failed) Quiet("Nothing was recorded. Try again, and check that no other app is using the microphone.")
        if (running) Panel { Scripts(line, s.settings, big = false) }
        Quiet(if (again != null) tr("Last time you talked for %s. Tell it again, as if to someone new.", clock(again.seconds)) else "A minute or two is enough. If you don't know a word, say it another way, or say it in English and go on.")
        val words = s.kept.values.sortedWith(compareBy({ -it.day }, { it.id })).take(3)
        if (words.isNotEmpty()) { Text(tr("Your words, if they fit"), style = MaterialTheme.typography.titleMedium); Chips(words.map { w -> w.word.run { if (s.settings.roman) ro.ifEmpty { hi } else if (s.settings.appInHi) hi else ur } }) }
        Text(tr("Useful along the way"), style = MaterialTheme.typography.titleMedium)
        Chips(topic.helpers.map { tr(it) })
        Quiet("The recording stays on this phone until you delete it.")
    }
}
/** Where talk is recorded until it's kept. */
private const val TELL = "tell"

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Chips(all: List<String>) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    all.forEach { Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) { Text(it, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.bodyMedium) } }
}

/** One telling: hear it and mark it, write it down, and make a report. */
@Composable fun ToldScreen(env: Env, id: Int, open: (String) -> Unit) {
    val s = env.store
    val t = s.told[id]
    if (t == null) { LaunchedEffect(Unit) { env.back() }; return }
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var text by rememberSaveable { mutableStateOf(t.text) }
    var byPhone by rememberSaveable { mutableStateOf(t.byPhone) }
    fun save() { s.told[id]?.let { if (it.text != text.trim() || it.byPhone != byPhone) s.tell(it.copy(text = text.trim(), byPhone = byPhone && text.isNotBlank())) } }
    DisposableEffect(Unit) { onDispose { save(); env.clips.stop(); env.listener.cancel() } }
    CountTime(s, stage, 300)
    fun go(n: Int) { env.clips.stop(); env.listener.cancel(); save(); stage = n }
    BackHandler(stage > 0) { go(stage - 1) }
    when (stage) {
        0 -> HearIt(env, t, open) { go(1) }
        1 -> WriteIt(env, t, text, { text = it }, { text = (text.trimEnd() + " " + it).trim(); byPhone = true }) { go(2) }
        else -> ReportPage(env, t)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun HearIt(env: Env, t: Telling, open: (String) -> Unit, next: () -> Unit) {
    val s = env.store
    val p = env.clips
    val clip = remember(t.id) { env.clip(t) }
    val there = env.voiceNote.has(t.file)
    var sure by remember { mutableStateOf(false) }
    val first = s.told[t.first]
    val later = s.told.values.filter { it.first == t.id }.maxByOrNull { it.id }
    Page("Listen back", env, 0.33f, bottom = { Primary("Write down what I said", onClick = next) }) {
        Text(env.gist(env.about(t)), style = MaterialTheme.typography.titleMedium)
        if (first != null) Panel { Text(tr("The first time"), style = MaterialTheme.typography.titleMedium); Quiet(whenSaid(env, first)); Mine(env, first) }
        Panel {
            Text(tr(if (first != null) "This time" else "What you said"), style = MaterialTheme.typography.titleMedium); Quiet(whenSaid(env, t)); Mine(env, t)
            if (there) {
                Quiet("Tap one of these as you hear it.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Slip.entries.forEach { k -> OutlinedButton({ s.tell(t.copy(marks = (t.marks + Mark(p.position, k)).sortedBy { it.at })) }, enabled = p.on(clip) && p.position > 0) { Text(tr(k.label)) } }
                }
            }
            t.marks.forEach { m -> Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ env.speaker.stop(); p.play(clip, maxOf(0f, m.at - 3)) }, Modifier.weight(1f, fill = false), enabled = there) { Icon(Icons.Filled.PlayArrow, null, Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)); Text(clock(m.at) + " · " + tr(m.slip.label)) }
                IconButton({ s.tell(t.copy(marks = t.marks - m)) }) { Icon(Icons.Filled.Close, tr("Remove")) }
            } }
        }
        if (first != null) Quiet("Listen for what came more easily this time, and for one thing you'd still say better.")
        if (later != null) Panel { Text(tr("When you said it again"), style = MaterialTheme.typography.titleMedium); Quiet(whenSaid(env, later)); Mine(env, later) }
        else if (first == null) Quiet(if (t.day == s.day()) "Tomorrow you can tell it again from the Today page, and hear both." else "Tell it again to hear both.")
        if (t.day < s.day() && later == null) OutlinedButton({ p.stop(); open("tell:${t.id}") }) { Text(tr("Tell it again")) }
        TextButton({ sure = true }) { Text(tr("Delete this recording")) }
    }
    if (sure) AlertDialog({ sure = false }, title = { Text(tr("Delete this recording?")) }, text = { Text(tr("What you wrote down for it goes too.")) },
        confirmButton = { TextButton({ sure = false; p.stop(); env.voiceNote.delete(t.file); s.untell(t.id) }) { Text(tr("Delete")) } },
        dismissButton = { TextButton({ sure = false }) { Text(tr("Cancel")) } })
}

@Composable private fun WriteIt(env: Env, t: Telling, text: String, change: (String) -> Unit, heard: (String) -> Unit, next: () -> Unit) {
    val l = env.listener
    // The recogniser answers later, so it must reach the text as it is then.
    val add by rememberUpdatedState(heard)
    Page("Write down what I said", env, 0.66f, bottom = {
        Primary("Make a report", enabled = text.isNotBlank()) { next() }
        TextButton(env.back, Modifier.fillMaxWidth()) { Text(tr("Finish without a report")) }
    }) {
        Mine(env, t)
        Text(tr("Write it the way you said it, mistakes and all, in any script."), style = MaterialTheme.typography.bodyLarge)
        OutlinedTextField(text, change, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("What I said")) }, minLines = 5)
        if (l.available) {
            OutlinedButton({ if (l.listening) l.stop() else env.withMic { env.speaker.stop(); env.clips.stop(); l.start { add(it) } } }) {
                Icon(if (l.listening) Icons.Filled.Stop else Icons.Filled.Mic, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr(if (l.listening) "Listening…" else "Say a sentence, and the phone writes it"))
            }
            l.problem?.let { Quiet(if ("microphone" in it) it else "The phone didn't catch that. Try again, or type it.") }
            Quiet("It can't listen to the recording, so say it again a sentence at a time. It may tidy up your mistakes: put them back. The phone's speech service may send your voice to the company that makes it.")
        }
    }
}

@Composable private fun ReportPage(env: Env, t: Telling) {
    val context = LocalContext.current
    val tongue = LocalTongue.current
    val s = env.store
    val report = Report.of(t, env.about(t), s.settings, s.kept.values) { en, args -> tongue.say(en, *args) }
    var copied by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    Page("Your report", env, 1f, bottom = {
        if (copied) Quiet("Copied. Paste it into the assistant you use.")
        if (failed) Quiet("Nothing on this phone could take it. Copy it instead.")
        Primary("Share") { failed = runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report), null)) }.isFailure }
        OutlinedButton({ context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Guftagu", report)); copied = true }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Copy")) }
        TextButton(env.back, Modifier.fillMaxWidth()) { Text(tr("Finish")) }
    }) {
        Text(tr("This is all of it. Give it to any AI assistant you like."), style = MaterialTheme.typography.titleMedium)
        Quiet("Nothing has been sent. Whoever you give it to can read it, so go back and take out anything private first. Your voice isn't in it. Assistants make mistakes too, so don't take every correction as right.")
        Panel { SelectionContainer { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            report.lines().forEach { l -> if (l.isEmpty()) Spacer(Modifier.height(8.dp))
                else if (l.firstOrNull { it.isLetter() }?.let { it in '\u0600'..'\u06FF' } == true && l.none { it in '\u0900'..'\u097F' }) Urdu(l, 18, Modifier.fillMaxWidth()) else Text(l, style = MaterialTheme.typography.bodyMedium) }
        } } }
    }
}

/** Everything the learner has recorded about their days, newest first. */
@Composable fun TellingsScreen(env: Env, open: (String) -> Unit) = Page("Recordings of you", env) {
    val all = env.store.told.values.sortedByDescending { it.id }
    if (all.isEmpty()) Quiet("Nothing here yet.")
    else Quiet("They stay on this phone until you delete them, and phone backups leave them out.")
    all.forEach { t -> Entry(env.gist(env.about(t)), null, whenSaid(env, t) + if (t.first > 0) " · " + tr("told again") else "", false) { open("told:${t.id}") } }
}
