package app.guftagu

import kotlin.test.*

class GrowingTest {
    private val content = Content { testFiles.getValue(it) }
    private var day = 200L
    private fun store(phase: Int = 6) = Store(null, { day }) {}.apply { update { it.copy(phase = phase) } }
    private fun tally(s: Store) = Tally(content, emptyList(), s)

    @Test fun itIsAskedEveryThreeMonthsAndTodayBringsItUpAtTheLastLevel() {
        val s = store(); assertTrue(Growing.waiting(s)); assertTrue(Growing.asks(s)); assertFalse(Growing.waiting(store(5)))
        Growing.answer(s, Follows.AMONG, true); assertFalse(Growing.asks(s)); day += 89; assertFalse(Growing.waiting(s)); day++; assertTrue(Growing.waiting(s)); assertTrue(Growing.asks(s))
        // The check of an earlier version counts, but there are no answers of it to show.
        val old = store(); old.finish("un6:checkin"); assertFalse(Growing.waiting(old)); assertTrue(Growing.asks(old)); day += 90; assertTrue(Growing.waiting(old))
    }

    @Test fun theTickOnThePathGoesWhenItIsTimeAgain() {
        val s = store(); fun done() = Road.of(6, tally(s)).single { it.step.entry == "P6-01" }.enough
        assertFalse(done()); Growing.answer(s, null, false); assertTrue(done()); day += 90; assertFalse(done())
    }

    @Test fun whatIsNotFollowedLeadsToTheLevelThatTeachesIt() {
        fun from(f: Follows?) = Grown(1, f, true).from
        assertNull(from(Follows.AMONG)); assertEquals(listOf(5, 4, 3, 2, 1), listOf(from(Follows.LIFE), from(Follows.KNOWN), from(Follows.SIMPLE), from(Follows.SEEN), from(null)))
        assertTrue(Grown(1, Follows.AMONG, true).growing); assertFalse(Grown(1, Follows.AMONG, false).growing); assertFalse(Grown(1, Follows.LIFE, true).growing)
    }

    @Test fun everyLevelHasSomethingToOfferAndWhatIsNewLeads() {
        for (n in 1..5) for (web in listOf(false, true)) for (alone in listOf(false, true)) {
            val s = store().apply { update { it.copy(alone = alone) } }; val help = Growing.help(n, tally(s), web)
            assertEquals(Growing.FEW, help.size, "$n $web $alone"); assertTrue(help.all { it.step.phase == n && (it.step.onWeb || !web) && !(alone && it.step.helper) })
        }
        val s = store(); val first = Growing.help(5, tally(s)).first(); repeat(20) { s.finish("clip:$it") }; content.clips.forEach { s.finish("clip:${it.id}") }; content.shows.forEach { s.finish("show:${it.id}") }
        assertEquals("P5-01", first.step.entry); assertTrue(Growing.help(5, tally(s)).first().n == 0)
        assertEquals(listOf(Week.PAGE, Week.ROOM, Groups.PAGE, "part:world"), Growing.more(tally(s)).map { it.step.start })
    }

    @Test fun nothingIsChangedButTheAnswersAndTheyAreKept() {
        var saved = ""; val s = Store(null, { day }) { saved = it }.apply { update { it.copy(phase = 6) } }; assertFalse("\"grown\"" in saved)
        val before = s.settings; Growing.answer(s, null, false); assertEquals(before, s.settings)
        val other = store(); other.restore(saved); assertEquals(Grown(200, null, false), other.grown)
        // The later answers win when two devices are joined.
        day += 5; val late = Store(null, { day }) { saved = it }; Growing.answer(late, Follows.KNOWN, true); other.merge(saved); assertEquals(Grown(205, Follows.KNOWN, true), other.grown)
        other.merge(s.export()); assertEquals(Grown(205, Follows.KNOWN, true), other.grown)
    }

    @Test fun theQuestionsAreTranslated() {
        val words = Words(testFiles.getValue("urdu.txt")); (Follows.entries.map { it.ask } + Growing.HEARS).forEach { assertNotNull(words.find(it, devanagari = true), it) }
    }
}
