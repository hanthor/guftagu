package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** Things for adults to read alone, where any word can be looked up with a tap and kept. */
class ReadsScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 5, teacher = false, showUr = true, showHi = true, showRo = false) } }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)
    private val said = mutableListOf<List<Line>>()
    private val voice = object : Speaking by Mute { override val available = true; override val audible = true
        override fun say(line: Line, slow: Boolean, after: Boolean) { said += listOf(line) }; override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) { said += lines } }

    private fun mount(speaker: Speaking = voice) {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { Env(language.content, store, speaker, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, it) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String, n: Int = -1) { ui.onAllNodes(hasText(text) and hasClickAction()).let { if (n < 0) it.onLast() else it[n] }.performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        javax.imageio.ImageIO.write(ui.onAllNodes(isRoot()).onLast().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf((size.first * .75f).toInt(), it.width), minOf((size.second * .75f).toInt(), it.height)) }, "png", File(dir, "reads-$name.png")) }
    /** A short tap in the middle of [word] in the text [line]. */
    private fun touch(line: String, word: String) {
        val node = ui.onNodeWithText(line, useUnmergedTree = true).performScrollTo(); val out = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(out)
        val b = out.single().getBoundingBox(line.indexOf(word) + word.length / 2); node.performTouchInput { click(Offset(b.center.x, b.center.y)) }; ui.waitForIdle()
    }

    @Test fun aWordIsLookedUpWithATapAndKeptInEitherScript() {
        mount(); go(Reads.PAGE); ReadStep.entries.forEach { assertTrue(shows(it.label)) }; Reads.all.forEach { assertTrue(shows(it.title.en), it.id) }; shot("list")
        val r = Reads.find("ladder")!!; tap(r.title.en); assertTrue(shows(r.lines[1].hi)); assertTrue(shows(r.lines[1].ur)); assertFalse(shows(r.lines[1].en), "the English waits"); shot("read")
        tap("Show the English", 1); assertTrue(shows(r.lines[1].en)); assertFalse(shows(r.lines[2].en)); tap("Hide the English"); assertFalse(shows(r.lines[1].en))
        touch(r.lines[1].hi, "सीढ़ी"); shot("word"); assertTrue(shows("Keep this word"), "keep"); tap("Show the English"); assertTrue(shows("ladder"), "meaning"); tap("Keep this word"); assertEquals("سیڑھی", store.kept.values.single().word.ur); assertEquals(r.lines[1], store.kept.values.single().line)
        ui.onAllNodesWithContentDescription("Back").onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); assertFalse(shows("Kept in My words."))
        touch(r.lines[2].ur, "ڈھیلا"); tap("Show the English"); assertTrue(shows("loose")); tap("Keep this word"); assertEquals(2, store.kept.size)
        ui.onAllNodesWithContentDescription("Back").onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle()
        tap("I've read it"); assertTrue(r.key in store.finished); assertTrue(shows("Words you kept from it")); assertTrue(shows("सीढ़ी")); assertTrue(shows("ढीला")); assertFalse(shows("Something easier")); shot("over")
        val harder = Reads.choices(r, store.finished.keys).last().second; tap(harder.title.en); assertTrue(shows(harder.lines[0].hi)); ui.onAllNodesWithContentDescription("Back").onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle()
        assertTrue(shows(ReadStep.ONE.label), "one step back is the list")
    }

    @Test fun itIsReadAloudWholeOrInParts() {
        val r = Reads.find("mulla")!!; mount(); go(r.key); tap("Read along"); assertEquals(r.lines, said.last()); tap("Listen", 2); assertEquals(listOf(r.lines[2]), said.last())
    }

    @Test fun withoutEnglishOrAVoiceOnlyTheTextIsLeft() {
        store.update { it.copy(urduOnly = true, showHi = true, showUr = false) }; mount(Mute); val r = Reads.find("kabir")!!; go(r.key)
        assertTrue(shows(r.lines[0].hi)); assertFalse(shows(r.lines[0].ur)); assertFalse(shows("English")); assertEquals(0, ui.onAllNodes(hasText("सुनिए") and hasClickAction()).fetchSemanticsNodes().size)
    }

    @Test fun aTabletHasRoomForIt() { size = 1280 to 800; mount(); go(Reads.PAGE); shot("tablet-list"); go(Reads.find("zero")!!.key); shot("tablet") }
}
