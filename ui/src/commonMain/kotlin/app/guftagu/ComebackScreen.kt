package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val GOING = "Getting going again"

/** What Today has for somebody back after a long break: first the question, and then the session they're at. */
@Composable internal fun ComebackCard(env: Env, open: (String) -> Unit) { val s = env.store; val run = s.restart
    if (Comeback.due(s)) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr("It's been a while. What can you still follow?"), style = MaterialTheme.typography.titleMedium)
        Text(tr("A short check by ear finds where to start again, and six sessions get you going."), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ open(Comeback.PAGE) }) { Text(tr("Let's see")) }
            TextButton({ Comeback.later(s) }) { Text(tr("Not now")) }
        }
    } else if (run != null && !run.over) Entry(GOING, null, tr("Finished: %d of %d", run.at - 1, Comeback.COUNT), false, Pic(env, "welcome")) { open(Comeback.PAGE) }
}

/** For somebody who comes back after a long break: what they can still follow, where to start, and the sessions to get going again ([Comeback]). */
@Composable fun ComebackScreen(env: Env, open: (String) -> Unit) {
    val s = env.store
    var asking by rememberSaveable { mutableStateOf(s.restart == null || Comeback.due(s)) }
    if (asking) FollowStill(env) { asking = false } else GoingAgain(env, open) { asking = true }
}

/** What they say they can still follow, the checks that settle it, and the level to start from. Nothing changes until they choose to start. */
@Composable private fun FollowStill(env: Env, done: () -> Unit) {
    val s = env.store; val was = s.settings.effectivePhase
    var says by rememberSaveable { mutableIntStateOf(0) }
    var checks by remember { mutableStateOf<PlacementSession?>(null) }
    var level by remember { mutableStateOf<Int?>(null) }
    /** Where they'd start, and whether the checks say so. */
    var start by rememberSaveable { mutableIntStateOf(0) }
    var heard by rememberSaveable { mutableStateOf(false) }

    val c = checks; val now = level
    if (c != null && now != null) {
        key(now) { Check(env, now - 1, Comeback.TITLE, progress = c.far, most = PlacementCheck.ROUNDS, skip = {
            TextButton({ env.clips.stop(); env.speaker.stop(); checks = null; level = null }, Modifier.fillMaxWidth()) { Text(tr("Stop the check")) }
        }) { level = c.record(it.passed); if (level == null) { start = c.placedPhase(); heard = true; checks = null } } }
        return
    }
    if (start > 0) {
        fun go(n: Int) { Comeback.start(s, n); done() }
        val ph = Phase.of(start)
        Page(Comeback.TITLE, env, bottom = {
            Primary(tr("Start at Level %d", start)) { go(start) }
            if (was != start) TextButton({ go(was) }, Modifier.fillMaxWidth()) { Text(tr("Start at Level %d, where I was", was)) }
        }, back = { start = 0 }) {
            if (heard) Text(tr("Here's a good starting place for you."), style = MaterialTheme.typography.headlineSmall)
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Text(tr("Level %d: %s", ph.number, tr(ph.title)), style = MaterialTheme.typography.titleLarge)
                Quiet(ph.summary)
            }
            if (start < was) Text(tr("It's below where you were. What you knew comes back faster than it came, and nothing you did is lost."), style = MaterialTheme.typography.bodyLarge)
            Panel {
                Text(tr("Sounding fluent can hide a small vocabulary"), style = MaterialTheme.typography.titleMedium)
                Text(tr("With few words, you use each of them often, and talking soon feels easy. The words you're missing don't show, not even to you."), style = MaterialTheme.typography.bodyLarge)
                Text(tr("So listen more than you talk, and find out about every word you don't know."), style = MaterialTheme.typography.bodyLarge)
            }
        }
        return
    }
    Page(Comeback.TITLE, env, bottom = {
        Primary("Check by ear", enabled = says > 0) { checks = Comeback.checks(says).also { level = it.current } }
        if (says > 0) TextButton({ start = says; heard = false }, Modifier.fillMaxWidth()) { Text(tr("Go on without the check")) }
    }) {
        Text(tr("Welcome back. What can you still follow?"), style = MaterialTheme.typography.headlineSmall)
        Quiet("Choose what fits today, not what fitted before. A few things to listen to then show whether it's so.")
        Phase.entries.forEach { p -> Pick(says == p.number, p.canDo, "") { says = p.number } }
    }
}

/** The session they're at: something to remember, to take in and to use. */
@Composable private fun GoingAgain(env: Env, open: (String) -> Unit, ask: () -> Unit) {
    val s = env.store; val run = s.restart ?: return; val tally = Tally(env.content, env.library, s)
    // Back from what was opened here.
    LaunchedEffect(Unit) { Comeback.returned(tally) }
    fun go(x: Again) { Comeback.open(x.id, s); open(x.page) }
    if (run.over) { Page(GOING, env, progress = 1f, bottom = { Primary("Back to today", onClick = env.back); TextButton(ask, Modifier.fillMaxWidth()) { Text(tr("Check again what I can follow")) } }) {
        Text(tr("That's all six. You're going again."), style = MaterialTheme.typography.headlineSmall)
        Text(tr("From now on Today carries on from here. Little and often keeps it: a few minutes on most days do more than a long evening now and then."), style = MaterialTheme.typography.bodyLarge)
        Entry("Where you are", null, tr("Level %d of 6", s.settings.effectivePhase), false) { open("phase") }
    }; return }
    val parts = Comeback.parts(run, tally); val next = parts.firstOrNull { it.id !in run.did }
    Page(GOING, env, progress = (run.at - 1 + run.did.size / 3f) / Comeback.COUNT, bottom = {
        if (next != null) Primary(if (run.did.isEmpty()) "Begin" else "Continue") { go(next) }
        if (run.did.isNotEmpty()) TextButton({ Comeback.end(s) }, Modifier.fillMaxWidth()) { Text(tr("Leave the rest and end it here")) }
    }) {
        if (run.at > 1 && run.did.isEmpty()) Text(tr("Session %d is done. Here's the next one, for now or for another day.", run.at - 1), style = MaterialTheme.typography.titleMedium)
        Quiet(tr("This is session %d of %d. Do it in one go, or a little at a time.", run.at, Comeback.COUNT))
        parts.forEach { x -> val done = x.id in run.did
            Panel(color = if (x === next) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, onClick = { go(x) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Thumb(env, x.picture)
                    Column(Modifier.weight(1f)) {
                        Text(tr(stage(x.stage)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(tr(x.title), style = MaterialTheme.typography.titleMedium)
                        Quiet(x.sub)
                    }
                    if (done) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(start = 12.dp).size(20.dp), MaterialTheme.colorScheme.secondary)
                }
                // Some of these end without a mark of their own.
                if (x === next) TextButton({ Comeback.did(x.id, tally) }, contentPadding = PaddingValues(0.dp)) { Text(tr("I've done this")) }
            }
        }
        TextButton(ask, Modifier.fillMaxWidth()) { Text(tr("Check again what I can follow")) }
    }
}
