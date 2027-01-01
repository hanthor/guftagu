package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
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

/** The plot of a story, read a part a day before the story is heard. */
class PlotsScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var day = 100L
    private val store = Store(null, { day }) {}.apply { update { it.copy(welcomed = true, level = 3, phase = 3, teacher = false, urduOnly = false) } }
    private val plot = Plots.find("kuan")!!
    private val story = language.content.tales.first { it.id == "kuan" }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)
    private val heard = mutableListOf<Line>()
    private val voice = object : Speaking by Mute {
        override val available = true; override val audible = true; override val voice = Voice.HINDI
        override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) { heard += lines }
    }

    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        val phone = object : Phone by FakePhone() { override fun image(file: String) = app.resolve("assets/languages/ur/$file").takeIf { it.isFile }?.let { org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap() } }
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { Env(language.content, store, voice, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, phone, language.dictionary, { f -> f() }, it) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes((hasText(text) or hasContentDescription(text)) and hasClickAction() and isEnabled()).onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "plots-$name.png")) }

    private fun tomorrow() { go(""); day++ }

    @Test fun aPlotIsReadAPartADayAndThenTheStoryIsHeard() {
        mount(); go("part:stories"); tap("Know the plot first"); assertTrue(shows("In 4 parts")); shot("list"); tap(story.title); assertTrue(shows(plot.parts[0])); assertFalse(shows(plot.parts[1])); assertFalse(shows("What has happened so far?")); shot("first")
        tap("I've read it"); assertTrue(shows("What do you think happens next?")); assertTrue(shows(plot.parts[0])); assertFalse(shows(plot.parts[1])); shot("wait"); tap("Finish"); assertTrue(shows("The next part is for tomorrow"))
        for (n in 1..3) {
            tomorrow(); go(plot.key(n)); assertTrue(shows("What has happened so far?")); assertFalse(shows(plot.parts[n - 1]), "first they try to remember it"); assertTrue(shows(plot.parts[n])); if (n == 2) shot("remember")
            tap("Show what I've read"); assertTrue(shows(plot.parts[n - 1])); tap("I've read it")
        }
        assertTrue(shows("Sleep on it")); shot("sleep"); tomorrow(); go(plot.key); assertTrue(shows("You know what happens. Now hear it.")); assertFalse(shows(plot.parts[0])); shot("hear"); assertTrue(heard.isEmpty())
        tap("Hear the story"); assertTrue(shows("Play the story")); shot("story"); tap("Play the story"); assertEquals(story.lines, heard); store.finish("story:kuan"); tap("Read the plot again"); plot.parts.forEach { assertTrue(shows(it)) }; shot("again")
    }

    @Test fun whoCannotWaitReadsOn() {
        mount(); go(plot.key); repeat(3) { tap("I've read it"); tap("Read on now"); assertTrue(shows(plot.parts[it + 1])) }; tap("I've read it"); tap("Hear it now"); assertTrue(shows("Play the story")); assertTrue(Plots.known("kuan", store))
    }

    @Test fun aStoryOffersItsPlotButAFamiliarOneDoesNot() {
        mount(); go("story:kuan"); tap("Read the whole plot first, a little each day"); assertTrue(shows(plot.parts[0])); go("story:br_hare"); assertTrue(shows("Before you listen")); assertFalse(shows("Read the whole plot first"))
    }

    @Test fun withNoEnglishThereIsNothingToRead() {
        store.update { it.copy(urduOnly = true) }; mount(); go("part:stories"); assertFalse(shows(language.words.find("Know the plot first", devanagari = false)!!)); go(plot.key); assertFalse(shows(plot.parts[0]))
    }

    @Test fun onATabletThePictureStandsBesideThePlot() { size = 1280 to 800; Plots.finish(plot, store); day++; mount(); go(plot.key); assertTrue(shows(plot.parts[1])); shot("tablet") }
}
