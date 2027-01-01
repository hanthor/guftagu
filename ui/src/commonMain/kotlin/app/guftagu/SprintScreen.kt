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
    Entry("Focus sprints & lifestyle", null, tr(active.title), false, Pic(env, "world")) { open("sprints") }
}

/** What the learner needs most, with a way from there to a few weeks on it ([Weeks]), and the 90-day lifestyle check-in. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun SprintScreen(env: Env, open: (String) -> Unit) {
    val s = env.store
    val state = s.sprint
    val ranked = Sprints.ranked(state)
    val active = Sprints.activeDomain(state)
    val today = s.day()
    val lastCheckin = s.finished["un6:checkin"]

    var expandedId by rememberSaveable { mutableStateOf("") }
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

        WeeksEntry(env, open)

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
