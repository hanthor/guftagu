package app.guftagu

import kotlin.test.*

class LookBackTest {
    private var day = 100L
    private fun store(phase: Int = 2) = Store(null, { day }) {}.apply { update { it.copy(phase = phase) } }
    private fun Store.minute() = tell(LookBack.minute(this, 60f))

    @Test fun aMinuteIsDueAtOnceAndThenEveryFewSessions() {
        val s = store(); assertTrue(LookBack.due(s)); LookBack.met(s); s.minute(); assertFalse(LookBack.due(s)); assertEquals(s.told[1], LookBack.today(s))
        // Two rounds on one day are one session, and days without any don't count.
        for (n in 1 until LookBack.EVERY) { day += 20; LookBack.met(s); LookBack.met(s); assertFalse(LookBack.due(s), "after $n") }
        day += 1; LookBack.met(s); assertTrue(LookBack.due(s)); s.minute(); assertFalse(LookBack.due(s)); assertEquals(2, LookBack.minutes(s).size)
        // All belong to the first, so that each can be heard beside it.
        day += 90; s.minute(); assertEquals(listOf(0, 1, 1), LookBack.minutes(s).map { it.first })
        s.untell(1); day += 1; s.minute(); assertEquals(LookBack.minutes(s).first().id, LookBack.minutes(s).last().first)
    }

    @Test fun beginnersAndListenersAreNotAsked() {
        assertFalse(LookBack.due(store(1))); assertFalse(LookBack.due(store(3).apply { update { it.copy(listenOnly = true) } }))
    }

    @Test fun theyAreNotBroughtUpTheNextDay() {
        val s = store(); s.minute(); day += 1; assertNull(Telling.again(s.told.values, day)); assertEquals(LookBack.MINUTE, Tales.most(LookBack.ASK.id, s))
        assertEquals(60f, LookBack.minute(s, 75f).seconds)
    }

    @Test fun whatTheyWantedComesBackOnce() {
        val s = store(); LookBack.keep(s, " The story ", "A walk round the market "); assertEquals(Look(100, "The story", "A walk round the market"), s.looks[100]); assertEquals("", LookBack.wanted(s), "it is for another day")
        day = 103; LookBack.met(s); assertEquals("A walk round the market", LookBack.wanted(s)); LookBack.met(s); day = 104; assertEquals("", LookBack.wanted(s), "a later session had no wish")
    }

    @Test fun theEndOfAnySessionCounts() {
        val s = store(); Together(emptyList()).keep(s, emptyMap()); assertEquals(setOf(100L), s.looks.keys.toSet()); day = 101; Sessions.end(1, s); assertEquals(setOf(100L, 101L), s.looks.keys.toSet())
        assertFalse(LookBack.done(s)); LookBack.finish(s); assertTrue(LookBack.done(s)); day = 102; assertFalse(LookBack.done(s))
    }

    @Test fun itIsKeptAndMerged() {
        val s = store(); LookBack.keep(s, "The story", ""); day = 101; LookBack.keep(s, "", "Bargain"); s.minute()
        val copy = Store(s.export(), { day }) {}; assertEquals(s.looks.toMap(), copy.looks.toMap()); assertEquals(s.told.toMap(), copy.told.toMap())
        val other = store(); other.look(Look(101, "Bread", "")); other.look(Look(90, "", "Tea")); other.merge(s.export()); assertEquals(listOf(Look(90, "", "Tea"), Look(100, "The story", ""), Look(101, "Bread", "Bargain")), other.looks.values.sortedBy { it.day })
    }

    @Test fun theTextsAreThere() {
        assertEquals(listOf("well", "stuck", "next"), LookBack.QUESTIONS.map { it.first })
        (LookBack.QUESTIONS.map { it.second } + LookBack.GUIDE + LookBack.ASK.line).forEach { l -> listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank()) }; assertTrue(l.ur.none { it in 'a'..'z' || it in '\u0900'..'\u097F' }); assertTrue(l.hi.none { it in 'a'..'z' || it in '\u0600'..'\u06FF' }) }
    }
}
