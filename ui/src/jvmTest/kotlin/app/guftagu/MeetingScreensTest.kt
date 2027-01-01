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
class MeetingScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 100L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 2, teacher = false) } }
    private var saved = ""
    private val people = People { saved = it }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)

    private fun env(back: () -> Unit = {}) = Env(language.content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back, people = people)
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
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "meeting-$name.png")) }

    @Test fun someoneMetIsNotedWithWhatToAskNext() {
        mount(); go("asking"); tap("Meet new people"); assertTrue(shows("Where do you live?")); shot("where"); tap("Where some people speak the language")
        val first = Meeting.suited(Living.NEAR, store); assertEquals(Living.NEAR, people.living)
        first.take(3).forEach { assertTrue(shows(it.todo.en)); assertTrue(shows(it.say.forSpeaker(false).hi)) }; assertFalse(shows(first[3].todo.en)); shot("ideas")
        tap("I tried this"); assertTrue(shows("You've tried this")); assertTrue(shows(first[0].todo.en), "it doesn't jump away"); assertTrue(Meeting.tried(first[2].id, store))
        tap("I met someone this way"); shot("met")
        ui.onNodeWithTag("met-who").performTextInput("the woman with the bicycle"); ui.onNodeWithTag("met-note").performTextInput("from Kanpur"); ui.onNodeWithTag("met-next").performTextInput("her brother's shop"); tap("Save it")
        assertEquals(listOf(Met(1, 100, "the woman with the bicycle", "from Kanpur", "her brother's shop")), people.all); assertEquals(people.all, People(saved).all); assertFalse("bicycle" in store.export()); assertFalse("near" in store.export())
        assertTrue(shows("You wanted to ask next")); assertTrue(shows("from Kanpur")); shot("noted")
        tap("Other ideas"); first.drop(3).take(3).forEach { assertTrue(shows(it.todo.en)) }

        today = 102; tap("Change it"); ui.onNodeWithTag("met-next").performTextClearance(); tap("Save it"); assertFalse(shows("You wanted to ask next")); assertTrue(shows("2 days ago")); assertEquals(100, people.all.single().day)
        tap("Change it"); tap("Remove"); assertEquals(1, people.all.size, "asked first"); tap("Tap again to remove it"); assertTrue(people.all.isEmpty())
        tap("I live somewhere else"); tap("Where I know nobody who speaks it"); Meeting.suited(Living.FAR, store).take(3).forEach { assertTrue(shows(it.todo.en)) }
    }

    @Test fun aTabletHasRoomForIt() { size = 1280 to 800; people.live(Living.AMONG); people.keep(Met(0, 98, "Asma", "sells flowers", "her village")); mount(); go(Meeting.PAGE); assertTrue(shows("her village")); shot("tablet") }
}
