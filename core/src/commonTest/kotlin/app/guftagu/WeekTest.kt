package app.guftagu

import kotlin.test.*

class WeekTest {
    private val all = Week.read(testFiles.getValue("week.txt"))
    private fun week() = MyWeek()
    private fun one(id: String) = all.first { it.id == id }

    @Test fun everyIdeaIsWholeAndUnlikeTheOthers() {
        assertEquals(all.size, all.map { it.id }.toSet().size)
        for (part in listOf<(WeekIdea) -> String>({ it.todo.en }, { it.todo.hi }, { it.todo.ur }, { it.say.en }, { it.say.hi }, { it.say.ur })) (all.map(part) + if (part(all[0]) == all[0].todo.en) Meeting.IDEAS.map { it.todo.en } else emptyList()).let { assertEquals(it.size, it.distinct().size) }
        for (i in all) for (l in listOfNotNull(i.todo, i.making?.start, i.say)) {
            listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), i.id) }
            assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi), i.id)
            assertFalse(Regex("[\\u0900-\\u097F]").containsMatchIn(l.ur), i.id); assertFalse(Regex("[\\u0600-\\u06FF]").containsMatchIn(l.hi), i.id)
            assertTrue(l.ur.last() in "۔؟" && l.hi.last() in "।?" && l.ro.last() in ".?" && l.en.last() in ".?", i.id)
            for (woman in listOf(false, true)) l.forSpeaker(woman).let { assertFalse(Regex("[{}]").containsMatchIn(it.ur + it.hi + it.ro), i.id) }
            assertEquals('{' in l.hi, '{' in l.ur, i.id); assertEquals('{' in l.hi, '{' in l.ro, i.id)
        }
    }

    @Test fun everyPartHasAChoiceWhereverTheyLive() {
        for (part in WeekPart.entries) for (where in Living.entries) week().ideas(all, part, where).let { some ->
            assertTrue(some.size >= Week.AT_ONCE, "$part, $where: ${some.size}"); assertTrue(some.all { it.part == part && where in it.where })
        }
        assertFalse(week().ideas(all, WeekPart.WORK, Living.FAR).any { it.id == "work-lunch" })
    }

    @Test fun thereIsRoomForOneAFamilyAndATeamAtHomeAtWorkInStudiesAndWithFriends() {
        for (whose in RoomFor.entries) for (at in RoomIn.entries) for (where in Living.entries) week().making(all, whose, at, where).let { some ->
            assertTrue(some.size >= 2, "$whose, $at, $where: ${some.size}"); assertTrue(some.all { it.making!!.whose == whose && it.making!!.where == at && it.part == at.part && where in it.where })
        }
        all.mapNotNull { it.making?.start }.let { s -> assertEquals(s.size, s.map { it.en }.distinct().size); assertEquals(s.size, s.map { it.hi }.distinct().size) }
        assertTrue(WeekPart.entries.all { p -> week().ideas(all, p, Living.NEAR).none { it.making != null } }, "the small changes stay small")
    }

    @Test fun roomIsMadeOneIdeaAtATime() {
        var saved = ""; val w = MyWeek { saved = it }; assertNull(w.whose); w.makeRoom(RoomFor.FAMILY)
        fun ids() = w.making(all, RoomFor.FAMILY, null, Living.FAR).map { it.id }
        val first = ids(); w.pass(first[0]); assertEquals(first.drop(1) + first[0], ids(), "what is passed over comes up again last")
        assertTrue(w.choose(one(first[1]), 100)); assertFalse(first[1] in ids()); assertEquals(1, w.trying.size); assertEquals(WeekHow.COULD, w.how[one(first[1]).part])
        val again = MyWeek(saved); assertEquals(RoomFor.FAMILY, again.whose); assertEquals(ids(), again.making(all, RoomFor.FAMILY, null, Living.FAR).map { it.id })
        assertTrue(w.choose(one("one-course"), 100)); assertEquals(WeekPart.WORK, w.trying.first().part, "studies belong with work")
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
        assertFalse(w.ideas(all, WeekPart.FREE, Living.FAR).any { it.id == "free-walk" })
    }

    @Test fun whatWasLetGoComesUpAgainLast() {
        val w = week(); val first = w.ideas(all, WeekPart.HOME, Living.FAR).map { it.id }
        for (id in first.take(2)) { w.choose(one(id), 100); w.drop(w.trying.single().id) }
        assertEquals(first.drop(2) + first.take(2), w.ideas(all, WeekPart.HOME, Living.FAR).map { it.id }); assertTrue(w.changes.isEmpty())
    }

    @Test fun theirWeekIsKeptWholeAndApartFromTheirProgress() {
        var saved = ""; val w = MyWeek { saved = it }
        w.mark(WeekPart.FAITH, WeekHow.OUT); w.choose(one("free-walk"), 100); w.choose(WeekPart.WORK, "چائے \"ساتھ\"", 102); w.note(1, " by the river "); w.keep(1); w.choose(one("home-list"), 103); w.drop(3)
        val again = MyWeek(saved); assertEquals(w.how, again.how); assertEquals(w.changes, again.changes); assertEquals("by the river", again.changes.last().note); assertTrue(again.changes.last().kept)
        assertEquals("home-list", again.ideas(all, WeekPart.HOME, Living.AMONG).last().id)
        assertTrue(MyWeek("not json").changes.isEmpty())
        for (page in listOf(Week.PAGE, "${Week.PAGE}:faith", "${Week.ONE}:1", Week.ROOM)) assertNull(FeedbackNote.targetForRoute(page))
    }
}
