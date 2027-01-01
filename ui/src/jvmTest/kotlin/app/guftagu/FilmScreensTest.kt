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

/** Films and serials, one scene at a time with a helper. */
class FilmScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 5, teacher = false) } }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)

    private fun env(back: () -> Unit = {}) = Env(language.content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back)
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
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "film-$name.png")) }

    private fun last(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }

    @Test fun aFilmIsSeenSceneByScene() {
        mount(); go(Films.PAGE); FilmStep.entries.forEach { assertTrue(shows(it.label), it.label) }; Films.all.forEach { assertTrue(shows(it.about.en), it.id) }; shot("list")
        val f = Films.find("juice")!!; tap(f.title.en); assertTrue(shows("2017 · Short film · 15 minutes")); assertTrue(shows("YouTube · Free to watch")); assertTrue(shows(f.scenes[0].title.en)); assertFalse(shows(f.scenes[1].title.en), "not given away"); shot("film")
        last("Next: ${f.scenes[0].title.en}"); for (l in listOf(f.scenes[0].look, f.scenes[0].hear, f.scenes[0].why) + FilmStep.entries.flatMap { Films.say(it) }) assertTrue(shows(l.hi), l.en); shot("scene")
        tap("Finished with this scene"); assertTrue(f.key(0) in store.finished); assertTrue(shows(f.scenes[1].title.en)); assertFalse(shows(f.scenes[2].title.en))
        for (n in 1..2) { last("Next: ${f.scenes[n].title.en}"); tap("Finished with this scene") }
        last("Next: When you've seen it all"); f.whole.forEach { assertTrue(shows(it.hi)) }; tap("Finish"); assertTrue(f.key in store.finished); assertNull(f.next(store.finished.keys))
    }

    @Test fun whatToKnowComesBeforeChoosing() { mount(); go("cinema:piku"); assertTrue(shows("Before you choose it")); assertTrue(shows(Films.find("piku")!!.care!!.en)); go("cinema:juice"); assertFalse(shows("Before you choose it")); go("cinema:gone"); assertTrue(shows("In Hindi")) }

    @Test fun aTabletHasRoomForIt() { size = 1280 to 800; mount(); go("cinema:lunchbox"); assertTrue(shows("Where to watch")); shot("tablet") }
}
