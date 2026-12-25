package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private fun shelved(env: Env) = Shelf.all(env.clipsBuiltIn + env.library + env.privateLibrary.clips, env.store)

/** The way in to the shelf, once there's something on it. */
@Composable fun ShelfEntry(env: Env, open: (String) -> Unit) {
    val n = remember(env.library, env.privateLibrary.clips.size, env.store.finished.toMap()) { shelved(env).size }
    if (n >= Shelf.FEWEST) Entry("Your listening shelf", null, tr("What you've already worked through, one after another"), false) { open("shelf") }
}

/** Recordings the learner knows, played one after another with nothing to do. Leaving the page stops them; locking the phone doesn't, where the phone can carry on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ShelfScreen(env: Env) {
    val s = env.store; val run = env.shelf
    // Settled on opening, so that nothing changes under the learner while it plays.
    val all = remember { shelved(env) }
    var minutes by rememberSaveable { mutableIntStateOf(Shelf.LENGTHS[0]) }
    var turn by rememberSaveable { mutableIntStateOf(0) }
    val mix = remember(minutes, turn) { if (all.isEmpty()) emptyList() else Shelf.mix(all, s, minutes, turn) }
    DisposableEffect(Unit) { onDispose { run.stop() } }
    // Something else in the app or on the phone may have stopped the sound.
    LaunchedEffect(run.on, env.clips.playing) { if (run.on && !env.clips.playing) run.pause() }
    fun play(act: () -> Unit) { env.speaker.stop(); env.phone.carry(run); act() }
    if (mix.isEmpty()) { Page("Your listening shelf", env) { Quiet(if (env.packs.loaded) "Nothing is here yet. Finish a few recordings first." else "One moment…") }; return }
    val now = run.clip.takeIf { run.list == mix && !run.over }
    Page("Your listening shelf", env, bottom = {
        if (now == null) Primary(if (run.over) "Play them again" else "Start listening", Icons.Filled.PlayArrow) { s.finish("shelf"); play { run.start(mix) } }
        else {
            Primary(if (run.on) "Pause" else "Carry on") { if (run.on) run.pause() else play(run::play) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ play(run::back) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Text(tr("Go back")) }
                OutlinedButton({ play(run::next) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Text(tr("Skip")) }
            }
        }
    }) {
        if (now != null) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Quiet(tr("%d of %d", run.at + 1, mix.size))
            Text(called(now), style = MaterialTheme.typography.titleLarge)
            Quiet(who(now) + " · " + tr(now.sub))
            LinearProgressIndicator({ (run.position / now.seconds).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(8.dp),
                color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})
        } else {
            if (run.over) Text(tr("That's the whole mix."), style = MaterialTheme.typography.titleLarge)
            Text(tr("These are yours already, so just listen. Walk, cook or rest, and let the words come round again."), style = MaterialTheme.typography.bodyLarge)
        }
        Quiet(if (env.phone.carries) "You can lock the phone and it plays on. Going back to another page stops it." else "Keep this page open while you listen.")
        // With less than the shortest mix on it, there is nothing to choose.
        if (now == null && all.sumOf { it.seconds.toDouble() } > Shelf.LENGTHS[0] * 60) {
            Text(tr("How long?"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Shelf.LENGTHS.forEach { m -> FilterChip(minutes == m, { minutes = m; run.stop() }, { Text(tr("%d min", m), Modifier.padding(vertical = 10.dp)) }) } }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("In this mix"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (now == null && mix.size < all.size) TextButton({ turn++; run.stop() }) { Text(tr("Another mix")) }
        }
        val length = mix.sumOf { it.seconds.toDouble() }
        if (length < minutes * 45) Quiet("Your shelf is still short. It grows with each recording you finish.")
        mix.forEachIndexed { i, c -> Panel(color = if (c == now) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, onClick = { play { if (run.list == mix) run.go(i) else run.start(mix, i) } }) {
            Text(called(c), style = MaterialTheme.typography.titleMedium)
            val ago = (s.day() - s.finished.getValue("clip:${c.id}")).toInt()
            Quiet(clock(c.seconds) + " · " + when (ago) { 0 -> tr("Heard today"); 1 -> tr("Heard yesterday"); else -> tr("Heard %d days ago", ago) })
        } }
    }
}
