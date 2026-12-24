package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.*
import okio.Path.Companion.toOkioPath

/** The screens without Android: Progress, the Library and Recall, small, with large text, in the light and in the dark. Pictures land in build/screens. */
@OptIn(ExperimentalTestApi::class)
class SharedScreensTest {
    private val app = File(System.getProperty("app"))
    private val font = { name: String -> app.resolve("res/font/$name.ttf") }
    private val fonts = Fonts(FontFamily(Font(font("noto_nastaliq"))), FontFamily(Font(font("mukta")), Font(font("mukta_bold"), FontWeight.Bold)))
    private val content = Content { app.resolve("assets/$it").readText() }
    private val words = Words(app.resolve("assets/urdu.txt").readText())
    private val phone = FakePhone()
    private val store = Store(null, { 20810 }) {}.apply { update { it.copy(level = 2, welcomed = true) } }
    private val packs = Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }
    private var left = 0
    private val opened = mutableListOf<String>()
    private val env = Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, phone,
        lazy { Dictionary(app.resolve("assets/dictionary/words.tsv").readText()) }, { it() }) { left++ }

    private fun ComposeUiTest.show(dark: Boolean = false, scale: Float = 1f, tongue: Tongue = Tongue(words, false, false), screen: @Composable () -> Unit) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, scale), LocalTongue provides tongue) {
            GuftaguTheme(fonts, dark) { Box(Modifier.requiredSize(360.dp, 640.dp).testTag("screen")) { Surface(color = MaterialTheme.colorScheme.background) { screen() } } }
        }
    }
    private fun ComposeUiTest.tap(text: String) { onAllNodes(hasText(text) and hasClickAction()).onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle() }

    /** Goes over one screen in both themes with text half as large again. [last] stands at its end and must be reachable, inside the screen's width. */
    private fun holdsUp(name: String, last: String, screen: @Composable () -> Unit) = listOf(false, true).forEach { dark -> runComposeUiTest {
        show(dark, 1.5f, screen = screen)
        val picture = onNodeWithTag("screen").captureToImage()
        ImageIO.write(picture.toAwtImage(), "png", File("build/screens/$name-${if (dark) "dark" else "light"}.png").apply { parentFile.mkdirs() })
        val corner = picture.toPixelMap()[2, 2]
        assertEquals(dark, corner.red + corner.green + corner.blue < 1f, "the $name screen's background")
        val end = onAllNodesWithText(last, substring = true).onLast()
        runCatching { end.performScrollTo() }
        end.assertIsDisplayed()
        val screenAt = onNodeWithTag("screen").getBoundsInRoot(); val at = end.getUnclippedBoundsInRoot()
        assertTrue(at.left >= screenAt.left && at.right <= screenAt.right, "\"$last\" runs off the $name screen: $at")
    } }

    @Test fun `Progress holds up small, with large text, light and dark`() = holdsUp("progress", "Meanings from") { ProgressTab(env, Modifier) {} }
    @Test fun `the Library holds up small, with large text, light and dark`() = holdsUp("library", "All recordings") { Library(env, Modifier) {} }
    @Test fun `Recall holds up small, with large text, light and dark`() = holdsUp("recall", "Show meaning") { ReviewScreen(env) }

    @Test fun `large text on Progress never breaks inside a word`() = runComposeUiTest {
        show(scale = 1.5f) { ProgressTab(env, Modifier) {} }
        listOf("Practised in the last 30 days", "Longest real recording finished", "Remembered at review").forEach { label ->
            val out = mutableListOf<TextLayoutResult>()
            onNodeWithText(label).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(out)
            val ends = (0 until out[0].lineCount - 1).map { label[out[0].getLineEnd(it) - 1] }
            assertTrue(ends.all { it == ' ' }, "\"$label\" breaks after $ends")
        }
    }

    @Test fun `the Library leads to each kind of practice`() = runComposeUiTest {
        show { Library(env, Modifier) { opened += it } }
        tap("Conversations"); tap(content.dialogues[0].title)
        tap("Stories"); tap(content.stories[0].title)
        assertEquals(listOf("talk:${content.dialogues[0].id}", "story:${content.stories[0].id}"), opened)
    }

    @Test fun `a card is answered and remembered`() = runComposeUiTest {
        show { ReviewScreen(env) }
        tap("Show meaning"); tap("Good")
        assertEquals(1, store.memory.size); assertEquals(1, store.log().reviews)
    }

    @Test fun `a backup is saved and restored through the phone`() = runComposeUiTest {
        show { ProgressTab(env, Modifier) {} }
        tap("Save backup"); onNodeWithText("Backup saved.").assertExists(); assertEquals("guftagu-backup.json", phone.name)
        store.update { it.copy(newPerDay = 20) }
        tap("Restore"); tap("Replace"); onNodeWithText("Backup restored.").assertExists()
        assertEquals(8, store.settings.newPerDay); assertEquals(1, phone.reminded)
        phone.file = null; tap("Restore"); onNodeWithText("Couldn't open that file.").assertExists()
    }

    /** Every text on Today and Progress, where the help with voices stands. */
    private fun shown(tongue: Tongue): List<String> = listOf<@Composable () -> Unit>({ Today(env, Modifier) {} }, { ProgressTab(env, Modifier) {} }).flatMap { screen ->
        var texts = emptyList<String>()
        runComposeUiTest {
            show(tongue = tongue, screen = screen)
            texts = onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
            assertEquals(1, texts.count { it == tongue.say(phone.voiceHelp) }, "the help on one of the screens"); assertTrue(tongue.say(phone.voiceButton) in texts); assertTrue(tongue.say("Check again") in texts)
        }
        texts
    }
    @Test fun `help with voices is in the phone's own words`() {
        phone.voiceHelp = Prompts.VOICE; phone.voiceButton = Prompts.SETTINGS
        val google = listOf("Google", "گوگل", "गूगल")
        for (tongue in listOf(Tongue(words, false, false), Tongue(words, true, false), Tongue(words, true, true))) {
            val texts = shown(tongue)
            assertTrue(texts.none { t -> google.any { it in t } }, "$texts"); assertFalse(tongue.say("Install a voice") in texts)
            if (tongue.urduOnly) assertTrue(texts.none { it == Prompts.VOICE || it == Prompts.SETTINGS }, "English in Urdu only")
        }
    }
    @Test fun `help with voices stays as it was on Android`() {
        assertTrue("Speech Services by Google" in phone.voiceHelp); assertTrue("Install a voice" in shown(Tongue(words, false, false)))
    }

    @Test fun `a report's text survives being put in a web address`() {
        val text = "a b\nनमस्ते + سلام & 100%"
        assertEquals(text, java.net.URLDecoder.decode(encoded(text), "UTF-8")); assertEquals("%0A%20-_.~", encoded("\n -_.~"))
    }

    /** YouTube asks for at least 200 by 200, 16 to 9 where there's room, and nothing in front of it. */
    @Test fun `the player keeps its size and stays clear`() {
        for ((wide, tall) in listOf(320 to 500, 360 to 640, 800 to 360, 1000 to 800)) runDesktopComposeUiTest(wide, tall) {
            phone.answer = "\"1,1,3,60,0\""
            setContent { CompositionLocalProvider(LocalDensity provides Density(1f), LocalTongue provides Tongue(Words(app.resolve("assets/urdu.txt").readText()), false, false)) { GuftaguTheme(fonts, false) { ShowScreen(env, content.shows.first { it.video != null }) } } }
            onNodeWithTag("player").assertDoesNotExist(); tap("Watch it here. YouTube will see your visit")
            val at = onNodeWithTag("player").getUnclippedBoundsInRoot(); val w = (at.right - at.left).value; val h = (at.bottom - at.top).value
            assertTrue(w >= 200 && h >= 200 && w <= wide && at.bottom.value <= tall, "$wide by $tall: $at"); if (wide != 320) assertEquals(16 / 9f, w / h, 0.05f)
            if (wide == 1000) assertTrue(w >= 480 && h >= 270, "$at")
            // The page scrolls under it, not over it.
            onNodeWithText("one day", substring = true).performScrollTo(); assertEquals(at, onNodeWithTag("player").getUnclippedBoundsInRoot()); val text = onNodeWithText("one day", substring = true).getBoundsInRoot(); assertTrue(text.top >= at.bottom || text.left >= at.right, "$wide by $tall"); assertTrue(text.bottom.value <= tall)
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/screens/player-$wide.png").apply { parentFile.mkdirs() })
        }
    }

    @Test fun `questions by people who watched it are asked beside the player`() = runComposeUiTest {
        val sample = Quiz.read("# s | https://youtu.be/abcDEF123_- | 0:05 | 0:12 | Finish | a test\n? یہ کیا ہے؟ | यह क्या है? | yeh kya hai? | What is this?\n+ مثال | मिसाल | misaal | An example\n- کہانی | कहानी | kahaani | A story\n")
        phone.answer = "\"1,2,3,60,0\""; val w = Watching("abcDEF123_-"); val other = Watching("00000000000")
        show { Page("Finish", env, top = { Player(env, w) }) { Quizzes(env, w, sample); Quizzes(env, other, sample) } }
        onNodeWithText("Questions about", substring = true).assertExists(); waitUntil { phone.calls.isNotEmpty() }; tap("Play just this clip"); assertEquals("play(5.0,12.0)", phone.calls.last())
        tap("A story"); onNodeWithContentDescription("Not this one").assertExists(); assertTrue("quiz:s" in store.finished)
    }

    @Test fun `a phone without a player still opens videos outside`() = runComposeUiTest {
        phone.plays = false; show { ShowScreen(env, content.shows.first { it.video != null }) }
        onNodeWithText("on this phone yet", substring = true).assertExists(); onNodeWithText("Watch it here", substring = true).assertDoesNotExist(); onNodeWithText("Open it on YouTube instead").assertExists()
    }
    @Test fun `the video page holds up small, with large text, light and dark`() = holdsUp("video", "one day") { ShowScreen(env, content.shows.first { it.video != null }) }

    @Test fun `the days of the week`() = assertEquals(listOf("Thu", "Sun", "Mon"), listOf(0L, 3L, 4L).map(::weekday))
}

internal class FakePhone : Phone {
    /** The player's answer, and what it was told to do. */
    var answer = "\"0,-1,0,0,0\""; val calls = mutableListOf<String>(); override var plays = true
    @Composable override fun Player(w: Watching, page: String, modifier: Modifier) { Box(modifier); LaunchedEffect(w) { w.run = { call, back -> if (call == YouTube.ASK) back(answer) else calls += call }; w.look() } }
    var file: String? = null; var name = ""; var reminded = 0
    @Composable override fun saver(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit = { name = it; file = text(); done(true) }
    @Composable override fun opener(done: (String?) -> Unit): () -> Unit = { done(file) }
    @Composable override fun packer(picked: (install: () -> Unit) -> Unit): () -> Unit = {}
    @Composable override fun StayAwake(on: Boolean) {}
    override fun share(text: String) = true
    override fun copy(text: String) {}
    override fun lookUp(word: String) = null
    override var voiceHelp = super.voiceHelp; override var voiceButton = super.voiceButton
    override fun installVoice() {}
    override fun remind() { reminded++ }
}
internal object Mute : Speaking {
    override val voice = Voice.NONE; override val playing = -1; override val at = null; override val silent = false; override val available = false; override val audible = false
    override fun connect() {}
    override fun choose() {}
    override fun say(line: Line, slow: Boolean, after: Boolean) {}
    override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) {}
    override fun teach(line: Line, then: (() -> Unit)?) { then?.invoke() }
    override fun stop() {}
}
internal object Deaf : Listening {
    override val available = false; override val listening = false; override val problem = null
    override fun start(onHeard: (String) -> Unit) {}
    override fun stop() {}
    override fun cancel() {}
}
internal object NoTape : Recording {
    override val recording = false; override val playing = null; override val failed = null
    override fun has(name: String) = false
    override fun path(name: String) = name
    override fun keep(from: String, to: String, copy: Boolean) = false
    override fun tidy(names: Set<String>) {}
    override fun delete(name: String) {}
    override fun record(name: String) = false
    override fun stopRecording() = false
    override fun play(name: String) {}
    override fun stop() {}
}
internal object NoClips : Playing {
    override var onFail: () -> Unit = {}
    override val playing = false; override val position = 0f; override val failed = false
    override fun on(clip: Clip) = false
    override fun on(clip: Clip, from: Float) = false
    override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) {}
    override fun stop() {}
}
internal object NoDownloads : Downloading {
    override val online = false; override val running = false; override val wanted = emptyList<String>(); override val current = null; override val problem = null; override val metered = false
    override val places = emptyList<Place>(); override val left = emptyList<Offer>(); override val towns = emptyList<Pair<String, Int>>(); override val queued = emptyList<Offer>(); override val progress = 0f
    override fun progress(p: Place) = 0f
    override fun from(place: String) = emptyList<Offer>()
    override fun look() {}
    override fun get(list: List<Offer>) {}
    override fun stop(list: List<Offer>) {}
    override fun go() {}
    override fun said(e: Throwable) = ""
}
internal object NoPost : Posting {
    override val votes = Votes(null) {}; override val open = false
    override fun yes() {}
    override fun no() {}
    override fun forget() {}
}
