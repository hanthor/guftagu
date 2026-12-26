package app.guftagu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Wave7ATest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun lifePromptsAssetHasTwelvePromptsAcrossAllModes() {
        assertEquals(12, content.lifePrompts.size)
        val modes = content.lifePrompts.map { it.mode }.toSet()
        assertEquals(setOf(SketchMode.LIVE, SketchMode.FRAMES, SketchMode.MAP), modes)
        content.lifePrompts.forEach { p ->
            assertTrue(p.id.isNotBlank())
            assertTrue(p.line.ur.isNotBlank() && p.line.hi.isNotBlank() && p.line.ro.isNotBlank())
            assertTrue(p.cues.size >= 3, "expected at least 3 cues for ${p.id}")
        }
    }

    @Test fun sketchDataRoundTripsClampsAndFiltersByTime() {
        val raw = SketchData(
            mode = SketchMode.LIVE,
            promptId = "festival",
            frameCount = 9,
            strokes = listOf(
                SketchStroke(color = 5, frame = 0, atMs = 1000L, points = listOf(SketchPoint(-0.2f, 0.5f), SketchPoint(1.4f, 0.2567f))),
                SketchStroke(color = 1, frame = 0, atMs = 4000L, points = listOf(SketchPoint(0.2f, 0.2f), SketchPoint(0.8f, 0.8f))),
            ),
            pins = listOf(
                SketchPin("a", "घर", 0.2f, 0.3f, atMs = 1500L),
                SketchPin("b", "बाज़ार", 0.8f, 0.7f, atMs = 3500L),
            ),
        )
        val decoded = SketchData.decode(SketchData.encode(raw))
        assertNotNull(decoded)
        assertEquals(6, decoded.frameCount)
        assertEquals(2, decoded.strokes[0].color)
        assertEquals(0f, decoded.strokes[0].points[0].x)
        assertEquals(1f, decoded.strokes[0].points[1].x)
        assertEquals(0.257f, decoded.strokes[0].points[1].y)

        assertEquals(1, decoded.visibleStrokesAt(2000L).size)
        assertEquals(2, decoded.visibleStrokesAt(5000L).size)
        assertEquals(2, decoded.visibleStrokesAt(-1L).size)
        assertNull(decoded.activePinAt(500L))
        assertEquals("a", decoded.activePinAt(2000L)?.id)
        assertEquals("b", decoded.activePinAt(4000L)?.id)
    }

    @Test fun privateStoryAndSketchBundleRoundTrip() {
        val sk = SketchData(
            mode = SketchMode.FRAMES,
            promptId = "bicycle",
            frameCount = 4,
            strokes = listOf(SketchStroke(0, 2, 1200L, listOf(SketchPoint(0.1f, 0.2f), SketchPoint(0.9f, 0.8f)))),
        )
        val story = PrivateStory(
            id = "private_7a_1",
            title = "साइकिल",
            speaker = "Nurturer",
            source = StorySource.NURTURER,
            audioFile = "/tmp/s.m4a",
            audioExt = "m4a",
            seconds = 20f,
            segments = emptyList(),
            sketch = sk,
        )
        val decoded = PrivateStory.decode(PrivateStory.encode(story))
        assertEquals(sk, decoded.sketch)

        val legacy = PrivateStory.decode(
            """{"id":"private_7a_old","title":"Old","speaker":"A","source":"IMPORT","audioFile":"/tmp/a.m4a","audioExt":"m4a","seconds":5.0,"createdAt":1,"script":"hi","segments":[],"linkedWords":[],"sent":true,"sha256":""}"""
        )
        assertNull(legacy.sketch)

        val frame = PairProtocol.ControlFrame.SketchBundle(story.id, SketchData.encode(sk))
        val out = assertIs<PairProtocol.ControlFrame.SketchBundle>(PairProtocol.decodeFrame(PairProtocol.encodeFrame(frame)))
        assertEquals(frame, out)
    }
}
