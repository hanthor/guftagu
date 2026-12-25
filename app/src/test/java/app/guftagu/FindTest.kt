package app.guftagu

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowMediaPlayer
import java.io.File

/** Searching as a learner would, from the Library's front page. With GUFTAGU_PACKS set, the published recordings are on the phone too. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class FindTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp
    private var t: (String) -> String = { it }
    private val packs = System.getenv("GUFTAGU_PACKS")

    @Before fun start() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }; app.today = { 20500L }
        if (packs != null) { val to = File(app.filesDir, "packs"); to.deleteRecursively(); java.nio.file.Files.createSymbolicLink(to.toPath(), File(packs, "installed").toPath()); app.packs.load(); app.packs.remove(emptyList()) }
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(400_000, 0) }
        ui.runOnUiThread { app.store.update { it.copy(welcomed = true, level = 3) } }; ui.waitForIdle()
    }
    private fun set(f: (Settings) -> Settings) { ui.runOnUiThread { app.store.update(f) }; ui.waitForIdle() }
    private fun button(k: String) = ui.onAllNodes(hasText(t(k), substring = true) and hasClickAction() and !hasSetTextAction())
    private fun tap(k: String) { val n = button(k).onFirst(); runCatching { n.performScrollTo() }; n.performClick(); settle() }
    private fun has(k: String) = ui.onAllNodesWithText(t(k), substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun settle() { ui.waitForIdle(); ui.waitUntil(30_000) { !has("One moment…") && !has("Looking through the recordings…") } }
    private fun type(q: String) { ui.onNode(hasSetTextAction()).performTextReplacement(q); settle() }
    private fun typed() = ui.onNode(hasSetTextAction()).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text
    private fun down(k: String) = ui.onNode(hasScrollToNodeAction() and hasAnyDescendant(hasText(t("Words"))) or hasScrollToNodeAction()).performScrollToNode(hasText(t(k), substring = true))
    private fun search() { tap("Library"); tap("Search words, voices and stories") }
    private fun shot(name: String) {
        ui.waitForIdle(); val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last { it.height > 500 }
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("find-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun fromTheFrontPage() {
        tap("Library"); shot("front"); tap("Search words, voices and stories"); assertTrue(has("Hear how people say")); shot("before")
        type("chai"); assertTrue(has("Words") && has("Everything")); shot("chai"); assertTrue("a chip for each kind that has something", has("Words · "))
        type("mausam"); shot("mausam"); type("qzxqzx"); assertTrue(has("Nothing found")); assertFalse(has("Everything")); shot("nothing")
        type("mehmaan"); tap("Stories and talks · "); assertFalse(has("Words") && has("See all")); shot("talks")
        val story = app.content.allStories.first { s -> s.lines.any { "मेहमान" in it.hi } }.title; tap(story); assertFalse("it opens", has("Everything")); ui.onAllNodesWithContentDescription("Back").onFirst().performClick(); settle(); assertEquals("and the search is still there on coming back", "mehmaan", typed())
        type(""); assertTrue(has("Searched lately") && has("mehmaan")); shot("lately"); tap("mehmaan"); assertEquals("mehmaan", typed())
        type(""); tap("Clear the list"); assertFalse(has("Searched lately")); assertTrue(app.store.sought.isEmpty())
    }
    @Test fun aWordToTry() { search(); val w = app.dictionary.value.find(Line("", TRIES[(20500 * 8 % TRIES.size)], "", ""))!!.head.line; tap(w.ro); assertEquals(w.ro, typed()); assertTrue(has("Words · ")); shot("tried") }
    @Test fun aSlipIsForgiven() { search(); type("mausqm"); assertTrue(has("These come close.")); shot("slip") }

    @Test fun peopleSayingIt() {
        assumeTrue(packs != null); search()
        type("rain"); assertTrue("asked in English, answered by what people say", has("Real voices · ")); shot("rain"); tap("Real voices · "); shot("rain-voices")
        val play = ui.onAllNodesWithContentDescription("Play").onFirst(); play.performClick(); ui.waitForIdle(); assertTrue("the line plays from the list", ui.onAllNodesWithContentDescription("Stop").fetchSemanticsNodes().isNotEmpty()); shot("rain-playing"); assertTrue(has("Everything"))
        type("bahut achha"); shot("two-words"); type("shaadi"); shot("shaadi")
        val index = Search.clips(app.content.clips + app.packs.clips); val book = app.dictionary.value
        TRIES.forEach { w -> val h = book.find(Line("", w, "", "")); assertNotNull(w, h); val n = index.find(w, listOf(book.forms(h!!))).size; println("TRY $w ${h.head.line.ro} $n"); assertTrue("$w: $n", n >= 8) }
    }
    @Test fun nothingInEnglish() {
        set { it.copy(urduOnly = true) }; t = { k -> app.words.find(k, app.store.settings.appInHi, app.store.settings.hindiFirst) ?: k }; tap("Library"); tap("Search words, voices and stories"); shot("only-before"); type("शादी"); shot("only")
        ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n -> n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text).orEmpty().forEach { assertFalse("shows \"$it\"", Regex("[A-Za-z]").containsMatchIn(it)) } }
        set { it.copy(showHi = false) }; type("شادی"); shot("only-urdu")
    }
    @Test @Config(qualifiers = "w360dp-h640dp-night-xhdpi", fontScale = 1.5f) fun smallDarkLarge() { search(); shot("small-before"); type("shaadi"); shot("small") }
    @Test @Config(qualifiers = "w800dp-h360dp-land-xhdpi") fun sideways() { search(); type("shaadi"); shot("land") }
}
