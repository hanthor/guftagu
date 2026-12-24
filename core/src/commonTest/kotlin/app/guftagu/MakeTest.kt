package app.guftagu

import kotlin.test.*

class MakeTest {
    private val m = Content { testFiles.getValue(it) }.make

    @Test fun everyStepAndSlipIsWhole() {
        assertEquals(8, m.steps.size); assertEquals(6, m.slips.size)
        assertTrue(m.slips.all { it.wrong.man == true })
        val all = m.steps.flatMap { listOf(it.told, it.cue, it.doing) } + m.slips.flatMap { listOf(it.wrong, it.right) } + m.title + m.needs + m.thanks
        for (l in all) for (f in listOf(false, true)) { val x = l.forSpeaker(f)
            assertTrue(x.ur.any { it in '\u0621'..'\u06d3' } && x.ur.none { it in 'A'..'z' || it in '\u0900'..'\u097f' }, x.ur)
            assertTrue(x.hi.any { it in '\u0900'..'\u097f' } && x.hi.none { it in 'A'..'z' || it in '\u0621'..'\u06d3' }, x.hi)
            assertTrue(x.ro.isNotBlank() && x.en.isNotBlank() && x.ro.none { it > '\u007f' || it in "{}" }, x.ro) }
        // What the learner says while doing it is in their own gender.
        m.steps.forEach { s -> assertTrue(s.doing.forSpeaker(false).ro.endsWith("raha hoon.")); assertTrue(s.doing.forSpeaker(true).ro.endsWith("rahi hoon.")) }
    }
}
