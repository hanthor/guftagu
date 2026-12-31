package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp

@Composable fun FilmsEntry(env: Env, open: (String) -> Unit) {
    val done = Films.all.count { it.key in env.store.finished }
    Entry("Watch a film together", null, if (done > 0) tr("Finished: %d of %d", done, Films.all.size) else tr("Films and serials, one scene at a time"), done == Films.all.size, Pic(env, "poetry")) { open(Films.PAGE) }
}

@Composable private fun Heading(text: String) = Text(tr(text), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
@Composable private fun Asked(env: Env, line: Line) = Panel { env.you(line).let { Scripts(it, env.store.settings, big = false); Listen(env, it) } }
@Composable private fun facts(film: Film) = listOfNotNull(film.year.toString(), tr(film.kind.label), film.length?.let { (text, n) -> tr(text, n) }).joinToString(" · ")

/** How it goes, and the films and serials there are questions for. */
@Composable fun FilmsScreen(env: Env, open: (String) -> Unit) = Page("Watch a film together", env) {
    Quiet("Sit down with your guide, someone who speaks the language, and choose a film or a serial. Take one scene of a few minutes at a time, and go through it four times.")
    Panel { FilmStep.entries.forEachIndexed { i, step -> Text("${i + 1}. ${tr(step.label)}", style = MaterialTheme.typography.titleMedium); Quiet(step.sub) } }
    Quiet("One or two scenes are plenty for a sitting. Stop the film whenever there's something to say.")
    Films.shelves(env.store.settings).forEach { (heading, films) ->
        Heading(heading)
        films.forEach { f -> Entry(env.gist(f.title), null, env.gist(f.about) + "\n" + facts(f), f.key in env.store.finished) { open(f.key) } }
    }
    Quiet("We wrote these questions from published accounts of each story, not while watching. If a scene is different, trust the film.")
}

/** One film: where to watch it, and its scenes. Later scenes have only a number, so as not to give the story away. */
@Composable fun FilmScreen(env: Env, film: Film, open: (String) -> Unit) {
    val s = env.store
    val links = LocalUriHandler.current
    var failed by remember { mutableStateOf(false) }
    val next = film.next(s.finished.keys)
    Page(env.gist(film.title), env, bottom = { Primary(tr("Next: %s", next?.let { env.gist(film.scenes[it].title) } ?: tr("When you've seen it all"))) { open(film.key(next ?: film.scenes.size)) } }) {
        Quiet(facts(film) + "\n" + tr("Directed by %s", env.gist(film.by)))
        Panel { Scripts(film.about, s.settings, big = false); Listen(env, film.about) }
        film.care?.let { Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Text(tr("Before you choose it"), style = MaterialTheme.typography.titleMedium); Text(env.gist(it), style = MaterialTheme.typography.bodyLarge) } }
        Heading("Where to watch")
        OutlinedButton({ env.speaker.stop(); failed = runCatching { links.openUri(film.url) }.isFailure }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(env.gist(film.place) + " · " + tr(film.access.label)) }
        if (failed) Quiet("Nothing on this phone could open that link.")
        Quiet(tr("It opens outside Guftagu, and it isn't ours. We last checked on %s. What you can watch depends on your country.", Films.CHECKED))
        Heading("Scene by scene")
        Quiet("Find each scene together. The names of later scenes stay hidden, so as not to give the story away.")
        film.scenes.forEachIndexed { i, scene -> Entry(tr("Scene %d", i + 1), null, if (film.named(i, s.finished.keys)) env.gist(scene.title) else "", film.isDone(i, s.finished.keys)) { open(film.key(i)) } }
        Entry("When you've seen it all", null, tr("Tell the whole story, and talk about it"), film.key in s.finished) { open(film.key(film.scenes.size)) }
    }
}

/** One scene, in four steps, each with things to say to the helper and a question about this scene. */
@Composable fun FilmSceneScreen(env: Env, film: Film, at: Int, open: (String) -> Unit) {
    val s = env.store; val scene = film.scenes[at]
    Page(tr("Scene %d", at + 1), env, bottom = { Primary("Finished with this scene") { env.speaker.stop(); s.finish(film.key(at)); env.back() } }) {
        Panel(color = MaterialTheme.colorScheme.primaryContainer) { Quiet(env.gist(film.title)); Scripts(scene.title, s.settings); Listen(env, scene.title) }
        FilmStep.entries.forEachIndexed { i, step ->
            Heading("${i + 1}. ${tr(step.label)}"); Quiet(step.sub)
            scene.ask(step)?.let { Quiet("About this scene"); Asked(env, it) }
            Quiet("You could say"); Films.say(step).forEach { Asked(env, it) }
        }
        OutlinedButton({ open("studio:record") }, Modifier.fillMaxWidth()) { Text(tr("Record in Studio")) }
    }
}

/** For when the film is over: the story told back, and what to talk about. */
@Composable fun FilmWholeScreen(env: Env, film: Film, open: (String) -> Unit) = Page("When you've seen it all", env, bottom = { Primary("Finish") { env.speaker.stop(); env.store.finish(film.key); env.back() } }) {
    Quiet(env.gist(film.title))
    Text(tr("Tell your guide the whole story, from beginning to end, as if they hadn't seen it."), style = MaterialTheme.typography.titleMedium)
    Heading("Then talk about it")
    film.whole.forEach { Asked(env, it) }
    OutlinedButton({ open("studio:record") }, Modifier.fillMaxWidth()) { Text(tr("Record in Studio")) }
}
