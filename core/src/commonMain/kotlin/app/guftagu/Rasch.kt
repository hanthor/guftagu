package app.guftagu

import kotlin.math.exp
import kotlin.math.ln

/**
 * How hard recordings are and how able learners are, on one scale, by item response theory. Only the gap between
 * the two decides what a learner makes of a recording: how it felt (Andrich's rating scale model), the questions
 * got right, and whether they went back to hear it again. Nothing is steered by this yet.
 */
object Rasch {
    data class Answer(val who: String, val clip: String, val heard: Heard)
    /** [misfits] are recordings whose answers don't follow ability: confusing or faulty, so their difficulty stays where it started. */
    data class Scale(val ability: Map<String, Float>, val difficulty: Map<String, Float>, val misfits: Set<String>)

    /** Where a recording starts, from how rare its words are and how fast they're said. How clear it sounds isn't measured yet. */
    fun prior(c: Clip, common: Map<String, Int>): Float {
        val words = c.segments.sumOf { Content.words(it.line.ur).size }
        val speaking = c.segments.sumOf { (it.end - it.start).toDouble() }.toFloat()
        val speed = if (words == 0 || speaking <= 0) USUAL_SPEED else words / speaking
        return 1.2f * ln(c.need(common) / 1500f) + 0.8f * (speed - USUAL_SPEED)
    }

    /** A learner's ability from what they made of recordings of known difficulty. */
    fun ability(answers: List<Pair<Heard, Float>>, start: Float = 0f) = locate(answers.map { (h, difficulty) -> h to -difficulty }, start, LEARNERS)

    /** A recording's difficulty from what learners of known ability made of it, moved from [start] only as far as they justify. */
    fun difficulty(answers: List<Pair<Heard, Float>>, start: Float) = -locate(answers, -start, RECORDINGS)

    /** Estimates everyone and everything together, taking turns. */
    fun calibrate(answers: List<Answer>, prior: (String) -> Float): Scale {
        val byWho = answers.groupBy { it.who }; val byClip = answers.groupBy { it.clip }
        var difficulty = byClip.mapValues { prior(it.key) }; var ability = byWho.mapValues { 0f }
        repeat(15) {
            ability = byWho.mapValues { (_, l) -> ability(l.map { it.heard to difficulty.getValue(it.clip) }) }
            difficulty = byClip.mapValues { (id, l) -> difficulty(l.map { it.heard to ability.getValue(it.who) }, prior(id)) }
        }
        val misfits = byClip.filter { (id, l) -> l.size >= ENOUGH && spread(l.map { it.heard to ability.getValue(it.who) - difficulty.getValue(id) }) > MISFIT }.keys
        return Scale(ability, difficulty.mapValues { if (it.key in misfits) prior(it.key) else it.value }, misfits)
    }

    /** One thing a hearing showed: [got], where [expected] was, with [variance]. */
    private class Sign(val got: Float, val expected: Float, val variance: Float, val weight: Float = 1f)

    /** The signs in [h] for a learner [x] above the recording. */
    private fun signs(h: Heard, x: Float): List<Sign> = buildList {
        if (h.fault != null) return@buildList
        h.felt?.let {
            // Hard, just right and easy score 0, 1 and 2. The two thresholds are fixed, in order, either side of the difficulty.
            val right = exp(x + STEP); val easy = exp(2 * x); val all = 1 + right + easy
            val mean = (right + 2 * easy) / all
            add(Sign(when (it) { Felt.HARD -> 0f; Felt.RIGHT -> 1f; Felt.EASY -> 2f }, mean, (right + 4 * easy) / all - mean * mean))
        }
        val p = 1 / (1 + exp(-(x + STEP)))
        if (h.asked > 0) add(Sign(h.right.toFloat(), h.asked * p, h.asked * p * (1 - p)))
        // Twice is usual: listening, then reading along. People also replay what they like, so more counts for little.
        if (h.plays > 0) add(Sign(if (h.plays > 2) 0f else 1f, p, p * (1 - p), REPLAY))
    }

    /** The most likely place t, where each hearing's gap is t plus its offset, given that it is probably within [sd] of [mean]. */
    private fun locate(answers: List<Pair<Heard, Float>>, mean: Float, sd: Float): Float {
        var t = mean
        repeat(20) {
            var slope = (mean - t) / (sd * sd); var curve = 1 / (sd * sd)
            answers.forEach { (h, offset) -> signs(h, t + offset).forEach { slope += it.weight * (it.got - it.expected); curve += it.weight * it.variance } }
            t += (slope / curve).coerceIn(-1f, 1f)
        }
        return t
    }

    /** The mean square fit: about 1 when answers follow the gap, more when they don't. Replays are left out. */
    private fun spread(gaps: List<Pair<Heard, Float>>): Float {
        val signs = gaps.flatMap { (h, x) -> signs(h.copy(plays = 0), x) }
        val expected = signs.sumOf { it.variance.toDouble() }
        return if (expected == 0.0) 1f else (signs.sumOf { ((it.got - it.expected) * (it.got - it.expected)).toDouble() } / expected).toFloat()
    }

    private const val STEP = 1f
    private const val REPLAY = 0.25f
    private const val USUAL_SPEED = 2.5f
    private const val LEARNERS = 1.2f
    private const val RECORDINGS = 0.5f
    private const val ENOUGH = 30
    private const val MISFIT = 1.3f
}
