package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowTextToSpeech
import java.util.Locale

/** Multi-persona onboarding and nurturer flows across Hindi/Urdu spectrum, levels, and literacy. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class PersonaOnboardingTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp

    @Before fun setUp() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        app.fetch = { throw java.io.IOException("offline") }
        app.peerTransportOverride = null
    }

    @After fun tearDown() {
        app.peerTransportOverride = null
    }

    private fun tap(text: String) {
        val n = ui.onAllNodes((hasText(text, substring = true) or hasContentDescription(text)) and hasClickAction()).onFirst()
        runCatching { n.performScrollTo() }
        n.performClick()
        ui.waitForIdle()
    }

    private fun has(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun latin(text: String) = Regex("[A-Za-z]{2,}").containsMatchIn(text)

    private fun resetFreshWelcome() {
        ui.runOnUiThread {
            app.store.update { Settings(welcomed = false, teacher = false) }
            app.privateLibrary.saveProfile(NurturerProfile())
        }
        ui.activityRule.scenario.recreate()
        ui.waitForIdle()
    }

    private fun setupTts(): ShadowTextToSpeech {
        ShadowTextToSpeech.reset()
        ShadowTextToSpeech.addLanguageAvailability(Locale("hi", "IN"))
        ui.activityRule.scenario.recreate()
        val tts = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        tts.onInitListener.onInit(android.speech.tts.TextToSpeech.SUCCESS)
        ui.waitForIdle()
        return tts
    }

    private fun finishWelcomeToToday() {
        tap("Start")
        ui.waitUntil(5000) { app.store.settings.welcomed }
        ui.waitForIdle()
    }

    @Test fun beginnerPureHindiListeningOnly() {
        resetFreshWelcome()
        assertTrue(has("Where on the Hindi–Urdu spectrum?"))
        tap("Pure Hindi"); tap("Next")
        // Leaves scripts unread -> learning Devanagari only
        tap("Next")
        tap("Level 1: Here and now")
        ui.onNode(isToggleable()).performScrollTo().performClick(); ui.waitForIdle()
        tap("Next")
        tap("Next")
        if (has("No, don't share")) tap("No, don't share")
        finishWelcomeToToday()

        val s = app.store.settings
        assertEquals(0, s.effectiveSpectrum)
        assertEquals(1, s.effectivePhase)
        assertTrue(s.listenOnly)
        assertTrue(s.hindiFirst)
        assertTrue(s.showHi)
        assertFalse(s.showUr)
        assertTrue(s.effectiveLearnHi)
        assertFalse(s.effectiveLearnUr)
        assertTrue(has("Namaste!"))
        assertTrue(has("Level 1 of 6") && has("Here and now"))
        assertTrue(has("Listening-only"))
        assertTrue(has("Practise with someone"))

        val pani = app.dictionary.value.heads.first { it.line.hi == "पानी" }
        assertTrue(app.dictionary.value.twinsOf(pani, 0).first().stop <= 1)
    }

    @Test fun intermediateBalancedHindustani() {
        resetFreshWelcome()
        tap("Everyday Hindustani"); tap("Next")
        // Already reads Devanagari
        ui.onAllNodes(hasText("देवनागरी") and hasClickAction()).onFirst().run { runCatching { performScrollTo() }; performClick() }
        ui.waitForIdle()
        tap("Next")
        tap("Level 3: Shared stories & everyday talk")
        ui.onNode(isToggleable()).performScrollTo().performClick(); ui.waitForIdle()
        tap("Next")
        tap("Food"); tap("Family")
        tap("Next")
        finishWelcomeToToday()

        val s = app.store.settings
        assertEquals(2, s.effectiveSpectrum)
        assertEquals(3, s.effectivePhase)
        assertEquals(2, s.effectiveSpeakPhase)
        assertTrue(s.hindiFirst)
        assertTrue(s.readsHi)
        assertEquals(setOf("Food", "Family"), s.interests)
        assertTrue(has("Namaste!"))
        assertTrue(has("Level 3 of 6") && has("Shared stories & everyday talk"))
    }

    @Test fun expertPureUrduNoEnglish() {
        resetFreshWelcome()
        tap("Pure Urdu"); tap("Next")
        ui.onAllNodes(hasText("نستعلیق") and hasClickAction()).onFirst().run { runCatching { performScrollTo() }; performClick() }
        ui.waitForIdle()
        tap("Next")
        tap("Level 5: Native to native")
        tap("Next")
        tap("Next")
        // First switch on step 4 is UrduOnlySwitch ("No English"), which immediately switches button text to Urdu "شروع کیجیے".
        ui.onAllNodes(isToggleable()).onFirst().run { runCatching { performScrollTo() }; performClick() }
        ui.waitForIdle()
        tap("شروع کیجیے")
        ui.waitUntil(5000) { app.store.settings.welcomed }
        ui.waitForIdle()

        val s = app.store.settings
        assertEquals(4, s.effectiveSpectrum)
        assertEquals(5, s.effectivePhase)
        assertFalse(s.hindiFirst)
        assertEquals("ur", s.voice)
        assertTrue(s.urduOnly)
        assertTrue(has("آداب"))
        ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().forEach {
                assertFalse("unexpected Latin on No-English Today: ${it.text}", latin(it.text))
            }
        }
        val pani = app.dictionary.value.heads.first { it.line.hi == "पानी" }
        assertEquals("आब", app.dictionary.value.twinsOf(pani, 4).first().line.hi)
    }

    @Test fun inPersonNurturerHindiAndUrdu() {
        // Hindi-first learner -> Hindi default on TogetherScreen
        ui.runOnUiThread { app.store.update { Settings(level = 1, welcomed = true, teacher = false, spectrum = 0, showHi = true, showUr = false) } }
        ui.activityRule.scenario.recreate(); ui.waitForIdle()
        tap("Practise with someone")
        assertTrue(has("आपको पढ़ाना नहीं है"))
        tap("اردو")
        assertTrue(has("آپ کو پڑھانا نہیں ہے"))

        // Urdu-first learner -> go back to Today before changing settings & recreating
        ui.onNodeWithContentDescription("Back").performClick(); ui.waitForIdle()
        ui.runOnUiThread { app.store.update { Settings(level = 1, welcomed = true, teacher = false, spectrum = 4, showUr = true, showHi = false) } }
        ui.activityRule.scenario.recreate(); ui.waitForIdle()
        tap("Practise with someone")
        assertTrue(has("آپ کو پڑھانا نہیں ہے"))
    }

    @Test fun inPersonIlliterateNurturerByEar() {
        ui.runOnUiThread { app.store.update { Settings(level = 1, welcomed = true, teacher = false, spectrum = 1, showHi = true) } }
        val tts = setupTts()
        fun heard(part: String) = tts.spokenTextList.any { part in it }

        tap("Practise with someone")
        tap("By ear (no reading)")
        assertTrue("expected HELLO spoken: ${tts.spokenTextList}", heard("आपको पढ़ाना नहीं है"))

        tap("Start")
        assertTrue("expected auto-TTS on first step: ${tts.spokenTextList}", heard("तस्वीर पर उँगली रखिए") || heard("दो-तीन बार कहिए"))
        repeat(4) { tap("आगे") }
        assertTrue("expected auto-TTS on POINT step: ${tts.spokenTextList}", heard("इंतज़ार कीजिए"))

        var steps = 0
        while (!has("Well done, both of you.") && steps++ < 25) {
            tap(if (has("Answer with the words below")) "आगे" else "हाँ, आ गया")
        }
        assertTrue("expected THANKS spoken: ${tts.spokenTextList}", heard("धन्यवाद"))
    }

    @Test fun overVideoCallIlliterateNurturerOnboardingAndRelayPairing() {
        val relayTransport = object : PeerTransport {
            override val available = true
            override var state by mutableStateOf(PeerConnectionState.IDLE)
            override var pathKind by mutableStateOf(PeerPathKind.NONE)
            override var connectedPeer by mutableStateOf<PeerInfo?>(null)
            override var localTicket by mutableStateOf<String?>("relay_ticket_01")
            override var activeNonce by mutableStateOf<String?>("nonce_01")
            override var statusNote by mutableStateOf<String?>(null)
            override fun startListening(role: String, alias: String, script: String, onStoryReceived: (PrivateStory) -> Unit) {
                if (state == PeerConnectionState.IDLE) state = PeerConnectionState.LISTENING
            }
            override fun connectWithUri(uri: String, localRole: String, localAlias: String, localScript: String, onStoryReceived: (PrivateStory) -> Unit) {
                val parsed = PairProtocol.parsePairUri(uri) ?: return
                val peer = PeerInfo("peer_remote", parsed.alias, parsed.role, parsed.script, parsed.ticket, 1L)
                app.privateLibrary.savePeer(peer)
                connectedPeer = peer
                pathKind = PeerPathKind.ENCRYPTED_RELAY
                state = PeerConnectionState.CONNECTED
            }
            override fun reconnect(peer: PeerInfo, localRole: String, localAlias: String, localScript: String, onStoryReceived: (PrivateStory) -> Unit) {
                connectedPeer = peer
                pathKind = PeerPathKind.ENCRYPTED_RELAY
                state = PeerConnectionState.CONNECTED
            }
            override fun sendStory(story: PrivateStory, onResult: (Boolean, String?) -> Unit) = onResult(true, null)
            override fun stop() {
                state = PeerConnectionState.IDLE
                pathKind = PeerPathKind.NONE
                connectedPeer = null
            }
        }
        ui.runOnUiThread {
            app.store.update { Settings(welcomed = false, teacher = false) }
            app.privateLibrary.saveProfile(NurturerProfile())
            app.peerTransportOverride = relayTransport
        }
        val tts = setupTts()
        fun heard(part: String) = tts.spokenTextList.any { part in it }

        tap("I'm helping someone learn")
        assertTrue(has("आप कौन सी लिखाई पढ़ते हैं?"))
        tap("सुनकर (बिना पढ़े)")
        assertTrue("expected SETUP_INTRO spoken: ${tts.spokenTextList}", heard("पढ़ना नहीं चाहते"))

        // Continue WITHOUT typing an alias
        tap("आगे बढ़ें")
        assertTrue(app.privateLibrary.profile.audioFirst)
        assertEquals("मददगार", app.privateLibrary.profile.alias)

        // Pair via pasted remote video-call link
        tap("क्यूआर स्कैन करें")
        val remoteUri = PairProtocol.formatPairUri(PairProtocol.PairUri("remote_ticket_99", "Sam", "learner", "hi", "abc123"))
        ui.onNode(hasSetTextAction()).performTextInput(remoteUri)
        tap("Connect")
        assertTrue(has("Encrypted peer-to-peer"))

        // Navigate to 2-phone setup screen, then start the live session and verify auto-TTS speaks step prompt
        tap("Start 2-phone session")
        tap("दो फ़ोन सत्र शुरू करें")
        assertTrue("expected live auto-TTS prompt: ${tts.spokenTextList}", heard("दो-तीन बार कहिए") || heard("तस्वीर पर उँगली रखिए") || heard("इंतज़ार कीजिए"))
    }
}
