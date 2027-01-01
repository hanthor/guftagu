package app.guftagu

import kotlin.test.*

class RememberTest {
    private val content = Content { testFiles.getValue(it) }
    private fun names(vararg n: Int) = n.map { Shared.name("photo$it") }

    @Test fun photosStayInOrderAndInTheirOwnFile() {
        var saved: String? = null; val p = DayPhotos(null) { saved = it }; val (a, b, c) = names(1, 2, 3)
        assertTrue(p.add("own-1", listOf(a, b)).isEmpty()); p.add("own-1", listOf(b, c)); assertEquals(listOf(a, b, c), p.of("own-1"))
        p.move("own-1", 2, 0); p.move("own-1", 0, 5); assertEquals(listOf(c, a, b), p.of("own-1")); p.drop("own-1", a); assertEquals(listOf(c, b), DayPhotos(saved).of("own-1"))
        val many = (10..30).map { Shared.name("photo$it") }; assertEquals(many.drop(Shared.PHOTOS - 2), p.add("own-1", many)); assertEquals(0, p.room("own-1"))
        p.add("own-2", listOf(a)); assertEquals(setOf("own-2"), p.lost(setOf("own-1"))); assertEquals(Shared.PHOTOS, p.forget("own-1").size); assertEquals(setOf("own-2"), DayPhotos(saved).all.keys)
        assertTrue(DayPhotos("broken").all.isEmpty())
    }

    @Test fun aNameCannotLeadAnywhereElse() {
        assertTrue(Shared.mine(Shared.name("0123abcd")))
        for (bad in listOf("mine/../progress.json", "mine/", "mine/a/b", "covers/one.webp", "mine/ABCDEFG")) assertFalse(Shared.mine(bad), bad)
        assertTrue(DayPhotos("""{"own-1":["mine/../store.json"]}""").all.isEmpty())
    }

    @Test fun theDayComesBeforeItsStory() {
        val s = Store(null, { 1L }) {}; val i = Lists.idea(ListKind.DAYS, "Picnic", 5L, emptyList())!!; s.list(i); fun row() = Lists.all(content, s, emptyList()).single()
        assertEquals(Shared.DO, Shared.next(row(), s.event(i.id))); s.event(i.id) { it.copy(lived = true) }; assertEquals("Say what happened", Shared.next(row(), s.event(i.id)))
        assertTrue(Shared.over(EventRun(done = 1)), "one talked about before this was asked is over"); assertFalse(Shared.over(EventRun()))
        val g = Lists.guide(i.id, s, content)!!; val own = content.interviews.first { it.id == "shared_outing" }; assertTrue(Shared.day(g)); assertTrue(g.questions.containsAll(own.questions)); assertEquals(g.questions.size, g.questions.map { it.en }.distinct().size)
    }

    @Test fun anIdeaOfTheAppsIsInEveryScript() {
        val s = Store(null, { 1L }) {}; val line = Shared.ideas[3]
        for (t in listOf(line.en, line.ur, line.hi)) assertEquals(line, Lists.guide(Lists.idea(ListKind.DAYS, t, 1L, emptyList())!!, content)!!.line)
        assertTrue(Lists.plain(Lists.guide(Lists.idea(ListKind.DAYS, "Our day", 1L, emptyList())!!, content)!!.line)); assertFalse(Lists.plain(line)); assertTrue(s.ideas.isEmpty())
        assertTrue(Lists.plain(Lists.guide(Lists.idea(ListKind.EVENTS, line.en, 1L, emptyList())!!, content)!!.line))
    }

    @Test fun whatIsUnderWayLeads() {
        val s = Store(null, { 1L }) {}; val all = (1L..4L).map { n -> Lists.idea(ListKind.DAYS, "Day $n", n, s.ideas.values)!!.also(s::list) }
        s.event(all[1].id) { it.copy(lived = true) }; s.event(all[2].id) { it.copy(done = 1, cues = listOf("a")) }; s.tell(Telling(1, 1L, 60f, round = Events.round(all[0].id)))
        assertEquals(listOf("Day 3", "Day 2", "Day 4", "Day 1"), Shared.days(Lists.all(content, s, emptyList()), s).map { it.guide.line.en })
        assertEquals(1, Road.ALL.single { it.entry == "P3-03" }.count(Tally(content, emptyList(), s)))
    }

    @Test fun photosFollowTheVoice() {
        val (a, b, c) = names(1, 2, 3); val shown = Shared.shown(listOf(a, b, c), listOf(8f)); assertEquals(listOf(0f, 8f, -1f), shown.map { it.at })
        assertEquals(0, Shared.at(shown, 7.9f)); assertEquals(1, Shared.at(shown, 8f)); assertEquals(1, Shared.at(shown, 99f)); assertEquals(b, Shared.of(shown, 7.5f)); assertNull(Shared.of(emptyList(), 3f))
        assertEquals(listOf(0, 1), Shared.still(shown, listOf(b, a)).map { shown.indexOf(it) }); assertEquals(shown, Shared.read(Shared.write(shown)))
    }

    @Test fun everyLineIsInEveryScript() {
        for ((name, l) in mapOf("ideas" to Shared.ideas, "during" to Shared.during, "asks" to Shared.asks)) { assertTrue(l.size >= 6, name); assertTrue(l.all { it.ur.isNotBlank() && it.hi.isNotBlank() && it.ro.isNotBlank() && it.en.isNotBlank() }, name); assertEquals(l.size, l.map { it.en }.distinct().size) }
    }
}
