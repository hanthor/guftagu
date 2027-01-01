package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** What a story told inside a talk is called: in the learner's words, or by when it begins. */
@Composable private fun named(s: Inner) = s.name.trim().ifEmpty { tr("The story at %s", clock(s.from)) }

/** One talk about a recording, for a list. */
@Composable internal fun DiscussedEntry(env: Env, st: PrivateStory, open: (String) -> Unit) = Entry(st.toClip().title, null,
    listOfNotNull(tr("A talk about a recording"), clock(st.seconds), st.discussion!!.stories.size.let { if (it > 0) tr("Stories inside: %d", it) else null }).joinToString(" · "), false, Pic(env, "friends")) { open("${Discussions.ONE}:${st.id}") }

/** The way from a recording to talking about it with a second recording on, and the talks there are. */
@Composable internal fun TalkAbout(env: Env, recording: String, open: (String) -> Unit) {
    val st = env.privateLibrary.story(recording) ?: return
    if (st.newWord != null || st.retold != null) return
    if (env.storyRecorder.available) OutlinedButton({ open("${Discussions.PAGE}:$recording") }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Talk about it, and record the talk")) }
    Discussions.of(env.privateLibrary.stories, recording).forEach { DiscussedEntry(env, it, open) }
}

/** Plays somebody's recording to them and keeps the whole talk about it in a second one. Where they begin a story of their own, everything else makes way for it, and one tap marks it. */
@Composable fun DiscussScreen(env: Env, id: String, open: (String) -> Unit) {
    val lib = env.privateLibrary; val rec = env.storyRecorder; val s = env.store; val p = env.clips
    val story = lib.story(id)
    if (story == null) { LaunchedEffect(Unit) { env.back() }; return }
    val clip = story.toClip()
    val title = tr("Talk: %s", clip.title).take(80)
    val script = if (env.settings.hindiFirst) "hi" else "ur"
    var talk by remember { mutableStateOf(Discussion(id)) }
    var note by remember { mutableStateOf<String?>(null) }
    var keeping by remember { mutableStateOf(false) }
    /** Ends the recording and keeps it, with the stories marked in it. A talk can't be had twice, so it is kept however the page is left. */
    fun finish(then: (PrivateStory) -> Unit) {
        val marks = talk; keeping = true
        rec.stop { r ->
            keeping = false
            r.onSuccess { a -> val long = a.seconds.coerceAtLeast(1f)
                then(lib.saveStory(PrivateStory(PrivateStory.newId(now(), List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")), title, story.speaker, StorySource.IMPORT, a.stagedPath, a.ext, long, now(), script,
                    listOf(StoryDraftSegment(0f, long, "", "", "")), discussion = marks.end(long))))
            }.onFailure { note = it.message ?: "Recording failed." }
        }
        talk = Discussion(id)
    }
    DisposableEffect(Unit) { onDispose { p.stop(); env.speaker.stop(); if (rec.recording) finish {} } }
    val full = rec.recording && rec.elapsedSeconds >= Discussions.MOST
    LaunchedEffect(full) { if (full) { p.stop(); finish { note = "A recording can be half an hour long. This one is full and is kept. Start another, and go on talking." } } }
    CountTime(s, id, 1800)
    env.phone.StayAwake(rec.recording)

    Page("Talk about the recording", env, feedback = null, bottom = if (!rec.recording) { {
        Primary(if (keeping) "One moment…" else "Record our talk", Icons.Filled.FiberManualRecord, enabled = rec.available && !keeping) { env.speaker.stop(); p.stop(); note = null; talk = Discussion(id); env.withMic { rec.start { note = it }; Unit } }
    } } else { {
        Text(tr("Recording…") + " " + clock(rec.elapsedSeconds), style = MaterialTheme.typography.titleMedium)
        if (talk.telling) Primary("The story is over") { talk = talk.end(rec.elapsedSeconds) }
        else Primary("They've begun a story") { p.stop(); talk = talk.begin(rec.elapsedSeconds) }
        OutlinedButton({ p.stop(); finish { open("${Discussions.ONE}:${it.id}") } }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Icon(Icons.Filled.Stop, null); Spacer(Modifier.width(8.dp)); Text(tr("Stop recording")) }
    } }) {
        note?.let { Text(tr(it), style = MaterialTheme.typography.bodyLarge) }
        if (rec.recording && talk.telling) {
            ToListen(env)
            Quiet("This story is marked, so that you can hear it by itself.")
            return@Page
        }
        if (!rec.recording) {
            Text(tr("Play it to them, stop wherever you'd like to know more, and talk. A second recording keeps all of it: their story, your questions and what they say."), style = MaterialTheme.typography.bodyLarge)
            Panel { Quiet("Ask before you record anyone."); Scripts(Asking.MAY_I, s.settings, big = false); Listen(env, Asking.MAY_I) }
            Quiet("Play it out loud and not through headphones, so that it can be heard in the new recording too.")
        }
        Text(clip.title, style = MaterialTheme.typography.titleMedium)
        Player(env, clip, "Ask more about this") { at -> s.askMore(id, at) }
        // The stories told in an earlier talk, when that is what is being talked about.
        story.discussion?.stories?.forEach { x -> Part(env, clip, x) }
        val life = s.lives.values.find { id in it.recordings }
        val unclear = life?.let { it.unclear(it.from(id)) }.orEmpty()
        if (unclear.isNotEmpty()) Quiet(if (unclear.all { it.done }) "Everything you marked is clear now." else tr("Still to clear up: %d", unclear.count { !it.done }))
        fun change(m: Moment) { s.lives[life?.id]?.let { s.live(it.changeUnclear(m)) } }
        unclear.forEach { m -> Spot(env, clip, m, ::change) { FilterChip(m.done, { change(m.copy(done = !m.done)) }, { Text(tr("Clear now")) }) } }
        if (rec.recording) Quiet("When they begin a story of their own, let them tell it, and tap the button below.")
        else Discussions.of(lib.stories, id).let { all -> if (all.isNotEmpty()) { Text(tr("Your talks about it"), style = MaterialTheme.typography.titleMedium); all.forEach { DiscussedEntry(env, it, open) } } }
        Text(tr("Ways to ask"), style = MaterialTheme.typography.titleMedium)
        Phrases(env, Asking.CLEARING)
    }
}

/** A story told inside a talk, to hear by itself. */
@Composable private fun Part(env: Env, clip: Clip, x: Inner) {
    val p = env.clips; val on = p.on(clip, x.from) && p.playing
    TextButton({ env.speaker.stop(); if (on) p.stop() else p.play(clip, x.from, x.to) }, Modifier.heightIn(min = 48.dp)) {
        Icon(if (on) Icons.Filled.Stop else Icons.Filled.PlayArrow, tr(if (on) "Stop" else "Play")); Spacer(Modifier.width(6.dp)); Text(named(x) + " · " + clock(x.seconds)) }
}

/** One talk about a recording: hear all of it, or only the stories told inside it, and mark those that weren't marked at the time. */
@Composable fun DiscussedScreen(env: Env, id: String, open: (String) -> Unit) {
    val lib = env.privateLibrary; val p = env.clips
    val story = lib.story(id); val talk = story?.discussion
    if (story == null || talk == null) { LaunchedEffect(Unit) { env.back() }; return }
    val clip = story.toClip()
    var begun by rememberSaveable { mutableFloatStateOf(Discussion.NONE) }
    var going by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { p.stop() } }
    CountTime(env.store, id, 1800)
    fun change(f: (Discussion) -> Discussion) { lib.story(id)?.let { st -> val old = st.discussion ?: return; f(old).copy(open = Discussion.NONE).let { if (it != old) lib.saveStory(st.copy(discussion = it)) } } }
    val marking = begun >= 0

    Page(clip.title, env, feedback = null) {
        lib.story(talk.of)?.let { first -> Entry(first.toClip().title, null, tr("This talk is about it"), false) { open(if (first.discussion == null) "clip:${first.id}" else "${Discussions.ONE}:${first.id}") } }
        Player(env, clip, if (marking) "The story ends here" else "A story begins here", onEnd = { env.store.finish("clip:$id") }) { at ->
            if (marking) { change { it.copy(open = begun).end(at) }; begun = Discussion.NONE } else begun = talk.begin(at).open
        }
        if (marking) Row(verticalAlignment = Alignment.CenterVertically) { Text(tr("It begins at %s. Listen on to its end.", clock(begun)), Modifier.weight(1f)); TextButton({ begun = Discussion.NONE }) { Text(tr("Cancel")) } }
        Text(tr("Stories inside"), style = MaterialTheme.typography.titleLarge)
        if (talk.stories.isEmpty()) Quiet("None marked yet. Where they begin a story of their own, tap “A story begins here”.")
        talk.stories.forEachIndexed { n, x -> key(x.to, talk.stories.size) { Panel {
            Part(env, clip, x)
            var name by rememberSaveable { mutableStateOf(x.name) }
            OutlinedTextField(name, { v -> name = v.take(Discussion.LETTERS); change { it.name(n, name) } }, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("What is it about?")) }, singleLine = true)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton({ p.stop(); change { it.earlier(n) } }) { Text(tr("Begin a little earlier")) }
                TextButton({ p.stop(); change { it.later(n, story.seconds) } }) { Text(tr("End a little later")) }
                TextButton({ p.stop(); change { it.drop(n) } }) { Text(tr("Remove the mark")) }
            }
        } } }
        AskHere(env, clip)
        ListHere(env, clip, open)
        TalkAbout(env, id, open)
        Quiet("The talk stays on this phone only, with the names you give the stories. Once you've heard it to the end, it's on your listening shelf.")
        TextButton({ going = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Delete recording")) }
    }
    if (going) DeleteRecording(env, id, { going = false }) { env.back() }
}

/** Asks before a private recording goes. The talks about it have pieces of it in them, so they can go with it, as they must when whoever told it wants it gone. */
@Composable internal fun DeleteRecording(env: Env, id: String, close: () -> Unit, gone: () -> Unit) {
    val lib = env.privateLibrary; val talks = Discussions.all(lib.stories, id)
    fun delete(all: Boolean) { close(); env.clips.stop(); for (x in (if (all) talks.map { it.id } else emptyList()) + id) { lib.delete(x); env.passed.forget(PassOn.key(x)); env.store.unwork(x) }; gone() }
    AlertDialog(close, title = { Text(tr("Delete recording")) },
        text = { Text(tr("This private recording will be removed from this phone.") + if (talks.isEmpty()) "" else " " + tr("Pieces of it can still be heard in the talks you recorded about it.")) },
        confirmButton = { if (talks.isNotEmpty()) TextButton({ delete(true) }) { Text(tr("Delete the talks too")) }; TextButton({ delete(false) }) { Text(tr(if (talks.isEmpty()) "Delete recording" else "Delete only this")) } },
        dismissButton = { TextButton(close) { Text(tr("Cancel")) } })
}
