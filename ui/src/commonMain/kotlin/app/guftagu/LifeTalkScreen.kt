package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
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

/** The stories being worked through and those finished, for the list of questions. */
@Composable fun LifeTalks(env: Env, open: (String) -> Unit) {
    val all = env.store.lives.values.sortedByDescending { it.id }
    if (all.isEmpty()) return
    val (done, going) = all.partition { it.done }
    if (going.isNotEmpty()) Text(tr("Carry on with a story"), style = MaterialTheme.typography.titleMedium)
    going.forEach { t -> val step = t.at { env.privateLibrary.story(it) != null }
        Entry(asked(env, t), null, tr("Step %d of %d", step.ordinal + 1, LifeStep.WAY.size) + " · " + tr(step.title), false) { open("lifetalk:${t.id}") } }
    if (done.isNotEmpty()) Text(tr("Stories you've been told"), style = MaterialTheme.typography.titleMedium)
    done.forEach { t -> Entry(asked(env, t), null, if (t.leftToAsk.isEmpty()) "" else tr("Still to ask about: %d", t.leftToAsk.size), true) { open("lifetalk:${t.id}") } }
}
internal fun question(t: LifeTalk) = Asking.OPENERS.find { it.first == t.ask }?.second ?: Asking.OPENERS.first().second
/** What a story is called: its question, or its recording's own title where it began with a recording. */
@Composable internal fun asked(env: Env, t: LifeTalk) = if (t.ask.isEmpty()) env.privateLibrary.story(t.story)?.toClip()?.title ?: tr("The recording") else env.gist(question(t))

/** One story from somebody's life, from the first question to telling it back to them. Whatever is done on it is kept at once, so that it can be left at any step. */
@Composable fun LifeTalkScreen(env: Env, id: Int, open: (String) -> Unit) {
    val s = env.store; val lib = env.privateLibrary
    val kept = s.lives[id]
    if (kept == null) { LaunchedEffect(Unit) { env.back() }; return }
    val has = { story: String -> lib.story(story) != null }
    val t = kept.copy(step = kept.at(has))
    val step = t.step
    val rec = env.storyRecorder
    var note by remember { mutableStateOf<String?>(null) }
    var heard by rememberSaveable(step) { mutableStateOf(false) }
    DisposableEffect(step) { onDispose { env.clips.stop(); env.speaker.stop(); if (rec.recording) rec.cancel() } }
    CountTime(s, step, 900)
    env.phone.StayAwake(rec.recording)
    // From what is kept now, not from what was on screen when the button was drawn.
    fun change(f: (LifeTalk) -> LifeTalk) { s.lives[id]?.let { s.live(f(it.copy(step = it.at(has)))) } }

    Page(step.title, env, if (t.done) null else step.ordinal / LifeStep.WAY.size.toFloat(), bottom = {
        when {
            t.done -> { if (t.leftToAsk.isNotEmpty()) OutlinedButton({ change { it.another() } }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Ask about something else")) }; Primary("Close", onClick = env.back) }
            // While recording there is one thing to do, and it's on the page.
            rec.recording -> {}
            else -> {
                val file = lib.story(t.story)
                val listening = step == LifeStep.LISTEN && file != null && !heard
                if (listening) TextButton({ heard = true }, Modifier.fillMaxWidth()) { Text(tr("Skip ahead")) }
                if (step == LifeStep.MORE && !t.ready(has)) TextButton({ change { it.copy(step = LifeStep.AGAIN) } }, Modifier.fillMaxWidth()) { Text(tr("I'll ask them another day")) }
                Primary(if (step == LifeStep.TELL) "Finish" else "Next step", enabled = t.ready(has) && !listening) { note = null; s.lives[id]?.let { k -> s.step(k.copy(step = k.at(has))) } }
            }
        }
    }) {
        if (!t.done) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Step %d of %d", step.ordinal + 1, LifeStep.WAY.size), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            if (step != LifeStep.RECORD && !rec.recording) TextButton({ change { it.back() } }) { Text(tr("Step before")) }
        }
        val clip = lib.story(t.story)?.toClip()
        when (step) {
            LifeStep.RECORD -> {
                if (!rec.recording) {
                    Text(tr("One question, and then the story is theirs. Whatever they choose to tell is right."), style = MaterialTheme.typography.bodyLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!t.far, { change { it.copy(far = false) } }, { Text(tr("They're here with me")) })
                        FilterChip(t.far, { change { it.copy(far = true) } }, { Text(tr("They're far away")) })
                    }
                }
                Panel { Scripts(question(t), s.settings); if (!rec.recording) Listen(env, question(t)) }
                if (t.far) Afar(env, listOf(question(t), Asking.SEND_ME), open) else {
                    if (!rec.recording) Panel { Quiet("Ask before you record anyone."); Scripts(Asking.MAY_I, s.settings, big = false); Listen(env, Asking.MAY_I) }
                    ToListen(env)
                }
                Recorder(env, t, t.story, t.far, open, { note = it }) { r -> note = null; change { it.recorded(r) } }
            }
            LifeStep.LISTEN -> {
                Text(tr("Hear it right through first. Then hear it again, and mark each place you didn't follow. You'll ask them about those."), style = MaterialTheme.typography.bodyLarge)
                Marking(env, clip, t.unclear(""), "Not clear here", "Something that wasn't clear", { heard = true }, { a, n -> change { it.markUnclear(a, n) } }, { m -> change { it.changeUnclear(m) } }, { n -> change { it.dropUnclear(n) } },
                    more = { a -> change { it.markMore(a) } }, listed = t.more("").size)
            }
            LifeStep.CLEAR -> {
                Text(tr(if (t.far) "Call them, play them each place you marked, and talk until it's clear." else "Play them each place you marked, and talk until it's clear."), style = MaterialTheme.typography.bodyLarge)
                if (t.unclear("").isEmpty()) Quiet("You marked nothing. Play it through together all the same, and stop wherever you'd like to know more.")
                else Quiet(if (t.leftUnclear == 0) "Everything you marked is clear now." else tr("Still to clear up: %d", t.leftUnclear))
                t.unclear("").forEach { m -> Spot(env, clip, m, { c -> change { it.changeUnclear(c) } }) {
                    FilterChip(m.done, { change { it.changeUnclear(m.copy(done = !m.done)) } }, { Text(tr("Clear now")) })
                } }
                clip?.let { Player(env, it, "Not clear here", more = { at -> change { x -> x.markMore(at) } }, listed = t.more("").size) { at -> change { x -> x.markUnclear(at) } } }
                if (!t.far) TalkAbout(env, t.story, open)
                Text(tr("Ways to ask"), style = MaterialTheme.typography.titleMedium)
                Phrases(env, Asking.CLEARING)
                if (clip != null) { Quiet("New words are worth keeping. Record each one: the word, a sentence that explains it, and the word again.")
                    OutlinedButton({ open("studio:edit:${t.story}") }, Modifier.fillMaxWidth()) { Text(tr("Keep the new words")) } }
            }
            LifeStep.FIND -> {
                Text(tr("Listen once more, for what they mentioned and didn't explain: a person, a place, a year. Mark each one you'd like to hear about."), style = MaterialTheme.typography.bodyLarge)
                Quiet("Only what they brought up themselves. The rest can wait until they do.")
                Marking(env, clip, t.more(""), "Ask more about this", "Something they mentioned", {}, { a, n -> change { it.markMore(a, n) } }, { m -> change { it.changeMore(m) } }, { n -> change { it.dropMore(n) } })
                if (t.leftToAsk.isEmpty()) Quiet("With nothing marked, the next step is to listen again.")
            }
            LifeStep.MORE -> {
                val picked = t.picked
                if (!rec.recording) {
                    Text(tr("Choose one thing they mentioned, and ask about that alone."), style = MaterialTheme.typography.bodyLarge)
                    (t.leftToAsk + listOfNotNull(picked)).distinctBy { it.n }.forEach { m -> Spot(env, if (m.from.isEmpty()) clip else lib.story(m.from)?.toClip(), m, { c -> change { it.changeMore(c) } }) {
                        FilterChip(m.n == t.pick, { change { it.copy(pick = m.n) } }, { Text(tr("Ask about this")) })
                    } }
                    if (picked != null && !t.far) Phrases(env, Asking.MENTIONED + Asking.MORE)
                } else if (picked != null && picked.note.isNotBlank()) Written(picked.note)
                if (picked != null) {
                    if (t.far) Afar(env, listOf(Asking.MENTIONED.first(), Asking.SEND_ME), open, picked.note) else ToListen(env)
                    Recorder(env, t, picked.story, t.far, open, { note = it }) { r -> note = null; change { it.recorded(r) } }
                }
            }
            LifeStep.AGAIN -> {
                Text(tr("Now that it's clear, hear all of it again without stopping. Notice how much more you follow."), style = MaterialTheme.typography.bodyLarge)
                val all = t.recordings.mapNotNull { lib.story(it)?.toClip() }
                all.forEach { c -> Panel { Text(c.title, style = MaterialTheme.typography.titleMedium); PlayBar(env, c, alone = true); AskHere(env, c); ListHere(env, c, open) } }
                if (all.isEmpty()) Quiet("Play it wherever you kept it.") else Quiet("From here on they're on your listening shelf too.")
            }
            LifeStep.TELL -> {
                Text(tr(if (t.far) "Call them, or send them a message, and tell them their story as you understood it. They'll put right what you missed." else "Tell them their story as you understood it. They'll put right what you missed."), style = MaterialTheme.typography.bodyLarge)
                Phrases(env, Asking.UNDERSTOOD)
                var sum by rememberSaveable { mutableStateOf(t.sum) }
                Text(tr("What did you understand?"), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(sum, { v -> sum = v.take(1000); change { it.copy(sum = sum) } }, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("A few words are enough")) }, minLines = 3)
                Quiet("This stays with your progress on this phone and in your backups. Leave out names and anything private.")
            }
            LifeStep.DONE -> {
                Panel { Scripts(question(t), s.settings, big = false); if (t.sum.isNotBlank()) Written(t.sum) }
                t.recordings.mapNotNull { lib.story(it)?.toClip() }.forEach { c -> Panel { Text(c.title, style = MaterialTheme.typography.titleMedium); PlayBar(env, c) } }
                if (t.leftToAsk.isNotEmpty()) { Text(tr("Still to ask about: %d", t.leftToAsk.size), style = MaterialTheme.typography.titleMedium); t.leftToAsk.filter { it.note.isNotBlank() }.forEach { Written(it.note) } }
                AskMoreEntry(env, open)
                lib.story(t.story)?.let { st -> Entry("May you pass this on?", null, tr("Tell it to many people"), false) { open("${PassOn.PAGE}:${PassOn.key(st.id)}") } }
            }
        }
        note?.let { Quiet(it) }
        if (!rec.recording) {
            var sure by remember { mutableStateOf(false) }
            if (!sure) TextButton({ sure = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Remove these steps")) }
            else Panel { Quiet("The marks and notes go. The recordings stay under Personal recordings."); Row { TextButton({ s.unlive(id) }) { Text(tr("Remove")) }; TextButton({ sure = false }) { Text(tr("Keep it")) } } }
        }
    }
}

/** How to listen, and small words that show it. While somebody is talking this is all there is to read. */
@Composable internal fun ToListen(env: Env) = Panel(color = MaterialTheme.colorScheme.primaryContainer) {
    Text(tr("You're there to listen"), style = MaterialTheme.typography.titleMedium)
    Text(tr("Look at them, nod, and let a silence be. Don't correct, and don't tell your own story yet."), style = MaterialTheme.typography.bodyMedium)
    val quiet = env.storyRecorder.recording
    Asking.HEARING.forEach { l -> val line = env.mine(l)
        Row(verticalAlignment = Alignment.CenterVertically) { Scripts(line, env.settings, Modifier.weight(1f), big = false)
            // The phone's voice would end up in the recording.
            if (!quiet && env.speaker.available) IconButton({ env.speaker.say(line) }) { Icon(Icons.Filled.PlayArrow, tr("Listen")) } }
    }
}

@Composable internal fun Phrases(env: Env, lines: List<Line>) = lines.forEach { l -> val line = env.mine(l); Panel { Scripts(line, env.settings, big = false)
    // The phone's voice would end up in the recording.
    if (!env.storyRecorder.recording) Listen(env, line) } }

/** For someone on another phone: what to send them, and how their recording gets here. */
@Composable internal fun Afar(env: Env, lines: List<Line>, open: (String) -> Unit, about: String = "") {
    Panel {
        lines.drop(1).forEach { Scripts(it, env.settings, big = false) }
        val hindi = env.settings.hindiFirst
        Button({ env.phone.share((listOf(about.trim()) + lines.map { if (hindi) it.hi else it.ur }).filter { it.isNotEmpty() }.joinToString("\n\n")) }, Modifier.fillMaxWidth()) { Text(tr("Send them the question")) }
    }
    if (env.phone.canPair) { Quiet("If they have Guftagu too, pair the phones once. What they record then comes straight here.")
        OutlinedButton({ open("pair:learner") }, Modifier.fillMaxWidth()) { Text(tr("Pair the two phones")) } }
}

/** Gets a recording for this step: made here, sent from another phone, or kept outside the app. [chosen] is the one it has. */
@Composable internal fun Recorder(env: Env, t: LifeTalk, chosen: String, far: Boolean, open: (String) -> Unit, say: (String?) -> Unit, take: (String) -> Unit) {
    val rec = env.storyRecorder; val lib = env.privateLibrary
    val clip = lib.story(chosen)?.toClip()
    val title = env.gist(if (t.step == LifeStep.MORE) Asking.MENTIONED.first() else question(t)).let { q -> t.picked?.note?.trim()?.takeIf { t.step == LifeStep.MORE && it.isNotEmpty() } ?: q }.take(80)
    var who by rememberSaveable { mutableStateOf(lib.story(t.story)?.speaker.orEmpty()) }
    if (rec.recording) Panel {
        Text(tr("Recording…") + " " + clock(rec.elapsedSeconds), style = MaterialTheme.typography.titleLarge)
        Button({ rec.stop { r -> r.onSuccess { a ->
            val saved = lib.saveStory(PrivateStory(PrivateStory.newId(now(), List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")), title, who.trim(), StorySource.IMPORT, a.stagedPath, a.ext, a.seconds.coerceAtLeast(1f), now(),
                if (env.settings.hindiFirst) "hi" else "ur", listOf(StoryDraftSegment(0f, a.seconds.coerceAtLeast(1f), "", "", ""))))
            take(saved.id)
        }.onFailure { say(it.message ?: "Recording failed.") } } }, Modifier.fillMaxWidth().heightIn(min = 54.dp)) { Icon(Icons.Filled.Stop, null); Spacer(Modifier.width(8.dp)); Text(tr("Stop recording")) }
    } else {
        if (clip != null) Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Text(tr("The recording"), style = MaterialTheme.typography.titleMedium); PlayBar(env, clip) }
        if (!far && rec.available) {
            OutlinedTextField(who, { who = it.take(40) }, Modifier.fillMaxWidth(), label = { Text(tr("Who is telling it? This stays on the phone.")) }, singleLine = true)
            val start = { env.speaker.stop(); env.clips.stop(); env.withMic { rec.start { say(it) }; Unit } }
            val face: @Composable RowScope.() -> Unit = { Icon(Icons.Filled.FiberManualRecord, null); Spacer(Modifier.width(8.dp)); Text(tr(if (clip == null) "Start recording" else "Record again")) }
            if (clip == null) Button(start, Modifier.fillMaxWidth().heightIn(min = 54.dp), content = face) else OutlinedButton(start, Modifier.fillMaxWidth(), content = face)
        }
        // What came from another phone, the latest first, less what this or another story already uses and what was recorded for a picture story, an everyday event, something the learner watched or something they told.
        val used = env.store.lives.values.flatMap { it.recordings }.toSet() + env.store.events.values.map { it.story } + env.store.tales.values.flatMap { t -> t.parts.map { it.story } } + env.sights.stories()
        val others = lib.stories.filter { it.id !in used && it.newWord == null && it.retold == null && it.discussion == null && it.friend.isEmpty() && (it.source != StorySource.NURTURER || it.sent) }.sortedByDescending { it.createdAt }.take(5)
        if (others.isNotEmpty()) Text(tr(if (far) "Choose what they sent" else "Or choose one you have"), style = MaterialTheme.typography.titleMedium)
        else if (far) Quiet("When their recording is on this phone, it shows up here.")
        others.forEach { st -> val c = st.toClip(); Entry(c.title, null, clock(st.seconds), false) { take(st.id) } }
        if (env.phone.canImportAudio) {
            val pick = env.phone.audioPicker { a, trouble -> if (a != null) { env.pendingImport = a; open("studio:import") } else if (!trouble.isNullOrBlank()) say(trouble) }
            OutlinedButton(pick, Modifier.fillMaxWidth()) { Text(tr("Import a recording")) }
        }
        if (chosen == LifeTalk.ELSEWHERE) Quiet("You have it outside the app. Play it there, and note here in words what you'd mark.")
        else if (clip == null) TextButton({ take(LifeTalk.ELSEWHERE) }, Modifier.fillMaxWidth()) { Text(tr("I have it outside the app, or they'd rather not be recorded")) }
    }
}

/** Plays a long recording, stops and goes on from there, goes back a phrase, and marks the place, each with one tap. With [more], a second button puts the place on the list to ask more about, which has [listed] from this recording. With [part], from one second to another, it plays only that. */
@Composable internal fun Player(env: Env, clip: Clip, label: String, onEnd: () -> Unit = {}, more: ((Float) -> Unit)? = null, listed: Int = 0, part: Pair<Float, Float> = 0f to clip.seconds, mark: (Float) -> Unit) {
    val p = env.clips
    val (start, end) = part
    // What plays of the same recording outside this part isn't this player's.
    val mine = p.on(clip) && p.position in start - 0.5f..end + 0.5f
    val at = if (mine) p.position.coerceIn(start, end) else start
    val playing = mine && p.playing
    fun from(x: Float) { env.speaker.stop(); p.play(clip, x.coerceIn(start, end), end, onEnd = onEnd) }
    Look(0.8f) { Panel {
        var drag by remember { mutableStateOf<Float?>(null) }
        Slider(drag ?: ((at - start) / (end - start)), { drag = it }, Modifier.fillMaxWidth(), onValueChangeFinished = { drag?.let { from(start + it * (end - start)) }; drag = null })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton({ if (playing) p.stop() else from(if (at >= end - 0.5f) start else at) }, Modifier.heightIn(min = 48.dp)) {
                Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text(tr(if (playing) "Stop" else "Play")) }
            TextButton({ from(at - LifeTalk.PHRASE) }, enabled = at > start) { Text(tr("Back a little")) }
            Text(clock(at) + " / " + clock(end), color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false)
        }
        Button({ mark(at) }, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = at > start) { Text(tr(label)) }
        if (more != null) { OutlinedButton({ more(at) }, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = at > start) { Text(tr("Ask more about this")) }
            if (listed > 0) Quiet(tr("On your list from this recording: %d", listed)) }
        if (mine && p.failed) Quiet("This recording didn't play. Try again, or restart the app.")
    } }
}

/** The recording with a button that marks a place, the places marked, and a way to add one in words. */
@Composable internal fun Marking(env: Env, clip: Clip?, marks: List<Moment>, label: String, hint: String, onEnd: () -> Unit, mark: (Float, String) -> Unit, change: (Moment) -> Unit, drop: (Int) -> Unit, more: ((Float) -> Unit)? = null, listed: Int = 0) {
    if (clip != null) Player(env, clip, label, onEnd, more, listed) { mark(it, "") } else Quiet("Play it wherever you kept it, and note here what you'd mark.")
    marks.forEach { m -> Spot(env, clip, m, change) { IconButton({ drop(m.n) }) { Icon(Icons.Filled.Close, tr("Delete")) } } }
    Words(hint) { mark(Moment.NOWHERE, it) }
}

/** A place to put something down in words, where it isn't marked in a recording. */
@Composable internal fun Words(hint: String, add: (String) -> Unit) {
    var words by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(words, { words = it.take(200) }, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr(hint)) })
    if (words.isNotBlank()) OutlinedButton({ add(words.trim()); words = "" }, Modifier.fillMaxWidth()) { Text(tr("Add it")) }
}

/** One marked place: hear it with what is around it, and say in a word what it was. */
@Composable internal fun Spot(env: Env, clip: Clip?, m: Moment, change: (Moment) -> Unit, beside: @Composable () -> Unit) = key(m.n) { Panel {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (m.placed && clip != null) { val from = (m.at - LifeTalk.BEFORE).coerceAtLeast(0f); val on = env.clips.playing && env.clips.on(clip, from)
            TextButton({ env.speaker.stop(); if (on) env.clips.stop() else env.clips.play(clip, from, (m.at + LifeTalk.AFTER).coerceAtMost(clip.seconds)) }) {
                Icon(if (on) Icons.Filled.Stop else Icons.Filled.PlayArrow, tr(if (on) "Stop" else "Play")); Spacer(Modifier.width(6.dp)); Text(clock(m.at)) } }
        Spacer(Modifier.weight(1f)); beside()
    }
    var words by rememberSaveable { mutableStateOf(m.note) }
    OutlinedTextField(words, { words = it.take(200); change(m.copy(note = words)) }, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("What is it about?")) })
} }
