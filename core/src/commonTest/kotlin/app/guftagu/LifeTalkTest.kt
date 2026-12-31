package app.guftagu

import kotlin.test.*

class LifeTalkTest {
    private var day = 100L
    private fun store() = Store(null, { day }) {}
    private val all = { _: String -> true }

    @Test fun everyStepInOrder() {
        val s = store(); var t = s.beginLife("life"); val seen = mutableListOf(t.step)
        assertFalse(t.ready(all), "nothing recorded yet")
        t = t.recorded("private_1"); assertTrue(t.ready(all)); t = s.step(t); seen += t.step
        t = t.markUnclear(12f); t = s.step(t); seen += t.step
        assertEquals(1, t.leftUnclear); t = t.changeUnclear(t.unclear[0].copy(done = true)); assertEquals(0, t.leftUnclear); t = s.step(t); seen += t.step
        t = t.markMore(30f).markMore(note = "his village"); t = s.step(t); seen += t.step
        assertEquals(30f, t.picked!!.at); assertFalse(t.ready(all)); t = t.recorded("private_2"); assertTrue(t.ready(all)); assertEquals("private_1", t.story); t = s.step(t); seen += t.step
        assertEquals(listOf("private_1", "private_2"), t.recordings); t = s.step(t); seen += t.step
        assertFalse(t.ready(all)); t = s.step(t.copy(sum = " He moved to the city. ")); seen += t.step
        assertEquals(LifeStep.entries.toList(), seen); assertTrue(t.done); assertEquals(t, s.lives[t.id])
        assertEquals(Talk(1, 100, "life", "He moved to the city.", "his village"), s.talks[1], "what is still to be asked comes up next time")
        assertTrue("clip:private_1" in s.finished && "clip:private_2" in s.finished, "they are on the listening shelf")
    }

    @Test fun oneStoryOpensAnother() {
        val s = store(); var t = LifeTalk(1, 100, "life", LifeStep.TELL, "a", more = listOf(Moment(1, 5f, story = "b"), Moment(2, 9f, "the river")), sum = "x"); t = s.step(t); day = 107
        t = t.another(); assertEquals(LifeStep.FIND, t.step); t = s.step(t); assertEquals(2, t.pick, "not the one already asked about")
        t = s.step(t.recorded("c")); assertEquals(listOf("a", "b", "c"), t.recordings); t = s.step(s.step(t).copy(sum = "y"))
        assertEquals(listOf(Talk(1, 107, "life", "y")), s.talks.values.toList(), "one note for one story")
        assertEquals(LifeStep.AGAIN, s.step(t.another()).step, "nothing left to ask about")
    }

    @Test fun backKeepsEverything() {
        val t = LifeTalk(1, 100, "life", LifeStep.AGAIN, "a", more = listOf(Moment(1, 5f, story = "b")))
        assertEquals(t.copy(step = LifeStep.FIND), t.back()); assertEquals(LifeStep.RECORD, t.back().back().back().back().back().step)
    }

    @Test fun marks() {
        val t = LifeTalk(1, 100, "life", story = "a").markUnclear(20f).markUnclear(20.8f).markUnclear(5f).markUnclear(note = "a word")
        assertEquals(listOf(5f, 20f, Moment.NOWHERE), t.unclear.map { it.at }, "a double tap marks once"); assertEquals(3, t.unclear.map { it.n }.toSet().size)
        assertEquals(listOf("a word"), t.recorded("b").unclear.map { it.note }, "places in the old recording mean nothing in a new one"); assertEquals(t, t.recorded("a"))
        assertEquals(2, t.dropUnclear(t.unclear[0].n).unclear.size); assertEquals(0, t.markMore(1f).copy(pick = 1).dropMore(1).pick)
    }

    @Test fun aRecordingThatIsGone() {
        val t = LifeTalk(1, 100, "life", LifeStep.FIND, "a"); assertEquals(LifeStep.FIND, t.at(all)); assertEquals(LifeStep.RECORD, t.at { false }); assertFalse(t.ready { false })
        val out = t.copy(story = LifeTalk.ELSEWHERE); assertEquals(LifeStep.FIND, out.at { false }); assertTrue(out.recordings.isEmpty())
        assertEquals(LifeStep.DONE, t.copy(step = LifeStep.DONE).at { false }, "what was learned can still be read")
    }

    @Test fun keptAndMoved() {
        val s = store(); assertFalse("lives" in s.export()); assertEquals(s.beginLife("life"), s.beginLife("life"), "looking at it twice begins it once"); assertNotEquals(s.beginLife("life").id, s.beginLife("day").id)
        s.live(LifeTalk(1, 100, "life", LifeStep.MORE, "private_1", true, listOf(Moment(1, 2.5f, "\"کھیت\"", true)), listOf(Moment(1, story = "private_2"), Moment(2)), 2, "x", 3))
        val copy = Store(s.export(), { 100L }) {}; assertEquals(s.lives.toMap(), copy.lives.toMap())
        val other = store(); other.live(LifeTalk(1, 90, "food")); other.merge(s.export()); assertEquals("food", other.lives.getValue(1).ask); assertEquals(setOf(1, 2), other.lives.keys.toSet())
        copy.unlive(1); assertEquals(setOf(2), copy.lives.keys.toSet()); copy.restore(store().export()); assertTrue(copy.lives.isEmpty())
    }

    @Test fun aStepCountsAsAskingSomebody() {
        val s = store(); assertFalse(s.asked(100)); s.beginLife("life"); assertFalse(s.asked(100), "opening it isn't asking"); s.step(s.lives.getValue(1).recorded("a")); assertTrue(s.asked(100)); assertFalse(s.asked(99))
    }

    /** A line of the list goes through its steps by itself, and what is marked in its recording makes new lines tied to it. */
    @Test fun aListThatGrows() {
        val s = store(); s.live(LifeTalk(1, 100, "life", LifeStep.DONE, "a").markMore(5f).markMore(note = "the river"))
        fun lines() = AskMore.all(s.lives.values, all)
        fun first() = s.lives.getValue(1).more.first { it.n == 1 }
        assertEquals(listOf(AskStep.RECORDED, AskStep.RECORDED), lines().map { it.next }); assertFalse(s.asked(100))
        s.answer(1, 1, "b"); assertTrue(s.asked(100)); assertEquals(AskStep.CLEARED, lines()[0].next); assertEquals("1:1", lines()[0].key, "what was begun comes first")
        assertEquals(listOf(true, false, false, false, false), AskStep.entries.map { first().state(it, all) })
        s.askMore("b", 9f); s.askMore("b", 9.5f); val child = s.lives.getValue(1).more.single { it.from == "b" }; assertEquals(9f, child.at, "a double tap marks once")
        val l = AskMore.find("1:${child.n}", s.lives, all)!!; assertEquals("b", l.from); assertEquals(1, l.parent?.n); assertEquals("a", lines()[0].from); assertEquals(1, AskMore.origin("b", s.lives.values, all)?.moment?.n); assertNull(AskMore.origin("a", s.lives.values, all))
        s.askMore("a", 9f); assertEquals(4, s.lives.getValue(1).more.size, "the same moment of another recording is another place"); assertEquals(1, s.lives.size)
        for (f in AskStep.AFTER) { assertEquals(f, first().next(all)); s.follow(1, 1, f) }
        assertNull(first().next(all)); assertEquals("1:1", lines().last().key, "finished lines come last"); assertTrue("clip:b" in s.finished)
        assertNull(first().next { false }, "what was done stays done"); assertNull(AskMore.find("1:99", s.lives, all)); assertNull(AskMore.find("", s.lives, all))
    }

    @Test fun anAnswerRecordedAgain() {
        val t = LifeTalk(1, 100, "life", LifeStep.DONE, "a", more = listOf(Moment(1, 5f, story = "b", did = setOf(AskStep.CLEARED)), Moment(2, 3f, from = "b"), Moment(3, 4f, story = "c", from = "b"), Moment(4, note = "a well", from = "b")), unclear = listOf(Moment(1, 2f, from = "b"), Moment(2, 2f)))
        val again = t.answered(1, "d"); assertEquals(Moment(1, 5f, story = "d"), again.more[0]); assertEquals(listOf(Moment(3, story = "c", from = "d"), Moment(4, note = "a well", from = "d")), again.more.drop(1)); assertEquals(listOf(Moment(2, 2f)), again.unclear)
        assertEquals(t, t.answered(1, "b")); assertEquals(t, t.answered(9, "d")); assertEquals(1, t.leftUnclear, "the lines' own places wait on their own pages")
        assertEquals(listOf(Moment(2, 2f)), t.dropMore(1).unclear); assertEquals(3, t.dropMore(1).more.size, "the lines it opened stay")
        assertEquals(AskStep.RECORDED, t.more[0].next { false }, "a backup on another phone has no recordings")
        // Two kept outside the app don't share their marks.
        val out = t.answered(2, LifeTalk.ELSEWHERE).answered(4, LifeTalk.ELSEWHERE); assertEquals(2, listOf(2, 4).map { n -> out.more.first { it.n == n }.place }.toSet().size)
        assertEquals("c", t.recorded("z").more.first { it.n == 3 }.story)
    }

    @Test fun aRecordingWithNoQuestion() {
        val s = store(); s.askMore("p", 4f); s.askMore("p", 20f); val t = s.lives.values.single(); assertEquals("", t.ask); assertEquals(LifeStep.LISTEN, t.at(all)); assertEquals(2, t.more("").size); assertEquals("p", t.story)
    }

    @Test fun theListIsKept() {
        val s = store(); s.live(LifeTalk(1, 100, "life", LifeStep.AGAIN, "a", more = listOf(Moment(1, 5f, story = "b", did = setOf(AskStep.CLEARED, AskStep.WORDS)), Moment(2, 3f, story = "c", from = "b"))))
        assertEquals(s.lives.toMap(), Store(s.export(), { 100L }) {}.lives.toMap())
        val on = s.step(s.lives.getValue(1)); assertEquals(on, s.lives[1]); assertTrue(AskStep.HEARD in on.more[0].did); assertTrue(on.more[1].did.isEmpty(), "not cleared up yet, so there is more to hear")
        // From before the list had states.
        assertFalse("\"did\"" in store().also { it.live(LifeTalk(1, 100, "life", more = listOf(Moment(1, 5f)))) }.export())
    }

    @Test fun phrasesInBothScripts() {
        val words = Words(testFiles.getValue("urdu.txt")); (LifeStep.entries.map { it.title } + AskStep.entries.map { it.title }).forEach { st -> assertNotNull(words.find(st, false), st); assertNotNull(words.find(st, true), st) }
        val lines = Asking.HEARING + Asking.CLEARING + Asking.MENTIONED + Asking.UNDERSTOOD + Asking.MAY_I + Asking.SEND_ME; assertTrue(Asking.HEARING.size >= 5)
        for (l in lines) for (f in listOf(true, false)) l.forSpeaker(f).let { listOf(it.ur, it.hi, it.ro, it.en).forEach { x -> assertTrue(x.isNotBlank() && '{' !in x, x) }
            assertTrue(it.ur.none { c -> c in 'a'..'z' || c in '\u0900'..'\u097F' }, it.ur); assertTrue(it.hi.none { c -> c in 'a'..'z' || c in '\u0600'..'\u06FF' }, it.hi); assertTrue(it.ro.none { c -> c > '\u007F' }, it.ro) }
    }

    @Test fun neverSentAsFeedback() = listOf("lifetalk:1", AskMore.PAGE, "${AskMore.ONE}:1:1").forEach { assertNull(FeedbackNote.targetForRoute(it), it) }
}
