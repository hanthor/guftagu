package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Time to think of what a word meant before the next line starts. */
private const val THINK = 3000L

/** The way in, once enough words have been kept. */
@Composable fun TrackEntry(env: Env, open: (String) -> Unit) {
    if (env.store.kept.size < Track.FEWEST) return
    val n = Track.words(env.store).size
    Entry("Words that shrink away", null, if (n == 0) tr("Every word is easy now") else tr("Hear them in real lines, and take out each one as it gets easy"), n == 0) { open("track") }
}

/** Kept words, one real line after another, round and round. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun TrackScreen(env: Env) {
    val s = env.store; val p = env.clips
    var fill by remember { mutableIntStateOf(0) }
    val loaded = env.packs.loaded
    // Settled on opening, so that a word taken out can be put back.
    val track by produceState<Track?>(null, fill, loaded) {
        if (!loaded) return@produceState
        val words = Track.words(s); val clips = env.clipsBuiltIn + env.library; val aim = Ladder.aim(env.content, env.library, s); val turn = s.day().toInt()
        val resurfacedIds = words.filter { s.easy(it.id) != null }.map { it.id }.toSet()
        value = Track(withContext(slowly) { Track.fill(words, env::source, { Examples.elsewhere(it, clips, env.content.common, aim.words, turn) }, resurfacedIds) })
    }
    val t = track
    DisposableEffect(Unit) { onDispose { p.stop() } }
    if (t == null) { Page("Words that shrink away", env) { Quiet("One moment…") }; return }
    var on by remember(t) { mutableStateOf(false) }
    var begun by remember(t) { mutableStateOf(false) }
    var again by remember(t) { mutableIntStateOf(0) }
    var heard by remember(t, t.turn, again) { mutableStateOf(false) }
    var open by remember(t, t.turn) { mutableStateOf(false) }
    val w = t.now
    val away = env.asked.isNotEmpty()
    CountTime(s, t.turn, 60)
    LaunchedEffect(t, t.turn, on, again) { if (on && w != null) { env.speaker.stop(); w.from.run { p.play(clip, segment.start, segment.end) { heard = true } } } }
    // With the words on screen there is reading to do, so it waits.
    val over = heard || p.failed
    LaunchedEffect(t, t.turn, on, over, open, away) { if (on && over && !open && !away) { delay(THINK); t.next() } }
    fun easy() { p.stop(); w?.let { s.easy(it.kept.id, true); s.finish("track") }; t.easy() }
    fun back(x: InLine) { s.easy(x.kept.id, false); t.back(x) }

    Page("Words that shrink away", env, if (begun) t.out.size.toFloat() / maxOf(1, t.out.size + t.left.size) else null, bottom = {
        when {
            w == null && t.out.isEmpty() -> {}
            w == null -> {
                if (Track.words(s).isNotEmpty()) Primary("More of my words") { fill++ }
                TextButton(env.back, Modifier.fillMaxWidth()) { Text(tr("Finish")) }
            }
            !begun -> Primary("Start listening") { begun = true; on = true }
            else -> {
                Primary("Easy now, take it out") { easy() }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ on = !on; if (!on) p.stop() }, Modifier.weight(1f).heightIn(min = 50.dp)) { Text(tr(if (on) "Pause" else "Carry on")) }
                    OutlinedButton({ p.stop(); on = true; t.next() }, Modifier.weight(1f).heightIn(min = 50.dp)) { Text(tr("Next")) }
                }
            }
        }
    }) {
        env.phone.StayAwake(on && w != null)
        if (w == null && t.out.isEmpty()) {
            if (Track.words(s).isNotEmpty()) Quiet("Nobody says the words left in the recordings on this phone. More recordings may bring some.")
            else {
                Text(tr("You've called every word easy."), style = MaterialTheme.typography.titleLarge)
                Quiet("Keep more words as you listen and read, or go through these again.")
                OutlinedButton({ s.kept.keys.toList().forEach { s.easy(it, false) }; fill++ }) { Text(tr("Put them all back")) }
            }
        } else if (w == null) {
            Text(tr("The track is empty!"), style = MaterialTheme.typography.headlineSmall)
            Quiet("You understood each of these in real talk. They still come back in Recall.")
        } else if (!begun) {
            Text(tr(if (t.left.size == 1) "One word you kept, in a line somebody really said." else "%d words you kept, each in a line somebody really said.", *(if (t.left.size == 1) emptyArray() else arrayOf<Any>(t.left.size))), style = MaterialTheme.typography.bodyLarge)
            Text(tr("They go round and round. When you catch a word and know it at once, take it out. Go on until none are left, today or another day."), style = MaterialTheme.typography.bodyLarge)
        } else {
            Quiet(if (t.left.size == 1) "The last one" else tr("%d words left", t.left.size))
            if (w.resurfaced) Quiet(if (w.sameSpeakerFallback) "Back after a break (same voice for now)." else "Back after a break — check if you still catch it.")
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Quiet(who(w.from.clip))
                if (p.failed) Quiet("This recording can't be played.")
                if (open) {
                    Scripts(w.kept.word, s.settings, english = false)
                    MeaningSteps(env, w.kept.word, w.kept.line, all = true, here = w.from.segment.line == w.kept.line)
                    HorizontalDivider()
                    CompositionLocalProvider(LocalSaid provides w.from) { Scripts(w.from.segment.line, s.settings, big = false, english = false, mark = Examples.spot(w.from.segment.line.ur, w.kept.word.ur)) }
                } else Text(tr("Which of your words is in this line?"), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ on = true; again++ }) { Text(tr("Hear it again")) }
                    if (!open) OutlinedButton({ if (w.resurfaced) s.easy(w.kept.id, false); open = true }) { Text(tr("Show the word")) }
                }
            }
        }
        if (t.out.isNotEmpty()) {
            Text(tr("Taken out"), style = MaterialTheme.typography.titleMedium)
            t.out.asReversed().forEach { x -> Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Scripts(x.kept.word, s.settings, big = false, english = false) }
                TextButton({ back(x) }) { Text(tr("Put it back")) }
            } }
        }
    }
}
