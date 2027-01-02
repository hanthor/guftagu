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

/** Three stories told again after three months, and talks with real people. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class LifeTest {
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
    /** The four at the bottom are matched in full: "Practise with someone" and "You take one side" are not them. */
    private fun tap(k: String) { val tab = k in listOf("Today", "Library", "Practise", "You"); val all = ui.onAllNodes(hasText(t(k), substring = !tab) and hasClickAction()); if (!tab && all.fetchSemanticsNodes().isEmpty()) ui.openOtherLevels(); val n = if (tab) all.onLast() else all.onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun has(k: String) = ui.onAllNodesWithText(t(k), substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun back() { scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun shot(name: String) {
        ui.waitForIdle(); val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last()
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); scenario.onActivity { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("life-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (app.store.settings.urduOnly) ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).forEach { assertFalse("$name shows \"$it\"", Regex("[A-Za-z{}]").containsMatchIn(it)) } }
    }
    private fun speak(sound: String) { tap("Start talking"); File(app.cacheDir, "tell.m4a").writeText(sound); shot("talking"); tap("I've finished") }
    private fun file(id: Int) = File(app.noBackupFilesDir, "mine/day/$id.m4a")

    @Test fun aStoryThreeMonthsLater() {
        tap("Practise"); tap("Speaking"); tap("Three stories from your life"); assertEquals(3, ui.onAllNodesWithText("Not told yet").fetchSemanticsNodes().size); shot("stories")
        tap("story from your childhood"); shot("tell"); speak("one"); assertEquals("life-child", app.store.told.getValue(1).round); assertTrue(has("In three months you can tell it again")); assertFalse(has("Tell it again")); shot("told")
        back(); assertTrue(has("Tell it again in 90 days")); tap("story from your childhood"); assertTrue("until then it opens what they said", has("Listen back")); back(); back()
        tap("Today"); day++; scenario.recreate(); ui.waitForIdle(); assertFalse("not the next day", has("Say it again")); assertFalse(has("Three months on"))
        day += 89; scenario.recreate(); ui.waitForIdle(); assertTrue(has("Three months on")); ui.onNodeWithText("Three months on").performScrollTo(); shot("today"); tap("Three months on"); assertTrue(has("Last time you talked for")); speak("two")
        assertEquals(1, app.store.told.getValue(2).first); assertTrue(has("The first time")); assertTrue(has("This time")); shot("both"); back(); day++; scenario.recreate(); ui.waitForIdle(); assertFalse(has("Three months on")); day--
        day += 90; scenario.recreate(); ui.waitForIdle(); tap("Three months on"); speak("three"); assertEquals("still beside the very first", 1, app.store.told.getValue(3).first)
    }

    @Test fun askingSomeone() {
        tap("Practise"); tap("Speaking"); tap("Ask someone about their life"); shot("ask"); tap("ordinary day of yours"); assertTrue(has("phir kya hua?")); assertTrue(has("Ask before you record")); shot("ask-one")
        tap("I've talked to them"); ui.onNode(hasText("Save it") and hasClickAction()).assertIsNotEnabled()
        ui.onAllNodes(hasSetTextAction())[0].performScrollTo().performTextInput("subah paanch baje uthte hain"); ui.onAllNodes(hasSetTextAction())[1].performScrollTo().performTextInput("unki dukaan"); shot("ask-after"); tap("Save it")
        assertTrue(has("What you learned")); assertTrue(has("You wanted to ask next")); assertTrue(has("unki dukaan")); shot("ask-list"); assertTrue("ask" in app.store.log().done)
        tap("Change it"); ui.onAllNodes(hasSetTextAction())[1].performScrollTo().performTextReplacement(""); tap("Save it"); assertEquals("", app.store.talks.getValue(1).next); assertFalse(has("You wanted to ask next")); assertEquals(1, app.store.talks.size)
        tap("Change it"); tap("Delete"); assertTrue(app.store.talks.isEmpty()); assertFalse(has("What you learned"))
    }

    @Test fun nothingInEnglish() { org.robolectric.RuntimeEnvironment.setQualifiers("w360dp-h640dp-xhdpi"); org.robolectric.RuntimeEnvironment.setFontScale(1.5f)
        for (hi in listOf(false, true)) { app.store.update { it.copy(urduOnly = true, showHi = hi, readsHi = hi, readsUr = !hi, showUr = !hi, showRo = false) }; scenario.close(); scenario = ActivityScenario.launch(MainActivity::class.java); ui.waitForIdle()
            t = { k -> app.words.find(k, hi, app.store.settings.hindiFirst) ?: k }; tap("Practise"); tap("Speaking"); shot("only-speaking-$hi"); tap("Three stories from your life"); shot("only-stories-$hi"); back(); tap("Ask someone about their life"); shot("only-ask-$hi")
            Asking.OPENERS[1].second.let { l -> t = { k -> app.words.find(k, hi, app.store.settings.hindiFirst) ?: k }; tap(if (hi) l.hi else l.ur) }; shot("only-one-$hi"); tap("I've talked to them"); shot("only-after-$hi") }
    }
}
