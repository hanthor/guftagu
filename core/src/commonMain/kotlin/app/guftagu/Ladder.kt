package app.guftagu

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/** How a recording felt to the learner. */
enum class Felt { EASY, RIGHT, HARD }
/** What made the learner lose the thread somewhere: a new word, the speed, or not seeing what the speaker meant. */
enum class Stop { WORD, FAST, MEANING, FRAME }
/** What can be wrong with a recording itself. */
enum class Fault { READ, SLOW, SOUND, WORDS, CUT, UNSUITABLE }

/** What the learner made of one recording: [right] of [asked] questions on the first try, after hearing all of it [plays] times. A recording with a [fault] is hidden. [stops] counts what stopped them in it. [again] is in how many days they want to hear it again, 0 for not at all, or null if they didn't say. */
data class Heard(val felt: Felt? = null, val right: Int = 0, val asked: Int = 0, val fault: Fault? = null, val sounded: Sounded? = null, val plays: Int = 0, val stops: Map<Stop, Int> = emptyMap(), val again: Int? = null) {
    /** Seconds this adds to the next recordings' length, or takes off. The tap counts for less when the answers disagree with it. */
    val shift get() = when (felt) { Felt.EASY -> if (right * 2 >= asked) 15 else 5; Felt.HARD -> if (right * 2 < asked) -20 else -10; else -> 0 }
}

/** How a recording is spoken: [rate] in words a second while talking, and how [clear] it is to a speech recogniser, from 0 to 100. */
data class Pace(val rate: Float, val clear: Int) {
    /** How much harder than usual this makes the words, or easier if under 1. [fast] is how much speed troubles the learner; 1 is usual. */
    fun strain(fast: Float = 1f) = exp(0.35f * fast * (rate - 3) + (85 - clear) / 100f).coerceIn(0.6f, 2f)
    companion object {
        /** Beyond these, a recording is noticeably fast, slow or hard to make out. About one in six is, for each. */
        const val FAST = 3.7f
        const val SLOW = 2.6f
        const val DIM = 70
    }
}

/** What suits one learner: a length in seconds, how many of the commonest words they are taken to know, and how far back poor recordings go (see [Quality.sink]). */
data class Aim(val seconds: Float, val words: Int = Int.MAX_VALUE, val common: Map<String, Int> = emptyMap(), val lean: String = "", /** The place they want to hear most, as in [Places]. */ val place: String = "", /** Seconds beyond which recordings have been too long for them, as in [Ladder.limit]. */ val most: Float = Float.MAX_VALUE, /** How each recording is spoken. */ val pace: Map<String, Pace> = emptyMap(), /** How much fast speech troubles them, as in [Pace.strain]. */ val fast: Float = 1f,
               /** What is known of single words, as in [Lexicon.shift]. */ val shift: FloatArray? = null, /** The words they are learning now, by their place in [common]. */ val learning: Set<Int> = emptySet(), /** How much harder everyone found each recording than it measures, as in [Crowd.hard]. */ val found: Map<String, Float> = emptyMap(), /** Five-stop Hindi–Urdu spectrum (0..4). */ val spectrum: Int = 2, val sink: (String) -> Float = { 0f }) {
    private val loadCache = HashMap<String, Int>()
    /** How hard [c] is, as a number of common words to know: what its words need, more if spoken fast, unclearly, or by two speakers. */
    fun load(c: Clip): Int = loadCache.getOrPut(c.id) { hard(c, common, pace, fast, shift, found) }
    /** The words of [c] they are learning now, the commonest first. */
    fun meets(c: Clip): List<Int> = if (learning.isEmpty()) emptyList() else c.ranks(common).filter { it in learning }.distinct().sorted()
    private fun rank(w: String): Float = (common[w] ?: -1).let { if (it < 0 || shift == null) it.toFloat() else it * shift[it] }
    /** How far [c] is from suiting them, in seconds. Being too hard puts it off most, being far too easy a little; register distance penalizes smoothly along the spectrum. */
    fun miss(c: Clip): Float {
        val over = if (common.isEmpty()) 0f else load(c).toFloat() / words - 1
        val effSpec = if (spectrum == 2 && lean.isNotEmpty()) Spectrum.fromLean(lean).stop else spectrum
        val dist = abs(Curriculum.clipRegister(c) - effSpec)
        val regPenalty = when (dist) { 0 -> 0f; 1 -> 10f; 2 -> 24f; 3 -> 48f; else -> 80f }
        return abs(c.seconds - seconds) + (if (over > 0) 150 * over else if (over < -0.5f) -60 * (over + 0.5f) else 0f) + regPenalty + (if (c.seconds < 5) 40 else 0) + sink(c.id)
    }
    /** Whether they'd manage [c]: few words beyond them, and not far longer than they're used to. */
    fun suits(c: Clip) = (common.isEmpty() || load(c) <= words * 1.1f) && c.seconds in Content.SHORT..maxOf(10f, minOf(maxOf(20f, seconds * 2), most))
    fun near(c: Clip) = place.isNotEmpty() && Places.of(c.sub) == place
    /** How [c] would feel to them now, by its words, its speed and how clear it is. A long one isn't harder for being long. */
    fun fit(c: Clip): Fit { val load = load(c); return if (load < words * 0.5f) Fit.EASY else if (load <= words * 1.1f) Fit.RIGHT else if (load <= words * 1.6f) Fit.STRETCH else Fit.HARD }
    /** Memoized prefix check against words they are taken to know, avoiding an eager all-prefixes HashSet. */
    private val knownPrefix = HashMap<String, Boolean>()
    private fun hasKnownPrefix(prefix: String): Boolean = knownPrefix.getOrPut(prefix) {
        val limit = words * 0.9f
        common.any { (k, _) -> k.length >= prefix.length && k.startsWith(prefix) && rank(k) < limit }
    }
    /** Up to [most] words of [c] likely to be new to them: said more than once if possible, and the commonest first, since those are the most use. Another form of a word they know isn't new, and words outside [common] may be slips of the transcript. */
    fun news(c: Clip, most: Int = 2): List<Line> {
        val said = c.segments.flatMap { s -> Content.words(s.line.ur).map { it to s.line } }.filter { (w, _) -> w.length > 2 && rank(w) >= words * 0.9f && (w.length < 5 || !hasKnownPrefix(w.dropLast(2))) }.groupBy({ it.first }, { it.second })
        return said.entries.sortedWith(compareBy({ it.value.size < 2 }, { common.getValue(it.key) })).take(most).mapNotNull { (w, l) -> Examples.spot(l[0].ur, w)?.let { Follow.cut(l[0], it) } }
    }
}
private fun hard(c: Clip, common: Map<String, Int>, pace: Map<String, Pace>, fast: Float, shift: FloatArray?, found: Map<String, Float>) =
    Curriculum.smoothedLoad(c, common, pace, fast, shift, found)

/** How hard a recording is for one learner. */
enum class Fit { EASY, RIGHT, STRETCH, HARD }

/** Which recording to suggest next: the built-in ladder first, then library recordings that keep getting longer. */
object Ladder {
    fun next(builtIn: List<Clip>, library: List<Clip>, finished: Map<String, Long>, today: Long, heard: Map<String, Heard> = emptyMap(), aim: Aim = Aim(goal(library, finished, heard)), twins: Map<String, Long> = Cuts.heard(builtIn + library, finished)): Clip {
        fun at(c: Clip) = finished["clip:${c.id}"]
        (builtIn + library).firstOrNull { at(it) == today }?.let { return it }
        fun new(c: Clip) = at(c) == null && c.id !in twins
        // If none suits, short ones first.
        builtIn.filter(::new).let { l -> l.filter(aim::suits).minByOrNull { it.seconds } ?: l.minByOrNull { it.seconds * 1.5f + 20f * aim.load(it) / aim.words } }?.let { return it }
        return library.filter(::new).minByOrNull(aim::miss) ?: (builtIn + library).minBy { at(it) ?: twins[it.id] ?: 0L }
    }
    /** The aim for this learner today. The phase they gave is where it starts; books, videos, stories, and recordings move it. Every eighth day reaches further, unless [reach] is off. */
    fun aim(content: Content, library: List<Clip>, store: Store, reach: Boolean = true): Aim {
        val s = store.settings; val phase = Phase.of(s.effectivePhase)
        val clips = (content.clips + library).associateBy { it.id }
        var able = Ability(Ability.of(phase.seedWords)); var top = Float.MAX_VALUE
        // Someone whom speed stops more often than new words finds the same fast recording harder.
        val stops = store.stops().toMap(); val fast = if (stops.isEmpty()) 1f else 0.7f + 1.5f * (stops[Stop.FAST] ?: 0) / stops.values.sum()
        val shift = Lexicon.shift(content.common, store)
        fun load(c: Clip) = hard(c, content.common, content.pace, fast, shift, store.crowd.hard)
        store.heard.entries.sortedWith(compareBy({ store.finished["clip:${it.key}"] ?: 0L }, { it.key })).forEach { (id, h) -> clips[id]?.let { c -> top = limit(top, h.felt, c, load(c) <= able.words); able = able.after(load(c), h, if (h.felt == Felt.HARD && c.seconds > 45) 0.3f else 1f) } }
        val words = PhaseEngine.ability(content, library, store, clips, fast, shift).words
        return Aim(minOf(goal(library, store.finished, store.heard, phase.startSeconds), top * 0.85f), (words * if (reach && store.day() % 8 == 7L) REACH else 1f).toInt(), content.common, s.lean, s.place, top * 0.95f, content.pace, fast, shift, Lexicon.learning(store, content.common, words.toInt()).mapNotNull { content.common[it] }.toSet(), store.crowd.hard, s.effectiveSpectrum, Quality.sink(store, content.doubts))
    }
    /** The length that was too long, thought to be [top] until now. Only a hard one whose words they [knew] says so, and nothing under 20 seconds is too long; each recording since that wasn't hard moves it on a little, and one as long moves it past. */
    internal fun limit(top: Float, felt: Felt?, c: Clip, knew: Boolean): Float = when (felt) {
        Felt.HARD -> if (knew) minOf(top, maxOf(20f, c.seconds * 0.9f)) else top
        Felt.EASY, Felt.RIGHT -> if (top == Float.MAX_VALUE) top else maxOf(top * (if (felt == Felt.EASY) 1.03f else 1.01f), c.seconds * 1.1f)
        null -> top
    }
    const val REACH = 1.25f
    /** Seconds: from [start], five more with each library recording finished, or less while they're under half a minute, faster or slower as the learner finds them easy or hard. For five recordings after a hard one the climb is gentle, even if some are easy. */
    fun goal(library: List<Clip>, finished: Map<String, Long>, heard: Map<String, Heard> = emptyMap(), start: Float = 30f): Float {
        val ids = library.map { it.id }.toSet(); var gentle = 0
        return finished.entries.filter { it.key.startsWith("clip:") }.map { it.key.removePrefix("clip:") to it.value }.sortedWith(compareBy({ it.second }, { it.first })).fold(start) { goal, (id, _) ->
            val h = heard[id]; val more = if (id in ids) minOf(5f, goal / 6) else 0f
            val next = goal + (if (gentle > 0) minOf(more, 1f) else more) + (h?.shift ?: 0).let { if (gentle > 0) minOf(it, 5) else it }
            gentle = if (h?.felt == Felt.HARD) 5 else maxOf(0, gentle - 1)
            next.coerceIn(minOf(15f, start), 300f)
        }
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
