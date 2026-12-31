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

/** The learner's picture dictionary: what joins it, and listening through it. */
class PictureBookScreenTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 2, teacher = false) } }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)
    private val said = mutableListOf<String>()
    private var loud by mutableStateOf(true); private var line by mutableIntStateOf(-1)

    private val voice = object : Speaking by Mute { override val available = true; override val audible get() = loud; override val playing get() = line
        override fun say(line: Line, slow: Boolean, after: Boolean) = sayAll(listOf(line), slow, after)
        override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) { said.clear(); said += lines.map { it.hi }; line = 0 }
        override fun stop() { line = -1 } }

    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { Env(language.content, store, voice, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, it) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes((hasText(text) or hasContentDescription(text)) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun seen(n: Int) = ui.onAllNodesWithContentDescription("Picture $n").fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "book-$name.png")) }

    @Test fun aPackLeftAfterTwoPicturesIsAlreadyThere() {
        mount(); go(PointPack.BOOK); assertTrue(shows("Every picture you meet will be here"))
        val pack = language.content.pointing[0]; go(pack.key); tap("Picture 1"); go(PointPack.KIND)
        assertEquals(pack.items.take(2).map { it.picture }, store.pictures); assertTrue(shows("Pictures: 2")); tap("Your picture words")
        assertTrue(seen(2)); assertFalse(seen(3)); assertFalse(shows(pack.items[0].line.hi), "no word before it is asked for")
        tap("Picture 2"); assertEquals(listOf(pack.items[1].name().hi), said); assertFalse(shows(pack.items[1].line.hi))
        tap("Show the words"); assertTrue(shows(pack.items[0].line.hi))
    }

    @Test fun wordsMetWithAHelperJoinAlthoughTheSessionIsBrokenOff() {
        mount(); go(TOGETHER); tap("Nothing yet"); tap("Start"); repeat(3) { tap("आगे") }
        assertEquals(3, store.pictures.size); assertFalse(TOGETHER in store.finished)
        go(PointPack.BOOK); assertTrue(seen(3)); assertFalse(seen(4))
    }

    @Test fun theVoiceGoesThroughThemAllAndThePageKeepsUp() {
        val items = language.content.pointing.flatMap { it.items }.take(60); store.meet(items.map { it.picture }); mount(); go(PointPack.BOOK); assertTrue(seen(1)); assertFalse(seen(40)); shot("phone")
        tap("Play all"); assertEquals(items.map { it.name().hi }, said); assertFalse(shows("Play all"))
        line = 39; ui.waitForIdle(); assertTrue(seen(40)); assertFalse(seen(1)); shot("playing")
        tap("Stop"); assertEquals(-1, line); tap("Go on from picture 40"); assertEquals(items.drop(39).map { it.name().hi }, said)
        line = 1; ui.waitForIdle(); line = -1; ui.waitForIdle(); assertTrue(shows("Go on from picture 41"))
    }

    @Test fun withoutAVoiceATapShowsThatOneWordOnly() {
        loud = false; val items = language.content.pointing[0].items.take(3); store.meet(items.map { it.picture }); mount(); go(PointPack.BOOK)
        assertFalse(shows("Play all")); assertFalse(shows(items[0].line.en)); tap("Picture 2"); assertTrue(shows(items[1].line.hi)); assertFalse(shows(items[2].line.hi))
    }

    @Test fun onATabletThreeStandSideBySide() {
        size = 1280 to 800; store.meet(language.content.pointing.flatMap { it.items }.take(24).map { it.picture }); mount(); go(PointPack.BOOK); tap("Play all"); line = 4; ui.waitForIdle(); shot("tablet")
        fun top(n: Int) = ui.onNodeWithContentDescription("Picture $n").fetchSemanticsNode().boundsInRoot.top
        assertEquals(top(1), top(3)); assertTrue(top(4) > top(3))
    }
}
