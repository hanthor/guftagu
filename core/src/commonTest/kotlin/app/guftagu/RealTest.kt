package app.guftagu

import kotlin.test.*

/** The lines picked by hand from the recordings. The recordings themselves are checked by RealLinesTest in the app. */
class RealTest {
    private val real = Content { testFiles.getValue(it) }.real
    private fun Real.texts() = recorded.flatMap { s -> listOf(s.title, s.notice, s.task) + s.lines.flatMap { listOfNotNull(it.said.line, it.before?.line) } } + proverbs.flatMap { listOf(it.moment, it.line, it.meaning) }

    @Test fun everythingIsThere() {
        assertEquals(7, real.talk.size); assertEquals(listOf("ask", "yes", "refuse", "sorry", "promise"), real.acts.map { it.id }); assertEquals(14, real.forms.size); assertEquals(100, real.proverbs.size)
        real.talk.forEach { assertTrue(it.lines.size >= 3, it.id); it.lines.forEach { l -> assertNull(l.mark) } }
        (real.talk + real.forms).flatMap { it.lines }.forEach { assertEquals("", it.who) }
        real.forms.forEach { f -> assertTrue(f.lines.size in 9..10, f.id); assertEquals(f.lines.size, f.lines.map { it.clip to it.said.from }.toSet().size)
            f.lines.forEach { l -> val m = assertNotNull(l.mark, l.said.line.en); assertTrue(m.first >= 0 && m.last < l.said.line.ur.length); assertTrue(l.said.line.ur.substring(m).none { it.isWhitespace() }) } }
        assertEquals("نے", real.forms.first { it.id == "ne" }.lines[0].let { it.said.line.ur.substring(it.mark!!) })
        real.recorded.flatMap { it.lines }.forEach { l -> assertTrue(l.said.from < l.said.to); l.before?.let { assertTrue(it.from < it.to && it.to <= l.said.from + 0.4f && l.said.from - it.to < 4, l.said.line.en) } }
    }

    /** The point of these is that who is listening changes the words, so no set may come down to one pair of people. */
    @Test fun eachActIsSaidByDifferentPeopleToDifferentPeople() {
        val words = Words(testFiles.getValue("urdu.txt"))
        real.acts.forEach { a ->
            assertTrue(a.lines.size >= 7, a.id); assertEquals(a.lines.size, a.lines.map { it.clip to it.said.from }.toSet().size, a.id)
            a.lines.forEach { l -> assertNull(l.mark); assertTrue(", to " in l.who, l.said.line.en); for (hi in listOf(false, true)) assertNotNull(words.find(l.who, hi), l.who) }
            assertTrue(a.lines.map { it.who }.toSet().size >= 5, a.id)
            val listeners = a.lines.map { it.who.substringAfter(", to ") }.toSet()
            assertTrue(listeners.size >= 3, "${a.id}: $listeners")
            assertTrue(a.lines.map { it.pack }.toSet().size >= 4, a.id)
        }
        // Up, down and level: a student to the head teacher, a teacher to a student, a friend to a friend.
        val all = real.acts.flatMap { it.lines }.map { it.who }
        for (w in listOf("A student, to the head teacher", "A teacher, to a student", "A friend, to a friend", "A worker, to the boss")) assertTrue(w in all, w)
    }

    @Test fun eachTextIsInItsOwnScript() = real.texts().forEach { l ->
        for (man in listOf(false, true)) { val x = l.forSpeaker(man)
            assertTrue(x.ur.any { it in '\u0621'..'\u06d3' } && x.ur.none { it in 'A'..'z' || it in '\u0900'..'\u097f' }, x.ur)
            assertTrue(x.hi.any { it in '\u0900'..'\u097f' } && x.hi.none { it in 'A'..'z' || it in '\u0621'..'\u06d3' }, x.hi)
            assertTrue(x.ro.isNotBlank() && x.en.isNotBlank() && x.ro.none { it > '\u007f' || it in "{}[]" }, x.ro) }
    }

    @Test fun fetchesTheFewestPacks() {
        fun line(clip: String, pack: String) = RealLine(clip, pack, Spoken(0f, 1f, Line("ا", "अ", "a", "a")), null, null)
        val l = Line("ا", "अ", "a", "a")
        val sets = listOf(RealSet("one", l, l, l, listOf(line("a", "p"), line("b", "p"), line("c", "q"))), RealSet("two", l, l, l, listOf(line("d", "q"), line("e", "p"), line("f", "r"))))
        val sizes = mapOf("p" to 10L, "q" to 10L, "r" to 1000L)
        assertEquals(setOf("p", "q"), Real.fetch(sets, emptySet(), 2, sizes).toSet())
        assertEquals(emptyList(), Real.fetch(sets, setOf("a", "b", "d", "e"), 2, sizes), "enough already")
        assertEquals(listOf("p"), Real.fetch(sets, setOf("c", "d"), 2, sizes))
        assertEquals(emptyList(), Real.fetch(sets, emptySet(), 2, emptyMap()), "nothing on offer")
    }

    @Test fun wordTimesOnlyWhereTheWordsAgree() {
        val said = Spoken(1f, 3f, Line("ایک دو", "एक, दो", "ek, do", "one, two"))
        fun clip(hi: String, end: Float = 3f) = Clip("x", 1, "", "", "", 9f, emptyList(), listOf(Segment(1f, end, 1, Line("", hi, "", ""), "0b")), emptyList(), emptyList())
        assertEquals("0b", Real.segment(said, clip("एक दो")).beats); assertEquals(1, Real.segment(said, clip("एक दो")).speaker)
        assertEquals("", Real.segment(said, clip("एक दो तीन")).beats); assertEquals("", Real.segment(said, clip("एक दो", 4f)).beats)
    }
}
