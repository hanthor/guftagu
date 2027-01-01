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

private fun shelved(env: Env) = Shelf.all(env.clipsBuiltIn + env.library + env.privateLibrary.clips, env.store, env.content, env.privateLibrary.stories, env.speaker.audible)

/** The way in to the shelf, once there's something on it. */
@Composable fun ShelfEntry(env: Env, open: (String) -> Unit) {
    val n = remember(env.library, env.privateLibrary.stories.toList(), env.store.finished.toMap(), env.speaker.audible) { shelved(env).size }
    if (n >= Shelf.FEWEST) Entry("Your listening shelf", null, tr("What you've already worked through, one after another"), false) { open("shelf") }
}

/** What the learner has worked through, recorded or read by the phone's voice, played one after another with nothing to do. Leaving the page stops them; locking the phone doesn't, where the phone can carry on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ShelfScreen(env: Env) {
    val s = env.store; val run = env.shelf
    // Settled on opening, so that nothing changes under the learner while it plays.
    val all = remember { shelved(env) }
    var minutes by rememberSaveable { mutableIntStateOf(Shelf.LENGTHS[0]) }
    var turn by rememberSaveable { mutableIntStateOf(0) }
    val drawn = remember(minutes, turn) { if (all.isEmpty()) emptyList() else Shelf.mix(all, s, minutes, turn) }
    val mix = remember(drawn) { drawn.map { it.clip } }
    DisposableEffect(Unit) { onDispose { run.stop() } }
    // Something else in the app or on the phone may have stopped the sound.
    LaunchedEffect(run.on, run.sounding) { if (run.on && !run.sounding) run.pause() }
    fun play(act: () -> Unit) { env.speaker.stop(); env.phone.carry(run); act() }
    if (mix.isEmpty()) { Page("Your listening shelf", env) { Quiet(if (env.packs.loaded) "Nothing is here yet. What you finish listening to will come here." else "One moment…") }; return }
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
        if (now == null && all.sumOf { it.clip.seconds.toDouble() } > Shelf.LENGTHS[0] * 60) {
            Text(tr("How long?"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Shelf.LENGTHS.forEach { m -> FilterChip(minutes == m, { minutes = m; run.stop() }, { Text(tr("%d min", m), Modifier.padding(vertical = 10.dp)) }) } }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("In this mix"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (now == null && mix.size < all.size) TextButton({ turn++; run.stop() }) { Text(tr("Another mix")) }
        }
        val length = mix.sumOf { it.seconds.toDouble() }
        if (length < minutes * 45) Quiet("Your shelf is still short. It grows with everything you finish listening to.")
        drawn.forEachIndexed { i, (c, day) -> Panel(color = if (c == now) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, onClick = { play { if (run.list == mix) run.go(i) else run.start(mix, i) } }) {
            Text(called(c), style = MaterialTheme.typography.titleMedium)
            val ago = (s.day() - day).toInt()
            Quiet(tr(c.sub) + " · " + clock(c.seconds) + " · " + when (ago) { 0 -> tr("Heard today"); 1 -> tr("Heard yesterday"); else -> tr("Heard %d days ago", ago) })
        } }
    }
}

/** The way in to [Flow], from the level where there are recordings to follow. */
@Composable fun FlowEntry(env: Env, open: (String) -> Unit) {
    if (env.settings.effectivePhase >= Flow.LEVEL && (env.clipsBuiltIn.isNotEmpty() || env.library.isNotEmpty()))
        Entry(Flow.NAME, null, tr("Recordings at your level, one after another, until you stop"), false) { open("flow") }
}

/** One button, then recording after recording. Leaving the page stops them; locking the phone doesn't, where the phone can carry on. */
@Composable fun FlowScreen(env: Env, open: (String) -> Unit) {
    val s = env.store; val run = env.shelf
    // Settled on opening and on each new start, so that nothing changes under the learner while it plays.
    var round by remember { mutableIntStateOf(0) }
    val queue = remember(round, env.packs.loaded) { Flow.queue(env.clipsBuiltIn + env.library, env.content, s) }
    DisposableEffect(Unit) { onDispose { run.stop() } }
    LaunchedEffect(run.on, run.sounding) { if (run.on && !run.sounding) run.pause() }
    fun play(act: () -> Unit) { env.speaker.stop(); env.phone.carry(run); act() }
    if (queue.isEmpty()) { Page(Flow.NAME, env) { Quiet(if (env.packs.loaded) "Nothing at your level is here yet. Get more recordings from the Library." else "One moment…") }; return }
    val now = run.clip.takeIf { run.name == Flow.NAME && !run.over }
    Page(Flow.NAME, env, bottom = {
        if (now == null) Primary("Start listening", Icons.Filled.PlayArrow) { play { run.start(queue, name = Flow.NAME, ended = s::played) } }
        else {
            Primary(if (run.on) "Pause" else "Carry on") { if (run.on) run.pause() else play(run::play) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ play(run::back) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Text(tr("Go back")) }
                OutlinedButton({ play(run::next) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Text(tr("Skip")) }
            }
        }
    }) {
        if (now != null) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(called(now), style = MaterialTheme.typography.titleLarge)
            Quiet(who(now) + " · " + tr(now.sub))
            LinearProgressIndicator({ (run.position / now.seconds).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(8.dp),
                color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})
        } else {
            if (run.over && run.name == Flow.NAME) { Text(tr("That's everything at your level for now."), style = MaterialTheme.typography.titleLarge); TextButton({ run.stop(); round++ }) { Text(tr("Start over")) } }
            Text(tr("Nothing to answer. Press start and let people talk; stop whenever you like."), style = MaterialTheme.typography.bodyLarge)
        }
        if (s.finished[Flow.ITEM] == s.day()) Quiet("That's today's listening. Carry on as long as you like.")
        val minutes = s.listened / 60
        if (minutes > 0) Quiet(if (minutes < 60) tr("You've listened here for %d min.", minutes) else tr("You've listened here for %d h %d min.", minutes / 60, minutes % 60))
        val left = queue.sumOf { it.seconds.toDouble() } / 60
        Quiet(tr("%d recordings are waiting, %d min in all.", queue.size, left.toInt()))
        if (now == null && left < 30 && env.downloads.left.isNotEmpty()) OutlinedButton({ open("places") }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Get more recordings")) }
        Quiet(if (env.phone.carries) "You can lock the phone and it plays on. Going back to another page stops it." else "Keep this page open while you listen.")
    }
}
