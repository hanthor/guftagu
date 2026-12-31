package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The way in to what stands in for a helper. */
@Composable internal fun AloneEntry(env: Env, open: (String) -> Unit) =
    Entry("Learning on your own", null, tr("What takes the place of a helper at your level"), false) { open(Alone.PAGE) }

/** For somebody asked to sit down with a helper who has none: from then on nothing that takes two is put forward. */
@Composable internal fun NobodyButton(env: Env, open: (String) -> Unit) =
    TextButton({ env.speaker.stop(); env.store.update { it.copy(alone = true) }; open(Alone.PAGE) }, Modifier.fillMaxWidth()) { Text(tr("I have nobody to practise with")) }

/** For a learner without a helper: where their level leads, what stands in for a helper on the way, and how to look for people. */
@Composable fun AloneScreen(env: Env, open: (String) -> Unit) = Page("Learning on your own", env) {
    val s = env.store; val set = s.settings; val phase = Phase.of(set.effectivePhase)
    Text(tr("You can get through every level without a helper. Some things take another road."), style = MaterialTheme.typography.bodyLarge)
    if (set.alone) Quiet("Today leaves out what takes two people.")
    else OutlinedButton({ s.update { it.copy(alone = true) } }, Modifier.fillMaxWidth()) { Text(tr("I have nobody to practise with")) }
    Text(tr("Level %d: %s", phase.number, tr(phase.title)), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    Alone.end(phase.number)?.let { end -> Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr("You're through this level when"), style = MaterialTheme.typography.titleMedium)
        Text(env.gist(end), style = MaterialTheme.typography.bodyLarge)
    } }
    OutlinedButton({ open("phase:${phase.number}") }, Modifier.fillMaxWidth()) { Text(tr("See the activities")) }
    Text(tr("In place of a helper"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    Alone.standIns(phase.number, set.listenOnly).forEach { i -> key(i.route) { Entry(i.name, null, env.gist(i.why), false) { open(i.route) } } }
    Text(tr("Find people to talk to"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    Quiet("Nothing here replaces people. One person, half an hour a week, already changes a lot.")
    MeetingEntry(env, open)
    if (set.alone) OutlinedButton({ s.update { it.copy(alone = false) }; open(TOGETHER) }, Modifier.fillMaxWidth()) { Text(tr("I've found someone to practise with")) }
}
