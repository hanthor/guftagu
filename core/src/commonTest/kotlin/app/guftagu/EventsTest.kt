package app.guftagu

import kotlin.test.*

class EventsTest {
    private val content = Content { testFiles.getValue(it) }
    private val all = Events.all(content)
    private fun story(id: String) = PrivateStory(id, "Bus", "Dadi", StorySource.NURTURER, "/tmp/a.m4a", seconds = 30f, segments = emptyList())

    @Test fun thereAreFortyEventsEachWithItsOwnQuestions() {
        assertTrue(all.size >= 40); assertEquals(all.size, all.map { it.line.en }.distinct().size)
        for (a in EventArea.entries) assertTrue(all.count { it.area == a } >= 4, "${a.wire}: ${all.count { it.area == a }}")
        val asked = all.flatMap { it.questions }.map { it.en }; assertEquals(asked.size, asked.distinct().size, "no question is there twice")
        assertTrue(content.interviews.filter { it.kind != InterviewKind.ROUTINE }.all { it.area == null })
    }

    @Test fun theSixStepsComeInOrder() {
        val store = Store(null, { 20000L }) {}; val id = all[0].id; val stories = mutableListOf<PrivateStory>()
        fun next(records: Boolean = true) = Events.next(id, store, stories, records)
        fun done(s: EventStep) = store.event(id) { it.copy(done = s.ordinal + 1) }
        assertEquals(EventStep.LIST, next()); done(EventStep.LIST)
        assertEquals(EventStep.EXPAND, next()); done(EventStep.EXPAND)
        assertEquals(EventStep.RECORD, next()); done(EventStep.RECORD)
        assertEquals(EventStep.RECORD, next(), "without the recording there is nothing to clear up")
        stories += story("private_1"); store.event(id) { it.copy(story = "private_1") }
        assertEquals(EventStep.CLEAR, next()); done(EventStep.CLEAR)
        assertEquals(EventStep.WORDS, next()); done(EventStep.WORDS)
        assertEquals(EventStep.TELL, next()); assertFalse(Events.key(id) in store.finished)
        store.tell(Telling(1, 20000L, 60f, round = Events.round(id)))
        assertNull(next()); assertEquals(20000L, store.finished[Events.key(id)])
        stories.clear(); assertEquals(EventStep.RECORD, next(), "deleted, or left on another phone")
        assertNull(next(records = false), "a phone that can't record goes on without")
    }

    @Test fun tellingSomethingElseFinishesNoEvent() {
        val store = Store(null, { 1L }) {}; store.tell(Telling(1, 1L, 60f, round = "tell-day")); store.tell(Telling(2, 1L, 60f))
        assertTrue(store.finished.isEmpty()); assertNull(Events.of("life-child")); assertEquals("city_bus", Events.of(Events.round("city_bus")))
    }

    @Test fun stepsGoInWhereTheyBelong() {
        val l = listOf("wait", "get on", "get off")
        assertEquals(listOf("wait", "ticket", "get on", "get off"), Events.put(l, 1, " ticket ")); assertEquals("walk", Events.put(l, 9, "walk").last())
        assertEquals(l, Events.put(l, 1, "  ")); assertEquals(Events.MOST, (1..60).fold(l) { t, i -> Events.put(t, 0, "$i") }.size)
        assertEquals(listOf("kiraaya"), Events.word(Events.word(emptyList(), "kiraaya "), "kiraaya")); assertEquals(Events.WORDS, (1..60).fold(emptyList<String>()) { t, i -> Events.word(t, "$i") }.size)
    }

    @Test fun aRecordingIsHeardStepByStep() {
        fun spans(starts: List<Float>, seconds: Float) = Events.pieces(starts, seconds).map { it.start to it.end }
        assertEquals(listOf(0f to 10f), spans(emptyList(), 10f)); assertEquals(listOf(0f to 4f, 4f to 10f), spans(listOf(4f), 10f))
        assertEquals(listOf(0f to 4f, 4f to 10f), spans(listOf(0.2f, 4f, 4.3f, 9.8f), 10f), "a double tap makes no piece of its own"); assertEquals(listOf(0f to 1f), spans(listOf(3f), 0f))
    }

    @Test fun theyAreKeptInABackup() {
        var saved = ""; val a = Store(null, { 5L }) { saved = it }; a.finish("clip:x"); assertFalse("events" in saved)
        a.event("city_bus") { EventRun(true, listOf("بس", "टिकट"), listOf("kiraaya"), "private_1", 3) }; a.event("haircut") { it.copy(lived = true) }
        val b = Store(saved, { 5L }) {}; assertEquals(a.events.toMap(), b.events.toMap())
        b.event("haircut") { it.copy(lived = false) }; assertFalse("haircut" in b.events, "nothing is kept of one that was never begun")
        val c = Store(null, { 5L }) {}; c.event("city_bus") { EventRun(cues = listOf("x"), done = 1) }; c.event("tailor") { EventRun(cues = listOf("y"), done = 2) }; c.merge(saved)
        assertEquals(a.event("city_bus"), c.event("city_bus")); assertEquals(listOf("y"), c.event("tailor").cues); assertTrue(c.event("haircut").lived)
    }

    @Test fun clearedUpAndExplainedItIsOnTheShelf() {
        val store = Store(null, { 20000L }) {}
        val s = story("private_1").copy(segments = Events.pieces(listOf(4f), 30f), clarifications = listOf(WordClarification("wsw_1_a", "kiraaya", audioFile = "/tmp/w.m4a", seconds = 6f)))
        assertTrue(Shelf.all(listOf(s.toClip()), store, stories = listOf(s)).isEmpty())
        store.finish(Shelf.key(s.toClip()))
        assertEquals(listOf("private_1", "clar_wsw_1_a"), Shelf.all(listOf(s.toClip()), store, stories = listOf(s)).map { it.id })
    }
}
