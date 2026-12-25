package app.guftagu

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

private class RecapMemoryLibrary : PrivateLibrary {
    private val _stories = mutableStateListOf<PrivateStory>()
    private val _peers = mutableStateListOf<PeerInfo>()
    private var _profile by mutableStateOf(NurturerProfile(alias = "Dadi", script = "hi"))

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
    override fun markSent(id: String) {}
    override fun delete(id: String) { _stories.removeAll { it.id == id } }
    override fun story(id: String): PrivateStory? = _stories.find { it.id == id }
    override fun outbox(): List<PrivateStory> = emptyList()
}

private class RecapRecorder : StoryAudioRecorder {
    override val available = true
    override var recording by mutableStateOf(false)
    override var elapsedSeconds by mutableFloatStateOf(0f)
    override fun start(onError: (String) -> Unit): Boolean {
        recording = true
        elapsedSeconds = 5f
        return true
    }
    override fun stop(onDone: (Result<AudioImport>) -> Unit) {
        recording = false
        onDone(Result.success(AudioImport("/tmp/recap.m4a", "m4a", "recap.m4a", 2048L, 5f)))
    }
    override fun cancel() { recording = false }
}

private class RecapTransport(private val targetLib: RecapMemoryLibrary) : PeerTransport {
    var peer: RecapTransport? = null
    private var frameListener: ((PairProtocol.ControlFrame) -> Unit)? = null
    private var panelListener: ((PanelClip) -> Unit)? = null
    val sentMetas = mutableListOf<PairProtocol.ControlFrame.PanelRecording>()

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
        sentMetas += meta
        val remote = peer ?: return onResult(false, "no peer")
        val clip = PanelClip(
            id = meta.storyId,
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
                    id = meta.storyId,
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
                ),
            )
        }
        remote.panelListener?.invoke(clip)
        onResult(true, null)
    }

    override fun stop() { state = PeerConnectionState.IDLE }
}

/** UI tests for M1.1 non-chai Make routines, M1.2 solo StripScreen, and M1.4 recap recording (1-phone and 2-phone). */
class StripAndRecapScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val assets = app.resolve("assets/languages/ur")
    private val content = Content { assets.resolve(it).readText() }
    private val words = Words(assets.resolve("urdu.txt").readText(), assets.resolve("hindi.txt").readText())
    private val fonts = Fonts(FontFamily.Default, FontFamily.Default)
    private val dictionary = lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }
    private val packs = Packs(File("build/no-packs-m1").toOkioPath()) { throw okio.IOException("offline") }

    private fun makeEnv(
        store: Store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 2) } },
        lib: PrivateLibrary = NoPrivateLibrary,
        transport: PeerTransport = NoPeerTransport,
        recorder: StoryAudioRecorder = NoStoryAudioRecorder,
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
        return Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, phone, dictionary, { it() }, {}, lib, transport, NoStoryTranscriber, recorder)
    }

    private fun show(env: Env, body: @Composable () -> Unit) = ui.setContent {
        val tongue = Tongue(words, env.settings.urduOnly, env.settings.appInHi, env.settings.hindiFirst)
        CompositionLocalProvider(LocalTongue provides tongue) {
            GuftaguTheme(fonts, dark = false) { Surface(color = MaterialTheme.colorScheme.background, content = body) }
        }
    }

    private fun tap(text: String) {
        val node = ui.onAllNodes((hasText(text, substring = true) or hasContentDescription(text)) and hasClickAction() and isEnabled()).onFirst()
        runCatching { node.performScrollTo() }
        node.performClick()
        ui.waitForIdle()
    }

    @Test fun soloStripCompletesAllThreeStages() {
        val env = makeEnv()
        val guest = content.strips.first { it.id == "guest" }
        show(env) { StripScreen(env, guest) }

        repeat(3) { tap("Next picture") }
        tap("Put them in order")
        repeat(4) { i ->
            ui.onAllNodes(hasContentDescription("Picture ", substring = true) and hasClickAction()).onFirst().performScrollTo().performClick()
            ui.waitForIdle()
            tap(if (i < 3) "Next" else "Now see the story")
        }
        ui.onNodeWithText("You matched ", substring = true).performScrollTo().assertIsDisplayed()
        tap("Finish")
        assertEquals(100L, env.store.finished["strip:guest"])
    }

    @Test fun nimbuMakeScreenShowsListenOnlyHintAndFinishes() {
        val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 2, listenOnly = true) } }
        val env = makeEnv(store)
        val nimbu = content.make("nimbu")
        var part by mutableStateOf<String?>(null)
        show(env) {
            if (part == null) MakeScreen(env, nimbu) { part = it.substringAfterLast(':') }
            else MakePart(env, nimbu, part!!)
        }
        ui.onNodeWithText("Listening-only is on: start with Do it as you're told.").assertIsDisplayed()
        tap("Do it as you're told")
        repeat(nimbu.steps.size) { tap("What's next?") }
        ui.onNodeWithText("All done.").assertIsDisplayed()
        assertEquals(100L, store.finished["make:nimbu:do"])
    }

    @Test fun togetherCompletionSavesSessionRecapLocally() {
        val lib = RecapMemoryLibrary()
        val recorder = RecapRecorder()
        val env = makeEnv(lib = lib, recorder = recorder)
        show(env) { TogetherScreen(env) {} }
        tap("Start")
        var steps = 0
        while (ui.onAllNodesWithText("Well done, both of you.").fetchSemanticsNodes().isEmpty()) {
            assertTrue(steps++ < 30)
            val next = if (ui.onAllNodes(hasText("आगे") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) "आगे" else "हाँ, आ गया"
            tap(next)
        }
        tap("Record session recap")
        tap("Stop recording")
        assertEquals(1, lib.stories.size)
        assertTrue(lib.stories.single().id.startsWith("private_recap_"))
        ui.onNodeWithText("Open in Personal recordings").performScrollTo().assertIsDisplayed()
    }

    @Test fun pairedCompletionBeamsRecapZeroLatinFromNurturerToLearner() {
        val nurturerLib = RecapMemoryLibrary()
        val learnerLib = RecapMemoryLibrary()
        val nurturerTransport = RecapTransport(nurturerLib)
        val learnerTransport = RecapTransport(learnerLib)
        nurturerTransport.peer = learnerTransport
        learnerTransport.peer = nurturerTransport
        val nurturerEnv = makeEnv(lib = nurturerLib, transport = nurturerTransport, recorder = RecapRecorder())
        val learnerEnv = makeEnv(lib = learnerLib, transport = learnerTransport)
        nurturerEnv.attachLiveTransport()
        learnerEnv.attachLiveTransport()

        val startFrame = PairProtocol.ControlFrame.SessionStart(
            sessionId = "sess_recap_1",
            hostRole = "nurturer",
            mode = "strip",
            tale = "guest",
            chosen = emptyList(),
            seed = 7,
            none = false,
            listenOnly = true,
        )
        nurturerEnv.startPairedSession(startFrame, "nurturer")
        learnerEnv.startPairedSession(startFrame, "learner")
        // Advance both sides cleanly to completion (step == null).
        val total = nurturerEnv.liveSession!!.together.left
        repeat(total) { i ->
            val adv = PairProtocol.ControlFrame.StepAdvance(startFrame.sessionId, i, true)
            nurturerEnv.liveSession = PairedSession.apply(nurturerEnv.liveSession!!, adv)
            learnerEnv.liveSession = PairedSession.apply(learnerEnv.liveSession!!, adv)
        }
        assertNull(nurturerEnv.liveSession!!.step)
        assertNull(learnerEnv.liveSession!!.step)

        var role by mutableStateOf("nurturer")
        show(nurturerEnv) {
            if (role == "nurturer") PairedTogetherScreen(nurturerEnv, "nurturer") {}
            else PairedTogetherScreen(learnerEnv, "learner") {}
        }

        // Verify zero Latin on Nurturer completion screen.
        ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .forEach { assertFalse(Regex("[A-Za-z]").containsMatchIn(it.text), "Nurturer recap shows Latin: ${it.text}") }

        tap("सारांश रिकॉर्ड करके भेजें")
        tap("रिकॉर्डिंग रोकें")
        assertEquals(1, nurturerTransport.sentMetas.size)
        assertEquals("recap", nurturerTransport.sentMetas.single().stepId)
        assertTrue(nurturerTransport.sentMetas.single().saveToLibrary)
        assertEquals(1, learnerLib.stories.size)
        assertTrue(learnerLib.stories.single().id.startsWith("private_recap_"))

        ui.runOnIdle { role = "learner" }
        ui.waitForIdle()
        ui.onNodeWithText("Session recap from your nurturer").assertIsDisplayed()
        ui.onNodeWithText("Saved to Personal recordings").assertIsDisplayed()
    }
}
