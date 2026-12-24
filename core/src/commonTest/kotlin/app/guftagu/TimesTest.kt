package app.guftagu

import kotlin.math.roundToInt
import kotlin.test.*

class TimesTest {
    private val line = Line("جی آپ کا نام کیا ہے", "जी आपका नाम क्या है", "ji aapka naam kya hai", "")
    private val clip = Clip("a", 1, "", "", "", 20f, emptyList(), listOf(Segment(10f, 14f, -1, line), Segment(15f, 16f, -1, line)), emptyList(), emptyList())
    private fun timed(text: String) = Times.add(listOf(clip), text).single().segments

    @Test fun rowsAreStepsFromWordToWord() {
        assertEquals(listOf(0, 20, 196), Times.read("0:~:").map { (it * 100).roundToInt() })
        val s = timed("#a\n5:b~5:\n\n")
        assertEquals("5:b~5:", s[0].beats); assertEquals("", s[1].beats)
        assertNull(s[0].wordAt(10.05f), "nothing has been said yet"); assertNull(s[0].wordAt(9f)); assertNull(s[0].wordAt(14.5f)); assertNull(s[1].wordAt(15.5f))
        fun word(t: Float) = s[0].wordAt(t)?.let { line.hi.drop(it).substringBefore(' ') }
        assertEquals(listOf("जी", "आपका", "आपका", "नाम", "क्या", "है"), listOf(10.1f, 10.3f, 11.2f, 11.4f, 13f, 13.2f).map(::word))
    }

    @Test fun aHeldWordIsFoundInTheSound() {
        val s = timed("#a\n5:b~5:\n\n")[0]
        assertEquals(10.3f, s.whenSaid(Examples.spot(line.ur, "آپ")!!)!!, 0.001f)
        assertEquals(10.3f, s.whenSaid(Examples.spot(line.ur, "کا")!!)!!, 0.001f, "part of one Devanagari word")
        assertEquals(11.3f, s.whenSaid(Examples.spot(line.ur, "نام")!!)!!, 0.001f); assertNull(clip.segments[0].whenSaid(0..1))
    }

    /** Whatever doesn't fit the words is left out: the line then lights up as a whole. */
    @Test fun timesThatDontFitAreIgnored() {
        listOf("", "#b\n5:b5:\n5:b5:", "#a\n5:b5\n", "#a\n5:b 5:\n", "#a\n5:b5:\n\n5:b5:\n").forEach { t -> assertTrue(timed(t).all { it.beats.isEmpty() }, t) }
        assertEquals(clip, Times.add(listOf(clip), null).single())
    }

    @Test fun builtInRecordingsAreTimed() {
        val content = Content { testFiles.getValue(it) }
        val all = content.clips.flatMap { it.segments }; val timed = all.filter { it.beats.isNotEmpty() }
        assertTrue(timed.size > all.size * 2 / 3, "${timed.size} of ${all.size}")
        timed.forEach { s ->
            val t = Times.read(s.beats)
            assertEquals(t.sorted(), t); assertTrue(t.last() <= s.end - s.start + 0.2f, s.line.hi)
            // Every script has a word to mark for nearly every word said.
            listOf(s.line.ur, s.line.hi, s.line.ro).forEach { shown -> assertTrue(Follow.map(s.line.hi, shown).let { m -> m.count { it == null } <= 1 + m.size / 10 }, shown) }
        }
    }
}
