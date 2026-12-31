package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable fun SprintsEntry(env: Env, open: (String) -> Unit) {
    val active = Sprints.activeDomain(env.store.sprint)
    val done = env.store.finished.keys.count { it.startsWith("sprint:") }
    val sub = if (done > 0) tr("Sprints finished: %d", done) else tr(active.title)
    Entry("Focus sprints & lifestyle", null, sub, false, Pic(env, "world")) { open("sprints") }
}

/** Phase 6 Needs Matrix, Stage A -> B domain sprint tracker, and 90-day lifestyle check-in. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun SprintScreen(env: Env, open: (String) -> Unit) {
    val s = env.store
    val state = s.sprint
    val ranked = Sprints.ranked(state)
    val active = Sprints.activeDomain(state)
    val today = s.day()
    val lastCheckin = s.finished["un6:checkin"]
    val doneCount = s.finished.keys.count { it.startsWith("sprint:") }

    var expandedId by rememberSaveable { mutableStateOf("") }
    var gapDraft by rememberSaveable(state.gapNote) { mutableStateOf(state.gapNote) }
    var habitDraft by rememberSaveable(state.habit) { mutableStateOf(state.habit) }

    Page("Focus sprints & lifestyle", env) {
        Text(tr("What do you need most?"), style = MaterialTheme.typography.titleLarge)
        Quiet("Rate real-life domains by how often you meet them, how much they matter, and your current comfort.")

        ranked.forEach { (domain, rating) ->
            val isExpanded = expandedId == domain.id
            val isActive = active.id == domain.id
            Panel(color = if (isActive) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(tr(domain.title), style = MaterialTheme.typography.titleMedium)
                        Quiet(tr("Priority score: %d", rating.priority))
                    }
                    TextButton({ expandedId = if (isExpanded) "" else domain.id }) {
                        Text(tr(if (isExpanded) "Hide" else "Rate"))
                    }
                }
                if (isExpanded) {
                    Text(tr("Frequency"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { n ->
                            FilterChip(rating.freq == n, {
                                val next = state.ratings + (domain.id to rating.copy(freq = n))
                                s.saveSprint(state.copy(ratings = next))
                            }, { Text("$n") })
                        }
                    }
                    Text(tr("Importance"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { n ->
                            FilterChip(rating.imp == n, {
                                val next = state.ratings + (domain.id to rating.copy(imp = n))
                                s.saveSprint(state.copy(ratings = next))
                            }, { Text("$n") })
                        }
                    }
                    Text(tr("Current comfort"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { n ->
                            FilterChip(rating.skill == n, {
                                val next = state.ratings + (domain.id to rating.copy(skill = n))
                                s.saveSprint(state.copy(ratings = next))
                            }, { Text("$n") })
                        }
                    }
                    OutlinedButton({
                        s.saveSprint(state.copy(activeDomain = domain.id))
                        expandedId = ""
                    }, Modifier.fillMaxWidth()) { Text(tr("Focus on this domain")) }
                }
            }
        }

        Text(tr("Two-stage sprint"), style = MaterialTheme.typography.titleLarge)
        Panel {
            Text(tr(active.title), style = MaterialTheme.typography.titleMedium)
            if (doneCount > 0) Quiet(tr("Sprints finished: %d", doneCount))
            Text(tr("Stage A: Listen & collect"), style = MaterialTheme.typography.titleSmall)
            Sprints.STAGE_A_STEPS.forEachIndexed { idx, label ->
                val checked = idx in state.stageA
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked, { on ->
                        val next = if (on) state.stageA + idx else state.stageA - idx
                        s.saveSprint(state.copy(activeDomain = active.id, stageA = next))
                    })
                    Text(tr(label), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(tr("Stage B: Retell & tighten"), style = MaterialTheme.typography.titleSmall)
            Sprints.STAGE_B_STEPS.forEachIndexed { idx, label ->
                val checked = idx in state.stageB
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked, { on ->
                        val next = if (on) state.stageB + idx else state.stageB - idx
                        s.saveSprint(state.copy(activeDomain = active.id, stageB = next))
                    })
                    Text(tr(label), style = MaterialTheme.typography.bodyMedium)
                }
            }
            OutlinedTextField(
                value = gapDraft,
                onValueChange = { gapDraft = it.take(240); s.saveSprint(state.copy(gapNote = gapDraft)) },
                label = { Text(tr("Recurring gaps to work on")) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Primary("Finish sprint") {
                s.finish("sprint:${active.id}")
                gapDraft = ""
                s.saveSprint(state.copy(activeDomain = active.id, stageA = emptySet(), stageB = emptySet(), gapNote = ""))
            }
        }

        Text(tr("Living in the language"), style = MaterialTheme.typography.titleLarge)
        WeekEntry(env, open)
        Panel {
            val status = if (lastCheckin == null) tr("No check-in logged yet.") else tr("Last check-in: %d days ago", (today - lastCheckin).toInt())
            Quiet(status)
            if (Sprints.checkinDue(s.finished, today)) Quiet("Time for a gentle check-in on your everyday habits.")
            OutlinedTextField(
                value = habitDraft,
                onValueChange = { habitDraft = it.take(240); s.saveSprint(state.copy(habit = habitDraft)) },
                label = { Text(tr("Everyday habit in Hindi or Urdu")) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton({
                s.finish("un6:checkin")
                s.saveSprint(state.copy(habit = habitDraft.trim()))
            }, Modifier.fillMaxWidth()) { Text(tr("Log 90-day check-in")) }
        }
    }
}
