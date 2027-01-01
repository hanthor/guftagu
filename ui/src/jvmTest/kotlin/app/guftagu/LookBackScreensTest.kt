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
import kotlinx.datetime.LocalDate
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** The end of a session with a guide: what went well, what to do next, and the learner's minute. */
class LookBackScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    /** Thursday, 31 December 2026. */
    private var today = LocalDate(2026, 12, 31).toEpochDays()
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 2, phase = 2, teacher = false, urduOnly = false) } }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 1100)
    /** Keeps the names of what was recorded. */
    private val tape = object : Recording by NoTape {
        val kept = mutableSetOf<String>(); override var recording by mutableStateOf(false)
        override fun has(name: String) = name in kept
        override fun record(name: String): Boolean { recording = true; return true }
        override fun stopRecording(): Boolean { recording = false; return true }
        override fun keep(from: String, to: String, copy: Boolean) = kept.add(to)
    }

    /** The clock of the page is moved by hand, or it would run through its five minutes at once. */
    private fun settle() { ui.mainClock.advanceTimeBy(500); ui.waitForIdle() }
    private fun mount() {
        ui.mainClock.autoAdvance = false
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { Env(language.content, store, Mute, Deaf, tape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { f -> f() }, it) }
        } } } }
        settle()
    }
    private fun go(route: String) { asked = route; settle() }
    private fun tap(text: String) { ui.onAllNodes((hasText(text) or hasContentDescription(text)) and hasClickAction() and isEnabled()).onFirst().performSemanticsAction(SemanticsActions.OnClick); settle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "look-$name.png")) }

    @Test fun aSessionEndsWithALookBackWhoseWishOpensTheNext() {
        Sessions.end(1, store); mount(); go("session:1"); shot("session-over"); tap("Look back together")
        listOf("Use any language you both know.", "What went well today?", "What did you want to say, and couldn't?", "What shall we do next time?").forEach { assertTrue(shows(it), it) }
        ui.onNodeWithTag("look-well").performTextInput("The story"); ui.onNodeWithTag("look-next").performTextInput("The market game"); settle(); shot("page")
        tap("Finish"); assertEquals(Look(today, "The story", "The market game"), store.looks[today]); assertTrue(LookBack.done(store)); assertFalse(shows("Look back together")); assertTrue(shows("Open session 2"))
        today += 2; go("day"); go("session:2"); assertTrue(shows("The market game")); shot("next-time"); go("day"); go(TOGETHER); assertTrue(shows("The market game"))
    }

    @Test fun whatWasNotedStaysWithoutFinishing() {
        mount(); go(LookBack.PAGE); ui.onNodeWithTag("look-next").performTextInput("Tea"); settle(); tap("Back"); assertEquals("Tea", store.looks[today]?.next); assertFalse(LookBack.done(store))
    }

    @Test fun aMinuteIsRecordedNowAndThenAndHeardBesideTheFirst() {
        store.tell(LookBack.minute(store, 52f)); tape.kept += "day/1"; today += 1; LookBack.met(store); mount(); go(LookBack.PAGE); assertFalse(shows("Record your minute")); go("day")
        repeat(LookBack.EVERY) { today += 30; LookBack.met(store) }
        size = 400 to 1700; go(LookBack.PAGE); ui.onNodeWithText("Record your minute").performScrollTo(); settle(); shot("minute-due"); tap("Record your minute"); tap("Stop recording")
        assertEquals(1, store.told.getValue(2).first); assertTrue(LookBack.holds(store.told.getValue(2))); assertTrue("day/2" in tape.kept); ui.onNodeWithText("Record again").performScrollTo(); settle(); shot("minute-recorded")
        // Another try takes its place.
        tap("Record again"); tap("Stop recording"); assertEquals(2, store.told.size)
        size = 400 to 900; tap("A minute of you, over the months"); assertTrue(shows("The first time") && shows("The latest")); shot("minutes")
    }

    @Test fun aGuideWithTheirOwnPhoneIsToldThere() {
        mount(); go(LookBack.PAGE); val told = language.content.let { LookBack.GUIDE }; assertTrue(shows(told.ur) || shows(told.hi)); go("${LookBack.PAGE}:${LookBack.TWO}"); assertFalse(shows(told.ur) || shows(told.hi))
    }
}
