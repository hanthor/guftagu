package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.*
import okio.Path.Companion.toOkioPath

/** Going from page to page, as both phones do it. Pictures land in build/screens. */
@OptIn(ExperimentalTestApi::class)
class NavigationTest {
    private val app = File(System.getProperty("app"))
    private val font = { name: String -> app.resolve("res/font/$name.ttf") }
    private val fonts = Fonts(FontFamily(Font(font("noto_nastaliq"))), FontFamily(Font(font("mukta")), Font(font("mukta_bold"), FontWeight.Bold)))
    private val content = Content { app.resolve("assets/languages/ur/$it").readText() }
    private val store = Store(null, { 20810 }) {}
    private val words = Words(app.resolve("assets/languages/ur/urdu.txt").readText())
    private val dictionary = lazy { Dictionary(app.resolve("assets/languages/ur/dictionary/words.tsv").readText()) }
    private val packs = Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }
    private var asked by mutableStateOf<String?>(null)
    private lateinit var env: Env

    private fun welcomed() = store.update { it.copy(level = 2, welcomed = true) }

    private fun ComposeUiTest.show(dark: Boolean = false, scale: Float = 1f, nudges: (@Composable (Env) -> Unit)? = null, phone: Phone = FakePhone()) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, scale)) { Box(Modifier.requiredSize(360.dp, 640.dp).testTag("screen")) {
            Practice(words, fonts, asked, { asked = null }, nudges, dark) { back ->
                Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, phone, dictionary, { it() }, back).also { env = it }
            }
        } }
    }
    private fun ComposeUiTest.has(text: String) = onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeUiTest.tap(text: String) { val match = hasText(text, substring = true) and hasClickAction(); if (onAllNodes(match).fetchSemanticsNodes().isEmpty()) openSettings(); onAllNodes(match).onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle() }
    private fun ComposeUiTest.back() { onNodeWithContentDescription("Back").performClick(); waitForIdle() }
    /** One of the four at the bottom, which are the last on the page with their names. */
    private fun ComposeUiTest.tab(name: String) { onAllNodes(hasText(name) and hasClickAction()).onLast().performClick(); waitForIdle(); if (name == "You") openSettings() }
    /** Settings on You are shut until asked for. */
    private fun ComposeUiTest.openSettings() { val shut = onAllNodesWithTag("fold_shut"); if (shut.fetchSemanticsNodes().isNotEmpty()) { shut.onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle() } }

    @Test fun `someone new is welcomed and then comes home`() = runComposeUiTest {
        show()
        assertTrue(has("Where on the Hindi–Urdu spectrum?")); assertFalse(has("Namaste!"))
        tap("Next"); tap("Next"); tap("Level 4: Deep life sharing"); tap("Next"); tap("Next"); tap("Start")
        assertTrue(store.settings.welcomed); assertEquals(4, store.settings.effectivePhase); assertTrue(has("Namaste!"))
    }

    @Test fun `each tab opens`() = runComposeUiTest {
        welcomed(); show(); assertTrue(has("Namaste!"))
        tab("Library"); assertEquals(1, env.tab); assertTrue(has("Real voices"))
        tab("Practise"); assertEquals(2, env.tab); assertTrue(has("Conversations"))
        tab("You"); assertEquals(3, env.tab); assertTrue(has("Days in a row"))
        tab("Today"); assertEquals(0, env.tab); assertTrue(has("Namaste!"))
    }

    /** Opens a page from where [from] leads and goes back, which must lead to the same place. */
    private fun visit(there: String, here: String, from: ComposeUiTest.() -> Unit) = runComposeUiTest {
        welcomed(); show(); from()
        assertTrue(has(there), "\"$there\" isn't on the page"); assertFalse(has(here), "\"$here\" is still there")
        back(); assertTrue(has(here), "back didn't lead to \"$here\"")
    }

    @Test fun `recall and back`() = visit("Show meaning", "Namaste!") { tap("Recall") }
    @Test fun `a conversation and back`() = visit("Show replies", content.dialogues[1].title) { tab("Practise"); tap("Conversations"); tap(content.dialogues[0].title) }
    @Test fun `a story and back`() = visit("Check my understanding", content.stories[1].title) { tab("Library"); tap("Stories"); tap(content.stories[0].title) }
    @Test fun `a script lesson and back`() = visit("Start reading", "All the letters") { tab("Practise"); tap("Learn to read"); tap("1. ") }
    @Test fun `speaking at length and back`() = visit("Start round 1", "Tell the same story three times") { tab("Practise"); tap("Speaking"); tap("Things to talk about"); tap(content.topics[0].line.en) }
    @Test fun `a subject you know well and back`() = visit("Hear people explain it", "Subjects you know well") { tab("Practise"); tap("Speaking"); tap("Things to talk about"); tap(content.subjects.first { it.id == "rivers" }.title.en) }
    @Test fun `telling about the day and back`() = visit("A minute or two is enough", "Things to talk about") { tab("Practise"); tap("Speaking"); tap("Start talking") }
    @Test fun `a page of the Library and back`() = visit("In any script, or in English", "Real voices") { tab("Library"); onAllNodes(hasClickAction()).onFirst().performClick(); waitForIdle() }
    @Test fun `the questions from Progress and back`() = visit("Where on the Hindi–Urdu spectrum?", "Days in a row") { tab("You"); tap("Level, reading, place and interests") }

    @Test fun `each page returns to the one beneath, as it was left`() = runComposeUiTest {
        welcomed(); show()
        tap("Start today's practice"); assertTrue(has("Show meaning"))
        back(); assertTrue(has("Recall")); tap("Something else instead"); assertFalse(has("Recall"))
        tap("Begin"); assertFalse(has("Something else instead"))
        back(); assertTrue(has("Something else instead")); assertFalse(has("Recall"), "it forgot what was passed over")
        back(); assertTrue(has("Namaste!"))
        assertFalse(has("Recall"), "what they turned down stays away for the day")
    }

    @Test fun `a pack can be added from a file where nothing can be downloaded`() = visit("Add a pack from a file", "By theme") {
        tab("Library"); tap("Real voices"); tap("Get more recordings"); assertFalse(has("Whose voices do you want to hear?"))
    }

    @Test fun `a part of the Library is left with Back, with its tab, or for another tab`() = runComposeUiTest {
        welcomed(); show(); tab("Library")
        tap("Stories"); assertTrue(has("Longer stories")); back(); assertFalse(has("Longer stories")); assertTrue(has("Search words, voices and stories"))
        tap("Stories"); tab("Library"); assertTrue(has("Search words, voices and stories"))
        tap("Stories"); tab("Today"); assertTrue(has("Namaste!")); tab("Library"); assertTrue(has("Search words, voices and stories"))
    }

    @Test fun `a page asked for from outside opens on its own`() = runComposeUiTest {
        welcomed(); show(); tab("Library")
        asked = "talk:${content.dialogues[0].id}"; waitForIdle()
        assertTrue(has("Show replies")); assertNull(asked)
        asked = "progress"; waitForIdle(); assertTrue(has("Days in a row")); assertEquals(3, env.tab)
        asked = "profile"; waitForIdle(); assertTrue(has("Days in a row")); assertEquals(3, env.tab)
        asked = ""; waitForIdle(); assertTrue(has("Days in a row"))
    }

    @Test fun `reminders are offered only where there are any`() {
        val page: @Composable (Env) -> Unit = { Text("The reminders") }
        welcomed(); store.finish("story:khat")
        for (some in listOf(false, true)) runComposeUiTest {
            show(nudges = if (some) page else null)
            assertEquals(some, has("Shall I remind you?")); assertEquals(some, has("Choose reminders"))
            tab("You"); assertEquals(some, has("Reminders"))
            if (some) { tap("Reminders"); assertTrue(has("The reminders")) }
        }
    }

    @Test fun `the offer and the settings promise only what the phone sends`() {
        welcomed(); store.finish("story:khat")
        assertTrue(Nudge.PHRASE in Nudge.ON_IPHONE); assertFalse(Nudge.MESSAGE in Nudge.ON_IPHONE)
        for (kinds in listOf(Nudge.entries.toSet(), Nudge.ON_IPHONE, Nudge.ON_IPHONE - Nudge.PHRASE)) runComposeUiTest {
            store.update { it.copy(nudges = Nudges()) }
            show(nudges = { Text("The reminders") }, phone = FakePhone(kinds))
            val cards = Nudge.PHRASE in kinds
            val lines = Nudge.MESSAGE in kinds
            assertEquals(lines, has("phrase cards and lines to answer"))
            assertEquals(cards && !lines, has("A daily nudge, phrase cards, an evening word for your run of days"))
            assertEquals(!cards, has("A daily nudge, an evening word for your run of days"))
            // A backup from another phone may have on what this one doesn't send.
            store.update { it.copy(nudges = Nudges(message = true)) }
            tab("You"); assertTrue(has("Reminders")); assertEquals(lines, has("On")); assertEquals(!lines, has("Off"))
            store.update { it.copy(nudges = Nudges(phrases = 2)) }
            assertEquals(cards, has("On")); assertEquals(!cards, has("Off"))
            // The weekly summary alone is a reminder too.
            store.update { it.copy(nudges = Nudges(weekly = true)) }
            assertTrue(has("On")); assertFalse(has("Off"))
        }
    }

    @Test fun `phrase cards are chosen on the iPhone's reminders page`() = runComposeUiTest {
        var changes = 0
        welcomed()
        show(nudges = { RemindersPage(it, Allowed.GRANTED, { changes++ }, {}) }, phone = FakePhone(Nudge.ON_IPHONE))
        tab("You"); tap("Reminders")
        assertTrue(has("Phrase cards")); assertFalse(has("Times a day"))
        fun press(node: SemanticsNodeInteraction) { node.performScrollTo().performClick(); waitForIdle() }
        // The daily reminder's switch comes first. It is off, so the first stepper on the page is that of the cards.
        val cards = { onAllNodes(isToggleable())[1] }
        press(cards()); assertEquals(2, store.settings.nudges.phrases); assertTrue(has("Times a day")); assertEquals(1, changes)
        repeat(5) { press(onAllNodesWithContentDescription("More").onFirst()) }
        assertEquals(6, store.settings.nudges.phrases)
        repeat(6) { press(onAllNodesWithContentDescription("Less").onFirst()) }
        assertEquals(1, store.settings.nudges.phrases)
        press(cards()); assertEquals(0, store.settings.nudges.phrases); assertFalse(has("Times a day"))
    }

    @Test fun `it holds up with large text, light and dark`() = listOf(false, true).forEach { dark -> runComposeUiTest {
        welcomed(); show(dark, 1.5f)
        listOf("Today", "Library", "Practise", "You").forEach { name ->
            tab(name)
            val picture = onNodeWithTag("screen").captureToImage()
            ImageIO.write(picture.toAwtImage(), "png", File("build/screens/home-${name.lowercase()}-${if (dark) "dark" else "light"}.png").apply { parentFile.mkdirs() })
            val corner = picture.toPixelMap()[2, 2]
            assertEquals(dark, corner.red + corner.green + corner.blue < 1f, "the background of $name")
            val screen = onNodeWithTag("screen").getBoundsInRoot()
            listOf("Today", "Library", "Practise", "You").forEach { other ->
                val at = onAllNodes(hasText(other) and hasClickAction()).onLast().assertIsDisplayed().getUnclippedBoundsInRoot()
                assertTrue(at.left >= screen.left && at.right <= screen.right && at.bottom <= screen.bottom, "\"$other\" runs off the screen: $at")
            }
        }
    } }
}
