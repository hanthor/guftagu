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

/** Somebody comes back after a long break: what they can still follow, where they start, and six sessions. */
class ComebackScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 20_000L
    /** At level 4 when they stopped, sixty days ago. */
    private val store = Store(null, { today }) {}.apply {
        update { it.withPhase(4).copy(welcomed = true, teacher = false) }
        repeat(8) { finish("story:khat"); today++ }; today += 60
    }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)
    private val clips = object : Playing by NoClips { override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) = onEnd() }

    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null, dark = false) { Env(language.content, store, Mute, Deaf, NoTape, clips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, it) }
        } } } }
        ui.waitForIdle()
    }
    private fun press(m: SemanticsMatcher) { ui.onAllNodes(m and hasClickAction() and isEnabled()).onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun tap(text: String) = press(hasText(text, substring = true) or hasContentDescription(text))
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "comeback-$name.png")) }

    @Test fun todayAsksAndTheSessionsFollow() {
        mount(); assertTrue(shows("It's been a while")); shot("today"); tap("Let's see")
        ui.onNode(hasText("Check by ear") and hasClickAction()).assertIsNotEnabled(); assertFalse(shows("Go on without the check")); tap(Phase.of(2).canDo); shot("still")
        // Without the check they start where they say.
        tap("Go on without the check"); assertFalse(shows("Here's a good starting place")); assertTrue(shows("nothing you did is lost") && shows("Sounding fluent can hide a small vocabulary") && shows("Start at Level 4, where I was")); shot("start")
        assertEquals(4, store.settings.effectivePhase, "nothing moves before they choose"); tap("Start at Level 2"); assertEquals(2, store.settings.effectivePhase); assertTrue("story:khat" in store.finished)
        assertTrue(shows("This is session 1 of 6")); listOf("Remember", "Take in", "Use it").forEach { assertTrue(shows(it), it) }; shot("session")
        // What is opened from here and finished is ticked when they come back.
        tap("Begin"); assertFalse(shows("This is session 1 of 6")); store.finish(Comeback.parts(store.restart!!, Tally(language.content, emptyList(), store))[0].page); tap("Back"); assertEquals(1, store.restart!!.did.size); assertTrue(shows("Continue")); shot("one-done")
        repeat(2) { tap("I've done this") }; assertTrue(shows("Session 1 is done") && shows("This is session 2 of 6")); shot("next")
        repeat(5) { tap("I've done this"); tap("Leave the rest and end it here") }; assertTrue(shows("You're going again")); shot("over")
        tap("Back to today"); assertFalse(shows("It's been a while") || shows("Getting going again"))
    }

    @Test fun theCheckMayMoveThemFromWhatTheySaid() {
        mount(); tap("Let's see"); tap(Phase.of(4).canDo); tap("Check by ear"); assertTrue(shows("Stop the check")); shot("check")
        // Nothing is heard well enough, all the way down.
        tap("Stop the check"); assertTrue(shows("What can you still follow?")); assertNull(store.restart); assertEquals(4, store.settings.effectivePhase)
    }

    @Test fun somebodyWhoWouldRatherGoOnIsLeftAlone() {
        mount(); tap("Not now"); assertFalse(shows("It's been a while")); tap("Where you are"); tap(Comeback.TITLE); assertTrue(shows("What can you still follow?"))
    }
}
