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
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.*

/** The same thing said to a child, a friend, an elder and an official, and the recordings by where they were made. */
class WaysScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 5, teacher = false) } }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)
    private val said = mutableListOf<Line>()
    private val voice = object : Speaking by Mute { override val available = true; override val audible = true; override fun say(line: Line, slow: Boolean, after: Boolean) { said += line } }
    private val m = Ways.find("pen")!!

    /** Recordings of a shop, of friends, one that shows no setting, and one person answering a question. */
    private fun install() {
        val two = mapOf("mol" to "Shopping", "xdc2e0bb159" to "Shopping", "x577db9445d" to "Travel", "x0000000000" to "Cooking")
        val text = two.entries.joinToString("") { (id, title) -> "# $id | 1 | $title | Lucknow | Two people | 30.0 | First speaker | Second speaker\n= 0.0 | 30.0 | A: ہاں | A: हाँ | | \n" } +
            "# x0000000001 | 1 | Cooking | Mau | Woman, 18-30 | 20.0\n@ سوال؟ | सवाल?\n= 0.0 | 20.0 | ہاں | हाँ | | \n"
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> (mapOf("pack.json" to """{"format":1,"id":"test","version":1,"title":"Lucknow","credit":"Someone","source":"https://example.org","licence":"CC BY 4.0"}""", "clips.txt" to text) + (two.keys + "x0000000001").associate { "$it.ogg" to "sound" })
            .forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()) } }
        packs.install(okio.Buffer().write(out.toByteArray()))
    }
    private fun mount(speaker: Speaking = voice) {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { Env(language.content, store, speaker, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, it) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "ways-$name.png")) }

    @Test fun oneThingIsHeardComparedAndSaid() {
        mount(); go(Ways.PAGE); Ways.all.forEach { assertTrue(shows(it.title.en), it.id) }; shot("list"); tap(m.title.en)
        val heard = mutableListOf<Hearer>()
        repeat(4) { n ->
            val line = said.last(); val h = Hearer.entries.first { m.to(it) == line }; heard += h
            assertTrue(shows("${n + 1} of 4")); assertFalse(shows(line.hi), "heard before it is read"); assertFalse(shows("Next")); if (n == 0) shot("hear")
            // A wrong answer shows the right one, and goes on.
            tap((if (n == 1) Hearer.entries.first { it != h } else h).label); assertTrue(shows(line.hi)); if (n == 1) shot("wrong"); tap("Next")
        }
        assertEquals(Hearer.entries.toSet(), heard.toSet()); Hearer.entries.forEach { assertTrue(shows(m.to(it).hi), it.name) }; assertTrue(shows(m.notice.hi)); shot("compare")
        tap("Now you say it"); assertFalse(shows(m.to(Hearer.CHILD).hi)); tap("Show me one way to say it"); assertTrue(shows(m.to(Hearer.CHILD).hi))
        tap(Hearer.OFFICIAL.label); assertFalse(shows(m.to(Hearer.OFFICIAL).hi)); shot("say"); tap("Done"); assertTrue(m.key in store.finished); assertTrue(shows("Recordings by setting"))
    }

    @Test fun someoneWhoOnlyListensStopsAfterComparing() {
        store.update { it.copy(listenOnly = true) }; mount(); go(m.key); repeat(4) { tap("A child"); tap("Next") }; assertTrue(shows("What changed?")); assertFalse(shows("Now you say it")); tap("Done"); assertTrue(m.key in store.finished)
    }

    @Test fun withoutAVoiceTheWordsAreShown() { mount(Mute); go(m.key); assertEquals(1, Hearer.entries.count { shows(m.to(it).hi) }) }

    @Test fun recordingsAreMarkedAndComparedBySetting() {
        install(); mount(); go(Ways.PAGE); assertTrue(shows("At a shop, or asking for a service")); assertTrue(shows("Friends and neighbours")); assertTrue(shows("Answering an interviewer")); assertTrue(shows("Get more recordings"))
        go(TalkSetting.SHOP.key); assertTrue(shows(Ways.notice(TalkSetting.SHOP).hi)); assertTrue(shows("Shopping")); assertFalse(shows("Cooking"), "no setting, no mark"); shot("setting")
        tap("Friends and neighbours"); assertTrue(shows(Ways.notice(TalkSetting.FRIENDS).hi)); assertFalse(shows(Ways.notice(TalkSetting.SHOP).hi)); assertTrue(shows("Travel"))
        go("clip:x577db9445d"); assertTrue(shows("Setting: Friends and neighbours")); tap("Setting: Friends and neighbours"); assertTrue(shows("What to listen for"))
        go("clip:x0000000000"); assertFalse(shows("Setting:"))
    }

    @Test fun aTabletHasRoomForIt() { size = 1280 to 800; install(); mount(); go(m.key); tap("A child"); shot("tablet"); go(TalkSetting.SHOP.key); assertTrue(shows("What to listen for")); shot("tablet-setting") }
}
