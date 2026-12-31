package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** The way in to the first words. */
@Composable fun PointEntry(env: Env, open: (String) -> Unit) {
    val all = env.content.pointing
    if (all.isEmpty()) return
    val done = PointPack.done(all, env.store).size
    Entry("First words, one at a time", null, if (done == 0) tr("Two pictures to begin with. Another joins when you know them by ear.") else tr("Finished: %d of %d", done, all.size), done == all.size, Pic(env, all.first().cover)) { open(PointPack.KIND) }
}

/** Every pack, in order. None is locked: the order is advice. */
@Composable fun PointListScreen(env: Env, open: (String) -> Unit) = Page("First words, one at a time", env) {
    LaunchedEffect(Unit) { env.told = null }
    Quiet("Listen, and tap the picture. There's nothing to read or say.")
    env.content.pointing.forEach { p -> Entry(p.title, null, tr(p.sub), p.key in env.store.finished, Pic(env, p.cover)) { open(p.key) } }
    val met = PointPack.met(env.content.pointing, env.store).size
    if (met > 0) Entry("Your picture words", null, tr("Pictures: %d", met), false) { open(PointPack.BOOK) }
}

/** One picture to tap. [marked] when it is the one being named. */
@Composable private fun Tile(env: Env, i: PointItem, label: String, marked: Boolean, modifier: Modifier, tap: () -> Unit) = Surface(
    onClick = tap, modifier = modifier.semantics { contentDescription = label }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = if (marked) BorderStroke(3.dp, MaterialTheme.colorScheme.secondary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Box {
        Picture(env, i.picture, Modifier.fillMaxWidth().aspectRatio(1.5f))
        if (marked) Icon(Icons.Filled.Check, null, Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp), MaterialTheme.colorScheme.secondary)
    }
}

/** A session with one pack: [PointRun] decides what comes, and this page shows and says it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun PointScreen(env: Env, pack: PointPack) {
    val s = env.store
    val seed = rememberSaveable(pack.id) { Random.nextInt() }
    val order = remember(pack.id, seed) { pack.order(PointPack.done(env.content.pointing, s), seed) }
    var taps by rememberSaveable(pack.id) { mutableStateOf("") }
    val run = remember(order, taps) { PointRun.replay(order, seed, taps.split(' ').filter { it.isNotEmpty() }) }
    val step = run.step
    var helper by rememberSaveable(pack.id) { mutableStateOf(false) }
    // Without a voice there is nothing to hear, so the words have to be seen.
    val mute = !env.speaker.audible && !helper

    fun speak(line: Line) { env.clips.stop(); env.speaker.say(line) }

    LaunchedEffect(pack.id) { env.told = null }
    LaunchedEffect(pack.id, taps, helper) { if (step != null && !helper && env.speaker.audible) speak(step.say) }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, taps, 90)

    Page(pack.title, env, run.progress, bottom = {
        if (step == null) Primary("Finish") { env.speaker.stop(); pack.keep(s, env.content.common, env.aim.words, run.known, run.missed); env.back() }
    }) {
        if (step == null) {
            Text(tr("You found %d of %d by ear", run.known.size, order.size), style = MaterialTheme.typography.headlineSmall)
            Quiet("Tap a picture to hear it again.")
            PictureWords(env, order)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!helper, { helper = false }, { Text(tr("Solo")) })
                FilterChip(helper, { helper = true; env.speaker.stop() }, { Text(tr("With a helper")) })
            }
            Text(tr(if (step.naming) "Listen, then tap this picture" else "Which one is it?"), style = MaterialTheme.typography.titleLarge)
            if (helper) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Quiet("Say this aloud, then let them tap the picture.")
                Text(step.say.read(if (env.settings.hindiFirst) "hi" else "ur"), style = MaterialTheme.typography.titleLarge)
            }
            if (mute) Scripts(step.say, env.settings)
            if (!mute) FilledTonalButton({ speak(step.say) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) }
            step.board.chunked(2).forEachIndexed { row, pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEachIndexed { col, i ->
                        Tile(env, i, tr("Picture %d", row * 2 + col + 1), step.naming && i == step.item, Modifier.weight(1f)) { if (!step.naming || i == step.item) taps = "$taps ${i.picture}".trim() }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Pictures that say their names when tapped. The words are shown only when asked for. */
@Composable private fun PictureWords(env: Env, items: List<PointItem>) {
    var shown by rememberSaveable { mutableStateOf(false) }
    val lines = remember(items) { items.map { it.name() } }
    val playing = env.speaker.playing
    var all by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    FilledTonalButton({ env.clips.stop(); all = true; env.speaker.sayAll(lines) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Play all")) }
    FilterChip(shown, { shown = !shown }, { Text(tr("Show the words")) })
    items.chunked(2).forEachIndexed { row, pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            pair.forEachIndexed { col, i ->
                val n = row * 2 + col
                Column(Modifier.weight(1f)) {
                    Tile(env, i, tr("Picture %d", n + 1), all && playing == n, Modifier.fillMaxWidth()) { env.clips.stop(); all = false; env.speaker.say(lines[n]) }
                    if (shown || !env.speaker.audible) Scripts(i.line, env.settings, big = false)
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** Every picture met so far, in the order it was met, to listen through and point along with. */
@Composable fun PointedScreen(env: Env, open: (String) -> Unit) = Page("Your picture words", env) {
    val met = remember(env.store.finished.toMap()) { PointPack.met(env.content.pointing, env.store) }
    LaunchedEffect(Unit) { env.told = null }
    if (met.isEmpty()) {
        Quiet("The pictures you've learned by ear will be here.")
        Entry("First words, one at a time", null, "", false) { open(PointPack.KIND) }
    } else {
        Quiet("Listen, and point at each picture as you hear it.")
        PictureWords(env, met)
    }
}
