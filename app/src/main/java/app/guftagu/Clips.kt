package app.guftagu

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Plays all or part of a bundled recording. Times are in seconds. */
class ClipPlayer(private val context: Context) {
    var playing by mutableStateOf(false); private set
    var position by mutableFloatStateOf(0f); private set
    var failed by mutableStateOf(false); private set
    /** The recording and starting point last played, for screens with several players. */
    private var what by mutableStateOf("" to 0f)
    fun on(clip: Clip) = what.first == clip.id
    fun on(clip: Clip, from: Float) = what == clip.id to from
    /** The word of [seg] being said now, if its words are timed. */
    fun said(clip: Clip, seg: Segment): Spot? = if (playing && on(clip)) seg.wordAt(position)?.let { Spot(seg.line, seg.line.hi, it) } else null
    private var player: MediaPlayer? = null
    private val main = Handler(Looper.getMainLooper())

    fun play(clip: Clip, from: Float = 0f, to: Float = clip.seconds, slow: Boolean = false, onEnd: () -> Unit = {}) {
        stop()
        what = clip.id to from
        failed = false
        position = from
        val p = MediaPlayer()
        player = p
        fun end() { if (player === p) { stop(); position = to; onEnd() } }
        val watch = object : Runnable {
            override fun run() {
                if (player !== p) return
                position = p.currentPosition / 1000f
                if (position >= to) end() else main.postDelayed(this, 30) // Short words last a tenth of a second.
            }
        }
        runCatching {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            if (clip.file != null) p.setDataSource(clip.file)
            else context.assets.openFd("voices/${clip.id}.ogg").use { p.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            p.setOnErrorListener { _, _, _ -> if (player === p) { stop(); failed = true }; true }
            p.setOnCompletionListener { end() }
            p.setOnSeekCompleteListener {
                if (player === p) {
                    // Setting a speed also starts playback.
                    if (slow) p.playbackParams = p.playbackParams.setSpeed(0.75f) else p.start()
                    main.post(watch)
                }
            }
            p.prepare()
            p.seekTo((from * 1000).toLong(), MediaPlayer.SEEK_CLOSEST)
            playing = true
        }.onFailure { stop(); failed = true }
    }

    fun stop() { playing = false; player?.release(); player = null }
}

/** How long before a word to start, so that its first sound isn't cut off. */
private const val LEAD = 0.1f

/** [alone] is false where a screen has several: each then minds only its own part. [word] is a moment inside it that can be started from. */
@Composable private fun PlayBar(env: Env, clip: Clip, from: Float = 0f, to: Float = clip.seconds, label: String = "Play", alone: Boolean = true, word: Float? = null, onEnd: () -> Unit = {}) {
    val p = env.clips
    val mine = if (alone) p.on(clip) else p.on(clip, from) || word != null && p.on(clip, word)
    val playing = mine && p.playing
    LinearProgressIndicator({ if (mine) ((p.position - from) / (to - from)).coerceIn(0f, 1f) else 0f }, Modifier.fillMaxWidth().height(8.dp),
        color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})
    // With large text the time goes to a line of its own.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton({ env.speaker.stop(); if (playing) p.stop() else p.play(clip, from, to, onEnd = onEnd) }, Modifier.heightIn(min = 48.dp)) {
            Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, null); Spacer(Modifier.width(6.dp))
            Text(tr(if (playing) "Stop" else label))
        }
        TextButton({ env.speaker.stop(); p.play(clip, from, to, slow = true, onEnd = onEnd) }) { Text(tr("Slower")) }
        if (word != null) TextButton({ env.speaker.stop(); p.play(clip, word, to, onEnd = onEnd) }) { Text(tr("From the word")) }
        Spacer(Modifier.weight(1f))
        Text(clock(to - from), color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false)
    }
    if (mine && p.failed) Quiet("This recording didn't play. Try again, or restart the app.")
}

/** Redraws only when the word changes, not at every tick of the clock. */
@Composable private fun said(env: Env, clip: Clip, seg: Segment) = remember(clip, seg) { derivedStateOf { env.clips.said(clip, seg) } }.value

@Composable private fun SegmentText(env: Env, clip: Clip, seg: Segment, english: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val now by remember(seg) { derivedStateOf { env.clips.playing && env.clips.position in seg.start..seg.end } }
    Panel(modifier, if (now) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, onClick) {
        clip.roles.getOrNull(seg.speaker)?.let { Text(tr(it), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary) }
        Scripts(seg.line, env.store.settings, big = false, english = english, said = said(env, clip, seg))
    }
}

private val FELT = listOf(Felt.EASY to "Too easy", Felt.RIGHT to "Just right", Felt.HARD to "Too hard")
val FAULTS = listOf(Fault.SOUND to "The sound is bad", Fault.WORDS to "The words are wrong", Fault.UNSUITABLE to "It isn't suitable")

/** Listen to a real person: whole and unseen, then questions, then piece by piece in growing lengths, then with the text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ClipScreen(env: Env, clip: Clip) {
    val s = env.store
    val p = env.clips
    val passes = remember { buildUp(clip.segments.size) }
    var stage by remember { mutableIntStateOf(0) }
    var heard by remember { mutableStateOf(false) }
    val answers = remember { mutableStateMapOf<Int, String>() }
    val hindi = remember { !(s.settings.showUr && !s.settings.showHi) }
    // Library lines carry no punctuation, so it would give the answer away.
    val roman = remember { s.settings.roman && s.settings.learning.size == 2 }
    fun face(l: Line) = (if (roman) l.ro else if (hindi) l.hi else l.ur).replace(Regex("[،۔؟!,।?.]"), "")
    // Library recordings have no written questions, so the learner picks out lines they heard.
    val lines = remember { if (clip.questions.isEmpty()) heardLines(clip, env.packs.clips + env.content.clips) else emptyList() }
    val questions = clip.questions.map { it.options } + lines.map { l -> l.map(::face) }
    val options = remember { questions.map { it.shuffled() } }
    var pass by remember { mutableIntStateOf(0) }
    var piece by remember { mutableIntStateOf(0) }
    var shown by remember { mutableStateOf(false) }
    val opened = remember { mutableStateListOf<Int>() }
    var felt by remember { mutableStateOf<Felt?>(null) }
    var fault by remember { mutableStateOf(false) }
    val last = remember { s.heard[clip.id]?.felt }
    DisposableEffect(Unit) { onDispose { p.stop() } }
    CountTime(s, Triple(stage, pass, piece), 400)

    fun playPiece() { val r = passes[pass][piece]; p.play(clip, clip.segments[r.first].start, clip.segments[r.last].end) }
    fun go(n: Int) { p.stop(); env.speaker.stop(); stage = n }
    fun nextPiece() {
        p.stop(); shown = false
        if (piece < passes[pass].lastIndex) piece++ else if (pass < passes.lastIndex) { pass++; piece = 0 } else { go(3); return }
        if (piece > 0) { env.speaker.stop(); playPiece() }
        else env.teach(if (passes[pass].size == 1) "pieces-whole" else "pieces-longer", ::playPiece)
    }
    // With a teacher the recording starts by itself, straight after the introduction.
    LaunchedEffect(stage) {
        when (stage) {
            0 -> env.teach("clip") { if (env.teaching) p.play(clip) { heard = true } }
            1 -> env.teach(if (clip.questions.isEmpty()) "clip-lines" else "questions")
            2 -> env.teach(if (passes[0].size == 1) "pieces-whole" else "pieces") { if (env.teaching) playPiece() }
            else -> env.teach("clip-read") { if (env.teaching) p.play(clip) { if (felt == null) env.teach("felt") } }
        }
    }
    if (stage == 1) LaunchedEffect(answers.size) { clip.questions.indices.firstOrNull { it !in answers }?.let { if (env.teaching) env.speaker.say(clip.questions[it].line, after = true) } }
    val total = passes.sumOf { it.size }
    val at = passes.take(pass).sumOf { it.size } + piece
    val progress = when (stage) { 0 -> 0f; 1 -> 0.15f; 2 -> 0.3f + 0.6f * at / total; else -> 0.95f }

    Page(clip.title, env, progress, bottom = {
        when (stage) {
            // A few recordings have no line of a fair length to ask about.
            0 -> Primary(if (questions.isEmpty()) "Build it up" else "Answer the questions", enabled = heard || p.failed) { go(if (questions.isEmpty()) 2 else 1) }
            1 -> Primary("Build it up", enabled = answers.size == questions.size) { go(2) }
            2 -> {
                if (!shown) OutlinedButton({ shown = true }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Show me the words")) }
                Primary(if (shown) "Next" else "I followed that") { nextPiece() }
            }
            else -> {
                Text(tr("How was it?"), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FELT.forEach { (f, l) -> FilterChip(felt == f, { felt = if (felt == f) null else f }, { Text(tr(l)) }) } }
                Primary("Finish") { s.rate(clip.id, felt, questions.indices.count { answers[it] == questions[it][0] }, questions.size); s.finish("clip:${clip.id}"); env.back() }
            }
        }
    }) {
        when (stage) {
            0 -> {
                Text(tr(clip.sub), style = MaterialTheme.typography.titleMedium)
                Quiet(who(clip))
                Quiet("A real recording, not a script, so expect restarts and slips.")
                if (last == Felt.HARD) Quiet("This one was hard last time. See how much more you catch now.")
                clip.ask?.let { Panel { Quiet("The question they were asked"); Scripts(it, s.settings, big = false) } }
                PlayBar(env, clip) { heard = true }
                Text(tr("Listen right through before you look at anything. Who is speaking, about what, and how do they feel about it?"), style = MaterialTheme.typography.bodyLarge)
                if (!heard) TextButton({ heard = true }) { Text(tr("Skip ahead")) }
                TextButton({ fault = true }) { Text(tr("Something's wrong with this one")) }
            }
            1 -> {
                PlayBar(env, clip, label = "Play again")
                questions.forEachIndexed { i, q ->
                    Panel {
                        val written = clip.questions.getOrNull(i)
                        if (written != null) Scripts(written.line, s.settings, big = false, english = true)
                        else Text(tr("Which of these did you hear?"), style = MaterialTheme.typography.titleMedium)
                        options[i].forEach { o -> Choice(answers[i], o, q[0], urdu = written == null && !hindi && !roman) { answers[i] = o } }
                    }
                }
            }
            2 -> {
                val r = passes[pass][piece]
                Text(if (passes[pass].size == 1) tr("The whole recording") else tr("Part %d of %d", piece + 1, passes[pass].size), style = MaterialTheme.typography.titleLarge)
                Quiet(when {
                    passes[pass].size == 1 -> "Now all of it in one go."
                    pass == 0 -> "Short pieces first. Look at the words only if you need them."
                    else -> "Longer pieces now. Hold the thread from start to end."
                })
                PlayBar(env, clip, clip.segments[r.first].start, clip.segments[r.last].end)
                if (shown) { ScriptPicker(s); r.forEach { SegmentText(env, clip, clip.segments[it], english = true) } }
            }
            else -> {
                ScriptPicker(s)
                PlayBar(env, clip, label = "Read along")
                Quiet(if (s.settings.urduOnly || clip.file != null) "Tap a line to hear it again." else "Tap a line to hear it again and see its English.")
                if (clip.file != null) Quiet(if (s.settings.roman) "The Devanagari and roman here were made by machine and can be wrong in places." else "The Devanagari here was made by machine and can be wrong in places.")
                Quiet("Press and hold any word to hear other people say it.")
                clip.segments.forEachIndexed { i, seg ->
                    SegmentText(env, clip, seg, i in opened) { if (i !in opened) opened.add(i); env.speaker.stop(); p.play(clip, seg.start, seg.end) }
                }
                if (clip.vocab.isNotEmpty()) Text(tr("Words to keep"), style = MaterialTheme.typography.titleMedium)
                clip.vocab.forEach { WordCard(env, it) }
                TextButton({ fault = true }) { Text(tr("Something's wrong with this one")) }
            }
        }
    }
    if (fault) AlertDialog({ fault = false }, confirmButton = {}, dismissButton = { TextButton({ fault = false }) { Text(tr("Cancel")) } }, title = { Text(tr("What's wrong with it?")) }, text = {
        Column {
            Text(tr("It will be hidden on this phone. You can bring it back at the end of More recordings."))
            FAULTS.forEach { (f, l) -> TextButton({ s.flag(clip.id, f); env.back() }) { Text(tr(l)) } }
        }
    })
}

/** Real people saying one word, a few lines at a time, each to be heard. */
@Composable fun WordDialog(env: Env, word: Line) {
    val c = env.content
    val s = env.store
    var from by remember(word) { mutableIntStateOf(0) }
    val found by produceState<List<Example>?>(null, word) {
        val clips = env.clipsBuiltIn + env.library; val aim = Ladder.aim(c, env.library, s)
        value = withContext(Dispatchers.Default) { Examples.find(word.ur, clips, c.common, aim.words) }
    }
    fun close() { env.speaker.stop(); env.clips.stop(); env.word = null }
    val all = found
    AlertDialog(::close, title = { Column { Scripts(word, s.settings); if (env.speaker.available) Listen(env, word) } },
        confirmButton = { TextButton(::close) { Text(tr("Close")) } },
        dismissButton = { if (all != null && all.size > 3) TextButton({ env.clips.stop(); from = if (from + 3 < all.size) from + 3 else 0 }) { Text(tr("Other examples")) } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    all == null -> Quiet("One moment…")
                    all.isEmpty() -> Quiet(if (env.library.isEmpty()) "Nobody says this in the recordings on your phone. Download more in the Library to hear more words." else "Nobody says this in the recordings on your phone.")
                    else -> {
                        Quiet(if (all.size == 1) "Real people saying it, in one recording" else tr("Real people saying it, in %d recordings", all.size))
                        all.drop(from).take(3).forEach { (clip, seg) -> key(clip.id, seg.start) {
                            Panel {
                                val spot = remember(seg, word) { Examples.spot(seg.line.ur, word.ur) }
                                val then = remember(seg, spot) { spot?.let(seg::whenSaid)?.minus(LEAD)?.takeIf { it > seg.start + 0.5f } }
                                Scripts(seg.line, s.settings, big = false, mark = spot, said = said(env, clip, seg))
                                PlayBar(env, clip, seg.start, seg.end, alone = false, word = then)
                                Quiet(who(clip))
                            }
                        } }
                    }
                }
            }
        })
}

/** Offers to play real people saying the least common word of [line] that someone in the recordings says. Shows nothing if no one does. */
@Composable fun RealPeople(env: Env, line: Line) {
    val clips = env.clipsBuiltIn + env.library
    val word by produceState<Line?>(null, line.ur) {
        value = withContext(Dispatchers.Default) { Examples.key(line, clips, env.content.common)?.let { k -> Examples.spot(line.ur, k)?.let { Follow.cut(line, it) } } }
    }
    val set = env.settings
    word?.let { w -> TextButton({ env.speaker.stop(); env.word = w }) {
        Text(tr("Hear “%s” from real people", if (set.showUr && !set.showHi && !set.roman) w.ur else if (set.roman) w.ro else w.hi))
    } }
}
