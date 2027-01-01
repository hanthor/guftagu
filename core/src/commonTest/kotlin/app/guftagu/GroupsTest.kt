package app.guftagu

import kotlin.test.*

/** Finding a group that does something the learner likes, and taking part: first listening, then small jobs, then talking. */
class GroupsTest {
    private val every = Groups.kinds.flatMap { it.find.values } + Joining.entries.flatMap { j -> Groups.kinds.flatMap { Groups.ideas(it.id, j) }.distinct() }

    @Test fun everyKindOfGroupCanBeLookedForWhereverTheLearnerLives() {
        assertTrue(Groups.kinds.size >= 8); assertEquals(Groups.kinds.size, Groups.kinds.map { it.id }.toSet().size)
        for (k in Groups.kinds) assertEquals(Living.entries.toSet(), k.find.keys, k.id)
        assertEquals(listOf(1, 2), listOf("other", "food").map { Groups.ways(Groups.kind(it)!!, Living.FAR).size })
        assertNull(Groups.kind("")); assertEquals("bat", Groups.kind("sport")?.pic)
    }

    @Test fun everyIdeaIsWholeAndUnlikeTheOthers() {
        for (part in listOf<(GroupIdea) -> String>({ it.todo.en }, { it.todo.hi }, { it.todo.ur }, { it.say.en }, { it.say.hi }, { it.say.ur })) every.map(part).let { all -> assertEquals(emptyList(), all.groupBy { it }.filter { it.value.size > 1 }.keys.toList()) }
        for (i in every) for (l in listOf(i.todo, i.say)) {
            listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), i.id) }
            assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi), l.en); assertTrue(l.ur.last() in "۔؟!" && l.hi.last() in "।?!" && l.ro.last() in ".?!" && l.en.last() in ".?!", l.en)
            for (woman in listOf(false, true)) l.forSpeaker(woman).let { assertFalse(Regex("[{}]").containsMatchIn(it.ur + it.hi + it.ro), l.en) }
            assertEquals('{' in l.hi, '{' in l.ur, l.en); assertEquals('{' in l.hi, '{' in l.ro, l.en)
        }
        for (i in every) assertFalse('{' in i.todo.hi, "only what is said depends on who says it")
    }

    @Test fun listeningComesFirstThenSmallJobsThenTalking() {
        assertEquals(listOf(Joining.LISTEN, Joining.JOBS, Joining.TALK), Joining.entries.toList())
        for (k in Groups.kinds) for (j in Joining.entries) Groups.ideas(k.id, j).let { all -> assertTrue(all.size >= Meeting.AT_ONCE, k.id); assertEquals(all.size, all.map { it.id }.toSet().size, "${k.id} $j") }
        assertTrue(Groups.ideas("food", Joining.JOBS).any { it.id == "jobs:chop" }); assertFalse(Groups.ideas("sport", Joining.JOBS).any { it.id == "jobs:chop" })
        val mine = MyGroups(); val id = mine.join("food", "The Friday kitchen", 100)!!; fun g() = mine.all.single()
        assertEquals(Joining.LISTEN, g().at)
        repeat(Groups.ENOUGH) { assertNull(Groups.next(g(), false)); mine.went(id, 101L + it, "") }; assertEquals(Joining.JOBS, Groups.next(g(), false)); assertEquals(Joining.LISTEN, g().at, "it only asks")
        mine.move(id, Joining.JOBS); assertNull(Groups.next(g(), false), "the visits before don't count"); repeat(Groups.ENOUGH) { mine.went(id, 110L + it, "") }
        assertEquals(Joining.TALK, Groups.next(g(), false)); assertNull(Groups.next(g(), true), "who only listens isn't asked to talk")
        mine.move(id, Joining.TALK); repeat(9) { mine.went(id, 120L + it, "") }; assertNull(Groups.next(g(), false)); mine.move(id, Joining.LISTEN); assertEquals(Joining.LISTEN, g().at)
    }

    @Test fun whatWasTriedComesLast() {
        val mine = MyGroups(); val id = mine.join("music", "choir", 1)!!; val first = Groups.ideas(mine.all[0]).map { it.id }
        mine.tried(id, first[0]); assertEquals(first.drop(1) + first[0], Groups.ideas(mine.all[0]).map { it.id })
    }

    @Test fun theGroupsAreKeptApart() {
        var saved = ""; val mine = MyGroups { saved = it }
        assertNull(mine.join("sport", "  ", 1)); assertEquals("", saved)
        assertEquals(1, mine.join("sport", " Cricket \"Sunday\" ", 100)); assertEquals(2, mine.join("faith", "مجلس", 103)); assertEquals(listOf(2, 1), mine.all.map { it.id })
        mine.went(1, 104, " they laughed a lot "); mine.move(1, Joining.JOBS); mine.went(1, 111, ""); mine.tried(1, "jobs:score")
        val again = MyGroups(saved); assertEquals(mine.all, again.all); assertEquals(listOf(Visit(111, Joining.JOBS), Visit(104, Joining.LISTEN, "they laughed a lot")), again.all[1].visits)
        again.unvisit(1, 0); assertEquals(listOf(104L), again.all[1].visits.map { it.day }); again.leave(2); assertEquals(listOf(1), again.all.map { it.id })
        assertTrue(MyGroups("not json").all.isEmpty())
    }
}
