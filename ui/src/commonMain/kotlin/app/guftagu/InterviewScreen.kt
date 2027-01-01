package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** All but those that go step by step, which have pages of their own; see [EventsScreen] and [FamiliarScreen]. */
private fun guides(env: Env) = env.content.interviews.filter { !it.stepped }

@Composable fun InterviewsEntry(env: Env, open: (String) -> Unit) {
    val all = guides(env)
    if (all.isEmpty()) return
    val done = all.count { "interview:${it.id}" in env.store.finished }
    val sub = if (done > 0) tr("Finished: %d of %d", done, all.size) else tr("Guided memories, tours, and field listening")
    Entry("Interviews & walk-of-life tours", null, sub, done == all.size, Pic(env, "friends")) { open("interviews") }
}

@Composable fun InterviewsListScreen(env: Env, open: (String) -> Unit) {
    val all = guides(env)
    val s = env.store
    Page("Interviews & walk-of-life tours", env) {
        Quiet("Choose what to hear about from someone who speaks the language: real memories, work or everyday places.")
        val groups = listOf(
            "Shared memories" to all.filter { it.phase == 3 },
            InterviewKind.WORK.label to all.filter { it.kind == InterviewKind.WORK },
            "Walk-of-life tours" to all.filter { it.kind == InterviewKind.GRAND_TOUR || it.kind == InterviewKind.MINI_TOUR },
            "Lists of life" to all.filter { it.kind == InterviewKind.LISTS },
            "Observation & gaps" to all.filter { it.kind == InterviewKind.OBSERVE },
        )
        groups.forEach { (heading, list) ->
            if (list.isNotEmpty()) {
                Text(tr(heading), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
                if (heading == InterviewKind.WORK.label) Quiet(WORK_SUB)
                if (heading == InterviewKind.LISTS.label) LifeListsEntry(env, open)
                if (list.first().kind == InterviewKind.OBSERVE) NoticingEntry(env, open)
                list.forEach { g ->
                    Entry(
                        env.gist(g.line),
                        null,
                        if (g.kind == InterviewKind.WORK) "" else tr(g.kind.label),
                        "interview:${g.id}" in s.finished,
                    ) { open("interview:${g.id}") }
                }
            }
        }
    }
}

/** What a day in someone's work is for, under its heading. */
private const val WORK_SUB = "Pick someone whose work you often see. First ask about the whole day, then about smaller and smaller parts of it."

@Composable private fun Asked(env: Env, lines: List<Line>) = lines.forEach { l ->
    Panel {
        Scripts(l, env.store.settings, big = false)
        Listen(env, l)
    }
}

@Composable fun InterviewScreen(env: Env, guide: InterviewGuide, open: (String) -> Unit) {
    val s = env.store
    var note by rememberSaveable { mutableStateOf("") }
    Page(env.gist(guide.line), env, bottom = {
        Primary("Mark finished") {
            s.finish("interview:${guide.id}")
            if (note.isNotBlank()) {
                val nextId = (s.talks.keys.maxOrNull() ?: 0) + 1
                s.talked(Talk(nextId, s.day(), "interview:${guide.id}", note.trim(), ""))
            }
            env.back()
        }
    }) {
        Quiet(tr(guide.kind.label))
        Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Scripts(guide.line, s.settings)
            Listen(env, guide.line)
        }
        if (guide.before.isNotEmpty()) {
            Text(tr("Before you begin"), style = MaterialTheme.typography.titleMedium)
            Asked(env, guide.before)
        }
        if (guide.asks.isEmpty()) {
            Text(tr("Questions to ask"), style = MaterialTheme.typography.titleMedium)
            Asked(env, guide.questions)
        } else guide.byAsk.forEach { (ask, lines) ->
            Text(tr(ask.label), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            Quiet(ask.sub)
            Asked(env, lines)
        }
        if (guide.after.isNotEmpty()) {
            Text(tr(if (guide.asks.isEmpty()) "Follow-up probes" else "To hear more about anything they say"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            Asked(env, guide.after)
        }
        OutlinedButton({ open("studio:record") }, Modifier.fillMaxWidth()) {
            Text(tr("Record in Studio"))
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(300) },
            label = { Text(tr("What stood out? (optional)")) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
