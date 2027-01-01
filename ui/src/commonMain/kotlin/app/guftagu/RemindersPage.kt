package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The iPhone's page for reminders, as Android's, with the kinds the app can plan: the daily reminder, phrase cards, the evening word and the weekly summary.
 * [allowed] is what the phone lets the app do; if it was refused, the page says how to turn them on, with [openSettings]. [changed] hears of each choice.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun RemindersPage(env: Env, allowed: Allowed, changed: () -> Unit, openSettings: () -> Unit) {
    val s = env.store
    // What a backup from another phone has on beyond these is kept, but counts for nothing here.
    val n = s.settings.nudges.only(Nudge.ON_IPHONE)
    fun set(f: (Nudges) -> Nudges) {
        // Lines to answer can't be chosen here, and stay as they are.
        s.update { it.copy(nudges = f(it.nudges).copy(offered = true)) }
        changed()
    }

    @Composable fun Kind(title: String, sub: String, on: Boolean, change: (Boolean) -> Unit, more: @Composable ColumnScope.() -> Unit = {}) = Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(tr(title), style = MaterialTheme.typography.titleMedium); Quiet(sub) }
            Switch(on, change, Modifier.padding(start = 12.dp))
        }
        if (on) more()
    }

    Page("Reminders", env) {
        if (allowed == Allowed.REFUSED) Panel(color = MaterialTheme.colorScheme.errorContainer) {
            Text(tr("Notifications are off for Guftagu, so reminders won't appear. Allow them in the phone's app settings."), style = MaterialTheme.typography.bodyLarge)
            Button(openSettings) { Text(tr("Open phone settings")) }
        }
        if (!n.any) Primary("Turn on the usual set") { set { it.withUsual(Nudge.ON_IPHONE) } }
        Kind("Daily reminder", "A nudge to practise, at the time you choose.", n.practice >= 0, { on -> set { it.copy(practice = if (on) 18 * 60 else -1) } }) {
            Stepper("Time", time(n.practice), { set { it.copy(practice = (it.practice + 1440 - 30) % 1440) } }, { set { it.copy(practice = (it.practice + 30) % 1440) } })
        }
        Kind("Phrase cards", "Cards you're due to review. See the meaning and mark them without opening the app.", n.phrases > 0, { on -> set { it.copy(phrases = if (on) 2 else 0) } }) {
            Stepper("Times a day", "${n.phrases}", { set { it.copy(phrases = maxOf(1, it.phrases - 1)) } }, { set { it.copy(phrases = minOf(6, it.phrases + 1)) } })
        }
        Kind("Keep the run going", "An evening word when a run of days is about to end.", n.streak, { on -> set { it.copy(streak = on) } })
        Kind("Weekly summary", "How the week went, on Sunday evening.", n.weekly, { on -> set { it.copy(weekly = on) } })
        Panel {
            Text(tr("On these days"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEachIndexed { i, d ->
                    val day = i + 1
                    FilterChip(day in n.days, { if (n.days != setOf(day)) set { it.copy(days = if (day in it.days) it.days - day else it.days + day) } }, { Text(tr(d)) })
                }
            }
            Quiet("A day off doesn't break your run of days.")
            Text(tr("Only between"), style = MaterialTheme.typography.titleMedium)
            Stepper("From", time(n.from * 60), { set { it.copy(from = maxOf(5, it.from - 1)) } }, { set { it.copy(from = minOf(it.to - 4, it.from + 1)) } })
            Stepper("Until", time(n.to * 60), { set { it.copy(to = maxOf(it.from + 4, it.to - 1)) } }, { set { it.copy(to = minOf(23, it.to + 1)) } })
            Quiet("The daily reminder comes at its own time.")
        }
        Quiet(tr("At most %d a day. Fewer when you've already practised, and fewer still if you're away for a while.", Planner.mostADay(n)))
    }
}

private fun time(minutes: Int) = clock(minutes.toFloat())

@Composable private fun Stepper(label: String, value: String, less: () -> Unit, more: () -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(tr(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    IconButton(less) { Icon(Icons.Filled.Remove, tr("Less")) }
    Text(value, style = MaterialTheme.typography.titleMedium)
    IconButton(more) { Icon(Icons.Filled.Add, tr("More")) }
}
