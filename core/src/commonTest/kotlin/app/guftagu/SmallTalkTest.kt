package app.guftagu

import kotlin.test.*

class SmallTalkTest {
    private var today = 100L
    private fun store(from: String? = null, persist: (String) -> Unit = {}) = Store(from, { today }, persist)

    @Test fun everyQuestionIsWholeAndUnlikeTheOthers() {
        val all = SmallTalk.QUESTIONS.values
        assertTrue(all.size >= 60, "${all.size}")
        for (l in all) { assertTrue(l.ur.endsWith("؟") && l.hi.endsWith("?") && l.ro.endsWith("?") && l.en.endsWith("?"), l.en); assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi), l.en) }
        for (part in listOf<(Line) -> String>({ it.ur }, { it.hi }, { it.ro }, { it.en })) assertEquals(all.size, all.map(part).distinct().size)
    }

    @Test fun noQuestionComesTwice() {
        var saved = ""; var s = store { saved = it }; val seen = mutableListOf<String>()
        repeat(SmallTalk.QUESTIONS.size + 3) {
            val id = SmallTalk.next(s); assertEquals(id, SmallTalk.next(s), "only shown, not used yet"); seen += id
            assertNotNull(SmallTalk.question(id)); assertNotNull(SmallTalk.helper(id, false)); SmallTalk.use(id, s)
            s = store(saved) { saved = it }
        }
        assertEquals(seen.size, seen.distinct().size); assertEquals(SmallTalk.QUESTIONS.keys.toList(), seen.take(SmallTalk.QUESTIONS.size))
        assertNull(SmallTalk.question("nothing")); assertNull(SmallTalk.helper("nothing", false))
        val phone = store(); phone.merge(saved); assertTrue(SmallTalk.next(phone) !in seen, "nor on another phone, from a backup")
    }

    @Test fun anAnswerIsAskedAboutLater() {
        val n = SmallNotes(); n.keep(Learned("tea", 100, "coffee, no milk")); n.keep(Learned("fruit", 101, "mango"))
        assertNull(SmallTalk.due(n.all, 100), "not on the same day"); assertEquals("tea", SmallTalk.due(n.all, 101)?.ask); assertEquals("tea", SmallTalk.due(n.all, 105)?.ask, "the one that waited longest")
        n.recalled("tea", 105); assertEquals("fruit", SmallTalk.due(n.all, 105)?.ask); n.recalled("fruit", 105); assertNull(SmallTalk.due(n.all, 111)); assertEquals("tea", SmallTalk.due(n.all, 112)?.ask)
        n.recalled("fruit", 112); n.recalled("fruit", 142); n.recalled("tea", 112); n.recalled("tea", 142); assertNull(SmallTalk.due(n.all, 9999), "then it's left alone"); assertEquals(2, n.all.size)
        assertTrue("जवाब क्या मिला था" in SmallTalk.helper("tea", true)!!.hi)
    }

    @Test fun aNoteIsWordsOrADrawing() {
        var saved = ""; val n = SmallNotes { saved = it }
        n.keep(Learned("tea", 100, "  ")); assertTrue(n.all.isEmpty()); assertEquals("", saved)
        n.keep(Learned("tea", 100, drawing = listOf(SketchStroke(points = listOf(SketchPoint(.1f, .2f), SketchPoint(.3f, .4f)))))); n.keep(Learned("fruit", 100, "آم \"mango\"", asked = 1, last = 101))
        assertEquals(n.all, SmallNotes(saved).all); assertEquals("tea", SmallTalk.due(n.all, 101)?.ask, "a drawing is enough")
        n.forget("tea"); assertEquals(listOf("fruit"), SmallNotes(saved).all.map { it.ask }); assertTrue(SmallNotes("not json").all.isEmpty())
    }

    /** X-14: what somebody said about themselves is in no backup, vote or report. */
    @Test fun whatTheySaidStaysOutOfBackups() {
        val s = store(); val n = SmallNotes(); SmallTalk.use("tea", s); n.keep(Learned("tea", 100, "only green tea"))
        assertFalse("green tea" in s.export()); assertFalse("green tea" in s.report()); assertNull(FeedbackNote.targetForRoute(SmallTalk.PAGE))
        val sent = PairProtocol.ControlFrame.SmallAsk("s", "tea", true); assertEquals(sent, PairProtocol.decodeFrame(PairProtocol.encodeFrame(sent)))
    }

    @Test fun theHelpersPhoneFollowsAlongBeforeTheFirstStep() {
        val start = PairedSession.start(PairProtocol.ControlFrame.SessionStart("s", "learner", "point"), "nurturer")
        fun ask(id: String, session: String = "s") = PairProtocol.ControlFrame.SmallAsk(session, id)
        val open = PairedSession.apply(start, ask("tea")); assertEquals("tea", open.small?.ask); assertNull(PairedSession.apply(start, ask("tea", "other")).small); assertNull(PairedSession.apply(start, ask("from a later version")).small)
        assertNull(PairedSession.apply(open, ask("")).small)
        val on = PairedSession.apply(open, PairProtocol.ControlFrame.StepAdvance("s", 0, true)); assertNull(on.small); assertNull(PairedSession.apply(on, ask("tea")).small, "only to open with")
    }
}
