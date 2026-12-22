package app.guftagu

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Memory state of one card. Days are local epoch days. */
data class Memory(val stability: Double, val difficulty: Double, val last: Long, val due: Long, val reps: Int = 1, val lapses: Int = 0)

enum class Grade(val label: String) { AGAIN("Again"), HARD("Hard"), GOOD("Good"), EASY("Easy") }

/** FSRS-6 scheduler with the published default weights, on a whole-day clock. */
object Fsrs {
    private val w = doubleArrayOf(0.212, 1.2931, 2.3065, 8.2956, 6.4133, 0.8334, 3.0194, 0.001, 1.8722, 0.1666, 0.796,
        1.4835, 0.0614, 0.2629, 1.6483, 0.6014, 1.8729, 0.5425, 0.0912, 0.0658, 0.1542)
    private val factor = 0.9.pow(-1 / w[20]) - 1

    fun recall(m: Memory, today: Long) = (1 + factor * max(0L, today - m.last) / m.stability).pow(-w[20])

    fun interval(stability: Double, retention: Double) =
        (stability / factor * (retention.pow(-1 / w[20]) - 1)).roundToInt().coerceIn(1, 1825)

    fun review(m: Memory?, g: Grade, today: Long, retention: Double = 0.9): Memory {
        val n = g.ordinal + 1
        if (m == null) {
            val s = w[n - 1]
            return Memory(s, initialDifficulty(n), today, today + interval(s, retention), 1, 0)
        }
        val r = recall(m, today)
        val s = when {
            today <= m.last -> {
                val k = exp(w[17] * (n - 3 + w[18])) * m.stability.pow(-w[19])
                m.stability * if (n >= 3) max(1.0, k) else k
            }
            g == Grade.AGAIN -> min(
                w[11] * m.difficulty.pow(-w[12]) * ((m.stability + 1).pow(w[13]) - 1) * exp(w[14] * (1 - r)),
                m.stability / exp(w[17] * w[18]))
            else -> m.stability * (1 + exp(w[8]) * (11 - m.difficulty) * m.stability.pow(-w[9]) * (exp(w[10] * (1 - r)) - 1) *
                (if (g == Grade.HARD) w[15] else 1.0) * (if (g == Grade.EASY) w[16] else 1.0))
        }.coerceIn(0.01, 3650.0)
        val moved = m.difficulty - w[6] * (n - 3) * (10 - m.difficulty) / 9
        val d = (w[7] * initialDifficulty(4) + (1 - w[7]) * moved).coerceIn(1.0, 10.0)
        return Memory(s, d, today, today + interval(s, retention), m.reps + 1, m.lapses + if (g == Grade.AGAIN) 1 else 0)
    }

    private fun initialDifficulty(n: Int) = (w[4] - exp(w[5] * (n - 1)) + 1).coerceIn(1.0, 10.0)
}
