package app.guftagu

import kotlin.test.*

class MeetingTest {
    private var today = 100L
    private fun store(from: String? = null) = Store(from, { today }) {}

    @Test fun everyIdeaIsWholeAndUnlikeTheOthers() {
        assertEquals(Meeting.IDEAS.size, Meeting.IDEAS.map { it.id }.toSet().size)
        for (part in listOf<(MeetingIdea) -> String>({ it.todo.en }, { it.todo.hi }, { it.todo.ur }, { it.say.en }, { it.say.hi }, { it.say.ur })) assertEquals(Meeting.IDEAS.size, Meeting.IDEAS.map(part).distinct().size)
        for (i in Meeting.IDEAS) for (l in listOf(i.todo, i.say)) {
            listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), i.id) }
            assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi), i.id)
            assertTrue(l.ur.last() in "۔؟" && l.hi.last() in "।?" && l.ro.last() in ".?" && l.en.last() in ".?", i.id)
            for (woman in listOf(false, true)) l.forSpeaker(woman).let { assertFalse(Regex("[{}]").containsMatchIn(it.ur + it.hi + it.ro), i.id) }
            assertEquals('{' in l.hi, '{' in l.ur, i.id); assertEquals('{' in l.hi, '{' in l.ro, i.id)
        }
    }

    @Test fun aFewIdeasAtATimeForWhereTheyLive() {
        val s = store(); val lists = Living.entries.associateWith { Meeting.suited(it, s) }
        for ((where, all) in lists) {
            assertTrue(all.size >= 10, "$where: ${all.size}"); assertTrue(all.all { where in it.where })
            val turns = (all.size + Meeting.AT_ONCE - 1) / Meeting.AT_ONCE
            for (turn in 0..turns) Meeting.few(all, turn).let { assertEquals(3, it.size); assertEquals(3, it.distinct().size) }
            assertEquals(all.toSet(), (0 until turns).flatMap { Meeting.few(all, it) }.toSet(), "every one has its turn")
        }
        assertFalse(lists.getValue(Living.FAR).any { it.id == "journey" }); assertFalse(lists.getValue(Living.AMONG).any { it.id == "swap" })
        assertEquals(listOf("a"), Meeting.few(listOf("a"), 4))
    }

    @Test fun whatWasTriedComesLastAndIsNeverUsedUp() {
        val s = store(); val first = Meeting.suited(Living.FAR, s).map { it.id }
        Meeting.attempt(first[0], s); today = 105; Meeting.attempt(first[1], s)
        assertEquals(first.drop(2) + first.take(2), Meeting.suited(Living.FAR, s).map { it.id })
        assertTrue(Meeting.tried(first[0], store(s.export())), "a backup knows which were tried")
    }

    @Test fun whomTheyMetIsKeptApartFromTheirProgress() {
        var saved = ""; val p = People { saved = it }
        assertNull(p.living); p.live(Living.NEAR)
        p.keep(Met(0, 100, "  ", "nobody")); assertTrue(p.all.isEmpty(), "somebody has to be somebody")
        p.keep(Met(0, 100, " Asma ", "sells \"flowers\"", "her sister")); p.keep(Met(0, 103, "کریم", next = "گاؤں"))
        assertEquals(listOf(Met(2, 103, "کریم", next = "گاؤں"), Met(1, 100, "Asma", "sells \"flowers\"", "her sister")), p.all)
        p.keep(p.all[1].copy(next = "")); assertEquals(listOf(2, 1), p.all.map { it.id }); assertEquals("", p.all[1].next)
        val again = People(saved); assertEquals(p.all, again.all); assertEquals(Living.NEAR, again.living)
        again.forget(2); assertEquals(listOf(1), again.all.map { it.id })
        assertTrue(People("not json").all.isEmpty())
    }
}
