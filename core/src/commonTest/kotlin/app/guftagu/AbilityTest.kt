package app.guftagu

import kotlin.math.abs
import kotlin.test.*

class AbilityTest {
    private val hard = Heard(Felt.HARD, 0, 2); private val easy = Heard(Felt.EASY, 2, 2); private val right = Heard(Felt.RIGHT, 1, 2)
    private fun after(start: Float, vararg h: Pair<Int, Heard>) = h.fold(Ability(Ability.of(start))) { a, (load, x) -> a.after(load, x) }

    @Test fun whatWasToBeExpectedSaysLittle() {
        val a = Ability(Ability.of(2000f)); fun moved(load: Int, h: Heard) = a.after(load, h).at - a.at
        assertTrue(abs(moved(600, easy)) < 0.3f && abs(moved(7000, hard)) < 0.4f, "${moved(600, easy)} ${moved(7000, hard)}"); assertTrue(moved(7000, easy) > 0.8f, "${moved(7000, easy)}"); assertTrue(moved(600, hard) < -0.8f)
    }
    @Test fun surerWithEachAnswerButNeverQuite() {
        var a = Ability(Ability.of(1500f)); var last = 2f; repeat(6) { a = a.after(1200, right); assertTrue(a.spread < last); last = a.spread }; repeat(200) { a = a.after(1200, right) }; assertTrue(a.spread > 0.05f)
    }
    @Test fun findsSomeoneWhoSaidTooMuchOrTooLittle() {
        val less = after(2600f, 2300 to hard, 1700 to hard, 1200 to hard, 900 to right, 700 to right); assertTrue(less.words < 1500, "${less.words}")
        val more = after(800f, 700 to easy, 1200 to easy, 1800 to easy, 2500 to right, 2500 to right); assertTrue(more.words > 2000, "${more.words}")
    }
    @Test fun withoutAnAnswerNothingMoves() { val a = Ability(0.5f); assertEquals(a.at, a.after(900, Heard()).at) }
    @Test fun aLongOneCountsForLess() { val a = Ability(1f); assertTrue(a.after(900, hard, 0.3f).at > a.after(900, hard).at) }
    @Test fun whatEveryoneFoundHardLoadsMore() {
        val content = Content { testFiles.getValue(it) }; val c = content.clips[0]; val s = Store(null, { 1L }) {}; val before = Ladder.aim(content, emptyList(), s).load(c)
        s.crowd = Crowd(true, hard = mapOf(c.id to 1f)); assertTrue(Ladder.aim(content, emptyList(), s).load(c) in (before * 1.6f).toInt()..(before * 1.7f).toInt())
    }
}
