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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import kotlin.test.*

/** Following one story in the news for several days. */
class NewsScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 100L
    private val opened = mutableListOf<String>()
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 2, teacher = false) } }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)

    private fun env(back: () -> Unit = {}) = Env(language.content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back)
    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f), LocalUriHandler provides object : UriHandler { override fun openUri(uri: String) { opened += uri } }) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { env(it) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "news-$name.png")) }


    @Test fun theyFollowAStoryForThreeDays() {
        store.update { it.copy(level = 3) }
        mount(); go(News.PAGE); assertFalse(shows("Stories you follow")); News.sources.forEach { assertTrue(shows(it.about.en), it.id) }; shot("start")
        ui.onNodeWithText("Follow this story").assertIsNotEnabled(); tap(News.topic("weather")!!.label.en); ui.onNodeWithTag("news-name").performTextInput("The flood in the north"); tap("Follow this story")
        fun n() = store.news.values.single()
        assertEquals("weather", n().topic); assertTrue(shows("The flood in the north")); News.tasks(NewsDay.MEET).forEach { assertTrue(shows(it.todo.en)) }; assertTrue(shows("Words you may hear")); shot("day")
        val first = News.suggest(n(), store.settings).first(); tap(first.name.en); assertEquals(listOf(first.url), opened)
        ui.onNodeWithTag("news-note").performTextInput("paani, baarish"); tap("I followed it today"); assertEquals(Followed(100, first.id, "paani, baarish"), n().days.single()); assertTrue(shows("That's enough for today")); assertTrue(shows("paani, baarish")); assertFalse(shows(News.tasks(NewsDay.NEW)[0].todo.en)); shot("rests")
        ui.onNodeWithText("Add this to today").assertIsNotEnabled()
        today = 101; go("asking"); go(News.PAGE); assertTrue(shows("Stories you follow")); tap("The flood in the north"); assertTrue(shows(News.tasks(NewsDay.NEW)[0].todo.en)); tap("I followed it today")
        today = 102; go("asking"); go(News.key(n().id)); assertTrue(shows(News.tasks(NewsDay.OTHER)[0].todo.en)); tap("I followed it today"); assertTrue(shows("You've followed it for 3 days")); assertTrue(News.key(n().id) in store.finished); shot("followed")
        tap("Talk about this story together"); assertEquals("The flood in the north", store.tales.values.single().text); assertTrue(shows("The flood in the north"))
        go(News.key(n().id)); tap("I've finished with this story"); assertTrue(n().over); assertFalse(shows("Find it here")); tap("It's in the news again"); assertFalse(n().over)
        tap("Remove"); assertEquals(1, store.news.size, "asked first"); tap("Tap again to remove it"); assertTrue(store.news.isEmpty())
    }

    @Test fun aTabletHasRoomForIt() { size = 1280 to 800; store.news(NewsStory("1", "The cup final", "match", 1, listOf(Followed(98, "jang", "jeet, haar")))); mount(); go(News.key("1")); assertTrue(shows("jeet, haar")); shot("tablet") }
}
