package app.guftagu

import kotlin.test.*

class PlacementCheckTest {
    private val content = Content { testFiles.getValue(it) }

    /** The levels tried for, and where it ends, when [can] says which checks are passed. */
    private fun place(canDo: Int, can: (Int) -> Boolean): Pair<List<Int>, Int> {
        val s = PlacementSession(canDo); val tried = mutableListOf<Int>()
        while (true) { val level = s.current ?: break; tried += level; s.record(can(level)) }
        return tried to s.placedPhase()
    }

    @Test fun goesUpWhileTheyPassAndDownWhileTheyDont() {
        assertEquals(listOf(2) to 1, place(1) { false })
        assertEquals(listOf(2, 3, 4) to 4, place(2) { true })
        assertEquals(listOf(3, 4) to 3, place(3) { it <= 3 })
        assertEquals(listOf(3, 2) to 2, place(3) { it <= 2 })
        assertEquals(listOf(4, 3, 2) to 2, place(4) { it <= 2 })
        assertEquals(listOf(5) to 5, place(6) { true }, "level 6 is never given")
        assertEquals(listOf(5, 4, 3) to 1, place(5) { false })
    }

    @Test fun someonePlacedAtALevelHasPassedTheCheckForIt() {
        // Everyone who passes the check a level ends with, and no harder one, lands on the level after it, if three checks can reach it.
        for (canDo in 2..6) for (able in 2..5) { val (tried, level) = place(canDo) { it <= able }; if (able in tried) assertEquals(able, level, "$canDo, $able") }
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
