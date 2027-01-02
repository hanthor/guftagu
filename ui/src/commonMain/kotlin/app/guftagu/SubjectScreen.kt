package app.guftagu

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding

/** One subject the learner knows well (P3-13): people explaining it in their own words, then questions for a guide to ask about it. */
@Composable fun SubjectScreen(env: Env, subject: Subject, open: (String) -> Unit) = Page(env.gist(env.you(subject.title)), env) {
    Scripts(env.you(subject.title), env.store.settings)
    Text(tr("Hear people explain it"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    subject.clips.mapNotNull(env::clip).forEach { c -> Entry(c.title, null, (if (env.settings.urduOnly) "" else c.who + " · ") + clock(c.seconds), "clip:${c.id}" in env.store.finished, Pic(env, "voices")) { open("clip:${c.id}") } }
    Text(tr("Questions for a guide"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    Quiet("A guide can ask you these, or you can answer them alone.")
    subject.questions.forEach { q -> Panel { Scripts(env.you(q), env.store.settings, big = false) } }
    subject.topic?.let { i -> env.content.topics.getOrNull(i)?.let { t -> Entry("Speak about it at length", null, env.gist(env.you(t.line)), "topic:$i" in env.store.finished, Pic(env, "speaking")) { open("topic:$i") } } }
}
