package app.guftagu

import android.graphics.Bitmap
import android.graphics.Canvas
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
import org.robolectric.shadows.ShadowMediaPlayer
import java.io.File

/** Looking words up, by typing and by holding, and what a word's page shows. With GUFTAGU_PACKS set, the published recordings are on the phone too; without it, as on GitHub, a word has fewer lines to show. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class DictionaryScreenTest {
    /** The dispatcher brings background work back to the main thread, as a phone does. Without it a frame may be drawn on whichever thread has just finished. */
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class) @get:Rule val ui = createAndroidComposeRule<MainActivity>(kotlinx.coroutines.test.StandardTestDispatcher())
    private val app get() = ui.activity.application as GuftaguApp
    private var t: (String) -> String = { it }
    private val packs = System.getenv("GUFTAGU_PACKS")

    @Before fun start() {
        app.fetch = { throw java.io.IOException("offline") }; app.today = { 20500L }
        if (packs != null) { val to = File(app.filesDir, "packs"); to.deleteRecursively(); java.nio.file.Files.createSymbolicLink(to.toPath(), File(packs, "installed").toPath()); app.packs.load(); app.packs.remove(emptyList()) }
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(400_000, 0) }
        ui.runOnUiThread { app.store.update { it.copy(welcomed = true, level = 3) } }; ui.waitForIdle()
    }
    private fun set(f: (Settings) -> Settings) { ui.runOnUiThread { app.store.update(f) }; ui.waitForIdle() }
    private fun noEnglish() { set { it.copy(urduOnly = true) }; t = { k -> app.words.find(k, app.store.settings.appInHi) ?: k } }
    private fun tap(k: String) { val n = ui.onAllNodes(hasText(t(k), substring = true) and hasClickAction() and !hasSetTextAction()).onFirst(); runCatching { n.performScrollTo() }; n.performClick(); settle() }
    private fun has(k: String) = ui.onAllNodesWithText(t(k), substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun settle() { ui.waitForIdle(); ui.waitUntil(30_000) { !has("One moment…") } }
    private fun up() { val d = ui.onAllNodes(hasContentDescription(t("Back")) and hasAnyAncestor(isDialog())); (if (d.fetchSemanticsNodes().isNotEmpty()) d.onFirst() else ui.onAllNodesWithContentDescription(t("Back")).onFirst()).performClick(); settle() }
    /** Types [q] and waits for its own results, not for those of what stood there before. */
    private fun type(q: String) {
        ui.onNode(hasSetTextAction()).performTextReplacement(q); settle(); if (q.isEmpty()) return
        val first = app.dictionary.value.search(q).firstOrNull()?.found?.head?.line
        ui.waitUntil(60_000) { if (first == null) has("Nothing found") else listOf(first.hi, first.ur, first.ro).any { ui.onAllNodes(hasText(it, substring = true) and hasClickAction() and !hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() } }; settle()
    }
    private fun shot(name: String) {
        ui.waitForIdle(); val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last { it.height > 500 }
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("dict-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (app.store.settings.urduOnly) ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).forEach { assertFalse("$name shows \"$it\"", Regex("[A-Za-z]").containsMatchIn(it)) } }
    }
    /** The page further down, at the panel with this heading. */
    private fun at(k: String, name: String) { ui.onAllNodes(hasText(t(k), substring = true)).onLast().performScrollTo(); shot(name) }
    private fun hold(word: String) {
        val x = ui.onAllNodes(hasText(word, substring = true), useUnmergedTree = true).onFirst(); runCatching { x.performScrollTo() }
        val got = mutableListOf<TextLayoutResult>(); x.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(got)
        val i = got[0].layoutInput.text.text.indexOf(word); x.performTouchInput { longClick(got[0].getBoundingBox(i + word.length / 2).center) }; settle()
    }

    @Test fun searchReadKeep() {
        tap("Library"); shot("library"); tap("Look up a word"); assertTrue(has("Spell it the way it sounds")); shot("search-empty")
        type("khushii"); assertTrue(has("khushi")); shot("search-roman"); assertFalse("the English waits", has("happiness"))
        tap("khushi"); assertTrue(has("Show the English") && !has("happiness")); shot("page")
        tap("Show the English"); assertTrue(has("happiness") || has("joy")); assertTrue(has("Also said")); shot("page-english")
        if (packs != null) at("In the app's phrases and stories", "page-lines"); at("Its other forms", "page-forms"); at("Look it up", "page-end"); assertTrue(has("CC BY-SA 4.0"))
        tap("Keep this word"); assertTrue(has("Kept in My words.")); val k = app.store.kept.values.single(); assertEquals("ख़ुशी", k.word.hi); assertTrue("kept with a line to come back in", Content.words(k.line.ur).size > 2); shot("page-kept")
        up(); assertTrue(has("Look up a word")); type("خوشیاں"); shot("search-urdu"); assertTrue(has("ख़ुशी") || has("khushi")); type("किताबें"); assertTrue(has("kitaab")); shot("search-hindi")
        type("water"); assertTrue("asked for in English, answered in English", has("water")); shot("search-english"); tap("paani"); assertTrue(has("1. water") && !has("Show the English")); up()
        type("zzzqqx"); assertTrue(has("Nothing found")); type(""); assertTrue(has("Looked up lately")); assertTrue(has("paani") && has("khushi")); shot("search-recent"); tap("Clear the list"); assertFalse(has("Looked up lately"))
    }

    @Test fun holdingAndGoingFromWordToWord() {
        tap("Library"); tap("Phrases"); val l = app.content.decks[0].phrases[0].line; tap(app.content.decks[0].title)
        val w = l.forSpeaker(false).ro.split(" ").map { it.trim(',', '.', '?', '!') }.first { it.length > 3 }; hold(w); shot("hold"); assertTrue(has("What it means"))
        up(); assertFalse(has("What it means"))
        ui.runOnUiThread { app.dictionary.value.search("kitab").first().found.let { ask(it) } }; settle(); tap("Show the English"); val n = ui.onAllNodes(hasText("pustak") and hasClickAction()); assertTrue(n.fetchSemanticsNodes().isNotEmpty())
        tap("pustak"); assertTrue(has("Verb").not() && has("pustak")); shot("synonym"); up(); assertTrue("back at the first word, as it was left", has("kitaab") && !has("Show the English")); up()
        // Holding a word inside a word's page opens that one.
        ui.runOnUiThread { ask(app.dictionary.value.search("paani").first().found) }; settle(); val ex = app.content.phrases.values.map { it.line.forSpeaker(false) }.firstOrNull { Examples.own(app.dictionary.value.forms(app.dictionary.value.search("paani").first().found), app.content, false).firstOrNull()?.ur == it.ur }
        if (ex != null && has(ex.ro)) { val other = ex.ro.split(" ").map { it.trim(',', '.', '?', '!') }.last { it.length > 2 && it != "paani" }; hold(other); assertTrue(has(other)); up() }
        up()
    }
    private fun ask(f: Found) { ui.activity.env.ask(Asked(f.head.line, f.head.line, found = f)) }

    @Test fun wordsToKeepOpenTheirPage() {
        tap("Library"); tap("Stories"); tap(app.content.stories[0].title); val v = app.content.stories[0].vocab[0]; ui.onAllNodes(hasText(v.en) and hasClickAction()).onFirst().performScrollTo().performClick(); settle(); assertTrue(has("A word")); shot("from-list")
        tap("Show the English"); assertTrue(has(v.en)); shot("from-list-english")
    }

    @Test fun nothingInEnglish() {
        noEnglish(); tap("Library"); shot("only-library"); tap("Look up a word"); shot("only-search"); type("ख़ुशी"); shot("only-results"); tap("ख़ुशी"); shot("only-page"); tap(if (has("Show another word for it")) "Show another word for it" else "Show it in simple words"); shot("only-simple"); at("Look it up", "only-end"); up()
        type("घंटा"); tap("घंटा"); assertTrue(has("This word has a rude meaning too.")); shot("only-rude"); up()
        set { it.copy(showHi = false) }; type("کتاب"); shot("only-urdu-results"); tap("کتاب"); shot("only-urdu-page")
    }

    @Test @Config(qualifiers = "w360dp-h640dp-night-xhdpi", fontScale = 1.5f) fun smallDarkLarge() {
        tap("Library"); shot("small-library"); tap("Look up a word"); type("zindagi"); shot("small-search"); tap("zindagi"); shot("small-page"); tap("Show the English"); shot("small-english"); if (packs != null) at("Real people saying it", "small-people"); at("Look it up", "small-end"); tap("Keep this word"); shot("small-kept")
    }

    /** Hard cases, to be looked at. */
    @Test fun looks() {
        for ((name, q) in listOf("verb" to "karna", "small" to "mein", "loan" to "delivery", "rude" to "saala", "homograph" to "aam", "rare" to "ittifaaq")) {
            ui.runOnUiThread { ask(app.dictionary.value.search(q).first().found) }; settle(); shot("look-$name"); if (has("Show the English")) tap("Show the English"); shot("look-$name-en"); if (has("More meanings")) { tap("More meanings"); at("What it means", "look-$name-more") }; up() }
    }
}
