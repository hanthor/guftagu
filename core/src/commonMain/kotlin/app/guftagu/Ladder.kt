package app.guftagu

import kotlin.math.abs
import kotlin.math.roundToInt

/** How a recording felt to the learner. */
enum class Felt { EASY, RIGHT, HARD }
/** What can be wrong with a recording itself. */
enum class Fault { SOUND, WORDS, UNSUITABLE }

/** What the learner made of one recording: [right] of [asked] questions on the first try. A recording with a [fault] is hidden. */
data class Heard(val felt: Felt? = null, val right: Int = 0, val asked: Int = 0, val fault: Fault? = null) {
    /** Seconds this adds to the next recordings' length, or takes off. The tap counts for less when the answers disagree with it. */
    val shift get() = when (felt) { Felt.EASY -> if (right * 2 >= asked) 15 else 5; Felt.HARD -> if (right * 2 < asked) -20 else -10; else -> 0 }
}

/** Which recording to suggest next: the built-in ladder first, then library recordings that keep getting longer. */
object Ladder {
    fun next(builtIn: List<Clip>, library: List<Clip>, finished: Map<String, Long>, today: Long, heard: Map<String, Heard> = emptyMap()): Clip {
        fun at(c: Clip) = finished["clip:${c.id}"]
        (builtIn + library).firstOrNull { at(it) == today }?.let { return it }
        builtIn.firstOrNull { at(it) == null }?.let { return it }
        val goal = goal(library, finished, heard)
        return library.filter { at(it) == null }.minByOrNull { abs(it.seconds - goal) } ?: (builtIn + library).minBy { at(it) ?: 0 }
    }
    /** Seconds: from half a minute, five more with each library recording finished, faster or slower as the learner finds them easy or hard. */
    fun goal(library: List<Clip>, finished: Map<String, Long>, heard: Map<String, Heard> = emptyMap()): Float {
        val ids = library.map { it.id }.toSet()
        return finished.entries.filter { it.key.startsWith("clip:") }.map { it.key.removePrefix("clip:") to it.value }.sortedWith(compareBy({ it.second }, { it.first }))
            .fold(30f) { goal, (id, _) -> (goal + (if (id in ids) 5 else 0) + (heard[id]?.shift ?: 0)).coerceIn(15f, 300f) }
    }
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
