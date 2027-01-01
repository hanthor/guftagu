package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The way in to lending a hand to somebody newer. */
@Composable internal fun NewerEntry(env: Env, open: (String) -> Unit) = Entry(Newer.TITLE, null, tr(Newer.SUB), false, Pic(env, "give")) { open(Newer.PAGE) }

/** The way in to asking a speaker to record. */
@Composable internal fun AskSpeakerEntry(env: Env, open: (String) -> Unit) =
    Entry("Ask a speaker to record", null, tr("A message to someone you know, ready to send"), false, Pic(env, "voices")) { open("${Newer.PAGE}:${Newer.ASK}") }

/** What the learner can do for somebody newer, by that person's level, and for both of them: ask a speaker to record. */
@Composable fun NewerScreen(env: Env, open: (String) -> Unit) = Page(Newer.TITLE, env) {
    Text(tr("You remember what helped and what didn't. Someone who has just begun needs exactly that. You needn't be their speaker: bring them to one, and keep them company."), style = MaterialTheme.typography.bodyLarge)
    Text(tr("Where are they now?"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    Newer.LEVELS.forEach { n -> Phase.of(n).let { p -> Entry(tr("Level %d: %s", n, tr(p.title)), null, tr(p.canDo), false) { open("${Newer.PAGE}:$n") } } }
    Text(tr("Voices for both of you"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    AskSpeakerEntry(env, open)
    if (env.phone.canPair) Entry("Send stories to a learner's phone", null, tr("Pair two phones once, and stories go straight from one to the other."), false, Pic(env, "calls")) { open("nurturer") }
}

/** What helps somebody at [level]: a few things to try with them, and the activities that helped the learner, to send. */
@Composable fun NewerLevelScreen(env: Env, level: Int, open: (String) -> Unit) = Page(tr("Someone at level %d", level), env) {
    val s = env.store
    var turn by rememberSaveable { mutableStateOf(0) }
    Text(tr("To try together"), style = MaterialTheme.typography.titleLarge)
    // Put in order once, so that one just tried stays where it is and none is passed over.
    val order = rememberSaveable(level) { Newer.ideas(level, s).joinToString(" ") { it.id } }.split(' '); val all = Newer.ideas(level)
    Meeting.few(order, turn).mapNotNull { id -> all.find { it.id == id } }.forEach { i -> key(i.id) { Panel {
        Text(env.gist(i.todo), style = MaterialTheme.typography.titleMedium)
        Quiet("You could say")
        env.mine(i.say).let { Scripts(it, s.settings, big = false); Listen(env, it) }
        if (Newer.tried(i.id, s)) Quiet("You've tried this") else TextButton({ Newer.attempt(i.id, s) }, contentPadding = PaddingValues(0.dp)) { Text(tr("I tried this")) }
    } } }
    OutlinedButton({ env.speaker.stop(); turn++ }, Modifier.fillMaxWidth()) { Text(tr("Other ideas")) }
    Text(tr("What helped you?"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    Quiet("Choose up to five activities, and send them as links. What you did yourself comes first.")
    val tally = remember(level) { Tally(env.content, env.library, s) }
    val helped = remember(level) { Newer.helped(level, tally) }
    var picked by rememberSaveable(level) { mutableStateOf("") }; val links = picked.split(' ').filter { it.isNotEmpty() }.toSet()
    var more by rememberSaveable(level) { mutableStateOf(false) }
    (if (more) helped else helped.take(FEW)).map { it.step }.forEach { r ->
        FilterChip(r.link in links, { picked = (if (r.link in links) links - r.link else links + r.link).joinToString(" ") }, { Text(tr(r.title), Modifier.padding(vertical = 12.dp)) }, Modifier.fillMaxWidth(), enabled = r.link in links || links.size < Newer.MOST)
    }
    if (!more && helped.size > FEW) TextButton({ more = true }, Modifier.fillMaxWidth()) { Text(tr("Show all of them")) }
    val tongue = LocalTongue.current
    Button({ env.speaker.stop(); if (env.phone.share(Newer.start(level, links) { tongue.say(it) })) Newer.attempt("start", s) }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = links.isNotEmpty()) { Text(tr("Send them these")) }
    AskSpeakerEntry(env, open)
}
private const val FEW = 8

/** Asks a speaker the learner knows to record something, for the learner or for somebody newer. The message goes out from the learner's own phone, to whom they choose. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun AskSpeakerScreen(env: Env, open: (String) -> Unit) = Page("Ask a speaker to record", env) {
    val s = env.store; val set = env.settings
    var whom by rememberSaveable { mutableStateOf(NewerFor.OTHER) }
    var about by rememberSaveable(whom) { mutableStateOf(Newer.subjects(whom).first().id) }
    var script by rememberSaveable { mutableStateOf(if (set.hindiFirst || !set.showUr) "hi" else "ur") }
    val subjects = Newer.subjects(whom); val message = Newer.message(whom, subjects.first { it.id == about })
    Quiet("Think of someone who'd enjoy being asked: a friend, a neighbour, someone's grandmother.")
    Text(tr("Who is it for?"), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { NewerFor.entries.forEach { w -> FilterChip(w == whom, { env.speaker.stop(); whom = w }, { Text(tr(w.label)) }) } }
    Text(tr("What could they record?"), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { subjects.forEach { x -> FilterChip(x.id == about, { env.speaker.stop(); about = x.id }, { Text(tr(x.label)) }) } }
    Text(tr("Your message"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    Text(tr("Which script do they read?"), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("hi" to "हिन्दी", "ur" to "اردو", "ro" to "Roman").filterNot { set.urduOnly && it.first == "ro" }.forEach { (k, label) -> FilterChip(k == script, { script = k }, { Text(label) }) }
    }
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        message.map(env::mine).forEach { l -> Helper(l, script, false); if (!set.urduOnly) Quiet(l.en); Listen(env, l) }
    }
    Button({ env.speaker.stop(); if (env.phone.share(Newer.text(message, script, set.feminine))) Newer.attempt("${Newer.ASK}:$about", s) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Send the message")) }
    Text(tr("When it comes"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    Quiet(if (whom == NewerFor.OTHER) "Listen to it first, and then send it on to the one it's for. Anyone else may hear it only if the speaker says so." else "Thank them, and tell them what you understood. Anyone else may hear it only if the speaker says so.")
    ImportButton(env, open)
    if (env.storyRecorder.available) Entry("Record a story", null, tr("Someone tells it, and this phone records it"), false, Pic(env, "voices")) { env.speaker.stop(); open("studio:record") }
    if (env.phone.canPair) Entry("Pair with a guide", null, tr("They send you stories from their phone or computer"), false, Pic(env, "calls")) { env.speaker.stop(); open("pair:learner") }
}
