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
    override val canHold = true
    override var held by mutableStateOf(false)
    override fun hold(on: Boolean) { held = on; if (!on) elapsedSeconds += 5f }
    override fun start(onError: (String) -> Unit): Boolean {
        recording = true; held = false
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
                    newWord = NewWords.sent(meta.sessionId, meta.stepId, meta.panelPath),
                    retold = Retellings.sent(meta.sessionId, meta.stepId, meta.panelPath),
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
        store: Store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 2, phase = 2) } },
        lib: PrivateLibrary = NoPrivateLibrary,
        transport: PeerTransport = NoPeerTransport,
        recorder: StoryAudioRecorder = NoStoryAudioRecorder,
        clips: Playing = NoClips,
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
        return Env(content, store, Mute, Deaf, NoTape, clips, NoDownloads, packs, NoPost, phone, dictionary, { it() }, {}, lib, transport, NoStoryTranscriber, recorder)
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

    private fun byEar() {
        repeat(3) { tap("Next picture") }
        tap("Put them in order")
        repeat(4) { i ->
            ui.onAllNodes(hasContentDescription("Picture ", substring = true) and hasClickAction()).onFirst().performScrollTo().performClick()
            ui.waitForIdle()
            tap(if (i < 3) "Next" else "Now see the story")
        }
    }

    @Test fun soloStripGoesOnToSpeakingAndTelling() {
        val env = makeEnv()
        val guest = content.strips.first { it.id == "guest" }
        var round by mutableIntStateOf(0)
        show(env) { key(round) { StripScreen(env, guest) } }
        byEar()
        tap("What would they say?")
        assertEquals(100L, env.store.finished["strip:guest"], "the listening counts as soon as it is done")
        guest.spoken.forEachIndexed { i, _ ->
            ui.onNodeWithText("One way to say it").assertDoesNotExist()
            tap("Show me one way to say it")
            ui.onNodeWithText("One way to say it").assertExists()
            tap(if (i < guest.spoken.size - 1) "Next" else "Tell it as a story")
        }
        tap("Hear it told")
        ui.onNodeWithText("Finish").assertExists()
        // Another day it can start with the telling.
        round = 1; ui.waitForIdle()
        tap("Tell it as a story")
        ui.onNodeWithText("Hear it told").assertExists()
    }

    @Test fun listeningOnlyEndsWithTheStory() {
        val env = makeEnv(Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 2, phase = 2, listenOnly = true) } })
        show(env) { StripScreen(env, content.strips.first()) }
        byEar()
        ui.onNodeWithText("What would they say?").assertDoesNotExist()
        tap("Finish")
        assertEquals(100L, env.store.finished["strip:guest"])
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
        val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 2, phase = 2, listenOnly = true) } }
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
        tap("Start"); tap("Next"); tap("Next")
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
        ui.onNodeWithText("Session recap from your guide").assertIsDisplayed()
        ui.onNodeWithText("Saved to Personal recordings").assertIsDisplayed()
    }

    /** Goes through every word on [NewWordsScreen], always right, and gives the pages in the order they were asked. */
    private fun findAll(env: Env, set: String): List<Int> {
        val words = NewWords.of(env.privateLibrary.stories, set).map { it.newWord!! }; val pages = NewWords.pages(words.first().mark.page)
        val asked = mutableListOf<Int>()
        repeat(words.size) {
            // The right page isn't known from the screen, so each is tried by the clip that is playing.
            val n = (env.clips as Heard).last.substringAfterLast('_').toInt(); asked += n
            tap("Picture ${pages.indexOf(words.first { it.number == n }.mark.page) + 1}")
            ui.onNodeWithText("Yes, that's the one.").performScrollTo().assertIsDisplayed()
            tap("Next")
        }
        return asked
    }

    /** Remembers what was played last. */
    private class Heard : Playing by NoClips {
        var last = ""
        override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) { last = clip.id }
    }

    // With the mouse, as the taps are: a touch goes to wherever the mouse was last.
    @OptIn(ExperimentalTestApi::class)
    @Test fun newWordsAreNumberedRecordedAndFoundAgain() {
        val lib = RecapMemoryLibrary()
        val env = makeEnv(lib = lib, recorder = RecapRecorder(), clips = Heard())
        var set by mutableStateOf("")
        show(env) { if (set.isEmpty()) TogetherScreen(env) { set = it.substringAfter(':') } else NewWordsScreen(env, set) }
        tap("Some words"); tap("Make up a story from pictures"); tap("Start"); tap("Next"); tap("Next")
        // One on the picture and one that isn't in it, then one on the next page.
        ui.onNodeWithTag(Together.story(Together.nextTale(emptyMap())).pages[0]).performScrollTo().performMouseInput { click(center) }
        tap("Add a word you can't point at"); tap("आगे")
        tap("Add a word you can't point at"); tap("Add a word you can't point at"); tap("Take away new word 4")
        while (ui.onAllNodesWithText("Well done, both of you.").fetchSemanticsNodes().isEmpty()) tap("आगे")
        repeat(3) { i ->
            tap("रिकॉर्ड कीजिए")
            ui.onAllNodesWithText("Record session recap").assertCountEquals(0)
            tap("रिकॉर्डिंग रोकिए"); assertEquals(i + 1, lib.stories.size)
        }
        val pages = Together.story(Together.nextTale(emptyMap())).pages
        assertEquals(listOf(pages[0], pages[0], pages[1]), lib.stories.map { it.newWord!!.mark.page })
        assertTrue(lib.stories[0].newWord!!.mark.spotted); assertFalse(lib.stories[1].newWord!!.mark.spotted)
        tap("Hear them and find the picture")
        assertEquals(setOf(1, 2, 3), findAll(env, set).toSet())
        ui.onNodeWithText("You found 3 of 3 by ear").assertIsDisplayed()
        tap("Finish")
        assertTrue(lib.stories.all { NewWords.key(it.id) in env.store.finished })
        assertTrue(env.store.finished.keys.none { it.startsWith("clip:") }, "a few seconds don't count as a recording heard")
    }

    @Test fun newWordsGoFromTheHelpersPhoneToTheLearners() {
        val nurturerLib = RecapMemoryLibrary(); val learnerLib = RecapMemoryLibrary()
        val nurturerTransport = RecapTransport(nurturerLib); val learnerTransport = RecapTransport(learnerLib)
        nurturerTransport.peer = learnerTransport; learnerTransport.peer = nurturerTransport
        val nurturer = makeEnv(lib = nurturerLib, transport = nurturerTransport, recorder = RecapRecorder()); val learner = makeEnv(lib = learnerLib, transport = learnerTransport)
        nurturer.attachLiveTransport(); learner.attachLiveTransport()
        val start = PairProtocol.ControlFrame.SessionStart("sess_words_1", "nurturer", "strip", "guest", listenOnly = true)
        nurturer.startPairedSession(start, "nurturer"); learner.startPairedSession(start, "learner")
        var role by mutableStateOf("learner")
        show(nurturer) { key(role) { PairedTogetherScreen(if (role == "learner") learner else nurturer, role) {} } }

        tap("Next"); tap("Next"); tap("Add a word you can't point at")
        ui.runOnIdle { role = "nurturer" }; ui.waitForIdle()
        assertEquals(listOf("strips/guest-01.jpg"), nurturer.liveSession!!.marks.map { it.page })
        repeat(4) { tap("आगे") }
        tap("रिकॉर्ड कीजिए"); tap("रिकॉर्डिंग रोकिए")
        ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .forEach { assertFalse(Regex("[A-Za-z]").containsMatchIn(it.text), "The helper sees Latin letters: ${it.text}") }
        assertEquals(NewWord("sess_words_1", 1, WordMark("strips/guest-01.jpg")), learnerLib.stories.single().newWord)

        ui.runOnIdle { role = "learner" }; ui.waitForIdle()
        ui.onNodeWithText("New words from your guide").performScrollTo().assertIsDisplayed()
    }

    private fun assertNoLatin() = ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
        .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
        .forEach { assertFalse(Regex("[A-Za-z]").containsMatchIn(it.text), "The helper sees Latin letters: ${it.text}") }

    /** Records all three tellings, turning every picture in the first two. The third has none to turn. */
    private fun tellThreeTimes(pages: Int, check: () -> Unit = {}) {
        // Slowly: the recording waits at each new picture until they have talked it over.
        tap("रिकॉर्ड कीजिए"); check()
        repeat(pages - 1) { tap("अगली तस्वीर"); check(); tap("आगे रिकॉर्ड कीजिए") }
        ui.onAllNodesWithText("अगली तस्वीर").assertCountEquals(0); tap("कहानी पूरी हुई")
        tap("रिकॉर्ड कीजिए"); repeat(pages - 1) { tap("अगली तस्वीर"); ui.onAllNodesWithText("आगे रिकॉर्ड कीजिए").assertCountEquals(0) }; tap("कहानी पूरी हुई")
        tap("रिकॉर्ड कीजिए"); ui.onAllNodesWithText("अगली तस्वीर").assertCountEquals(0); check(); tap("कहानी पूरी हुई")
    }

    /** Plays nothing, but stands where it is told to. */
    private class Placed : Playing by NoClips {
        var clip by mutableStateOf<Clip?>(null); override var position by mutableFloatStateOf(0f)
        override val playing get() = clip != null
        override fun on(clip: Clip) = this.clip?.id == clip.id
        override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) { this.clip = clip; position = from }
        override fun stop() { clip = null }
    }

    @Test fun aFinishedStoryIsToldThreeTimesHeardAndToldBack() {
        val lib = RecapMemoryLibrary(); val player = Placed()
        val env = makeEnv(lib = lib, recorder = RecapRecorder(), clips = player)
        var route by mutableStateOf("")
        show(env) {
            when (route.substringBefore(':')) {
                "" -> TogetherScreen(env) { route = it }
                Retellings.PAGE -> RetoldScreen(env, route.substringAfter(':')) { route = it }
                else -> TellScreen(env, null, {}, Retellings.prompt(route.substringAfter(':')))
            }
        }
        tap("Some words"); tap("Make up a story from pictures"); tap("Start"); tap("Next"); tap("Next")
        val pages = Together.story(Together.nextTale(emptyMap())).pages
        while (ui.onAllNodesWithText("Well done, both of you.").fetchSemanticsNodes().isEmpty()) tap("आगे")
        tellThreeTimes(pages.size)
        assertEquals(Way.entries.toList(), lib.stories.map { it.retold!!.way }); assertTrue(lib.stories.all { it.retold!!.page == pages[0] })
        assertEquals(List(pages.size - 1) { 5f * (it + 1) }, lib.stories[0].retold!!.turns, "the time it was held isn't counted")
        assertEquals(pages.size - 1, lib.stories[1].retold!!.turns.size); assertEquals(emptyList(), lib.stories[2].retold!!.turns)

        tap("Hear the story, then tell it"); tap("Play")
        ui.onNodeWithTag(pages[0]).assertExists()
        ui.runOnIdle { player.position = 11f }; ui.waitForIdle()
        ui.onNodeWithTag(pages[2]).assertExists(); ui.onNodeWithTag(pages[0]).assertDoesNotExist()
        tap("Picture 2"); assertEquals(5f, player.position)
        tap("Hear the next telling"); tap("Hear the next telling")
        ui.onNodeWithTag(pages[0]).assertDoesNotExist()
        tap("Now tell it yourself")
        assertTrue(lib.stories.all { "clip:${it.id}" in env.store.finished })
        assertEquals(3, Shelf.all(lib.clips, env.store).size)
        ui.onNodeWithContentDescription("Picture 1").performScrollTo().assertIsDisplayed()
    }

    @Test fun aLearnerWhoOnlyListensIsNotAskedToTell() {
        val lib = RecapMemoryLibrary(); val page = Together.story("croc").pages[0]
        lib.saveStory(PrivateStory(Retellings.id("s", Way.FLOW), "x", "Dadi", StorySource.NURTURER, "/tmp/x.m4a", seconds = 9f, segments = emptyList(), retold = Retold("s", page, Way.FLOW)))
        val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 2, phase = 2, listenOnly = true) } }
        val env = makeEnv(store, lib)
        show(env) { RetoldScreen(env, "s") {} }
        ui.onAllNodesWithText("Now tell it yourself").assertCountEquals(0); tap("Finish")
        assertEquals(1, Shelf.all(lib.clips, store).size)
    }

    @Test fun theStoryGoesFromTheHelpersPhoneToTheLearners() {
        val nurturerLib = RecapMemoryLibrary(); val learnerLib = RecapMemoryLibrary()
        val nurturerTransport = RecapTransport(nurturerLib); val learnerTransport = RecapTransport(learnerLib)
        nurturerTransport.peer = learnerTransport; learnerTransport.peer = nurturerTransport
        val nurturer = makeEnv(lib = nurturerLib, transport = nurturerTransport, recorder = RecapRecorder()); val learner = makeEnv(lib = learnerLib, transport = learnerTransport)
        nurturer.attachLiveTransport(); learner.attachLiveTransport()
        val start = PairProtocol.ControlFrame.SessionStart("sess_past_1", "nurturer", "story", "croc")
        nurturer.startPairedSession(start, "nurturer"); learner.startPairedSession(start, "learner")
        repeat(nurturer.liveSession!!.together.left) { i ->
            val on = PairProtocol.ControlFrame.StepAdvance("sess_past_1", i, true)
            nurturer.liveSession = PairedSession.apply(nurturer.liveSession!!, on); learner.liveSession = PairedSession.apply(learner.liveSession!!, on)
        }
        var role by mutableStateOf("nurturer"); var opened = ""
        show(nurturer) { key(role) { PairedTogetherScreen(if (role == "learner") learner else nurturer, role) { opened = it } } }
        val pages = Together.story("croc").pages
        tellThreeTimes(pages.size, ::assertNoLatin); assertNoLatin()
        ui.onNodeWithText("तीनों बार", substring = true).assertExists()
        assertEquals(Way.entries.map { Retellings.id("sess_past_1", it) }, learnerLib.stories.map { it.id })
        assertEquals(pages.size - 1, learnerLib.stories[0].retold!!.turns.size)

        ui.runOnIdle { role = "learner" }; ui.waitForIdle()
        tap("Hear the story, then tell it"); assertEquals("past:sess_past_1", opened)
    }
}
