package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable private fun standing(env: Env, s: NewsStory) = tr("Days so far: %d", s.days.size) + " · " + tr(if (s.over) "Finished" else if (News.rests(s, env.store.day())) "More tomorrow" else News.plan(s.days.size).label)
private fun Env.following() = News.order(store.news.values, store.day())

/** The way in to following a story in the news, and to the one that waits for today. */
@Composable internal fun NewsEntry(env: Env, open: (String) -> Unit) {
    val now = env.following().firstOrNull()?.takeIf { !it.over }
    Entry("Follow a news story", null, if (now != null) now.name + " · " + standing(env, now) else tr("The same story for several days, until its words are yours"), false, Pic(env, "radio")) { open(News.PAGE) }
}

@Composable private fun Heading(text: String) = Text(tr(text), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)

/** Opens [source] outside the app. [went] hears that it did. */
@Composable private fun Source(env: Env, source: NewsSource, went: () -> Unit = {}) {
    val links = LocalUriHandler.current
    var failed by remember { mutableStateOf(false) }
    Entry(env.gist(source.name), null, tr(if (source.urdu) "In Urdu" else "In Hindi") + " · " + tr(source.how) + "\n" + env.gist(source.about), false) { env.speaker.stop(); failed = runCatching { links.openUri(source.url) }.isFailure; if (!failed) went() }
    if (failed) Quiet("Nothing on this phone could open that link.")
}
@Composable private fun Elsewhere() = Quiet(tr("These open outside Guftagu, and they aren't ours. We last looked on %s.", News.CHECKED))

/** The stories the learner follows, a place to begin another, and where the news is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun NewsScreen(env: Env, open: (String) -> Unit) = Page("Follow a news story", env, feedback = null) {
    val s = env.store
    var topic by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    Text(tr("Choose one story and stay with it for several days. The same words come back every day, and soon you know them."), style = MaterialTheme.typography.bodyLarge)
    val all = env.following()
    if (all.isNotEmpty()) {
        Heading("Stories you follow")
        all.forEach { n -> key(n.id) { Panel(color = if (n.over) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.primaryContainer, onClick = { open(News.key(n.id)) }) { Written(n.name); Quiet(standing(env, n)) } } }
    }
    Heading("What kind of story?")
    Quiet("Begin with something you'd follow anyway. What you know already helps you understand the rest.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { News.topics.forEach { t -> FilterChip(topic == t.id, { topic = if (topic == t.id) "" else t.id }, { Text(env.gist(t.label)) }) } }
    OutlinedTextField(name, { name = it.take(Tales.LETTERS) }, Modifier.fillMaxWidth().testTag("news-name"), textStyle = freeText(), label = { Text(tr("What the story is about, in a few words")) })
    Button({ News.new(name, topic, now(), s.news.values)?.let { s.news(it); name = ""; topic = ""; open(News.key(it.id)) } }, Modifier.fillMaxWidth(), enabled = name.isNotBlank()) { Text(tr("Follow this story")) }
    Heading("Where the news is")
    News.shelves(s.settings).forEach { (_, l) -> l.forEach { Source(env, it) } }
    Elsewhere()
    Quiet("What you put down stays with your progress on this phone and in your backups. Leave out names and anything private.")
}

/** One story: what today is for, where to find it, the words that may come up, and the days so far. */
@Composable fun NewsStoryScreen(env: Env, n: NewsStory, open: (String) -> Unit) {
    val s = env.store; val rests = News.rests(n, s.day())
    var note by rememberSaveable { mutableStateOf("") }
    var source by rememberSaveable { mutableStateOf("") }
    var every by rememberSaveable { mutableStateOf(false) }
    var sure by rememberSaveable { mutableStateOf(false) }
    Page("Follow a news story", env, feedback = null) {
        Written(n.name)
        if (News.enough(n) && !n.over) Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Text(tr("You've followed it for %d days. Go on for as long as it interests you.", n.days.size), style = MaterialTheme.typography.titleMedium) }
        if (n.over) Quiet("You've finished with this story.")
        else {
            if (rests) Panel(color = MaterialTheme.colorScheme.primaryContainer) { Text(tr("That's enough for today. Come back tomorrow, when there's something new."), style = MaterialTheme.typography.titleMedium) }
            else {
                val day = News.plan(n.days.size)
                Heading(tr("Day %d", n.days.size + 1) + ": " + tr(day.label))
                News.tasks(day).forEachIndexed { i, t -> Panel {
                    Text("${i + 1}. " + env.gist(t.todo), style = MaterialTheme.typography.titleMedium)
                    Quiet("You could say"); Scripts(t.say, s.settings, big = false); Listen(env, t.say)
                } }
            }
            Heading("Find it here")
            val places = News.suggest(n, s.settings)
            places.take(if (every) places.size else FEW).forEach { p -> key(p.id) { Source(env, p) { source = p.id } } }
            if (!every) OutlinedButton({ every = true }, Modifier.fillMaxWidth()) { Text(tr("Show more")) }
            Elsewhere()
            OutlinedTextField(note, { note = it.take(Meeting.LETTERS) }, Modifier.fillMaxWidth().testTag("news-note"), textStyle = freeText(), label = { Text(tr("What was new, and words that came back")) }, minLines = 2)
            Button({ env.speaker.stop(); News.follow(s, n.id, source, note); note = ""; source = "" }, Modifier.fillMaxWidth(), enabled = !rests || note.isNotBlank()) { Text(tr(if (rests) "Add this to today" else "I followed it today")) }
            Heading("With your guide")
            Quiet("Talk it over, and your guide tells it in easy words. You keep the recording and clear it up.")
            OutlinedButton({ News.talk(n, s, now())?.let { open("${Tales.ONE}:${it.id}") } }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Talk about this story together")) }
        }
        News.topic(n.topic)?.let { t ->
            Heading("Words you may hear")
            t.words.forEach { w -> Panel { w.side?.let { Quiet(if (it == "ur") "Mostly in Urdu news" else "Mostly in Hindi news") }; Scripts(w.line, s.settings, big = false); Listen(env, w.line) } }
        }
        if (n.days.isNotEmpty()) Heading("Your days with it")
        n.days.withIndex().reversed().forEach { (i, d) -> Panel {
            Quiet(tr("Day %d", i + 1) + " · " + ago(env, d.day) + (News.sources.find { it.id == d.source }?.let { " · " + env.gist(it.name) } ?: ""))
            if (d.note.isNotEmpty()) Text(d.note, style = freeText())
        } }
        OutlinedButton({ env.speaker.stop(); s.news(n.copy(over = !n.over)) }, Modifier.fillMaxWidth()) { Text(tr(if (n.over) "It's in the news again" else "I've finished with this story")) }
        TextButton({ if (sure) { env.speaker.stop(); env.back(); s.unfollow(n.id) } else sure = true }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (sure) "Tap again to remove it" else "Remove")) }
    }
}

/** How many places are shown before the learner asks for all. */
private const val FEW = 4
