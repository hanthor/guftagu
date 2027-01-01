package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** The way in to the commands done alone. */
@Composable fun CommandEntry(env: Env, open: (String) -> Unit) {
    val all = env.content.routines
    if (all.isEmpty()) return
    val done = all.count { it.key in env.store.finished }
    Entry("Hear it and do it", null, if (done == 0) tr("Stand, sit, open, close: a voice says it, and you do it.") else tr("Finished: %d of %d", done, all.size), done == all.size, Pic(env, all.first().cover)) { open(Routine.KIND) }
}

/** Every routine, in order. None is locked: the order is advice. */
@Composable fun CommandListScreen(env: Env, open: (String) -> Unit) = Page("Hear it and do it", env) {
    LaunchedEffect(Unit) { env.told = null }
    Quiet("On your own, and on your feet. There's nothing to read or say.")
    env.content.routines.forEach { r -> Entry(r.title, null, tr(r.sub), r.key in env.store.finished, Pic(env, r.cover)) { open(r.key) } }
}

/** The pictures of one command, in the order in which things are done. What is not to be done is pale, with a cross over it. */
@Composable private fun Deeds(env: Env, c: Command, modifier: Modifier = Modifier) = Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    c.deeds.forEachIndexed { n, d ->
        val label = if (d.not) tr("Picture %d: not this", n + 1) else tr("Picture %d", n + 1)
        Box(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
            Picture(env, d.picture, Modifier.fillMaxWidth().aspectRatio(1.5f).alpha(if (d.not) 0.45f else 1f))
            if (d.not) Icon(Icons.Filled.Close, null, Modifier.size(72.dp), MaterialTheme.colorScheme.error)
        }
    }
}

/** How long the picture stays after the pause, before the next command. */
private const val LOOK = 3500L

/** One routine, hands free: the voice says it, there's time to do it, and then the picture shows what it was. [CommandRun] decides what comes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun CommandScreen(env: Env, routine: Routine) {
    val s = env.store; val all = env.content.routines
    val seed = rememberSaveable(routine.id) { Random.nextInt() }
    val back = remember(routine.id, seed) { routine.back(all, s, seed) }
    var answers by rememberSaveable(routine.id) { mutableStateOf("") }
    val run = remember(routine.id, answers) { CommandRun.replay(back, routine.commands, seed, answers) }
    val step = run.step
    var going by rememberSaveable(routine.id) { mutableStateOf(false) }
    var begun by rememberSaveable(routine.id) { mutableStateOf(false) }
    var longer by rememberSaveable(routine.id) { mutableStateOf(false) }
    /** Whether the picture has been shown for this step. */
    var seen by rememberSaveable(routine.id, answers) { mutableStateOf(false) }
    var again by remember { mutableIntStateOf(0) }
    val shown = step != null && (step.showing || seen)
    fun next(did: Boolean) { env.speaker.stop(); answers += if (did) '1' else '0' }

    LaunchedEffect(routine.id) { env.told = null }
    LaunchedEffect(routine.id, answers, begun) { if (begun) step?.let { s.meet(PictureBook.of(it)) } }
    LaunchedEffect(routine.id, answers, going, longer, again) {
        if (step == null || !going) return@LaunchedEffect
        if (!seen) {
            env.clips.stop()
            if (env.speaker.audible) suspendCancellableCoroutine<Unit> { said -> env.speaker.teach(step.command.line) { if (said.isActive) said.resume(Unit) } }
            delay(step.command.seconds * if (longer) 2000L else 1000L)
        }
        if (!step.showing) { seen = true; delay(LOOK) }
        next(true)
    }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    env.phone.StayAwake(going && step != null)
    CountTime(s, answers, 60)

    Page(routine.title, env, if (begun) run.progress else null, bottom = {
        when {
            step == null -> Primary("Finish") { env.speaker.stop(); routine.keep(s, env.content.common, env.aim.words, run.known, run.missed); env.back() }
            !begun -> Primary("Start") { begun = true; going = true }
            going -> Primary("Pause") { going = false; env.speaker.stop() }
            else -> Primary("Carry on") { going = true }
        }
    }) {
        if (step == null) {
            Text(tr("You did %d of %d by ear", routine.commands.count { it in run.known }, routine.commands.size), style = MaterialTheme.typography.titleLarge)
            Quiet("Tap a picture to hear it again.")
            var words by rememberSaveable { mutableStateOf(false) }
            FilterChip(words, { words = !words }, { Text(tr("Show the words")) })
            routine.commands.forEach { c -> Panel(onClick = { env.clips.stop(); env.speaker.say(c.line) }) { Deeds(env, c); if (words || !env.speaker.audible) Scripts(c.line, env.settings, big = false) } }
        } else if (!begun) {
            Look(1.5f) { Picture(env, routine.cover, Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(16.dp))) }
            Text(tr("Listen, and do it."), style = MaterialTheme.typography.titleLarge)
            Quiet("Put the phone where you can hear it and see it. A new command comes with its picture. After that, do it when you hear it, and the picture follows.")
            val ready = remember(routine.id) { routine.ready(all, s) }
            if (ready.isNotEmpty()) Panel { Text(tr("Have ready"), style = MaterialTheme.typography.titleMedium); ready.forEach { Text(tr(it)) } }
            if (back.isNotEmpty()) Quiet("What you did last time comes back first.")
        } else {
            Text(tr(if (step.showing) "Listen, watch, and do the same" else if (shown) "This is what it was" else "Listen, and do it."), style = MaterialTheme.typography.titleLarge)
            // The place of the picture is kept, so that the buttons stay where they are.
            Look(1.5f) { if (shown) Deeds(env, step.command) else Surface(Modifier.fillMaxWidth().aspectRatio(1.5f), RoundedCornerShape(16.dp), MaterialTheme.colorScheme.secondaryContainer) {} }
            if (!env.speaker.audible) Scripts(step.command.line, env.settings)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (env.speaker.audible) FilledTonalButton({ seen = false; going = true; again++ }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) }
                if (!shown) OutlinedButton({ env.speaker.stop(); seen = true; again++ }) { Text(tr("Show the picture")) }
                if (shown && !step.showing) OutlinedButton({ next(false) }) { Text(tr("Not yet")) }
                OutlinedButton({ next(true) }) { Text(tr("Next")) }
            }
            FilterChip(longer, { longer = !longer }, { Text(tr("More time to move")) })
        }
    }
}
