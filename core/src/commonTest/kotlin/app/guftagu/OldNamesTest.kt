package app.guftagu

import kotlin.test.*

/** A guide who gave no name was once called a helper or a nurturer, and that was saved. */
class OldNamesTest {
    private fun story(title: String, speaker: String) = PrivateStory.decode(PrivateStory.encode(PrivateStory("private_1_abc", title, speaker, StorySource.NURTURER, "a.m4a", seconds = 5f, segments = emptyList())))

    @Test fun whatWasSavedIsShownInTodaysWords() {
        assertEquals("रहनुमा", NurturerProfile.decode(NurturerProfile.encode(NurturerProfile("मददगार", "hi", true))).alias)
        assertEquals("رہنما", PeerInfo.decodeList(PeerInfo.encodeList(listOf(PeerInfo("p", "مددگار", "nurturer", "ur")))).single().alias)
        story("Nurturer", "Nurturer").let { assertEquals("Guide" to "Guide", it.title to it.speaker) }
        assertEquals("Your guide", story("The kite", "Your helper").speaker)
    }

    @Test fun aNameOrTitleSomebodyChoseStays() {
        assertEquals("Ammi", NurturerProfile.decode(NurturerProfile.encode(NurturerProfile("Ammi"))).alias)
        story("मददगार", "Ammi").let { assertEquals("मददगार" to "Ammi", it.title to it.speaker) }
    }

    @Test fun anOlderPhonesNameIsShownInTodaysWords() {
        val hello = PairProtocol.ControlFrame.Hello(role = "nurturer", alias = "मददगार", script = "hi", nonce = "n")
        assertEquals("रहनुमा", (PairProtocol.decodeFrame(PairProtocol.encodeFrame(hello)) as PairProtocol.ControlFrame.Hello).alias)
    }
}
