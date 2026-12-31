package app.guftagu

import android.content.Intent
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

/** Keeping words and meeting them again over several days, through the app's own buttons. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class MyWordsTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp
    private var day = 20500L
    private var t: (String) -> String = { it }

    @Before fun start() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }; app.today = { day }; app.dictionary.value
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(60_000, 0) }
        shadowOf(app).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        ui.runOnUiThread { app.store.update { it.copy(welcomed = true, level = 3) } }; ui.waitForIdle()
    }
    /** The four at the bottom are matched in full: "Practise with someone" and "You take one side" are not them. */
    private fun tap(k: String) { val tab = k in listOf("Today", "Library", "Practise", "You"); val all = ui.onAllNodes(hasText(t(k), substring = !tab) and hasClickAction()); val n = if (tab) all.onLast() else all.onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun has(k: String) = ui.onAllNodesWithText(t(k), substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun back() { ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun shot(name: String) {
        ui.waitForIdle(); val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last()
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("words-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (app.store.settings.urduOnly) ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).forEach { assertFalse("$name shows \"$it\"", Regex("[A-Za-z]").containsMatchIn(it)) } }
    }
    private fun hold(word: String) {
        val x = ui.onAllNodes(hasText(word, substring = true), useUnmergedTree = true).onFirst(); runCatching { x.performScrollTo() }
        val got = mutableListOf<TextLayoutResult>(); x.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(got)
        val i = got[0].layoutInput.text.text.indexOf(word); x.performTouchInput { longClick(got[0].getBoundingBox(i + word.length / 2).center) }
        ui.waitForIdle(); ui.waitUntil(5000) { !has("One moment…") }
    }
    /** Goes through Recall until the kept word's card, passing over phrases. */
    private fun recallToWord() {
        ui.activityRule.scenario.recreate(); ui.waitForIdle(); tap("Recall"); var n = 0
        while (!has("A word you kept")) { assertTrue(n++ < 60); tap(if (has("Show meaning")) "Show meaning" else "Show the answer"); tap("Good") }
        ui.waitUntil(5000) { !has("One moment…") }
    }
    private fun finishRecall() { var n = 0
        while (!has("Back to today")) { assertTrue(n++ < 60); if (has("Not now")) tap("Not now") else { tap(if (has("Show meaning")) "Show meaning" else if (has("Show the word")) "Show the word" else "Show the answer"); tap("Good") } }
        tap("Back to today") }
    private fun openDar() { tap("Library"); tap("Real voices"); tap("And then what happened"); tap("Mastering fear"); tap("Skip ahead"); tap("Answer the questions")
        app.content.clips.first { it.id == "dar" }.questions.forEach { tap(it.options[0]) }; tap("Build it up"); while (!has("Read along")) tap("I followed that") }

    @Test fun aWordFromHoldToOwnSentence() {
        tap("Practise"); tap("My words"); assertTrue(has("No words yet")); shot("empty")
        openDar(); val dar = app.content.clips.first { it.id == "dar" }
        // A word that others on the phone say as well.
        val (seg, word) = dar.segments.flatMap { s -> s.line.ro.split(" ").map { s to it.trim(',', '.', '?', '!') } }.first { (s, w) -> w.length > 3 && Follow.cut(s.line, Follow.range(s.line.ro, s.line.ur, s.line.ro.indexOf(w))!!).let { c ->
            c.ro == w && Content.words(c.ur).size == 1 && (app.content.common[Content.words(c.ur)[0]] ?: 9999) > 100 && Examples.find(c.ur, app.content.clips - dar, app.content.common, 3000).isNotEmpty() } }
        hold(word); shot("dialog"); ui.onNode(hasText("Keep this word") and hasClickAction() and hasAnyAncestor(isDialog())).performClick(); ui.waitForIdle(); assertTrue(has("Kept in My words.") && has("Comes back tomorrow")); shot("dialog-kept")
        val k = app.store.kept.values.single(); assertEquals("dar", k.clip); assertEquals(seg.start, k.at); assertEquals(seg.line.ur, k.line.ur); assertEquals(word, k.word.ro)
        assertTrue("its line has English", has("Show the English")); assertFalse(has("The whole line means")); tap("Show the English"); assertTrue(has(seg.line.en)); shot("dialog-english")
        tap("See my words"); assertTrue(has("The word you kept")); shot("list"); tap(word); shot("page"); assertTrue(has("Where you met it")); tap("Play"); assertTrue(has("Stop")); tap("Stop")
        tap("Write a meaning myself"); ui.onNode(hasSetTextAction()).performScrollTo().performTextInput("my meaning"); shot("page-mine"); tap("Save it"); assertEquals("my meaning", app.store.kept.values.single().meaning)
        tap("On Wiktionary"); val sent = shadowOf(app).nextStartedActivity; assertEquals(Intent.ACTION_VIEW, sent.action); assertEquals("https://en.wiktionary.org/wiki/" + k.word.ur, android.net.Uri.decode(sent.dataString)); assertFalse("no app takes words here", has("In another app"))
        back(); back(); tap("Today"); tap("Recall"); assertFalse(has("A word you kept")); back()

        day++; recallToWord(); assertTrue(has("Listen to the line you met it in")); assertFalse("text waits", has(seg.line.ro)); assertFalse(has("my meaning")); shot("recall-1")
        tap("Show the text"); assertTrue(has(seg.line.ro)); tap("Show meaning"); assertTrue(has("my meaning")); shot("recall-1-open"); tap("Good"); assertFalse("not yet", has("Use this word")); finishRecall()

        day = app.store.memory.getValue(k.card).due; recallToWord(); assertTrue(has("Now someone else says it")); shot("recall-2"); tap("Show meaning"); shot("recall-2-open"); assertFalse("another line", has("Listen to the line you met it in")); tap("Good")
        assertTrue(has("Use this word to say something true")); ui.onNode(hasText("Keep my sentence") and hasClickAction()).assertIsNotEnabled(); shot("own")
        ui.onNode(hasSetTextAction()).performTextInput("kal maine $word dekha"); tap("Or say it"); File(app.cacheDir, "own.m4a").writeText("voice"); tap("Stop"); shot("own-recorded"); tap("Keep my sentence")
        assertEquals(Own("kal maine $word dekha", true, day), app.store.kept.values.single().own); val file = File(app.noBackupFilesDir, "mine/${k.file}.m4a"); assertEquals("voice", file.readText())
        finishRecall()

        day++; recallToWord(); assertTrue(has("kal maine ____ dekha")); assertFalse(has("Hear my sentence")); shot("recall-3"); tap("Give me a hint"); assertTrue(has("my meaning")); tap("Show the word"); assertTrue(has("kal maine $word dekha")); assertTrue(has("Hear my sentence")); shot("recall-3-open"); tap("Good")
        assertFalse("asked for once", has("Use this word to say")); finishRecall()

        tap("Practise"); tap("My words"); assertTrue(has("Comes back in")); tap(word); assertTrue(has("kal maine $word dekha")); shot("page-own"); tap("Change it"); tap("Leave out the recording"); tap("Keep my sentence"); assertFalse("the recording is gone", file.exists()); assertFalse(app.store.kept.values.single().own!!.voice)
        tap("Remove this word"); shot("remove"); tap("Cancel"); tap("Remove this word"); ui.onNode(hasText("Remove") and hasClickAction()).performClick(); ui.waitForIdle(); assertTrue(app.store.kept.isEmpty()); assertTrue(has("No words yet")); assertFalse(k.card in app.store.memory)
    }

    /** From a phrase, with nobody else saying it and no meaning; then a dictionary on the phone. */
    @Test fun aWordTheAppKnowsNothingAbout() {
        val i = Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")
        @Suppress("DEPRECATION") shadowOf(app.packageManager).addResolveInfoForIntent(i, android.content.pm.ResolveInfo().apply { activityInfo = android.content.pm.ActivityInfo().apply { packageName = "dictionary"; name = "Look" } })
        val k = Kept(Line("قسطنطنیہ", "क़ुस्तुनतुनिया", "qustuntuniya", ""), Line("یہ قسطنطنیہ ہے۔", "यह क़ुस्तुनतुनिया है।", "yeh qustuntuniya hai.", ""), day)
        ui.runOnUiThread { app.store.keep(k) }; day++; tap("Library"); tap("Real voices"); back(); tap("Today"); recallToWord()
        assertTrue("no voice, so the text is there", has("yeh qustuntuniya hai")); tap("Show meaning"); assertTrue(has("The app has no meaning for this word yet")); shot("unknown"); tap("Good"); finishRecall()
        tap("Practise"); tap("My words"); tap("qustuntuniya"); shot("unknown-page"); tap("In another app")
        val sent = shadowOf(app).nextStartedActivity; assertEquals(Intent.ACTION_CHOOSER, sent.action); @Suppress("DEPRECATION") val inner = sent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals("only the word goes", setOf(Intent.EXTRA_PROCESS_TEXT, Intent.EXTRA_PROCESS_TEXT_READONLY), inner.extras!!.keySet()); assertEquals("قسطنطنیہ", inner.getStringExtra(Intent.EXTRA_PROCESS_TEXT))
    }

    @Test fun wordListsAndPackGone() {
        tap("Library"); tap("Stories"); tap("The train and"); tap("Check my understanding"); back(); tap("The train and"); tap("Keep this word"); assertEquals(1, app.store.kept.size); assertTrue(has("Kept in My words."))
        back(); back(); tap("Practise"); tap("My words"); shot("from-list"); assertTrue("its meaning shows", has(app.content.stories[0].vocab[0].en) || has(app.content.stories.first { it.title.startsWith("The train and") }.vocab[0].en))
        // The recording it came from has since been removed.
        ui.runOnUiThread { app.store.keep(Kept(Line("زندگی", "ज़िंदगी", "zindagi", ""), Line("زندگی اچھی ہے", "ज़िंदगी अच्छी है", "zindagi achhi hai", ""), day, "gone", 3f)) }; day++
        ui.waitForIdle(); tap("zindagi"); assertTrue(has("zindagi achhi hai")); assertFalse(has("Play"))
    }

    @Test fun nothingInEnglish() {
        ui.runOnUiThread { app.store.update { it.copy(urduOnly = true) } }; t = { k -> app.words.find(k, app.store.settings.appInHi, app.store.settings.hindiFirst) ?: k }
        tap("Practise"); tap("My words"); shot("only-empty"); back(); tap("Library"); tap("Phrases"); ui.waitForIdle(); tap(app.content.decks[0].title); hold("तशरीफ़"); shot("only-dialog"); tap("Keep this word"); tap("Show it in simple words"); shot("only-dialog-kept"); tap("See my words"); shot("only-list"); tap("तशरीफ़"); shot("only-page")
        tap("On Wiktionary"); assertTrue(shadowOf(app).nextStartedActivity.dataString!!.startsWith("https://ur.wiktionary.org/")); tap("Make a sentence"); shot("only-own"); back(); assertTrue("back at the word", has("Where you met it")); tap("Remove this word"); shot("only-remove"); tap("Cancel"); back(); back(); back()
        day++; tap("Today"); recallToWord(); shot("only-recall"); tap("Show meaning"); shot("only-recall-open"); tap("Good")
    }

    @Test @Config(qualifiers = "w360dp-h640dp-night-xhdpi", fontScale = 1.5f) fun smallDarkLarge() {
        val l = app.content.phrases.getValue("t01").line; ui.runOnUiThread { app.store.keep(Kept(Line("تشریف", "तशरीफ़", "tashreef", ""), l, day)) }; day++; tap("Practise"); tap("My words"); shot("small-list"); tap("tashreef"); shot("small-page"); back(); back(); tap("Today"); recallToWord(); shot("small-recall"); tap("Show meaning"); shot("small-recall-open")
    }
}
