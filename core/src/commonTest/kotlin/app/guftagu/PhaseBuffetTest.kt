package app.guftagu

import kotlin.test.*

class PhaseBuffetTest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun everyPhaseHasNonEmptyBuffetAcrossAllSpectrumStops() {
        for (stop in 0..4) {
            val s = Store(null, { 100L }) {}
            s.update { it.withSpectrum(stop) }
            for (phase in 1..6) {
                val cat = PhaseBuffet.forPhase(content, emptyList(), s, phase)
                assertFalse(cat.isEmpty(), "phase=$phase stop=$stop must not be empty")
                assertTrue(cat.activityKindsCount() >= 3, "phase=$phase stop=$stop has only ${cat.activityKindsCount()} kinds")
            }
        }
    }

    @Test fun phase1IsVisualAndPartnerOnlyWithNoNativeClipsOrOutput() {
        val s = Store(null, { 100L }) {}
        s.update { it.withSpectrum(2).withPhase(1) }
        val p1 = PhaseBuffet.forPhase(content, emptyList(), s, 1)
        assertTrue(p1.watch.isNotEmpty(), "Phase 1 needs beginner videos")
        assertTrue(p1.books.isNotEmpty(), "Phase 1 needs picture books")
        assertTrue(p1.phonemes.isNotEmpty(), "Phase 1 needs phoneme contrast packs")
        assertTrue(p1.structuredInput.isNotEmpty(), "Phase 1 needs structured input sets")
        assertTrue(p1.hasTogether, "Phase 1 needs Practise with someone")
        assertTrue(p1.hasBarrier, "Phase 1 needs Half the facts each")
        assertTrue(p1.clips.isEmpty(), "Phase 1 must have zero native clips")
        assertTrue(p1.dialogues.isEmpty(), "Phase 1 must have zero dialogues")
        assertTrue(p1.topics.isEmpty(), "Phase 1 must have zero speaking topics")
        assertFalse(p1.hasTell, "Phase 1 must not include Tell me about your day")
        assertTrue(p1.shows.isEmpty(), "Phase 1 must have zero Phase 4–6 shows")
    }

    @Test fun phaseBuffetsCompoundMonotonicallyAndUnlockDisjointNewItems() {
        val s = Store(null, { 100L }) {}
        s.update { it.withSpectrum(2) }
        val cats = (1..6).associateWith { PhaseBuffet.forPhase(content, emptyList(), s, it) }

        for (p in 1..5) {
            val a = cats.getValue(p)
            val b = cats.getValue(p + 1)

            // Cumulative pools strictly contain every item from earlier phases.
            assertTrue(b.watch.map { it.video }.containsAll(a.watch.map { it.video }), "watch lost $p->$p+1")
            assertTrue(b.books.map { it.id }.containsAll(a.books.map { it.id }), "books lost $p->$p+1")
            assertTrue(b.stories.map { it.id }.containsAll(a.stories.map { it.id }), "stories lost $p->$p+1")
            assertTrue(b.clips.map { it.id }.containsAll(a.clips.map { it.id }), "clips lost $p->$p+1")
            assertTrue(b.dialogues.map { it.id }.containsAll(a.dialogues.map { it.id }), "dialogues lost $p->$p+1")
            assertTrue(b.decks.map { it.id }.containsAll(a.decks.map { it.id }), "decks lost $p->$p+1")
            assertTrue(b.shows.map { it.id }.containsAll(a.shows.map { it.id }), "shows lost $p->$p+1")

            // Unlocked tool flags never turn off as the learner moves up.
            if (a.hasTogether) assertTrue(b.hasTogether)
            if (a.hasBarrier) assertTrue(b.hasBarrier)
            if (a.hasSketch) assertTrue(b.hasSketch)
            if (a.hasRounds) assertTrue(b.hasRounds)
            if (a.hasTell) assertTrue(b.hasTell)
            if (a.hasInterviews) assertTrue(b.hasInterviews)
            if (a.hasShelf) assertTrue(b.hasShelf)
            if (a.hasLife) assertTrue(b.hasLife)
            if (a.hasAsk) assertTrue(b.hasAsk)
            if (a.hasVideos) assertTrue(b.hasVideos)
            if (a.hasSprints) assertTrue(b.hasSprints)

            // Newly unlocked slices are disjoint across adjacent phases.
            assertTrue(a.newWatch.map { it.video }.intersect(b.newWatch.map { it.video }.toSet()).isEmpty(), "newWatch overlap $p/${p + 1}")
            assertTrue(a.newBooks.map { it.id }.intersect(b.newBooks.map { it.id }.toSet()).isEmpty(), "newBooks overlap $p/${p + 1}")
            assertTrue(a.newDialogues.map { it.id }.intersect(b.newDialogues.map { it.id }.toSet()).isEmpty(), "newDialogues overlap $p/${p + 1}")
            assertTrue(a.newStories.map { it.id }.intersect(b.newStories.map { it.id }.toSet()).isEmpty(), "newStories overlap $p/${p + 1}")
            assertTrue(a.newShows.map { it.id }.intersect(b.newShows.map { it.id }.toSet()).isEmpty(), "newShows overlap $p/${p + 1}")
        }
        assertTrue(cats.getValue(2).strips.isNotEmpty())
        assertTrue(cats.getValue(3).strips.isNotEmpty(), "strips compound into Phase 3")
        assertTrue(cats.getValue(3).newRealForms.isNotEmpty())
        assertTrue(cats.getValue(4).hasSayings)
        assertTrue(cats.getValue(5).hasSprints)
        assertTrue(cats.getValue(6).hasSprints && cats.getValue(6).newShows.isNotEmpty())
    }

    @Test fun todayHasNoDefaultUnitCauseAndRecallInterleavesDecksByPhase() {
        val s = Store(null, { 100L }) {}
        s.update { it.withPhase(3).withSpectrum(2) }
        s.days[99L] = DayLog(reviews = 1, seconds = 600)
        val agenda = Guide.today(content, emptyList(), s)
        assertTrue(agenda.items.none { it.cause == Cause.UNIT }, "Today without explicit unit must not emit Cause.UNIT: $agenda")

        val phrases = Queue.newPhrases(content, emptyMap(), emptySet(), unit = "", phase = 3, spectrum = 2)
        assertTrue(phrases.isNotEmpty())
        assertTrue(phrases.take(10).map { it.deck }.toSet().size >= 4, "Expected cross-deck interleaving: ${phrases.take(10).map { it.deck }}")
    }
}
