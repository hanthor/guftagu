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

/** Becoming someone's guide: what helps somebody newer, and asking a speaker to record. */
class NewerScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, teacher = false).withPhase(6) } }
    private val sent = mutableListOf<String>()
    private val phone = object : Phone by FakePhone() { override val canPair = true; override fun share(text: String) = sent.add(text) }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)

    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { Env(language.content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, phone, language.dictionary, { it() }, it) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "newer-$name.png")) }

    @Test fun theyHelpSomeoneWhoHasJustBegun() {
        store.finish(language.content.boards[0].key)
        mount(); go("phase:6"); tap(Newer.TITLE); assertTrue(shows("Where are they now?")); assertTrue(shows("Ask a speaker to record")); assertTrue(shows("Send stories to a learner's phone")); shot("start")
        ui.onNode(hasText("Level 1:", substring = true) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle()
        val all = Newer.ideas(1); all.take(3).forEach { assertTrue(shows(it.todo.en)) }; assertFalse(shows(all[3].todo.en)); shot("level")
        ui.onAllNodesWithText("I tried this").onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); assertTrue(Newer.tried(all[0].id, store)); assertTrue(shows(all[0].todo.en), "it doesn't jump away")
        tap("Other ideas"); assertTrue(shows(all[3].todo.en)); assertFalse(shows(all[0].todo.en))
        ui.onNodeWithText("Send them these").assertIsNotEnabled(); tap("Put it there"); tap("First words, one at a time"); tap("Send them these")
        assertEquals(listOf("https://guftagu.org/point", "https://guftagu.org/put"), sent.single().lines().filter { it.startsWith("http") }); assertEquals(2, Newer.count(store))
        tap("Show all of them"); listOf("Hear it and do it", "Yes or no?", "Train your ear").forEach(::tap); ui.onNode(hasText("Number bingo") and hasClickAction()).assertIsNotEnabled(); tap("Yes or no?"); ui.onNode(hasText("Number bingo") and hasClickAction()).assertIsEnabled()
    }

    @Test fun theyAskASpeakerToRecord() {
        store.update { it.copy(feminine = true).withSpectrum(0) }
        mount(); go(RECORDINGS); tap("Ask a speaker to record"); assertTrue(shows("A friend of mine is learning")); assertTrue(shows("ten things in your kitchen")); shot("ask")
        tap("For me"); assertTrue(shows("I'm learning your language")); assertFalse(shows("ten things in your kitchen")); tap("Something from your childhood"); tap("Send the message")
        sent.single().let { assertTrue("सीख रही हूँ" in it && "बचपन" in it && "मिटा दूँगी" in it, it); assertFalse('{' in it) }; assertEquals(1, Newer.count(store))
        tap("اردو"); tap("Send the message"); assertTrue("بچپن" in sent.last() && Regex("[\u0900-\u097F]").find(sent.last()) == null); tap("Roman"); tap("Send the message"); assertTrue("bachpan" in sent.last())
        assertTrue(shows("only if the speaker says so")); tap("Pair with a guide"); assertFalse(shows("Your message"))
    }

    @Test fun aTabletHasRoomForIt() { size = 1280 to 800; mount(); go("${Newer.PAGE}:${Newer.ASK}"); assertTrue(shows("Your message")); shot("tablet") }
}
