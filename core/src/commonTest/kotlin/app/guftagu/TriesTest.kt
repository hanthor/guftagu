package app.guftagu

import kotlin.test.*

/** Saying a word the learner knows by ear, in up to three tries (P1-16). */
class TriesTest {
    private val content = Content { testFiles.getValue(it) }
    private var today = 100L
    private fun store() = Store(null, { today }) {}
    private fun Store.hears(vararg ids: String, sure: Float = 1f) = ids.forEach { id -> Lexicon.shown(this, content.common, Together.item(id).line, sure) }
    private fun toName(t: Together): Together { var s = t; while (s.step != null && s.step!!.part != Doing.NAME) s = s.tap(true); return s }
    private fun session(s: Store, none: Boolean = false, listenOnly: Boolean = false) = Together.plan(Together.choose(s, 1), 1, none, listenOnly, Sayable.things(s, content.pointing, 1))

    @Test fun onlyWordsFromAnEarlierSessionAreAskedFor() {
        val s = store()
        assertNull(toName(session(s)).step, "a first session only listens"); assertNull(toName(session(s, none = true)).step)
        s.hears("chai", "water"); assertEquals(emptyList(), Sayable.things(s, content.pointing, 1), "met today"); assertEquals(emptyList(), Sayable.alone(s, content.pointing, 1))
        today++; assertEquals(setOf("chai", "water"), Sayable.things(s, content.pointing, 1).toSet()); assertEquals(setOf("chai", "water"), Sayable.alone(s, content.pointing, 1).map { it.picture }.toSet())
        assertEquals(Doing.NAME, toName(session(s)).step!!.part); assertNull(toName(session(s, listenOnly = true)).step)
        s.hears("chai", sure = -2f); today++; assertEquals(listOf("water"), Sayable.things(s, content.pointing, 1), "a word that has been missed is heard again first")
        s.hears("milk", sure = 0.1f); today++; assertFalse("milk" in Sayable.things(s, content.pointing, 1), "met once isn't known well")
    }

    @Test fun picturesFoundByEarCountToo() {
        val s = store(); val pack = content.pointing.first(); pack.keep(s, content.common, 100, pack.items, emptyList())
        assertEquals(emptyList(), Sayable.alone(s, content.pointing, 1)); today++
        val l = Sayable.alone(s, content.pointing, 1); assertTrue(l.isNotEmpty() && l.size <= Sayable.MANY); assertTrue(l.all { it in pack.items && !it.doing }); assertEquals(l, Sayable.alone(s, content.pointing, 1))
        assertEquals(l.size, l.map { it.line.ur }.toSet().size)
        content.pointing.forEach { it.keep(s, content.common, 100, it.items, emptyList()) }; today++
        for (seed in 0..60) { val all = Sayable.alone(s, content.pointing, seed); assertEquals(Sayable.MANY, all.size); assertTrue(all.none { it.doing }); assertEquals(all.size, all.map { it.line.ur }.toSet().size) }
    }

    @Test fun threeTriesAtMostAndTheHelperSaysItLast() {
        val s = store(); s.hears("chai", "water", "milk"); today++
        val first = toName(session(s)); val word = first.step!!; assertTrue(first.trying); assertEquals(word.helper, first.helper)
        var t = first
        for ((n, r) in listOf(Rung.NOT_YET, Rung.UNDERSTOOD, Rung.UNDERSTOOD).withIndex()) { assertTrue(t.trying); t = t.tried(r); assertEquals(word.id, t.step!!.id); assertEquals(n == 2, t.tries.over)
            assertTrue(word.said.ur in t.helper!!.ur && word.said.hi in t.helper!!.hi && word.said.ro in t.helper!!.ro && word.said.en in t.helper!!.en); assertNotEquals(word.learner, t.learner) }
        assertFalse(t.trying); assertSame(t, t.tried(Rung.NATIVE), "no fourth try"); assertTrue("दोहराना नहीं" in t.helper!!.hi)
        val left = t.left; t = t.said(); assertEquals(left - 1, t.left); assertNotEquals(word.id, t.step!!.id); assertEquals(Tries(), t.tries); assertTrue(word.word in t.knew)
        // Just right at once: the helper still has the last word.
        t = t.tried(Rung.NATIVE); assertTrue(t.tries.over); assertTrue("दोहराना नहीं" in t.helper!!.hi)
    }

    @Test fun aWordThatDidNotComeIsLeftForAnotherDay() {
        val s = store(); s.hears("chai"); today++
        var t = toName(session(s)); val word = t.step!!.word; assertSame(t, t.said(), "not before a try")
        repeat(3) { t = t.take(Rung.NOT_YET.mark) }; val left = t.left; t = t.take('1'); assertEquals(left - 1, t.left, "it doesn't come round again"); assertEquals(listOf(word), t.notYet); assertFalse(word in t.knew)
    }

    @Test fun pointingAtItIsNotYetSayingIt() {
        val t = toName(Together.plan(listOf("chai", "water", "milk", "bread", "rice", "sit"), 1, say = listOf("chai"))); val word = t.step!!.word; assertTrue(word in t.knew)
        val end = t.tried(Rung.NOT_YET).tried(Rung.NOT_YET).tried(Rung.NOT_YET).said(); assertFalse(word in end.knew); assertEquals(listOf(word), end.notYet)
    }

    @Test fun eachRungAsksForTheNext() {
        val said = Line("یہ چائے ہے۔", "यह चाय है।", "yeh chaai hai.", "This is tea.")
        val all = Rung.entries.dropLast(1).map { Tries().tried(it) } + Tries().tried(Rung.NATIVE)
        assertEquals(4, all.map { it.helper(said) }.toSet().size); assertEquals(4, all.map { it.learner }.toSet().size); assertNull(Tries().helper(said))
        assertEquals(Rung.CLEAR, Tries(listOf(Rung.CLEAR, Rung.UNDERSTOOD)).best); assertEquals(4, Rung.entries.map { it.mark }.toSet().size); assertTrue(Rung.entries.none { it.mark in "01" })
        for (l in all.flatMap { listOf(it.helper(said)!!, it.learner!!) } + Rung.entries.map { it.label }) {
            assertTrue(l.ur.none { it in 'A'..'z' || it in '\u0900'..'\u097f' }, l.ur); assertTrue(l.hi.none { it in 'A'..'z' || it in '\u0621'..'\u06d3' }, l.hi) }
    }

    /** The helper's phone doesn't know what the learner knows, so the learner's tells it. */
    @Test fun bothPhonesAskForTheSameWordsAndCountTheSameTries() {
        val start = PairProtocol.ControlFrame.SessionStart("s", "nurturer", "point", chosen = PairedSession.defaultChosen(3), seed = 3)
        var a = PairedSession.start(start, "nurturer"); var b = PairedSession.start(start, "learner")
        fun send(f: PairProtocol.ControlFrame) { val g = PairProtocol.decodeFrame(PairProtocol.encodeFrame(f))!!; assertEquals(f, g); a = PairedSession.apply(a, g); b = PairedSession.apply(b, g); assertEquals(a.together, b.together) }
        assertNull(toName(a.together).step)
        // The helper may already have gone on when it arrives.
        send(PairProtocol.ControlFrame.StepAdvance("s", 0, false)); send(PairProtocol.ControlFrame.SayWords("s", listOf("water", "../evil", "chai")))
        while (a.step!!.part != Doing.NAME) send(PairProtocol.ControlFrame.StepAdvance("s", a.stepIndex, true))
        assertEquals("water", a.step!!.picture)
        val kept = a; send(PairProtocol.ControlFrame.SayWords("s", listOf("milk"))); assertEquals(kept, a, "too late to change them")
        val try1 = PairProtocol.ControlFrame.Tried("s", a.stepIndex, 0, "${Rung.UNDERSTOOD.mark}"); send(try1); assertEquals(1, a.together.tries.rungs.size); send(try1); assertEquals(1, a.together.tries.rungs.size, "the same try twice")
        send(PairProtocol.ControlFrame.Tried("s", a.stepIndex, 1, "?")); assertEquals(1, a.together.tries.rungs.size)
        send(PairProtocol.ControlFrame.Tried("s", a.stepIndex, 1, "${Rung.NATIVE.mark}")); assertTrue(a.together.tries.over)
        send(PairProtocol.ControlFrame.StepAdvance("s", a.stepIndex, true)); assertEquals("chai", a.step!!.picture)
        // A learner who starts says so at once.
        val own = start.copy(hostRole = "learner", say = listOf("chai")); assertEquals(own, PairProtocol.decodeFrame(PairProtocol.encodeFrame(own))); assertEquals("chai", toName(PairedSession.start(own, "nurturer").together).step!!.picture)
    }
}
