package app.guftagu

import kotlin.test.*

class PairedSessionTest {
    @Test fun reconstructsIdenticalQueueAndGridsOnBothPhones() {
        val chosen = PairedSession.defaultChosen(seed = 77)
        val pointStart = PairProtocol.ControlFrame.SessionStart(
            sessionId = "s_point",
            hostRole = "nurturer",
            mode = "point",
            chosen = chosen,
            seed = 77,
            none = false,
            listenOnly = false,
        )
        val nurturerPoint = PairedSession.start(pointStart, "nurturer")
        val learnerPoint = PairedSession.start(pointStart, "learner")
        assertEquals(nurturerPoint.step?.id, learnerPoint.step?.id)
        assertEquals(nurturerPoint.step?.among, learnerPoint.step?.among)

        // Strip and story modes
        val stripStart = PairProtocol.ControlFrame.SessionStart("s_strip", "nurturer", "strip", tale = "chai_stall", listenOnly = true)
        assertEquals(
            PairedSession.start(stripStart, "nurturer").step?.pages,
            PairedSession.start(stripStart, "learner").step?.pages,
        )
        assertEquals(4, PairedSession.start(stripStart, "learner").together.left)

        val storyStart = PairProtocol.ControlFrame.SessionStart("s_story", "nurturer", "story", tale = "croc")
        assertEquals(
            PairedSession.start(storyStart, "nurturer").step?.id,
            PairedSession.start(storyStart, "learner").step?.id,
        )

        // Invalid remote tale/chosen fall back safely without throwing
        val badPoint = PairProtocol.ControlFrame.SessionStart("s_bad", "nurturer", "point", chosen = listOf("bogus"), seed = 13)
        assertNotNull(PairedSession.start(badPoint, "learner").step)
        val badStrip = PairProtocol.ControlFrame.SessionStart("s_bad2", "nurturer", "strip", tale = "../evil")
        assertEquals(Together.STRIPS.first().id, PairedSession.start(badStrip, "learner").tale)
        val badStory = PairProtocol.ControlFrame.SessionStart("s_bad3", "nurturer", "story", tale = "nonexistent")
        assertEquals(Together.TALES.first().first, PairedSession.start(badStory, "learner").tale)
    }

    @Test fun syncsLearnerTapValidationAdvanceRepeatAndEnd() {
        val start = PairProtocol.ControlFrame.SessionStart("s1", "nurturer", "point", seed = 5)
        var nurturer = PairedSession.start(start, "nurturer")
        var learner = PairedSession.start(start, "learner")
        val first = nurturer.step!!
        assertEquals(Doing.POINT, first.part)
        val wrongPic = first.among.first { it != first.picture }

        // Ignore invalid picture IDs, wrong session IDs, and wrong stepIndex
        nurturer = PairedSession.apply(nurturer, PairProtocol.ControlFrame.LearnerTap("s1", 0, "not_in_grid"))
        assertNull(nurturer.learnerTap)
        nurturer = PairedSession.apply(nurturer, PairProtocol.ControlFrame.LearnerTap("other", 0, wrongPic))
        assertNull(nurturer.learnerTap)
        nurturer = PairedSession.apply(nurturer, PairProtocol.ControlFrame.LearnerTap("s1", 9, wrongPic))
        assertNull(nurturer.learnerTap)

        // Valid wrong tap mirrors to nurturer
        val tapWrong = PairProtocol.ControlFrame.LearnerTap("s1", 0, wrongPic)
        nurturer = PairedSession.apply(nurturer, tapWrong)
        learner = PairedSession.apply(learner, tapWrong)
        assertEquals(wrongPic, nurturer.learnerTap)
        assertEquals(false, nurturer.learnerTapCorrect)

        // Valid right tap updates feedback
        val tapRight = PairProtocol.ControlFrame.LearnerTap("s1", 0, first.picture!!)
        nurturer = PairedSession.apply(nurturer, tapRight)
        assertEquals(true, nurturer.learnerTapCorrect)

        // StepAdvance with known=false queues repeat at end and resets learnerTap
        val advFalse = PairProtocol.ControlFrame.StepAdvance("s1", 0, false)
        nurturer = PairedSession.apply(nurturer, advFalse)
        learner = PairedSession.apply(learner, advFalse)
        assertNull(nurturer.learnerTap)
        assertEquals(nurturer.step?.id, learner.step?.id)
        assertEquals(1, nurturer.stepIndex)
        assertEquals(listOf(first.word), nurturer.together.notYet)

        // Duplicate stale StepAdvance is ignored (idempotent)
        val afterDup = PairedSession.apply(nurturer, advFalse)
        assertEquals(nurturer, afterDup)

        // SessionEnd closes state and blocks subsequent advances
        val end = PairProtocol.ControlFrame.SessionEnd("s1", "done")
        nurturer = PairedSession.apply(nurturer, end)
        assertTrue(nurturer.ended)
        assertEquals(nurturer, PairedSession.apply(nurturer, PairProtocol.ControlFrame.StepAdvance("s1", 1, true)))
    }

    @Test fun panelClipEnforcesPrivatePrefixAndPrivacyGuards() {
        val clip = PanelClip(
            id = "ephem_abc123",
            stepId = "see:strip:guest:0",
            panelPath = "strips/guest-01.jpg",
            title = "Guest arriving",
            speaker = "Nani",
            audioPath = "/tmp/p.m4a",
            seconds = 5.2f,
            script = "hi",
        )
        val asClip = clip.toClip()
        assertTrue(asClip.private)
        assertTrue(isPrivateClipId(asClip.id))
        assertEquals("nurturer", asClip.source)
        assertEquals("/tmp/p.m4a", asClip.file)

        val store = Store(null, { 10L }) {}
        val votes = Votes(null) {}
        votes.yes()
        votes.add(store, asClip.id)
        assertEquals(0, votes.left)
        assertFalse(Quality.ask(store, asClip.id, setOf(asClip.id)))

        val promoted = clip.toPrivateStory(1000L, "ff00aa")
        assertTrue(isPrivateClipId(promoted.id))
        assertEquals(StorySource.NURTURER, promoted.source)
        assertTrue(promoted.sent)

        val start = PairProtocol.ControlFrame.SessionStart("s2", "nurturer", "strip", tale = "guest")
        var state = PairedSession.start(start, "learner")
        state = PairedSession.withPanelAudio(state, clip)
        assertEquals(clip, state.panelAudio[clip.stepId])
        state = PairedSession.markPanelSaved(state, clip.stepId, promoted.id)
        assertTrue(state.panelAudio[clip.stepId]!!.savedToLibrary)
        assertEquals(promoted.id, state.panelAudio[clip.stepId]!!.id)
    }
}
