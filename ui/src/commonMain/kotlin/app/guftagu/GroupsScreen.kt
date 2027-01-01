package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** The way in to finding a group, and to those the learner belongs to. */
@Composable internal fun GroupsEntry(env: Env, open: (String) -> Unit) {
    val n = env.groups.all.size
    Entry("Join a group", null, if (n == 0) tr("Find people who do what you like, and become one of them") else tr("Your groups: %d", n), false, Pic(env, "people")) { open(Groups.PAGE) }
}

@Composable private fun Idea(env: Env, i: GroupIdea, more: @Composable ColumnScope.() -> Unit = {}) = Panel {
    Text(env.gist(i.todo), style = MaterialTheme.typography.titleMedium)
    Quiet("You could say")
    env.you(i.say).let { Scripts(it, env.store.settings, big = false); Listen(env, it) }
    more()
}

/** The learner's groups, and the kinds of thing they might like to do with others. */
@Composable fun GroupsScreen(env: Env, open: (String) -> Unit) = Page("Join a group", env, feedback = null) {
    Text(tr("When people do something together, they talk to each other and not to you. That's what you want to hear now, and there's always something to lend a hand with."), style = MaterialTheme.typography.bodyLarge)
    val mine = env.groups.all
    if (mine.isNotEmpty()) {
        Text(tr("Your groups"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        mine.forEach { g -> key(g.id) { Panel(color = MaterialTheme.colorScheme.primaryContainer, onClick = { open("${Groups.ONE}:${g.id}") }) {
            Written(g.name); Quiet(tr(g.at.label)); g.visits.firstOrNull()?.let { Quiet(ago(env, it.day)) }
        } } }
    }
    Text(tr("What do you like doing?"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    Groups.kinds.forEach { k -> Entry(k.label, null, tr(k.about), false, Pic(env, k.pic)) { open("${Groups.PAGE}:${k.id}") } }
    Quiet("These notes stay on this device only, and out of every backup.")
}

/** How to find a group of one [kind] near the learner, and a place to keep the one they found. */
@Composable fun FindGroupScreen(env: Env, kind: GroupKind, open: (String) -> Unit) = Page(kind.label, env, feedback = null) {
    val living = env.people.living
    var asking by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    if (living == null || asking) LivingChoice(env) { asking = false }
    else {
        Text(tr("How to find a group"), style = MaterialTheme.typography.titleLarge)
        Groups.ways(kind, living).forEach { Idea(env, it) }
        TextButton({ env.speaker.stop(); asking = true }, Modifier.fillMaxWidth()) { Text(tr("I live somewhere else")) }
        Quiet("Meet somewhere public at first, and tell a friend where you'll be.")
        Text(tr("Have you found one?"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(name, { name = it.take(Meeting.WHO) }, Modifier.fillMaxWidth().testTag("group-name"), textStyle = freeText(), label = { Text(tr("What you call it, and when it meets")) })
        Button({ env.groups.join(kind.id, name, env.store.day())?.let { name = ""; env.speaker.stop(); open("${Groups.ONE}:$it") } }, Modifier.fillMaxWidth(), enabled = name.isNotBlank()) { Text(tr("Keep this group")) }
        Quiet("These notes stay on this device only, and out of every backup.")
    }
}

/** One of the learner's groups: how they take part for now, what to try next time, and how each time went. */
@Composable fun GroupScreen(env: Env, id: Int, open: (String) -> Unit) {
    val s = env.store; val groups = env.groups; val g = groups.all.find { it.id == id } ?: return
    Page(Groups.kind(g.kind)?.label ?: "Join a group", env, feedback = null) {
        var note by rememberSaveable { mutableStateOf("") }
        var turn by rememberSaveable(g.at) { mutableStateOf(0) }
        var sure by remember(g.visits.size) { mutableStateOf<Int?>(null) }
        Written(g.name)
        Joining.entries.forEach { j -> FilterChip(j == g.at, { env.speaker.stop(); groups.move(id, j) }, { Text(tr(j.label), Modifier.padding(vertical = 12.dp)) }, Modifier.fillMaxWidth()) }
        Groups.next(g, s.settings.listenOnly)?.let { n -> Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr(n.onward), style = MaterialTheme.typography.titleMedium)
            Button({ env.speaker.stop(); groups.move(id, n) }) { Text(tr("Yes, I'm ready")) }
        } }
        Text(tr(g.at.about), style = MaterialTheme.typography.bodyLarge)
        Text(tr("To try next time"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        // Put in order once, so that one just tried stays where it is and none is passed over.
        val order = rememberSaveable(g.at) { Groups.ideas(g).joinToString(" ") { it.id } }.split(' '); val all = Groups.ideas(g.kind, g.at)
        Meeting.few(order, turn).mapNotNull { i -> all.find { it.id == i } }.forEach { i -> key(i.id) { Idea(env, i) {
            if (i.id in g.done) Quiet("You've tried this") else TextButton({ groups.tried(id, i.id) }, contentPadding = PaddingValues(0.dp)) { Text(tr("I tried this")) }
        } } }
        if (order.size > Meeting.AT_ONCE) OutlinedButton({ env.speaker.stop(); turn++ }, Modifier.fillMaxWidth()) { Text(tr("Other ideas")) }
        Text(tr("How was it this time?"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(note, { note = it.take(Meeting.LETTERS) }, Modifier.fillMaxWidth().testTag("group-note"), textStyle = freeText(), label = { Text(tr("What you heard, what you did, what you didn't follow")) }, minLines = 2)
        Button({ groups.went(id, s.day(), note); note = "" }, Modifier.fillMaxWidth()) { Text(tr("I was there")) }
        OutlinedButton({ env.speaker.stop(); open("${Meeting.ONE}:0") }, Modifier.fillMaxWidth()) { Text(tr("I met someone this way")) }
        g.visits.forEachIndexed { n, v -> Panel {
            Quiet(ago(env, v.day)); Quiet(tr(v.at.label))
            if (v.note.isNotEmpty()) Text(v.note, style = freeText())
            TextButton({ if (sure == n) groups.unvisit(id, n) else sure = n }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (sure == n) "Tap again to remove it" else "Remove")) }
        } }
        Quiet("These notes stay on this device only, and out of every backup.")
        TextButton({ if (sure == -1) { env.speaker.stop(); env.back(); groups.leave(id) } else sure = -1 }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (sure == -1) "Tap again to remove it" else "I don't go there any more")) }
    }
}
