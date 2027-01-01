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

/** The same story for one person after another, and other people's only when they may be told. */
class PassOnScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 100L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 4, teacher = false) } }
    private val people = People()
    private val passed = PassedOn()
    private val lib = object : PrivateLibrary by NoPrivateLibrary {
        val all = mutableStateListOf<PrivateStory>()
        override val clips get() = all.map { it.toClip() }
        override val stories: List<PrivateStory> get() = all
        override fun story(id: String) = all.find { it.id == id }
        override fun delete(id: String) { all.removeAll { it.id == id } }
    }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)

    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { back -> Env(language.content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back, privateLibrary = lib, people = people, passed = passed) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "passon-$name.png")) }

    @Test fun toldAndSuggestedAgain() {
        people.keep(Met(0, 90, "Nida")); mount(); go(PassOn.PAGE); ui.onNodeWithTag("pass-new").performTextInput("The night bus"); ui.onNodeWithContentDescription("Add").performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle()
        val key = PassOn.key(store.tales.values.single()); assertTrue(shows("The night bus")); ui.onNodeWithText("I've told them").assertIsNotEnabled()
        tap("Nida"); shot("tell"); tap("I've told them"); assertEquals(listOf(HeardIt(100, "Nida")), passed.of(key).told); assertTrue(shows("Who has heard it")); ui.onNodeWithText("I've told them").assertIsNotEnabled()
        ui.onNodeWithTag("pass-who").performTextInput("the tailor"); tap("Yesterday"); tap("I've told them"); assertEquals(HeardIt(99, "the tailor"), passed.of(key).told.last()); shot("told")
        go("progress"); tap("Today"); assertFalse(shows("Tell this to someone new")); today = 103; go(PassOn.PAGE); assertTrue(shows("Tell this to someone new")); assertTrue(shows("People who've heard it: 2")); shot("list")
        go("progress"); tap("Today"); assertTrue(shows("Tell this to someone new")); tap("Open it"); assertTrue(shows("Who did you tell?")); tap("Keep it private"); assertTrue(passed.of(key).may == MayTell.PRIVATE)
        go("${PassOn.PAGE}:$key"); tap("It isn't private after all"); assertTrue(shows("Who did you tell?"))
    }

    @Test fun somebodyElsesStoryIsAskedAboutFirst() {
        lib.all += PrivateStory("private_1", "Amina's wedding", "Amina", StorySource.IMPORT, "/tmp/a.m4a", seconds = 30f, segments = listOf(StoryDraftSegment(0f, 30f, "", "", ""))); val key = PassOn.key("private_1")
        mount(); go("progress"); tap("Today"); assertFalse(shows("Tell this to someone new")); go(PassOn.PAGE); assertTrue(shows("May you pass this on?")); tap("Amina's wedding"); assertTrue(shows("Would they mind if others heard this?")); ui.onNodeWithText("I may tell it, without names").assertIsNotEnabled()
        ui.onNodeWithTag("pass-name").performTextInput("Amina in the rain"); assertTrue(shows("Their name is in that.")); ui.onNodeWithText("I may tell it, without names").assertIsNotEnabled(); shot("may")
        ui.onNodeWithTag("pass-name").performTextReplacement("A wedding in the rain"); tap("I may tell it, without names"); assertTrue(shows("A wedding in the rain")); assertFalse(shows("Amina")); assertTrue(shows("Leave out names and places")); shot("theirs")
        go("progress"); tap("Today"); assertTrue(shows("A wedding in the rain")); assertFalse(shows("Amina"))
        // Erased for whoever told it, and with it what was decided.
        go("clip:private_1"); tap("Delete recording"); tap("Delete recording"); assertTrue(lib.all.isEmpty()); assertFalse(key in passed.all); go("progress"); tap("Today"); assertFalse(shows("A wedding in the rain"))
    }

    @Test fun aTabletHasRoomForIt() {
        size = 1280 to 800; val t = Tales.new(TaleKind.LIFE, "", "lost", 1L, emptyList())!!.copy(parts = listOf(TalePart(true, day = 90))); store.tale(t); mount(); go(PassOn.PAGE); assertTrue(shows("When I got lost")); shot("tablet")
        go("${PassOn.PAGE}:${PassOn.key(t)}"); assertTrue(shows("Your guide heard it first.")); tap("Practise it with your guide"); assertTrue(shows("A story from my life"))
    }
}
