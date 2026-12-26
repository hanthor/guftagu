package app.guftagu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class Wave6BTest {
    @Test fun privateStoryRoundTripsClarifications() {
        val clar = WordClarification(
            id = "wsw_123_abc",
            word = "चाबी",
            startMs = 1200L,
            endMs = 4500L,
            audioFile = "/tmp/clar.m4a",
            audioExt = "m4a",
            seconds = 6.5f,
            sha256 = "deadbeef",
        )
        val story = PrivateStory(
            id = "private_123_def",
            title = "सुबह की चाय",
            speaker = "Nurturer",
            source = StorySource.NURTURER,
            audioFile = "/tmp/story.m4a",
            audioExt = "m4a",
            seconds = 32f,
            createdAt = 123L,
            script = "hi",
            segments = listOf(StoryDraftSegment(0f, 5f, "", "घर की चाबी कहाँ है", "")),
            clarifications = listOf(clar),
        )
        val decoded = PrivateStory.decode(PrivateStory.encode(story))
        assertEquals(listOf(clar), decoded.clarifications)
    }

    @Test fun privateStoryDecodeIsBackwardsCompatibleWithoutClarifications() {
        val legacyJson = """
            {"id":"private_99_old","title":"Legacy","speaker":"A","source":"IMPORT","audioFile":"/tmp/a.m4a","audioExt":"m4a","seconds":10.0,"createdAt":99,"script":"ur","segments":[],"linkedWords":[],"sent":true,"sha256":""}
        """.trimIndent()
        val decoded = PrivateStory.decode(legacyJson)
        assertTrue(decoded.clarifications.isEmpty())
        assertEquals("Legacy", decoded.title)
    }

    @Test fun clarificationClipFrameRoundTrips() {
        val frame = PairProtocol.ControlFrame.ClarificationClip(
            storyId = "private_123_def",
            clarificationId = "wsw_456_ghi",
            word = "چابی",
            startMs = 800L,
            endMs = 3100L,
            audioExt = "m4a",
            bytes = 4096L,
            sha256 = "0123456789abcdef",
            seconds = 7.2f,
        )
        val encoded = PairProtocol.encodeFrame(frame)
        val decoded = PairProtocol.decodeFrame(encoded)
        val out = assertIs<PairProtocol.ControlFrame.ClarificationClip>(decoded)
        assertEquals(frame, out)
    }
}
