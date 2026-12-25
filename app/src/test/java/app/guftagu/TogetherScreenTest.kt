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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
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
        assertTrue(has("दिखाइए")); assertFalse("no hint until asked", has("Show me")); shot("point"); tap("Picture 2"); shot("pointed"); tap("I'm lost"); shot("meaning"); assertTrue(has("क्या वे समझ गए?")); assertFalse(has("Knew it")); tap("अभी नहीं")
        var n = 0; val seen = mutableSetOf<String>()
        while (!has("Well done, both of you.")) { assertTrue(n++ < 20)
            for ((k, name) in listOf("Listen and do it" to "do", "Say what this is" to "name", "Answer with the words below" to "talk")) if (has(k) && seen.add(k)) shot(name)
            tap(if (has("Answer with the words below")) "आगे" else "हाँ, आ गया") }
        assertEquals(3, seen.size); shot("end"); assertTrue(has("शुक्रिया")); assertTrue(has("To practise again")); assertEquals(app.store.day(), app.store.finished[TOGETHER]); assertTrue(app.store.words.values.any { it.sure < 0 })
        val words = app.store.words.toMap(); ui.activityRule.scenario.recreate(); ui.waitForIdle(); assertEquals("counted once", words, app.store.words.toMap()); assertTrue(has("Well done"))
        tap("Another round"); assertTrue(has("दो-तीन बार कहिए")); tap("आगे")
    }

    @Test fun someWordsAndAnUrduReader() {
        app.store.finish(TOGETHER); ui.waitForIdle(); tap("Practise with someone"); tap("اردو"); shot("start-urdu-helper"); assertTrue(has("آپ کو پڑھانا نہیں ہے")); tap("Start"); shot("point-urdu-helper"); repeat(5) { tap("ہاں، آ گیا") }; repeat(4) { tap("ہاں، آ گیا") }; repeat(3) { tap("ہاں، آ گیا") }
        shot("talk-urdu-helper"); tap("What did they ask?"); tap("آگے"); tap("آگے"); assertTrue(has("Well done"))
    }

    @Test fun withoutEnglish() {
        app.store.finish(TOGETHER); app.store.update { it.copy(urduOnly = true, showUr = true, showHi = false, showRo = false, lean = "ur") }; ui.waitForIdle()
        fun look(name: String) { shot("urdu-$name"); ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { x -> x.config.getOrNull(SemanticsProperties.Text).orEmpty().forEach { assertFalse(it.text, latin(it.text)) } } }
        tap("کسی کے ساتھ مشق کیجیے"); look("start"); tap("شروع"); look("point"); repeat(5) { tap("ہاں، آ گیا") }; look("do"); repeat(4) { tap("ہاں، آ گیا") }; look("name"); repeat(3) { tap("ہاں، آ گیا") }; look("talk"); tap("آگے"); tap("آگے"); look("end")
    }
}
