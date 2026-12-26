package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.*
import okio.Path.Companion.toOkioPath

/** UI checks for Pure Hindi zero-Nastaliq purity, the 6-phase Roadmap, and the offline PlacementCheck. */
@OptIn(ExperimentalTestApi::class)
class CurriculumScreensTest {
    private val app = File(System.getProperty("app"))
    private val font = { name: String -> app.resolve("res/font/$name.ttf") }
    private val fonts = Fonts(FontFamily(Font(font("noto_nastaliq"))), FontFamily(Font(font("mukta")), Font(font("mukta_bold"), FontWeight.Bold)))
    private val content = Content { app.resolve("assets/languages/ur/$it").readText() }
    private val words = Words(app.resolve("assets/languages/ur/urdu.txt").readText(), app.resolve("assets/languages/ur/hindi.txt").readText())
    private val dictionary = lazy { Dictionary(app.resolve("assets/languages/ur/dictionary/words.tsv").readText()) }
    private val packs = Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }
    private val store = Store(null, { 20810 }) {}
    private lateinit var env: Env

    private fun ComposeUiTest.show() = setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
            Box(Modifier.requiredSize(360.dp, 800.dp)) {
                Practice(words, fonts, null, {}, null, dark = false) { back ->
                    Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), dictionary, { it() }, back).also { env = it }
                }
            }
        }
    }

    private fun ComposeUiTest.tap(text: String) {
        onAllNodes(hasText(text, substring = true) and hasClickAction()).onFirst().run { runCatching { performScrollTo() }; performClick() }
        waitForIdle()
    }

    private fun ComposeUiTest.tab(name: String) {
        onAllNodes(hasText(name) and hasClickAction()).onLast().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.back() {
        onNodeWithContentDescription("Back").performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.assertNoNastaliq(where: String) {
        val arabic = Regex("[\\u0600-\\u06FF]")
        onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().forEach { t ->
                assertFalse(arabic.containsMatchIn(t.text), "Nastaliq leaked on $where: ${t.text}")
            }
        }
    }

    @Test fun `pure Hindi renders zero Nastaliq across Today, Library, StoryScreen, CourseScreen, and WordPage`() = runComposeUiTest {
        store.update { Settings().withSpectrum(0).withPhase(3).copy(welcomed = true) }
        show()
        assertNoNastaliq("Today")
        tab("Library"); assertNoNastaliq("Library")
        tap("Stories"); assertNoNastaliq("Library/Stories")
        tap(content.stories[0].title); assertNoNastaliq("StoryScreen")
        back(); back()
        tab("Today"); tap("Where you are"); assertNoNastaliq("PhaseScreen")
        tap("Open Phase 3 activities"); assertNoNastaliq("PhaseBuffetScreen P3")
        tap("Phase 1"); assertNoNastaliq("PhaseBuffetScreen P1")
        back()
        tap("By theme"); assertNoNastaliq("CourseScreen")
        tap(content.course[0].title); assertNoNastaliq("UnitScreen")
        env.ask(Asked(content.phrases.values.first().line, content.phrases.values.first().line))
        waitForIdle()
        assertNoNastaliq("WordPage")
    }

    @Test fun `Today is algorithmically curated and opens the Phase 3 activity buffet`() = runComposeUiTest {
        store.update { Settings().withSpectrum(2).withPhase(3).copy(welcomed = true) }
        show()
        assertTrue(onAllNodesWithText("Unit 1 of 13", substring = true).fetchSemanticsNodes().isEmpty())
        onNodeWithText("Activities for Phase 3", substring = true).assertExists()
        tap("Activities for Phase 3")
        onNodeWithText("Pick anything that fits this phase", substring = true).assertExists()
        onNodeWithText("New in Phase 3", substring = true).assertExists()
        onNodeWithText("Keep using from Phases 1–2", substring = true).assertExists()
        onNodeWithText("Practise with someone", substring = true).assertExists()
        Phase.entries.forEach { p ->
            assertTrue(onAllNodesWithText("Phase ${p.number}").fetchSemanticsNodes().isNotEmpty(), "Missing Phase ${p.number} chip")
        }
        val bad = Regex("\\b(hours?|fluency|fluent)\\b", RegexOption.IGNORE_CASE)
        onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().forEach { t ->
                assertFalse(bad.containsMatchIn(t.text), "Forbidden P1 text on PhaseBuffetScreen: ${t.text}")
            }
        }
        tap("Phase 1")
        onNodeWithText("Videos for beginners", substring = true).assertExists()
        assertTrue(onAllNodesWithText("Keep using from Phases", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(onAllNodesWithText("Real voices", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test fun `PhaseScreen shows all six phases, pin and unpin, listenOnly toggle, and zero hour claims`() = runComposeUiTest {
        store.update { Settings().withSpectrum(2).withPhase(3).copy(welcomed = true) }
        show()
        tap("Where you are")
        Phase.entries.forEach { p ->
            assertTrue(onAllNodesWithText(p.title, substring = true).fetchSemanticsNodes().isNotEmpty(), "Missing title ${p.title}")
            assertTrue(onAllNodesWithText("Phase ${p.number}: ${p.title}", substring = true).fetchSemanticsNodes().isNotEmpty(), "Missing Phase ${p.number}")
        }
        val bad = Regex("\\b(hours?|fluency|fluent)\\b", RegexOption.IGNORE_CASE)
        onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().forEach { t ->
                assertFalse(bad.containsMatchIn(t.text), "Forbidden P1 text on PhaseScreen: ${t.text}")
            }
        }
        onNodeWithText("No app replaces real people", substring = true).assertExists()

        // Toggle listenOnly
        onAllNodes(isToggleable()).onFirst().performScrollTo().performClick(); waitForIdle()
        assertTrue(store.settings.listenOnly)

        // Manual pin & unpin
        tap("Jump to this phase")
        assertTrue(store.settings.phasePinned)
        tap("Let the app move you up automatically")
        assertFalse(store.settings.phasePinned)
    }

    @Test fun `PlacementScreen completes without touching finished or heard`() = runComposeUiTest {
        store.update { Settings().withSpectrum(2).withPhase(3).copy(welcomed = true) }
        show()
        tab("Progress")
        tap("Check by ear (2–3 min)")
        // Probe B (order): answer right & Too easy -> Probe C (khana): answer right & Too easy -> Phase 4
        val orderQ = PlacementCheck.clip(content, PlacementCheck.PROBES[1]).questions.first().options[0]
        tap(orderQ); tap("Too easy"); tap("Next")
        val khanaQ = PlacementCheck.clip(content, PlacementCheck.PROBES[2]).questions.first().options[0]
        tap(khanaQ); tap("Too easy"); tap("Next")
        onNodeWithText("We recommend Phase 4:", substring = true).assertExists()
        tap("Start at Phase 4")
        assertEquals(4, store.settings.effectivePhase)
        assertTrue(store.settings.placed)
        assertTrue(store.finished.isEmpty())
        assertTrue(store.heard.isEmpty())
    }
}
