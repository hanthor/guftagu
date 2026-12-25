package app.guftagu

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import kotlinx.coroutines.delay

/** Runs a call in the page around the player, and passes on its answer. */
typealias Run = (call: String, answer: (String?) -> Unit) -> Unit

/** One visit to YouTube's player for [video]. It begins at [from], and stops at [to] if there is one. */
class Watching(val video: String, val from: Float = 0f, val to: Float? = null) {
    var told by mutableStateOf(YouTube.Told(false, false, from, 0f, 0)); private set
    val problem get() = YouTube.problem(told.problem)
    /** Set by the phone's browser view once it can take calls. */
    var run: Run? = null
    /** Plays one stretch and stops. Nothing happens until the player is ready. */
    fun play(from: Float, to: Float) { if (told.ready) run?.invoke(YouTube.play(from, to)) {} }
    /** Keeps asking, for as long as the player is on screen. */
    suspend fun follow() { while (true) { look(); delay(250) } }
    fun rest() { run?.invoke(YouTube.REST) {} }
    /** Asks the page how things stand. The first time the player is ready it starts, since the learner's tap asked for that. */
    fun look() {
        run?.invoke(YouTube.ASK) { answer ->
            val now = YouTube.told(answer) ?: return@invoke
            if (now.ready && !told.ready && now.problem == 0) run?.invoke(if (to != null) YouTube.play(from, to) else YouTube.GO) {}
            // Until it has started, the player says nothing useful about where it is.
            told = if (now.ready) now else now.copy(at = told.at)
        }
    }
}

/** YouTube's player across the whole width, at the size YouTube asks for, pinned above the page so that nothing ever covers it. */
@Composable fun Player(env: Env, w: Watching) = key(w) { Pinned(env, w) }
@Composable private fun Pinned(env: Env, w: Watching) {
    if (w.problem != null) return
    val lang = if (!env.settings.urduOnly) "" else if (env.settings.appInHi) "hi" else "ur"
    val page = remember(w) { YouTube.page(w.video, w.from.toInt(), lang) }
    val playing = w.told.playing
    env.phone.StayAwake(playing)
    // One thing sounds at a time, and a word opened over the page mustn't cover a playing video.
    LaunchedEffect(playing) { if (playing) { env.speaker.stop(); env.clips.stop(); if (!env.voiceNote.recording) env.voiceNote.stop() } }
    val other = env.speaker.playing >= 0 || env.clips.playing || env.voiceNote.recording || env.voiceNote.playing != null || env.asked.isNotEmpty()
    LaunchedEffect(other) { if (other) w.rest() }
    val tall = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } * (if (sideways()) 0.75f else 0.45f)
    BoxWithConstraints(Modifier.fillMaxWidth().background(Color.Black), Alignment.Center) {
        val height = min(maxWidth * 9 / 16, tall).coerceAtLeast(200.dp)
        env.phone.Player(w, page, Modifier.width(min(maxWidth, height * 16 / 9)).height(height).testTag("player"))
    }
}

/** Offers a video, or a clip from one, before anything of it is loaded; and says so plainly if it didn't work. */
@Composable fun Offer(env: Env, video: String, at: Float = 0f, w: Watching?, clip: Boolean = false, start: () -> Unit) {
    val links = LocalUriHandler.current
    var failed by remember { mutableStateOf(false) }
    fun open(url: String) { env.speaker.stop(); failed = runCatching { links.openUri(url) }.isFailure }
    @Composable fun Outside() = TextButton({ w?.rest(); open(YouTube.watch(video, at)) }, contentPadding = PaddingValues(0.dp)) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Open it on YouTube instead")) }
    val problem = w?.problem
    if (w != null && problem == null) { if (!w.told.ready) Quiet("One moment…"); Outside(); if (failed) Quiet("Nothing on this phone could open that link."); return }
    Panel {
        if (problem != null) { Text(tr(problem), style = MaterialTheme.typography.titleMedium); if (w.told.problem != 100) OutlinedButton(start) { Text(tr("Try again")) } }
        else if (!env.phone.plays) Quiet("Videos can't be played inside the app on this phone yet.")
        else {
            Primary(if (clip) "Play the clip. YouTube will see your visit" else "Watch it here. YouTube will see your visit", Icons.Filled.PlayArrow, onClick = start)
            Quiet("Nothing comes from YouTube until you tap. Then its own player opens here, and YouTube and Google learn your internet address and what you watch. They may show ads.")
        }
        Outside()
        if (failed) Quiet("Nothing on this phone could open that link.")
        if (problem == null && env.phone.plays) {
            Quiet("Guftagu uses YouTube API Services. By playing a video you agree to YouTube's terms.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TextButton({ open(YouTube.TERMS) }, contentPadding = PaddingValues(0.dp)) { Text(tr("YouTube's terms")) }
                TextButton({ open(YouTube.GOOGLE_PRIVACY) }, contentPadding = PaddingValues(0.dp)) { Text(tr("Google's privacy policy")) }
            }
        }
    }
}

/** From when to when, always read from left to right. */
private fun span(from: Float, to: Float) = "\u2066${clock(from)} – ${clock(to)}\u2069"
/** Marking a clip while watching, playing just that, and keeping it. [title] is null for the learner's own video, which they may name. */
@Composable fun Marking(env: Env, w: Watching, title: String?) {
    val s = env.store
    val mine = s.scenes.values.filter { it.video == w.video }.sortedBy { it.from }
    var start by rememberSaveable { mutableStateOf<Float?>(null) }
    var stop by rememberSaveable { mutableStateOf<Float?>(null) }
    var ask by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf(mine.lastOrNull()?.title?.takeIf { it != UNNAMED } ?: "") }
    var kept by remember { mutableStateOf(false) }
    val from = start; val to = stop
    val at = w.told.at
    Panel {
        Text(tr("Keep a clip"), style = MaterialTheme.typography.titleMedium)
        if (from == null) Quiet("When you hear something worth learning, mark where it starts and where it stops. One or two sentences is best.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val mark: @Composable RowScope.(String) -> Unit = { Text(tr(it)) }
            OutlinedButton({ start = at; stop = null; kept = false }, enabled = w.told.ready) { mark("Start here") }
            OutlinedButton({ stop = at; w.rest() }, enabled = w.told.ready && from != null && at - from >= Scene.SHORTEST) { mark("Stop here") }
        }
        if (from != null && to == null) Quiet(tr("Starts at %s. Now let it play, and tap Stop here.", clock(from)))
        if (from != null && to != null) {
            Text(span(from, to), style = MaterialTheme.typography.titleLarge)
            Shift("The start", from) { d -> start = (from + d).coerceIn(0f, to - Scene.SHORTEST) }
            Shift("The end", to) { d -> stop = (to + d).coerceIn(from + Scene.SHORTEST, maxOf(w.told.length, to)) }
            OutlinedButton({ w.play(from, to) }) { Icon(Icons.Filled.PlayArrow, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Play just this clip")) }
            if (title == null) OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("A name for this video, if you like")) })
            OwnWords(ask, { ask = it }, note) { note = it }
            Primary("Keep this clip") {
                s.keep(Scene(w.video, from, to, title ?: name.ifBlank { UNNAMED }, s.day(), ask, note))
                kept = true; start = null; stop = null; ask = ""; note = ""
            }
        }
        if (kept) Quiet(if (env.settings.newPerDay == 0) "Kept. New cards are turned off in Progress, so it waits there until you turn them on." else "Kept. It comes back in Recall from tomorrow.")
    }
    if (mine.isNotEmpty()) {
        Text(tr("Your clips from this video"), style = MaterialTheme.typography.titleMedium)
        mine.forEach { c -> Panel(onClick = { w.play(c.from, c.to) }) {
            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.PlayArrow, tr("Play just this clip")); Spacer(Modifier.width(8.dp)); Text(span(c.from, c.to), style = MaterialTheme.typography.titleMedium) }
            if (c.ask.isNotEmpty()) Written(c.ask)
            if (c.note.isNotEmpty()) Written(c.note)
        } }
    }
}

/** Moves one end of a clip, since a tap comes a moment late. */
@Composable private fun Shift(label: String, at: Float, by: (Float) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text(tr(label) + " \u2066" + clock(at) + "\u2069", Modifier.weight(1f))
    FilledTonalIconButton({ by(-1f) }) { Icon(Icons.Filled.Remove, tr("%s, one second earlier", tr(label))) }
    FilledTonalIconButton({ by(1f) }) { Icon(Icons.Filled.Add, tr("%s, one second later", tr(label))) }
}

/** The learner's own question and note about a clip. */
@Composable private fun OwnWords(ask: String, onAsk: (String) -> Unit, note: String, onNote: (String) -> Unit) {
    OutlinedTextField(ask, onAsk, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("A question to ask yourself later, if you like")) })
    OutlinedTextField(note, onNote, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("What was said, in your own words, if you like")) }, minLines = 2)
}

/** Study guide and questions about clips from this video, by people who watched it. Nothing at all if there are none. */
@Composable fun Quizzes(env: Env, w: Watching, all: List<Quiz> = env.content.quizzes) = all.filter { it.video == w.video }.forEach { q -> key(q.id) {
    val options = remember { q.questions.map { it.options.shuffled() } }
    val answers = remember { mutableStateMapOf<Int, String>() }
    var showWords by rememberSaveable(q.id) { mutableStateOf(false) }
    var showSpots by rememberSaveable(q.id) { mutableStateOf(false) }
    var showLines by rememberSaveable(q.id) { mutableStateOf(false) }
    Panel {
        Text(tr(q.title), style = MaterialTheme.typography.titleMedium)
        Quiet(tr("Questions about %s", span(q.from, q.to)))
        OutlinedButton({ w.play(q.from, q.to) }) { Icon(Icons.Filled.PlayArrow, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Play just this clip")) }
        q.questions.forEachIndexed { i, item ->
            Scripts(item.line, env.settings, big = false)
            options[i].forEach { o -> Choice(answers[i], env.gist(o), env.gist(item.options[0]), urdu = env.settings.urduOnly && !env.settings.appInHi) {
                answers[i] = env.gist(o); if (answers.size == q.questions.size) env.store.finish("quiz:${q.id}") } }
        }
        if (q.words.isNotEmpty()) {
            TextButton({ showWords = !showWords }, contentPadding = PaddingValues(0.dp)) {
                Text(tr("Key words (%d)", q.words.size))
            }
            if (showWords) {
                val book = env.book()
                q.words.forEach { word ->
                    Panel(onClick = { env.ask(Asked(word, word, found = book?.find(word))) }) {
                        Scripts(word, env.settings, big = false)
                        if (word.note.isNotBlank() && !env.settings.urduOnly) Quiet(word.note)
                        Listen(env, word)
                    }
                }
            }
        }
        if (q.tricky.isNotEmpty()) {
            TextButton({ showSpots = !showSpots }, contentPadding = PaddingValues(0.dp)) {
                Text(tr("Tricky spots (%d)", q.tricky.size))
            }
            if (showSpots) q.tricky.forEach { spot ->
                Panel {
                    Text(tr(spot.kind.label) + " · " + span(spot.from, spot.to), style = MaterialTheme.typography.labelLarge)
                    OutlinedButton({ w.play(spot.from, spot.to) }) {
                        Icon(Icons.Filled.PlayArrow, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Play this spot"))
                    }
                    Scripts(spot.line, env.settings, big = false)
                    if (spot.line.note.isNotBlank() && !env.settings.urduOnly) Quiet(spot.line.note)
                }
            }
        }
        if (q.lines.isNotEmpty()) {
            Quiet("Watch first without the text. Tap any line to replay it, or tap a word to look it up.")
            TextButton({ showLines = !showLines }, contentPadding = PaddingValues(0.dp)) {
                Text(tr(if (showLines) "Hide transcript" else "Show transcript"))
            }
            if (showLines) q.lines.forEach { vl ->
                Panel(onClick = { w.play(vl.from, vl.to) }) {
                    Quiet(span(vl.from, vl.to))
                    Scripts(vl.line, env.settings, big = false)
                }
            }
        }
    }
} }

/** Any video on YouTube that the learner pasted a link to. */
@Composable fun VideoScreen(env: Env, video: String, at: Int) {
    var w by remember { mutableStateOf<Watching?>(null) }
    LaunchedEffect(Unit) { env.told = null }
    CountTime(env.store, w?.told?.playing, 600)
    val title = env.store.scenes.values.find { it.video == video }?.title ?: UNNAMED
    Page(title, env, top = w?.let { { Player(env, it) } }) {
        Offer(env, video, at.toFloat(), w) { w = Watching(video, at.toFloat()) }
        w?.takeIf { it.problem == null }?.let { Quizzes(env, it); Marking(env, it, null) }
    }
}

/** Where a link is pasted, and every clip the learner has kept. */
@Composable fun VideosScreen(env: Env, open: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { env.told = null }
    val link = remember(text) { YouTube.read(text) }
    Page("Clips from YouTube", env) {
        Text(tr("Learn from any video on YouTube"), style = MaterialTheme.typography.titleLarge)
        Quiet("Paste a link. Then keep the sentences you like, and they come back in Recall.")
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr), label = { Text(tr("Link to a video")) }, singleLine = true, isError = text.isNotBlank() && link == null)
        if (text.isNotBlank() && link == null) Quiet("That isn't a link to one video on YouTube.")
        Primary("Go to this video", enabled = link != null) { link?.let { open("video:${it.video}@${it.at}") } }
        val all = env.store.scenes.values.sortedWith(compareBy({ -it.day }, { it.video }, { it.from }))
        if (all.isNotEmpty()) Text(tr("Your clips"), style = MaterialTheme.typography.titleLarge)
        all.forEach { c -> Panel(onClick = { open("scene:${c.id}") }) {
            Text(tr(c.title), style = MaterialTheme.typography.titleMedium)
            Quiet(span(c.from, c.to) + " · " + back(env, c.card, c.day))
            (c.ask.ifEmpty { c.note }).let { if (it.isNotEmpty()) Written(it) }
        } }
    }
}

/** One kept clip: to play, to write about, or to remove. */
@Composable fun SceneScreen(env: Env, id: String) {
    val s = env.store
    val c = s.scenes[id]
    if (c == null) { LaunchedEffect(Unit) { env.back() }; return }
    LaunchedEffect(Unit) { env.told = null }
    var w by remember { mutableStateOf<Watching?>(null) }
    var sure by remember { mutableStateOf(false) }
    var ask by rememberSaveable { mutableStateOf(c.ask) }
    var note by rememberSaveable { mutableStateOf(c.note) }
    Page(c.title, env, top = w?.let { { Player(env, it) } }) {
        Text(span(c.from, c.to), style = MaterialTheme.typography.titleLarge); Quiet(back(env, c.card, c.day))
        w?.let { Replay(it, c) }
        Offer(env, c.video, c.from, w, clip = true) { w = Watching(c.video, c.from, c.to) }
        OwnWords(ask, { ask = it }, note) { note = it }
        if (ask.trim() != c.ask || note.trim() != c.note) Primary("Save it") { s.keep(c.copy(ask = ask, note = note)) }
        TextButton({ sure = true; w?.rest() }) { Text(tr("Remove this clip")) }
    }
    if (sure) AlertDialog({ sure = false }, title = { Text(tr("Remove this clip?")) }, text = { Text(tr("What you wrote about it goes too. The video stays on YouTube.")) },
        confirmButton = { TextButton({ sure = false; s.dropScene(id) }) { Text(tr("Remove")) } },
        dismissButton = { TextButton({ sure = false }) { Text(tr("Cancel")) } })
}

@Composable private fun Replay(w: Watching, c: Scene) { if (w.problem == null) OutlinedButton({ w.play(c.from, c.to) }, enabled = w.told.ready) { Text(tr("Play again")) } }

/** A kept clip in Recall: play it, say what was said, and only then see the note. [later] leaves it for another day, for example when there's no internet. */
@Composable fun SceneRecall(env: Env, c: Scene, card: Card, progress: Float, later: () -> Unit, grade: (Grade) -> Unit) {
    var w by remember { mutableStateOf<Watching?>(null) }
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { env.told = null }
    Page("A clip you kept", env, progress, top = w?.let { { Player(env, it) } }, bottom = {
        if (!open) {
            Primary(if (c.note.isEmpty()) "I've said what it was" else "Show my note") { open = true }
            TextButton(later, Modifier.fillMaxWidth()) { Text(tr("Leave it for another day")) }
        } else { Quiet("Did you understand it?"); Grades(env, card, grade) }
    }) {
        Panel {
            Text(tr(c.title), style = MaterialTheme.typography.titleMedium); Quiet(span(c.from, c.to))
            if (c.ask.isNotEmpty()) { Quiet("You asked yourself"); Written(c.ask) }
            Quiet(if (c.ask.isEmpty()) "Play it, then say aloud what was said, in your own words." else "Play it, then answer aloud.")
        }
        if (open) Panel(color = MaterialTheme.colorScheme.secondaryContainer) { if (c.note.isNotEmpty()) { Quiet("You wrote"); Written(c.note) } else Quiet("You wrote no note for this one. Was it clear this time?") }
        w?.let { Replay(it, c) }
        Offer(env, c.video, c.from, w, clip = true) { w = Watching(c.video, c.from, c.to) }
    }
}
