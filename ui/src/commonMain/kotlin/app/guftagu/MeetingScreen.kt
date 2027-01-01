package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** The way in to ideas for meeting people, and to those the learner has met. */
@Composable internal fun MeetingEntry(env: Env, open: (String) -> Unit) {
    val n = env.people.all.size
    Entry("Meet new people", null, if (n == 0) tr("A few ideas at a time, for where you live") else tr("People you've met: %d", n), false, Pic(env, "welcome")) { open(Meeting.PAGE) }
}

/** Today's suggestion to find somebody to talk to: one idea about once a week, from [Meeting.FROM] on. An idea just tried stays until they leave the page. */
@Composable internal fun MeetingCard(env: Env, open: (String) -> Unit) {
    val s = env.store; val living = env.people.living
    var tried by remember { mutableStateOf<String?>(null) }
    if (tried == null && !Meeting.due(s)) return
    if (living == null) { Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr("Find people to talk to"), style = MaterialTheme.typography.titleMedium)
        Quiet("From here on, people teach you most. Say where you live, and there's an idea for you each week.")
        LivingChoice(env) {}
        TextButton({ Meeting.later(null, s) }, contentPadding = PaddingValues(0.dp)) { Text(tr("Not now")) }
    }; return }
    val idea = Meeting.suited(living, s).let { all -> all.find { it.id == tried } ?: all.first() }
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr("Find people to talk to"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(env.gist(idea.todo), style = MaterialTheme.typography.titleMedium)
        Quiet("You could say")
        env.you(idea.say).let { Scripts(it, s.settings, big = false); Listen(env, it) }
        if (tried == null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ Meeting.attempt(idea.id, s); tried = idea.id }) { Text(tr("I tried this")) }
            TextButton({ env.speaker.stop(); Meeting.later(idea.id, s) }) { Text(tr("Not now")) }
        } else { Quiet("You've tried this"); Button({ env.speaker.stop(); open("${Meeting.ONE}:0") }) { Text(tr("I met someone this way")) } }
        TextButton({ env.speaker.stop(); open(Meeting.PAGE) }, contentPadding = PaddingValues(0.dp)) { Text(tr("Other ideas")) }
    }
}

/** A few ideas that suit where the learner lives, and the people they've met. */
@Composable fun MeetingScreen(env: Env, open: (String) -> Unit) = Page("Meet new people", env, feedback = null) {
    val s = env.store; val people = env.people
    var asking by rememberSaveable { mutableStateOf(false) }
    var turn by rememberSaveable { mutableStateOf(0) }
    val living = people.living
    if (living == null || asking) {
        LivingChoice(env) { turn = 0; asking = false }
    } else {
        people.all.firstOrNull { it.next.isNotEmpty() }?.let { m -> Panel(color = MaterialTheme.colorScheme.primaryContainer, onClick = { open("${Meeting.ONE}:${m.id}") }) { Text(tr("You wanted to ask next"), style = MaterialTheme.typography.titleMedium); Quiet(m.who); Written(m.next) } }
        // Put in order once, so that one just tried stays where it is and none is passed over.
        val order = rememberSaveable(living) { Meeting.suited(living, s).joinToString(" ") { it.id } }
        Meeting.few(order.split(' '), turn).mapNotNull { id -> Meeting.IDEAS.find { it.id == id } }.forEach { i -> key(i.id) { Panel {
            Text(env.gist(i.todo), style = MaterialTheme.typography.titleMedium)
            Quiet("You could say")
            env.you(i.say).let { Scripts(it, s.settings, big = false); Listen(env, it) }
            if (!Meeting.tried(i.id, s)) TextButton({ Meeting.attempt(i.id, s) }, contentPadding = PaddingValues(0.dp)) { Text(tr("I tried this")) }
            else { Quiet("You've tried this"); TextButton({ env.speaker.stop(); open("${Meeting.ONE}:0") }, contentPadding = PaddingValues(0.dp)) { Text(tr("I met someone this way")) } }
        } } }
        OutlinedButton({ env.speaker.stop(); turn++ }, Modifier.fillMaxWidth()) { Text(tr("Other ideas")) }
        TextButton({ env.speaker.stop(); asking = true }, Modifier.fillMaxWidth()) { Text(tr("I live somewhere else")) }
        Quiet("Meet somewhere public at first, and tell a friend where you'll be.")
    }
    Text(tr("People you've met"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    people.all.forEach { m -> key(m.id) { Panel {
        Quiet(ago(env, m.day))
        Written(m.who)
        if (m.note.isNotEmpty()) Text(m.note, style = freeText())
        if (m.next.isNotEmpty()) { Quiet("To ask next"); Written(m.next) }
        TextButton({ open("${Meeting.ONE}:${m.id}") }, contentPadding = PaddingValues(0.dp)) { Text(tr("Change it")) }
    } } }
    OutlinedButton({ open("${Meeting.ONE}:0") }, Modifier.fillMaxWidth()) { Text(tr("Add someone")) }
    Quiet("These notes stay on this device only, and out of every backup.")
    GroupsEntry(env, open)
    WeekEntry(env, open)
    Entry("Ask someone about their life", null, tr("Questions for a call to a friend or a relative"), false) { open("asking") }
}

/** Asks how near speakers live. Both the ideas for meeting people and those for the learner's week go by it. */
@Composable internal fun LivingChoice(env: Env, chosen: () -> Unit) {
    Text(tr("Where do you live?"), style = MaterialTheme.typography.titleMedium)
    Living.entries.forEach { l -> FilterChip(l == env.people.living, { env.people.live(l); chosen() }, { Text(tr(l.label), Modifier.padding(vertical = 12.dp)) }, Modifier.fillMaxWidth()) }
    Quiet("It only decides which ideas you see.")
}

/** Who somebody is and what to ask them next time. [id] is somebody noted before, or 0. */
@Composable fun MetScreen(env: Env, id: Int) {
    val people = env.people
    val old = remember { people.all.find { it.id == id } }
    var who by rememberSaveable { mutableStateOf(old?.who ?: "") }
    var note by rememberSaveable { mutableStateOf(old?.note ?: "") }
    var next by rememberSaveable { mutableStateOf(old?.next ?: "") }
    var sure by remember { mutableStateOf(false) }
    Page("Someone you met", env, feedback = null, bottom = {
        Primary("Save it", enabled = who.isNotBlank()) { people.keep(Met(old?.id ?: 0, old?.day ?: env.store.day(), who, note, next)); env.back() }
    }) {
        Text(tr("Who did you meet?"), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(who, { who = it.take(Meeting.WHO) }, Modifier.fillMaxWidth().testTag("met-who"), textStyle = freeText(), label = { Text(tr("A name, or how you'll remember them")) })
        Text(tr("What did you learn about them?"), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(note, { note = it.take(Meeting.LETTERS) }, Modifier.fillMaxWidth().testTag("met-note"), textStyle = freeText(), label = { Text(tr("A few words")) }, minLines = 2)
        Text(tr("What will you ask next time?"), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(next, { next = it.take(Meeting.LETTERS) }, Modifier.fillMaxWidth().testTag("met-next"), textStyle = freeText(), label = { Text(tr("Something they mentioned and you'd like to hear more of")) }, minLines = 2)
        Quiet("These notes stay on this device only, and out of every backup.")
        if (old != null) TextButton({ if (sure) { people.forget(old.id); env.back() } else sure = true }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (sure) "Tap again to remove it" else "Remove")) }
    }
}
