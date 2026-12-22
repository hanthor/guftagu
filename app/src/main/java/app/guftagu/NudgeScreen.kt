package app.guftagu

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.EXTRA_APP_PACKAGE
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect

@OptIn(ExperimentalLayoutApi::class)
@Composable fun NudgeScreen(env: Env) {
    val context = LocalContext.current
    val s = env.store
    val n = s.settings.nudges
    val reminder = remember { Reminder(context) }
    var allowed by remember { mutableStateOf(true) }
    var empty by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) { allowed = reminder.allowed(); onPauseOrDispose {} }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = reminder.allowed() }
    fun phoneSettings() = context.startActivity(Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName))
    fun set(f: (Nudges) -> Nudges) {
        s.update { it.copy(nudges = f(it.nudges).copy(offered = true)) }
        reminder.schedule()
        if (!reminder.allowed() && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Composable fun Kind(kind: Nudge, sub: String, on: Boolean, change: (Boolean) -> Unit, more: @Composable ColumnScope.() -> Unit = {}) = Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(tr(kind.title), style = MaterialTheme.typography.titleMedium); Quiet(sub) }
            Switch(on, change, Modifier.padding(start = 12.dp))
        }
        if (on) {
            more()
            if (kind != Nudge.STREAK) TextButton({ reminder.channels(); empty = !reminder.show(kind) }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show me one now")) }
            if (kind == Nudge.PHRASE && empty) Quiet("Nothing is due")
        }
    }

    Page("Reminders", env) {
        if (!allowed) Panel(color = MaterialTheme.colorScheme.errorContainer) {
            Text(tr("Notifications are off for Guftagu, so reminders won't appear. Allow them in the phone's app settings."), style = MaterialTheme.typography.bodyLarge)
            Button({ phoneSettings() }) { Text(tr("Open phone settings")) }
        }
        if (n.practice < 0 && !n.streak && n.phrases == 0 && !n.message && !n.weekly) Primary("Turn on the usual set") { set { Nudges.ON.copy(days = it.days, from = it.from, to = it.to) } }
        Kind(Nudge.PRACTICE, "What's waiting today, with a button to start and one to be asked again in an hour.", n.practice >= 0, { on -> set { it.copy(practice = if (on) 18 * 60 else -1) } }) {
            Stepper("Time", time(n.practice), { set { it.copy(practice = (it.practice + 1440 - 30) % 1440) } }, { set { it.copy(practice = (it.practice + 30) % 1440) } })
        }
        Kind(Nudge.PHRASE, "Cards you're due to review. See the meaning and mark them without opening the app.", n.phrases > 0, { on -> set { it.copy(phrases = if (on) 2 else 0) } }) {
            Stepper("Times a day", "${n.phrases}", { set { it.copy(phrases = maxOf(1, it.phrases - 1)) } }, { set { it.copy(phrases = minOf(6, it.phrases + 1)) } })
        }
        Kind(Nudge.MESSAGE, "Someone says something to you once a day. Write back in the notification, then see a good answer.", n.message, { on -> set { it.copy(message = on) } })
        Kind(Nudge.STREAK, "An evening word when a run of days is about to end.", n.streak, { on -> set { it.copy(streak = on) } })
        Kind(Nudge.WEEKLY, "How the week went, on Sunday evening.", n.weekly, { on -> set { it.copy(weekly = on) } })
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
        OutlinedButton({ reminder.channels(); phoneSettings() }, Modifier.fillMaxWidth()) { Text(tr("Sounds and pop-ups")) }
    }
}

private fun time(minutes: Int) = clock(minutes.toFloat())

@Composable private fun Stepper(label: String, value: String, less: () -> Unit, more: () -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(tr(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    IconButton(less) { Icon(Icons.Filled.Remove, tr("Less")) }
    Text(value, style = MaterialTheme.typography.titleMedium)
    IconButton(more) { Icon(Icons.Filled.Add, tr("More")) }
}
