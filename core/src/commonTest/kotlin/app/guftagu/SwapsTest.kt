package app.guftagu

import kotlin.test.*

/** The Musts of P3-05 in docs/spec/phase-3.md. */
class SwapsTest {
    private val content = Content { testFiles.getValue(it) }
    private val play = content.rolePlays[0]
    private val store = Store(null, { 5L }) {}
    private fun story(id: String) = PrivateStory(id, "t", "", StorySource.NURTURER, "/x", "m4a", 9f, segments = emptyList())

    @Test fun theHelperPlaysTheLearnerFirst() {
        assertTrue(content.rolePlays.size >= 12)
        content.rolePlays.forEach { r ->
            val a = Swaps.start(0); val b = Swaps.start(1)
            assertEquals(r.parts[0], a.part(r, learner = false), r.id); assertEquals(r.parts[1], a.part(r, learner = true), r.id)
            assertEquals(r.parts[0], b.part(r, learner = true), r.id); assertEquals(r.parts[1], b.part(r, learner = false), r.id)
            assertEquals(4, listOf(a, b).flatMap { listOf(it.card(r, true).last(), it.card(r, false).last()) }.toSet().size, "nobody has seen the second cards")
        }
    }

    @Test fun eachRoundIsRecordedAndClearedUpBeforeTheNext() {
        val kept = mutableListOf<PrivateStory>()
        for (round in 0..1) {
            assertEquals(round, Swaps.round(play, store, kept)); assertEquals(EventStep.RECORD, Swaps.next(play, round, store, kept))
            kept += story("s$round"); Swaps.recorded(play, round, "s$round", store); assertEquals(EventStep.CLEAR, Swaps.next(play, round, store, kept))
            // New words are there to be explained only if some were put down.
            if (round == 0) {
                store.event(Swaps.id(play, 0)) { it.copy(words = listOf("w")) }
                Swaps.done(play, 0, EventStep.CLEAR, store, kept); assertEquals(EventStep.WORDS, Swaps.next(play, 0, store, kept)); Swaps.done(play, 0, EventStep.WORDS, store, kept)
            } else Swaps.done(play, 1, EventStep.CLEAR, store, kept)
            assertNull(Swaps.next(play, round, store, kept)); assertEquals(round == 1, Swaps.key(play) in store.finished)
        }
        assertNull(Swaps.round(play, store, kept))
        assertNull(Swaps.round(play, store, emptyList()), "what is over stays over without its recordings")
        // Played once more, there is something new to clear up.
        Swaps.recorded(play, 0, "s1", store); assertEquals(EventStep.CLEAR, Swaps.next(play, 0, store, kept)); assertTrue(store.event(Swaps.id(play, 0)).words.isEmpty())
    }

    @Test fun aLostRecordingIsMadeAgainAndNoneIsNeeded() {
        Swaps.recorded(play, 0, "gone", store); assertEquals(EventStep.RECORD, Swaps.next(play, 0, store, emptyList()))
        Swaps.unrecorded(play, 0, store, emptyList()); assertEquals(1, Swaps.round(play, store, emptyList())); assertFalse(Swaps.key(play) in store.finished)
        Swaps.unrecorded(play, 1, store, emptyList()); assertTrue(Swaps.key(play) in store.finished)
    }

    /** These have no cues, so an older copy must not win for that. */
    @Test fun anOlderBackupDoesntUndoIt() {
        var old = ""; Store(null, { 5L }) { old = it }.let { Swaps.recorded(play, 0, "a", it) }
        store.event(Swaps.id(play, 0)) { EventRun(words = listOf("w"), story = "b", done = 4) }
        store.merge(old); assertEquals("b", store.event(Swaps.id(play, 0)).story)
    }
}
