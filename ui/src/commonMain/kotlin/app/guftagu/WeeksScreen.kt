package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable internal fun WeeksEntry(env: Env, open: (String) -> Unit) = Entry(Weeks.TITLE, null, tr(Weeks.SUB), false, Pic(env, "mechanic")) { open(Weeks.PAGE) }

/** What a plan is called: the learner's own words, or a line of the app's in the language they read. */
private fun Env.called(p: WeeksPlan) = Weeks.title(p, content)?.let { if (p.text.isEmpty()) gist(it) else p.text }.orEmpty()

/** Situations under way, then those to choose from, with what the learner needs most leading, and a place to put down their own. */
@Composable fun WeeksScreen(env: Env, open: (String) -> Unit) {
    val s = env.store; var own by rememberSaveable { mutableStateOf("") }
    fun begin(p: WeeksPlan) { s.weeks(p); if (s.sprint.gapNote.isNotEmpty()) s.saveSprint(s.sprint.copy(gapNote = "")); open(Weeks.key(p)) }
    Page(Weeks.TITLE, env, feedback = null) {
        Quiet("Choose one thing you need to do in real life, and stay with it: first on your own, then with your guide, then the real thing.")
        val begun = Weeks.order(s)
        if (begun.isNotEmpty()) Text(tr("What you're working on"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        begun.forEach { p -> key(p.id) { Panel(onClick = { open(Weeks.key(p)) }) {
            Written(env.called(p)); Quiet(Weeks.next(p, s)?.let { tr("Next: %s", tr(it.title)) } ?: tr("You've been all the way through it."))
        } } }
        Text(tr("Choose a situation"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        Weeks.offers(s).forEach { p -> key(p.id) { env.content.interviews.find { it.id == p.event }?.let { e ->
            Entry(env.gist(e.line), null, tr(Sprints.DOMAINS.first { it.id == p.domain }.title), false, Pic(env, p.picture)) { begin(Weeks.begin(p, now(), s.sprint.gapNote)) }
        } } }
        OutlinedTextField(own, { own = it.take(Lists.LETTERS) }, Modifier.fillMaxWidth().testTag("weeks-own"), textStyle = freeText(), label = { Text(tr("Or something else you need to do")) })
        Button({ Weeks.begin(own, now(), s.weeks.values, s.sprint.gapNote)?.let { own = ""; begin(it) } }, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = own.isNotBlank()) { Text(tr("Start with this")) }
        Quiet("What you write here stays with your progress on this phone and in your backups. Leave out names and anything private.")
    }
}

/** One situation: what to do for it, each in the activity that is made for it. */
@Composable fun WeeksPlanScreen(env: Env, id: String, open: (String) -> Unit) {
    val s = env.store; val p = s.weeks[id]
    if (p == null) { LaunchedEffect(Unit) { env.back() }; return }
    var note by rememberSaveable(id) { mutableStateOf(p.note) }; var going by remember { mutableStateOf(false) }
    val name = env.called(p); val next = Weeks.next(p, s)
    fun go(step: WeeksStep) = open(Weeks.open(p, step, s, name, now()))
    Page(Weeks.TITLE, env, feedback = null, bottom = if (next == null) null else { { Primary(next.title) { go(next) } } }) {
        Written(name)
        Quiet(if (next == null) "You've been all the way through it. Do any of it again, or choose the next situation." else "Take a step or two at a time, over a few weeks. The order is only a suggestion.")
        WeeksStep.entries.forEach { st ->
            Entry(st.title, null, tr(st.sub), Weeks.did(p, st, s)) { go(st) }
            if (st == WeeksStep.SAY) Weeks.last(s, p.id)?.let { t -> TextButton({ open("${Sentences.PAGE}:${t.id}") }, contentPadding = PaddingValues(0.dp)) { Text(tr("Go through what you said, with your guide")) } }
        }
        OutlinedTextField(note, { note = it.take(Weeks.LETTERS); s.weeks[id]?.let { now -> s.weeks(now.copy(note = note)) } }, Modifier.fillMaxWidth().testTag("weeks-note"), textStyle = freeText(), label = { Text(tr("What still gives you trouble")) }, minLines = 2)
        TextButton({ going = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Remove this plan")) }
    }
    if (going) AlertDialog({ going = false }, title = { Text(tr("Remove this plan?")) }, text = { Text(tr("Its note goes. Your lists and recordings stay.")) },
        confirmButton = { TextButton({ going = false; env.back(); s.unweek(id) }) { Text(tr("Remove")) } },
        dismissButton = { TextButton({ going = false }) { Text(tr("Cancel")) } })
}
