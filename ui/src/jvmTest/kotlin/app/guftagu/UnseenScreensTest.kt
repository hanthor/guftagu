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

/** Stories that are heard before they are seen: alone by ear, on another day in the past, and with a guide who tells them. */
class UnseenScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 2, phase = 2, teacher = false, urduOnly = false) } }
    private val story = Unseen.stories[1]
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)
    private val heard = mutableListOf<Line>()
    private val voice = object : Speaking by Mute {
        override val available = true; override val audible = true; override val voice = Voice.HINDI
        override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) { heard += lines }
    }
    private val recorder = object : StoryAudioRecorder by NoStoryAudioRecorder { override val available = true }

    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        val phone = object : Phone by FakePhone() { override fun image(file: String) = app.resolve("assets/languages/ur/$file").takeIf { it.isFile }?.let { org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap() } }
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { Env(language.content, store, voice, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, phone, language.dictionary, { f -> f() }, it, storyRecorder = recorder) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes((hasText(text) or hasContentDescription(text)) and hasClickAction() and isEnabled()).onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun pictures() = (1..6).count { ui.onAllNodesWithContentDescription("Picture $it").fetchSemanticsNodes().isNotEmpty() }
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "unseen-$name.png")) }

    /** Finds every part by trying the pictures from the first on. */
    private fun find(until: String) { var tries = 0; while (!shows(until)) { assertTrue(++tries < 60, "never ends"); val n = (1..6).first { p -> ui.onAllNodes(hasContentDescription("Picture $p") and isEnabled()).fetchSemanticsNodes().isNotEmpty() && p > lastTried }; val before = heard.size; lastTried = n; tap("Picture $n"); if (shows(until)) break; if (heard.size == before || !shows("Not that one")) lastTried = 0 }; lastTried = 0 }
    private var lastTried = 0

    @Test fun aStoryIsHeardBeforeItIsSeenAndItsEndWaits() {
        mount(); go(Unseen.KIND); assertEquals(0, pictures()); shot("list"); tap(story.title); assertEquals(listOf(story.now[0]), heard); assertEquals(0, pictures(), "nothing to see yet"); assertFalse(shows(story.now[0].ur)); shot("listen")
        tap("Show the words"); assertTrue(shows(story.now[0].ur)); repeat(5) { tap("Next part") }; assertEquals(story.now, heard); assertEquals(0, pictures())
        tap("Now the pictures"); assertEquals(6, pictures()); assertTrue(shows("Which picture is it?")); assertEquals(story.now[0], heard.last()); shot("find")
        find("This is the story you heard"); assertTrue(story.first in store.finished); assertFalse(story.key in store.finished); tap("Picture 3"); assertEquals(story.now[2], heard.last()); shot("seen")
        // Later it is told whole, in the past.
        go(""); heard.clear(); go(story.key); assertTrue(shows("Now the whole story, told in the past")); assertEquals(story.then, heard); shot("whole"); tap("Now find each part"); assertEquals(1, story.then.count { it == heard.last() }); find("The story is yours now")
        assertTrue(story.key in store.finished); tap("Picture 2"); assertTrue(shows(story.now[1].ur)); assertTrue(shows(story.then[1].ur)); shot("end"); tap("Now tell it yourself"); assertFalse(shows("The story is yours now"))
    }

    @Test fun aGuideLooksTellsAndSaysYesOrNo() {
        mount(); go(story.key); tap("With a guide"); heard.clear(); assertTrue(shows("For your guide only")); assertEquals(6, pictures()); shot("guide-look"); tap("Begin the story"); assertEquals(1, pictures()); shot("guide-tell")
        repeat(5) { tap("Next part") }; tap("Now the pictures"); tap("Picture 2"); assertTrue(shows("Is it this one?")); tap("No"); assertTrue(shows("Not that one. Listen again.")); shot("guide-no")
        for (n in listOf(3, 1, 2, 4, 5, 6)) { tap("Picture $n"); tap("Yes") }
        assertTrue(shows("You found 5 of 6 by ear")); tap("Hear the whole story"); assertTrue(shows("Record it if you like")); shot("guide-record"); tap("Now find each part"); for (n in 1..6) { tap("Picture $n"); tap("Yes") }
        assertTrue(shows("The story is yours now")); assertTrue(heard.isEmpty(), "the guide tells it, not the phone"); assertTrue(story.key in store.finished)
    }

    @Test fun onATabletThePicturesStandBesideTheRest() { size = 1280 to 800; mount(); go(story.key); repeat(5) { tap("Next part") }; tap("Now the pictures"); shot("tablet-find"); find("This is the story you heard"); shot("tablet-seen") }
}
