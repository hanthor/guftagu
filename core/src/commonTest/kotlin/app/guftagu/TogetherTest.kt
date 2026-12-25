package app.guftagu

import kotlin.test.*

class TogetherTest {
    private val drawings = Content { testFiles.getValue(it) }.art.pictures.keys

    @Test fun everyStepHasBothSides() {
        val steps = Together.FIRST
        assertEquals(steps.size, steps.map { it.id }.toSet().size)
        assertTrue(steps.any { it.picture != null } && steps.any { it.picture == null })
        for (s in steps) {
            s.picture?.let { assertTrue(it in drawings, it) }
            for (l in listOf(s.helper, s.learner, s.word)) {
                // The helper needs no English: each line is there in both scripts.
                assertTrue(l.ur.any { it in '\u0621'..'\u06d3' } && l.ur.none { it in 'A'..'z' || it in '\u0900'..'\u097f' }, l.ur)
                assertTrue(l.hi.any { it in '\u0900'..'\u097f' } && l.hi.none { it in 'A'..'z' || it in '\u0621'..'\u06d3' }, l.hi)
                assertTrue(l.en.isNotBlank(), s.id)
            }
        }
    }

    @Test fun theHelpersTapsMoveThroughTheSessionAndWhatWasMissedComesBackOnce() {
        val (a, b, c) = Together.FIRST
        var s = Together(listOf(a, b, c))
        assertEquals(a, s.step)
        s = s.tap(false).tap(true).tap(true)
        assertEquals(a, s.step)
        s = s.tap(false)
        assertNull(s.step)
        assertSame(s, s.tap(true))
        assertEquals(listOf(b.word, c.word), s.knew)
        assertEquals(listOf(a.word), s.notYet)
    }

    @Test fun aWordKnownOnTheSecondTryIsStillNotYetKnown() {
        val a = Together.FIRST.first()
        val s = Together(listOf(a)).tap(false).tap(true)
        assertNull(s.step)
        assertEquals(emptyList(), s.knew)
        assertEquals(listOf(a.word), s.notYet)
    }
}
