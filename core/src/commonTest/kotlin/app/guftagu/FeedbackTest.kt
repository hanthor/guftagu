package app.guftagu

import kotlin.test.*

class FeedbackTest {
    @Test fun mapsPublicRoutesAndBlocksPrivateOnes() {
        assertEquals(FeedbackTarget("app", "today"), FeedbackNote.targetForRoute("", 0))
        assertEquals(FeedbackTarget("app", "progress"), FeedbackNote.targetForRoute("", 3))
        assertEquals(FeedbackTarget("clip", "dar"), FeedbackNote.targetForRoute("clip:dar"))
        assertEquals(FeedbackTarget("book", "croc"), FeedbackNote.targetForRoute("book:croc"))
        assertEquals(FeedbackTarget("story", "barish"), FeedbackNote.targetForRoute("story:barish"))
        assertEquals(FeedbackTarget("talk", "chai"), FeedbackNote.targetForRoute("talk:chai"))
        assertEquals(FeedbackTarget("deck", "survival"), FeedbackNote.targetForRoute("deck:survival"))
        assertEquals(FeedbackTarget("deck", "home"), FeedbackNote.targetForRoute("phrases:home"))
        assertEquals(FeedbackTarget("lesson", "deva:1"), FeedbackNote.targetForRoute("deva:1"))
        assertEquals(FeedbackTarget("make", "chai"), FeedbackNote.targetForRoute("chai"))
        assertEquals(FeedbackTarget("together", "point"), FeedbackNote.targetForRoute("together"))
        assertEquals(FeedbackTarget("phrase", "review"), FeedbackNote.targetForRoute("review"))

        // Private recordings & nurturer/user-content routes return null
        assertNull(FeedbackNote.targetForRoute("clip:private_1234_abcd"))
        for (r in listOf("nurturer", "pair:learner", "paired:nurturer", "studio:import", "tell", "told:1", "life:home", "ask:x:0", "asking", "meeting", "met:1", "week", "week:home", "change:1", "behind", "behind:xa", "askfriend", "askfriend:1", "passon", "passon:tale:1", "lifelists", "lifelists:private_1@20", "lifelist:1", "weeks", "weeks:doctor", "weeks-say:w1", "friend", "friend:private_1", "friend:private_1:here", "steps", "steps:private_1", "stepsay:steps-first-private_1", "stepreply:private_1", "groups", "groups:sport", "group:1", "remember", "photos:own-1", "remembered:own-1", "writing", "writing:new", "written:1", "written:1:read", "news", "news", "noticing", "noticing:1", "explained:1", "video:abc@0", "videos", "scene:1")) {
            assertNull(FeedbackNote.targetForRoute(r), "should block $r")
        }
    }

    @Test fun sanitizesNotesTagsAndRejectsPrivateOrEmpty() {
        assertNull(FeedbackNote.sanitize("clip", "private_123", listOf("audio"), ""))
        assertNull(FeedbackNote.sanitize("clip", "dar", emptyList(), "   "))
        assertNull(FeedbackNote.sanitize("clip", "dar", emptyList(), "a".repeat(FeedbackNote.MAX_NOTE + 1)))
        assertNull(FeedbackNote.sanitize("bogus", "dar", listOf("audio"), ""))

        val clean = FeedbackNote.sanitize(
            kind = "BOOK",
            target = "croc\n",
            tags = listOf("wrong_word", "wrong_word", "bogus", "audio", "idea", "like", "too_hard"),
            note = "  Small typo  ",
            phase = 2,
            spectrum = 1,
            app = "hi",
            surface = "android",
        )!!
        assertEquals("book", clean.kind)
        assertEquals("croc", clean.target)
        assertEquals(listOf("wrong_word", "audio", "idea", "like"), clean.tags)
        assertEquals("Small typo", clean.note)
    }

    @Test fun queuesPersistsAndDeletesFeedbackWithoutEnablingVotes() {
        var saved: String? = null
        val votes = Votes(null) { saved = it }
        assertTrue(votes.addFeedback(FeedbackNote("book", "croc", listOf("like"), "Helpful", 2, 1, "en", "android")))
        assertFalse(votes.on)
        assertEquals(1, votes.notesLeft)
        assertNotNull(saved)

        // Survives reload without turning on votes
        val reloaded = Votes(saved) { saved = it }
        assertFalse(reloaded.on)
        assertEquals(1, reloaded.notesLeft)
        val errand = reloaded.next(1000L)!!
        assertEquals("feedback", errand.path)
        assertTrue(errand.body!!.contains("\"kind\":\"book\"") && errand.body!!.contains("\"note\":\"Helpful\""))
        assertTrue(reloaded.sent)

        reloaded.answered(errand, 200, """{"saved":true}""", 1000L)
        assertEquals(0, reloaded.notesLeft)
        assertNull(reloaded.next(2000L))

        reloaded.forget()
        assertEquals("delete", reloaded.next(2000L)?.path)
    }
}
