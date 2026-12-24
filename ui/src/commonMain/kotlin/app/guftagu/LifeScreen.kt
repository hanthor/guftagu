package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The three stories, for the Library. */
@Composable fun LifeScreen(env: Env, open: (String) -> Unit) = Page("Three stories from your life", env) {
    val told = env.store.told.values; val today = env.store.day()
    Text(tr("Tell each one now, and again every three months. Then hear the first time beside the latest. No score, just you."), style = MaterialTheme.typography.bodyLarge)
    Life.STORIES.forEach { p ->
        val last = Life.last(told, p); val wait = Life.wait(told, p, today).toInt()
        Entry(env.gist(env.you(p.line)), null, if (last == null) tr("Not told yet") else if (wait == 0) tr("Time to tell it again") else tr("Tell it again in %d days", wait), wait > 0) {
            open(if (wait == 0) "life:${p.id}" else "told:${last!!.id}")
        }
    }
    Quiet("The recordings stay on this phone, and phone backups leave them out. If you change phones, they don't come along.")
}

/** On Today, once three months have passed since a story was last told. */
@Composable fun LifeCard(env: Env, open: (String) -> Unit) {
    val p = Life.due(env.store.told.values, env.store.day()) ?: return
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr("Three months on"), style = MaterialTheme.typography.titleMedium)
        Text(env.gist(env.you(p.line)), style = MaterialTheme.typography.bodyLarge)
        Quiet("You've told this story before. Tell it again, then hear how you told it then.")
        Button({ open("life:${p.id}") }) { Text(tr("Tell it again")) }
    }
}

/** Questions to put to a real person, and what came of earlier talks. */
@Composable fun AskingScreen(env: Env, open: (String) -> Unit) = Page("Ask someone about their life", env) {
    val s = env.store
    Text(tr("Call an old friend, a neighbour or a relative. Ask one question, then ask only about what they mention. You're there to listen."), style = MaterialTheme.typography.bodyLarge)
    s.talks.values.filter { it.next.isNotEmpty() }.maxByOrNull { it.id }?.let { Panel(color = MaterialTheme.colorScheme.primaryContainer) { Text(tr("You wanted to ask next"), style = MaterialTheme.typography.titleMedium); Written(it.next) } }
    Text(tr("Pick a question"), style = MaterialTheme.typography.titleMedium)
    Asking.OPENERS.forEach { (id, l) -> Entry(env.gist(l), null, "", s.talks.values.any { it.ask == id }) { open("ask:$id") } }
    if (s.talks.isNotEmpty()) Text(tr("What you learned"), style = MaterialTheme.typography.titleMedium)
    s.talks.values.sortedByDescending { it.id }.forEach { t -> Panel {
        Quiet(ago(env, t.day))
        Asking.OPENERS.find { it.first == t.ask }?.let { Text(env.gist(it.second), style = MaterialTheme.typography.titleMedium) }
        if (t.fresh.isNotEmpty()) Written(t.fresh)
        if (t.next.isNotEmpty()) { Quiet("To ask next"); Written(t.next) }
        TextButton({ open("ask:${t.ask}:${t.id}") }, contentPadding = PaddingValues(0.dp)) { Text(tr("Change it")) }
    } }
}
@Composable private fun ago(env: Env, day: Long) = when (val n = (env.store.day() - day).toInt()) { 0 -> tr("Today"); else -> tr("%d days ago", n) }

/** One question: how to ask it, and afterwards what came of it. [id] is an earlier talk to change, or 0. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun AskScreen(env: Env, ask: String, id: Int) {
    val s = env.store
    val old = remember { s.talks[id] }
    val line = Asking.OPENERS.find { it.first == ask }?.second
    if (line == null) { LaunchedEffect(Unit) { env.back() }; return }
    var after by rememberSaveable { mutableStateOf(old != null) }
    var fresh by rememberSaveable { mutableStateOf(old?.fresh ?: "") }
    var next by rememberSaveable { mutableStateOf(old?.next ?: "") }
    CountTime(s, after, 300)
    Page("Ask someone about their life", env, bottom = {
        if (!after) { Primary("I've talked to them") { env.speaker.stop(); after = true } }
        else Primary("Save it", enabled = fresh.isNotBlank() || next.isNotBlank()) {
            s.talked(Talk(old?.id ?: ((s.talks.keys.maxOrNull() ?: 0) + 1), old?.day ?: s.day(), ask, fresh.trim(), next.trim())); if (old == null) s.finish("ask"); env.back()
        }
    }) {
        Panel { Scripts(line, s.settings); Listen(env, line) }
        if (!after) {
            Text(tr("Then ask about what they said"), style = MaterialTheme.typography.titleMedium)
            Quiet("Pick up a word they used and ask about it. If you miss something, say so: it shows that you care.")
            Asking.MORE.forEach { m -> Panel { Scripts(m, s.settings, big = false); Listen(env, m) } }
            Quiet("Ask before you record anyone.")
        } else {
            Text(tr("What was new to you?"), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(fresh, { fresh = it }, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("Something you didn't know, or a new word")) }, minLines = 2)
            Text(tr("What will you ask next time?"), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(next, { next = it }, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("Something they mentioned and you'd like to hear more of")) }, minLines = 2)
            Quiet("This stays with your progress on this phone and in your backups. Leave out names and anything private.")
            if (old != null) TextButton({ s.untalked(old.id); env.back() }) { Text(tr("Delete")) }
        }
    }
}
