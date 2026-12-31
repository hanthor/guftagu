package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

internal const val SENTENCES = "Sentence by sentence"
private const val NOTHING_RECORDED = "Nothing was recorded. Try again, and check that no other app is using the microphone."
/** Where a helper's version is recorded until it's kept. */
private const val THEIRS = "theirs"

@Composable fun SentencesEntry(env: Env, open: (String) -> Unit) = Entry(SENTENCES, null, tr("Hear yourself with a helper, and how they'd say it"), false, Pic(env, "voices")) { open(Sentences.PAGE) }

/** The recordings that can be gone through. */
@Composable fun SentencesListScreen(env: Env, open: (String) -> Unit) = Page(SENTENCES, env) {
    val all = env.store.told.values.filter { env.voiceNote.has(it.file) }.sortedByDescending { it.id }
    Text(tr("Listen to a recording of yourself with someone who speaks the language. Stop after each sentence, and let them say it their own way."), style = MaterialTheme.typography.bodyLarge)
    if (all.isEmpty()) { Quiet("First record yourself telling something."); TellCard(env, open) }
    else Text(tr("Which recording?"), style = MaterialTheme.typography.titleMedium)
    all.forEach { t -> Entry(env.gist(env.about(t)), null, whenSaid(env, t), Sentences.over(t)) { open("${Sentences.PAGE}:${t.id}") } }
}

private enum class At { HEAR, ASK, OTHER }

/** One's own recording, a sentence at a time, with someone who can say how people here would put it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun SentencesScreen(env: Env, id: Int, open: (String) -> Unit) {
    val s = env.store
    val t = s.told[id]
    if (t == null) { LaunchedEffect(Unit) { env.back() }; return }
    val p = env.clips
    val clip = remember(t.id, t.seconds) { env.clip(t) }
    val there = env.voiceNote.has(t.file)
    var at by rememberSaveable { mutableStateOf(At.HEAR) }
    // The sentence being asked about.
    var from by rememberSaveable { mutableFloatStateOf(0f) }
    var to by rememberSaveable { mutableFloatStateOf(0f) }
    /** The one kept earlier that is being changed, or 0. */
    var changing by rememberSaveable { mutableIntStateOf(0) }
    val over = Sentences.over(t)
    val playing = at == At.HEAR && p.on(clip) && p.playing
    CountTime(s, at to t.far, 300)
    DisposableEffect(Unit) { onDispose { p.stop(); env.voiceNote.stop() } }
    fun change(f: (Telling) -> Telling) { s.told[id]?.let { old -> f(old).let { if (it != old) s.tell(it) } } }
    fun quiet() { p.stop(); env.voiceNote.stop(); env.speaker.stop() }
    fun stopAt(end: Float) { p.stop(); to = end.coerceIn(from, t.seconds); at = At.ASK }
    /** Plays on from [start], still in the sentence that began at [from]. */
    fun hear(start: Float) { quiet(); at = At.HEAR; p.play(clip, start) { stopAt(t.seconds) } }
    fun goOn() { from = Sentences.start(s.told.getValue(id)); hear(from) }
    val editing = t.said.find { it.n == changing }
    if (at == At.OTHER) {
        // A sentence that was removed meanwhile is a new one.
        Version(env, t, clip, editing ?: Sentence(Sentences.number(t), from, to, s.day())) { v -> if (v != null) change { Sentences.put(it, v) }; at = if (v == null && changing == 0) At.ASK else At.HEAR; changing = 0 }
        return
    }
    Page(SENTENCES, env, (t.far / t.seconds).coerceIn(0f, 1f), bottom = if (!there) null else { {
        when {
            at == At.ASK -> {
                Primary("Yes, just like that") { change { Sentences.heard(it, to) }; if (Sentences.over(s.told.getValue(id))) { quiet(); at = At.HEAR } else goOn() }
                OutlinedButton({ quiet(); at = At.OTHER }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("They'd say it another way")) }
            }
            playing -> Primary("The sentence ends here", Icons.Filled.Stop, enabled = p.position > from + Sentences.SHORT) { stopAt(p.position) }
            !over -> Primary(if (t.far == 0f) "Listen from the start" else "Go on listening", Icons.Filled.PlayArrow) { goOn() }
            Sentences.ready(t) -> Primary("Tell it again", Icons.Filled.Mic) { quiet(); open("tell:${t.id}") }
            else -> Primary("Finish") { quiet(); env.back() }
        }
    } }) {
        Aside {
            Text(env.gist(env.about(t)), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
            if (!there) Quiet("This recording isn't on the phone any more.")
            else if (at == At.ASK) {
                Say(env, Sentences.ASK)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayPart(env, clip, from, to, "Hear it again")
                    if (to < t.seconds) TextButton({ hear((to - Sentences.LEAD).coerceAtLeast(from)) }, Modifier.heightIn(min = 48.dp)) { Text(tr("The sentence goes on")) }
                }
            } else if (over) {
                Text(tr("That's the whole recording."), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge)
                Quiet(if (t.said.isEmpty()) "People here would say it the way you did." else if (Sentences.ready(t)) "Hear each pair once more. What's the difference? Then tell it again." else "Hear each pair once more. What's the difference?")
                TextButton({ change { it.copy(far = 0f) } }) { Text(tr("Go through it again")) }
            } else {
                Say(env, Sentences.HOW)
                if (playing) Text(clock(p.position), Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                else Quiet("Listen together. If you're alone, stop where you'd say it another way now.")
                if (p.on(clip) && p.failed) Quiet("This recording didn't play. Try again, or restart the app.")
            }
        }
        // While they listen, only the recording matters.
        if (at == At.HEAR && !playing) {
            Often(env, t, open)
            if (t.said.isNotEmpty()) Text(tr("Said another way"), style = MaterialTheme.typography.titleLarge)
            t.said.forEach { x -> key(x.n) { Beside(env, t, clip, x, there, { on -> change { Sentences.choose(it, x.n, on) } }, { quiet(); changing = x.n; at = At.OTHER }) { quiet(); env.voiceNote.delete(Sentences.file(t, x)); change { Sentences.drop(it, x.n) } } } }
            Quiet("What your helper records stays on this phone, and goes when you delete your own recording. What you write is in your backups too, so leave out names and anything private.")
        }
    }
}

/** What is listened to: on a tablet held sideways it stays in sight, with the writing or the list beside it. */
@Composable private fun Aside(content: @Composable ColumnScope.() -> Unit) = Look(1f) { Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), content = content) }

/** Plays the learner's own recording from one second to another. */
@Composable private fun PlayPart(env: Env, clip: Clip, from: Float, to: Float, label: String) {
    val p = env.clips
    val on = p.on(clip, from) && p.playing
    OutlinedButton({ env.speaker.stop(); env.voiceNote.stop(); if (on) p.stop() else p.play(clip, from, to) }, Modifier.heightIn(min = 48.dp)) {
        Icon(if (on) Icons.Filled.Stop else Icons.Filled.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(tr(if (on) "Stop" else label))
    }
}

/** What the learner said beside how a speaker says it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Beside(env: Env, t: Telling, clip: Clip, x: Sentence, there: Boolean, choose: (Boolean) -> Unit, edit: () -> Unit, drop: () -> Unit) = Panel {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(clock(x.from), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        IconButton(drop) { Icon(Icons.Filled.Close, tr("Remove")) }
    }
    if (there) PlayPart(env, clip, x.from, x.to, "Hear what I said")
    if (x.mine.isNotEmpty()) Written(x.mine)
    Theirs(env, t, x)
    if (x.why.isNotEmpty()) Text(x.why, style = MaterialTheme.typography.bodyMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.Center) {
        FilterChip(x.next, { choose(!x.next) }, { Text(tr("Say it like this next time")) }, enabled = x.next || Sentences.room(t) > 0)
        TextButton(edit) { Text(tr(if (x.mine.isEmpty() || x.theirs.isEmpty()) "Write it down" else "Change")) }
    }
}
/** How a speaker says [x], to hear or to read. */
@Composable internal fun Theirs(env: Env, t: Telling, x: Sentence) {
    val file = Sentences.file(t, x)
    if (x.voice > 0 && env.voiceNote.has(file)) PlayMine(env, file, "Hear how they say it")
    if (x.theirs.isNotEmpty()) Written(x.theirs)
}

/** Puts a speaker's version beside sentence [x]: spoken, written or both. [done] gets it, or null to leave things as they are. */
@OptIn(ExperimentalLayoutApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable private fun Version(env: Env, t: Telling, clip: Clip, x: Sentence, done: (Sentence?) -> Unit) {
    val v = env.voiceNote
    val kept = Sentences.file(t, x)
    var since by remember { mutableLongStateOf(0L) }
    /** How long the new recording is, or 0 before there is one. */
    var fresh by remember { mutableFloatStateOf(0f) }
    var failed by remember { mutableStateOf(false) }
    var mine by rememberSaveable { mutableStateOf(x.mine) }
    var theirs by rememberSaveable { mutableStateOf(x.theirs) }
    var why by rememberSaveable { mutableStateOf(x.why) }
    val old = x.voice > 0 && v.has(kept)
    env.phone.StayAwake(v.recording)
    fun stop() { if (!v.recording) return; failed = !v.stopRecording(); fresh = if (failed) 0f else ((now() - since) / 1000f).coerceAtLeast(Sentences.SHORT) }
    fun leave(s: Sentence?) { env.clips.stop(); v.stop(); done(s) }
    BackHandler { leave(null) }
    Page("How would they say it?", env, back = { leave(null) }, bottom = {
        if (v.recording) Primary("Stop recording", Icons.Filled.Stop) { stop() }
        else Primary("Keep it", enabled = fresh > 0 || old || theirs.isNotBlank()) {
            // Nothing is lost if the recording couldn't be kept: they stay here and can try again.
            if (fresh > 0 && !v.keep(THEIRS, kept)) { failed = true; fresh = 0f }
            else leave(x.copy(mine = mine, theirs = theirs, why = why, voice = if (fresh > 0) fresh else if (old) x.voice else 0f))
        }
    }) {
        Aside {
            Say(env, Sentences.SAY)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!v.recording) {
                    if (v.has(t.file)) PlayPart(env, clip, x.from, x.to, "Hear what I said")
                    OutlinedButton({ env.withMic { env.speaker.stop(); env.clips.stop(); v.delete(THEIRS); fresh = 0f; failed = !v.record(THEIRS); if (!failed) since = now() } }, Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Mic, null); Spacer(Modifier.width(8.dp)); Text(tr(if (fresh > 0 || old) "Record it again" else "Record your helper"))
                    }
                    if (fresh > 0 || old) PlayMine(env, if (fresh > 0) THEIRS else kept, "Hear how they say it")
                } else Text(tr("Recording…"), style = MaterialTheme.typography.titleLarge)
            }
            if (failed) Quiet(NOTHING_RECORDED)
        }
        Text(tr("Write it down too, if you like"), style = MaterialTheme.typography.titleMedium)
        Quiet("With both written down, the app can find the forms you often miss.")
        @Composable fun field(text: String, label: String, tag: String, set: (String) -> Unit) = OutlinedTextField(text, { set(it.take(Sentences.LETTERS)) }, Modifier.fillMaxWidth().testTag(tag), textStyle = freeText(), label = { Text(tr(label)) })
        field(mine, "What I said", "mine") { mine = it }
        field(theirs, "How they say it", "theirs") { theirs = it }
        field(why, "What's the difference?", "why") { why = it }
    }
}

/** The forms behind what went wrong here, once they've come up more than once, each with the real lines that need it. */
@Composable private fun Often(env: Env, t: Telling, open: (String) -> Unit) {
    val sets = env.content.real.forms
    val often = Sentences.often(env.store, t, sets.map { it.id }).mapNotNull { r -> sets.find { it.id == r.form }?.let { it to r } }.take(Telling.FIXES)
    if (often.isEmpty()) return
    Text(tr("This keeps coming up"), style = MaterialTheme.typography.titleLarge)
    often.forEach { (set, r) -> Entry(env.gist(set.title), null, tr("%d times so far. Hear how people use it.", r.times), false) { open("form:${set.id}") } }
}
