package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** What a spoken note is called until it is kept. */
private const val TAKE = "noticing-take"

@Composable internal fun NoticingEntry(env: Env, open: (String) -> Unit) = Entry(Noticing.TITLE, null, tr(Noticing.SUB), false, Pic(env, "bazaar")) { open(Noticing.PAGE) }

/** Today's reminder to take what the learner saw to somebody, and then to somebody else. */
@Composable internal fun NoticingCard(env: Env, open: (String) -> Unit) {
    val s = Noticing.today(env.sights.all, env.store) ?: return
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr(Noticing.next(s)!!), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Written(s.place); Quiet(if (s.asked.isEmpty()) "You noted what you saw. Now find out what it meant." else "Someone else may see it differently.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ open("${Noticing.PAGE}:${s.id}") }) { Text(tr("Open it")) }
            TextButton({ env.store.pass(Noticing.PAGE) }) { Text(tr("Not now")) }
        }
    }
}

/** Everything the learner has watched, and where else to sit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun NoticingScreen(env: Env, open: (String) -> Unit) = Page(Noticing.TITLE, env, feedback = null) {
    fun begin(place: String) { env.sights.begin(place, env.store.day())?.let { open("${Noticing.PAGE}:${it.id}") } }
    Quiet("Sit somewhere for ten minutes and note everything you see. Describe it to someone who knows the place, and let them tell you what was going on.")
    AddField("Where are you?", "place", Meeting.WHO, ::begin)
    env.sights.all.forEach { s -> key(s.id) { Panel(onClick = { open("${Noticing.PAGE}:${s.id}") }) {
        Written(s.place)
        Quiet(ago(env, s.day) + " · " + if (s.asked.isEmpty()) tr("Nobody asked yet") else tr("People asked: %d", s.people))
    } } }
    Text(tr("Good places to sit"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Noticing.places.map(env::gist).forEach { AssistChip({ begin(it) }, { Text(it) }) } }
    Quiet(KEPT)
}
private const val KEPT = "Your notes, drawings and photos stay on this device only, and out of every backup."

/** Takes [n] out of [s], with its sound or photo. */
private fun Env.drop(s: Sight, n: SightNote) { sights.drop(s.id, n.n); shed(n) }
private fun Env.shed(n: SightNote) { if (n.sort == NoteSort.VOICE) voiceNote.delete(n.what) else if (n.sort == NoteSort.PHOTO) phone.dropPhotos(listOf(n.what)) }

/** One note. [remove] takes it out, where it can be. */
@Composable private fun Note(env: Env, n: SightNote, remove: (() -> Unit)? = null) = Panel {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) { when (n.sort) {
            NoteSort.SEEN, NoteSort.WONDER -> Written(n.what)
            NoteSort.VOICE -> { PlayMine(env, n.what, "Hear your note"); Quiet(clock(n.seconds)) }
            NoteSort.DRAWING -> remember(n.what) { SketchData.decode(n.what) }?.let { SketchCanvas(it, Modifier.widthIn(max = 420.dp), interactive = false) }
            NoteSort.PHOTO -> Box(Modifier.widthIn(max = 420.dp)) { MarkedPage(env, n.what, emptyList(), tr("Your photo")) }
        } }
        if (remove != null) IconButton(remove) { Icon(Icons.Filled.Close, tr("Remove")) }
    }
}

/** One place the learner watched: taking notes, and afterwards what people said about it. */
@Composable fun SightScreen(env: Env, id: Int, open: (String) -> Unit) {
    val s = env.sights.of(id) ?: return
    var drawing by rememberSaveable { mutableStateOf(false) }
    var talking by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var sure by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { env.voiceNote.stop(); env.clips.stop() } }
    val next = Noticing.next(s)
    Page(s.place, env, feedback = null, bottom = if (next == null || talking) null else { { Primary(next) { open("${Noticing.ASK}:$id") } } }) {
        if (s.asked.isNotEmpty()) People(env, s, open)
        Text(tr("What do you notice?"), style = MaterialTheme.typography.titleLarge)
        Quiet("Put down what you see and hear, and not yet what you think it means.")
        if (Noticing.room(s, NoteSort.SEEN) > 0) AddField("What do you see or hear?", "seen", Meeting.LETTERS) { env.sights.note(id, NoteSort.SEEN, it) }
        if (drawing) Drawing({ drawing = false }) { env.sights.note(id, NoteSort.DRAWING, SketchData.encode(it)); drawing = false }
        else if (Noticing.room(s, NoteSort.VOICE) > 0 || talking) Spoken(env, id) { talking = it }
        if (!drawing && !talking) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (Noticing.room(s, NoteSort.DRAWING) > 0) Small("Draw it", Icons.Filled.Edit, Modifier.weight(1f)) { drawing = true }
            val room = Noticing.room(s, NoteSort.PHOTO)
            if (env.phone.canAddPhotos && room > 0) {
                val pick = env.phone.photoPicker(room) { new, some -> failed = some; new.forEach { p -> if (env.sights.note(id, NoteSort.PHOTO, p) == null) env.phone.dropPhotos(listOf(p)) } }
                Small("Add photos", Icons.Filled.Add, Modifier.weight(1f), pick)
            }
        }
        if (failed) Quiet("Some of the photos couldn't be read.")
        if (env.phone.canAddPhotos) Quiet("Ask before you take a photo of anyone. If they'd rather not, draw it.")
        s.notes.filter { it.sort != NoteSort.WONDER }.forEach { n -> key(n.n) { Note(env, n) { env.drop(s, n) } } }
        Text(tr("Something to look for"), style = MaterialTheme.typography.titleMedium)
        OneOf(env, Noticing.watch, "Something else to look for")
        Text(tr("What do you wonder about?"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        Quiet("Guesses and questions go here. They stay out of the way until you've described what you saw.")
        if (Noticing.room(s, NoteSort.WONDER) > 0) AddField("A guess or a question", "wonder", Meeting.LETTERS) { env.sights.note(id, NoteSort.WONDER, it) }
        s.of(NoteSort.WONDER).forEach { n -> key(n.n) { Note(env, n) { env.drop(s, n) } } }
        Quiet(KEPT)
        TextButton({ sure = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Delete these notes")) }
    }
    if (sure) AlertDialog({ sure = false }, title = { Text(tr("Delete these notes?")) }, text = { Text(tr("Your drawings and photos here go too. What people told you stays among your recordings.")) },
        confirmButton = { TextButton({ sure = false; env.voiceNote.stop(); env.sights.forget(id)?.notes?.forEach(env::shed); env.back() }) { Text(tr("Delete")) } },
        dismissButton = { TextButton({ sure = false }) { Text(tr("Cancel")) } })
}

@Composable private fun Small(label: String, icon: ImageVector, modifier: Modifier, act: () -> Unit) = OutlinedButton(act, modifier.heightIn(min = 48.dp)) { Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr(label)) }

/** Saying a note instead of writing it. [busy] is told while it is being recorded. */
@Composable private fun Spoken(env: Env, id: Int, busy: (Boolean) -> Unit) {
    val v = env.voiceNote
    var since by remember { mutableLongStateOf(0L) }; var seconds by remember { mutableIntStateOf(0) }; var failed by remember { mutableStateOf(false) }; val running = since > 0
    fun stop() {
        // The button and the end of the time may both call this, and only the first of them counts.
        if (since == 0L) return
        val took = (now() - since) / 1000f; since = 0; busy(false)
        v.stopRecording()
        val name = Noticing.sound(id, env.sights.next(id))
        failed = !v.keep(TAKE, name); if (!failed) env.sights.note(id, NoteSort.VOICE, name, took.coerceIn(1f, Noticing.SECONDS.toFloat()))
    }
    fun start() = env.withMic { env.speaker.stop(); env.clips.stop(); v.delete(TAKE); failed = !v.record(TAKE); if (!failed) { seconds = 0; since = now(); busy(true) } }
    env.phone.StayAwake(running)
    // Another app may take over the microphone, which ends the recording but doesn't lose it.
    if (running) LaunchedEffect(Unit) { while (v.recording && seconds < Noticing.SECONDS) { delay(200); seconds = ((now() - since) / 1000).toInt() }; stop() }
    if (running) { Text(tr("Recording…") + " " + clock(seconds.toFloat()), style = MaterialTheme.typography.titleLarge); Button({ stop() }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Icon(Icons.Filled.Stop, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Stop recording")) } }
    else Small("Say it", Icons.Filled.Mic, Modifier.fillMaxWidth()) { start() }
    if (failed) Quiet("Nothing was recorded. Try again, and check that no other app is using the microphone.")
}

/** Drawing a note. */
@Composable private fun Drawing(leave: () -> Unit, keep: (SketchData) -> Unit) {
    val strokes = remember { mutableStateListOf<SketchStroke>() }
    var color by rememberSaveable { mutableIntStateOf(0) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Ink blue", "Clay red", "Leaf green").forEachIndexed { i, c -> FilterChip(color == i, { color = i }, { Text(tr(c)) }) } }
    Look(4f / 3) { SketchCanvas(SketchData(strokes = strokes.toList()), activeColor = color, onAddStroke = { strokes += it }) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ strokes.removeAt(strokes.lastIndex) }, Modifier.weight(1f), enabled = strokes.isNotEmpty()) { Text(tr("Undo")) }
        OutlinedButton(leave, Modifier.weight(1f)) { Text(tr("Cancel")) }
        Button({ keep(SketchData(strokes = strokes.toList())) }, Modifier.weight(1f), enabled = strokes.isNotEmpty()) { Text(tr("Keep it")) }
    }
}

/** What each person said was going on, and from the second on, where they agree. */
@Composable private fun People(env: Env, s: Sight, open: (String) -> Unit) {
    Text(tr("What people told you"), style = MaterialTheme.typography.titleLarge)
    s.asked.forEachIndexed { i, a -> key(i, a.who) { Panel {
        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Written(a.who); Quiet(ago(env, a.day)) }; TextButton({ env.sights.unexplained(s.id, i) }) { Text(tr("Remove")) } }
        val story = env.privateLibrary.story(a.story)
        if (story != null) { PlayBar(env, remember(story) { story.toClip() }); TextButton({ env.clips.stop(); open("clip:${story.id}") }, contentPadding = PaddingValues(0.dp)) { Text(tr("Listen closely")) } }
        else if (a.story.isNotEmpty()) Quiet("This recording isn't on the phone any more.")
    } } }
    if (Noticing.open(s)) Quiet("One person's answer is only the first. Ask another in a day or two: someone older, or from another place.")
    if (s.people < 2) return
    val asks = Noticing.compare(env.content)
    var text by rememberSaveable(s.id) { mutableStateOf(s.between) }
    Text(tr("Where do they agree, and where not?"), style = MaterialTheme.typography.titleMedium)
    OneOf(env, asks)
    OutlinedTextField(text, { text = it.take(Meeting.LETTERS); env.sights.compare(s.id, text) }, Modifier.fillMaxWidth().testTag("between"), textStyle = freeText(), label = { Text(tr("A few words")) })
}

/** One person hears what was seen, and only then says what it was. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun SightAskScreen(env: Env, id: Int) {
    val s = env.sights.of(id) ?: return
    var who by rememberSaveable { mutableStateOf("") }
    var told by rememberSaveable { mutableStateOf(false) }
    fun over(name: String, story: String) { Noticing.explained(id, name, story, env.sights, env.store); env.back() }
    DisposableEffect(Unit) { onDispose { env.voiceNote.stop(); env.speaker.stop() } }
    if (told) RecordHelper(env, "Now they explain it", s.place, Noticing.ask, "Let them say what was going on, from beginning to end. Keep your own guesses to yourself until they've finished.", emptyList(), { over(who, "") }, {
        val wonders = s.of(NoteSort.WONDER)
        if (wonders.isNotEmpty()) { Text(tr("What you wondered about"), style = MaterialTheme.typography.titleMedium); wonders.forEach { Note(env, it) } }
        Text(tr("To ask when they've finished"), style = MaterialTheme.typography.titleMedium)
        OneOf(env, Noticing.more)
        if (env.storyRecorder.available && !env.storyRecorder.recording) TextButton({ over(who, "") }, Modifier.fillMaxWidth()) { Text(tr("They'd rather not be recorded")) }
    }, who = who) { over(it.speaker, it.id) }
    else Page("Say what you saw", env, feedback = null, bottom = { Primary("I've described it", enabled = s.seen && who.isNotBlank()) { env.voiceNote.stop(); env.speaker.stop(); told = true } }) {
        Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Text(tr("Describe it from beginning to end, and explain nothing. If you don't know what something is called, say what it looks like."), style = MaterialTheme.typography.bodyMedium) }
        if (s.asked.isNotEmpty()) Quiet("Don't say what others have told you about it, or they may just agree.")
        OutlinedTextField(who, { who = it.take(40) }, Modifier.fillMaxWidth().testTag("who"), textStyle = freeText(), singleLine = true, label = { Text(tr("Who are you telling?")) })
        val others = Noticing.others(s, env.sights, env.people).filter { it.length <= 40 }.take(6)
        if (others.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { others.forEach { o -> FilterChip(who == o, { who = o }, { Text(o) }) } }
        Text(tr("To begin with"), style = MaterialTheme.typography.titleMedium)
        Say(env, env.you(Noticing.begin))
        if (s.seen) Text(tr("What you noticed"), style = MaterialTheme.typography.titleMedium) else Quiet("First note down something you saw.")
        s.notes.filter { it.sort != NoteSort.WONDER }.forEach { n -> key(n.n) { Note(env, n) } }
        Text(tr("Ways to say it"), style = MaterialTheme.typography.titleMedium)
        OneOf(env, Noticing.describe, "Another way to say it")
        if (s.of(NoteSort.WONDER).isNotEmpty()) Quiet("What you wonder about comes up once they've heard it all.")
    }
}
