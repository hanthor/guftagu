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

/** Saying what is known by ear, up to three tries: alone beside a speaker, and with a helper who says how it sounded. */
class SayScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 100L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 2, phase = 2, teacher = false) } }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)
    /** What was heard, in order: a recording by its name, and the speaker by the word. */
    private val heard = mutableListOf<String>()
    private val deleted = mutableListOf<String>()

    private val voice = object : Speaking by Mute { override val available = true; override val audible = true; override fun say(line: Line, slow: Boolean, after: Boolean) { heard += line.hi } }
    private val tape = object : Recording by NoTape {
        override var recording by mutableStateOf(false); override var playing by mutableStateOf<String?>(null); var works = true; private var name = ""
        override fun record(name: String): Boolean { this.name = name; recording = works; return works }
        override fun stopRecording(): Boolean = recording.also { recording = false }
        override fun play(name: String) { heard += name; playing = name }
        override fun stop() { recording = false; playing = null }
        override fun delete(name: String) { deleted += name }
    }

    private fun known() { listOf("chai", "water", "milk").forEach { Lexicon.shown(store, language.content.common, Together.THINGS.first { t -> t.first == it }.second, 1f) }; today++ }
    private fun env(back: () -> Unit) = Env(language.content, store, voice, Deaf, tape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back)
    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { env(it) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "say-$name.png")) }

    @Test fun nothingIsAskedForThatWasOnlyMetToday() { mount(); go(Sayable.PAGE); assertTrue(shows("from the next day on")); assertFalse(shows("Record")); tap("First words, one at a time"); assertTrue(shows("There's nothing to read or say")) }

    @Test fun aloneEachTryIsHeardBesideASpeakerAndTheThirdIsTheLast() {
        known(); mount(); go(Sayable.PAGE); assertTrue(shows("Try 1 of 3")); assertTrue(heard.isEmpty(), "the word isn't given away"); shot("alone")
        for (n in 1..3) {
            tap(if (n == 1) "Record" else "Say it again"); assertTrue(shows("Recording…")); heard.clear(); tap("Stop")
            assertEquals(listOf("say-try-$n"), heard, "their own first"); tape.playing = null; ui.waitForIdle(); assertEquals(2, heard.size, "then the speaker"); assertTrue(heard[1] in listOf("चाय", "पानी", "दूध"))
            if (n == 1) shot("alone-heard")
        }
        assertFalse(shows("Say it again"), "no fourth try"); assertTrue(shows("third try")); shot("alone-third")
        val word = heard[1]; tap("Next"); assertTrue(shows("Try 1 of 3")); heard.clear(); tap("I've forgotten it. Let me hear it."); assertNotEquals(word, heard.single())
        tape.works = false; tap("Record"); assertTrue(shows("Nothing was recorded")); assertTrue(shows("Try 1 of 3"), "that wasn't a try"); tap("Skip this one"); tap("Skip this one")
        assertTrue(shows("enough speaking")); shot("alone-end"); tap("Finish"); assertEquals(today, store.finished[Sayable.PAGE]); assertEquals((1..3).map { "say-try-$it" }, deleted)
    }

    @Test fun onATabletThePictureStandsBesideTheTries() {
        size = 1280 to 800; known(); mount(); go(Sayable.PAGE); tap("Record"); tap("Stop"); tape.playing = null; ui.waitForIdle(); shot("tablet")
        assertTrue(ui.onNodeWithText("You, and then a speaker").fetchSemanticsNode().boundsInRoot.left > 400)
    }

    @Test fun aHelperSaysHowEachTrySoundedAndHasTheLastWord() {
        known(); mount(); go(TOGETHER); tap("Some words"); tap("Start"); tap("Next"); tap("Next")
        repeat(9) { tap("हाँ, आ गया") }
        assertTrue(shows("Say what this is")); assertTrue(shows("उनका बोलना कैसा लगा?")); assertFalse(shows("हाँ, आ गया")); shot("helper-first")
        tap("समझ में आया"); assertTrue(shows("They understood you")); assertTrue(shows("अब ज़रा और साफ़")); shot("helper-clearer")
        tap("साफ़ था"); assertTrue(shows("That was clear")); tap("अभी नहीं"); assertTrue(shows("That's enough for today")); assertTrue(shows("अंत में एक बार आप कहिए")); assertFalse(shows("कैसा लगा?"), "no fourth try"); shot("helper-last")
        tap("आगे"); assertTrue(shows("कैसा लगा?")); tap("बिल्कुल हमारी तरह"); assertTrue(shows("अंत में एक बार आप कहिए")); tap("आगे")
        repeat(3) { tap("अभी नहीं") }; tap("आगे"); tap("आगे"); tap("आगे")
        assertTrue(shows("Well done, both of you.")); assertTrue(shows("To practise again"))
    }

    @Test fun aFirstSessionOnlyListens() { mount(); go(TOGETHER); tap("Some words"); tap("Start"); tap("Next"); tap("Next"); repeat(9) { tap("हाँ, आ गया") }; assertFalse(shows("Say what this is")); assertTrue(shows("What did they ask?")) }
}
