package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Six-phase plain-language Roadmap (Rule P1: zero hour counts or fluency promises; Rule P6: qualitative progress).
 * Lets the learner toggle listening-only mode, pin/unpin a phase manually, run the ear check, or jump to the 13 units.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun PhaseScreen(env: Env, open: (String) -> Unit) = Page("Where you are", env) {
    val s = env.store
    val set = s.settings
    val status = remember(s.day(), s.finished.size, s.heard.size, set) { PhaseEngine.status(env.content, env.library, s) }
    val current = status.current
    val spec = Spectrum.of(set.effectiveSpectrum)

    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr("Level %d: %s", current.number, tr(current.title)), style = MaterialTheme.typography.headlineSmall)
        Text(tr(current.summary), style = MaterialTheme.typography.bodyLarge)
        Quiet(spec.label)
        if (set.effectiveSpeakPhase < current.number) {
            Quiet(tr("Listening-only") + " · " + tr("Level %d: %s", set.effectiveSpeakPhase, tr(Phase.of(set.effectiveSpeakPhase).title)))
        }
        Button({ open("phase:${current.number}") }) { Text(tr("See the activities")) }
        // The first two levels wait for enough listening, so there Today offers the check. From the third on, someone may be ready long before their record shows it.
        if (current.number in 3..LevelCheck.LAST && !PhaseEngine.snoozed(s, current.number + 1) && LevelCheck.possible(env.content, env.library, s, current.number)) {
            Text(tr("Think you're ready for the next level?"), style = MaterialTheme.typography.titleMedium)
            OutlinedButton({ open("check:${current.number}") }) { Text(tr("Take the short check")) }
        }
        if (set.phasePinned) {
            TextButton({ s.update { it.copy(phasePinned = false) } }, contentPadding = PaddingValues(0.dp)) {
                Text(tr("Let the app move you up automatically"))
            }
        }
    }

    val hasAny = status.booksDone > 0 || status.watchDone > 0 || status.storiesDone > 0 || status.talksDone > 0 || status.clipsDone > 0
    if (hasAny) Panel {
        if (status.booksDone > 0) Fact("Picture books heard", "${status.booksDone}")
        if (status.watchDone > 0) Fact("Beginner videos watched", "${status.watchDone}")
        if (status.storiesDone > 0) Fact("Stories finished", "${status.storiesDone}")
        if (status.talksDone > 0) Fact("Conversations practised", "${status.talksDone}")
        if (status.clipsDone > 0) Fact("Real recordings finished", "${status.clipsDone}")
        status.longestSeconds?.let { Fact("Longest real clip", clock(it)) }
    }

    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Listening-only start"), style = MaterialTheme.typography.titleMedium)
                Quiet("Just listen and understand at first, with no speaking or flashcard drills on Today. Everything stays open in the Library.")
            }
            Switch(set.listenOnly, { on -> s.update { it.copy(listenOnly = on) } }, Modifier.padding(start = 12.dp))
        }
    }

    OutlinedButton({ open("placement") }, Modifier.fillMaxWidth()) { Text(tr("Check by ear")) }
    Entry(Comeback.TITLE, null, tr(Comeback.SUB), false, Pic(env, "welcome")) { open(Comeback.PAGE) }

    Phase.entries.forEach { p ->
        val here = p == current
        Panel(
            color = if (here) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Level %d: %s", p.number, tr(p.title)), style = MaterialTheme.typography.titleMedium)
                    Quiet(p.canDo)
                    Quiet(p.summary)
                }
                if (here) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(start = 8.dp), MaterialTheme.colorScheme.secondary)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!here) TextButton({ open("phase:${p.number}") }) { Text(tr("See the activities")) }
                if (!here) TextButton({ s.update { it.withPhase(p.number, pinned = true) } }) {
                    Text(tr("Jump to this level"))
                }
            }
        }
    }

    Quiet("No app replaces real people. Practise with friends, family, or a guide whenever you can.")
}
