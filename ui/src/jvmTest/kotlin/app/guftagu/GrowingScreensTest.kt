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

/** "Am I still growing?": what is asked, and what an answer leads to. */
class GrowingScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 200L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 4, phase = 6, teacher = false, urduOnly = false) } }
    private var asked by mutableStateOf<String?>(null)
    private val title = "Am I still growing?"

    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(400.dp, 1000.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { Env(language.content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { f -> f() }, it) }
        } } } }
        ui.waitForIdle()
    }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction() and isEnabled()).onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(300, it.width), minOf(750, it.height)) }, "png", File(dir, "growing-$name.png")) }

    @Test fun todayAsksAndBothYesIsEnough() {
        mount(); assertTrue(shows(title)); tap(title); assertTrue(shows(Follows.AMONG.ask)); shot("ask"); tap("Yes"); assertTrue(shows(Growing.HEARS)); tap("Yes")
        assertTrue(shows("Yes, you're still growing.")); assertFalse(shows("What would help you follow more") || shows("Where you could hear more")); shot("yes"); assertEquals(Grown(today, Follows.AMONG, true), store.grown)
        tap("Finish"); assertFalse(shows(title), "not again for three months"); assertEquals(6, store.settings.effectivePhase)
    }

    @Test fun aNoLeadsBackToWhatHelps() {
        mount(); asked = Growing.PAGE; ui.waitForIdle(); tap("Not yet"); assertTrue(shows(Follows.LIFE.ask)); tap("Not yet"); tap("Yes"); tap("No"); shot("help")
        assertTrue(shows("These come from “Deep life sharing”")); assertTrue(shows("Ask someone about their life") && shows("Making room in the week")); assertFalse(shows("Level "))
        tap("See everything there"); assertTrue(shows("Level 4: Deep life sharing")); assertEquals(6, store.settings.effectivePhase)
        asked = "day"; ui.waitForIdle(); asked = Growing.PAGE; ui.waitForIdle(); assertTrue(shows("What would help you follow more"), "the last answer is there to come back to"); tap("Answer again"); assertTrue(shows(Follows.AMONG.ask))
    }
}
