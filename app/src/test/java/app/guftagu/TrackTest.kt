package app.guftagu

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowMediaPlayer
import java.io.File
import java.util.concurrent.TimeUnit

/** Words that shrink away, as a learner goes through them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class TrackTest {
    @get:Rule val ui = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>() as GuftaguApp
    private var day = 20500L
    private var t: (String) -> String = { it }

    @Before fun start() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }; app.today = { day }
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(400_000, 0) }
        app.store.update { it.copy(welcomed = true, level = 3, teacher = false) }
    }
    @After fun close() = scenario.close()
    /** Keeps the longest word of the first line of each of [n] built-in recordings, as if held there. */
    private fun keep(n: Int) = app.content.clips.take(n).map { c -> val seg = c.segments[0]; val w = Content.words(seg.line.ur).filter { "w-$it" !in app.store.kept }.maxBy { it.length }
        Kept(Follow.cut(seg.line, Examples.spot(seg.line.ur, w)!!)!!, seg.line, day, c.id, seg.start).also(app.store::keep) }
    private fun open() { scenario = ActivityScenario.launch(MainActivity::class.java); ui.waitForIdle() }
    private fun tap(k: String) { val n = ui.onAllNodes(hasText(t(k)) and hasClickAction()).onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun has(k: String) = ui.onAllNodesWithText(t(k), substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun pass(seconds: Long) { repeat(seconds.toInt() * 10) { ui.mainClock.advanceTimeBy(100); ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS) }; ui.waitForIdle() }
    private fun shot(name: String) {
        ui.waitForIdle(); val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last()
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); scenario.onActivity { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("track-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (app.store.settings.urduOnly) ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).forEach { assertFalse("$name shows \"$it\"", Regex("[A-Za-z{}]").containsMatchIn(it)) } }
    }
    private fun track() { tap("Practise"); tap("My words"); tap("Words that shrink away") }

    @Test fun untilItIsEmpty() {
        val words = keep(3); open(); track(); assertTrue(has("3 words you kept")); shot("start"); tap("Start listening")
        assertTrue(has("3 words left")); assertFalse("no text at first", words.any { has(it.word.hi) }); shot("playing")
        // Nobody touches it, and it goes on by itself.
        val clips = mutableSetOf<String>(); repeat(80) { pass(1); scenario.onActivity { a -> words.forEach { k -> if (a.env.clips.on(a.env.clip(k.clip)!!)) clips += k.clip } } }; assertEquals("each comes round", 3, clips.size)
        // With the word open it waits.
        tap("Show the word"); assertTrue(words.any { has(it.word.hi) }); shot("open"); val before = app.store.kept.size; pass(40); assertTrue(words.any { has(it.word.hi) }); assertEquals(before, app.store.kept.size)
        tap("Easy now, take it out"); assertTrue(has("2 words left")); assertTrue(has("Taken out")); assertEquals(2, Track.words(app.store).size); shot("two")
        tap("Put it back"); assertTrue(has("3 words left")); assertEquals(3, Track.words(app.store).size)
        tap("Pause"); scenario.onActivity { assertFalse(it.env.clips.playing) }; pass(20); scenario.onActivity { assertFalse("paused is paused", it.env.clips.playing) }; tap("Carry on")
        repeat(3) { tap("Easy now, take it out") }; assertTrue(has("The track is empty!")); assertFalse(has("More of my words")); shot("empty"); scenario.onActivity { assertFalse(it.env.clips.playing) }
        assertTrue("still in Recall", words.all { it.id in app.store.kept }); tap("Finish"); assertTrue(has("Every word is easy now"))
        tap("Words that shrink away"); assertTrue(has("You've called every word easy.")); tap("Put them all back"); assertTrue(has("3 words you kept"))
    }

    @Test fun moreThanOneTrack() { keep(12); open(); track(); assertTrue(has("10 words you kept")); tap("Start listening"); repeat(10) { tap("Easy now, take it out") }; tap("More of my words"); assertTrue(has("2 words you kept")) }

    @Test fun wordsNobodySays() {
        listOf("قسطنطنیہ", "ہپوپوٹیمس", "ٹمبکٹو").forEach { app.store.keep(Kept(Line(it, "", "", ""), Line("$it ہے یہاں", "", "", ""), day)) }
        open(); track(); assertTrue(has("Nobody says the words left")); assertFalse(has("Start listening")); shot("nobody")
    }

    @Test fun inUrduAndHindiAndLarge() { org.robolectric.RuntimeEnvironment.setQualifiers("w360dp-h640dp-xhdpi"); org.robolectric.RuntimeEnvironment.setFontScale(1.5f); keep(3)
        for (hi in listOf(false, true)) { app.store.update { it.copy(urduOnly = true, showHi = hi, readsHi = hi, readsUr = !hi, showUr = !hi, showRo = false) }; if (hi) scenario.close(); open()
            t = { k -> app.words.find(k, hi, app.store.settings.hindiFirst) ?: k }; track(); shot("only-$hi"); tap("Start listening"); tap("Show the word"); shot("only-open-$hi"); repeat(3) { tap("Easy now, take it out") }; shot("only-empty-$hi"); app.store.kept.keys.toList().forEach { app.store.easy(it, false) } }
    }
}
