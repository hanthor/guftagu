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

/** Learning with nobody near: Today stops asking for a helper, a page says what stands in for one, and from level 3 there's a weekly idea for finding people. */
class AloneScreensTest {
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
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "alone-$name.png")) }

    @Test fun whoHasNobodyIsNotAskedToSitDownWithSomebody() {
        store.update { it.withPhase(1) }; mount(); assertTrue(shows("Practise with someone")); go(TOGETHER); shot("asked")
        tap("I have nobody to practise with"); assertTrue(store.settings.alone); assertTrue(shows("You're through this level when")); assertTrue(shows(Alone.end(1)!!.en)); Alone.standIns(1).forEach { assertTrue(shows(it.name)); assertTrue(shows(it.why.en)) }; shot("level1")
        go("progress"); ui.onAllNodesWithText("Today").onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle()
        assertFalse(shows("Practise with someone")); assertFalse(shows("Find people to talk to")); tap("Learning on your own"); tap("I've found someone to practise with"); assertFalse(store.settings.alone); assertTrue(shows("Your helper reads"))
    }

    @Test fun everythingThatStandsInForAHelperOpens() {
        store.update { it.copy(alone = true) }; mount()
        for (level in 1..6) { store.update { it.withPhase(level) }; go(Alone.PAGE); assertTrue(shows("In place of a helper"), "level $level"); if (level > 1) shot("level$level")
            for (i in Alone.standIns(level)) { go(Alone.PAGE); tap(i.name); assertFalse(shows("In place of a helper"), i.route); go("asking") } }
    }

    @Test fun fromLevelThreeTodayHasAnIdeaEachWeek() {
        size = 400 to 1900
        store.update { it.withPhase(3).copy(alone = true) }; mount(); assertTrue(shows("Find people to talk to")); assertTrue(shows("Where do you live?")); shot("where"); tap("Where some people speak the language")
        val ideas = Meeting.suited(Living.NEAR, store); assertEquals("helper", ideas[0].id); assertTrue(shows(ideas[0].todo.en)); assertFalse(shows(ideas[1].todo.en)); shot("idea")
        tap("I tried this"); assertTrue(shows("You've tried this")); assertTrue(shows(ideas[0].todo.en)); shot("tried"); tap("I met someone this way"); assertTrue(shows("Who did you meet?"))
        go("progress"); ui.onAllNodesWithText("Today").onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); assertFalse(shows("Find people to talk to"), "quiet for a week")
        today = 107; store.update { it.copy(listenOnly = true) }; ui.waitForIdle(); assertTrue(shows(ideas[1].todo.en)); tap("Not now"); assertFalse(shows("Find people to talk to")); assertFalse(Meeting.tried(ideas[1].id, store))
    }

    @Test fun theQuestionsAtTheStartAskWhetherTheresSomebody() {
        mount(); go("about"); repeat(4) { tap("Next") }; assertTrue(shows("Is there someone to practise with?")); tap("Nobody yet"); assertTrue(store.settings.alone); shot("question")
        tap("Yes, or there may be"); assertFalse(store.settings.alone)
    }

    @Test fun inNoEnglishThereIsNone() {
        store.update { it.withPhase(4).copy(alone = true, urduOnly = true, spectrum = 4, showHi = false, readsUr = true) }; people.live(Living.FAR); mount(); assertTrue(shows(Meeting.suited(Living.FAR, store)[0].todo.ur)); shot("urdu-today")
        go(Alone.PAGE); shot("urdu"); val seen = ui.onAllNodes(SemanticsMatcher("text") { true }).fetchSemanticsNodes().flatMap { it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() } }.map { it.text }
        assertTrue(seen.none { Regex("[A-Za-z]").containsMatchIn(it) }, "$seen")
    }

    @Test fun aTabletHasRoomForIt() { size = 1280 to 800; store.update { it.withPhase(3).copy(alone = true) }; mount(); go(Alone.PAGE); shot("tablet") }
}
