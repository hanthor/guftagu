package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable private fun UnitProgress(env: Env, u: CourseUnit) = LinearProgressIndicator({ u.done(env.store.memory, env.store.past()).toFloat() / u.size() }, Modifier.fillMaxWidth().height(8.dp),
    color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})

/** The unit being worked on, for Today. */
@Composable fun UnitCard(env: Env, u: CourseUnit, open: (String) -> Unit) = Panel(color = MaterialTheme.colorScheme.primaryContainer, onClick = { open("unit:${u.id}") }) {
    Quiet(tr("Unit %d of %d", u.index + 1, env.content.course.size))
    Text(tr(u.title), style = MaterialTheme.typography.titleLarge)
    Text(tr(u.goal), style = MaterialTheme.typography.bodyMedium)
    UnitProgress(env, u)
}

/** All the units, in order. Any of them can be opened. */
@Composable fun CourseScreen(env: Env, open: (String) -> Unit) = Page("The whole course", env) {
    val s = env.store
    Teach(env, "course")
    Quiet("Work through it in order, or open whatever you need. New recordings join the units by themselves.")
    val now = Course.now(env.content, env.library, s)
    Entry("Where you are", null, tr("Phase %d: %s", s.settings.effectivePhase, tr(Phase.of(s.settings.effectivePhase).title)), false) { open("phase") }
    env.content.course.forEach { u ->
        val left = u.size() - u.done(s.memory, s.past())
        Panel(color = if (u == now) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface, onClick = { open("unit:${u.id}") }) {
            Text("${u.index + 1}. ${tr(u.title)}", style = MaterialTheme.typography.titleMedium)
            Quiet(tr("From Phase %d", Curriculum.unitEntryPhase(u.id, env.content.metadata)))
            Quiet(u.goal)
            UnitProgress(env, u)
            if (left == 0) Quiet("Finished")
        }
    }
}

@Composable fun UnitScreen(env: Env, u: CourseUnit, open: (String) -> Unit) = Page(u.title, env) {
    val s = env.store; val c = env.content
    fun done(key: String) = key in s.finished
    Teach(env, "unit")
    Text(tr(u.goal), style = MaterialTheme.typography.bodyLarge)
    UnitProgress(env, u)
    val now = Course.now(c, env.library, s)
    if (u.done(s.memory, s.past()) == u.size()) Quiet("Finished. Come back to it whenever you like.")
    else if (u == now) Quiet("This is the unit you're working on. Today takes its practice from here.")
    else Primary("Work on this unit") { s.update { it.copy(unit = u.id) } }

    if (u.phrases.isNotEmpty()) Entry("Phrases", null, tr("Met %d of %d", u.met(s.memory), u.phrases.size), u.met(s.memory) == u.phrases.size) { open("phrases:${u.id}") }
    c.dialogues.filter { it.id in u.talks }.forEach { d -> Entry(d.title, if (env.settings.showUr) d.ur else null, d.sub, done("talk:${d.id}")) { open("talk:${d.id}") } }
    u.speaking.forEach { i -> Entry(env.gist(env.you(c.topics[i].line)), null, tr("Speak at length"), done("topic:$i")) { open("topic:$i") } }
    c.stories.filter { it.id in u.stories }.forEach { d -> Entry(d.title, if (env.settings.showUr) d.ur else null, d.sub, done("story:${d.id}")) { open("story:${d.id}") } }

    Text(tr("Real voices"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
    val aim = env.aim
    env.clipsBuiltIn.filter { it.id in u.clips }.forEach { Voice(env, it, open, aim) }
    val more = u.recordings(env.library)
    val fresh = more.filter { !done("clip:${it.id}") }
    Course.set(fresh, aim, s.past(), s.day(), 3).forEach { Voice(env, it, open, aim) }
    if (more.isNotEmpty()) Entry("All recordings on this theme", null, tr("%d heard of %d library recordings on this theme", more.size - fresh.size, more.size), false) { open("library:${u.id}") }
    else if (u.topics.isNotEmpty()) Entry("Get more recordings", null, tr("Real people from Lucknow, Delhi, Hyderabad and beyond, on themes like this one"), false) { open("places") }
    c.shows.filter { it.id in u.shows }.forEach { w ->
        Text(tr("Out in the world"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
        Entry(w.title, null, tr(w.sub), done("show:${w.id}")) { open("show:${w.id}") }
    }
}
