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

/** Finding a group, and taking part in it: first listening, then small jobs, then talking. */
class GroupsScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 100L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 2, teacher = false) } }
    private var saved = ""
    private val people = People()
    private val groups = MyGroups { saved = it }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)

    private fun env(back: () -> Unit = {}) = Env(language.content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back, people = people, groups = groups)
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
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "groups-$name.png")) }

    @Test fun theyFindAGroupAndBecomePartOfIt() {
        store.update { it.copy(level = 4) }
        mount(); go("asking"); go(Groups.PAGE); assertFalse(shows("Your groups")); Groups.kinds.forEach { assertTrue(shows(it.label)) }; shot("start")
        tap("Cooking and eating"); tap("Where some people speak the language"); val way = Groups.kind("food")!!.find.getValue(Living.NEAR); assertTrue(shows(way.todo.en)); assertTrue(shows(way.say.forSpeaker(false).hi)); shot("find")
        ui.onNodeWithText("Keep this group").assertIsNotEnabled(); ui.onNodeWithTag("group-name").performTextInput("Friday kitchen"); tap("Keep this group")
        fun g() = groups.all.single()
        assertEquals(Joining.LISTEN, g().at); assertTrue(shows("Friday kitchen")); assertTrue(shows(Joining.LISTEN.about)); val first = Groups.ideas("food", Joining.LISTEN); first.take(3).forEach { assertTrue(shows(it.todo.en)) }; assertFalse(shows(first[3].todo.en)); shot("listen")
        ui.onAllNodesWithText("I tried this").onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); assertTrue(shows("You've tried this")); assertTrue(shows(first[0].todo.en), "it doesn't jump away"); assertEquals(setOf(first[0].id), g().done)
        ui.onNodeWithTag("group-note").performTextInput("they laughed about the salt"); tap("I was there"); assertTrue(shows("they laughed about the salt")); assertFalse(shows(Joining.JOBS.onward))
        today = 107; tap("I was there"); today = 114; tap("I was there"); assertTrue(shows(Joining.JOBS.onward)); assertEquals(Joining.LISTEN, g().at, "it only asks"); assertTrue(shows("14 days ago")); shot("ready")
        tap("Yes, I'm ready"); assertEquals(Joining.JOBS, g().at); assertTrue(shows(Joining.JOBS.about)); assertFalse(shows(Joining.JOBS.onward)); assertTrue(shows(Groups.ideas("food", Joining.JOBS)[1].todo.en)); shot("jobs")
        tap("Talking"); assertEquals(Joining.TALK, g().at); assertTrue(shows(Joining.TALK.about))
        assertEquals(groups.all, MyGroups(saved).all); assertFalse("kitchen" in store.export() || "salt" in store.export() || "jobs:" in store.export(), "not in what a backup takes")
        go("asking"); go(Groups.PAGE); assertTrue(shows("Your groups")); tap("Friday kitchen"); ui.onAllNodesWithText("Remove").onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); assertEquals(3, g().visits.size, "asked first"); tap("Tap again to remove it"); assertEquals(2, g().visits.size)
        tap("I don't go there any more"); tap("Tap again to remove it"); assertTrue(groups.all.isEmpty())
    }

    @Test fun meetingPeopleLeadsThere() { people.live(Living.FAR); mount(); go(Meeting.PAGE); tap("Join a group"); assertTrue(shows("What do you like doing?")) }

    @Test fun aTabletHasRoomForIt() { size = 1280 to 800; groups.join("outdoors", "Morning walkers", 90); groups.went(1, 98, "The one with the hat knows every tree"); mount(); go("${Groups.ONE}:1"); assertTrue(shows("knows every tree")); shot("tablet") }
}
