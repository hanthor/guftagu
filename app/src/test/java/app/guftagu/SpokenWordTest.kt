package app.guftagu

import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Looper
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowMediaPlayer
import java.io.File
import java.time.Duration

/** Plays recordings and watches which word is marked as time goes by. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class SpokenWordTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp
    private lateinit var player: MediaPlayer

    @Before fun start() {
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(200_000, 0) }
        ShadowMediaPlayer.setCreateListener { p, _ -> player = p }
        app.store.update { it.copy(welcomed = true, teacher = false, showUr = true, showHi = true, showRo = true) }; ui.waitForIdle()
    }
    private fun tap(text: String, n: Int = 0) { val x = ui.onAllNodes(hasText(text, substring = true) and hasClickAction())[n]; runCatching { x.performScrollTo() }; x.performClick(); ui.waitForIdle() }
    private fun has(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String, dialog: Boolean = false) {
        ui.waitForIdle()
        val v = if (dialog) android.view.inspector.WindowInspector.getGlobalWindowViews().last() else ui.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun pass(ms: Long) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)); ui.waitForIdle() }
    /** The marked part of the text on screen that reads [s], or null. */
    private fun lit(s: String): String? = ui.onAllNodes(hasText(s), useUnmergedTree = true).fetchSemanticsNodes().flatMap { it.config[SemanticsProperties.Text] }.filter { it.text == s }
        .firstNotNullOfOrNull { t -> t.spanStyles.firstOrNull { it.item.background != Color.Unspecified }?.let { t.text.substring(it.start, it.end) } }
    private fun marked(l: Line) = listOf(lit(l.ur), lit(l.hi), lit(l.ro))
    private fun readAlong(theme: String, title: String, clip: Clip) {
        tap("Library"); tap("Real voices"); tap(theme); tap(title); tap("Skip ahead"); tap("Answer the questions"); clip.questions.forEach { tap(it.options[0]) }; tap("Build it up")
        while (has("I followed that")) tap("I followed that")
    }

    @Test fun theWordBeingSaidIsMarkedInEveryScript() {
        val clip = app.content.clips.first { it.id == "dar" }; val seg = clip.segments[0]
        readAlong("And then what happened", "Mastering fear", clip); assertEquals(listOf(null, null, null), marked(seg.line))
        tap("Read along"); assertTrue(has("Stop"))
        val seen = follow(seg) { app.store.update { it.copy(urduOnly = true) }; assertNotNull(lit(seg.line.ur)); shot("spoken-word-no-english"); app.store.update { it.copy(urduOnly = false) }; ui.waitForIdle() }
        val starts = Times.read(seg.beats); seg.line.hi.split(" ").forEachIndexed { i, w -> if (starts.getOrElse(i + 1) { 99f } - starts[i] > 0.1f) assertTrue("$w was marked", w in seen) }
        tap("Stop"); assertEquals(listOf(null, null, null), marked(seg.line))
    }

    /** Slower playback still counts in the recording's own time, so the marks keep step with it. */
    @Test @Config(shadows = [SlowPlayer::class]) fun slowerPlaybackKeepsStep() {
        val clip = app.content.clips.first { it.id == "dar" }; val seg = clip.segments[0]
        readAlong("And then what happened", "Mastering fear", clip); tap("Slower")
        assertEquals(0.75f, (shadowOf(player) as SlowPlayer).speed)
        follow(seg) {}
    }

    /** Lets a line play and checks, every few hundredths of a second, that the word marked is the one being said. Returns the words that were marked. */
    private fun follow(seg: Segment, midway: () -> Unit): Set<String> {
        val words = seg.line.hi.split(" "); val starts = Times.read(seg.beats).map { seg.start + it }; assertEquals(words.size, starts.size)
        fun at(t: Float) = words.getOrNull(starts.indexOfLast { it <= t })
        val seen = LinkedHashSet<String>(); var looks = 0; var right = 0; var paused = false
        while (true) {
            pass(40); val before = player.currentPosition / 1000f; if (before > seg.end - 0.2f) break
            // Looking takes a moment too.
            val w = lit(seg.line.hi); val t = player.currentPosition / 1000f; w?.let { seen += it }; looks++; if (w == at(before) || w == at(t)) right++
            // The app looks at the clock 20 times a second, so it may be a step behind, but never ahead.
            assertTrue("$w at $t, not ${at(t)}", w in listOf(at(t), at(before), at(before - 0.05f)))
            if (t > 3 && !paused) { paused = true; assertTrue(marked(seg.line).toString(), marked(seg.line).none { it == null }); shot("spoken-word"); midway() }
        }
        println("$right of $looks looks right on time, ${seen.size} words marked"); assertTrue("$right of $looks", looks > 50 && right > looks * 0.8)
        return seen
    }

    /** A line without word times lights up whole, with no word marked, and one that is timed carries on after it. */
    @Test fun aLineThatIsntSureIsMarkedWhole() {
        val clip = app.content.clips.first { c -> c.segments.any { it.beats.isEmpty() } && c.id == "mol" }; val i = clip.segments.indexOfFirst { it.beats.isEmpty() }; val seg = clip.segments[i]
        readAlong("Whole conversations", "Haggling for fish", clip)
        ui.onNodeWithText(seg.line.ro, substring = true).performScrollTo().performClick(); ui.waitForIdle(); pass(1000)
        assertEquals(listOf(null, null, null), marked(seg.line)); shot("spoken-line")
        assertTrue(clip.segments.any { it.beats.isNotEmpty() })
    }

    @Test fun anExampleCanStartAtTheWord() {
        val clip = app.content.clips.first { it.id == "dar" }; val seg = clip.segments[0]
        readAlong("And then what happened", "Mastering fear", clip)
        val x = ui.onNodeWithText(seg.line.hi, useUnmergedTree = true); x.performScrollTo()
        val out = ArrayList<TextLayoutResult>(); x.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(out)
        val held = "इंसान"; val at = out[0].getBoundingBox(seg.line.hi.indexOf(held) + 1).center
        x.performTouchInput { longClick(at) }; ui.waitForIdle(); ui.waitUntil(5000) { has("Real people saying it") }; ui.waitForIdle()
        shot("word-start", dialog = true)
        tap("From the word")
        val from = shadowOf(player).currentPositionRaw / 1000f; println("starts at $from")
        val all = app.content.clips.flatMap { it.segments }.filter { it.beats.isNotEmpty() && Examples.spot(it.line.ur, "انسان") != null }
        val mine = all.first { s -> s.whenSaid(Examples.spot(s.line.ur, "انسان")!!)!!.let { from in it - 0.2f..it } }
        pass(250); assertEquals(held, lit(mine.line.hi)); shot("word-started", dialog = true)
        while (player.currentPosition < mine.end * 1000 - 330) pass(20)
        assertNotNull(lit(mine.line.hi)); assertNotEquals("it moves on", held, lit(mine.line.hi))
        tap("Stop"); assertEquals("and comes back to the word asked about", held, lit(mine.line.hi))
    }

    @Test fun packsTakeTheirTimesFromTheAppOrTheirOwnFile() {
        val rows = "#xa\n0:::::\n0:::::::\n"
        val old = Packs(File(app.cacheDir, "p1"), { if (it == "test") rows else null }); val c = old.install(PacksTest.pack().inputStream()).clips
        assertTrue(c[0].segments.all { it.beats.isNotEmpty() }); assertTrue("a call without times still plays", c[1].segments.all { it.beats.isEmpty() })
        assertTrue(Packs(File(app.cacheDir, "p2")).install(PacksTest.pack().inputStream()).clips.all { x -> x.segments.all { it.beats.isEmpty() } })
    }

    /** The files that come with the app, one for each published pack. */
    @Test fun shippedTimesAreWellFormed() {
        val offers = org.json.JSONObject(File("../library/catalog.json").readText()).getJSONArray("packs").let { a -> (0 until a.length()).associate { a.getJSONObject(it).run { getString("id") to getInt("clips") } } }
        val files = File("src/main/assets/languages/ur/times").listFiles().orEmpty(); assertEquals(offers.keys, files.map { it.nameWithoutExtension }.toSet())
        var lines = 0; var timed = 0
        files.forEach { f -> val t = Times.parse(f.readText()); assertEquals(f.name, offers[f.nameWithoutExtension], t.size)
            t.values.flatten().forEach { r -> lines++; if (r.isNotEmpty()) timed++; assertTrue(r, r.all { it in '0'..'~' } && !r.endsWith('~')) } }
        println("$timed of $lines lines timed"); assertTrue(timed > lines * 0.7)
    }
}

/** The usual stand-in for Android's player knows nothing of speed. */
@Implements(MediaPlayer::class)
class SlowPlayer : ShadowMediaPlayer() {
    var speed = 1f; private var from = 0
    @Implementation fun getPlaybackParams() = PlaybackParams()
    @Implementation fun setPlaybackParams(p: PlaybackParams) { from = super.getCurrentPosition(); speed = p.speed; start() }
    @Implementation override fun getCurrentPosition() = super.getCurrentPosition().let { from + ((it - from) * speed).toInt() }
}
