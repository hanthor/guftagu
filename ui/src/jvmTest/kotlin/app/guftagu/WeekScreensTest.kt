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

/** The parts of a week, and small changes to them that the learner chooses. */
class WeekScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 100L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 2, teacher = false) } }
    private var saved = ""
    private val people = People()
    private val week = MyWeek { saved = it }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)

    private fun env(back: () -> Unit = {}) = Env(language.content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back, people = people, week = week)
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
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "week-$name.png")) }

    @Test fun theyLookAtTheirWeekAndChooseWhatToTry() {
        store.update { it.copy(level = 4) }
        mount(); go("asking"); go(Week.PAGE); assertTrue(shows("Not looked at yet")); assertFalse(shows("Could be in the language")); WeekPart.entries.forEach { assertTrue(shows(it.label)) }; shot("start")
        tap("At home"); assertTrue(shows("How is it now?")); assertFalse(shows("Small changes to try")); tap("Where I know nobody who speaks it")
        val first = MyWeek().ideas(language.content.week, WeekPart.HOME, Living.FAR); first.take(3).forEach { assertTrue(shows(it.todo.en)); assertTrue(shows(it.say.forSpeaker(false).hi)) }; assertFalse(shows(first[3].todo.en)); shot("home")
        ui.onAllNodesWithText("I'll try this").onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle()
        assertTrue(shows("You've chosen this")); assertEquals(first[0].id, week.trying.single().idea); assertEquals(WeekHow.COULD, week.how[WeekPart.HOME])
        ui.onNodeWithTag("week-own").performTextInput("sing to the baby"); tap("I'll try my own idea"); assertEquals("sing to the baby", week.trying.first().own); assertTrue(shows("What you're trying"))
        ui.onAllNodesWithText("I'll try this").onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); assertTrue(shows("Three at a time is plenty.")); assertFalse(week.room)
        ui.onAllNodesWithText("I'll try this").onFirst().assertIsNotEnabled()
        tap("Other ideas"); assertTrue(shows(first[3].todo.en))
        go("asking"); go(Week.PAGE); assertTrue(shows("Could be in the language")); assertTrue(shows("What you're trying")); shot("trying")
        today = 104; tap("sing to the baby"); assertTrue(shows("4 days ago")); ui.onNodeWithTag("week-note").performTextInput("she laughed"); shot("change"); tap("It's part of my week now")
        assertTrue(shows("Part of your week now")); assertTrue(shows("she laughed")); assertTrue(shows("Already in the language")); assertTrue(week.room); shot("kept")
        assertEquals(week.changes, MyWeek(saved).changes); assertFalse("baby" in store.export() || "laughed" in store.export() || first[0].id in store.export(), "not in what a backup takes")
        assertTrue(ui.onAllNodes(hasText("%", substring = true)).fetchSemanticsNodes().isEmpty(), "no score")
        tap(first[0].todo.en); tap("Let it go"); assertFalse(week.has(first[0].id)); assertTrue(shows("What you're trying"))
    }

    @Test fun aPartCanBeLeftAsItIs() {
        people.live(Living.AMONG); mount(); go("${Week.PAGE}:faith"); assertTrue(shows("Small changes to try")); tap("Leave this part as it is"); assertFalse(shows("Small changes to try")); assertTrue(shows("You can change your mind"))
        go("asking"); go(Week.PAGE); assertTrue(shows("Left as it is"))
        go("asking"); go("${Week.PAGE}:friends"); tap("Meet new people"); assertTrue(shows("People you've met"))
    }

    @Test fun aFamilyMakesRoomOneIdeaAtATime() {
        val all = language.content.week; fun left(at: RoomIn?) = week.making(all, RoomFor.FAMILY, at, Living.NEAR)
        mount(); go(Week.PAGE); tap("Making room in the week"); assertFalse(shows("Where could there be room?")); tap("My family"); tap("Where some people speak the language"); assertTrue(shows("Where could there be room?"))
        val first = left(null); assertTrue(shows(first[0].todo.en)); assertTrue(shows(first[0].making!!.start.en)); assertFalse(shows(first[1].todo.en), "one at a time"); shot("room")
        tap("Another idea"); assertFalse(shows(first[0].todo.en)); assertTrue(shows(first[1].todo.en))
        tap("Study"); val study = left(RoomIn.STUDY); assertTrue(shows(study[0].todo.en)); tap("I'll try this"); assertTrue(shows("You've chosen this")); assertEquals(study[0].id, week.trying.single().idea); shot("room-chosen")
        tap("Another idea"); assertTrue(shows(study[1].todo.en)); assertTrue(shows("What you're trying"))
        tap(study[0].todo.en); assertTrue(shows("The first step")); assertTrue(shows(study[0].making!!.start.en)); shot("room-change"); tap("It's part of my week now"); assertTrue(week.changes.single().kept)
        assertEquals(RoomFor.FAMILY, MyWeek(saved).whose); assertFalse("family" in store.export().substringAfter("\"week"), "not in what a backup takes")
    }

    @Test fun roomForATeamFitsATablet() { size = 1280 to 800; people.live(Living.FAR); week.makeRoom(RoomFor.TEAM); mount(); go(Week.ROOM); assertTrue(shows("My team")); assertTrue(shows("The first step")); shot("room-tablet") }

    @Test fun aTabletHasRoomForIt() { size = 1280 to 800; people.live(Living.NEAR); week.mark(WeekPart.MEDIA, WeekHow.LIVED); week.choose(language.content.week.first { it.id == "home-list" }, 98); mount(); go(Week.PAGE); assertTrue(shows("What you're trying")); shot("tablet") }
}
