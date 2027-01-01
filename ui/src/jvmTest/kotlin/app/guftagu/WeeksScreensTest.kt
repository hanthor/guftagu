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

/** A few weeks on one situation: each step opens the activity made for it, and is done there. */
class WeeksScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 100L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 4, teacher = false) } }
    private val lib = object : PrivateLibrary by NoPrivateLibrary {
        val all = mutableStateListOf<PrivateStory>()
        override val clips get() = all.map { it.toClip() }
        override val stories: List<PrivateStory> get() = all
        override fun story(id: String) = all.find { it.id == id }
        override fun delete(id: String) { all.removeAll { it.id == id } }
    }
    private val player = object : Playing by NoClips { override var position by mutableFloatStateOf(0f); override fun on(clip: Clip) = true }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)

    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { back -> Env(language.content, store, Mute, Deaf, NoTape, player, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back, privateLibrary = lib) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "weeks-$name.png")) }

    private fun steps(id: String) = WeeksStep.entries.filter { Weeks.did(store.weeks.getValue(id), it, store) }

    @Test fun fromChoosingOneToTheEnd() {
        store.saveSprint(SprintState(activeDomain = "bazaar", gapNote = "prices")); mount(); go(Weeks.PAGE); assertTrue(shows("Having the car repaired")); shot("start"); tap("Having the car repaired")
        val p = store.weeks.getValue("mechanic"); assertEquals("prices", p.note); assertEquals("", store.sprint.gapNote); assertTrue(shows("Collect the words")); shot("plan")
        tap("Collect the words"); val l = store.lifeLists.values.single(); assertTrue(shows("On the list: 0")); store.lifeList(listOf("a", "b", "c", "d").fold(l) { x, t -> x.add(t, 0) })
        go("${Weeks.PAGE}:mechanic"); assertEquals(listOf(WeeksStep.WORDS), steps("mechanic")); tap("Say it your own way first"); assertTrue(shows("Speak as if you were there")); store.told[1] = Telling(1, 100, 30f, round = Weeks.round("mechanic"))
        go("${Weeks.PAGE}:mechanic"); assertTrue(shows("Go through what you said, with your guide")); tap("Hear how it goes"); assertTrue(shows("Having the car repaired")); store.finish(Events.key(p.event))
        go("${Weeks.PAGE}:mechanic"); tap("Act it out, in both parts"); assertTrue(shows("Your guide is you")); store.finish("${Swaps.ONE}:${p.play}")
        go("${Weeks.PAGE}:mechanic"); shot("later"); tap("Go there"); assertTrue(shows("Having the car repaired")); store.event(Weeks.day(p)) { it.copy(lived = true) }; store.finish(Events.key(Weeks.day(p)))
        go("${Weeks.PAGE}:mechanic"); assertTrue(shows("You've been all the way through it.")); ui.onNodeWithTag("weeks-note").performTextReplacement("the noises"); assertEquals("the noises", store.weeks.getValue("mechanic").note)
        tap("Remove this plan"); tap("Remove"); assertTrue(store.weeks.isEmpty()); assertEquals(1, store.lifeLists.size)
    }

    @Test fun oneOfTheirOwnCanBeActedOutToo() {
        mount(); go(Weeks.PAGE); ui.onNodeWithTag("weeks-own").performTextInput("Selling my bike"); tap("Start with this"); val p = store.weeks.values.single(); assertTrue(shows("Selling my bike")); shot("own")
        tap("Act it out, in both parts"); assertTrue(shows("You: The other person")); tap("Act it out"); tap("Hide it and pass the phone"); assertTrue(shows("Give the phone to your guide.")); go(Weeks.key(p)); tap("Hear how it goes"); assertTrue(shows("Selling my bike")); go(Weeks.key(p)); tap("Talk it over"); assertEquals(2, store.ideas.size)
        size = 900 to 700; go(Weeks.PAGE); shot("wide"); go("${Weeks.TELL}:gone"); assertTrue(shows("Choose a situation"))
    }
}
