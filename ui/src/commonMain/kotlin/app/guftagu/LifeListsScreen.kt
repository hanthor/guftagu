package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

private val LifeList.marks get() = ListStep.entries.map { it.title to did(it) }

@Composable internal fun LifeListsEntry(env: Env, open: (String) -> Unit) = Entry("Lists of life", null, tr("What else do people do after supper? And what is all of it called?"), false, Pic(env, "people")) { open(LifeLists.PAGE) }

/** While somebody's recording plays, this begins a list from what was just said. */
@Composable internal fun ListHere(env: Env, clip: Clip, open: (String) -> Unit) {
    val p = env.clips; val at = if (p.on(clip)) p.position.coerceIn(0f, clip.seconds) else 0f
    TextButton({ p.stop(); open("${LifeLists.PAGE}:${LifeLists.heard(clip.id, at)}") }, enabled = at > 0f) { Text(tr("Start a list from this")) }
}

/** Plays the moment in which something on the list was first mentioned. */
@Composable private fun Mentioned(env: Env, story: String, at: Float) {
    val clip = env.privateLibrary.story(story)?.toClip() ?: return
    val (from, to) = LifeLists.span(LifeList(0, "", "", story = story, at = at), clip.seconds)
    Panel { Quiet("Where you heard it"); Text(clip.title, style = MaterialTheme.typography.titleMedium); PlayBar(env, clip, from, to) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Ties(chosen: String, choose: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { LifeLists.ties.forEach { t -> FilterChip(t.id == chosen, { choose(t.id) }, { Text(tr(t.label)) }) } }
    Text(tr(LifeLists.tie(chosen).example), style = MaterialTheme.typography.bodyMedium)
}

/** Every list, and a place to begin one. [heard] says where it comes from, if it comes from a recording. */
@Composable fun LifeListsScreen(env: Env, heard: String, open: (String) -> Unit) {
    val s = env.store; val source = remember(heard) { LifeLists.source(heard, s.lives) }; val all = LifeLists.order(s.lifeLists.values)
    var about by rememberSaveable(heard) { mutableStateOf(source?.about.orEmpty()) }
    var tie by rememberSaveable(heard) { mutableStateOf(LifeLists.ties.first().id) }
    DisposableEffect(Unit) { onDispose { env.clips.stop() } }
    @Composable fun start() {
        Text(tr("Start a list"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        source?.takeIf { it.story.isNotEmpty() }?.let { Mentioned(env, it.story, it.at) }
        OutlinedTextField(about, { about = it.take(LifeLists.LETTERS) }, Modifier.fillMaxWidth().testTag("life-about"), textStyle = freeText(), label = { Text(tr("What is it a list of?")) })
        Text(tr("How do they belong together?"), style = MaterialTheme.typography.titleMedium)
        Ties(tie) { tie = it }
        Button({ LifeLists.begin(about, tie, now(), s.lifeLists.values, source)?.let { s.lifeList(it); about = ""; open("${LifeLists.ONE}:${it.id}") } }, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = about.isNotBlank()) { Text(tr("Start this list")) }
    }
    Page("Lists of life", env, feedback = null) {
        if (source != null) start()
        else Quiet("Someone says that after supper they read or play cards. What else do people do then? Ask one person after another, and you'll see how they divide up their life.")
        if (all.isNotEmpty() && source != null) Text(tr("Your lists"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        all.forEach { l -> key(l.id) { Panel(onClick = { open("${LifeLists.ONE}:${l.id}") }) {
            Written(l.title)
            Quiet(tr("On the list: %d", l.items.size) + " · " + tr("People asked: %d", l.people))
            Marks(l.marks)
        } } }
        if (source == null) {
            start()
            val ready = env.content.interviews.filter { it.kind == InterviewKind.LISTS }
            if (ready.isNotEmpty()) { Text(tr("Questions to begin with"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
                ready.forEach { g -> Entry(env.gist(g.line), null, "", "interview:${g.id}" in s.finished) { open("interview:${g.id}") } } }
        }
        Quiet("The lists stay with your progress on this phone and in your backups. Leave out names and anything private.")
    }
}

/** One list: what is on it and who said so, what to ask next, and what people call all of it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun LifeListScreen(env: Env, id: Long, open: (String) -> Unit) {
    val s = env.store; val l = s.lifeLists[id]
    if (l == null) { LaunchedEffect(Unit) { env.back() }; return }
    // Whoever was asked last is most likely still there.
    var by by rememberSaveable(id) { mutableStateOf(l.asked.size) }
    var tying by rememberSaveable(id) { mutableStateOf(false) }
    var going by remember { mutableStateOf(false) }
    fun change(f: (LifeList) -> LifeList) { s.lifeLists[id]?.let { s.lifeList(f(it)) } }
    val who = by.coerceIn(0, l.asked.size)
    DisposableEffect(Unit) { onDispose { env.clips.stop(); env.speaker.stop() } }
    @Composable fun person(n: Int) = if (n == 0) tr("Whoever brought it up") else l.asked[n - 1]

    Page("Lists of life", env, feedback = null) {
        Written(l.title); if (l.names.isNotEmpty() && l.title != l.about) Quiet(tr("You began it as: %s", l.about))
        Marks(l.marks)
        l.next?.let { Text(tr("Next: %s", tr(it.title)), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary) }
        Mentioned(env, l.story, l.at)
        if (tying) Ties(l.tie) { t -> change { it.copy(tie = t) }; tying = false }
        else Row(verticalAlignment = Alignment.CenterVertically) { Text(tr(LifeLists.tie(l.tie).label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium); TextButton({ tying = true }) { Text(tr("Change")) } }

        Text(tr("On the list: %d", l.items.size), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        if (l.items.isEmpty()) Quiet("Put down what they mentioned, in any script.")
        l.items.forEachIndexed { n, i -> key(i.text) { Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${n + 1}", Modifier.widthIn(min = 32.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) { Written(i.text); if (i.by > 0) l.asked.getOrNull(i.by - 1)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            if (LifeLists.ordered(l) && n > 0) IconButton({ change { it.earlier(n) } }) { Icon(Icons.Filled.ArrowUpward, tr("Move %s earlier", i.text)) }
            IconButton({ change { it.drop(n) } }) { Icon(Icons.Filled.Close, tr("Remove") + ": " + i.text) }
        } } }

        Text(tr("Who are you asking?"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { (0..l.asked.size).forEach { n -> FilterChip(n == who, { by = n }, { Text(person(n)) }) } }
        AddField("Someone else, without their name", "life-who", LifeLists.LETTERS) { t -> change { it.ask(t) }; by = s.lifeLists[id]?.asked?.size ?: 0 }
        if (who > 0 && l.items.isNotEmpty()) Quiet("Read them the list first. Then let them add to it.")
        AddField("Something they added", "life-item", LifeLists.LETTERS) { t -> change { it.add(t, who) } }
        if (who > 0) TextButton({ change { it.unask(who) }; by = 0 }, contentPadding = PaddingValues(0.dp)) { Text(tr("I didn't ask them")) }
        LifeLists.more(l, who).forEach { Say(env, it) }
        OutlinedButton({ open("studio:record") }, Modifier.fillMaxWidth()) { Text(tr("Record in Studio")) }

        if (l.did(ListStep.MORE) || l.did(ListStep.NAME)) {
            Text(tr("What is all of it called?"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            Quiet("Read them the whole list and ask. Their word for it may not be the one you'd choose.")
            LifeLists.name.forEach { Say(env, it) }
            if (l.names.size > 1) Quiet("Tap the one that most people use.")
            l.names.sorted().forEach { n -> key(n) { Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { FilterChip(n == l.title, { change { it.choose(n) } }, { Text(n) }) }
                IconButton({ change { it.unname(n) } }) { Icon(Icons.Filled.Close, tr("Remove") + ": " + n) }
            } } }
            AddField("What they call it", "life-name", LifeLists.LETTERS) { t -> change { it.name(t) } }
            if (l.names.isEmpty()) FilterChip(l.nameless, { change { it.copy(nameless = !it.nameless) } }, { Text(tr("They have no one word for it")) })
            Text(tr("To go further"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            LifeLists.differ.forEach { Say(env, it) }
        }
        TextButton({ going = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Delete this list")) }
    }
    if (going) AlertDialog({ going = false }, title = { Text(tr("Delete this list?")) }, text = { Text(tr("Everything on it goes. Recordings stay.")) },
        confirmButton = { TextButton({ going = false; env.back(); s.unlistLife(id) }) { Text(tr("Delete")) } },
        dismissButton = { TextButton({ going = false }) { Text(tr("Cancel")) } })
}
