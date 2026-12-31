package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.dp
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.*

/** Asking, agreeing, turning down, saying sorry and promising: each line with who says it to whom, and then the learner's own turn. */
class ActsScreensTest {
    @get:Rule val ui = createComposeRule()
    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 4) } }
    private val real = language.content.real
    private var asked by mutableStateOf<String?>(null)

    /** Recordings that hold the lines of [sets], each in its own place. */
    private fun install(sets: List<RealSet>) {
        val clips = sets.flatMap { it.lines }.groupBy { it.clip }
        val text = clips.entries.joinToString("") { (id, lines) -> "# $id | 1 | Shopping | Lucknow | Two people | 300.0 | First speaker | Second speaker\n" +
            lines.flatMap { listOfNotNull(it.before, it.said) }.distinctBy { it.from }.sortedBy { it.from }.joinToString("") { "= ${it.from} | ${it.to} | A: ${it.line.ur} | A: ${it.line.hi} | | \n" } }
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> (mapOf("pack.json" to """{"format":1,"id":"test","version":1,"title":"Lucknow","credit":"Someone","source":"https://example.org","licence":"CC BY 4.0"}""", "clips.txt" to text) + clips.keys.associate { "$it.ogg" to "sound" })
            .forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()) } }
        packs.install(okio.Buffer().write(out.toByteArray()))
    }
    private fun mount() {
        ui.setContent { Box(Modifier.requiredSize(400.dp, 760.dp)) { Practice(language.words, fonts, asked, { asked = null }, null) { back ->
            Env(language.content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back, NoPrivateLibrary) } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { val n = ui.onAllNodes(hasText(text) and hasClickAction()).onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    @Test fun eachLineSaysWhoIsTalkingToWhom() {
        val set = real.acts.first { it.id == "refuse" }; install(listOf(set)); mount(); go("acts")
        assertTrue(shows("Turning it down")); assertFalse(shows("Giving your word"), "no recordings for it here")
        tap("Turning it down")
        for (l in set.lines) {
            assertTrue(shows(l.who), l.who); assertFalse(shows(l.said.line.en), "heard before it is read")
            tap("Skip ahead"); assertTrue(shows(l.said.line.en)); tap("Next")
        }
        assertTrue(shows("Say it to one of them, then to the other")); assertTrue(shows("Your uncle says you must stay for dinner")); assertFalse(shows("Now somebody says this to you"))
        set.lines.map { it.who }.distinct().forEach { assertTrue(shows(it), "to compare: $it") }
        tap("Done"); assertTrue("act:refuse" in store.finished)
    }

    @Test fun phrasesForThePhoneStayAsTheyWere() {
        val set = real.talk.first { it.id == "no" }; install(listOf(set)); mount(); go("keep:no")
        set.lines.forEach { _ -> tap("Skip ahead"); tap("Next") }
        assertTrue(shows("Now somebody says this to you")); tap("Done"); assertTrue("keep:no" in store.finished)
    }
}
