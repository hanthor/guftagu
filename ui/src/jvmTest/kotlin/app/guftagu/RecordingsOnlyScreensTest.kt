package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextDirection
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
    private fun read(name: String) = (bn.resolve(name).readText() + when (name) { "voices.txt" -> short + recordings; "common.txt" -> more.replace("لفظ2500\n", "$learnt\n"); "dictionary/words.tsv" -> entries; else -> "" }).let { if (name == "language.txt" && !credited) it.lines().filterNot { l -> "credit |" in l }.joinToString("\n") else it }
    /** Whether the language's settings have their credit lines. */
    private var credited = true
    /** More recordings, for one test. */
    private var recordings = ""
    /** One of the made-up words, far enough down the list to be one still being learnt. */
    private var learnt = "لفظ2500"
    /** More of the dictionary, for one test. */
    private var entries = ""
    private val opened = mutableListOf<String>()
    private val links = object : UriHandler { override fun openUri(uri: String) { opened += uri } }
    private var speaker: Speaking = Mute
    private var downloads: Downloading = NoDownloads
    private val font = { name: String -> app.resolve("res/font/$name.ttf") }
    private val fonts = Fonts(FontFamily(Font(font("noto_nastaliq"))), FontFamily(Font(font("mukta"))))
    private var day = 20810L
    /** A new learner: the questions at the start haven't been answered. */
    private val store = Store(null, { day }) {}
    private lateinit var env: Env

    private fun make(back: () -> Unit) = Env(Content(::read), store, speaker, Deaf, NoTape, NoClips, downloads, Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }, NoPost, FakePhone(),
        lazy { Dictionary(read("dictionary/words.tsv")) }, { it() }, back).also { env = it }
    private fun ComposeUiTest.open() = setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f), LocalUriHandler provides links) {
            Box(Modifier.requiredSize(360.dp, 800.dp)) {
                Practice(Words(""), fonts, null, {}, { error("there are no reminders without a course") }) { make(it) }
            }
        }
    }
    private fun ComposeUiTest.tap(text: String) { onAllNodes(hasText(text, substring = true) and hasClickAction()).onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle(); if (text == "You") openSettings() }
    /** Settings on You are shut until asked for. */
    private fun ComposeUiTest.openSettings() { val shut = onAllNodesWithTag("fold_shut"); if (shut.fetchSemanticsNodes().isNotEmpty()) { shut.onFirst().run { runCatching { performScrollTo() }; performClick() }; waitForIdle() } }
    private fun ComposeUiTest.back() { onAllNodesWithContentDescription("Back").onLast().performClick(); waitForIdle() }
    private fun ComposeUiTest.absent(vararg texts: String) = texts.forEach { onAllNodesWithText(it, substring = true).assertCountEquals(0) }

    @Test fun `every tab opens, and shows nothing that needs a course`() = runComposeUiTest {
        open()
        absent("Learn to read", "Where you are", "Activities for Phase", "Practise with someone", "Start today's practice", "Aadaab", "voice yet")
        onNodeWithText("Test recording").assertExists()
        tap("Library")
        onNodeWithText("Real voices").assertExists(); onNodeWithText("Next for you").assertExists()
        absent("Conversations", "Stories", "Speaking", "Phrases", "Shows and podcasts", "stories")
        tap("Real voices")
        onNodeWithText("All recordings").assertExists()
        absent("By theme", "One question, several voices")
        tap("All recordings"); onNodeWithText("Test recording").assertExists(); back()
        tap("Practise"); onNodeWithText("My words").assertExists(); absent("Conversations", "Speaking", "Learn to read", "Together")
        tap("You")
        onNodeWithText("Days in a row").assertExists()
        absent("Phrases met", "A teacher who speaks", "I can already read", "Level, reading", "Reminders", "Hindi first", "Pratham")
    }

    @Test fun `a level chosen from Progress takes the place of a stored phase`() = runComposeUiTest {
        store.update { it.withPhase(6) }
        open()
        tap("You"); tap("Level"); tap("Just starting")
        assertEquals(1, store.settings.effectivePhase)
    }

    @Test fun `a level is given from Today and changed from Progress, with no course`() = runComposeUiTest {
        open()
        tap("How well do you speak now?")
        absent("Which place", "beginners", "Urdu", "Hindi")
        tap("Just starting")
        assertEquals(1, store.settings.level); assertEquals(4, store.settings.newPerDay)
        back(); absent("How well do you speak now?")
        tap("You"); tap("Level"); tap("Getting by")
        assertEquals(2, store.settings.level); assertEquals(8, store.settings.newPerDay)
        back(); onNodeWithText("Getting by").assertExists()
    }

    @Test fun `a place is asked next to the level where downloads offer towns`() = runComposeUiTest {
        downloads = object : Downloading by NoDownloads { override val towns = listOf("Test Town" to 3) }
        open()
        tap("You"); tap("Level and place")
        onNodeWithText("Which place do you want to hear most?").assertExists()
        tap("Test Town")
        assertEquals("Test Town", store.settings.place)
    }

    @Test fun `Progress shows the language's own credits, with their links`() = runComposeUiTest {
        open()
        tap("You")
        onNodeWithText("About the recordings").assertExists()
        onNodeWithText("Test data: made-up recordings credit.").assertExists()
        onNodeWithText("Test data: made-up word help credit.").assertExists()
        onAllNodesWithText("Source").onLast().performScrollTo().performClick()
        onAllNodesWithText("Licence").onFirst().performScrollTo().performClick()
        assertEquals(listOf("https://example.org/words", "https://example.org/recordings-licence"), opened)
        absent("IndicVoices", "StoryWeaver", "Global Storybooks")
    }

    @Test fun `a language without credit lines shows none, and no one else's`() = runComposeUiTest {
        credited = false
        open()
        tap("You")
        absent("About the recordings", "made-up", "IndicVoices", "StoryWeaver", "Global Storybooks")
    }

    @Test fun `No English hides the credits`() = runComposeUiTest {
        store.update { it.copy(urduOnly = true) }
        open()
        tap("You")
        onNodeWithText("Credits and licences appear here in English", substring = true).assertExists()
        absent("made-up", "IndicVoices")
    }

    @Test fun `settings name the Bengali voice and how to get one`() = runComposeUiTest {
        open()
        tap("You")
        onNodeWithText("No Bengali voice installed.").assertExists()
        onNodeWithText("No Bengali voice yet").assertExists()
        onNodeWithText("Install the Bengali voice", substring = true).assertExists()
        absent("Urdu or Hindi", "Urdu voice", "Hindi voice", "Hindi (or Urdu)")
    }

    @Test fun `settings say when the Bengali voice is in use`() = runComposeUiTest {
        speaker = object : Speaking by Mute { override val voice = Voice.BENGALI; override val available = true }
        open()
        tap("You")
        onNodeWithText("Using the phone's Bengali voice.").assertExists()
        absent("Urdu or Hindi", "Urdu voice", "Hindi voice", "voice yet")
    }

    /** A Bengali voice the phone claims to have, which then didn't play. */
    private val unplayed = object : Speaking by Mute { override val voice = Voice.BENGALI; override val available = true; override val silent = true }

    @Test fun `settings offer help when the Bengali voice did not play`() = runComposeUiTest {
        speaker = unplayed
        open()
        tap("You")
        onNodeWithText("The voice isn't ready").assertExists()
        onNodeWithText("Install the Bengali voice", substring = true).assertExists()
        onNodeWithText("Check again").assertExists()
        absent("Using the phone's", "Urdu or Hindi", "Hindi (or Urdu)")
    }

    @Test fun `a Bengali line that did not play points to the Progress tab`() = runComposeUiTest {
        speaker = unplayed
        open()
        tap("Library"); tap("Search")
        onNode(hasSetTextAction()).performTextInput("পরীক্ষা"); waitForIdle()
        tap("porikkha")
        onNodeWithText("install it from the Profile tab", substring = true).assertExists()
        absent("Today tab")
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
        tap("Back to today"); tap("Practise"); tap("My words"); tap("porikkha")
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
        tap("Practise"); tap("My words")
        onNodeWithText("Press and hold any word", substring = true).assertExists()
        absent("story", "phrase")
        back(); tap("You")
        onNodeWithText("Mostly new words", substring = true).assertExists()
        onNodeWithText("Learning now").assertExists()
        onNodeWithText("New words a day").assertExists()
        absent("theme", "come up more often", "New phrases", "No English")
    }

    @Test fun `advice about unclear meaning does not send to what is hidden`() = runComposeUiTest {
        store.rate("t1", Felt.HARD, 0, 0, stops = mapOf(Stop.MEANING to 6))
        open()
        tap("You")
        onNodeWithText("Mostly the meaning", substring = true).assertExists()
        absent("Several voices")
    }

    @Test fun `No English can still be turned off where a backup left it on`() = runComposeUiTest {
        store.update { it.copy(urduOnly = true) }
        open()
        tap("You")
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

    private fun ComposeUiTest.layout(text: String): TextLayoutResult {
        val out = mutableListOf<TextLayoutResult>()
        onAllNodesWithText(text, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(out) }
        return out.single()
    }
    /** Left to right in the phone's own letters, whatever Bengali font it has, from the left edge. */
    private fun assertBengali(laid: TextLayoutResult) {
        val style = laid.layoutInput.style
        assertEquals(ResolvedTextDirection.Ltr, laid.getParagraphDirection(0))
        assertEquals(TextDirection.Ltr, style.textDirection)
        assertEquals(FontFamily.Default, style.fontFamily)
        assertEquals(style.fontSize.value * 1.5f, style.lineHeight.value, 0.01f)
        assertEquals(0f, laid.getLineLeft(0), 1f)
    }

    @Test fun `a Bengali line is drawn left to right and not in Nastaliq`() = runComposeUiTest {
        open()
        tap("Test recording")
        tap("Skip ahead"); tap("Build it up"); tap("I followed that")
        assertBengali(layout("এটা বড় পরীক্ষা।"))
    }

    @Test fun `a Bengali line stays on the left where the screen runs right to left`() = runComposeUiTest {
        // Only the first script shown, and No English from a restored backup: the app then runs right to left.
        store.update { it.copy(urduOnly = true, showHi = false) }
        open()
        tap("Test recording")
        tap("Skip ahead"); tap("Build it up"); tap("I followed that")
        assertBengali(layout("এটা বড় পরীক্ষা।"))
    }

    @Test fun `a word's other forms in Bengali are parted by an ordinary comma`() = runComposeUiTest {
        entries = "\nছোট\t\tchhoto\tadj#small~छोटो~ছোটো ছোটটা\t\t\n"
        open()
        tap("Library"); tap("Search")
        onNode(hasSetTextAction()).performTextInput("ছোট"); waitForIdle()
        tap("chhoto")
        onNodeWithText("ছোটো, ছোটটা").assertExists()
    }

    @Test fun `with No English a Bengali word is looked up in the Bengali Wiktionary`() = runComposeUiTest {
        store.update { it.copy(urduOnly = true, showHi = false) }
        // By itself: a word's page is a window of its own, which brings its own way of opening links.
        setContent { CompositionLocalProvider(LocalUriHandler provides links, LocalTongue provides Tongue(Words(""), true, false)) { Column { LookUp(remember { make {} }, Line("পরীক্ষা", "", "", "")) } } }
        tap("On Wiktionary")
        assertTrue(opened.single().startsWith("https://bn.wiktionary.org/wiki/"), opened.single())
    }

    /** A learner of the Devanagari only, whose language here has none. */
    private fun devanagariOnly() = store.update { it.copy(showUr = false, showRo = false) }

    @Test fun `the listening question offers Bengali lines, without their full stop`() = runComposeUiTest {
        devanagariOnly()
        // Lines long enough to be asked about, one recording to ask about and one to take the wrong answers from.
        recordings = "\n# t3 | 1 | Longer talk | Test data | Test speaker | 30.0\n= 0.0 | 4.0 | আমার একটা বড় বই আছে। |  | amar ekta boro boi ache | I have a big book\n" +
            "\n# t4 | 1 | Other talk | Test data | Test speaker | 30.0\n= 0.0 | 4.0 | তুমি কি আজ বাড়ি যাবে? |  | tumi ki aj bari jabe | Will you go home today?\n" +
            "= 4.0 | 8.0 | আমরা কাল নতুন বাজারে যাব। |  | amra kal notun bajare jabo | We will go to the new market tomorrow\n"
        open()
        tap("Longer talk"); tap("Skip ahead"); tap("Answer the questions")
        for (line in listOf("আমার একটা বড় বই আছে", "তুমি কি আজ বাড়ি যাবে", "আমরা কাল নতুন বাজারে যাব"))
            assertBengali(layout(line))
        absent("আছে।", "যাবে?", "যাব।")
        tap("আমার একটা বড় বই আছে")
        onNodeWithText("তুমি কি আজ বাড়ি যাবে").assertIsNotEnabled()
    }

    @Test fun `a search result for a Bengali word shows that word`() = runComposeUiTest {
        devanagariOnly()
        open()
        tap("Library"); tap("Search")
        onNode(hasSetTextAction()).performTextInput("পরীক্ষা"); waitForIdle()
        onNode(hasText("পরীক্ষা") and hasClickAction() and hasSetTextAction().not()).assertExists()
    }

    @Test fun `a Bengali recording and a kept word are not blank without Devanagari`() = runComposeUiTest {
        devanagariOnly()
        open()
        tap("Test recording")
        tap("Skip ahead"); tap("Build it up"); tap("I followed that")
        assertBengali(layout("এটা বড় পরীক্ষা।"))
        back(); tap("Library"); tap("Search")
        onNode(hasSetTextAction()).performTextInput("পরীক্ষা"); waitForIdle()
        onNode(hasText("পরীক্ষা") and hasClickAction() and hasSetTextAction().not()).performClick(); waitForIdle()
        tap("Keep this word"); back(); back(); tap("Practise"); tap("My words")
        onNodeWithText("পরীক্ষা").assertExists()
    }

    @Test fun `a Bengali word being learnt is named on Progress`() = runComposeUiTest {
        devanagariOnly()
        learnt = "ছোট"
        entries = "\nছোট\t\tchhoto\tadj#small~~\t\t\n"
        store.words[learnt] = Known(-4f, 1, day)
        repeat(40) { store.words["لفظ${2501 + it}"] = Known(-4f, 1, day) }
        open()
        tap("You")
        onNodeWithText("Learning now").assertExists()
        onNode(hasText("ছোট") and hasClickAction()).assertExists()
    }

    /** A word whose head and other forms have no Devanagari, opened from search. */
    private fun ComposeUiTest.openSmall() {
        open()
        tap("Library"); tap("Search")
        onNode(hasSetTextAction()).performTextInput("ছোট"); waitForIdle()
        onNode(hasText("ছোট") and hasClickAction() and hasSetTextAction().not()).performClick(); waitForIdle()
    }

    @Test fun `a word without Devanagari lists its Bengali forms and isn't called a form of itself`() = runComposeUiTest {
        devanagariOnly()
        entries = "\nছোট\t\tchhoto\tadj#small~~ছোটো ছোটটা\t\t\n"
        openSmall()
        onNodeWithText("Its other forms").assertExists()
        onNodeWithText("ছোটো, ছোটটা").assertExists()
        absent("It's a form of this word")
        // One of those forms still says which word it belongs to.
        back(); env.ask(Asked(Line("ছোটো", "", "", ""), Line("ছোটো", "", "", ""))); waitForIdle()
        onNodeWithText("It's a form of this word:").assertExists()
    }

    @Test fun `Bengali forms stay listed where roman is chosen, which they have none of`() = runComposeUiTest {
        store.update { it.copy(showUr = false, showHi = false, showRo = true) }
        entries = "\nছোট\t\tchhoto\tadj#small~~ছোটো ছোটটা\t\t\n"
        open()
        tap("Library"); tap("Search")
        onNode(hasSetTextAction()).performTextInput("ছোট"); waitForIdle()
        tap("chhoto")
        onNodeWithText("ছোটো, ছোটটা").assertExists()
        absent("It's a form of this word")
    }
}
