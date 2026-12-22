package app.guftagu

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
    private var player: MediaPlayer? = null
    private val main = Handler(Looper.getMainLooper())

    fun play(clip: Clip, from: Float = 0f, to: Float = clip.seconds, slow: Boolean = false, onEnd: () -> Unit = {}) {
        stop()
        failed = false
        position = from
        val p = MediaPlayer()
        player = p
        fun end() { if (player === p) { stop(); position = to; onEnd() } }
        val watch = object : Runnable {
            override fun run() {
                if (player !== p) return
                position = p.currentPosition / 1000f
                if (position >= to) end() else main.postDelayed(this, 50)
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

fun clock(seconds: Float) = Math.round(seconds).let { "%d:%02d".format(java.util.Locale.ENGLISH, it / 60, it % 60) }

/**
 * The passes of the build-up: a clip in up to eight pieces, then pieces twice as long, and finally the whole.
 * Each pass is a list of segment ranges.
 */
fun buildUp(segments: Int): List<List<IntRange>> {
    val passes = mutableListOf<List<IntRange>>()
    var size = (segments + 7) / 8
    while ((segments + size - 1) / size > 2) {
        passes += (0 until segments step size).map { it..minOf(it + size, segments) - 1 }
        size *= 2
    }
    if (passes.isEmpty() && segments > 1) passes += (0 until segments).map { it..it }
    passes += listOf(0..segments - 1)
    return passes
}

/** Up to three questions: a line from [clip] first, then two of like length from other recordings. */
fun heardLines(clip: Clip, others: List<Clip>): List<List<Line>> {
    fun words(l: Line) = l.ur.split(" ").size
    val mine = clip.segments.map { it.line }.filter { words(it) in 4..22 }.shuffled().take(3)
    val pool = others.filter { it.id != clip.id && it.title != clip.title }.shuffled().take(60).flatMap { c -> c.segments.map { it.line } }.filter { words(it) in 4..22 }.toMutableList()
    return mine.map { l -> listOf(l) + pool.sortedBy { kotlin.math.abs(words(it) - words(l)) }.take(2).also { pool.removeAll(it) } }
}

@Composable private fun PlayBar(env: Env, clip: Clip, from: Float = 0f, to: Float = clip.seconds, label: String = "Play", onEnd: () -> Unit = {}) {
    val p = env.clips
    LinearProgressIndicator({ ((p.position - from) / (to - from)).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(8.dp),
        color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton({ if (p.playing) p.stop() else p.play(clip, from, to, onEnd = onEnd) }, Modifier.heightIn(min = 48.dp)) {
            Icon(if (p.playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, null); Spacer(Modifier.width(6.dp))
            Text(tr(if (p.playing) "Stop" else label))
        }
        TextButton({ p.play(clip, from, to, slow = true, onEnd = onEnd) }) { Text(tr("Slower")) }
        Spacer(Modifier.weight(1f))
        Quiet(clock(to - from))
    }
    if (p.failed) Quiet("This recording didn't play. Try again, or restart the app.")
}

@Composable private fun SegmentText(env: Env, clip: Clip, seg: Segment, english: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val now = env.clips.playing && env.clips.position in seg.start..seg.end
    Panel(modifier, if (now) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, onClick) {
        clip.roles.getOrNull(seg.speaker)?.let { Text(tr(it), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary) }
        Scripts(seg.line, env.store.settings, big = false, english = english)
    }
}

/** Listen to a real person: whole and unseen, then questions, then piece by piece in growing lengths, then with the text. */
@Composable fun ClipScreen(env: Env, clip: Clip) {
    val s = env.store
    val p = env.clips
    val passes = remember { buildUp(clip.segments.size) }
    var stage by remember { mutableIntStateOf(0) }
    var heard by remember { mutableStateOf(false) }
    val answers = remember { mutableStateMapOf<Int, String>() }
    val hindi = remember { !(s.settings.showUr && !s.settings.showHi) }
    // Library lines carry no punctuation, so it would give the answer away.
    fun face(l: Line) = (if (hindi) l.hi else l.ur).replace(Regex("[،۔؟!,।?.]"), "")
    // Library recordings have no written questions, so the learner picks out lines they heard.
    val lines = remember { if (clip.questions.isEmpty()) heardLines(clip, env.packs.clips + env.content.clips) else emptyList() }
    val questions = clip.questions.map { it.options } + lines.map { l -> l.map(::face) }
    val options = remember { questions.map { it.shuffled() } }
    var pass by remember { mutableIntStateOf(0) }
    var piece by remember { mutableIntStateOf(0) }
    var shown by remember { mutableStateOf(false) }
    val opened = remember { mutableStateListOf<Int>() }
    DisposableEffect(Unit) { onDispose { p.stop() } }
    CountTime(s, Triple(stage, pass, piece), 400)

    fun go(n: Int) { p.stop(); stage = n }
    fun nextPiece() {
        p.stop(); shown = false
        if (piece < passes[pass].lastIndex) piece++ else if (pass < passes.lastIndex) { pass++; piece = 0 } else { go(3); return }
        val r = passes[pass][piece]
        p.play(clip, clip.segments[r.first].start, clip.segments[r.last].end)
    }
    val total = passes.sumOf { it.size }
    val at = passes.take(pass).sumOf { it.size } + piece
    val progress = when (stage) { 0 -> 0f; 1 -> 0.15f; 2 -> 0.3f + 0.6f * at / total; else -> 0.95f }

    Page(clip.title, env, progress, bottom = {
        when (stage) {
            0 -> Primary("Answer the questions", enabled = heard || p.failed) { go(1) }
            1 -> Primary("Build it up", enabled = answers.size == questions.size) { go(2) }
            2 -> {
                if (!shown) OutlinedButton({ shown = true }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Show me the words")) }
                Primary(if (shown) "Next" else "I followed that") { nextPiece() }
            }
            else -> Primary("Finish") { s.finish("clip:${clip.id}"); env.back() }
        }
    }) {
        when (stage) {
            0 -> {
                Text(tr(clip.sub), style = MaterialTheme.typography.titleMedium)
                Quiet(who(clip))
                Quiet("A real recording, not a script, so expect restarts and slips.")
                clip.ask?.let { Panel { Quiet("The question they were asked"); Scripts(it, s.settings, big = false) } }
                PlayBar(env, clip) { heard = true }
                Text(tr("Listen right through before you look at anything. Who is speaking, about what, and how do they feel about it?"), style = MaterialTheme.typography.bodyLarge)
                if (!heard) TextButton({ heard = true }) { Text(tr("Skip ahead")) }
            }
            1 -> {
                PlayBar(env, clip, label = "Play again")
                questions.forEachIndexed { i, q ->
                    Panel {
                        val written = clip.questions.getOrNull(i)
                        if (written != null) Scripts(written.line, s.settings, big = false, english = true)
                        else Text(tr("Which of these did you hear?"), style = MaterialTheme.typography.titleMedium)
                        options[i].forEach { o -> Choice(answers[i], o, q[0], urdu = written == null && !hindi) { answers[i] = o } }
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
                if (clip.file != null) Quiet("The Devanagari here was made by machine and can be wrong in places.")
                clip.segments.forEachIndexed { i, seg ->
                    SegmentText(env, clip, seg, i in opened) { if (i !in opened) opened.add(i); p.play(clip, seg.start, seg.end) }
                }
                if (clip.vocab.isNotEmpty()) Text(tr("Words to keep"), style = MaterialTheme.typography.titleMedium)
                clip.vocab.forEach { WordCard(env, it) }
            }
        }
    }
}
