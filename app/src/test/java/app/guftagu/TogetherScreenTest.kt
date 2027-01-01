package app.guftagu

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowTextToSpeech
import java.io.File

/** A learner and a helper go through a session with one phone, as a beginner and their aunt would. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class TogetherScreenTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp

    @Before fun start() { slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }; app.store.update { it.copy(level = 1, welcomed = true, teacher = false) }; ui.waitForIdle() }
    private fun tap(text: String) { val n = ui.onAllNodes((hasText(text, substring = true) or hasContentDescription(text)) and hasClickAction()).onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun has(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) { ui.waitForIdle(); val v = ui.activity.window.decorView; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("together-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }

    private fun latin(text: String) = Regex("[A-Za-z]{2,}").containsMatchIn(text)
    /** The learner knows nothing and the helper no English: everything the helper needs is in their own letters, and the learner meets each word, with its meaning, before it is asked for. */
    @Test fun neitherKnowsTheOthersLanguage() {
        tap("Practise with someone"); shot("start"); assertTrue(has("आपको पढ़ाना नहीं है")); tap("Start")
        assertTrue(has("दो-तीन बार कहिए")); assertTrue(has("Just listen")); shot("meet"); assertTrue("what to say when stuck", has("Say it again")); repeat(4) { tap("आगे") }
        assertTrue(has("इंतज़ार कीजिए")); assertFalse("no hint until asked", listOf("Show me", "Where", "Which picture", "Now find").any(::has)); shot("point"); tap("Picture 2"); shot("pointed"); tap("I'm lost"); shot("meaning"); assertTrue(has("क्या वे समझ गए?")); assertFalse(has("Knew it")); tap("अभी नहीं")
        // The first is a kite, too rare a word to be kept count of; the next is milk.
        tap("अभी नहीं")
        var n = 0; val seen = mutableSetOf<String>()
        while (!has("Well done, both of you.")) { assertTrue(n++ < 20); assertFalse("nothing to say that was only met today", has("Say what this is"))
            for ((k, name) in listOf("Listen and do it" to "do", "Answer with the words below" to "talk")) if (has(k) && seen.add(k)) shot(name)
            tap(if (has("Answer with the words below")) "आगे" else "हाँ, आ गया") }
        assertEquals(2, seen.size); shot("end"); assertTrue(has("धन्यवाद")); assertTrue(has("To practise again")); assertEquals(app.store.day(), app.store.finished[TOGETHER]); assertTrue(app.store.words.values.any { it.sure < 0 })
        fun shown() = ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
        val before = shown(); val words = app.store.words.toMap(); ui.activityRule.scenario.recreate(); ui.waitForIdle(); assertEquals("counted once", words, app.store.words.toMap()); assertEquals("the same words after a turn of the phone", before, shown())
        tap("Another round"); assertTrue(has("दो-तीन बार कहिए")); tap("आगे")
    }

    /** Three words they knew by ear yesterday, so that today they can be asked to say them. */
    private fun knownYesterday() = ui.runOnUiThread { for (id in listOf("chai", "water", "milk")) for (w in Content.words(Together.THINGS.first { it.first == id }.second.ur)) app.store.words[w] = Known(1f, 1, app.store.day() - 1) }

    @Test fun someWordsAndAnUrduReader() {
        knownYesterday(); app.store.finish(TOGETHER); ui.waitForIdle(); tap("Practise with someone"); tap("اردو"); shot("start-urdu-helper"); assertTrue(has("آپ کو پڑھانا نہیں ہے")); tap("Start"); assertTrue(has("آپ کو چائے زیادہ پسند ہے یا کافی؟")); shot("small-urdu-helper"); tap("Next"); shot("point-urdu-helper"); repeat(5) { tap("ہاں، آ گیا") }; repeat(4) { tap("ہاں، آ گیا") }; assertTrue(has("Say what this is")); shot("name"); repeat(3) { tap("بالکل ہماری طرح"); tap("آگے") }
        shot("talk-urdu-helper"); tap("What did they ask?"); tap("آگے"); tap("آگے"); assertTrue(has("Well done"))
    }

    @Test fun withoutEnglish() {
        knownYesterday(); app.store.finish(TOGETHER); app.store.update { it.copy(urduOnly = true, showUr = true, showHi = false, showRo = false, lean = "ur") }; ui.waitForIdle()
        fun look(name: String) { shot("urdu-$name"); ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { x -> x.config.getOrNull(SemanticsProperties.Text).orEmpty().forEach { assertFalse(it.text, latin(it.text)) } } }
        tap("کسی کے ساتھ مشق کیجیے"); look("start"); tap("شروع"); look("small"); tap("آگے"); look("point"); repeat(5) { tap("ہاں، آ گیا") }; look("do"); repeat(4) { tap("ہاں، آ گیا") }; look("name"); tap("ابھی نہیں"); look("name-again"); repeat(3) { tap("بالکل ہماری طرح"); tap("آگے") }; look("talk"); tap("آگے"); tap("آگے"); look("end"); tap("ختم"); tap("کسی کے ساتھ مشق کیجیے")
        tap("تصویروں سے کہانی"); look("story-start"); tap("شروع"); tap("آگے"); look("story-see"); repeat(6) { tap("آگے") }; look("story-tell"); tap("آگے"); look("story-recall"); tap("آگے"); look("story-end")
    }

    /** Our own stories come first: six pictures, and something to ask about each. */
    @Test fun aStoryOfOurOwn() {
        tap("Practise with someone"); tap("Some words"); tap("Make up a story from pictures"); tap("Start"); tap("Next")
        assertTrue(has("माँ बेटी को क्या दे रही हैं?")); shot("own-see"); tap("What did they ask?"); assertTrue(has("What is the mother giving her daughter?")); tap("आगे")
        assertTrue(has("बेंच पर कौन बैठा है?")); repeat(5) { tap("आगे") }
        assertTrue(has("Now tell the whole story")); assertEquals(6, ui.onAllNodesWithContentDescription("Picture", substring = true).fetchSemanticsNodes().size); shot("own-tell"); tap("आगे"); tap("आगे")
        assertTrue(has("Well done")); assertTrue("$TOGETHER:tray" in app.store.finished)
    }

    /** As if they had told all of our own stories, and [more]. */
    private fun told(vararg more: String) = ui.runOnUiThread { (Wordless.STORIES.map { it.id } + more).forEach { app.store.finish("$TOGETHER:$it") } }

    @Test fun aStoryFromPictures() {
        told(); tap("Practise with someone"); assertFalse("not before they know a few words", has("Make up a story from pictures")); tap("Some words"); tap("Make up a story from pictures"); shot("story-start"); tap("Start"); tap("Next")
        assertTrue(has("यहाँ क्या हो रहा है?")); assertTrue(has("Say what you see")); assertTrue(has("To ask for a word:")); shot("story-see"); tap("What did they ask?"); assertTrue(has("What is happening here?")); tap("आगे")
        assertTrue(has("फिर क्या हुआ?")); repeat(4) { tap("आगे") }
        assertTrue(has("Now tell the whole story")); assertEquals(5, ui.onAllNodesWithContentDescription("Picture", substring = true).fetchSemanticsNodes().size); shot("story-tell"); tap("आगे")
        assertTrue(has("without looking")); assertEquals(0, ui.onAllNodesWithContentDescription("Picture", substring = true).fetchSemanticsNodes().size); shot("story-recall"); tap("Show the pictures"); assertEquals(5, ui.onAllNodesWithContentDescription("Picture", substring = true).fetchSemanticsNodes().size); tap("आगे")
        assertTrue(has("Well done")); assertTrue(has("Pictures by")); assertEquals(app.store.day(), app.store.finished["$TOGETHER:croc"]); shot("story-end")
        tap("Another round"); assertTrue(has("यहाँ क्या हो रहा है?")); repeat(7) { tap("आगे") }; assertTrue("another story", "$TOGETHER:read" in app.store.finished)
        tap("I like to read"); assertTrue(has("Look at the picture and listen"))
    }

    /** An old tale gives one drawing, and is there to read afterwards. */
    @Test fun aStoryFromOneDrawing() {
        told("croc", "read"); tap("Practise with someone"); tap("Some words"); tap("Make up a story from pictures"); tap("Start"); tap("Next")
        assertTrue(has("यहाँ क्या हो रहा है?")); shot("drawing-see"); tap("आगे"); assertTrue(has("इससे पहले क्या हुआ होगा?")); assertTrue(has("Say what you think")); tap("आगे"); assertTrue(has("अब आगे क्या होगा?")); tap("आगे")
        assertTrue(has("what came first")); assertEquals(1, ui.onAllNodesWithContentDescription("Picture", substring = true).fetchSemanticsNodes().size); shot("drawing-tell"); tap("आगे")
        assertEquals(0, ui.onAllNodesWithContentDescription("Picture", substring = true).fetchSemanticsNodes().size); tap("Show the picture"); assertEquals(1, ui.onAllNodesWithContentDescription("Picture", substring = true).fetchSemanticsNodes().size); tap("आगे")
        assertTrue(has("Well done")); assertTrue(has("E. Boyd Smith")); assertTrue("$TOGETHER:kachhua" in app.store.finished); shot("drawing-end"); tap("The tortoise who couldn't keep quiet"); assertTrue(has("told in our own words"))
    }

    /** A helper who can't read, or not these letters, hears what to do in their own language. */
    @Test fun theHelperCanHearItInstead() {
        ShadowTextToSpeech.reset(); ShadowTextToSpeech.addLanguageAvailability(java.util.Locale("hi", "IN")); ui.activityRule.scenario.recreate(); val t = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()); t.onInitListener.onInit(android.speech.tts.TextToSpeech.SUCCESS); ui.waitForIdle()
        fun heard(text: String) = t.spokenTextList.any { text in it }
        tap("Practise with someone"); shot("voice-start"); assertTrue(has("पढ़ना न चाहें")); tap("सुनिए"); assertTrue(t.spokenTextList.toString(), heard("आपको पढ़ाना नहीं है"))
        tap("Start"); shot("voice-meet"); tap("सुनिए"); assertTrue(t.spokenTextList.toString(), heard("तस्वीर पर उँगली रखिए"))
        repeat(4) { tap("आगे") }; tap("सुनिए"); assertTrue(t.spokenTextList.toString(), heard("इंतज़ार कीजिए")); shot("voice-point"); assertEquals("only the helper's, so the learner isn't told the word", 0, ui.onAllNodesWithText("Listen", substring = false).fetchSemanticsNodes().size)
    }

    /** What they were told is in a file that no backup takes. */
    @Test fun aNoteFromSmallTalkStaysOnThePhone() {
        tap("Practise with someone"); tap("Some words"); tap("Start"); ui.onNodeWithTag("smallnote").performTextInput("only green tea"); shot("small"); tap("Next"); assertTrue(has("इंतज़ार कीजिए"))
        assertTrue("green tea" in File(app.noBackupFilesDir, "smalltalk.json").readText()); assertFalse("green tea" in File(app.filesDir, "progress.json").readText())
    }

    @Test fun anEverydaySituation() {
        tap("Practise with someone"); assertFalse(has("Everyday situations")); tap("Some words"); tap("Everyday situations"); shot("strip-start"); tap("Start"); tap("Next")
        assertTrue(has("दरवाज़े पर मेहमान आया है।")); shot("strip-see"); repeat(4) { tap("आगे") }
        assertTrue(has("Now tell the whole story")); assertEquals(4, ui.onAllNodesWithContentDescription("Picture", substring = true).fetchSemanticsNodes().size); shot("strip-tell"); tap("आगे")
        assertTrue(has("without looking")); assertEquals(0, ui.onAllNodesWithContentDescription("Picture", substring = true).fetchSemanticsNodes().size); tap("Show the pictures"); assertEquals(4, ui.onAllNodesWithContentDescription("Picture", substring = true).fetchSemanticsNodes().size); tap("आगे")
        assertTrue(has("Well done")); assertTrue(has("Welcoming a guest")); assertTrue("$TOGETHER:strip:guest" in app.store.finished); shot("strip-end")
    }
}
