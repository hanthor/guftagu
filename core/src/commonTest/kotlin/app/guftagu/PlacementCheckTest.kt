package app.guftagu

import kotlin.test.*

class PlacementCheckTest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun allFourProbesResolveBundledAssets() {
        assertEquals(4, PlacementCheck.PROBES.size)
        val a = PlacementCheck.PROBES[0]
        assertEquals(ProbeKind.BOOK, a.kind)
        assertEquals(2, PlacementCheck.bookRounds(PlacementCheck.book(content, a)).size)

        for (p in PlacementCheck.PROBES.drop(1)) {
            assertEquals(ProbeKind.CLIP, p.kind)
            val clip = PlacementCheck.clip(content, p)
            assertTrue(clip.questions.isNotEmpty(), "${p.id} clip ${clip.id} has no questions")
        }
        assertEquals("mol", PlacementCheck.clip(content, PlacementCheck.PROBES[3]).id)
        assertTrue(PlacementCheck.clip(content, PlacementCheck.PROBES[3]).roles.size >= 2)
    }

    @Test fun staircasePathsAndGentleBounds() {
        // Can-do 1: fails A -> Phase 1
        val s1 = PlacementSession(1)
        assertEquals("probe-a", s1.current?.id)
        assertNull(s1.record(passed = false, comfortable = false))
        assertEquals(1, s1.placedPhase())

        // Can-do 2: passes A, B, C comfortably -> max 3 probes, Phase 4 (capped <= 5)
        val s2 = PlacementSession(2)
        assertEquals("probe-a", s2.current?.id)
        assertEquals("probe-b", s2.record(true, true)?.id)
        assertEquals("probe-c", s2.record(true, true)?.id)
        assertNull(s2.record(true, true))
        assertEquals(3, s2.history.size)
        assertEquals(4, s2.placedPhase())

        // Can-do 3: passes B, fails C -> borderline B places at 2, comfortable B places at 3
        val s3Border = PlacementSession(3)
        assertEquals("probe-b", s3Border.current?.id)
        assertEquals("probe-c", s3Border.record(true, false)?.id)
        assertNull(s3Border.record(false, false))
        assertEquals(2, s3Border.placedPhase())

        val s3Down = PlacementSession(3)
        assertEquals("probe-a", s3Down.record(false, false)?.id)
        assertNull(s3Down.record(true, true))
        assertEquals(2, s3Down.placedPhase())

        // Can-do 4: passes C, passes D comfortably -> Phase 5 (never 6)
        val s4 = PlacementSession(4)
        assertEquals("probe-c", s4.current?.id)
        assertEquals("probe-d", s4.record(true, true)?.id)
        assertNull(s4.record(true, true))
        assertEquals(5, s4.placedPhase())

        // Can-do 6: passes D comfortably -> still capped at Phase 5
        val s6 = PlacementSession(6)
        assertEquals("probe-d", s6.current?.id)
        assertNull(s6.record(true, true))
        assertEquals(5, s6.placedPhase())

        // Can-do 5: fails D -> C -> fails C -> B -> passes B comfortably -> Phase 3
        val s5 = PlacementSession(5)
        assertEquals("probe-d", s5.current?.id)
        assertEquals("probe-c", s5.record(false, false)?.id)
        assertEquals("probe-b", s5.record(false, false)?.id)
        assertNull(s5.record(true, true))
        assertEquals(3, s5.placedPhase())
    }

    @Test fun applyNeverPollutesFinishedOrHeard() {
        val s = Store(null, { 100L }) {}
        assertFalse(s.settings.placed)
        PlacementCheck.apply(s, 4)
        assertTrue(s.settings.placed)
        assertEquals(4, s.settings.effectivePhase)
        assertEquals(3, s.settings.level)
        assertFalse(s.settings.phasePinned)
        assertTrue(s.finished.isEmpty())
        assertTrue(s.heard.isEmpty())

        PlacementCheck.apply(s, 6)
        assertEquals(5, s.settings.effectivePhase, "Phase 6 is never set by placement")
    }
}
