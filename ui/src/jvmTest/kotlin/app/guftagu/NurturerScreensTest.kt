package app.guftagu

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

private class FakePrivateLibrary : PrivateLibrary {
    private val _stories = mutableStateListOf<PrivateStory>()
    private val _peers = mutableStateListOf<PeerInfo>()
    private var _profile by mutableStateOf(NurturerProfile())

    override val clips: List<Clip> get() = _stories.map { it.toClip() }
    override val stories: List<PrivateStory> get() = _stories
    override val peers: List<PeerInfo> get() = _peers
    override val profile: NurturerProfile get() = _profile

    override fun saveProfile(profile: NurturerProfile) { _profile = profile }
    override fun savePeer(peer: PeerInfo) {
        _peers.removeAll { it.id == peer.id }
        _peers += peer
    }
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
}

private class FakePeerTransport(private val lib: FakePrivateLibrary) : PeerTransport {
    override val available = true
    override var state by mutableStateOf(PeerConnectionState.IDLE)
    override var pathKind by mutableStateOf(PeerPathKind.NONE)
    override var connectedPeer by mutableStateOf<PeerInfo?>(null)
    override var localTicket by mutableStateOf<String?>(null)
    override var activeNonce by mutableStateOf<String?>(null)
    override var statusNote by mutableStateOf<String?>(null)
    val sentStories = mutableListOf<PrivateStory>()
    var arrives: (PrivateStory) -> Unit = {}

    override fun startListening(role: String, alias: String, script: String, onStoryReceived: (PrivateStory) -> Unit) {
        arrives = onStoryReceived
        localTicket = "fake_ticket_01"
        activeNonce = "nonce_01"
        if (state == PeerConnectionState.IDLE) state = PeerConnectionState.LISTENING
    }

    override fun connectWithUri(uri: String, localRole: String, localAlias: String, localScript: String, onStoryReceived: (PrivateStory) -> Unit) {
        val parsed = PairProtocol.parsePairUri(uri) ?: run {
            state = PeerConnectionState.ERROR
            statusNote = "Bad URI"
            return
        }
        val peer = PeerInfo("peer_fake", parsed.alias, parsed.role, parsed.script, parsed.ticket, 1L)
        lib.savePeer(peer)
        connectedPeer = peer
        pathKind = PeerPathKind.DIRECT_WIFI
        state = PeerConnectionState.CONNECTED
    }

    override fun reconnect(peer: PeerInfo, localRole: String, localAlias: String, localScript: String, onStoryReceived: (PrivateStory) -> Unit) {
        connectedPeer = peer
        pathKind = PeerPathKind.DIRECT_WIFI
        state = PeerConnectionState.CONNECTED
    }

    override fun sendStory(story: PrivateStory, onResult: (Boolean, String?) -> Unit) {
        sentStories += story
        onResult(true, null)
    }

    override fun stop() {
        state = PeerConnectionState.IDLE
        pathKind = PeerPathKind.NONE
        connectedPeer = null
    }
}

private class FakeStoryTranscriber : StoryTranscriber {
    override val available = true
    private val models = mutableStateMapOf("hi" to AsrModelState(downloaded = true), "ur" to AsrModelState(downloaded = true))
    override fun state(lang: String): AsrModelState = models[lang] ?: AsrModelState(downloaded = true)
    override fun download(lang: String, onDone: (Boolean, String?) -> Unit) {
        models[lang] = AsrModelState(downloaded = true)
        onDone(true, null)
    }
    override fun transcribe(audioPath: String, lang: String, onDone: (Result<List<TranscribeSegment>>) -> Unit) {
        onDone(Result.success(listOf(TranscribeSegment(0f, 3.0f, "यह चाय बहुत अच्छी है", listOf(0f, 0.3f, 0.7f, 1.1f, 1.5f)))))
    }
}

private class FakeStoryRecorder : StoryAudioRecorder {
    override val available = true
    override var recording by mutableStateOf(false)
    override var elapsedSeconds by mutableFloatStateOf(0f)
    override fun start(onError: (String) -> Unit): Boolean {
        recording = true
        elapsedSeconds = 4.0f
        return true
    }
    override fun stop(onDone: (Result<AudioImport>) -> Unit) {
        recording = false
        onDone(Result.success(AudioImport("/tmp/fake.m4a", "m4a", "fake.m4a", 4096L, 4.0f)))
    }
    override fun cancel() { recording = false }
}

class NurturerScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val assets = app.resolve("assets/languages/ur")
    private val content = Content { assets.resolve(it).readText() }
    private val words = Words(assets.resolve("urdu.txt").readText(), assets.resolve("hindi.txt").readText())
    private val fonts = Fonts(androidx.compose.ui.text.font.FontFamily.Default, androidx.compose.ui.text.font.FontFamily.Default)
    private val dictionary = lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }
    private val packs = Packs(File("build/no-packs-nurturer").toOkioPath()) { throw okio.IOException("offline") }

    private fun mount(
        store: Store = Store(null, { 100L }) {},
        lib: FakePrivateLibrary = FakePrivateLibrary(),
        transport: FakePeerTransport = FakePeerTransport(lib),
        incoming: AudioImport? = null,
    ): Env {
        lateinit var env: Env
        val pending = mutableStateOf(incoming)
        val phone = object : Phone {
            override val canPair = true
            override val canImportAudio = true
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
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent {
            Practice(
                words = words,
                fonts = fonts,
                asked = null,
                arrived = {},
                nudges = null,
                incomingImport = pending.value,
                onConsumedImport = { pending.value = null },
            ) { back ->
                Env(
                    content = content,
                    store = store,
                    speaker = Mute,
                    listener = Deaf,
                    voiceNote = NoTape,
                    clips = NoClips,
                    downloads = NoDownloads,
                    packs = packs,
                    post = NoPost,
                    phone = phone,
                    dictionary = dictionary,
                    withMic = { it() },
                    back = back,
                    privateLibrary = lib,
                    peerTransport = transport,
                    transcriber = FakeStoryTranscriber(),
                    storyRecorder = FakeStoryRecorder(),
                ).also { env = it }
            }
        }
        ui.waitForIdle()
        return env
    }

    @Test fun welcomeEntersNurturerAndRecordsStory() {
        val lib = FakePrivateLibrary()
        val transport = FakePeerTransport(lib)
        mount(lib = lib, transport = transport)

        // Welcome page 0 offers Nurturer entry
        ui.onNodeWithText("I'm helping someone learn").performScrollTo().performClick()
        ui.waitForIdle()

        // First-time zero-English Nurturer setup
        ui.onNode(hasSetTextAction()).performTextInput("Ammi")
        ui.onNodeWithText("आगे बढ़ें").performClick()
        ui.waitForIdle()

        // Launch recorder from Nurturer Home
        ui.onNodeWithText("अपनी पसंद से रिकॉर्ड करें").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("Record story").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("Stop recording").performScrollTo().performClick()
        ui.waitForIdle()

        // Transcribe offline and save to outbox
        ui.onNodeWithText("Transcribe offline").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("Words in this story").assertExists()
        ui.onNodeWithText("Save to outbox").performClick()
        ui.waitForIdle()

        assertEquals(1, lib.outbox().size)
        assertTrue(isPrivateClipId(lib.outbox().first().id))
    }

    @Test fun pairScreenShowsQrAndConnectsViaManualLink() {
        val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true) } }
        val lib = FakePrivateLibrary()
        val transport = FakePeerTransport(lib)
        mount(store = store, lib = lib, transport = transport)

        ui.onNodeWithText("Practise").performClick()
        ui.onNodeWithText("Together").performScrollTo().performClick()
        // At this learner's level it sits behind "Other levels".
        ui.onNodeWithText("Other levels").performScrollTo().performClick()
        ui.onNodeWithText("Practise with someone").performScrollTo().performClick()
        ui.onNodeWithText("Pair with a guide").performScrollTo().performClick()
        ui.waitForIdle()

        ui.onNodeWithText("Copy pairing link").assertExists()
        ui.onNodeWithText("Scan QR").performClick()
        ui.waitForIdle()
        val link = PairProtocol.formatPairUri(PairProtocol.PairUri("remote_ticket_xyz", "Dadi", "nurturer", "ur", "n99"))
        ui.onNode(hasSetTextAction()).performTextInput(link)
        ui.onNodeWithText("Connect").performScrollTo().performClick()
        ui.waitForIdle()

        ui.onNodeWithText("Direct on Wi-Fi").assertExists()
        assertEquals(1, lib.peers.size)
        assertEquals("Dadi", lib.peers.first().alias)
    }

    @Test fun storyFromAComputerIsCompletedAndTheCodeReturnsWhenItLeaves() {
        val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true) } }
        val lib = FakePrivateLibrary()
        val transport = FakePeerTransport(lib)
        mount(store = store, lib = lib, transport = transport)
        ui.onNodeWithText("Practise").performClick()
        ui.onNodeWithText("Together").performScrollTo().performClick()
        // At this learner's level it sits behind "Other levels".
        ui.onNodeWithText("Other levels").performScrollTo().performClick()
        ui.onNodeWithText("Practise with someone").performScrollTo().performClick()
        ui.onNodeWithText("Pair with a guide").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("Send them the page").assertExists()

        // The web version sends only what was typed.
        transport.arrives(PrivateStory("private_1_ab", "Chai", "Nani", StorySource.NURTURER, "/tmp/a.ogg", "ogg", 4f, 1L, "hi", listOf(StoryDraftSegment(0f, 4f, "", "यह चाय बहुत अच्छी है", ""))))
        ui.waitForIdle()
        val kept = lib.stories.single()
        assertTrue("چائے" in kept.segments.single().ur)
        assertTrue(kept.linkedWords.isNotEmpty())

        // The computer's page is closed, and the phone waits to pair again.
        ui.runOnIdle { transport.connectWithUri(PairProtocol.formatPairUri(PairProtocol.PairUri("t", "Nani", "nurturer", "hi", "n")), "learner", "Learner", "hi") {} }
        ui.onNodeWithText("Disconnect").assertExists()
        ui.runOnIdle { transport.stop() }
        ui.waitForIdle()
        assertEquals(PeerConnectionState.LISTENING, transport.state)
        ui.onNodeWithText("Copy pairing link").assertExists()
    }

    @Test fun importedAudioSavesToPersonalLibraryAndIsolatesClipScreen() {
        val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true) } }
        val lib = FakePrivateLibrary()
        mount(
            store = store,
            lib = lib,
            incoming = AudioImport("/tmp/voice_note.ogg", "ogg", "voice_note.ogg", 2048L, 12.0f),
        )

        // Incoming import opened StoryStudioScreen directly
        ui.onNodeWithText("Import a recording").assertExists()
        ui.onNodeWithText("Transcribe offline").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("Save to Personal recordings").performClick()
        ui.waitForIdle()

        assertEquals(1, lib.clips.size)
        val saved = lib.clips.first()
        assertTrue(saved.private)
        assertEquals("import", saved.source)

        // Open from Library -> Real voices -> Personal recordings
        ui.onNodeWithText("Library").performClick()
        ui.onNodeWithText("Real voices").performClick()
        ui.onNodeWithText("Personal recordings").performScrollTo().assertExists()
        ui.onNodeWithText(saved.title).performScrollTo().performClick()
        ui.waitForIdle()

        // Stage 0 hides crowd fault reporting and shows private notice
        ui.onNodeWithText("Kept privately on this phone only.").assertExists()
        ui.onNodeWithText("Something's wrong with this one").assertDoesNotExist()
        ui.onNodeWithText("Delete recording").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onAllNodes(hasText("Delete recording") and hasClickAction()).onLast().performClick()
        ui.waitForIdle()

        assertTrue(lib.clips.isEmpty())
    }
}
