package app.guftagu

import kotlin.test.*

class TogetherTest {
    private val content = Content { testFiles.getValue(it) }
    private val drawings = content.art.pictures.keys
    private fun store() = Store(null, { 100L }) {}
    private fun plan(s: Store, seed: Int, none: Boolean = false) = Together.plan(Together.choose(s, seed), seed, none)
    /** A session's steps, as they come if all goes well. */
    private fun steps(t: Together): List<TogetherStep> = generateSequence(t) { it.tap(true) }.takeWhile { it.step != null }.map { it.step!! }.toList()

    @Test fun everyStepHasBothSides() {
        val all = (0..60).flatMap { steps(plan(store(), it)) + steps(plan(store(), it, none = true)) }
        assertEquals(Together.THINGS.size, all.filter { it.part == Doing.POINT }.map { it.id }.toSet().size); assertEquals(Together.COMMANDS.size, all.filter { it.part == Doing.DO }.map { it.id }.toSet().size)
        for (s in all) {
            (s.among + listOfNotNull(s.picture)).forEach { assertTrue(it in drawings, it) }
            if (s.part == Doing.POINT) { assertEquals(4, s.among.toSet().size); assertTrue(s.picture in s.among) }
            for (l in listOf(s.helper, s.learner, s.word)) {
                // The helper needs no English: each line is there in both scripts.
                assertTrue(l.ur.any { it in '\u0621'..'\u06d3' } && l.ur.none { it in 'A'..'z' || it in '\u0900'..'\u097f' }, l.ur)
                assertTrue(l.hi.any { it in '\u0900'..'\u097f' } && l.hi.none { it in 'A'..'z' || it in '\u0621'..'\u06d3' }, l.hi)
                assertTrue(l.en.isNotBlank() && l.ro.isNotBlank(), s.id)
            }
            // The learner isn't told the word they are to listen for.
            if (s.part != Doing.TALK && s.part != Doing.MEET) assertFalse(s.word.en.substringAfterLast(' ') in s.learner.en.lowercase().split(' '), s.learner.en)
        }
    }

    @Test fun pointingComesBeforeSpeaking() {
        val l = steps(plan(store(), 5)); assertEquals(l.map { it.part }.sorted(), l.map { it.part }); assertEquals(Doing.entries.toSet() - Doing.MEET, l.map { it.part }.toSet())
        assertTrue(l.filter { it.part == Doing.NAME }.all { n -> l.any { it.part == Doing.POINT && it.picture == n.picture } }, "named only after it was heard"); assertNotEquals(l, steps(plan(store(), 6)))
    }

    @Test fun someoneWhoKnowsNothingMeetsEachWordFirst() {
        for (seed in 0..30) { val l = steps(plan(store(), seed, none = true)); assertEquals(Doing.entries.toList(), l.map { it.part }.distinct()); val met = l.filter { it.part == Doing.MEET }.map { it.picture!! }.toSet(); assertEquals(4, met.size)
            l.filter { it.part == Doing.POINT || it.part == Doing.NAME }.forEach { assertTrue(it.picture in met); assertTrue(met.containsAll(it.among)) } }
        val t = plan(store(), 1, none = true).tap(true); assertEquals(emptyList(), t.knew, "hearing a word once isn't knowing it")
    }

    @Test fun theHelpersTapsMoveThroughTheSessionAndWhatWasMissedComesBackOnce() {
        val (a, b, c) = steps(plan(store(), 1))
        var s = Together(listOf(a, b, c)).tap(false).tap(true).tap(true)
        assertEquals(a, s.step); s = s.tap(false); assertNull(s.step); assertSame(s, s.tap(true))
        assertEquals(listOf(b.word, c.word), s.knew); assertEquals(listOf(a.word), s.notYet)
    }

    @Test fun aWordKnownOnTheSecondTryIsStillNotYetKnown() {
        val s = Together(steps(plan(store(), 1)).take(1)).tap(false).tap(true); assertNull(s.step); assertEquals(emptyList(), s.knew); assertEquals(1, s.notYet.size)
    }

    @Test fun whatTheHelperSawTeachesTheAppAndChoosesTheNextSession() {
        val s = store(); var t = plan(s, 3); val missed = t.step!!.word; t = t.tap(false); while (t.step != null) t = t.tap(true); t.keep(s, content.common)
        assertEquals(100L, s.finished[TOGETHER]); assertTrue(s.words.getValue(Content.words(missed.ur).single()).sure < 0); assertTrue(s.words.values.any { it.sure > 0 })
        assertEquals(missed, plan(s, 9).step!!.word, "what wasn't known opens the next one")
    }
}
