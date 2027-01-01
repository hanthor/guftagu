package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The activities of one level in order, with what is done ([Road]). Every level's page is open at any time, and the check at the end is an offer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun PathScreen(env: Env, level: Phase, open: (String) -> Unit) = Page(tr("Level %d: %s", level.number, tr(level.title)), env) {
    val s = env.store; val here = s.settings.effectivePhase == level.number
    val tally = Tally(env.content, env.library, s)
    val road = Road.of(level.number, tally).filter { env.gathers || it.step.page(tally) != RECORDINGS }
    val next = if (here) Road.next(road) else null
    Quiet(level.canDo)
    if (Road.finished(road)) Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(tr("You've done what's here to do alone."), style = MaterialTheme.typography.titleMedium)
        if (here && level.number < 6 && !PhaseEngine.snoozed(s, level.number + 1)) {
            Quiet("Move on when you like, or stay. Everything here stays open.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (LevelCheck.possible(env.content, env.library, s, level.number)) Button({ open("check:${level.number}") }) { Text(tr("Take the short check")) }
                else Button({ PhaseEngine.moveUp(s, level.number + 1) }) { Text(tr("Move up")) }
                TextButton({ PhaseEngine.snooze(s, level.number + 1) }) { Text(tr("Stay here a bit longer")) }
            }
        }
    }
    Quiet("A tick means you've done enough of something to go on. There's more of each, and any order is fine.")
    road.forEach { m -> StepEntry(env, m, m === next) { open(m.step.page(tally)) } }
    if (s.settings.alone && road.any { it.step.helper }) AloneEntry(env, open)
    RateEntry(env, open)
    Text(tr("Other levels"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Phase.entries.filter { it != level }.forEach { p -> OutlinedButton({ open("phase:${p.number}") }) { Text(tr("Level %d", p.number)) } }
    }
}

@Composable internal fun StepEntry(env: Env, m: RoadMark, next: Boolean, open: () -> Unit) =
    Panel(color = if (next) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, onClick = open) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Thumb(env, m.step.picture)
            Column(Modifier.weight(1f)) {
                if (next) Text(tr("Next"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(tr(m.step.title), style = MaterialTheme.typography.titleMedium)
                Quiet(m.step.sub)
                val notes = listOfNotNull(tr("With a guide").takeIf { m.step.helper }, tr("Only if you'd like to").takeIf { m.step.free }, tr("Finished: %d of %d", m.n, m.step.enough).takeIf { m.n > 0 && !m.enough })
                if (notes.isNotEmpty()) Text(notes.joinToString(" · "), style = MaterialTheme.typography.labelLarge)
            }
            if (m.enough) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(start = 12.dp).size(20.dp), MaterialTheme.colorScheme.secondary)
        }
    }
