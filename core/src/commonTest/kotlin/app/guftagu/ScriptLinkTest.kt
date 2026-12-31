package app.guftagu

import kotlin.test.*

class ScriptLinkTest {
    private val sampleDict = Dictionary(
        listOf(
            "چائے\tचाय\tchaay\tn f#tea~~\t\t",
            "بازار\tबाज़ार\tbaazaar\tn m#market~~\t\t",
            "گھر\tघर\tghar\tn m#house#home~~\t\t",
            "اچھا\tअच्छा\tachchha\tadj#good~~\t\t",
        ).joinToString("\n")
    )

    @Test fun convertsDevanagariAndUrduBothWays() {
        val ur = ScriptLink.hiToUr("यह चाय बहुत अच्छी है।", sampleDict)
        assertTrue("چائے" in ur, "got: $ur")
        assertTrue("یہ" in ur, "got: $ur")
        assertTrue("۔" in ur, "got: $ur")

        val hi = ScriptLink.urToHi("یہ بازار بہت اچھا ہے۔", sampleDict)
        assertTrue("बाज़ार" in hi, "got: $hi")
        assertTrue("यह" in hi, "got: $hi")
        assertTrue("।" in hi, "got: $hi")

        // Splits merged Hindi pronoun+postposition
        assertEquals("اس کو", ScriptLink.hiToUr("उसको", sampleDict))
    }

    @Test fun buildsSegmentWithPackedWordTimingsAndLinksDictionary() {
        val seg = ScriptLink.buildSegment(
            start = 1.0f,
            end = 3.2f,
            text = "यह चाय बाज़ार",
            inputScript = "hi",
            wordStarts = listOf(0.0f, 0.36f, 0.84f),
            dict = sampleDict,
        )
        assertTrue(seg.ur.contains("چائے"))
        assertTrue(seg.ro.isNotBlank())
        assertEquals(3, Times.read(seg.beats).size)

        val common = mapOf("یہ" to 0, "چائے" to 1, "بازار" to 50)
        val linked = ScriptLink.analyze(listOf(seg), sampleDict, common, knownThreshold = 10)
        val chai = linked.first { it.ur == "چائے" }
        val bazaar = linked.first { it.ur == "بازار" }
        assertEquals("tea", chai.gloss)
        assertNotNull(chai.headId)
        assertFalse(chai.isNew)
        assertEquals("market", bazaar.gloss)
        assertTrue(bazaar.isNew)
        assertEquals(bazaar.ur, linked.first().ur, "new words should sort first")
    }

    @Test fun completesAStoryThatCameInOneScript() {
        fun story(vararg s: StoryDraftSegment) = PrivateStory("private_1_ab", "चाय", "नानी", StorySource.NURTURER, "", seconds = 5f, segments = s.toList())
        val common = mapOf("یہ" to 0, "چائے" to 1, "بازار" to 50)
        fun done(s: PrivateStory) = ScriptLink.complete(s, sampleDict, common, 10)

        val hi = done(story(StoryDraftSegment(0f, 5f, "", "यह चाय बाज़ार", "")))
        assertEquals("यह चाय बाज़ार", hi.segments.single().hi)
        assertTrue("چائے" in hi.segments.single().ur); assertTrue(hi.segments.single().ro.isNotBlank()); assertEquals(5f, hi.segments.single().end)
        assertEquals("بازار", hi.linkedWords.first().ur)
        assertTrue("चाय" in done(story(StoryDraftSegment(0f, 5f, "چائے", "", ""))).segments.single().hi)

        // Nothing written, a title that a phone sent for a short recording, or a story that a phone completed already.
        for (s in listOf(story(StoryDraftSegment(0f, 5f, "", "", "")), story(StoryDraftSegment(0f, 5f, "", "", "Chai")), hi)) assertEquals(s, done(s))
    }
}
