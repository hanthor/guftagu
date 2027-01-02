package app.guftagu

import android.content.ComponentName
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.speech.RecognitionService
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowMediaPlayer
import java.io.File

/** Phrases that keep a talk going, ten real lines with one form, and proverbs, as a learner meets them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class RealTest {
    @get:Rule val ui = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>() as GuftaguApp
    private var t: (String) -> String = { it }
    private val real get() = app.content.real

    @Before fun start() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(300_000, 0) }
        val service = ComponentName("speech", "speech.Service")
        shadowOf(app.packageManager).run { addServiceIfNotPresent(service); addIntentFilterForService(service, IntentFilter(RecognitionService.SERVICE_INTERFACE)) }
        shadowOf(app).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        app.store.update { it.copy(welcomed = true, level = 3) }
    }
    @After fun close() = scenario.close()
    private fun open() { scenario = ActivityScenario.launch(MainActivity::class.java); ui.waitForIdle() }
    /** A pack with the recordings that [sets] take their lines from, each line in its own place. */
    private fun install(sets: List<RealSet>) {
        val clips = sets.flatMap { it.lines }.groupBy { it.clip }
        val text = clips.entries.joinToString("") { (id, lines) -> "# $id | 1 | Shopping | Lucknow | Two people | 300.0 | Customer | Shopkeeper\n" +
            lines.flatMap { listOfNotNull(it.before, it.said) }.distinctBy { it.from }.sortedBy { it.from }.joinToString("") { "= ${it.from} | ${it.to} | A: ${it.line.ur} | A: ${it.line.hi} | | \n" } }
        app.packs.install(PacksTest.pack(clips = text, all = clips.keys.toList()).inputStream())
    }
    /** The four at the bottom are matched in full: "Practise with someone" and "You take one side" are not them. A short title can stand inside another button's words, so it's matched [whole] too. */
    private fun tap(k: String, whole: Boolean = false) { val tab = k in listOf("Today", "Library", "Practise", "You"); val all = ui.onAllNodes(hasText(t(k), substring = !tab && !whole) and hasClickAction()); if (!tab && all.fetchSemanticsNodes().isEmpty()) ui.openOtherLevels(); val n = if (tab) all.onLast() else all.onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun has(k: String) = ui.onAllNodesWithText(t(k), substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun back() { scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun shot(name: String) {
        ui.waitForIdle(); val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last()
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); scenario.onActivity { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("real-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (app.store.settings.urduOnly) ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).forEach { assertFalse("$name shows \"$it\"", Regex("[A-Za-z{}\\[\\]]").containsMatchIn(it)) } }
    }

    @Test fun nothingOnThePhoneYet() {
        open(); tap("Practise"); tap("Speaking"); shot("speaking"); tap("Keep the talk going")
        assertTrue(has("aren't all on your phone yet")); assertFalse("no phrase without its recording", has("Go on")); assertTrue(has("Get more recordings") || has("Download")); shot("keep-empty"); back()
        tap("Ten real lines"); assertTrue(has("aren't all on your phone yet")); assertFalse(has("How things used to be")); shot("ten-empty")
    }

    @Test fun aPhrase() {
        install(real.talk.filter { it.id == "no" || it.id == "on" }); open(); tap("Practise"); tap("Speaking"); tap("Keep the talk going")
        assertTrue(has("A soft no")); assertTrue(has("4 lines")); assertFalse("no recordings for it here", has("Winding up")); assertTrue(has("aren't all on your phone yet")); shot("keep")
        tap("A soft no"); val first = real.talk.first { it.id == "no" }.lines[0]
        assertTrue(has("what was said just before")); assertFalse("heard before read", has(first.said.line.ro)); ui.onNode(hasText("Next") and hasClickAction()).assertIsNotEnabled(); shot("phrase-unheard")
        tap("Skip ahead"); assertTrue(has(first.said.line.ro)); assertTrue(has(first.before!!.line.en)); assertTrue(has("Say it the way they did")); shot("phrase")
        repeat(4) { if (it > 0) tap("Skip ahead"); tap("Next") }
        assertTrue(has("What do you say?")); assertTrue(has("Do come over")); assertTrue(has("nahin ho paayega")); shot("phrase-own")
        tap("Done"); assertTrue("keep:no" in app.store.finished)
    }

    @Test fun tenLines() {
        install(real.forms.filter { it.id == "ne" }); open(); tap("Practise"); tap("Speaking"); tap("Ten real lines"); assertTrue(has("10 lines")); shot("ten")
        tap("What somebody did"); val lines = real.forms.first { it.id == "ne" }.lines; assertFalse(has(lines[0].said.line.en)); assertTrue(has("Play them all")); shot("form-start")
        repeat(3) { tap("Skip ahead") }; assertTrue(has(lines[2].said.line.en)); assertFalse(has(lines[3].said.line.en)); assertTrue(has("Line 4 of 10")); shot("form-hearing")
        repeat(7) { tap("Skip ahead") }; assertFalse("noticed before told", has("the doer takes")); tap("Show me what they share"); assertTrue(has("the doer takes")); shot("form-shown")
        ui.onNodeWithText(lines[3].said.line.en).performScrollTo(); shot("form-lines"); tap("Tell it yourself"); assertTrue(has("Now you")); assertTrue(has("What did you buy or make lately?")); shot("form-tell"); tap("Start talking"); File(app.cacheDir, "tell.m4a").writeText("x"); tap("I've finished")
        assertEquals("form-ne", app.store.told.getValue(1).round); assertTrue("form:ne" in app.store.finished); assertTrue("the telling knows its question", has("What did you buy or make lately?")); shot("form-told")
    }

    /** What the learner tried for and missed comes first, with what they wanted to say, until they've been through its lines. */
    @Test fun whatTheyReachForComesFirst() {
        fun top(k: String) = ui.onAllNodesWithText(k, substring = true).onFirst().fetchSemanticsNode().positionInRoot.y
        install(real.forms); app.store.tell(Telling(1, app.store.day(), 60f, fixes = listOf("ghar jaakar soya"))); open(); tap("Practise"); tap("Speaking"); tap("Ten real lines")
        assertTrue(has("You've been reaching for these")); assertTrue(has("ghar jaakar soya")); assertTrue(top("One thing, then another") < top("The other forms")); assertTrue(top("The other forms") < top("What somebody did")); shot("forms-reached")
        back(); app.store.finish("form:karke"); tap("Ten real lines"); assertFalse(has("You've been reaching for these")); assertTrue(has("will come first here")); shot("forms-none")
    }

    /** The lines come one after another without a tap. */
    @Test fun theyPlayOn() {
        install(real.forms.filter { it.id == "need" }); open(); tap("Practise"); tap("Speaking"); tap("Ten real lines"); tap("What you should or have to do"); tap("Play them all")
        ui.waitUntil(20_000) { shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(200)); !has("Line 1 of") }
        assertTrue(has(real.forms.first { it.id == "need" }.lines[0].said.line.en)); shot("form-playing")
    }

    @Test fun aProverb() {
        open(); tap("Practise"); tap("Speaking"); tap("A proverb for the moment"); val start = real.proverbs.first { has(it.moment.en) }; assertFalse(has(start.line.ro)); shot("proverb-moment")
        tap("What do people say?"); assertTrue(has(start.line.ro)); assertTrue(has(start.meaning.en)); assertTrue(has("Gregory M. Bruce")); shot("proverb"); tap("Another moment"); assertTrue("say:${start.id}" in app.store.finished); assertFalse(has(start.moment.en))
    }

    @Test fun nothingInEnglish() { org.robolectric.RuntimeEnvironment.setQualifiers("w360dp-h640dp-xhdpi"); org.robolectric.RuntimeEnvironment.setFontScale(1.5f); install(real.talk + real.forms)
        for (hi in listOf(false, true)) { app.store.update { it.copy(urduOnly = true, showHi = hi, readsHi = hi, readsUr = !hi, showUr = !hi, showRo = false) }; if (hi) scenario.close(); open()
            fun Line.face() = if (hi) this.hi else ur
            t = { k -> app.words.find(k, hi, app.store.settings.hindiFirst) ?: k }; tap("Practise"); tap("Speaking"); shot("only-speaking-$hi"); tap("Keep the talk going"); shot("only-keep-$hi")
            for (s in real.talk) { tap(s.title.face()); tap("Skip ahead"); shot("only-${s.id}-$hi"); while (!has("What they said")) { if (has("Skip ahead")) tap("Skip ahead"); tap("Next") }; shot("only-${s.id}-own-$hi"); back() }
            back(); tap("Ten real lines"); shot("only-ten-$hi")
            for (f in real.forms) { tap(f.title.face(), whole = true); repeat(f.lines.size) { tap("Skip ahead") }; shot("only-${f.id}-heard-$hi"); tap("Show me what they share"); shot("only-${f.id}-$hi"); ui.onAllNodesWithText(f.lines.last().said.line.face()).onFirst().performScrollTo(); shot("only-${f.id}-lines-$hi"); tap("Tell it yourself"); shot("only-${f.id}-tell-$hi"); back() }
            back(); tap("A proverb for the moment"); repeat(6) { shot("only-moment$it-$hi"); tap("What do people say?"); shot("only-proverb$it-$hi"); tap("Another moment") }; back() }
    }
}
