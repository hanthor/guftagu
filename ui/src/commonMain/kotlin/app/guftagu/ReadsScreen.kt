package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val READS = "Something to read"

@Composable fun ReadsEntry(env: Env, open: (String) -> Unit) {
    val done = Reads.all.count { it.key in env.store.finished }
    Entry(READS, null, if (done > 0) tr("Finished: %d of %d", done, Reads.all.size) else tr("Letters, stories, news and jokes, from easy to hard"), done == Reads.all.size, Pic(env, "newspaper")) { open(Reads.PAGE) }
}

@Composable private fun facts(r: Read) = listOfNotNull(tr(r.kind.label), tr("Words: %d", r.words), when (r.side) { "hi" -> tr("In formal Hindi"); "ur" -> tr("In literary Urdu"); else -> null }).joinToString(" · ")
@Composable private fun One(env: Env, r: Read, sub: String, open: () -> Unit) = Entry(env.gist(r.title), null, sub, r.key in env.store.finished, onClick = open)

/** Everything there is to read, the easiest first. */
@Composable fun ReadsScreen(env: Env, open: (String) -> Unit) {
    val done = env.store.finished.keys; val next = Reads.next(done)
    Page(READS, env, bottom = next?.let { n -> { Primary(tr("Next: %s", env.gist(n.title))) { open(n.key) } } }) {
        Text(tr("Letters, notices, jokes, stories and news for grown-ups. Read whatever you like, in any order, and as much as you like."), style = MaterialTheme.typography.bodyLarge)
        Quiet("When nearly every word is easy, reading teaches you the rest. If you have to look up every line, take something easier.")
        ReadStep.entries.forEach { step ->
            Column(Modifier.padding(top = 8.dp)) { Text(tr(step.label), style = MaterialTheme.typography.titleLarge); Quiet(step.sub) }
            Reads.of(step).forEach { r -> One(env, r, facts(r)) { open(r.key) } }
        }
        Quiet("We wrote these ourselves, and the people in them are made up, apart from those known from history. No native speaker has checked them yet: if something reads oddly, send us feedback from its page.")
    }
}

/** One thing to read. A tap on any word opens the dictionary, where it can be kept, and the English of a paragraph waits until it's asked for. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ReadScreen(env: Env, read: Read, open: (String) -> Unit) {
    val s = env.store; val voice = env.speaker.available
    var over by rememberSaveable { mutableStateOf(false) }
    val english = remember { mutableStateListOf<Int>() }
    LaunchedEffect(Unit) { env.told = null }
    CountTime(s, over, 1200)
    if (over) return ReadOver(env, read, { over = false }, open)
    Page(env.gist(read.title), env, bottom = { Primary("I've read it") { env.speaker.stop(); s.finish(read.key); over = true } }) {
        Quiet(facts(read))
        ScriptPicker(s)
        Scripts(read.title, s.settings, english = false, tapAsks = true)
        Quiet("Tap any word to see what it means, and to keep it.")
        if (voice) FilledTonalButton({ if (env.speaker.playing >= 0) env.speaker.stop() else env.speaker.sayAll(read.lines) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr(if (env.speaker.playing >= 0) "Stop" else "Read along")) }
        if (env.speaker.silent) Quiet("The voice didn't play. You can read it instead.")
        read.lines.forEachIndexed { i, l ->
            Panel(color = if (env.speaker.playing == i) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
                Scripts(l, s.settings, big = false, english = i in english, tapAsks = true)
                if (voice || !s.settings.urduOnly) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (voice) TextButton({ env.speaker.say(l) }) { Text(tr("Listen")) }
                    if (!s.settings.urduOnly) TextButton({ if (i in english) english.remove(i) else english.add(i) }) { Text(tr(if (i in english) "Hide the English" else "Show the English")) }
                }
            }
        }
        read.from?.let { Quiet(env.gist(it)) }
    }
}

/** Once it's read: the words kept from it, and what to read next. */
@Composable private fun ReadOver(env: Env, read: Read, again: () -> Unit, open: (String) -> Unit) {
    val s = env.store; val kept = read.kept(s.kept.values)
    Page(env.gist(read.title), env, bottom = { Primary("Done") { env.back() } }) {
        Text(tr("Words you kept from it"), style = MaterialTheme.typography.titleLarge)
        if (kept.isEmpty()) Quiet("None this time. That's fine: reading on does more than stopping for every word.")
        else { kept.forEach { k -> Panel { Scripts(k.word, s.settings, big = false, tapAsks = true); if (k.meaning.isNotBlank() && !s.settings.urduOnly) Quiet(k.meaning) } }; Quiet("They come back in Recall, each with the line you read it in.") }
        Text(tr("How was it?"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        Reads.choices(read, s.finished.keys).forEach { (label, r) -> One(env, r, tr(label) + " · " + facts(r)) { env.back(); open(r.key) } }
        OutlinedButton(again, Modifier.fillMaxWidth()) { Text(tr("Read it again")) }
    }
}
