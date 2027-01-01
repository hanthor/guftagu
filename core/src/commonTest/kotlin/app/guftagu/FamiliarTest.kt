package app.guftagu

import kotlin.test.*

class FamiliarTest {
    private val content = Content { testFiles.getValue(it) }
    private val places = Familiar.all(content).filter { it.list == ListKind.PLACES }
    private val things = Familiar.all(content).filter { it.list == ListKind.THINGS }

    @Test fun placesAndThingsEachHaveQuestionsOfTheirOwn() {
        assertTrue(places.size >= 12); assertTrue(things.size >= 10); assertEquals(setOf(FamiliarSpot.HOLD), things.map { it.spot }.toSet())
        for (s in FamiliarSpot.entries) assertTrue(Familiar.all(content).count { it.spot == s } >= 4, s.wire)
        val asked = Familiar.all(content).flatMap { it.questions + it.probes }.map { it.en }; assertEquals(asked.size, asked.distinct().size, "no question is there twice")
        assertTrue(places.all { it.questions.size >= 5 }); assertTrue(things.all { it.questions.size >= 4 && it.probes.size >= 3 }, "something to do with each thing")
        assertTrue(content.interviews.filter { it.spot == null }.all { it.list == null }); assertTrue(Familiar.all(content).all { it.stepped && it.picture.isNotEmpty() })
    }

    @Test fun aPlaceIsWalkedThroughAndThenRecorded() {
        val s = Store(null, { 1L }) {}; val g = places.first { it.spot == FamiliarSpot.NEAR }; assertEquals(g, Lists.guide(g.id, s, content))
        assertEquals(EventStep.LIST, Events.next(g.id, s, emptyList())); s.event(g.id) { it.copy(done = 2) }; assertEquals(EventStep.RECORD, Events.next(g.id, s, emptyList()))
        assertTrue("walking" in Lists.whole(ListKind.PLACES).en); assertTrue(Lists.between(g).containsAll(g.questions)); assertTrue(Lists.between(g).size > g.questions.size)
        val way = places.first { it.spot == FamiliarSpot.WAY }; assertTrue(Events.ask(way).en.endsWith(Lists.WAY.en)); assertTrue(Events.prompt(way).line.en.endsWith(Lists.WAY_BACK.en))
        s.tell(Telling(1, 1L, 60f, round = Events.round(g.id))); assertTrue(Events.key(g.id) in s.finished)
    }

    @Test fun whatTheyBothKnowIsOnTheirLists() {
        val s = Store(null, { 1L }) {}; fun rows() = Lists.all(content, s, emptyList()).map { it.kind to it.id }
        assertTrue(rows().isEmpty()); s.event("thing_lock") { it.copy(lived = true) }; s.event("place_park") { it.copy(done = 1) }
        assertEquals(listOf(ListKind.PLACES to "place_park", ListKind.THINGS to "thing_lock"), rows())
        assertEquals("place_park", Familiar.at(FamiliarSpot.NEAR, content, s).first().id); assertEquals("thing_lock", Familiar.at(FamiliarSpot.HOLD, content, s).first().id)
        s.unlist("thing_lock"); assertEquals(1, rows().size)
    }

    @Test fun eachStepIsCalledWhatItIs() {
        assertEquals("Name what's there", Lists.step(ListKind.PLACES, EventStep.LIST).label); assertEquals("Try everything with it", Lists.step(ListKind.THINGS, EventStep.EXPAND).label)
        for (st in EventStep.entries) assertEquals(StepWords(st.label, st.sub), Lists.step(ListKind.EVENTS, st))
        assertEquals("Now you tell all of it.", Lists.step(ListKind.DAYS, EventStep.TELL).sub)
        assertNotNull(content.lifePrompts.find { it.id == Sketches.PLACE && it.mode == SketchMode.MAP })
    }
}
