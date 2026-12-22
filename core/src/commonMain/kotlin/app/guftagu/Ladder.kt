package app.guftagu

import kotlin.math.abs
import kotlin.math.roundToInt

/** Which recording to suggest next: the built-in ladder first, then library recordings that keep getting longer. */
object Ladder {
    fun next(builtIn: List<Clip>, library: List<Clip>, finished: Map<String, Long>, today: Long): Clip {
        fun at(c: Clip) = finished["clip:${c.id}"]
        (builtIn + library).firstOrNull { at(it) == today }?.let { return it }
        builtIn.firstOrNull { at(it) == null }?.let { return it }
        val goal = goal(library.count { at(it) != null })
        return library.filter { at(it) == null }.minByOrNull { abs(it.seconds - goal) } ?: (builtIn + library).minBy { at(it) ?: 0 }
    }
    /** Seconds: from half a minute, five more with each recording finished, up to five minutes. */
    fun goal(done: Int) = minOf(30f + 5 * done, 300f)
}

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
    return mine.map { l -> listOf(l) + pool.sortedBy { abs(words(it) - words(l)) }.take(2).also { pool.removeAll(it) } }
}

/** Seconds as minutes and seconds, or minutes as hours and minutes. */
fun clock(seconds: Float) = seconds.roundToInt().let { "${it / 60}:${(it % 60).toString().padStart(2, '0')}" }
