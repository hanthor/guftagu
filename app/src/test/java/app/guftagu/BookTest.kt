package app.guftagu

import android.graphics.Bitmap
import android.graphics.Canvas
import android.speech.tts.TextToSpeech
import androidx.compose.ui.semantics.SemanticsActions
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
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.ShadowTextToSpeech
import java.io.File
import java.util.Locale

/** A picture book and the videos for beginners, as a beginner goes through them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class BookTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp
    private var only: Boolean? = null

    @Before fun start() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(60_000, 0) }
        ui.runOnUiThread { app.store.update { it.copy(level = 1, welcomed = true) } }; ui.waitForIdle()
    }
    private fun say(en: String) = only?.let { app.words.find(en, it, app.store.settings.hindiFirst) ?: error("No Urdu for $en") } ?: en
    private fun tap(en: String) = say(en).let { t -> val node = ui.onAllNodes((hasText(t, substring = true) or hasContentDescription(t)) and hasClickAction() and isEnabled()).onFirst(); runCatching { node.performScrollTo() }; node.performClick(); ui.waitForIdle() }
    private fun has(en: String) = ui.onAllNodesWithText(say(en), substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun back() { ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun shot(name: String) {
        ui.waitForIdle()
        if (only != null) ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + listOfNotNull(n.config.getOrNull(SemanticsActions.OnClick)?.label))
                .forEach { t -> assertFalse("$name shows \"$t\"", Regex("[A-Za-z]").containsMatchIn(t.replace("bonsaipropaganda", "").replace("Comprehensible Hindi", "").replace("BookBox Urdu", "").replace("BookBox Hindi", "").replace("Easy Urdu Stories", "").replace("Bolti Kitabain", "").replace("Taleem-ki-Dunya", "").replace("NCERT Urdu", ""))) } }
        val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last { it.height > 500 }; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("book-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    /** Picks the first picture, and says whether it was right. */
    private fun answer(): Boolean {
        ui.onAllNodes(hasContentDescription(say("Picture %d").substringBefore('%'), substring = true) and hasClickAction()).onFirst().performScrollTo().performClick(); ui.waitForIdle()
        return ui.onAllNodesWithContentDescription(say("Not this one")).fetchSemanticsNodes().isEmpty()
    }

    @Test fun aWholeBook() {
        app.store.update { it.withSpectrum(3) }
        val b = app.content.books[0]
        tap("Library"); tap("Picture books"); assertTrue(has("For your level")); shot("shelf"); tap(b.title)
        fun plays(l: Leaf) = ui.activity.env.clips.on(b.clip, l.start)
        assertTrue("it reads at once", plays(b.leaves[0])); assertFalse("no words yet", has(b.leaves[0].line.ur)); shot("first")
        tap("Next page"); assertTrue(plays(b.leaves[1])); tap("Show the words"); assertTrue(has(b.leaves[1].line.en)); shot("words"); tap("Hide the words"); assertFalse(has(b.leaves[1].line.en))
        back(); assertTrue("back is a page back", plays(b.leaves[0])); tap("Next page")
        repeat(b.leaves.size - 2) { tap("Next page") }; tap("Now find the pictures")
        var right = 0; var asked = 0
        while (has("Which picture is this about?")) {
            val leaf = b.leaves.first { plays(it) }; assertTrue(leaf.asked); assertFalse("not written before the pick", has(leaf.line.en)); if (asked == 0) shot("which")
            if (answer()) right++; asked++; assertFalse("listening comes first at this level", has(leaf.line.en)); assertTrue("replayed, or still on it", plays(leaf)); if (asked == 1) shot("picked")
            if (ui.onAllNodes(hasText("Now see the words") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()) tap("Now see the words") else tap("Next")
        }
        assertTrue(has("You found $right of $asked by ear")); assertFalse(has(b.leaves[2].line.en)); tap("Show the words"); assertTrue(has(b.leaves[2].line.en)); shot("text"); ui.onNodeWithText("Written by", substring = true).performScrollTo(); shot("credit")
        assertTrue("book:${b.id}" !in app.store.finished); tap("Finish"); assertTrue("book:${b.id}" in app.store.finished); assertTrue(app.store.words.isNotEmpty()); assertTrue(has("For your level"))
    }

    @Test fun everyPictureOpens() {
        val phone = ui.activity.env.phone; val used = app.content.books.flatMap { b -> b.leaves.map { b.picture(it) } }.toSet()
        used.forEach { assertNotNull(it, phone.image(it)) }; assertEquals("none left over", used, app.assets.list("${Language.folder()}/books")!!.map { "books/$it" }.toSet())
        val voices = app.assets.list("${Language.folder()}/voices")!!.toSet(); app.content.books.forEach { assertTrue(it.id, "${it.clip.id}.ogg" in voices) }
    }

    @Test fun onTodayForABeginner() { assertTrue(has("Picture book")); shot("today"); tap(app.content.books[0].title); assertTrue(has("Look at the picture and listen.")) }

    @Test fun videosForBeginners() {
        val all = app.content.watch
        tap("Library"); tap("Videos"); tap("Videos for beginners"); assertTrue(has("Next for you")); shot("videos"); tap(all[0].title); assertTrue(has("YouTube will see your visit")); shot("video")
        tap("I've watched it"); assertTrue("watch:${all[0].video}" in app.store.finished); assertTrue(has(all[1].title)); back(); assertTrue(has("Watched: 1 of ${all.size}"))
    }

    @Test fun withNoEnglish() { for (hi in listOf(true, false)) {
        only = hi; ui.runOnUiThread { app.store.update { it.copy(urduOnly = true, showHi = hi, readsHi = hi, readsUr = !hi, showUr = !hi, showRo = false) } }; ui.waitForIdle()
        tap("Library"); tap("Picture books"); shot("only-$hi-shelf"); tap(app.content.books[2].title); shot("only-$hi-first"); repeat(app.content.books[2].leaves.size - 1) { tap("Next page") }; tap("Now find the pictures"); shot("only-$hi-which"); answer(); shot("only-$hi-picked")
        repeat(app.content.books[2].leaves.size + 6) { back() }; tap("Library"); if (!has("Videos")) back(); tap("Videos"); tap("Videos for beginners"); shot("only-$hi-videos"); repeat(2) { back() }
    } }

    /** The simpler words for a line can be heard, like every other line. */
    @Test fun aSimplerLineCanBeHeard() {
        ShadowTextToSpeech.reset(); ShadowTextToSpeech.addLanguageAvailability(Locale("hi", "IN"))
        val w = app.content.stories[0].vocab.first { app.words.plain(it.en) != null }; val simple = app.words.plain(w.en)!!
        only = true; ui.runOnUiThread { app.store.update { it.copy(urduOnly = true, showHi = true, readsHi = true, showRo = false) } }; ui.activityRule.scenario.recreate(); ui.waitForIdle()
        shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).onInitListener.onInit(TextToSpeech.SUCCESS); ui.waitForIdle()
        ui.runOnUiThread { ui.activity.env.ask(Asked(w, w)) }; ui.waitForIdle(); tap("In simpler words"); shot("simpler")
        // Each Listen on the page, and what it says.
        val listens = ui.onAllNodes(hasText(say("Listen")) and hasClickAction()); val heard = List(listens.fetchSemanticsNodes().size) { i -> listens[i].performScrollTo().performClick(); ui.waitForIdle(); shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).lastSpokenText.toString() }
        assertTrue("$heard", simple.hi in heard)
    }
}
