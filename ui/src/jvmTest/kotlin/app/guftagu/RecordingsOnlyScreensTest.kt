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
    /** Throws for a file that isn't there, as the phones' readers do. */
    private fun read(name: String) = bn.resolve(name).readText()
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
                    Env(Content(::read), store, Mute, Deaf, NoTape, NoClips, NoDownloads, Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }, NoPost, FakePhone(),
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
        onNodeWithText("آزمائش ہے", useUnmergedTree = true).performScrollTo().performTouchInput { longClick(Offset(right - 20f, centerY)) }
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
        onNode(hasSetTextAction()).performTextInput("آزمائش"); waitForIdle()
        tap("porikkha"); tap("Keep this word")
        day++
        back(); back(); tap("Today")
        tap("Recall"); tap("Show meaning"); tap("Good")
        assertEquals(1, store.log().reviews)
        onNodeWithText("That's all for now").assertExists()
        tap("Back to today"); tap("Library"); tap("My words"); tap("porikkha")
        onNodeWithText("A word you kept").assertExists()
    }
}
