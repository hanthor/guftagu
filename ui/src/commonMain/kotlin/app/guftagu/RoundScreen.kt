package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** What the learner made of one answer beside those before it. The first has nothing to be set beside. */
private val FIRST = listOf("I got the gist", "I got a little", "I got lost")
private val NEXT = listOf("Much the same as before", "Something different", "I got lost")

/** The card for it, on Today and in the Library. */
@Composable fun RoundCard(env: Env, r: Round, open: (String) -> Unit) = Panel(color = MaterialTheme.colorScheme.primaryContainer) {
    Text(tr("One question, several voices"), style = MaterialTheme.typography.titleMedium)
    Text(env.gist(env.you(r.prompt.line)), style = MaterialTheme.typography.bodyLarge)
    Quiet(tr("%d people answer it, and then you do.", r.clips.size) + " " + length(r))
    Button({ open(r.key) }) { Text(tr("Listen to them")) }
}
@Composable private fun length(r: Round) = tr("About %d min", maxOf(1, ((r.clips.sumOf { it.seconds.toDouble() } * 1.5 + 60) / 60).toInt()))

/** Every question that can be played now. */
@Composable fun RoundsScreen(env: Env, open: (String) -> Unit) = Page("One question, several voices", env) {
    val all = remember(env.library) { Rounds.all(env.content, env.library, env.aim) }
    Quiet("Several people answer the same question. The words come round again, so each one is easier than the last. Then you answer it yourself.")
    if (all.isEmpty()) { Quiet("There aren't enough answers at your level on this phone yet. More recordings will bring some."); Entry("Get more recordings", null, tr("Places and downloads"), false) { open("places") } }
    all.forEach { r -> Entry(env.gist(env.you(r.prompt.line)), null, tr("%d voices", r.clips.size) + " · " + length(r), r.key in env.store.finished) { open(r.key) } }
}

/** Several people on one question, one after another; then the words they shared; then the learner's own answer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun RoundScreen(env: Env, id: String, open: (String) -> Unit) {
    val s = env.store; val p = env.clips
    // Settled on opening, so that nothing changes under the learner as they go.
    val r = remember { Rounds.all(env.content, env.library, env.aim).find { it.prompt.id == id } }
    if (r == null) { Page("One question, several voices", env) { Quiet(if (env.packs.loaded) "These recordings aren't on the phone any more." else "One moment…") }; return }
    val line = env.you(r.prompt.line)
    val shared = remember { r.shared(env.content.common) }
    var at by rememberSaveable { mutableIntStateOf(-1) }
    var talking by rememberSaveable { mutableStateOf(false) }
    var heard by remember { mutableStateOf(false) }
    var made by remember { mutableIntStateOf(-1) }
    var shown by remember { mutableStateOf(false) }
    if (talking) { TellScreen(env, null, open, r.prompt, shared); return }
    DisposableEffect(Unit) { onDispose { p.stop() } }
    CountTime(s, at, 300)
    fun go(n: Int) { p.stop(); env.speaker.stop(); at = n; heard = false; made = -1; shown = false; if (n == r.clips.size) s.finish(r.key) }
    LaunchedEffect(at) {
        if (at < 0) env.teach("round") { if (env.teaching) env.speaker.say(line, after = true) }
        else r.clips.getOrNull(at)?.let { if (env.teaching) p.play(it) { heard = true } }
    }
    val clip = r.clips.getOrNull(at)
    Page("One question, several voices", env, (at + 1f) / (r.clips.size + 1), bottom = {
        when {
            at < 0 -> Primary("Listen to the first") { go(0) }
            clip != null -> {
                if (!shown) OutlinedButton({ shown = true }, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = heard || p.failed) { Text(tr("Show me the words")) }
                Primary(if (at < r.clips.lastIndex) "Next voice" else "That's everyone", enabled = made >= 0 || p.failed) { go(at + 1) }
            }
            else -> {
                Primary("Answer it yourself", Icons.Filled.Mic) { talking = true }
                TextButton(env.back, Modifier.fillMaxWidth()) { Text(tr("Not now")) }
            }
        }
    }) {
        when {
            at < 0 -> {
                Panel { Scripts(line, s.settings); Listen(env, line) }
                Text(tr("%d people answer this. Listen for what each of them says, and don't worry about every word.", r.clips.size), style = MaterialTheme.typography.bodyLarge)
                Quiet("They were asked it in more formal words. The answers are real, so expect restarts and slips.")
            }
            clip != null -> {
                Text(tr("Voice %d of %d", at + 1, r.clips.size), style = MaterialTheme.typography.titleLarge)
                Quiet(who(clip) + " · " + tr(clip.sub))
                Text(env.gist(line), style = MaterialTheme.typography.bodyLarge)
                PlayBar(env, clip) { heard = true }
                if (!heard) TextButton({ heard = true }) { Text(tr("Skip ahead")) }
                else {
                    Text(tr(if (at == 0) "What did you catch?" else "Beside the others, what did they say?"), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { (if (at == 0) FIRST else NEXT).forEachIndexed { i, l -> FilterChip(made == i, { made = i }, { Text(tr(l)) }) } }
                    if (made == 2 && !shown) Quiet("Play it once more, slower if you like. Then look at the words.")
                }
                if (shown) clip.segments.forEach { seg -> SegmentText(env, clip, seg, true) { env.speaker.stop(); p.play(clip, seg.start, seg.end) } }
            }
            else -> {
                Text(tr("What would you say?"), style = MaterialTheme.typography.titleLarge)
                Panel { Scripts(line, s.settings); Listen(env, line) }
                if (shared.isNotEmpty()) {
                    Text(tr("Words more than one of them used"), style = MaterialTheme.typography.titleMedium)
                    Quiet("Hold a word to see what it means or to keep it. Use one or two of them if they fit.")
                    shared.chunked(2).forEach { two -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { two.forEach { w -> Panel(Modifier.weight(1f)) { Scripts(w, s.settings, big = false) } }; if (two.size == 1) Spacer(Modifier.weight(1f)) } }
                }
                Text(tr("Hear one again"), style = MaterialTheme.typography.titleMedium)
                r.clips.forEachIndexed { i, c -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(tr("Voice %d of %d", i + 1, r.clips.size), style = MaterialTheme.typography.bodyLarge); Quiet(who(c) + " · " + clock(c.seconds)) }
                    TextButton({ env.speaker.stop(); if (p.on(c) && p.playing) p.stop() else p.play(c) }) { Text(tr(if (p.on(c) && p.playing) "Stop" else "Play")) }
                } }
            }
        }
    }
}
