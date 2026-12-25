package app.guftagu

import kotlin.test.*

class PairProtocolTest {
    @Test fun formatsAndParsesPairUriIncludingUnicodeAlias() {
        val uri = PairProtocol.PairUri(
            ticket = "endpoint_ticket_abc123+xyz=",
            alias = "सारा / Sara",
            role = "nurturer",
            script = "hi",
            nonce = "n0nc3_99",
        )
        val encoded = PairProtocol.formatPairUri(uri)
        assertTrue(encoded.startsWith("guftagu://pair/v1?"))
        assertEquals(uri, PairProtocol.parsePairUri(encoded))

        // Malformed URIs rejected
        assertNull(PairProtocol.parsePairUri("https://example.com"))
        assertNull(PairProtocol.parsePairUri("guftagu://pair/v1?t=abc&r=admin&s=hi&c=123"))
        assertNull(PairProtocol.parsePairUri("guftagu://pair/v1?t=abc&r=learner&s=hi"))
        assertNull(PairProtocol.parsePairUri("guftagu://pair/v1?t=abc&r=learner&s=de&c=123"))
    }

    @Test fun authorizesOnlyAllowlistOrMatchingActiveNonce() {
        assertTrue(PairProtocol.authorizeHandshake("peerA", "", "nonce1", setOf("peerA")))
        assertTrue(PairProtocol.authorizeHandshake("peerB", "nonce1", "nonce1", emptySet()))
        assertFalse(PairProtocol.authorizeHandshake("peerB", "wrong", "nonce1", emptySet()))
        assertFalse(PairProtocol.authorizeHandshake("peerB", "nonce1", null, emptySet()))
        assertFalse(PairProtocol.authorizeHandshake("", "nonce1", "nonce1", setOf("")))
    }

    @Test fun roundTripsFramesAndLengthPrefixAndPrivateStory() {
        val frames = listOf(
            PairProtocol.ControlFrame.Hello(role = "nurturer", alias = "Ammi", script = "ur", nonce = "tok", phase = 2, spectrum = 3),
            PairProtocol.ControlFrame.HelloAck(accepted = true, role = "learner", alias = "Ali", script = "hi"),
            PairProtocol.ControlFrame.StoryOffer("private_1_ab", "Chai story", "Ammi", "m4a", 12345L, "deadbeef", 42.5f, "ur", 100L),
            PairProtocol.ControlFrame.StoryAccept("private_1_ab", true),
            PairProtocol.ControlFrame.StoryAck("private_1_ab", true),
            PairProtocol.ControlFrame.ErrorFrame("bad nonce"),
            PairProtocol.ControlFrame.SessionStart(
                sessionId = "sess_01",
                hostRole = "nurturer",
                mode = "point",
                tale = "",
                chosen = listOf("chai", "home", "rain", "food", "letter", "stand", "sit", "hand", "eyes"),
                seed = 42,
                none = false,
                listenOnly = true,
            ),
            PairProtocol.ControlFrame.StepAdvance("sess_01", 0, true),
            PairProtocol.ControlFrame.LearnerTap("sess_01", 0, "chai"),
            PairProtocol.ControlFrame.PanelRecording(
                sessionId = "sess_01",
                stepId = "see:strip:guest:0",
                panelPath = "strips/guest-01.jpg",
                title = "Welcoming a guest",
                speaker = "Ammi",
                audioExt = "m4a",
                bytes = 4096L,
                sha256 = "abcd1234",
                seconds = 6.5f,
                script = "ur",
                saveToLibrary = true,
                storyId = "private_1_ab",
            ),
            PairProtocol.ControlFrame.SessionEnd("sess_01", "done"),
        )
        frames.forEach { f ->
            assertEquals(f, PairProtocol.decodeFrame(PairProtocol.encodeFrame(f)))
        }

        val payload = "hello".encodeToByteArray()
        val packed = PairProtocol.packLengthPrefixed(payload)
        assertEquals(9, packed.size)
        assertEquals(5, PairProtocol.unpackLength(packed.copyOfRange(0, 4)))

        val story = PrivateStory(
            id = PrivateStory.newId(1000L, "abcdef12"),
            title = "Morning walk",
            speaker = "Ammi",
            source = StorySource.NURTURER,
            audioFile = "/tmp/a.m4a",
            seconds = 18.5f,
            createdAt = 1000L,
            script = "hi",
            segments = listOf(StoryDraftSegment(0f, 3.5f, "یہ چائے ہے", "यह चाय है", "yeh chaay hai", "0:")),
            linkedWords = listOf(LinkedWord("चाय", "چائے", "चाय", "chaay", "چائے|चाय", "tea", 10, true)),
            sent = false,
            sha256 = "abc123",
        )
        val decoded = PrivateStory.decode(PrivateStory.encode(story))
        assertEquals(story, decoded)
        val clip = decoded.toClip()
        assertTrue(clip.private)
        assertEquals("nurturer", clip.source)
        assertTrue(isPrivateClipId(clip.id))
        assertEquals("/tmp/a.m4a", clip.file)
    }
}
