package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val Env.holds: (String) -> Boolean get() = { privateLibrary.story(it) != null }
private fun Env.lines() = AskMore.all(store.lives.values, holds)
private fun AskLine.marks(env: Env) = AskStep.entries.map { it.title to moment.state(it, env.holds) }

/** What a line is about: the learner's own words, or the place it was marked. */
@Composable private fun Subject(m: Moment) =
    if (m.note.isNotBlank()) Written(m.note) else Text(if (m.placed) tr("Something they said at %s", clock(m.at)) else tr("Something they mentioned"), style = MaterialTheme.typography.titleMedium)
/** Where it was mentioned: in the answer to another line, or in the story it all began with. */
@Composable private fun source(env: Env, l: AskLine) = l.parent?.note?.trim()?.ifEmpty { null } ?: (if (l.moment.from.isEmpty()) null else env.privateLibrary.story(l.from)?.toClip()?.title) ?: asked(env, l.talk)

/** The way in, once there is something on the list. */
@Composable fun AskMoreEntry(env: Env, open: (String) -> Unit) {
    val all = env.lines()
    if (all.isNotEmpty()) Entry("What to ask more about", null, tr("Still to ask about: %d", all.count { it.next == AskStep.RECORDED }) + " · " + tr("Being worked through: %d", all.count { it.next != null && it.next != AskStep.RECORDED }), all.all { it.next == null }, Pic(env, "friends")) { open(AskMore.PAGE) }
}

/** While somebody's recording plays, one tap puts the place on the list. With [open], it also shows what the recording itself came from. */
@Composable fun AskHere(env: Env, clip: Clip, open: ((String) -> Unit)? = null) {
    val story = env.privateLibrary.story(clip.id) ?: return
    // Single words and picture stories told again are nobody's own story.
    if (story.newWord != null || story.retold != null) return
    val p = env.clips; val s = env.store
    val at = if (p.on(clip)) p.position.coerceIn(0f, clip.seconds) else 0f
    OutlinedButton({ s.askMore(clip.id, at) }, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = at > 0f) { Text(tr("Ask more about this")) }
    val here = s.lives.values.sumOf { t -> if (clip.id in t.recordings) t.more(t.from(clip.id)).size else 0 }
    if (here > 0) Quiet(tr("On your list from this recording: %d", here))
    if (open != null) AskMore.origin(clip.id, s.lives.values, env.holds)?.let { l -> Entry("This came from another story", null, source(env, l), false) { open("${AskMore.ONE}:${l.key}") } }
}

/** Everything they brought up that is worth asking about, over all the stories, with what to go on with first. */
@Composable fun AskMoreScreen(env: Env, open: (String) -> Unit) {
    val all = env.lines()
    Page("What to ask more about", env, feedback = null) {
        Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr("Ask only about what they brought up"), style = MaterialTheme.typography.titleMedium)
            Text(tr("Each story mentions things that open the next one. Take one line at a time. This is your plan for the weeks ahead."), style = MaterialTheme.typography.bodyMedium)
        }
        if (all.isEmpty()) { Quiet("Nothing here yet. While you listen to somebody's recording, tap “Ask more about this” wherever they mention something you'd like to hear about.")
            OutlinedButton({ open("asking") }, Modifier.fillMaxWidth()) { Text(tr("Ask someone about their life")) } }
        val (done, going) = all.partition { it.next == null }
        going.forEachIndexed { i, l -> Line(env, l, i == 0, open) }
        if (done.isNotEmpty()) { Text(tr("Finished"), style = MaterialTheme.typography.titleMedium); done.forEach { Line(env, it, false, open) } }
        if (all.isNotEmpty()) Quiet("The list stays with your progress on this phone and in your backups. Leave out names and anything private.")
    }
}
@Composable private fun Line(env: Env, l: AskLine, first: Boolean, open: (String) -> Unit) = key(l.key) { Panel(onClick = { open("${AskMore.ONE}:${l.key}") }) {
    if (first) Text(tr("Do this next"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Subject(l.moment)
    Quiet(tr("From: %s", source(env, l)))
    Marks(l.marks(env))
} }

/** One line, from asking about it to hearing the answer again. The answer is marked like any other story, so it adds lines of its own. */
@Composable fun AskLineScreen(env: Env, key: String, open: (String) -> Unit) {
    val s = env.store; val lib = env.privateLibrary; val rec = env.storyRecorder
    val line = AskMore.find(key, s.lives, env.holds)
    if (line == null) { LaunchedEffect(Unit) { env.back() }; return }
    val t = line.talk; val m = line.moment; val step = line.next
    val here = m.place; val clip = lib.story(m.story)?.toClip()
    var note by remember { mutableStateOf<String?>(null) }
    var going by remember { mutableStateOf(false) }
    DisposableEffect(step) { onDispose { env.clips.stop(); env.speaker.stop(); if (rec.recording) rec.cancel() } }
    CountTime(s, step, 900)
    env.phone.StayAwake(rec.recording)
    fun change(f: (LifeTalk) -> LifeTalk) { s.lives[t.id]?.let { s.live(f(it)) } }
    val unclear = t.unclear(here)

    Page("Ask more about this", env, feedback = null, bottom = when (step) {
        null -> { { Primary("Close", onClick = env.back) } }
        AskStep.RECORDED -> null
        else -> { {
            val label = when (step) { AskStep.CLEARED -> "It's all clear now"; AskStep.WORDS -> "That's all of them"; AskStep.LOOKED -> "I've looked all through it"; else -> "I've heard it again" }
            Primary(label, enabled = step != AskStep.CLEARED || unclear.all { it.done }) { s.follow(t.id, m.n, step) }
        } }
    }) {
        if (rec.recording) { if (m.note.isNotBlank()) Written(m.note) }
        else {
            Quiet(tr("From: %s", source(env, line)))
            Spot(env, lib.story(line.from)?.toClip(), m, { c -> change { it.changeMore(c) } }) {}
            Marks(line.marks(env))
            // For a step ticked too soon.
            if (m.did.isNotEmpty() && m.recorded(env.holds)) TextButton({ change { it.changeMore(m.copy(did = m.did - m.did.max())) } }, contentPadding = PaddingValues(0.dp)) { Text(tr("Step before")) }
        }
        when (step) {
            AskStep.RECORDED -> {
                if (!rec.recording) { Text(tr("Ask about this alone, and then let them talk."), style = MaterialTheme.typography.bodyLarge)
                    Quiet("Only what they brought up themselves. The rest can wait until they do.")
                    if (!t.far) Phrases(env, Asking.MENTIONED + Asking.MORE) }
                if (t.far) Afar(env, listOf(Asking.MENTIONED.first(), Asking.SEND_ME), open, m.note) else ToListen(env)
                Recorder(env, t.copy(step = LifeStep.MORE, pick = m.n), m.story, t.far, open, { note = it }) { r -> note = null; s.answer(t.id, m.n, r) }
            }
            AskStep.CLEARED -> {
                Text(tr("Listen on your own first, and mark each place you didn't follow. Then play them those places, and talk until it's clear."), style = MaterialTheme.typography.bodyLarge)
                if (clip != null) Player(env, clip, "Not clear here", more = { at -> change { it.markMore(at, from = here) } }, listed = t.more(here).size) { at -> change { it.markUnclear(at, from = here) } }
                else Quiet("You have it outside the app. Play it there, and note here in words what you'd mark.")
                if (unclear.any { !it.done }) Quiet(tr("Still to clear up: %d", unclear.count { !it.done }))
                unclear.forEach { u -> Spot(env, clip, u, { c -> change { it.changeUnclear(c) } }) {
                    FilterChip(u.done, { change { it.changeUnclear(u.copy(done = !u.done)) } }, { Text(tr("Clear now")) })
                    TextButton({ change { it.dropUnclear(u.n) } }) { Text(tr("Remove")) }
                } }
                Words("Something that wasn't clear") { w -> change { it.markUnclear(note = w, from = here) } }
                if (!t.far) TalkAbout(env, m.story, open)
                Text(tr("Ways to ask"), style = MaterialTheme.typography.titleMedium)
                Phrases(env, Asking.CLEARING)
            }
            AskStep.WORDS -> {
                Quiet("New words are worth keeping. Record each one: the word, a sentence that explains it, and the word again.")
                if (clip != null) { PlayBar(env, clip); OutlinedButton({ open("studio:edit:${m.story}") }, Modifier.fillMaxWidth()) { Text(tr("Keep the new words")) } }
            }
            AskStep.LOOKED -> {
                Text(tr("Listen once more, for what they mentioned and didn't explain: a person, a place, a year. Mark each one you'd like to hear about."), style = MaterialTheme.typography.bodyLarge)
                Quiet("Only what they brought up themselves. The rest can wait until they do.")
                Marking(env, clip, t.more(here), "Ask more about this", "Something they mentioned", {}, { a, n -> change { it.markMore(a, n, here) } }, { c -> change { it.changeMore(c) } }, { n -> change { it.dropMore(n) } })
            }
            AskStep.HEARD -> {
                Text(tr("Now that it's clear, hear all of it again without stopping. Notice how much more you follow."), style = MaterialTheme.typography.bodyLarge)
                (listOfNotNull(lib.story(line.from)?.toClip(), clip)).distinctBy { it.id }.forEach { c -> Panel { Text(c.title, style = MaterialTheme.typography.titleMedium); PlayBar(env, c) } }
                if (clip == null) Quiet("Play it wherever you kept it.")
            }
            null -> clip?.let { c -> Panel { Text(c.title, style = MaterialTheme.typography.titleMedium); PlayBar(env, c) } }
        }
        if (step == null || step == AskStep.HEARD) t.more(here).takeIf { here.isNotEmpty() && it.isNotEmpty() }?.let { opened ->
            Text(tr("What this one opened"), style = MaterialTheme.typography.titleMedium)
            opened.forEach { o -> Entry(o.note.ifBlank { if (o.placed) tr("Something they said at %s", clock(o.at)) else tr("Something they mentioned") }, null, "", o.next(env.holds) == null) { open("${AskMore.ONE}:${t.id}:${o.n}") } }
        }
        note?.let { Quiet(it) }
        // What they mentioned may be one of many: "after supper I read".
        if (!rec.recording) TextButton({ open("${LifeLists.PAGE}:${LifeLists.line(line.key)}") }, contentPadding = PaddingValues(0.dp)) { Text(tr("Start a list from this")) }
        if (!rec.recording) TextButton({ going = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Take it off the list")) }
    }
    if (going) AlertDialog({ going = false }, title = { Text(tr("Take it off the list?")) }, text = { Text(tr("What you put down about it goes too. A recording of it stays.")) },
        confirmButton = { TextButton({ going = false; change { it.dropMore(m.n) } }) { Text(tr("Remove")) } },
        dismissButton = { TextButton({ going = false }) { Text(tr("Cancel")) } })
}
