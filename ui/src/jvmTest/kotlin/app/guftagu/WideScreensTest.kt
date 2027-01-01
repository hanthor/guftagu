package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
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

/** Tablets: the picture on one side and the rest beside it, or larger above it when held upright. Phones keep one column. */
class WideScreensTest {
    @get:Rule val ui = createComposeRule()
    private val app = File(System.getProperty("app"))
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 1, phase = 1) } }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(1280 to 800)
    private val recorder = object : StoryAudioRecorder by NoStoryAudioRecorder { override val available = true }

    private fun mount(width: Int, height: Int) {
        size = width to height
        // Drawn small, so that all of a tablet fits in the test's window.
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { back ->
                val phone = object : Phone by FakePhone() { override val canPair = true; override val canImportAudio = true
                    override fun image(file: String) = app.resolve("assets/languages/ur/$file").takeIf { it.isFile }?.let { org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap() } }
                Env(language.content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, phone, language.dictionary, { it() }, back, NoPrivateLibrary, storyRecorder = recorder)
            } } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun at(m: SemanticsMatcher): Rect = ui.onAllNodes(m)[0].fetchSemanticsNode().boundsInRoot
    private fun shot(name: String) = System.getProperty("shots")?.let { dir ->
        File(dir).mkdirs(); val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "wide-$name.png"))
    }

    private val picture = SemanticsMatcher("a picture") { n -> n.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.any { it.startsWith("Picture") || it.startsWith("Place 1") } }
    private val pages = listOf("si:who_speaks" to "Tap the picture that matches what you hear", "point:sky" to "Listen, then tap this picture", "put:room" to "Listen, then tap where it is", "book:${language.content.books[0].id}" to "Look at the picture and listen. You needn't know the words yet.", "strip:${language.content.strips[0].id}" to "Look at the picture and listen. You needn't know the words yet.")

    @Test fun yesOrNoHasItsPictureBesideTheSentence() {
        store.meet(language.content.pointing.take(3).flatMap { it.items }.map { it.picture })
        mount(1280, 800); go(YesNo.KEY); val pic = at(picture); assertTrue(at(hasText("Is that true?")).left >= pic.right); shot(YesNo.KEY)
        size = 360 to 760; ui.waitForIdle(); assertTrue(at(hasText("Is that true?")).top >= at(picture).bottom); shot("${YesNo.KEY}-phone")
    }

    @Test fun questionsHaveTheirPicturesBesideThem() {
        val journey = SemanticsMatcher("a journey") { n -> n.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.any { it.startsWith("Journey") } }
        mount(1280, 800); go(Questions.KEY); assertTrue(at(hasText("A question, and its answer")).left >= at(picture).right); shot(Questions.KEY)
        go(Questions.GAME); assertTrue(at(hasText("Which journey is it? Ask.")).left >= at(journey).right); shot(Questions.GAME)
        size = 360 to 760; ui.waitForIdle(); assertTrue(at(hasText("Which journey is it? Ask.")).top >= at(journey).bottom); shot("${Questions.GAME}-phone")
        go(Questions.KEY); shot("${Questions.KEY}-phone")
    }

    @Test fun theBigReviewFitsTabletsAndPhones() {
        store.meet(language.content.pointing.take(3).flatMap { it.items }.map { it.picture })
        val both = SemanticsMatcher("both players' pictures") { n -> n.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.any { it.startsWith("Player") } }
        mount(1280, 800); go(Refresh.KEY); assertTrue(at(hasText("Which one is it?")).left >= at(picture).right); shot(Refresh.KEY)
        go("${Refresh.KEY}:${Refresh.TWO}"); assertTrue(at(hasText("Which one is it?")).left >= at(both).right); shot("refresh-two")
        // Both can reach all their pictures without scrolling.
        ui.onAllNodes(both).fetchSemanticsNodes().let { all -> assertTrue(all.size >= 6); all.forEach { assertTrue(it.positionInRoot.y + it.size.height <= 540, "${it.positionInRoot} ${it.size}") } }
        size = 360 to 760; ui.waitForIdle(); shot("refresh-two-phone")
        go(Refresh.KEY); shot("refresh-phone")
    }

    @Test fun whatWasMissedComesBackOnTabletsAndPhones() {
        language.content.structuredInput.filter { it.id in listOf("who_speaks", "can_cannot", "done_to") }.forEach { s -> s.items.take(3).forEach { store.snag(s.key(it), false) } }
        mount(1280, 800); go(Snags.KEY); assertTrue(at(hasText("Tap the picture that matches what you hear")).left >= at(picture).right); shot(Snags.KEY)
        size = 360 to 760; ui.waitForIdle(); shot("${Snags.KEY}-phone"); ui.onAllNodes(picture)[0].performClick(); ui.waitForIdle(); shot("${Snags.KEY}-phone-answer")
        store.snags.clear(); language.content.phonemes[2].let { p -> p.pairs.take(3).forEach { store.snag(p.key(it), false) } }; go("library"); go(Snags.KEY); shot("${Snags.KEY}-phone-sound"); store.snags.clear(); go("library"); go(Snags.KEY); shot("${Snags.KEY}-phone-none")
    }

    @Test fun onATabletThePictureIsBesideTheRest() {
        mount(1280, 800)
        for ((route, words) in pages) {
            go(route); val pic = at(picture); val text = at(hasText(words))
            assertTrue(text.left >= pic.right, "$route: ${text.left} is beside ${pic.right}"); shot(route.replace(':', '-'))
        }
        for (route in listOf("talk:${language.content.dialogues[0].id}", "story:${language.content.stories[0].id}", "do:${language.content.routines[0].id}", "role:${language.content.rolePlays[0].id}", Bingo.KEY, "sketch", RECORDINGS, TOGETHER)) { go(route); shot(route.replace(':', '-')) }
    }

    /** A busy picture (P1-20) stays whole and in sight while its questions go by, from "where is…" to "why…", and the next round brings another. */
    @Test fun aBusyPictureIsTalkedAboutToTheEnd() {
        fun tap(text: String) { val n = ui.onAllNodes(hasText(text) and hasClickAction()).onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
        mount(1280, 800); go(TOGETHER); tap("Some words"); tap("Talk about a busy picture"); shot("busy-start"); tap("Start"); tap("Next") // Past the small talk.
        val first = Busy.PICTURES[0]
        for ((n, ask) in first.asks.withIndex()) {
            val text = at(hasText(ask.hi, substring = true)); val pic = at(picture); assertTrue(text.left >= pic.right, "beside the picture"); assertEquals(4 / 3f, pic.width / pic.height, .02f)
            if (n == 0) { shot("busy-where"); size = 400 to 860; ui.waitForIdle(); ui.onAllNodes(picture).onFirst().performScrollTo(); shot("busy-phone"); size = 1280 to 800; ui.waitForIdle() }
            if (n == first.asks.lastIndex) shot("busy-why")
            tap(if (n < 3) "हाँ, आ गया" else "आगे")
        }
        ui.onNodeWithText("Well done, both of you.").assertExists(); assertTrue("$TOGETHER:busy:${first.id}" in store.finished); shot("busy-end")
        tap("Another round"); ui.onNodeWithText(Busy.PICTURES[1].asks[0].hi, substring = true).assertExists()
    }

    @Test fun uprightAndOnPhonesThereIsOneColumn() {
        mount(800, 1020)
        for ((w, h) in listOf(800 to 1020, 400 to 860, 900 to 420)) {
            size = w to h; ui.waitForIdle(); go("si:who_speaks")
            val pic = at(picture); val text = at(hasText(pages[0].second)); assertTrue(pic.top >= text.bottom, "$w × $h"); shot("si-$w")
            go("recordings"); shot("recordings-$w")
        }
    }

    @Test fun recordingsAndStoriesAreOneTapFromToday() {
        mount(400, 860); shot("today-400")
        ui.onNodeWithText("Recordings and stories").performScrollTo().performClick(); ui.waitForIdle()
        for (what in listOf("Record a story", "Sketch a life story", "Import a recording", "Pair with a guide", "I'm helping someone learn")) ui.onNodeWithText(what).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Pair with a guide").performClick(); ui.waitForIdle(); ui.onNodeWithText("Scan this code once from the other phone. Both phones remember each other after that.").assertExists()
    }
}
