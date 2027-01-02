package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.*
import okio.FileSystem
import okio.IOException
import okio.Path.Companion.toPath
import okio.SYSTEM
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSTemporaryDirectory

/** Read once for all the tests. build.gradle.kts says where the app's files are. */
private object Files {
    private val app = assertNotNull(NSProcessInfo.processInfo.environment["APP"] as? String, "APP should be the path of app/src/main").toPath()
    private fun bytes(name: String) = FileSystem.SYSTEM.read(app / name) { readByteArray() }
    private fun text(name: String) = bytes("assets/${Language.folder()}/$name").decodeToString()
    private fun font(name: String, weight: FontWeight = FontWeight.Normal) = Font(name, bytes("res/font/$name.ttf"), weight)
    val content = Content { text(it) }
    val words = Words(text("urdu.txt"))
    val dictionary = lazy { Dictionary(text("dictionary/words.tsv")) }
    val fonts = Fonts(FontFamily(font("noto_nastaliq")), FontFamily(font("mukta"), font("mukta_bold", FontWeight.Bold)))
    val noPacks = NSTemporaryDirectory().toPath() / "guftagu-no-packs"
}

/** The shared screens on an iPhone, as NavigationTest goes through them on the JVM. The Back button is pressed; iosApp/iosAppUITests swipes from the edge in the app itself. */
@OptIn(ExperimentalTestApi::class)
class PracticeIosTest {
    private val content = Files.content
    private val store = Store(null, { 20810 }) {}
    private val packs = Packs(Files.noPacks) { throw IOException("offline") }
    private val tabs = listOf("Today", "Library", "Practise", "You")
    private lateinit var env: Env

    private fun welcomed() = store.update { it.copy(level = 2, welcomed = true) }

    private fun ComposeUiTest.show(dark: Boolean = false, scale: Float = 1f) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, scale)) { Box(Modifier.requiredSize(360.dp, 640.dp).testTag("screen")) {
                Practice(Files.words, Files.fonts, null, {}, null, dark) { back ->
                    Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), Files.dictionary, { it() }, back).also { env = it }
                }
            } }
        }
        // On the main thread, where these tests run, setContent doesn't wait.
        waitForIdle()
    }
    private fun ComposeUiTest.has(text: String) = onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.tap(text: String) { val match = hasText(text, substring = true) and hasClickAction(); if (onAllNodes(match).fetchSemanticsNodes().isEmpty()) openSettings(); onAllNodes(match).onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle() }
    private fun ComposeUiTest.openSettings() { val shut = onAllNodesWithTag("fold_shut"); if (shut.fetchSemanticsNodes().isNotEmpty()) { shut.onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle() } }
    private fun ComposeUiTest.back() { onNodeWithContentDescription("Back").performClick(); waitForIdle() }
    /** One of the four at the bottom, which are the last on the page with their names. */
    private fun ComposeUiTest.tab(name: String) { onAllNodes(hasText(name) and hasClickAction()).onLast().performClick(); waitForIdle() }

    @Test fun someoneNewIsWelcomedAndThenComesHome() = runComposeUiTest {
        show()
        assertTrue(has("Where on the Hindi–Urdu spectrum?")); assertFalse(has("Namaste!"))
        tap("Next"); tap("Next"); tap("Level 4: Deep life sharing"); tap("Next"); tap("Next"); tap("Start")
        assertTrue(store.settings.welcomed); assertEquals(4, store.settings.effectivePhase); assertTrue(has("Namaste!"))
    }

    @Test fun eachTabOpens() = runComposeUiTest {
        welcomed(); show(); assertTrue(has("Namaste!"))
        for ((name, there) in listOf("Library" to "Real voices", "Practise" to "Conversations", "You" to "Days in a row", "Today" to "Namaste!")) {
            tab(name); assertEquals(tabs.indexOf(name), env.tab); assertTrue(has(there), "\"$there\" isn't on $name")
        }
    }

    /** Opens a page from where [from] leads and goes back, which must lead to the same place. */
    private fun visit(there: String, here: String, from: ComposeUiTest.() -> Unit) = runComposeUiTest {
        welcomed(); show(); from(); val tab = env.tab
        assertTrue(has(there), "\"$there\" isn't on the page"); assertFalse(has(here), "\"$here\" is still there")
        back(); assertTrue(has(here), "back didn't lead to \"$here\""); assertFalse(has(there), "\"$there\" is still there"); assertEquals(tab, env.tab)
    }

    @Test fun recallAndBack() = visit("Show meaning", "Namaste!") { tap("Recall") }
    @Test fun aConversationAndBack() = visit("Show replies", content.dialogues[1].title) { tab("Practise"); tap("Conversations"); tap(content.dialogues[0].title) }
    @Test fun aStoryAndBack() = visit("Check my understanding", content.stories[1].title) { tab("Library"); tap("Stories"); tap(content.stories[0].title) }
    @Test fun aScriptLessonAndBack() = visit("Start reading", "All the letters") { tab("Practise"); tap("Learn to read"); tap("1. ") }
    @Test fun speakingAtLengthAndBack() = visit("Start round 1", "Tell the same story three times") { tab("Practise"); tap("Speaking"); tap("Things to talk about"); tap(content.topics[0].line.en) }
    @Test fun tellingAboutTheDayAndBack() = visit("A minute or two is enough", "Things to talk about") { tab("Practise"); tap("Speaking"); tap("Start talking") }

    @Test fun aCardIsAnsweredAndRemembered() = runComposeUiTest {
        welcomed(); show(); tap("Recall"); assertEquals(0, store.memory.size)
        tap("Show meaning"); tap("Good")
        assertEquals(1, store.memory.size); assertEquals(1, store.log().reviews)
    }

    private fun ComposeUiTest.assertBackground(dark: Boolean, page: String) {
        val corner = onNodeWithTag("screen").captureToImage().toPixelMap()[2, 2]
        assertEquals(1f, corner.alpha, "nothing is drawn on $page"); assertEquals(dark, corner.red + corner.green + corner.blue < 1f, "the background of $page")
    }
    private fun ComposeUiTest.assertInside(what: SemanticsNodeInteraction, name: String) {
        val screen = onNodeWithTag("screen").getBoundsInRoot(); val at = what.assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(at.left >= screen.left && at.right <= screen.right && at.top >= screen.top && at.bottom <= screen.bottom, "\"$name\" runs off the screen: $at")
    }

    /** On a small screen, with text half as large again. */
    private fun holdsUp(dark: Boolean) = runComposeUiTest {
        welcomed(); show(dark, 1.5f)
        for (name in tabs) {
            tab(name); assertBackground(dark, name)
            for (other in tabs) assertInside(onAllNodes(hasText(other) and hasClickAction()).onLast(), other)
        }
        tab("Today"); tap("Recall"); assertBackground(dark, "Recall")
        assertInside(onNode(hasText("Show meaning") and hasClickAction()), "Show meaning")
        tap("Show meaning"); assertTrue(has("Good"))
    }
    @Test fun itHoldsUpWithLargeTextInTheLight() = holdsUp(false)
    @Test fun itHoldsUpWithLargeTextInTheDark() = holdsUp(true)
}
