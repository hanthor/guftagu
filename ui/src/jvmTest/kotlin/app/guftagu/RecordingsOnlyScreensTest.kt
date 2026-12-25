package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.*
import okio.Path.Companion.toOkioPath

/** The whole app in a second language with recordings and word help but no course. The language, from core's tests, is made up. */
@OptIn(ExperimentalTestApi::class)
class RecordingsOnlyScreensTest {
    private val app = File(System.getProperty("app"))
    private val bn = File(System.getProperty("bn"))
    /** A recording too short to teach anything. */
    private val short = "\n# t2 | 1 | Little fragment | Test data | Test speaker | 2.0\n= 0.0 | 2.0 | এটা বড় পরীক্ষা। |  | eta boro porikkha | This is a big test\n"
    /** Made-up words, so that there are enough for the app to say which are being learnt. */
    private val more = (1..3000).joinToString("") { "لفظ$it\n" }
    /** Throws for a file that isn't there, as the phones' readers do. */
    private fun read(name: String) = bn.resolve(name).readText() + when (name) { "voices.txt" -> short; "common.txt" -> more; else -> "" }
    private var speaker: Speaking = Mute
    private var downloads: Downloading = NoDownloads
    private val font = { name: String -> app.resolve("res/font/$name.ttf") }
    private val fonts = Fonts(FontFamily(Font(font("noto_nastaliq"))), FontFamily(Font(font("mukta"))))
    private var day = 20810L
    /** A new learner: the questions at the start haven't been answered. */
    private val store = Store(null, { day }) {}
    private lateinit var env: Env

    private fun ComposeUiTest.open() = setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f)) {
            Box(Modifier.requiredSize(360.dp, 800.dp)) {
                Practice(Words(""), fonts, null, {}, { error("there are no reminders without a course") }) { back ->
                    Env(Content(::read), store, speaker, Deaf, NoTape, NoClips, downloads, Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }, NoPost, FakePhone(),
                        lazy { Dictionary(read("dictionary/words.tsv")) }, { it() }, back).also { env = it }
                }
            }
        }
    }
    private fun ComposeUiTest.tap(text: String) { onAllNodes(hasText(text, substring = true) and hasClickAction()).onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle() }
    private fun ComposeUiTest.back() { onAllNodesWithContentDescription("Back").onLast().performClick(); waitForIdle() }
    private fun ComposeUiTest.absent(vararg texts: String) = texts.forEach { onAllNodesWithText(it, substring = true).assertCountEquals(0) }

    @Test fun `every tab opens, and shows nothing that needs a course`() = runComposeUiTest {
        open()
        absent("Reading", "The whole course", "Practise with someone", "Start today's practice", "Aadaab", "voice yet")
        onNodeWithText("Test recording").assertExists()
        tap("Library")
        onNodeWithText("Real voices").assertExists(); onNodeWithText("My words").assertExists(); onNodeWithText("Next for you").assertExists()
        absent("Conversations", "Stories", "Speaking", "Phrases", "Out in the world", "stories")
        tap("Real voices")
        onNodeWithText("All recordings").assertExists()
        absent("By theme", "One question, several voices")
        tap("All recordings"); onNodeWithText("Test recording").assertExists(); back()
        tap("Progress")
        onNodeWithText("Days in a row").assertExists()
        absent("Phrases met", "A teacher who speaks", "I can already read", "Level, reading", "Reminders", "Hindi first", "Pratham")
    }

    @Test fun `a recording is opened, heard through and a word looked up in it`() = runComposeUiTest {
        open()
        tap("Test recording")
        tap("Skip ahead"); tap("Build it up"); tap("I followed that")
        onNodeWithText("এটা বড় পরীক্ষা।", useUnmergedTree = true).performScrollTo().performTouchInput { longClick(Offset(right - 20f, centerY)) }
        waitForIdle()
        onNodeWithText("A word").assertExists()
        tap("Show the English"); onNodeWithText("test", substring = false).assertExists()
        tap("Keep this word")
        assertEquals(1, store.kept.size)
    }

    @Test fun `a word is searched for, kept and reviewed the next day`() = runComposeUiTest {
        open()
        tap("Library"); tap("Search")
        absent("Hear how people say")
        onNode(hasSetTextAction()).performTextInput("পরীক্ষা"); waitForIdle()
        tap("porikkha"); tap("Keep this word")
        day++
        back(); back(); tap("Today")
        tap("Recall"); tap("Show meaning"); tap("Good")
        assertEquals(1, store.log().reviews)
        onNodeWithText("That's all for now").assertExists()
        tap("Back to today"); tap("Library"); tap("My words"); tap("porikkha")
        onNodeWithText("A word you kept").assertExists()
    }

    @Test fun `a recording too short to teach anything is not recommended`() = runComposeUiTest {
        open()
        onNodeWithText("Test recording").assertExists(); absent("Little fragment")
        tap("Library"); onNodeWithText("Next for you").assertExists(); absent("Little fragment")
        tap("Real voices"); onNodeWithText("Test recording").assertExists(); absent("Little fragment")
    }

    @Test fun `a word page does not credit the Hindi dictionary`() = runComposeUiTest {
        open()
        tap("Library"); tap("Search")
        onNode(hasSetTextAction()).performTextInput("পরীক্ষা"); waitForIdle()
        tap("porikkha")
        onNodeWithText("A word").assertExists()
        absent("Wiktionary's contributors", "come from Wiktionary")
        // No English may be on from a restored backup.
        store.update { it.copy(urduOnly = true) }; waitForIdle()
        absent("come from Wiktionary")
    }

    @Test fun `a silent voice is not said to be installed from Today`() = runComposeUiTest {
        speaker = object : Speaking by Mute { override val available = true; override val silent = true }
        open()
        tap("Library"); tap("Search")
        onNode(hasSetTextAction()).performTextInput("পরীক্ষা"); waitForIdle()
        tap("porikkha")
        onNodeWithText("The voice didn't play", substring = true).assertExists()
        absent("Today tab")
    }

    @Test fun `help texts name only what this language has`() = runComposeUiTest {
        // Enough stops to be told what to do about them, and a word met and not yet known.
        store.rate("t1", Felt.HARD, 0, 0, stops = mapOf(Stop.WORD to 6))
        repeat(40) { store.words["لفظ${2500 + it}"] = Known(-4f, 1, day) }
        open()
        tap("Library"); tap("My words")
        onNodeWithText("Press and hold any word", substring = true).assertExists()
        absent("story", "phrase")
        back(); tap("Progress")
        onNodeWithText("Mostly new words", substring = true).assertExists()
        onNodeWithText("Learning now").assertExists()
        onNodeWithText("New words a day").assertExists()
        absent("theme", "come up more often", "New phrases", "No English")
    }

    @Test fun `advice about unclear meaning does not send to what is hidden`() = runComposeUiTest {
        store.rate("t1", Felt.HARD, 0, 0, stops = mapOf(Stop.MEANING to 6))
        open()
        tap("Progress")
        onNodeWithText("Mostly the meaning", substring = true).assertExists()
        absent("Several voices")
    }

    @Test fun `No English can still be turned off where a backup left it on`() = runComposeUiTest {
        store.update { it.copy(urduOnly = true) }
        open()
        tap("Progress")
        onNodeWithText("No English").assertExists()
    }

    @Test fun `a place turned off is not said to leave a course`() = runComposeUiTest {
        downloads = object : Downloading by NoDownloads { override val places = listOf(Place("Test Town", emptyList(), emptyList(), emptyList())) }
        open()
        tap("Library"); tap("Real voices"); tap("Get more recordings")
        onNodeWithText("One you turn off", substring = true).assertExists()
        absent("course")
    }

    @Test fun `a finished recording does not offer a day to hear it again`() = runComposeUiTest {
        open()
        tap("Test recording")
        tap("Skip ahead"); tap("Build it up"); tap("I followed that")
        repeat(10) { if (onAllNodesWithText("Finish").fetchSemanticsNodes().isEmpty()) tap("I followed that") }
        onNodeWithText("How was it?").assertExists()
        // Only a course's list for the day brings a recording back.
        absent("Hear it again?", "In 2 days", "Next week")
    }
}
