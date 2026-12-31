package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

/** Finds where a newcomer should start, by the same checks that learners take before moving up. Marks nothing as done or heard. */
@Composable fun PlacementScreen(env: Env, done: () -> Unit = env.back) {
    val s = env.store
    val session = remember { PlacementSession(s.settings.effectivePhase) }
    var level by remember { mutableStateOf(session.current) }

    val current = level
    if (current == null) {
        val rec = session.placedPhase()
        val ph = Phase.of(rec)
        Page("Check by ear", env, progress = 1f, bottom = {
            Primary(tr("Start at Level %d", rec)) {
                PlacementCheck.apply(s, rec)
                done()
            }
            TextButton(done, Modifier.fillMaxWidth()) { Text(tr("Skip — start here")) }
        }) {
            Text(tr("Here's a good starting place for you."), style = MaterialTheme.typography.headlineSmall)
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Text(tr("We recommend Level %d: %s", ph.number, tr(ph.title)), style = MaterialTheme.typography.titleLarge)
                Quiet(ph.summary)
            }
            Quiet("We won't mark any lessons or recordings as done.")
        }
        return
    }
    key(current) {
        Check(env, current - 1, "Check by ear", progress = session.done / PlacementSession.MOST.toFloat(), most = PlacementCheck.ROUNDS, skip = {
            TextButton({ s.update { it.copy(placed = true) }; env.clips.stop(); done() }, Modifier.fillMaxWidth()) { Text(tr("Skip — start here")) }
        }) { level = session.record(it.passed) }
    }
}
