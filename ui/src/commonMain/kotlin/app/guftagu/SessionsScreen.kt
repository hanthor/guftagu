package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal const val CHOOSE = "choose"
private const val SESSIONS = "Forty sessions with a guide"

/** Opens the session a pair is at. */
@Composable internal fun SessionsEntry(env: Env, open: (String) -> Unit) { val s = env.store; val n = if (Sessions.begun(s).isEmpty()) null else Sessions.next(s)
    Entry(SESSIONS, null, if (n == null) tr("An hour each, laid out for the two of you") else tr("Next: session %d of %d", n, Sessions.COUNT), (1..Sessions.COUNT).all { "${Sessions.ONE}:$it" in s.finished }, Pic(env, "friends")) { open(Sessions.PAGE) } }

/** What the guide is told, to read or to hear. */
@Composable private fun Told(env: Env, tip: String) { val l = Sessions.guide(tip); val reads = guideLetters(env.settings)
    Panel(color = MaterialTheme.colorScheme.primaryContainer) { Text(Say.HELPER.read(reads), style = MaterialTheme.typography.labelLarge); Helper(l, reads, tip != "start"); Hear(env, l, reads) } }

@Composable private fun DoneMark() = Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(start = 12.dp).size(20.dp), MaterialTheme.colorScheme.secondary)

/** One session laid out on a page: what there is to do in an hour, in order, and what is done. Without a number it's the one the pair is at, and it stays that one while the page is open. */
@Composable internal fun SessionScreen(env: Env, number: Int?, open: (String) -> Unit) {
    val s = env.store; val n = rememberSaveable { number ?: Sessions.today(s) ?: Sessions.next(s) ?: Sessions.COUNT }
    val run = s.sessions[n]; val parts = Sessions.parts(n, env.content, s); val did = run?.did.orEmpty(); val over = run?.over == true; val next = parts.firstOrNull { it.id !in did }
    val after = Sessions.next(s)
    Page(tr("Session %d of %d", n, Sessions.COUNT), env, if (over) 1f else parts.count { it.id in did }.toFloat() / parts.size, bottom = {
        if (over) {
            val looked = LookBack.done(s); if (!looked) Primary(LOOK_TOGETHER) { open(LookBack.PAGE) }
            if (after != null && after != n) { if (looked) Primary(tr("Open session %d", after)) { open("${Sessions.ONE}:$after") } else OutlinedButton({ open("${Sessions.ONE}:$after") }, Modifier.fillMaxWidth()) { Text(tr("Open session %d", after)) } }
            TextButton({ Sessions.again(n, s) }, Modifier.fillMaxWidth()) { Text(tr("Hold this session again")) }
        } else if (next != null) {
            Primary(if (did.isEmpty()) "Begin" else "Continue") { open("${Sessions.ONE}:$n:${next.id}") }
            if (did.isNotEmpty()) TextButton({ Sessions.end(n, s) }, Modifier.fillMaxWidth()) { Text(tr("Leave the rest and end it here")) }
        }
    }) {
        if (over) {
            Text(tr("Well done, both of you."), style = MaterialTheme.typography.headlineSmall)
            Quiet(if (did.size < parts.size) "What you left out isn't missed. The next session goes by what you did." else "The next session brings some of this back, in other words.")
        } else {
            Quiet("About an hour, with the phone between you. Stop wherever you like, and go on another day.")
            if (did.isEmpty()) { Wanted(env); Told(env, "start"); GuideReads(env, Sessions.guide("start")) }
        }
        if (n >= Sessions.FREE && !over) Entry("Choose what goes in", null, tr("From here on, the two of you decide."), false) { open("${Sessions.ONE}:$n:$CHOOSE") }
        parts.forEach { p -> Panel(color = if (!over && p === next) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, onClick = { open("${Sessions.ONE}:$n:${p.id}") }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Thumb(env, p.picture)
                Column(Modifier.weight(1f)) {
                    Text(tr(p.slot.title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(tr(p.title), style = MaterialTheme.typography.titleMedium)
                    if (p.sub.isNotEmpty()) Quiet(p.sub)
                }
                if (p.id in did) DoneMark()
            }
        } }
        OutlinedButton({ open("${Sessions.PAGE}:all") }, Modifier.fillMaxWidth()) { Text(tr("All forty sessions")) }
    }
}

/** The forty in order. Each can be opened at any time. */
@Composable internal fun SessionListScreen(env: Env, open: (String) -> Unit) = Page("All forty sessions", env) {
    val s = env.store; val next = Sessions.next(s)
    Quiet("They build on each other, but any order works. One you missed can stay missed, and one you liked can be held again.")
    Sessions.ALL.forEach { p -> val parts = Sessions.parts(p.n, env.content, s)
        Panel(color = if (p.n == next) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, onClick = { open("${Sessions.ONE}:${p.n}") }) { Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Session %d", p.n) + if (p.n == next) " · " + tr("Next") else "", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(parts.filter { it.slot == Slot.NEW }.map { tr(it.title) }.joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
                Quiet(parts.first { it.slot == Slot.STRIP }.title)
            }
            if ("${Sessions.ONE}:${p.n}" in s.finished) DoneMark()
        } } }
}

/** One thing in a session: gone through here, or opened from here after a word to the guide. */
@Composable internal fun SessionPartScreen(env: Env, n: Int, id: String, open: (String) -> Unit) {
    val s = env.store; val c = env.content; val part = remember { Sessions.parts(n, c, s).find { it.id == id } }
    if (part == null) { Page("Session", env) { Quiet("This isn't in the session any more.") }; return }
    val title = tr(part.title)
    if (part.page != null) {
        val done = id in s.sessions[n]?.did.orEmpty()
        // Back from the page it opens.
        LaunchedEffect(Unit) { val was = s.sessions[n]?.opened == id; Sessions.returned(n, c, s); if (was && id in s.sessions[n]?.did.orEmpty()) env.back() }
        Page(title, env, bottom = {
            Primary("Open it") { Sessions.open(n, id, s); open(part.page!!) }
            if (!done) TextButton({ Sessions.did(n, id, c, s); env.back() }, Modifier.fillMaxWidth()) { Text(tr("We've done this")) }
        }) {
            Banner(env, part.picture); if (part.sub.isNotEmpty()) Quiet(part.sub)
            Told(env, part.tip)
        }
        return
    }
    LaunchedEffect(Unit) { Sessions.open(n, id, s) }
    if (part.slot == Slot.HELLO && !Sessions.greets(n)) { SmallTalkScreen(env, title, guideLetters(env.settings), env.settings.guideReads == EAR) { s.sitDown(); Sessions.did(n, id, c, s); env.back() }; return }
    // Settled now, and kept through a turn of the phone and what it teaches.
    val seed = rememberSaveable { s.helped }; val quiet = env.settings.listenOnly; val script = rememberSaveable { Sessions.script(n, id, c, s, seed).joinToString("\n") }
    val plan = remember(script, quiet) { Sessions.run(n, id, script.split('\n').filter { it.isNotEmpty() }, c, seed, quiet) }
    TogetherScreen(env, TogetherPart(title, plan) { Sessions.keep(n, id, it, c, s, env.aim.words) }, open)
}

/** What goes into a session from [Sessions.FREE] on, as the pair likes it. */
@Composable internal fun SessionChoiceScreen(env: Env, n: Int) = Page("Choose what goes in", env, bottom = { Primary("Back to the session", onClick = env.back) }) {
    val s = env.store; val chosen = Sessions.chosen(n, env.content, s); var more by rememberSaveable { mutableStateOf("") }
    Quiet("Hellos and something from last time always stay. What you haven't done yet comes first.")
    for (slot in listOf(Slot.NEW, Slot.SOUND, Slot.STRIP)) key(slot) {
        // The order stands still while they choose.
        val all = remember { Sessions.choices(slot, env.content, s).let { l -> l.filter { it.id in chosen } + l.filter { it.id !in chosen } } }; val open = slot.name in more
        Text(tr(slot.title), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        if (slot == Slot.NEW) Quiet(tr("Up to %d", Sessions.MOST))
        Tiles(if (open) all else all.take(8)) { p, m -> val on = p.id in chosen
            Panel(m.semantics { selected = on }, if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, { Sessions.toggle(n, p.id, env.content, s) }) {
                Picture(env, p.picture, Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(10.dp)))
                Row(verticalAlignment = Alignment.CenterVertically) { Text(tr(p.title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); if (on) DoneMark() }
            }
        }
        if (!open && all.size > 8) TextButton({ more += slot.name }) { Text(tr("Show more")) }
    }
}
