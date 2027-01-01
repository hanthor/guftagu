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

/** UI checks for Pure Hindi zero-Nastaliq purity and the 6-phase Roadmap. */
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
        if (name == "You") openSettings()
    }

    /** Settings on You are shut until asked for. */
    private fun ComposeUiTest.openSettings() { val shut = onAllNodesWithTag("fold_shut"); if (shut.fetchSemanticsNodes().isNotEmpty()) { shut.onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle() } }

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
        env.ask(Asked(content.phrases.values.first().line, content.phrases.values.first().line))
        waitForIdle()
        assertNoNastaliq("WordPage")
    }

    @Test fun `Today is three steps under the level it is chosen for`() = runComposeUiTest {
        store.update { Settings().withSpectrum(2).withPhase(3).copy(welcomed = true) }
        show()
        assertTrue(onAllNodesWithText("Unit 1 of 13", substring = true).fetchSemanticsNodes().isEmpty())
        onNodeWithText("Level 3 of 6", substring = true).assertExists()
        onNodeWithText("Remember").assertExists()
        onNodeWithText("Take in").assertExists()
        assertTrue(onAllNodesWithText("Activities for", substring = true).fetchSemanticsNodes().isEmpty())
    }

    private fun ComposeUiTest.has(text: String) = onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun `each level's page lists its activities in order, with what is done and what comes next`() = runComposeUiTest {
        store.update { Settings().withSpectrum(2).withPhase(1).copy(welcomed = true) }
        content.pointing.take(3).forEach { store.finish(it.key) }
        show(); tap("Where you are"); tap("See the activities")
        val road = Road.of(1, Tally(content, emptyList(), store)); val names = road.map { it.step.title }
        val at = names.map { n -> onAllNodes(hasText(n) and hasClickAction()).onFirst().fetchSemanticsNode().positionInRoot.y }
        assertEquals(at.sorted(), at); assertTrue(has("Finished: 3 of 12")); assertTrue(has("With a guide")); assertFalse(has("Take the short check"))
        onNode(hasText("Next") and hasText("Hear it and do it")).assertExists()
        // An earlier or a later level is a tap away, and so is what is in it.
        tap("Level 2"); assertTrue(has("Old tales")); assertFalse(has("Next")); tap("Old tales"); assertTrue(has(content.fables[0].title)); back(); assertTrue(has("Role-plays for two"))
    }

    @Test fun `every activity on the way opens a page`() = runComposeUiTest {
        store.update { Settings().withSpectrum(2).withPhase(1).copy(welcomed = true) }
        show(); tap("Where you are"); tap("See the activities")
        val tally = Tally(content, emptyList(), store)
        // This phone can't record or pair, so it has no page for recordings.
        Road.ALL.filter { it.page(tally) != RECORDINGS }.map { it.phase to it }.distinctBy { it.second.page(tally) }.groupBy({ it.first }, { it.second }).forEach { (level, steps) ->
            if (level > 1) tap("Level $level")
            steps.forEach { step ->
                tap(step.title); assertFalse(has("Other levels"), "${step.title} opens nothing"); back(); assertTrue(has("Other levels"), step.title)
            }
        }
    }

    @Test fun `whoever has no helper finds what stands in for one, and the way back`() = runComposeUiTest {
        store.update { Settings().withSpectrum(2).withPhase(1).copy(welcomed = true) }
        show(); tap("Where you are"); tap("See the activities"); assertFalse(has("Learning on your own"))
        store.update { it.copy(alone = true) }; waitForIdle(); tap("Learning on your own"); assertTrue(has("In place of a guide")); tap("See the activities"); assertTrue(has("First words, one at a time"))
    }

    @Test fun `the end of a level offers the check and forces nothing`() = runComposeUiTest {
        store.update { Settings().withSpectrum(2).withPhase(6).copy(welcomed = true) }
        // The last level has no check, and the fifth has one only for whoever is in it.
        (content.shows.map { "show:${it.id}" } + content.clips.map { "clip:${it.id}" } + (0..5).map { "say:$it" } + "sprint:work" + Growing.PAGE).forEach(store::finish)
        show(); tap("Where you are"); tap("See the activities"); assertTrue(has("You've done what's here to do alone.")); assertFalse(has("Take the short check"))
        store.update { it.withPhase(1) }; TradeKind.entries.forEach { store.finish("${Market.KEY}:${it.id}") }; content.run { pointing.map { it.key } + routines.map { it.key } + boards.map { it.key } + maps.map { it.key } + structuredInput.map { "si:${it.id}" } + watch.map { "watch:${it.video}" } + books.map { "book:${it.id}" } + phonemes.map { "phonemes:${it.id}" } + strips.map { "strip:${it.id}" } + When.SETS.map { it.key } }.forEach(store::finish)
        // What counts by days is kept under the name of its page, so a new activity of that kind is in here by itself.
        val daily = Tally(content, emptyList(), store).let { tally -> Road.ALL.filter { it.phase == 1 && it.needed }.map { it.page(tally) } }.toSet()
        daily.forEach(store::finish); waitForIdle(); tap("Level 1"); assertFalse(has("You've done what's here"))
        for (ago in 1..2) store.days[store.day() - ago] = DayLog(done = daily); waitForIdle()
        assertTrue(has("You've done what's here to do alone.")); assertTrue(has("Take the short check"))
        tap("Stay here a bit longer"); assertFalse(has("Take the short check")); assertEquals(1, store.settings.effectivePhase); assertTrue(has("First words, one at a time"))
        back(); back(); back(); tab("Today"); assertFalse(has("You're ready for Level 2"))
    }

    @Test fun `PhaseScreen shows all six phases, pin and unpin, listenOnly toggle, and zero hour claims`() = runComposeUiTest {
        store.update { Settings().withSpectrum(2).withPhase(3).copy(welcomed = true) }
        show()
        tap("Where you are")
        Phase.entries.forEach { p ->
            assertTrue(onAllNodesWithText(p.title, substring = true).fetchSemanticsNodes().isNotEmpty(), "Missing title ${p.title}")
            assertTrue(onAllNodesWithText("Level ${p.number}: ${p.title}", substring = true).fetchSemanticsNodes().isNotEmpty(), "Missing Level ${p.number}")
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
        tap("Jump to this level")
        assertTrue(store.settings.phasePinned)
        tap("Let the app move you up automatically")
        assertFalse(store.settings.phasePinned)
    }
}
