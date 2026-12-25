package app.guftagu

import kotlin.math.*
import kotlin.random.Random
import kotlin.test.*

class RaschTest {
    private val random = Random(7)
    private fun normal() = (sqrt(-2 * ln(1 - random.nextDouble())) * cos(2 * PI * random.nextDouble())).toFloat()
    private fun chance(x: Float) = random.nextDouble() < 1 / (1 + exp(-x.toDouble()))
    /** What a made-up learner makes of a recording [x] logits below their ability. */
    private fun hear(x: Float): Heard {
        val hard = 1.0; val right = exp(x + 1.0); val easy = exp(2.0 * x); val r = random.nextDouble() * (hard + right + easy)
        return Heard(if (r < hard) Felt.HARD else if (r < hard + right) Felt.RIGHT else Felt.EASY, (0..1).count { chance(x + 1) }, 2, plays = if (chance(x + 1)) 2 else 3)
    }

    @Test fun findsMadeUpDifficultiesAndAbilitiesAndTheRecordingThatDoesNotFit() {
        val prior = List(40) { "c$it" }.associateWith { normal() * 0.8f }
        val hardness = prior.mapValues { it.value + normal() * 0.7f }
        val able = List(400) { "p$it" }.associateWith { normal() * 1.2f }
        val answers = able.flatMap { (who, a) -> hardness.keys.shuffled(random).take(20).map { id ->
            // Answers to c0 have nothing to do with who gives them.
            Rasch.Answer(who, id, hear((if (id == "c0") normal() * 2 else a) - hardness.getValue(id)))
        } }
        val found = Rasch.calibrate(answers, prior::getValue)
        fun off(of: Map<String, Float>) = sqrt(hardness.keys.minus("c0").map { (of.getValue(it) - hardness.getValue(it)).pow(2) }.average())
        assertTrue(off(found.difficulty) < 0.3, "off by ${off(found.difficulty)}")
        assertTrue(off(found.difficulty) < off(prior) / 2)
        val miss = sqrt(able.map { (found.ability.getValue(it.key) - it.value).pow(2) }.average())
        assertTrue(miss < 0.65, "abilities off by $miss")
        assertEquals(setOf("c0"), found.misfits)
        assertEquals(prior["c0"], found.difficulty["c0"])
    }

    @Test fun fewAnswersStayCloseToTheStart() {
        val hard = Heard(Felt.HARD, 0, 2)
        val one = Rasch.difficulty(listOf(hard to 0f), 0f)
        val many = Rasch.difficulty(List(30) { hard to 0f }, 0f)
        assertTrue(one > 0 && one < 0.6f && many > 2 * one, "$one $many")
        assertEquals(0.5f, Rasch.difficulty(emptyList(), 0.5f))
    }

    @Test fun whoFoundItHardMatters() {
        val hard = Heard(Felt.HARD, 0, 2)
        assertTrue(Rasch.difficulty(listOf(hard to 2f), 0f) > Rasch.difficulty(listOf(hard to -2f), 0f) + 0.5f)
    }

    @Test fun eachSignMovesALearnerAndGoingBackCountsForLess() {
        fun at(h: Heard) = Rasch.ability(listOf(h to 0f))
        assertTrue(at(Heard(Felt.HARD)) < at(Heard(Felt.RIGHT)) && at(Heard(Felt.RIGHT)) < at(Heard(Felt.EASY)))
        assertTrue(at(Heard(right = 0, asked = 2)) < 0 && at(Heard(right = 2, asked = 2)) > 0)
        // Listening and then reading along is twice; a third time is going back.
        assertTrue(at(Heard(plays = 3)) < 0 && at(Heard(plays = 2)) > 0)
        assertTrue(at(Heard(plays = 3)) > at(Heard(right = 0, asked = 1)))
        assertEquals(0f, at(Heard(Felt.HARD, fault = Fault.SOUND)))
    }

    @Test fun rarerWordsAndFasterSpeechStartHarder() {
        val common = mapOf("گھر" to 0)
        fun clip(words: String, seconds: Float) = Clip("a", 0, "", "", "", seconds, emptyList(), listOf(Segment(0f, seconds, -1, Line(words, "", "", ""))), emptyList(), emptyList())
        val plain = Rasch.prior(clip("گھر گھر گھر گھر", 2f), common)
        assertTrue(Rasch.prior(clip("گھر گھر گھر گھر", 1f), common) > plain)
        assertTrue(Rasch.prior(clip("گھر گھر گھر دریچہ", 2f), List(3000) { "w$it" to it }.toMap() + common) > plain)
    }
}
