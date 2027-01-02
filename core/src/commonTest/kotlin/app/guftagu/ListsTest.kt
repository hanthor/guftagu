package app.guftagu

import kotlin.test.*

class ListsTest {
    private val content = testContent
    private val stories = mutableListOf<PrivateStory>()
    private fun story(id: String) = PrivateStory(id, "Bus", "Dadi", StorySource.NURTURER, "/tmp/a.m4a", seconds = 30f, segments = emptyList())
    private fun Store.add(kind: ListKind, text: String, at: Long = 1L) = Lists.idea(kind, text, at, ideas.values)!!.also(::list)
    private fun Store.rows(records: Boolean = true) = Lists.all(content, this, stories, records)
    private fun Store.next() = Lists.next(rows(), chosen).map { it.id }

    @Test fun thePairKeepsSixLists() {
        val s = Store(null, { 1L }) {}
        val own = ListKind.entries.map { s.add(it, " ${it.wire} ") }
        assertEquals(6, own.map { it.id }.distinct().size, "put down in one moment, and still apart"); assertEquals("day", own[1].text)
        assertNull(Lists.idea(ListKind.DAYS, "DAY", 2L, s.ideas.values)); assertNull(Lists.idea(ListKind.DAYS, "  ", 2L, s.ideas.values)); assertNotNull(Lists.idea(ListKind.PLACES, "day", 2L, s.ideas.values))
        s.event("city_bus") { it.copy(lived = true) }; s.list(Lists.idea(content.rolePlays[0], 3L))
        assertEquals(listOf(2, 1, 1, 1, 2, 1), ListKind.entries.map { k -> s.rows().count { it.kind == k } })
        assertEquals(content.rolePlays[0].title, s.rows().last().guide.line)
        s.unlist("city_bus"); own.forEach { s.unlist(it.id) }; assertEquals(ListKind.SITUATIONS, s.rows().single().kind)
        s.list(Idea("play-gone", ListKind.SITUATIONS, "", "gone", 4L)); assertEquals(1, s.rows().size, "a role-play that isn't in the app any more")
    }

    @Test fun eachShowsHowFarItHasGot() {
        val s = Store(null, { 1L }) {}; val id = s.add(ListKind.PLACES, "bus stand").id
        fun marks() = s.rows().single().run { listOf(recorded, cleared, told) }
        fun next() = s.rows().single().next
        assertEquals(listOf(false, false, false), marks()); assertEquals(EventStep.LIST, next())
        s.event(id) { it.copy(cues = listOf("a", "b", "c"), done = 2) }; assertEquals(EventStep.RECORD, next()); assertTrue(s.rows().single().begun)
        stories += story("private_1"); s.event(id) { it.copy(story = "private_1", done = 3) }; assertEquals(listOf(true, false, false), marks())
        s.event(id) { it.copy(done = 4) }; assertEquals(listOf(true, true, false), marks()); assertEquals(EventStep.WORDS, next())
        s.event(id) { it.copy(done = 5) }; s.tell(Telling(1, 1L, 60f, round = Events.round(id))); assertEquals(listOf(true, true, true), marks()); assertNull(next())
        stories.clear(); assertEquals(listOf(false, false, true), marks(), "the recording was deleted")
    }

    @Test fun aSituationBeginsWithItsRecording() {
        val s = Store(null, { 1L }) {}; val id = s.add(ListKind.SITUATIONS, "a broken phone").id
        assertEquals(EventStep.RECORD, s.rows().single().next); assertEquals(EventStep.RECORD, Events.next(id, s, stories)); assertFalse(s.rows().single().begun)
        s.event(id) { it.copy(done = EventStep.TELL.ordinal) }; assertEquals(EventStep.TELL, s.rows(records = false).single().next, "a phone that can't record goes on without")
    }

    @Test fun theNextIsWhatTheyChoseThenWhatTheyBeganThenTheListsByTurns() {
        val s = Store(null, { 1L }) {}
        val e1 = s.add(ListKind.EVENTS, "one", 1).id; val e2 = s.add(ListKind.EVENTS, "two", 2).id; val d = s.add(ListKind.DAYS, "mela", 3).id; val p = s.add(ListKind.PLACES, "park", 4).id
        assertEquals(listOf(e1, d, p, e2), s.next())
        s.event(e2) { it.copy(done = 1) }; assertEquals(listOf(e2, d, p, e1), s.next(), "there is an event under way, so another can wait")
        s.event(p) { it.copy(done = 2) }; assertEquals(listOf(p, e2), s.next().take(2), "nearest to its end")
        s.choose(d); assertEquals(listOf(d, p, e2, e1), s.next())
        s.tell(Telling(1, 1L, 60f, round = Events.round(d))); assertEquals("", s.chosen); assertEquals(listOf(p, e2, e1), s.next(), "what has been told back isn't offered again")
    }

    @Test fun aGuideTellsThePlotOfAFilmOrABookTheyBothKnow() {
        val s = Store(null, { 1L }) {}; val offers = Lists.offers(ListKind.PLOTS, content, emptyList())
        assertEquals(KnownPlots.GROUPS.map { it.second }, offers.map { it.first }); assertTrue(offers.all { it.second.size >= 6 })
        val (idea, title) = offers.first().second.first(); s.list(idea.copy(at = 3L))
        assertEquals(title, s.rows().single().guide.line); assertEquals(ListKind.PLOTS, s.rows().single().kind); assertEquals(EventStep.LIST, s.rows().single().next)
        assertFalse(Lists.offers(ListKind.PLOTS, content, s.ideas.values).any { (_, l) -> l.any { it.first.id == idea.id } }, "what is on the list isn't offered again")
        assertEquals("", Lists.cards(s.ideas[idea.id]), "there are no cards to act it out with"); assertEquals("x", Lists.cards(Idea("play-x", ListKind.SITUATIONS, "", "x", 1L)))
        // It is recorded and cleared up like any everyday event, and then told back.
        stories += story("private_1"); s.event(idea.id) { it.copy(story = "private_1", done = EventStep.WORDS.ordinal) }; s.rows().single().run { assertTrue(recorded && cleared); assertFalse(told) }
        s.tell(Telling(1, 1L, 60f, round = Events.round(idea.id))); assertTrue(s.rows().single().told); assertTrue(Events.key(idea.id) in s.finished)
        s.list(Lists.plot("gone", 4L)); assertEquals(1, s.rows().size, "a title that isn't in the app any more")
    }

    @Test fun aGuideCanPickAnyOfTheTwentyFamiliarStoriesToTell() {
        val tales = KnownPlots.of("tale"); assertEquals(20, tales.size)
        assertEquals(content.bridge.map { it.id }, tales.map { it.first }, "the same stories, in the same order as the familiar stories")
        assertEquals("Stories known the world over", KnownPlots.GROUPS.first().second)
        val offered = Lists.offers(ListKind.PLOTS, content, emptyList()).first().second.map { it.first.play }
        assertEquals(tales.map { it.first }, offered)
        val s = Store(null, { 1L }) {}; tales.forEach { (id, _) -> s.list(Lists.plot(id, 1L)) }
        assertEquals(tales.map { it.second }.toSet(), s.rows().map { it.guide.line }.toSet()); assertTrue(s.rows().all { it.kind == ListKind.PLOTS && it.next == EventStep.LIST })
    }

    @Test fun aFamiliarStoryIsOfferedWhenItFitsUnderHalfAnHour() {
        val tales = KnownPlots.of("tale").map { it.first }.toSet()
        assertEquals(tales, KnownPlots.TALE_BAND.keys)
        assertTrue(KnownPlots.TALE_BAND.values.all { it in 1..3 })

        val s = Store(null, { 10L }) {}.apply { update { it.copy(phase = 3) } }
        val first = assertNotNull(KnownPlots.suggested(s))
        assertEquals("br_hare", first.id); assertEquals(1, first.band); assertFalse(first.steppedDown)

        // Two band-1 tales cleared in under 30 minutes advance the suggestion to band 2.
        for ((i, id) in listOf("br_hare", "br_wolf").withIndex()) {
            val plot = Lists.plot(id, (i + 1).toLong())
            s.list(plot)
            s.event(plot.id) { it.copy(done = EventStep.WORDS.ordinal, clearPace = Events.CLEAR_UNDER_30) }
        }
        val mid = assertNotNull(KnownPlots.suggested(s))
        assertEquals(2, mid.band); assertFalse(mid.steppedDown)

        // Taking more than 30 minutes on a band-2 tale steps back down to band 1.
        val slow = Lists.plot("br_bears", 3L)
        s.list(slow)
        s.event(slow.id) { it.copy(done = EventStep.WORDS.ordinal, clearPace = Events.CLEAR_OVER_30) }
        val down = assertNotNull(KnownPlots.suggested(s))
        assertEquals(1, down.band); assertTrue(down.steppedDown)
        assertTrue(down.reason.contains("thirty minutes"))

        // Two band-2 tales cleared in under 30 minutes advance the suggestion to band 3.
        for ((i, id) in listOf("br_ant", "br_sticks").withIndex()) {
            val plot = Lists.plot(id, (i + 4).toLong())
            s.list(plot)
            s.event(plot.id) { it.copy(done = EventStep.WORDS.ordinal, clearPace = Events.CLEAR_UNDER_30) }
        }
        val long = assertNotNull(KnownPlots.suggested(s))
        assertEquals(3, long.band); assertFalse(long.steppedDown)

        // clearPace persists through export/import/merge and omits the field when 0.
        var saved = ""
        val a = Store(null, { 5L }) { saved = it }
        a.event("plot-br_hare") { it.copy(done = 1) }
        assertFalse("clearPace" in saved)
        a.event("plot-br_hare") { it.copy(clearPace = Events.CLEAR_OVER_30) }
        assertTrue("clearPace" in saved)
        assertEquals(Events.CLEAR_OVER_30, Store(saved, { 5L }) {}.event("plot-br_hare").clearPace)
        val merged = Store(null, { 5L }) {}
        merged.event("plot-br_hare") { it.copy(done = 2) }
        merged.merge(saved)
        assertEquals(Events.CLEAR_OVER_30, merged.event("plot-br_hare").clearPace)
    }

    @Test fun theTitlesAreWhole() {
        val all = KnownPlots.GROUPS.flatMap { KnownPlots.of(it.first) }; assertEquals(all.size, all.map { it.first }.toSet().size); assertEquals(all.size, all.map { it.second.en }.toSet().size)
        for ((id, l) in all) { listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), id) }; assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi), id); assertEquals(l, KnownPlots.find(id)) }
    }

    @Test fun theyAreKeptInABackup() {
        var saved = ""; val a = Store(null, { 5L }) { saved = it }; a.finish("clip:x"); assertFalse("ideas" in saved || "chosen" in saved)
        val id = a.add(ListKind.DAYS, "میلہ").id; a.list(Lists.idea(content.rolePlays[0], 3L)); a.choose(id)
        val b = Store(saved, { 5L }) {}; assertEquals(a.ideas.toMap(), b.ideas.toMap()); assertEquals(id, b.chosen)
        val c = Store(null, { 5L }) {}; val mine = c.add(ListKind.PLACES, "park", 9L); c.merge(saved); assertEquals(a.ideas + (mine.id to mine), c.ideas.toMap()); assertEquals("", c.chosen)
        b.unlist(id); assertEquals("", b.chosen); assertFalse(id in b.ideas)
    }

    @Test fun eachKindAsksInItsOwnWay() {
        val s = Store(null, { 1L }) {}
        val guides = ListKind.entries.map { k -> Lists.guide(s.add(k, "x").id, s, content)!! }
        assertEquals(6, guides.map { Events.prompt(it).line.hi }.distinct().size); assertTrue(guides.all { Events.prompt(it).line.ur.startsWith("x: ") })
        assertTrue(guides.filter { it.list != ListKind.SITUATIONS }.all { it.questions.size >= 4 })
        assertNull(FeedbackNote.targetForRoute("${Lists.PAGE}:day")); assertNull(FeedbackNote.targetForRoute("${Events.STEP}:${guides[0].id}"))
    }
}
