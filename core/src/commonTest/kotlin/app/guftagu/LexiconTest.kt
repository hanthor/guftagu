package app.guftagu

import kotlin.test.*

class LexiconTest {
    private val common = (0 until 3000).associateBy { n -> var k = n; buildString { repeat(4) { append("بتجدرسکلمن"[k % 10]); k /= 10 } } }
    private val word = common.entries.associate { it.value to it.key }
    private fun line(vararg ranks: Int) = Line(ranks.joinToString(" ") { word.getValue(it) }, "", "", "")
    private var day = 100L
    private fun store() = Store(null, { day }) {}
    private fun Store.chance(rank: Int) = Lexicon.chance(rank, 1000, words[word.getValue(rank)], day)

    @Test fun startsFromHowCommonAWordIs() { val s = store(); assertTrue(s.chance(50) > 0.95f); assertEquals(0.5f, s.chance(1000), 0.01f); assertTrue(s.chance(2900) < 0.15f); assertNull(Lexicon.shift(common, s)) }

    @Test fun whatIsUnderstoodCountsForAndWhatStopsAgainst() { val s = store()
        repeat(4) { Lexicon.followed(s, common, listOf(line(1500, 20))) }; assertTrue(s.chance(1500) > 0.55f, "${s.chance(1500)}")
        val before = s.chance(20); Lexicon.stopped(s, common, listOf(line(20, 700, 2000)), 1000)
        assertTrue(before - s.chance(20) < 0.01f, "nobody blames an everyday word"); assertTrue(s.chance(2000) < 0.1f); assertTrue(s.chance(700) in 0.4f..0.67f, "${s.chance(700)}") }

    @Test fun signsFade() { val s = store(); Lexicon.shown(s, common, line(300), -3f); val then = s.chance(300); day += 180; assertTrue(s.chance(300) > then); day = 100 }

    @Test fun reviewsTeachItToo() { val s = store(); Lexicon.recalled(s, common, line(1000), Grade.EASY, 1000); assertTrue(s.chance(1000) > 0.75f); Lexicon.recalled(s, common, line(1001), Grade.AGAIN, 1000); assertTrue(s.chance(1001) < 0.35f)
        Lexicon.recalled(s, common, Line("کچھاور", "", "", ""), Grade.AGAIN, 1000); assertEquals(2, s.words.size) }

    @Test fun learningIsWhatWasMetAndNotYetKnown() { val s = store()
        Lexicon.shown(s, common, line(900), -1.5f); Lexicon.shown(s, common, line(600), -1.5f); Lexicon.shown(s, common, line(5), -1.5f); Lexicon.followed(s, common, listOf(line(1200)))
        assertEquals(listOf(word[600], word[900]), Lexicon.learning(s, common, 1000)); repeat(8) { Lexicon.shown(s, common, line(600), 1f) }; assertEquals(listOf(word[900]), Lexicon.learning(s, common, 1000))
        day += Lexicon.FRESH + 1; assertEquals(emptyList(), Lexicon.learning(s, common, 1000)); day = 100 }

    @Test fun keptInTheBackup() { val s = store(); assertFalse("\"words\"" in s.export()); Lexicon.shown(s, common, line(900), -1.5f); val t = store(); t.restore(s.export()); assertEquals(s.words.toMap(), t.words.toMap()) }

    @Test fun knownWordsMakeARecordingEasier() { val s = store(); val c = Clip("x", 0, "", "", "", 3f, emptyList(), listOf(Segment(0f, 3f, 0, line(10, 20, 1500))), emptyList(), emptyList()); val before = c.need(common, Lexicon.shift(common, s))
        repeat(5) { Lexicon.shown(s, common, line(1500), 1f) }; assertTrue(c.need(common, Lexicon.shift(common, s)) < before / 2) }
}
