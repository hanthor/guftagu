package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.*
import okio.Path.Companion.toOkioPath

/** The checks before moving up from levels 3, 4 and 5, and the same ones for a newcomer. */
@OptIn(ExperimentalTestApi::class)
class LevelChecksScreenTest {
    private val app = File(System.getProperty("app"))
    private val font = { name: String -> app.resolve("res/font/$name.ttf") }
    private val fonts = Fonts(FontFamily(Font(font("noto_nastaliq"))), FontFamily(Font(font("mukta")), Font(font("mukta_bold"), FontWeight.Bold)))
    private val content = Content { app.resolve("assets/languages/ur/$it").readText() }
    private val words = Words(app.resolve("assets/languages/ur/urdu.txt").readText(), app.resolve("assets/languages/ur/hindi.txt").readText())
    private val packs = Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }
    private val store = Store(null, { 20810 }) {}
    /** Every recording is over as soon as it starts. */
    private val clips = object : Playing by NoClips { override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) = onEnd() }
    private val tape = object : Recording by NoTape {
        override var recording by mutableStateOf(false); var kept = false
        override fun record(name: String) = true.also { recording = true; kept = true }
        override fun stopRecording() = recording.also { recording = false }
        override fun stop() { recording = false }
        override fun delete(name: String) { kept = false }
    }

    private fun ComposeUiTest.show(level: Int, set: (Settings) -> Settings = { it }) {
        store.update { set(Settings().withSpectrum(2).withPhase(level).copy(welcomed = true)) }
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                Box(Modifier.requiredSize(360.dp, 800.dp)) {
                    Practice(words, fonts, null, {}, null, dark = false) { back ->
                        Env(content, store, Mute, Deaf, tape, clips, NoDownloads, packs, NoPost, FakePhone(), lazy { Dictionary("") }, { it() }, back)
                    }
                }
            }
        }
        tap("Where you are")
    }
    private fun ComposeUiTest.tap(text: String) {
        onAllNodes(hasText(text, substring = true) and hasClickAction() and isEnabled()).onFirst().run { runCatching { performScrollTo() }; performClick() }
        waitForIdle()
    }
    private fun ComposeUiTest.sees(text: String) = onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private val used get() = content.clips.first { "checked:${it.id}" in store.passed }
    private fun ComposeUiTest.answer(right: Boolean = true) { val c = used; c.questions.forEach { tap(it.options[if (right) 0 else 1]) }; tap("Next") }

    /** Leaving level 3 up to the questions, looking at the words of the first [look] lines. */
    private fun ComposeUiTest.story(look: Int) {
        assertFalse(sees(used.segments[0].line.en), "the words show before it is heard")
        onNodeWithText("Go over it").assertIsNotEnabled()
        tap("Play"); tap("Go over it")
        repeat(look) { tap("Show me the words") }
        tap("Hear it all again"); tap("Play"); tap("Answer the questions")
    }

    @Test fun `a story followed and told back moves them up from level 3`() = runComposeUiTest {
        show(3); tap("Take the short check"); story(look = 1); answer()
        tap("Record"); assertTrue(tape.kept); tap("Stop"); tap("I've told it")
        assertTrue(sees("Hear yourself"))
        val ticks = onAllNodes(isToggleable()); repeat(used.segments.size) { ticks[it].performScrollTo().performClick(); waitForIdle() }
        tap("Next"); assertTrue(sees("You're ready for Level 4")); assertFalse(tape.kept, "the recording is gone")
        tap("Move up"); assertEquals(4, store.settings.effectivePhase); assertTrue(store.finished.isEmpty() && store.heard.isEmpty())
    }

    @Test fun `not telling it back keeps the level and holds the check for a week`() = runComposeUiTest {
        show(3); tap("Take the short check"); story(look = 0); answer(); tap("I've told it"); tap("Next")
        assertTrue(sees("telling it back is still hard")); tap("Back to today")
        assertEquals(3, store.settings.effectivePhase); assertTrue(PhaseEngine.snoozed(store, 4)); assertFalse(sees("Take the short check"))
    }

    @Test fun `needing the words for most lines is too early`() = runComposeUiTest {
        show(3); tap("Take the short check"); story(look = used.segments.size); answer()
        assertTrue(sees("You needed the words for much of it"))
    }

    @Test fun `someone who only listens is not asked to tell it`() = runComposeUiTest {
        show(3) { it.copy(listenOnly = true) }; tap("Take the short check"); story(look = 0); answer()
        assertTrue(sees("You're ready for Level 4"))
    }

    @Test fun `two speakers after a little help from level 4, and at once from level 5`() = runComposeUiTest {
        show(4); tap("Take the short check"); assertTrue(sees("Two people are talking")); story(look = 2); answer(); tap("Move up")
        assertEquals(5, store.settings.effectivePhase)
        tap("Take the short check"); tap("Play"); assertFalse(sees("Go over it")); tap("Answer the questions"); answer(right = false)
        assertTrue(sees("Not yet.")); tap("Back to today"); assertEquals(5, store.settings.effectivePhase)
    }

    @Test fun `a newcomer is placed by the same checks`() = runComposeUiTest {
        show(4) { it.copy(listenOnly = true) }; tap("Check by ear")
        story(look = 0); answer()
        // On to two speakers, which they miss.
        assertTrue(sees("Two people are talking")); tap("Play"); tap("Go over it"); tap("Hear it all again"); tap("Play"); tap("Answer the questions")
        content.clips.first { it.id == "mol" }.questions.forEach { tap(it.options[1]) }; tap("Next")
        assertTrue(sees("We recommend Level 4")); tap("Start at Level 4")
        assertTrue(store.settings.placed && store.finished.isEmpty() && store.heard.isEmpty())
    }
}
