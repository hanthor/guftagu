package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlin.random.Random

private const val WAYS = "One thing, four ways"

@Composable fun WaysEntry(env: Env, open: (String) -> Unit) {
    val done = Ways.all.count { it.key in env.store.finished }
    Entry(WAYS, null, if (done > 0) tr("Finished: %d of %d", done, Ways.all.size) else tr("Say it to a child, a friend, an elder and an official"), done == Ways.all.size, Pic(env, "people")) { open(Ways.PAGE) }
}

@Composable private fun Env.bySetting() = (clipsBuiltIn to library).let { (own, more) -> remember(own, more, store.finished.size) { Ways.sorted((own + more).distinctBy { it.id }, store.finished.keys) } }

/** The things to say, and below them the recordings by where they were made. */
@Composable fun WaysScreen(env: Env, open: (String) -> Unit) {
    val s = env.store; val next = Ways.next(s.finished.keys)
    Page(WAYS, env, bottom = next?.let { n -> { Primary(tr("Next: %s", env.gist(n.title))) { open(n.key) } } }) {
        Text(tr("You wouldn't talk to a child the way you talk to a bank manager. Hear one thing said to four people, work out who is listening, then say it to each of them yourself."), style = MaterialTheme.typography.bodyLarge)
        Ways.all.forEach { m -> Entry(env.gist(m.title), null, "", m.key in s.finished) { open(m.key) } }
        Text(tr("Recordings by setting"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        Quiet("Real people, grouped by where they are talking. Hear one from each, and compare.")
        if (!env.packs.loaded) { Quiet("One moment…"); return@Page }
        val by = env.bySetting()
        by.forEach { (w, clips) -> Entry(w.label, null, tr(if (clips.size == 1) "1 recording" else "%d recordings", clips.size), false, Pic(env, w.picture)) { open(w.key) } }
        if (by.size < TalkSetting.entries.size) More(env, open)
        Quiet("A recording is marked only when it shows by itself where it is. The rest carry no mark.")
        Entry("Sorry, please, would you mind", null, tr("Real lines from these calls, to bosses, friends and strangers"), false, Pic(env, "calls")) { open("acts") }
    }
}

@Composable private fun More(env: Env, open: (String) -> Unit) {
    Quiet("Some settings have no recordings on this phone yet.")
    FilledTonalButton({ open("places") }) { Text(tr("Get more recordings")) }
}

/** What was said to one person, with their picture. */
@Composable private fun Told(env: Env, m: TalkMoment, h: Hearer, big: Boolean = false) = env.you(m.to(h)).let { line ->
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Picture(env, h.picture(line), Modifier.width(84.dp).aspectRatio(1.5f).clip(RoundedCornerShape(10.dp)))
            Text(tr(h.label), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        }
        Scripts(line, env.settings, big = big); Listen(env, line)
    }
}

/** One thing to say: who is each of four lines for, all four beside each other, and then the learner's own turn. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun WayScreen(env: Env, m: TalkMoment, open: (String) -> Unit) {
    val s = env.store; val people = Hearer.entries
    val seed = rememberSaveable(m.id) { Random.nextInt() }
    val order = remember(seed) { m.order(seed) }
    /** The line being heard, then all four, then the learner's turn. */
    var at by rememberSaveable(m.id) { mutableIntStateOf(0) }
    var picked by rememberSaveable(m.id, at) { mutableStateOf<String?>(null) }
    var shown by rememberSaveable(m.id, at) { mutableStateOf(false) }
    var person by rememberSaveable(m.id) { mutableIntStateOf(0) }
    val now = order.getOrNull(at); val compare = at == order.size
    // Without a voice there is nothing to hear, so the words have to be seen.
    val mute = !env.speaker.audible
    LaunchedEffect(Unit) { env.told = null }
    LaunchedEffect(m.id, at) { if (now != null && !mute) { env.clips.stop(); env.speaker.say(env.you(m.to(now))) } }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, at, 90)
    fun finish() { env.speaker.stop(); s.finish(m.key); env.back() }

    Page(WAYS, env, at / (order.size + 1f), bottom = {
        when {
            now != null -> if (picked != null) Primary("Next") { env.speaker.stop(); at++ }
            compare && !s.settings.listenOnly -> Primary("Now you say it") { env.speaker.stop(); at++ }
            else -> Primary("Done", onClick = ::finish)
        }
    }) {
        Panel(color = MaterialTheme.colorScheme.primaryContainer) { Scripts(m.title, s.settings, big = false) }
        if (now != null) key(at) {
            val line = env.you(m.to(now))
            Quiet(tr("%d of %d", at + 1, order.size))
            Text(tr("Who are they talking to?"), style = MaterialTheme.typography.titleLarge)
            if (picked != null) Told(env, m, now, big = true)
            else {
                Listen(env, line)
                if (mute || shown) Scripts(line, s.settings, english = false) else TextButton({ shown = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show the words")) }
            }
            people.forEach { h -> Choice(picked, h.label, now.label) { picked = h.label } }
        } else if (compare) {
            Text(tr("What changed?"), style = MaterialTheme.typography.titleLarge)
            people.forEach { Told(env, m, it) }
            Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Scripts(m.notice, s.settings, big = false) }
        } else {
            val h = people[person]; val line = env.you(m.to(h))
            Text(tr("Say it to each of them"), style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { people.forEachIndexed { i, p -> FilterChip(person == i, { env.speaker.stop(); person = i; shown = false }, { Text(tr(p.label), Modifier.padding(vertical = 10.dp)) }) } }
            key(person) {
                Look(1.5f) { Picture(env, h.picture(line), Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(14.dp))) }
                SayIt(env, line, false)
                if (shown) Panel { Scripts(line, s.settings, big = false); Listen(env, line) }
                else TextButton({ shown = true; if (!mute) env.speaker.say(line) }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show me one way to say it")) }
            }
            Quiet("Any way of saying it is fine, as long as it suits the person.")
        }
    }
}

/** The recordings made in one setting, with what to listen for there, and the other settings one tap away. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun SettingScreen(env: Env, first: TalkSetting, open: (String) -> Unit) {
    var id by rememberSaveable { mutableStateOf(first.id) }
    var many by rememberSaveable(id) { mutableIntStateOf(SOME) }
    val w = Ways.setting(id) ?: first; val by = env.bySetting(); val clips = by[w].orEmpty(); val notice = Ways.notice(w)
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    Page("Recordings by setting", env) {
        if (!env.packs.loaded) { Quiet("One moment…"); return@Page }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { TalkSetting.entries.filter { it in by || it == w }.forEach { o -> FilterChip(o == w, { env.speaker.stop(); id = o.id }, { Text(tr(o.label), Modifier.padding(vertical = 10.dp)) }) } }
        Text(tr("What to listen for"), style = MaterialTheme.typography.titleLarge)
        Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Scripts(notice, env.settings, big = false); Listen(env, notice) }
        clips.take(many).forEach { Voice(env, it, open) }
        if (clips.size > many) TextButton({ many += SOME }, Modifier.fillMaxWidth()) { Text(tr("Show more")) }
        if (clips.isEmpty()) More(env, open)
    }
}
private const val SOME = 12
