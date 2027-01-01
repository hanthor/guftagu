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

/** Lists of how life is divided up: begun from a recording, filled in with several people, and named. */
class LifeListsScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 100L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 4, teacher = false) } }
    private val lib = object : PrivateLibrary by NoPrivateLibrary {
        val all = mutableStateListOf<PrivateStory>()
        override val clips get() = all.map { it.toClip() }
        override val stories: List<PrivateStory> get() = all
        override fun story(id: String) = all.find { it.id == id }
        override fun delete(id: String) { all.removeAll { it.id == id } }
    }
    private val player = object : Playing by NoClips { override var position by mutableFloatStateOf(0f); override fun on(clip: Clip) = true }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)

    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { back -> Env(language.content, store, Mute, Deaf, NoTape, player, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back, privateLibrary = lib) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "lifelists-$name.png")) }

    private val list get() = store.lifeLists.values.single()
    private fun adds(tag: String, text: String) { ui.onNodeWithTag(tag).performTextInput(text); ui.onAllNodes(hasContentDescription("Add") and isEnabled()).onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }

    @Test fun fromSomethingHeardToItsName() {
        lib.all += PrivateStory("private_1", "Evenings at home", "Amina", StorySource.IMPORT, "/tmp/a.m4a", seconds = 30f, segments = listOf(StoryDraftSegment(0f, 30f, "", "", "")))
        mount(); go("clip:private_1"); ui.onNodeWithText("Start a list from this").assertIsNotEnabled(); player.position = 12f; go("progress"); go("clip:private_1"); tap("Start a list from this")
        assertTrue(shows("Where you heard it")); assertTrue(shows("Evenings at home")); ui.onNodeWithText("Start this list").assertIsNotEnabled(); ui.onNodeWithTag("life-about").performTextInput("After supper"); shot("start"); tap("Start this list")
        assertEquals("private_1" to 12f, list.story to list.at); assertEquals("kind", list.tie); assertTrue(shows("Next: Ask what else there is")); assertTrue(shows("You just mentioned these.")); assertFalse(shows("What is all of it called?"))
        for (x in listOf("they read", "the radio", "cards")) adds("life-item", x); adds("life-who", "a neighbour"); assertTrue(shows("Read them the list first.")); assertTrue(shows("Other people have told me all this.")); adds("life-item", "a walk")
        assertEquals(listOf(0, 0, 0, 1), list.items.map { it.by }); assertTrue(shows("Next: Ask other people")); shot("people"); adds("life-who", "the tailor"); assertTrue(shows("Next: Ask what it's called"))
        adds("life-name", "timepass"); adds("life-name", "fursat"); assertEquals("timepass", list.title); tap("fursat"); assertEquals("fursat", list.title); assertNull(list.next); assertTrue(shows("You began it as: After supper")); shot("named")
        go(LifeLists.PAGE); assertTrue(shows("fursat")); assertTrue(shows("On the list: 4 · People asked: 3")); shot("list"); tap("fursat"); tap("Delete this list"); tap("Delete"); assertTrue(store.lifeLists.isEmpty()); assertTrue(shows("Start a list"))
    }

    @Test fun stepsCanBePutInOrderAndAnyoneTakenOut() {
        mount(); go(LifeLists.PAGE); tap("Steps, one after another"); assertTrue(shows("First this, then that")); ui.onNodeWithTag("life-about").performTextInput("Making bread"); tap("Start this list")
        adds("life-item", "bake"); adds("life-who", "a baker"); adds("life-item", "knead"); ui.onNodeWithContentDescription("Move knead earlier").performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); assertEquals(listOf("knead", "bake"), list.items.map { it.text })
        tap("I didn't ask them"); assertTrue(list.asked.isEmpty()); assertEquals(2, list.items.size); ui.onNodeWithContentDescription("Remove: bake").performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); assertEquals(1, list.items.size)
        tap("Change"); tap("Parts of something"); assertEquals("part", list.tie)
    }

    @Test fun aLineToAskMoreAboutCanBecomeAList() {
        store.live(LifeTalk(1, 100, "life", LifeStep.FIND, "private_1", more = listOf(Moment(1, note = "what they do after supper")))); mount(); go("${AskMore.ONE}:1:1"); tap("Start a list from this"); tap("Start this list"); assertEquals("what they do after supper", list.about)
    }

    @Test fun aTabletHasRoomForIt() {
        size = 1280 to 800; store.lifeList(LifeList(1, "After supper", "kind", listOf("they read", "the radio", "cards", "a walk").map { LifeItem(it) }, listOf("a neighbour"))); mount(); go(LifeLists.PAGE); shot("tablet-list"); go("${LifeLists.ONE}:1"); assertTrue(shows("What is all of it called?")); shot("tablet")
    }
}
