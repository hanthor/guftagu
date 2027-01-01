package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** A meeting opens with small talk: a new question, a note of the answer, and another day a look back at it. */
class SmallTalkScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 100L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, phase = 2, teacher = false) } }
    private var saved = ""
    private val notes = SmallNotes { saved = it }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)

    private fun env(back: () -> Unit = {}, transport: PeerTransport = NoPeerTransport, notes: SmallNotes = this.notes, store: Store = this.store) = Env(language.content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back, peerTransport = transport, smallNotes = notes)
    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { env(it) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    /** Past the date, the time and the weather, which a session at this level opens with. */
    private fun begin() { tap("Start"); assertTrue(shows("What's it like outside?")); tap("Next") }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "small-$name.png")) }

    @Test fun aNoteIsMadeAndAskedAboutAnotherDay() {
        mount(); go(TOGETHER); assertFalse(shows("What you've learned about people")); begin()
        assertTrue(shows("आपको चाय ज़्यादा पसंद है या कॉफ़ी?")); assertFalse(shows("Do you like tea or coffee better?")); tap("What did they ask?"); assertTrue(shows("Do you like tea or coffee better?")); shot("ask")
        tap("Another question"); assertTrue(shows("आपका पसंदीदा रंग कौन सा है?")); ui.onNodeWithTag("smallnote").performTextInput("green, like her door"); tap("Next")
        assertTrue(shows("क्या वे समझ गए?"), "nothing to look back at yet, so the session goes on"); assertEquals(listOf(Learned("colour", 100, "green, like her door")), notes.all); assertEquals(notes.all, SmallNotes(saved).all)
        assertFalse("her door" in store.export())

        today = 101; go(""); go(TOGETHER); assertTrue(shows("Notes so far: 1")); begin(); assertTrue(shows("आपको कौन सा फल सबसे ज़्यादा पसंद है?"), "neither of the two used before"); tap("Next")
        assertTrue(shows("जवाब क्या मिला था")); assertFalse(shows("green, like her door"), "first they try to remember"); shot("again"); tap("Show my note"); assertTrue(shows("green, like her door")); tap("Next")
        assertTrue(shows("क्या वे समझ गए?")); assertEquals(1, notes.all.single().asked)

        go(SmallTalk.PAGE); assertTrue(shows("What is your favourite colour?")); shot("notes"); tap("Remove"); assertEquals(1, notes.all.size, "asked first"); tap("Tap again to remove it"); assertTrue(notes.all.isEmpty())
    }

    @OptIn(ExperimentalTestApi::class)
    @Test fun aDrawingWillDoAndLeavingLosesNothing() {
        size = 1280 to 800; mount(); go(TOGETHER); begin(); tap("Draw it"); shot("tablet")
        val note = ui.onNodeWithTag("smallnote").fetchSemanticsNode().boundsInRoot; assertTrue(note.left > 300, "the drawing has the other side: $note")
        ui.onRoot().performMouseInput { moveTo(androidx.compose.ui.geometry.Offset(note.left / 2, 300f)); press(); moveBy(androidx.compose.ui.geometry.Offset(40f, 30f)); moveBy(androidx.compose.ui.geometry.Offset(40f, -30f)); release() }; ui.waitForIdle(); shot("drawn")
        go(""); assertEquals("tea", notes.all.single().ask); assertTrue(notes.all.single().drawing.isNotEmpty()); assertNotEquals("tea", SmallTalk.next(store))
    }

    @Test fun someoneWhoKnowsNothingYetBeginsWithWords() { mount(); go(TOGETHER); tap("Nothing yet"); tap("Start"); assertFalse(shows("गपशप")); assertTrue(shows("दो-तीन बार कहिए")) }

    /** P3-18: a few minutes of chat, and then something to do. Nothing is cut off, and they may chat on. */
    @Test fun laterOnSomethingToDoComesAfterTheChat() {
        store.update { it.copy(phase = 3) }; store.list(Lists.idea(ListKind.THINGS, "my kettle", 1, emptyList())!!); ui.mainClock.autoAdvance = false; mount(); fun on(ms: Long = 1000) { ui.mainClock.advanceTimeBy(ms); ui.waitForIdle() }
        fun press(text: String) { tap(text); on() }
        go(TOGETHER); on(); press("Start"); press("Next"); assertTrue(shows("आपको चाय ज़्यादा पसंद है या कॉफ़ी?")); on(60_000); assertFalse(shows("That's five minutes of chat")); on(AfterChat.CHAT * 1000L); assertTrue(shows("That's five minutes of chat")); shot("long"); assertTrue(shows("आपको चाय ज़्यादा पसंद है या कॉफ़ी?"), "they can go on all the same")
        press("Next"); assertTrue(shows("What shall we do now?")); assertTrue(shows("अब नीचे से कोई एक काम मिलकर चुनिए")); assertTrue(shows("my kettle")); assertTrue(shows("Point, do and name")); shot("after"); press("Other ideas"); assertFalse(shows("my kettle")); shot("others")
        press("Chat a bit longer"); assertTrue(shows("आपका पसंदीदा रंग कौन सा है?"), "a new question"); assertFalse(shows("That's five minutes of chat")); press("Next")
        press("Open it"); assertTrue(shows("Say what it's for"), "the first step of what is on the list"); assertEquals(setOf(100L), store.looks.keys, "they sat down together")
        ui.onNodeWithContentDescription("Back").performSemanticsAction(SemanticsActions.OnClick); on(); assertTrue(shows("What else shall we do?")); assertTrue(shows("Look back together")); shot("back"); press("Point, do and name"); assertTrue(shows("क्या वे समझ गए?"))
    }
    @Test fun whatTheyChoseAtTheStartLeads() {
        store.update { it.copy(phase = 5) }; ui.mainClock.autoAdvance = false; size = 1280 to 800; mount(); fun press(text: String) { tap(text); ui.mainClock.advanceTimeBy(1000); ui.waitForIdle() }
        go(TOGETHER); ui.mainClock.advanceTimeBy(1000); ui.waitForIdle(); press("Everyday situations"); press("Start"); press("Next"); press("Next"); shot("after-tablet"); press("Open it"); assertFalse(shows("What shall we do now?")); assertFalse(shows("गपशप"))
    }

    /** On two phones the helper reads the question on theirs, and never what the learner notes. */
    @Test fun onTwoPhonesTheHelperSeesOnlyTheQuestion() {
        val sent = mutableListOf<PairProtocol.ControlFrame>()
        val line = object : PeerTransport by NoPeerTransport { override val state = PeerConnectionState.CONNECTED; override fun sendControl(frame: PairProtocol.ControlFrame, onResult: (Boolean, String?) -> Unit) { sent += frame } }
        val learner = env(transport = line); val helper = env(notes = SmallNotes(), store = Store(null, { 100L }) {})
        val start = PairProtocol.ControlFrame.SessionStart("s1", "learner", "strip", "guest"); learner.startPairedSession(start, "learner"); helper.startPairedSession(start, "nurturer")
        fun arrive() { sent.forEach { f -> helper.liveSession = PairedSession.apply(helper.liveSession!!, f) }; sent.clear() }
        var role by mutableStateOf("learner")
        ui.setContent { CompositionLocalProvider(LocalTongue provides Tongue(language.words, false, false, true)) { GuftaguTheme(fonts, false) { key(role) { PairedTogetherScreen(if (role == "learner") learner else helper, role) {} } } } }
        ui.waitForIdle(); ui.mainClock.advanceTimeBy(500); ui.waitForIdle(); assertFalse(shows("पूछिए"), "the helper's part is on the other phone"); assertNotNull(When.Opening.of((sent.single() as PairProtocol.ControlFrame.SmallAsk).ask)); sent.clear()
        tap("Next"); ui.mainClock.advanceTimeBy(500); ui.waitForIdle(); ui.onNodeWithTag("smallnote").performTextInput("only green tea"); assertEquals("tea", (sent.single() as PairProtocol.ControlFrame.SmallAsk).ask); arrive()
        tap("Next"); assertEquals("only green tea", notes.all.single().note); assertFalse(sent.any { "green" in PairProtocol.encodeFrame(it).toString() })
        role = "nurturer"; ui.waitForIdle(); assertTrue(shows("आपको चाय ज़्यादा पसंद है या कॉफ़ी?")); assertFalse(shows("green"))
        arrive(); ui.waitForIdle(); assertFalse(shows("गपशप")); assertTrue(shows("दरवाज़े पर मेहमान आया है।"))
    }

    /** And on two phones the guide's waits while the pair chooses. */
    @Test fun onTwoPhonesTheGuidesPhoneWaits() {
        val sent = mutableListOf<PairProtocol.ControlFrame>(); ui.mainClock.autoAdvance = false; store.update { it.copy(phase = 4) }
        val line = object : PeerTransport by NoPeerTransport { override val state = PeerConnectionState.CONNECTED; override fun sendControl(frame: PairProtocol.ControlFrame, onResult: (Boolean, String?) -> Unit) { sent += frame } }
        val learner = env(transport = line); val guide = env(notes = SmallNotes(), store = Store(null, { 100L }) {}); val start = PairProtocol.ControlFrame.SessionStart("s1", "learner", "strip", "guest"); learner.startPairedSession(start, "learner"); guide.startPairedSession(start, "nurturer")
        var role by mutableStateOf("learner"); val opened = mutableListOf<String>()
        ui.setContent { CompositionLocalProvider(LocalTongue provides Tongue(language.words, false, false, true)) { GuftaguTheme(fonts, false) { key(role) { PairedTogetherScreen(if (role == "learner") learner else guide, role) { opened += it } } } } }
        fun on() { ui.mainClock.advanceTimeBy(1000); ui.waitForIdle(); sent.forEach { f -> guide.liveSession = PairedSession.apply(guide.liveSession!!, f) }; sent.clear() }
        on(); tap("Next"); on(); tap("Next"); on(); assertTrue(shows("What shall we do now?")); assertEquals(AfterChat.ASK, guide.liveSession!!.small?.ask); assertFalse(shows("मिलकर तय कीजिए"), "that is for the other phone")
        tap("Other ideas"); on(); tap("Everyday situations"); on(); assertNull(guide.liveSession!!.small); assertFalse(shows("What shall we do now?")); assertTrue(opened.isEmpty())
        guide.liveSession = PairedSession.apply(guide.liveSession!!, PairProtocol.ControlFrame.SmallAsk("s1", AfterChat.ASK)); role = "nurturer"; on(); assertTrue(shows("मिलकर तय कीजिए")); assertFalse(shows("What shall"))
    }
}
