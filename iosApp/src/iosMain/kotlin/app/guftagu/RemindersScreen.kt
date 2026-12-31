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
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationWillEnterForegroundNotification

/**
 * The iPhone's page for reminders, as Android's, with the kinds the app can plan: the daily reminder, the evening word and the weekly summary.
 * [notify] asks for the phone's permission once the learner has chosen reminders; if it was refused, the page says how to turn them on.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun RemindersScreen(env: Env, notify: Notify) {
    val s = env.store
    // What a backup from another phone has on beyond these is kept, but counts for nothing here.
    val n = s.settings.nudges.only(Nudge.ON_IPHONE)
    var allowed by remember { mutableStateOf(Allowed.GRANTED) }
    fun check() = notify.allowed { allowed = it }
    LaunchedEffect(Unit) { check() }
    // The learner may have changed it in the phone's settings.
    DisposableEffect(Unit) {
        val watch = NSNotificationCenter.defaultCenter.addObserverForName(UIApplicationWillEnterForegroundNotification, null, NSOperationQueue.mainQueue) { check() }
        onDispose { NSNotificationCenter.defaultCenter.removeObserver(watch) }
    }
    fun set(f: (Nudges) -> Nudges) {
        // Phrase cards and lines to answer can't be chosen here, and stay as they are.
        s.update { it.copy(nudges = f(it.nudges).copy(offered = true)) }
        notify.mayAsk { check() }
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
            Button({ openPhoneSettings() }) { Text(tr("Open phone settings")) }
        }
        if (!n.any) Primary("Turn on the usual set") { set { Nudges.ON.only(Nudge.ON_IPHONE).copy(days = it.days, from = it.from, to = it.to) } }
        Kind("Daily reminder", "A nudge to practise, at the time you choose.", n.practice >= 0, { on -> set { it.copy(practice = if (on) 18 * 60 else -1) } }) {
            Stepper("Time", time(n.practice), { set { it.copy(practice = (it.practice + 1440 - 30) % 1440) } }, { set { it.copy(practice = (it.practice + 30) % 1440) } })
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
