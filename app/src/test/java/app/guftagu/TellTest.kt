package app.guftagu

import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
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
import org.robolectric.shadows.ShadowSpeechRecognizer
import java.io.File

/** Telling the app about a day: talking, listening back, writing it down, the report, and telling it again the next day. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class TellTest {
    @get:Rule val ui = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>() as GuftaguApp
    private var day = 20500L
    private var t: (String) -> String = { it }

    @Before fun start() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }; app.today = { day }
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(200_000, 0) }
        val service = ComponentName("speech", "speech.Service")
        shadowOf(app.packageManager).run { addServiceIfNotPresent(service); addIntentFilterForService(service, IntentFilter(RecognitionService.SERVICE_INTERFACE)) }
        shadowOf(app).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        app.store.update { it.copy(welcomed = true, level = 3) }
        scenario = ActivityScenario.launch(MainActivity::class.java); ui.waitForIdle()
    }
    @After fun close() = scenario.close()
    private fun tap(k: String) { val all = ui.onAllNodes(hasText(t(k), substring = true) and hasClickAction()); if (all.fetchSemanticsNodes().isEmpty()) ui.openOtherLevels(); val n = all.onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun has(k: String) = ui.onAllNodesWithText(t(k), substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun back() { scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun shot(name: String) {
        ui.waitForIdle(); val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last()
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); scenario.onActivity { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("tell-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (app.store.settings.urduOnly) ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).forEach { assertFalse("$name shows \"$it\"", Regex("[A-Za-z{}]").containsMatchIn(it)) } }
    }
    private fun speak(sound: String) { tap("Start talking"); File(app.cacheDir, "tell.m4a").writeText(sound); shot("talking"); tap("I've finished") }
    private fun file(id: Int) = File(app.noBackupFilesDir, "mine/day/$id.m4a")

    @Test fun aDayToldTwice() {
        app.store.keep(Kept(Line("مصروف", "मसरूफ़", "masroof", ""), Line("میں مصروف تھا", "", "", ""), day))
        tap("Practise"); tap("Speaking"); shot("library"); tap("Start talking"); shot("start"); assertTrue(has("masroof")); speak("one")
        assertEquals("one", file(1).readText()); assertFalse("moved, not copied", File(app.cacheDir, "tell.m4a").exists()); assertTrue("tell" in app.store.log().done)
        assertTrue(has("Listen back")); shot("listen"); ui.onNode(hasText("I got stuck") and hasClickAction()).assertIsNotEnabled()
        tap("Play"); org.robolectric.shadows.ShadowLooper.idleMainLooper(4, java.util.concurrent.TimeUnit.SECONDS); ui.waitForIdle()
        tap("I got stuck"); tap("I used English"); assertEquals(listOf(Slip.STUCK, Slip.ENGLISH), app.store.told.getValue(1).marks.map { it.slip }.sorted()); shot("marked")
        ui.onAllNodesWithContentDescription("Remove").onFirst().performScrollTo().performClick(); ui.waitForIdle(); assertEquals(1, app.store.told.getValue(1).marks.size)

        tap("Write down what I said"); ui.onNode(hasText("Make a report") and hasClickAction()).assertIsNotEnabled(); shot("write")
        tap("Say a sentence"); val r = ShadowSpeechRecognizer.getLatestSpeechRecognizer()
        scenario.onActivity { shadowOf(r).triggerOnResults(Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("آج میں کام پر گیا")) }) }; ui.waitForIdle(); assertTrue(has("آج میں کام پر گیا"))
        tap("Say a sentence"); val r2 = ShadowSpeechRecognizer.getLatestSpeechRecognizer()
        scenario.onActivity { shadowOf(r2).triggerOnResults(Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("بہت busy تھا")) }) }; ui.waitForIdle(); assertTrue("added to the end", has("آج میں کام پر گیا بہت busy تھا")); shot("written")
        ui.onNode(hasSetTextAction()).performTextReplacement("آج میں کام پر گئی، بہت busy تھی"); tap("Make a report"); shot("report")
        assertTrue(app.store.told.getValue(1).byPhone); assertNull("nothing goes by itself", shadowOf(app).nextStartedActivity)
        tap("Copy"); val copied = app.getSystemService(ClipboardManager::class.java).primaryClip!!.getItemAt(0).text.toString(); shot("copied")
        copied.lines().filter { it.isNotEmpty() }.forEach { l -> assertTrue("shown first: $l", ui.onAllNodesWithText(l).fetchSemanticsNodes().isNotEmpty()) }
        assertTrue("آج میں کام پر گئی، بہت busy تھی" in copied); assertTrue("masroof" in copied)
        ui.onNode(hasText("Share") and hasClickAction()).performClick(); ui.waitForIdle()
        @Suppress("DEPRECATION") assertEquals(copied, shadowOf(app).nextStartedActivity.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!.getStringExtra(Intent.EXTRA_TEXT))
        tap("Finish"); assertTrue(has("Recordings of you")); tap("Today"); assertFalse("not the same day", has("Say it again"))

        day++; scenario.recreate(); ui.waitForIdle(); assertTrue(has("Say it again")); ui.onNodeWithText("Say it again").performScrollTo(); shot("today-again"); tap("Say it again"); assertTrue(has("Last time you talked for")); shot("again"); speak("two")
        assertEquals(1, app.store.told.getValue(2).first); assertTrue(has("The first time")); assertTrue(has("This time")); assertEquals(2, ui.onAllNodes(hasText("Play") and hasClickAction()).fetchSemanticsNodes().size); shot("both")
        back(); day++; scenario.recreate(); ui.waitForIdle(); assertFalse("offered once", has("Say it again")); day--; scenario.recreate(); ui.waitForIdle()

        tap("Practise"); tap("Speaking"); tap("Recordings of you"); shot("list"); assertTrue(has("told again")); ui.onAllNodes(hasText("How was your day", substring = true) and hasClickAction()).onLast().performClick(); ui.waitForIdle(); assertTrue(has("When you said it again"))
        tap("Delete this recording"); shot("delete"); ui.onNode(hasText("Delete") and hasClickAction()).performClick(); ui.waitForIdle()
        assertFalse(file(1).exists()); assertTrue(file(2).exists()); assertEquals(setOf(2), app.store.told.keys.toSet()); assertTrue("back at the list", has("Recordings of you"))
    }

    @Test fun oneFixBetween() {
        tap("Practise"); tap("Speaking"); tap("Start talking"); speak("one"); assertTrue(has("Say one thing better")); ui.onNode(hasText("Save it") and hasClickAction()).assertIsNotEnabled(); assertFalse("not without a fix on the same day", has("Tell it again"))
        tap("Look up a word"); back(); assertTrue(has("Listen back"))
        fun write(x: String) { ui.onNode(hasSetTextAction()).performScrollTo().performTextInput(x); tap("Save it") }
        write("main pahuncha hi tha"); assertEquals(listOf("main pahuncha hi tha"), app.store.told.getValue(1).fixes); shot("mend-one"); write("मसरूफ़ था"); assertTrue("two is enough", ui.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isEmpty()); shot("mend")
        tap("Tell it again"); assertTrue(has("This time, say it like this")); shot("mend-again"); tap("Start talking"); assertTrue("in sight while talking", has("pahuncha")); File(app.cacheDir, "tell.m4a").writeText("two"); shot("mend-talking"); tap("I've finished")
        assertEquals(1, app.store.told.getValue(2).first); assertTrue(has("What you meant to say better")); assertTrue(has("The first time")); assertEquals(2, ui.onAllNodes(hasText("Play") and hasClickAction()).fetchSemanticsNodes().size); shot("mend-both")
        // A third time still sits beside the first.
        write("bas"); tap("Tell it again"); assertTrue(has("bas")); assertFalse(has("pahuncha")); speak("three"); assertEquals(1, app.store.told.getValue(3).first); back(); back(); back()
        tap("Today"); assertFalse(has("Say it again")); day++; scenario.recreate(); ui.waitForIdle(); assertTrue("worth telling again tomorrow", has("Say it again")); tap("Say it again"); assertTrue(has("bas"))
    }

    @Test fun whenItDoesNotGoSmoothly() {
        tap("Practise"); tap("Speaking"); tap("Start talking"); tap("Start talking"); tap("I've finished"); assertTrue(has("Nothing was recorded")); assertTrue(app.store.told.isEmpty()); shot("nothing")
        // A call comes in while talking: what was said is kept.
        tap("Start talking"); File(app.cacheDir, "tell.m4a").writeText("x"); scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED); scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        ui.waitUntil(5000) { org.robolectric.shadows.ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.MILLISECONDS); has("Listen back") }; assertEquals(1, app.store.told.size)
        tap("Write down what I said"); tap("Say a sentence"); val r = ShadowSpeechRecognizer.getLatestSpeechRecognizer(); scenario.onActivity { shadowOf(r).triggerOnError(SpeechRecognizer.ERROR_NETWORK) }; ui.waitForIdle(); assertTrue(has("didn't catch that")); shot("no-speech")
        ui.onNode(hasSetTextAction()).performTextInput("aaj chhutti thi"); back(); assertTrue("back a step", has("Listen back")); back(); assertEquals("aaj chhutti thi", app.store.told.getValue(1).text); assertFalse(app.store.told.getValue(1).byPhone)
        file(1).delete(); tap("Recordings of you"); tap("How was your day"); assertTrue(has("isn't on the phone any more"))
    }

    @Test fun fromASpeakingTopic() {
        tap("Practise"); tap("Speaking"); tap("Things to talk about"); tap("Describe an ordinary day")
        assertTrue("no clock unless they want one", has("0:00")); assertFalse(has("until the clock runs out")); shot("topic-start")
        tap("Against the clock"); assertTrue(has("2:00")); assertTrue(has("until the clock runs out")); tap("Against the clock"); assertTrue(has("0:00"))
        fun round(i: Int) { tap("Start round $i"); File(app.cacheDir, "round${i - 1}.m4a").writeText("r$i"); tap("I've finished") }
        round(1); assertTrue(has("Listen to yourself")); assertFalse(has("Start round 2")); shot("topic-mend")
        ui.onNode(hasSetTextAction()).performTextInput("subah chaai banaata hoon"); tap("Save it")
        // Looking up a word loses nothing.
        tap("Look up a word"); back(); assertTrue(has("subah chaai banaata hoon")); tap("Tell it again")
        assertTrue(has("This time, say it like this")); assertTrue(has("subah chaai banaata hoon")); shot("topic-again"); round(2); round(3)
        shot("topic-end"); tap("Keep round 1"); assertTrue(has("Listen back")); assertTrue(has("Describe an ordinary day")); assertEquals("r1", file(1).readText()); assertEquals(listOf("subah chaai banaata hoon"), app.store.told.getValue(1).fixes); assertEquals(0, app.store.told.getValue(1).topic); assertTrue("topic:0" in app.store.finished)
    }

    @Test fun nothingInEnglish() {
        app.store.update { it.copy(urduOnly = true) }; app.store.keep(Kept(Line("مصروف", "मसरूफ़", "masroof", ""), Line("میں مصروف تھا", "मैं मसरूफ़ था", "", ""), day)); t = { k -> app.words.find(k, true, app.store.settings.hindiFirst) ?: k }
        ui.waitForIdle(); tap("Practise"); tap("Speaking"); shot("only-library"); tap("Start talking"); shot("only-start"); speak("x"); shot("only-listen"); tap("Write down what I said"); shot("only-write"); ui.onNode(hasSetTextAction()).performTextInput("आज छुट्टी थी"); tap("Make a report"); shot("only-report"); tap("Copy"); shot("only-copied")
        back(); back(); tap("Delete this recording"); shot("only-delete"); tap("Cancel"); back(); tap("Recordings of you"); shot("only-list"); back(); day++; scenario.recreate(); ui.waitForIdle(); shot("only-today"); tap("Say it again"); shot("only-again"); speak("y"); shot("only-both")
    }

    @Test @Config(qualifiers = "w360dp-h640dp-night-xhdpi", fontScale = 1.5f) fun smallDarkLarge() {
        tap("Practise"); tap("Speaking"); shot("small-library"); tap("Start talking"); shot("small-start"); speak("x"); shot("small-listen"); tap("Write down what I said"); ui.onNode(hasSetTextAction()).performTextInput("aaj chhutti thi"); shot("small-write"); tap("Make a report"); shot("small-report")
    }
}
