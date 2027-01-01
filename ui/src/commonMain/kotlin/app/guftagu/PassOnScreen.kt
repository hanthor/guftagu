package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

private fun Env.tellable() = PassOn.all(store, sights.stories().let { used -> privateLibrary.stories.filter { it.id !in used } }, passed)
/** What it is called. Somebody else's that may be told has the name without names, and a recording's own title is only seen until then. */
@Composable private fun called(env: Env, t: Tellable): String = if (t.theirs && t.open) t.going.name else t.tale?.let { titled(env, it) } ?: t.story!!.toClip().title
@Composable private fun far(env: Env, t: Tellable): String = if (t.private) tr("Private") else if (t.undecided) tr("May you pass this on?") else if (t.people == 0) tr("Not told yet")
    else tr("People who've heard it: %d", t.people) + (t.last?.let { " · " + ago(env, it) } ?: "")

@Composable internal fun PassOnEntry(env: Env, open: (String) -> Unit) =
    Entry("Tell it to many people", null, tr("The same story gets better with every person you tell"), false, Pic(env, "friends")) { open(PassOn.PAGE) }

/** Today's suggestion to tell a story to somebody new. */
@Composable internal fun PassOnCard(env: Env, open: (String) -> Unit) {
    val t = PassOn.today(env.tellable(), env.store) ?: return
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr("Tell this to someone new"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Written(called(env, t)); Quiet(far(env, t))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ open("${PassOn.PAGE}:${t.key}") }) { Text(tr("Open it")) }
            TextButton({ env.store.pass(PassOn.PAGE) }) { Text(tr("Not now")) }
        }
    }
}

/** Every story there is to tell, and above them the one to tell again. */
@Composable fun PassOnScreen(env: Env, open: (String) -> Unit) = Page("Tell it to many people", env, feedback = null) {
    val s = env.store; val all = env.tellable(); val due = PassOn.due(all, s.day()).take(1)
    @Composable fun one(t: Tellable) = key(t.key) { Entry(called(env, t), null, far(env, t), t.people >= PassOn.PEOPLE) { open("${PassOn.PAGE}:${t.key}") } }
    Quiet("Tell a story to a friend, then to a neighbour, then to someone at work. By the fifth person it comes easily.")
    if (due.isNotEmpty()) { Text(tr("Tell this to someone new"), style = MaterialTheme.typography.titleLarge); due.forEach { one(it) } }
    val rest = all - due.toSet(); val mine = rest.filter { !it.theirs }; val theirs = rest.filter { it.theirs }
    Text(tr("Your own stories"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    mine.forEach { one(it) }
    AddField("A story you'd like to tell", "pass-new", Tales.LETTERS) { text -> Tales.new(TaleKind.LIFE, text, "", now(), s.tales.values)?.let { s.tale(it); open("${PassOn.PAGE}:${PassOn.key(it)}") } }
    if (theirs.isNotEmpty()) {
        Text(tr("Stories people told you"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        Quiet("None of these is suggested until you've said that you may tell it.")
        theirs.forEach { one(it) }
    }
    Quiet("Who has heard what stays on this device only, and out of every backup.")
}

/** One story: whether it may be told, how to begin, and who has heard it. */
@Composable fun PassOneScreen(env: Env, key: String, open: (String) -> Unit) {
    val t = env.tellable().find { it.key == key }
    if (t == null) { PassOnScreen(env, open); return }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    if (t.private || t.undecided) MayTellScreen(env, t) else TellManyScreen(env, t, open)
}

/** Asks whether somebody else's story may be told, and what to call it then. */
@Composable private fun MayTellScreen(env: Env, t: Tellable) {
    var name by rememberSaveable(t.key) { mutableStateOf("") }
    val teller = t.story?.speaker.orEmpty(); val named = PassOn.names(name, teller)
    Page(called(env, t), env, feedback = null, bottom = if (t.private) null else { {
        Primary("I may tell it, without names", enabled = name.isNotBlank() && !named) { env.passed.allow(t.key, name, teller) }
        OutlinedButton({ env.passed.close(t.key); env.back() }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Keep it private")) }
    } }) {
        if (t.private) {
            Quiet("This one is private, so it's never suggested.")
            OutlinedButton({ env.passed.reopen(t.key) }, Modifier.fillMaxWidth()) { Text(tr("It isn't private after all")) }
        } else {
            Text(tr("Would they mind if others heard this?"), style = MaterialTheme.typography.titleMedium)
            Quiet("It's their story. Ask them, and if you aren't sure, keep it private.")
            OutlinedTextField(name, { name = it.take(Tales.LETTERS) }, Modifier.fillMaxWidth().testTag("pass-name"), textStyle = freeText(), isError = named, label = { Text(tr("What you'll call it, with no names in it")) })
            if (named) Text(tr("Their name is in that. Leave it out."), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable private fun TellManyScreen(env: Env, t: Tellable, open: (String) -> Unit) {
    val s = env.store
    var who by rememberSaveable(t.key) { mutableStateOf("") }
    var back by rememberSaveable(t.key) { mutableStateOf(0) }
    Page(called(env, t), env, feedback = null, bottom = { Primary("I've told them", enabled = who.isNotBlank()) { if (PassOn.told(t.key, who, s.day() - back, env.passed, s)) { who = ""; back = 0 } } }) {
        if (t.people >= PassOn.PEOPLE) Quiet("Five people have heard it, and it's really yours now. Tell it whenever you like.")
        if (t.theirs) Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Text(tr("Leave out names and places, and don't tell it to anyone who could guess whose it is."), style = MaterialTheme.typography.bodyMedium) }
        Text(tr("To begin with"), style = MaterialTheme.typography.titleMedium)
        Say(env, env.you(if (t.theirs) PassOn.THEIRS else PassOn.MINE))
        Text(tr("And afterwards"), style = MaterialTheme.typography.titleMedium)
        Say(env, PassOn.AFTER)
        Text(tr("Who did you tell?"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(who, { who = it.take(Meeting.WHO) }, Modifier.fillMaxWidth().testTag("pass-who"), textStyle = freeText(), singleLine = true, label = { Text(tr("A name, or how you'll remember them")) })
        val others = PassOn.others(t, env.people, env.passed).take(6)
        if (others.isNotEmpty()) { Quiet("They haven't heard it yet:"); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { others.forEach { o -> FilterChip(who == o, { who = o }, { Text(o) }) } } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Today", "Yesterday").forEachIndexed { n, day -> FilterChip(back == n, { back = n }, { Text(tr(day)) }) } }
        if (t.people > 0) Text(tr("Who has heard it"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        t.going.told.withIndex().sortedByDescending { it.value.day }.forEach { (n, h) -> Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Written(h.who); Quiet(ago(env, h.day)) }
            TextButton({ env.passed.untold(t.key, n) }) { Text(tr("Remove")) }
        } }
        if (t.guided) Quiet("Your guide heard it first.")
        t.tale?.let { Entry("Practise it with your guide", null, tr("Tell it, and hear how they'd tell it"), false) { open("${Tales.ONE}:${it.id}") } }
        t.story?.let { st -> Entry("Hear it again first", null, clock(st.seconds), false) { open("clip:${st.id}") } }
        TextButton({ env.passed.close(t.key); env.back() }, contentPadding = PaddingValues(0.dp)) { Text(tr("Keep it private")) }
        Quiet("Who has heard what stays on this device only, and out of every backup.")
    }
}
