package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

internal const val BEHIND = "What was really going on?"
@Composable private fun Heading(text: String) = Text(tr(text), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
private fun Env.toAsk() = Behind.order(store.toAsk.values)
@Composable private fun standing(a: ToAsk) = tr(if (a.clear) "Clear now" else if (a.said.isEmpty()) "Nobody has explained it yet" else "Somebody has explained it")
/** What it is about, in a line: the question, the learner's own words, or the place. */
@Composable private fun about(env: Env, a: ToAsk) = Behind.find(a.ask)?.let { env.gist(it.line) } ?: a.note.ifBlank { if (a.placed) tr("Something they said at %s", clock(a.at)) else tr("Something they mentioned") }
/** Where it came up: the recording, or what the learner called it. */
@Composable private fun source(env: Env, a: ToAsk) = if (a.recording.isEmpty()) a.note.takeIf { a.ask.isNotEmpty() }?.ifBlank { null } ?: tr("Something you heard elsewhere") else env.clip(a.recording)?.let { called(it) } ?: tr("A recording that isn't here any more")

/** The way in from Practise. */
@Composable internal fun BehindEntry(env: Env, open: (String) -> Unit) {
    val n = env.store.toAsk.values.count { !it.clear }
    Entry(BEHIND, null, if (n > 0) tr("To ask a friend: %d", n) else tr("Talk over a recording: who they are, why they say it like that, and what you'd have done"), false, Pic(env, "voices")) { open(Behind.PAGE) }
}

/** The way in from a recording, once a learner follows enough to wonder about the people in it. */
@Composable internal fun BehindHere(env: Env, clip: Clip, open: (String) -> Unit) {
    if (env.settings.effectivePhase >= Behind.FROM) OutlinedButton({ env.clips.stop(); open(Behind.key(clip.id)) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr(BEHIND)) }
}

/** What the learner kept to ask a friend, brought up again on Today. */
@Composable internal fun AskFriendCard(env: Env, open: (String) -> Unit) {
    val a = Behind.today(env.store) ?: return
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr("Ask a friend"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Written(about(env, a)); Quiet(tr("From: %s", source(env, a)))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ open("${Behind.ASK}:${a.id}") }) { Text(tr("Open it")) }
            TextButton({ Behind.later(env.store, a.id) }) { Text(tr("Not now")) }
        }
    }
}

/** What can be talked over: recordings heard lately, or something from elsewhere. Above them, what waits for a friend. */
@Composable fun BehindScreen(env: Env, open: (String) -> Unit) = Page(BEHIND, env, feedback = null) {
    val s = env.store
    Text(tr("You followed the words. Now talk about the people: your guide or a friend knows things that no dictionary has."), style = MaterialTheme.typography.bodyLarge)
    if (s.toAsk.isNotEmpty()) Entry("What to ask a friend", null, tr("To ask a friend: %d", s.toAsk.values.count { !it.clear }), s.toAsk.values.all { it.clear }, Pic(env, "friends")) { open(Behind.ASK) }
    Heading("Recordings you've heard")
    val noticed = env.sights.stories()
    val recent = Behind.recent(s.finished) { id -> id !in noticed && !NewWords.mine(id) && !Retellings.mine(id) && env.clip(id) != null }.mapNotNull(env::clip)
    if (recent.isEmpty()) Quiet("Once you've heard a recording to the end, you can talk it over here.")
    recent.forEach { c -> key(c.id) { Entry(called(c), null, tr(Behind.kind(c).label) + " · " + clock(c.seconds), Behind.key(c.id) in s.finished) { open(Behind.key(c.id)) } } }
    Heading("Something you heard elsewhere")
    Quiet("In a film, on the radio, or from people beside you on the bus.")
    BehindKind.entries.forEach { k -> Entry(k.label, null, tr(k.sub), false) { open(Behind.key(k.wire)) } }
}

/** The questions, a side at a time. [of] is a recording's id, or a kind's for something heard elsewhere. What nobody here can answer goes on the list for a friend. */
@Composable fun BehindTalkScreen(env: Env, of: String, open: (String) -> Unit) {
    val s = env.store; val clip = env.clip(of); val here = if (clip == null) "" else of
    var wire by rememberSaveable(of) { mutableStateOf((clip?.let(Behind::kind) ?: Behind.kind(of))?.wire.orEmpty()) }
    val kind = Behind.kind(wire)
    if (kind == null) { LaunchedEffect(Unit) { env.back() }; return }
    var step by rememberSaveable(of) { mutableIntStateOf(0) }
    var what by rememberSaveable(of) { mutableStateOf("") }
    val side = BehindSide.entries[step]; val last = step == BehindSide.entries.lastIndex
    DisposableEffect(Unit) { onDispose { env.clips.stop(); env.speaker.stop() } }
    CountTime(s, step, 900)
    Page(BEHIND, env, progress = (step + 1f) / BehindSide.entries.size, feedback = null, bottom = {
        Primary(if (last) "We've talked it over" else "Next") { env.speaker.stop(); env.clips.stop(); if (last) { s.finish(Behind.key(of)); env.back() } else step++ }
        if (step > 0) TextButton({ env.speaker.stop(); step-- }, Modifier.fillMaxWidth()) { Text(tr("Step before")) }
    }) {
        if (clip != null) { Text(called(clip), style = MaterialTheme.typography.titleMedium); Player(env, clip, "Ask a friend about this place") { at -> Behind.keep(s, here, at = at) } }
        else OutlinedTextField(what, { what = it.take(Meeting.WHO) }, Modifier.fillMaxWidth().testTag("behind-what"), textStyle = freeText(), label = { Text(tr("What did you hear, and where?")) }, singleLine = true)
        if (step == 0) {
            if (clip != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { BehindKind.entries.forEach { k -> FilterChip(kind == k, { wire = k.wire }, { Text(tr(k.label)) }) } }
            Quiet("Take the questions that suit it and leave the rest. On your own, say aloud what you think, and keep what you can't know for a friend.")
        }
        Heading(side.label)
        Behind.asks(kind, side).forEach { q -> key(q.id) { Panel {
            val kept = Behind.kept(s.toAsk.values, here, q.id, what)
            Scripts(q.line, s.settings, big = false); Listen(env, q.line)
            FilterChip(kept != null, { if (kept != null) s.unask(kept.id) else Behind.keep(s, here, q.id, if (clip == null) what else "") }, { Text(tr("Ask a friend")) })
        } } }
        if (last) Words("Something else that only a person can explain") { Behind.keep(s, here, note = it) }
        s.toAsk.values.count { it.recording == here && !it.clear }.let { n -> if (n > 0 && clip != null) Quiet(tr("On your list from this recording: %d", n)) }
    }
}

/** Everything kept to ask a friend, what is still open first. */
@Composable fun AskFriendsScreen(env: Env, open: (String) -> Unit) = Page("What to ask a friend", env, feedback = null) {
    val all = env.toAsk()
    Quiet("Some things only a person can explain. They come up again on Today, and when you sit down with your guide.")
    if (all.isEmpty()) Quiet("Nothing here yet. While you talk a recording over, tap “Ask a friend” wherever neither of you knows.")
    all.forEach { a -> key(a.id) { Entry(about(env, a), null, tr("From: %s", source(env, a)) + "\n" + standing(a), a.clear) { open("${Behind.ASK}:${a.id}") } } }
    if (all.isEmpty()) OutlinedButton({ open(Behind.PAGE) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr(BEHIND)) }
    else Quiet("What you put down stays with your progress on this phone and in your backups. Leave out names and anything private.")
}

/** One of them: what it is, the place to play them, how to ask, and what they said. */
@Composable fun AskFriendScreen(env: Env, id: Int) {
    val s = env.store; val a = s.toAsk[id]
    if (a == null) { LaunchedEffect(Unit) { env.back() }; return }
    val clip = env.clip(a.recording); val asked = Behind.find(a.ask)
    var note by rememberSaveable(id) { mutableStateOf(a.note) }
    var sure by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { env.clips.stop(); env.speaker.stop() } }
    Page("Ask a friend", env, feedback = null, bottom = {
        Primary(if (a.clear) "It isn't clear after all" else "It's clear now") { Behind.clear(s, id, !a.clear) }
        if (!a.clear) TextButton({ Behind.later(s, id); env.back() }, Modifier.fillMaxWidth()) { Text(tr("Not now")) }
    }) {
        Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            if (asked != null) { Scripts(asked.line, s.settings, big = false); Listen(env, asked.line) } else Text(about(env, a), style = MaterialTheme.typography.titleMedium)
            Quiet(tr("From: %s", source(env, a)) + " · " + standing(a))
        }
        if (clip != null) { Quiet(if (a.placed) "Play them this place" else "Play it to them"); if (a.placed) PlayBar(env, clip, a.from, a.to(clip.seconds), alone = false) else PlayBar(env, clip) }
        OutlinedTextField(note, { note = it.take(Behind.LETTERS); Behind.note(s, id, note) }, Modifier.fillMaxWidth().testTag("behind-note"), textStyle = freeText(), label = { Text(tr("What is it about?")) })
        if (!a.clear) { Heading("Ways to ask"); Phrases(env, Behind.asking) }
        Heading("What they said")
        a.said.forEach { Panel { Quiet(ago(env, it.day)); Text(it.text, style = freeText()) } }
        if (!a.clear) {
            if (a.said.isNotEmpty()) Quiet("Ask somebody else too. People don't always see it the same way.")
            Words("What they said, in a few words") { Behind.told(s, id, it) }
        }
        TextButton({ if (sure) { env.back(); s.unask(id) } else sure = true }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (sure) "Tap again to remove it" else "Remove")) }
    }
}
