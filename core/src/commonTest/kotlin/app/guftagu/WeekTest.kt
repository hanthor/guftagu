package app.guftagu

import kotlin.test.*

class WeekTest {
    private fun week() = MyWeek()
    private fun one(id: String) = Week.idea(id)!!

    @Test fun everyIdeaIsWholeAndUnlikeTheOthers() {
        assertEquals(Week.IDEAS.size, Week.IDEAS.map { it.id }.toSet().size)
        for (part in listOf<(WeekIdea) -> String>({ it.todo.en }, { it.todo.hi }, { it.todo.ur }, { it.say.en }, { it.say.hi }, { it.say.ur })) (Week.IDEAS.map(part) + if (part(Week.IDEAS[0]) == Week.IDEAS[0].todo.en) Meeting.IDEAS.map { it.todo.en } else emptyList()).let { assertEquals(it.size, it.distinct().size) }
        for (i in Week.IDEAS) for (l in listOf(i.todo, i.say)) {
            listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), i.id) }
            assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi), i.id)
            assertFalse(Regex("[\\u0900-\\u097F]").containsMatchIn(l.ur), i.id); assertFalse(Regex("[\\u0600-\\u06FF]").containsMatchIn(l.hi), i.id)
            assertTrue(l.ur.last() in "۔؟" && l.hi.last() in "।?" && l.ro.last() in ".?" && l.en.last() in ".?", i.id)
            for (woman in listOf(false, true)) l.forSpeaker(woman).let { assertFalse(Regex("[{}]").containsMatchIn(it.ur + it.hi + it.ro), i.id) }
            assertEquals('{' in l.hi, '{' in l.ur, i.id); assertEquals('{' in l.hi, '{' in l.ro, i.id)
        }
    }

    @Test fun everyPartHasAChoiceWhereverTheyLive() {
        for (part in WeekPart.entries) for (where in Living.entries) week().ideas(part, where).let { all ->
            assertTrue(all.size >= Week.AT_ONCE, "$part, $where: ${all.size}"); assertTrue(all.all { it.part == part && where in it.where })
        }
        assertFalse(week().ideas(WeekPart.WORK, Living.FAR).any { it.id == "work-lunch" })
    }

    @Test fun theWeekShowsWhatIsLivedAndWhatCouldBe() {
        val w = week(); assertEquals(WeekPart.entries.toList(), w.parts(null))
        w.mark(WeekPart.FAITH, WeekHow.OUT); w.mark(WeekPart.MEDIA, WeekHow.LIVED)
        assertTrue(w.choose(one("home-meal"), 100)); assertEquals(listOf(WeekPart.HOME), w.parts(WeekHow.COULD), "trying something there says that it could be")
        assertEquals(listOf(WeekPart.WORK, WeekPart.FREE, WeekPart.FRIENDS), w.parts(null)); assertEquals(listOf(WeekPart.FAITH), w.parts(WeekHow.OUT))
        w.keep(w.trying.single().id); assertEquals(listOf(WeekPart.HOME, WeekPart.MEDIA), w.parts(WeekHow.LIVED)); assertTrue(w.trying.isEmpty())
        assertTrue(w.choose(one("media-news"), 101)); assertEquals(WeekHow.LIVED, w.how[WeekPart.MEDIA], "one more change takes nothing back")
    }

    @Test fun aFewChangesAtATimeAndTheirOwnToo() {
        val w = week()
        assertFalse(w.choose(WeekPart.HOME, "  ", 100)); assertTrue(w.choose(WeekPart.HOME, " read to the children ", 100)); assertEquals("read to the children", w.trying.single().own)
        assertTrue(w.choose(one("work-todo"), 100)); assertFalse(w.choose(one("work-todo"), 100), "not twice"); assertTrue(w.choose(one("free-walk"), 101))
        assertFalse(w.room); assertFalse(w.choose(one("media-songs"), 101)); assertEquals(3, w.changes.size)
        w.keep(w.trying.first().id); assertTrue(w.room, "what is part of the week makes room for another")
        assertFalse(w.ideas(WeekPart.FREE, Living.FAR).any { it.id == "free-walk" })
    }

    @Test fun whatWasLetGoComesUpAgainLast() {
        val w = week(); val first = w.ideas(WeekPart.HOME, Living.FAR).map { it.id }
        for (id in first.take(2)) { w.choose(one(id), 100); w.drop(w.trying.single().id) }
        assertEquals(first.drop(2) + first.take(2), w.ideas(WeekPart.HOME, Living.FAR).map { it.id }); assertTrue(w.changes.isEmpty())
    }

    @Test fun theirWeekIsKeptWholeAndApartFromTheirProgress() {
        var saved = ""; val w = MyWeek { saved = it }
        w.mark(WeekPart.FAITH, WeekHow.OUT); w.choose(one("free-walk"), 100); w.choose(WeekPart.WORK, "چائے \"ساتھ\"", 102); w.note(1, " by the river "); w.keep(1); w.choose(one("home-list"), 103); w.drop(3)
        val again = MyWeek(saved); assertEquals(w.how, again.how); assertEquals(w.changes, again.changes); assertEquals("by the river", again.changes.last().note); assertTrue(again.changes.last().kept)
        assertEquals("home-list", again.ideas(WeekPart.HOME, Living.AMONG).last().id)
        assertTrue(MyWeek("not json").changes.isEmpty()); assertTrue(MyWeek("""{"changes":[{"id":1,"day":1,"part":"home","idea":"gone"}]}""").changes.isEmpty())
        for (page in listOf(Week.PAGE, "${Week.PAGE}:faith", "${Week.ONE}:1")) assertNull(FeedbackNote.targetForRoute(page))
    }
}
