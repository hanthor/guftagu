package app.guftagu

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

private class LoopbackMemoryLibrary : PrivateLibrary {
    private val _stories = mutableStateListOf<PrivateStory>()
    private val _peers = mutableStateListOf<PeerInfo>()
    private var _profile by mutableStateOf(NurturerProfile(alias = "Ammi", script = "hi"))
    var ephemeralCleared = 0

    override val clips: List<Clip> get() = _stories.map { it.toClip() }
    override val stories: List<PrivateStory> get() = _stories
    override val peers: List<PeerInfo> get() = _peers
    override val profile: NurturerProfile get() = _profile

    override fun saveProfile(profile: NurturerProfile) { _profile = profile }
    override fun savePeer(peer: PeerInfo) { _peers.removeAll { it.id == peer.id }; _peers += peer }
    override fun removePeer(peerId: String) { _peers.removeAll { it.id == peerId } }
    override fun saveStory(story: PrivateStory): PrivateStory {
        _stories.removeAll { it.id == story.id }
        _stories += story
        return story
    }
    override fun markSent(id: String) {
        val i = _stories.indexOfFirst { it.id == id }
        if (i >= 0) _stories[i] = _stories[i].copy(sent = true)
    }
    override fun delete(id: String) { _stories.removeAll { it.id == id } }
    override fun story(id: String): PrivateStory? = _stories.find { it.id == id }
    override fun outbox(): List<PrivateStory> = _stories.filter { it.source == StorySource.NURTURER && !it.sent }
    override fun clearEphemeral() { ephemeralCleared++ }
}

private class LoopbackPeerTransport(private val targetLib: LoopbackMemoryLibrary) : PeerTransport {
    var peer: LoopbackPeerTransport? = null
    private var frameListener: ((PairProtocol.ControlFrame) -> Unit)? = null
    private var panelListener: ((PanelClip) -> Unit)? = null

    override val available = true
    override var state by mutableStateOf(PeerConnectionState.CONNECTED)
    override var pathKind by mutableStateOf(PeerPathKind.DIRECT_WIFI)
    override var connectedPeer by mutableStateOf<PeerInfo?>(PeerInfo("peer", "Partner", "learner", "hi"))
    override var localTicket by mutableStateOf<String?>(null)
    override var activeNonce by mutableStateOf<String?>(null)
    override var statusNote by mutableStateOf<String?>(null)

    override fun startListening(role: String, alias: String, script: String, onStoryReceived: (PrivateStory) -> Unit) {}
    override fun connectWithUri(uri: String, localRole: String, localAlias: String, localScript: String, onStoryReceived: (PrivateStory) -> Unit) {}
    override fun reconnect(peer: PeerInfo, localRole: String, localAlias: String, localScript: String, onStoryReceived: (PrivateStory) -> Unit) {}
    override fun sendStory(story: PrivateStory, onResult: (Boolean, String?) -> Unit) = onResult(true, null)

    override fun setLiveListener(onFrame: ((PairProtocol.ControlFrame) -> Unit)?, onPanelAudio: ((PanelClip) -> Unit)?) {
        frameListener = onFrame
        panelListener = onPanelAudio
    }

    override fun sendControl(frame: PairProtocol.ControlFrame, onResult: (Boolean, String?) -> Unit) {
        val decoded = PairProtocol.decodeFrame(PairProtocol.encodeFrame(frame))!!
        peer?.frameListener?.invoke(decoded)
        onResult(true, null)
    }

    override fun sendPanelRecording(meta: PairProtocol.ControlFrame.PanelRecording, audioFilePath: String, onResult: (Boolean, String?) -> Unit) {
        val remote = peer ?: return onResult(false, "no peer")
        val id = if (meta.saveToLibrary) meta.storyId.ifBlank { PrivateStory.newId(100L, "abc123") } else "${PRIVATE_PREFIX}ephem_112233"
        val clip = PanelClip(
            id = id,
            stepId = meta.stepId,
            panelPath = meta.panelPath,
            title = meta.title,
            speaker = meta.speaker,
            audioPath = audioFilePath,
            audioExt = meta.audioExt,
            seconds = meta.seconds,
            script = meta.script,
            savedToLibrary = meta.saveToLibrary,
        )
        if (meta.saveToLibrary) {
            remote.targetLib.saveStory(
                PrivateStory(
                    id = id,
                    title = meta.title,
                    speaker = meta.speaker,
                    source = StorySource.NURTURER,
                    audioFile = audioFilePath,
                    audioExt = meta.audioExt,
                    seconds = meta.seconds,
                    createdAt = 100L,
                    script = meta.script,
                    segments = emptyList(),
                    sent = true,
                )
            )
        }
        remote.panelListener?.invoke(clip)
        onResult(true, null)
    }

    override fun stop() { state = PeerConnectionState.IDLE }
}

private class FakeLiveRecorder : StoryAudioRecorder {
    override val available = true
    override var recording by mutableStateOf(false)
    override var elapsedSeconds by mutableFloatStateOf(0f)
    override fun start(onError: (String) -> Unit): Boolean {
        recording = true
        elapsedSeconds = 3f
        return true
    }
    override fun stop(onDone: (Result<AudioImport>) -> Unit) {
        recording = false
        onDone(Result.success(AudioImport("/tmp/panel.m4a", "m4a", "panel.m4a", 1024L, 3f)))
    }
    override fun cancel() { recording = false }
}

class PairedTogetherScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val assets = app.resolve("assets/languages/ur")
    private val content = Content { assets.resolve(it).readText() }
    private val words = Words(assets.resolve("urdu.txt").readText(), assets.resolve("hindi.txt").readText())
    private val fonts = Fonts(androidx.compose.ui.text.font.FontFamily.Default, androidx.compose.ui.text.font.FontFamily.Default)
    private val dictionary = lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }
    private val packs = Packs(File("build/no-packs-paired").toOkioPath()) { throw okio.IOException("offline") }

    private fun makeEnv(
        lib: LoopbackMemoryLibrary,
        transport: LoopbackPeerTransport,
        store: Store = Store(null, { 100L }) { }.apply { update { it.copy(welcomed = true, level = 2, phase = 2) } },
        speaker: Speaking = Mute,
    ): Env {
        val phone = object : Phone {
            override val canPair = true
            @Composable override fun saver(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit = { {} }
            @Composable override fun opener(done: (String?) -> Unit): () -> Unit = { {} }
            @Composable override fun packer(picked: (install: () -> Unit) -> Unit): () -> Unit = { {} }
            @Composable override fun StayAwake(on: Boolean) {}
            override fun share(text: String) = true
            override fun copy(text: String) {}
            override fun lookUp(word: String) = null
            override fun installVoice() {}
            override fun remind() {}
        }
        return Env(
            content = content,
            store = store,
            speaker = speaker,
            listener = Deaf,
            voiceNote = NoTape,
            clips = NoClips,
            downloads = NoDownloads,
            packs = packs,
            post = NoPost,
            phone = phone,
            dictionary = dictionary,
            withMic = { it() },
            back = {},
            privateLibrary = lib,
            peerTransport = transport,
            storyRecorder = FakeLiveRecorder(),
        ).also { it.attachLiveTransport() }
    }

    @Test fun syncsPointSessionSplitRolesTapMirrorAndAdvance() {
        val nurturerLib = LoopbackMemoryLibrary()
        val learnerLib = LoopbackMemoryLibrary()
        val nurturerNet = LoopbackPeerTransport(nurturerLib)
        val learnerNet = LoopbackPeerTransport(learnerLib)
        nurturerNet.peer = learnerNet
        learnerNet.peer = nurturerNet

        val nurturerEnv = makeEnv(nurturerLib, nurturerNet)
        val learnerEnv = makeEnv(learnerLib, learnerNet)
        var showRole by mutableStateOf("nurturer")

        ui.setContent {
            CompositionLocalProvider(LocalTongue provides Tongue(words, false, false, true)) {
                GuftaguTheme(fonts, false) {
                    if (showRole == "nurturer") PairedTogetherScreen(nurturerEnv, "nurturer") {}
                    else PairedTogetherScreen(learnerEnv, "learner") {}
                }
            }
        }
        ui.waitForIdle()

        // Nurturer starts a Point, do and name session (Some words)
        ui.onNodeWithText("कुछ शब्द आते हैं").performScrollTo().performClick()
        ui.onNodeWithText("दो फ़ोन सत्र शुरू करें").performClick()
        ui.waitForIdle()

        val nStep = nurturerEnv.liveSession!!.step!!
        val lStep = learnerEnv.liveSession!!.step!!
        assertEquals(nStep.id, lStep.id)
        assertEquals(nStep.among, lStep.among)
        assertEquals(Doing.POINT, lStep.part)

        // Nurturer initially sees waiting for tap
        ui.onNodeWithText("उनके तस्वीर छूने का इंतज़ार है…").assertIsDisplayed()

        // Switch view to Learner phone: helper prompt MUST NOT appear
        showRole = "learner"
        ui.waitForIdle()
        // Past today and the small talk.
        ui.onNodeWithText("Next").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("Next").performClick()
        ui.waitForIdle()
        ui.onNodeWithText(lStep.helper.hi).assertDoesNotExist()
        ui.onNodeWithText(lStep.learner.en).assertIsDisplayed()

        // Learner taps the right picture
        val rightIdx = lStep.among.indexOf(lStep.picture)
        ui.onNodeWithContentDescription("Picture ${rightIdx + 1}").performScrollTo().performClick()
        ui.waitForIdle()
        assertEquals(lStep.picture, nurturerEnv.liveSession!!.learnerTap)
        assertEquals(true, nurturerEnv.liveSession!!.learnerTapCorrect)

        // Nurturer sees right-picture feedback and advances both phones in lockstep
        showRole = "nurturer"
        ui.waitForIdle()
        ui.onNodeWithText("सही तस्वीर").assertIsDisplayed()
        ui.onNodeWithText("हाँ, आ गया").performClick()
        ui.waitForIdle()
        assertEquals(1, nurturerEnv.liveSession!!.stepIndex)
        assertEquals(1, learnerEnv.liveSession!!.stepIndex)
        assertEquals(nurturerEnv.liveSession!!.step?.id, learnerEnv.liveSession!!.step?.id)
    }

    @Test fun beamsStripPanelNarrationEphemerallyAndSavesToLibrary() {
        val nurturerLib = LoopbackMemoryLibrary()
        val learnerLib = LoopbackMemoryLibrary()
        val nurturerNet = LoopbackPeerTransport(nurturerLib)
        val learnerNet = LoopbackPeerTransport(learnerLib)
        nurturerNet.peer = learnerNet
        learnerNet.peer = nurturerNet

        val nurturerEnv = makeEnv(nurturerLib, nurturerNet)
        val learnerEnv = makeEnv(learnerLib, learnerNet)
        var showRole by mutableStateOf("nurturer")

        ui.setContent {
            CompositionLocalProvider(LocalTongue provides Tongue(words, false, false, true)) {
                GuftaguTheme(fonts, false) {
                    if (showRole == "nurturer") PairedTogetherScreen(nurturerEnv, "nurturer") {}
                    else PairedTogetherScreen(learnerEnv, "learner") {}
                }
            }
        }
        ui.waitForIdle()

        // Start an Everyday situations strip session
        ui.onNodeWithText("रोज़मर्रा के हालात").performScrollTo().performClick()
        ui.onNodeWithText("दो फ़ोन सत्र शुरू करें").performClick()
        ui.waitForIdle()

        // Beam ephemeral clip ("Play now only")
        ui.onNodeWithText("सिर्फ़ अभी सुनने के लिए").performScrollTo().performClick()
        ui.onNode(hasText("इस तस्वीर पर बोलकर भेजें") and hasClickAction()).performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("रिकॉर्डिंग रोकें").performScrollTo().performClick()
        ui.waitForIdle()

        val stepId = nurturerEnv.liveSession!!.step!!.id
        assertNotNull(learnerEnv.liveSession!!.panelAudio[stepId])
        assertTrue(learnerLib.stories.isEmpty())

        // Learner sees beamed clip and promotes it to Personal recordings with 1 tap
        showRole = "learner"
        ui.waitForIdle()
        // Past today and the small talk.
        ui.onNodeWithText("Next").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("Next").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("Narration from your guide").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Save to Personal recordings").performScrollTo().performClick()
        ui.waitForIdle()
        assertEquals(1, learnerLib.stories.size)
        assertTrue(learnerEnv.liveSession!!.panelAudio[stepId]!!.savedToLibrary)

        // Advance to panel 2 and beam directly with saveToLibrary = true
        showRole = "nurturer"
        ui.waitForIdle()
        ui.onNodeWithText("आगे").performClick()
        ui.waitForIdle()
        val step2Id = nurturerEnv.liveSession!!.step!!.id
        assertEquals(step2Id, learnerEnv.liveSession!!.step!!.id)

        ui.onNodeWithText("निजी रिकॉर्डिंग में सहेजें").performScrollTo().performClick()
        ui.onNode(hasText("इस तस्वीर पर बोलकर भेजें") and hasClickAction()).performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("रिकॉर्डिंग रोकें").performScrollTo().performClick()
        ui.waitForIdle()
        assertEquals(2, learnerLib.stories.size)
        assertTrue(learnerEnv.liveSession!!.panelAudio[step2Id]!!.savedToLibrary)
    }

    @Test fun sessionEndPropagatesAndClearsEphemeral() {
        val nurturerLib = LoopbackMemoryLibrary()
        val learnerLib = LoopbackMemoryLibrary()
        val nurturerNet = LoopbackPeerTransport(nurturerLib)
        val learnerNet = LoopbackPeerTransport(learnerLib)
        nurturerNet.peer = learnerNet
        learnerNet.peer = nurturerNet

        val nurturerEnv = makeEnv(nurturerLib, nurturerNet)
        val learnerEnv = makeEnv(learnerLib, learnerNet)
        val start = PairProtocol.ControlFrame.SessionStart("sess_end", "nurturer", "strip", tale = "guest")
        nurturerEnv.startPairedSession(start, "nurturer")
        nurturerNet.sendControl(start)
        assertNotNull(learnerEnv.liveSession)

        nurturerEnv.endPairedSession(sendEnd = true)
        assertNull(nurturerEnv.liveSession)
        assertEquals(1, nurturerLib.ephemeralCleared)
        assertTrue(learnerEnv.liveSession!!.ended)
    }

    @Test fun overVideoCallIlliterateNurturerAutoSpeaksAndBeamsNarration() {
        val spoken = mutableListOf<Line>()
        val spy = object : Speaking {
            override val voice = Voice.HINDI; override val playing = -1; override val at = null
            override val silent = false; override val available = true; override val audible = true
            override fun connect() {}
            override fun choose() {}
            override fun say(line: Line, slow: Boolean, after: Boolean) { spoken += line }
            override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) { spoken += lines }
            override fun teach(line: Line, then: (() -> Unit)?) { spoken += line; then?.invoke() }
            override fun stop() {}
        }
        val nurturerLib = LoopbackMemoryLibrary().apply { saveProfile(NurturerProfile(alias = "दादी", script = "hi", audioFirst = true)) }
        val learnerLib = LoopbackMemoryLibrary()
        val nurturerNet = LoopbackPeerTransport(nurturerLib).apply { pathKind = PeerPathKind.ENCRYPTED_RELAY }
        val learnerNet = LoopbackPeerTransport(learnerLib).apply { pathKind = PeerPathKind.ENCRYPTED_RELAY }
        nurturerNet.peer = learnerNet
        learnerNet.peer = nurturerNet

        val nurturerEnv = makeEnv(nurturerLib, nurturerNet, speaker = spy)
        val learnerEnv = makeEnv(learnerLib, learnerNet)
        var showRole by mutableStateOf("nurturer")

        ui.setContent {
            CompositionLocalProvider(LocalTongue provides Tongue(words, false, false, true)) {
                GuftaguTheme(fonts, false) {
                    if (showRole == "nurturer") PairedTogetherScreen(nurturerEnv, "nurturer") {}
                    else PairedTogetherScreen(learnerEnv, "learner") {}
                }
            }
        }
        ui.waitForIdle()

        // Relay badge visible in Hindi
        ui.onNodeWithText("सुरक्षित पीयर-टू-पीयर जुड़ाव").assertIsDisplayed()
        ui.onNodeWithText("कुछ शब्द आते हैं").performScrollTo().performClick()
        ui.onNodeWithText("दो फ़ोन सत्र शुरू करें").performClick()
        ui.waitForIdle()

        // Step 0 prompt auto-spoken without tapping
        val step0 = nurturerEnv.liveSession!!.step!!
        assertTrue(spoken.contains(step0.helper), "expected auto-TTS of step 0 prompt, got $spoken")

        // Learner taps the right picture -> nurturer sees सही तस्वीर
        showRole = "learner"
        ui.waitForIdle()
        // Past today and the small talk.
        ui.onNodeWithText("Next").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("Next").performClick()
        ui.waitForIdle()
        val rightIdx = step0.among.indexOf(step0.picture) + 1
        ui.onNodeWithContentDescription("Picture $rightIdx").performScrollTo().performClick()
        ui.waitForIdle()

        showRole = "nurturer"
        ui.waitForIdle()
        ui.onNodeWithText("सही तस्वीर").performScrollTo().assertIsDisplayed()

        // Advance -> step 1 prompt auto-spoken automatically
        spoken.clear()
        ui.onNodeWithText("हाँ, आ गया").performClick()
        ui.waitForIdle()
        val step1 = nurturerEnv.liveSession!!.step!!
        assertTrue(spoken.contains(step1.helper), "expected auto-TTS of step 1 prompt, got $spoken")

        // Start a strip session and verify narration clip beams to learner
        nurturerEnv.endPairedSession(sendEnd = true)
        ui.waitForIdle()
        ui.onNodeWithText("रोज़मर्रा के हालात").performScrollTo().performClick()
        ui.onNodeWithText("दो फ़ोन सत्र शुरू करें").performClick()
        ui.waitForIdle()
        ui.onNode(hasText("इस तस्वीर पर बोलकर भेजें") and hasClickAction()).performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("रिकॉर्डिंग रोकें").performScrollTo().performClick()
        ui.waitForIdle()
        assertEquals(1, learnerLib.stories.size)
    }
}
