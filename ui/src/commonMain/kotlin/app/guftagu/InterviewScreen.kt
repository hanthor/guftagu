package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** All but the everyday events, which have a page of their own; see [EventsScreen]. */
private fun guides(env: Env) = env.content.interviews.filter { it.kind != InterviewKind.ROUTINE }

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
        Quiet("Pick a guide to listen to real memories, work, or everyday spaces with someone who speaks the language.")
        val groups = listOf(
            "Shared memories" to all.filter { it.phase == 3 },
            "Walk-of-life tours" to all.filter { it.kind == InterviewKind.GRAND_TOUR || it.kind == InterviewKind.MINI_TOUR },
            "Lists of life" to all.filter { it.kind == InterviewKind.LISTS },
            "Observation & gaps" to all.filter { it.kind == InterviewKind.OBSERVE },
        )
        groups.forEach { (heading, list) ->
            if (list.isNotEmpty()) {
                Text(tr(heading), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
                list.forEach { g ->
                    Entry(
                        env.gist(g.line),
                        null,
                        tr(g.kind.label),
                        "interview:${g.id}" in s.finished,
                    ) { open("interview:${g.id}") }
                }
            }
        }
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
        Text(tr("Questions to ask"), style = MaterialTheme.typography.titleMedium)
        guide.questions.forEach { q ->
            Panel {
                Scripts(q, s.settings, big = false)
                Listen(env, q)
            }
        }
        if (guide.probes.isNotEmpty()) {
            Text(tr("Follow-up probes"), style = MaterialTheme.typography.titleMedium)
            guide.probes.forEach { p ->
                Panel {
                    Scripts(p, s.settings, big = false)
                    Listen(env, p)
                }
            }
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
