package app.guftagu

import kotlin.math.exp
import kotlin.math.ln

/**
 * Where a learner stands, by item response theory. Learner and recording share one scale, and only the gap between them decides how a hearing goes: the same model as votes/src/scale.js,
 * which finds the difficulty of recordings from everyone's answers. [at] is the likeliest place and [spread] the doubt about it, as the variance of a normal curve. Each hearing moves the place by how far
 * it went against expectation, and by more the less was known before; so a strong learner who finds something easy hardly moves.
 * Someone who knows N common words stands at 2·ln(N/1000), and a recording that takes N, [ROOM] above that, since people are comfortable a little under what they can just manage.
 */
data class Ability(val at: Float, val spread: Float = 1f) {
    val words get() = 1000 * exp(at / 2)

    /** After hearing something that takes [load] words. [trust] is less than 1 where the answer may have been about something else, such as length. */
    fun after(load: Int, h: Heard, trust: Float = 1f): Ability {
        val gap = (at - of(load.toFloat()) - ROOM).coerceIn(-8f, 8f); var slope = 0f; var tells = 0f
        h.felt?.let { felt ->
            val one = exp(STEEP * gap + STEP); val two = exp(2 * STEEP * gap); val all = 1 + one + two; val mean = (one + 2 * two) / all
            slope += STEEP * (when (felt) { Felt.EASY -> 2; Felt.RIGHT -> 1; Felt.HARD -> 0 } - mean); tells += STEEP * STEEP * ((one + 4 * two) / all - mean * mean)
        }
        if (h.asked > 0) { val p = 1 / (1 + exp(-(gap + HELP))); slope += h.right - h.asked * p; tells += h.asked * p * (1 - p) }
        val left = 1 / (1 / spread + trust * tells)
        // They go on learning, so the doubt never dies away.
        return Ability((at + (left * trust * slope).coerceIn(-1f, 1f)).coerceIn(of(400f), of(8000f)), left + DRIFT)
    }

    companion object {
        fun of(words: Float) = 2 * ln(words / 1000)
        private const val STEP = 1f; private const val STEEP = 1.5f; private const val HELP = 1.5f; private const val ROOM = 0.4f; private const val DRIFT = 0.02f
    }
}
