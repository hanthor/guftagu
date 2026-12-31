package app.guftagu

import kotlin.test.*

/** Talking that stretches: arguing for a view, explaining, giving a talk and going on with a long story. */
class StretchTest {
    private val content = Content { testFiles.getValue(it) }
    private val kinds = TaleKind.entries.filter { it.stretch }
    private fun tale(k: TaleKind, about: String = "", text: String = "") = Tales.new(k, text, about, 1L, emptyList())!!

    @Test fun thereAreAtLeastTwentyFourSubjects() {
        assertEquals(listOf(TaleKind.VIEW, TaleKind.WORK, TaleKind.TALK), kinds)
        for (k in kinds) assertTrue(Tales.ideas(k).size >= 8, "$k"); assertTrue(Tales.ideas(TaleKind.PARTS).size >= 8)
        assertTrue((kinds + TaleKind.PARTS).sumOf { Tales.ideas(it).size } >= 24)
        for (k in kinds + TaleKind.PARTS) Tales.ideas(k).let { l -> assertEquals(l.size, l.map { it.first }.toSet().size, "$k"); assertEquals(l.size, l.map { it.second.en }.toSet().size, "$k") }
    }

    @Test fun eachSubjectHasSomethingNewToSayForDays() {
        val all = kinds.flatMap { k -> Tales.ideas(k).map { tale(k, it.first) } }
        for (t in all) {
            val days = (0..4).map { Tales.question(t, it) }; assertEquals(5, days.map { it.en }.toSet().size, t.about)
            assertEquals(days[4], Tales.question(t, 9), "all of it again, from then on")
            for (l in days) assertTrue(listOf(l.ur, l.hi, l.ro, l.en).all { it.isNotBlank() }, "$l")
        }
        assertEquals(all.size * 3, all.flatMap { Tales.questions(it) }.map { it.en }.toSet().size, "no question is used twice")
        for (k in kinds) { assertEquals(3, Tales.questions(tale(k, text = "Kites")).size, "a subject of one's own has them too"); assertTrue(Tales.ways(k).size >= 5) }
    }

    @Test fun aTalkIsRecordedForLongerAndGivenAgain() {
        val s = Store(null, { 1L }) {}; val t = tale(TaleKind.TALK, "water").also(s::tale); val round = Tales.round(t)
        assertEquals(Tales.TALK_MOST, Tales.most(round, s)); assertEquals(Telling.MOST, Tales.most("", s)); assertEquals(Telling.MOST, Tales.most("tale-99-0", s))
        val life = Tales.new(TaleKind.LIFE, "x", "", 5L, s.tales.values)!!.also(s::tale); assertEquals(Telling.MOST, Tales.most(Tales.round(life), s))
        s.tell(Telling(1, 1L, 400f, round = round, marks = listOf(Mark(30f, Slip.STUCK)))); s.tell(Telling(2, 1L, 420f, first = 1, round = round))
        assertEquals(2, Tales.mine(t, 0, s.told.values)!!.id, "the last time counts"); assertEquals(2, Telling.chain(s.told.values, s.told.getValue(1)).size)
        assertTrue("Saving water" in Tales.asked(round, s, content)!!.line.en)
    }

    @Test fun whatIsBegunIsKept() {
        var saved = ""; val a = Store(null, { 1L }) { saved = it }; for (k in kinds) a.tale(Tales.new(k, "", Tales.ideas(k)[0].first, 1L, a.tales.values)!!)
        assertEquals(a.tales.toMap(), Store(saved, { 1L }) {}.tales.toMap()); assertEquals(3, a.tales.size)
    }
}
