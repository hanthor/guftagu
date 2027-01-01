package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** The forty planned sessions: one laid out on a page, gone through, left and chosen. */
class SessionsScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    /** Thursday, 31 December 2026. */
    private val today = LocalDate(2026, 12, 31).toEpochDays()
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 1, phase = 1, teacher = false, urduOnly = false) } }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)
    private val heard = mutableListOf<Line>()
    private val voice = object : Speaking by Mute {
        override val available = true; override val audible = true; override val voice = Voice.HINDI
        override fun say(line: Line, slow: Boolean, after: Boolean) { heard += line }
        override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) { heard += lines }
    }

    private fun env(back: () -> Unit = {}, transport: PeerTransport = NoPeerTransport, store: Store = this.store) = Env(language.content, store, voice, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back, peerTransport = transport)
    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { env(it) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun press(m: SemanticsMatcher) { ui.onAllNodes(m and hasClickAction() and isEnabled()).onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun tap(text: String) = press(hasText(text) or hasContentDescription(text))
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "session-$name.png")) }

    private fun opened(title: String) = ui.onNode(hasText(title) and hasClickAction()).assertExists()
    /** Goes through what is done on this page with the guide, always understood. */
    private fun through() { var n = 0
        while (!shows("Well done, both of you.")) { assertTrue(++n < 300); val yes = listOf("हाँ, आ गया", "آگے", "आगे", "ہاں، آ گیا", "بالکل ہماری طرح").first { shows(it) }; tap(yes) }
        tap("Back to the session") }

    @Test fun theFirstSessionIsLaidOutAndGoneThrough() {
        mount(); go(TOGETHER); tap("Forty sessions with a guide"); assertTrue(shows("Session 1 of 40")); shot("first")
        listOf("Say hello", "New today", "Sounds to tell apart", "An everyday situation", "From last time").forEach { assertTrue(shows(it), it) }
        tap("Begin"); shot("hello"); through(); assertEquals(setOf("hello"), store.sessions.getValue(1).did)
        tap("Continue"); assertTrue(shows("You, who know the language") || shows("आप, जो भाषा जानते हैं") || shows("آپ، جو زبان جانتے ہیں")); shot("meet"); through(); assertTrue("point:people" in store.finished); shot("going")
        tap("Continue"); shot("do"); through(); tap("Continue"); shot("which"); through(); assertTrue(store.finished.keys.any { it.startsWith("si:hello_") })
        // The sounds have their own page. It's ticked when they come back from it.
        tap("Continue"); assertTrue(shows("Open it")); shot("sounds"); tap("Open it"); store.finish("phonemes:retro_dental"); tap("Back"); assertTrue(shows("Session 1 of 40")); assertTrue("phonemes:retro_dental" in store.sessions.getValue(1).did)
        tap("Continue"); shot("strip"); through(); assertTrue("together:strip:farewell" in store.finished)
        tap("Continue"); shot("once-more"); through(); assertTrue(shows("Well done, both of you.")); assertTrue("session:1" in store.finished); shot("over"); tap("Open session 2"); assertTrue(shows("Session 2 of 40"))
    }

    @Test fun aSessionCanBeLeftAndHeldAgain() {
        mount(); go("session:3"); tap("Begin"); through(); tap("Leave the rest and end it here"); assertTrue(shows("isn't missed")); assertEquals(4, Sessions.next(store))
        tap("Hold this session again"); assertTrue(shows("Begin")); assertEquals(4, Sessions.next(store))
        tap("All forty sessions"); shot("all"); assertTrue(shows("Session 40"))
    }

    @Test fun fromThirtySixOnThePairChooses() {
        mount(); go("session:35"); assertFalse(shows("Choose what goes in")); go("session:36"); tap("Choose what goes in"); shot("choose")
        tap("People"); assertTrue("point:people" in Sessions.chosen(36, language.content, store)); tap("Back to the session"); assertTrue(shows("People")); assertEquals(1, Sessions.next(store))
    }

    @Test fun aLaterSessionOpensWithTheDayAndKeepsWhatTheGuideReads() {
        store.update { it.copy(guideReads = "hi") }; store.meet(language.content.pointing.first { it.id == "table" }.items.map { it.picture }); mount(); go("session:16"); shot("later"); tap("Begin"); assertTrue(shows("आप, जो भाषा जानते हैं")); shot("day")
        go("session:16:back"); assertTrue(shows("आप, जो भाषा जानते हैं")); shot("back")
    }
}
