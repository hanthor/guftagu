package app.guftagu

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The short check before moving up, from Today to the next level. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class LevelCheckScreenTest {
    @get:Rule val ui = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>() as GuftaguApp
    private var day = 20500L

    @Before fun start() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }; app.today = { day }
        app.store.update { it.copy(welcomed = true, level = 1, phase = 1, teacher = false) }
    }
    @After fun close() { scenario.close() }

    private fun readyToMoveUp(urdu: Boolean = false) {
        if (urdu) app.store.update { it.copy(urduOnly = true) }
        app.content.books.forEach { app.store.finish("book:${it.id}") }
        repeat(PhaseEngine.FIRST_DAYS) { app.store.finish("watch:${app.content.watch[it].video}"); day++ }
        app.store.addListening(PhaseEngine.FIRST_LISTENING)
        PhaseEngine.status(app.content, emptyList(), app.store, record = true); day++
        scenario = ActivityScenario.launch(MainActivity::class.java); ui.waitForIdle()
    }
    private fun tap(k: String) { val n = ui.onAllNodes(hasText(k) and hasClickAction()).onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun shot(name: String) {
        ui.waitForIdle(); val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last()
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); scenario.onActivity { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("check-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (app.store.settings.urduOnly) ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).forEach { assertFalse("$name shows \"$it\"", Regex("[A-Za-z{}]").containsMatchIn(it)) } }
    }
    /** Taps the first picture ten times over: about a quarter right, so not enough. */
    private fun answerAll(picture: String, next: String) = repeat(LevelCheck.ROUNDS) {
        ui.onAllNodes(hasContentDescription(picture) and hasClickAction()).onFirst().performScrollTo().performClick(); ui.waitForIdle(); tap(next)
    }

    @Test fun missingItKeepsTheLevelAndHoldsTheOffer() {
        readyToMoveUp(); tap("Take the short check"); shot("round"); answerAll("Picture 1", "Next"); shot("result")
        tap("Back to today")
        assertEquals(1, app.store.settings.effectivePhase)
        assertTrue(ui.onAllNodesWithText("Take the short check").fetchSemanticsNodes().isEmpty())
    }

    @Test fun inUrduOnlyNothingIsInEnglish() {
        readyToMoveUp(urdu = true); shot("urdu-today"); tap("छोटी सी जाँच कीजिए"); shot("urdu-round")
    }
}
