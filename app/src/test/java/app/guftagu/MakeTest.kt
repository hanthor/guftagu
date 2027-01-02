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
import org.robolectric.shadows.ShadowTextToSpeech
import java.io.File

/** Making chai, as a learner does it: told, telling, and teaching. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class MakeTest {
    @get:Rule val ui = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>() as GuftaguApp
    private var t: (String) -> String = { it }
    private val m get() = app.content.make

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
    /** The four at the bottom are matched in full: "Practise with someone" and "You take one side" are not them. */
    private fun tap(k: String) { val tab = k in listOf("Today", "Library", "Practise", "You"); val all = ui.onAllNodes(hasText(t(k), substring = !tab) and hasClickAction()); if (!tab && all.fetchSemanticsNodes().isEmpty()) ui.openOtherLevels(); val n = if (tab) all.onLast() else all.onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun has(k: String) = ui.onAllNodesWithText(t(k), substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun back() { scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun shot(name: String) {
        ui.waitForIdle(); val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last()
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); scenario.onActivity { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("chai-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (app.store.settings.urduOnly) ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).forEach { assertFalse("$name shows \"$it\"", Regex("[A-Za-z{}\\[\\]]").containsMatchIn(it)) } }
    }

    private fun chai() { tap("Practise"); tap("Speaking"); tap("Routines"); tap("Make chai") }

    @Test fun doingIt() {
        open(); chai(); assertTrue(has(m.needs.en)); shot("start"); tap("Do it as you're told")
        assertTrue(has(m.steps[0].told.en)); shot("do")
        repeat(8) { assertTrue(has("${it + 1} of 8")); assertFalse("chai:do" in app.store.finished); tap("What's next?") }
        assertTrue(has("The tea is ready.")); assertTrue("chai:do" in app.store.finished); shot("do-end"); tap("Done"); assertTrue(has("You'll need"))
    }

    @Test fun sayingIt() {
        app.store.update { it.copy(feminine = true) }; open(); chai(); tap("Say it as you do it")
        assertTrue(has(m.steps[0].cue.en)); assertFalse("the learner first", has("chadha rahi hoon")); assertFalse(has("One way to say it")); shot("say")
        tap("Show me one way"); assertTrue(has("chadha rahi hoon")); assertFalse(has("chadha raha hoon")); shot("say-shown"); tap("Next"); assertFalse("hidden again", has("One way to say it"))
        repeat(7) { tap("Show me one way"); tap("Next") }
        assertTrue("chai:say" in app.store.finished); assertTrue(has("chhaan rahi hoon")); shot("say-end")
    }

    @Test fun teachingIt() {
        open(); chai(); tap("Teach somebody"); m.slips.forEach { x -> assertFalse(has(x.right.en)); tap("Show me one way"); assertTrue(has(x.wrong.en)); assertTrue(has(x.right.en)); if (x == m.slips[3]) shot("teach-shown"); tap("Next") }
        assertTrue(has("The tea is saved.")); assertTrue(has("aap na hote to")); shot("teach-end"); assertTrue("chai:teach" in app.store.finished)
    }

    private val said get() = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).spokenTextList.joinToString(" ")

    /** With a voice on the phone each step and slip is heard first, and read only when asked for. */
    @Test fun heardBeforeRead() {
        ShadowTextToSpeech.reset(); ShadowTextToSpeech.addLanguageAvailability(java.util.Locale("ur", "PK")); open()
        scenario.onActivity { shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).onInitListener.onInit(android.speech.tts.TextToSpeech.SUCCESS) }; ui.waitForIdle()
        chai(); tap("Do it as you're told"); assertTrue(said, "چولہے" in said); assertFalse(has(m.steps[0].told.en)); shot("hidden"); tap("Show the text"); assertTrue(has(m.steps[0].told.en))
        tap("What's next?"); assertTrue(said, "کوٹ لیجیے" in said); assertFalse("hidden again", has(m.steps[1].told.en)); back()
        tap("Teach somebody"); assertTrue(said, "دودھ چڑھا دوں" in said); assertFalse(has(m.slips[0].wrong.en)); shot("teach-hidden")
        repeat(6) { tap("Show me one way"); tap("Next") }; assertTrue(said, "نمک ڈال دیتا" in said); assertFalse("no braces aloud", "{" in said)
    }

    /** Turning the phone, or coming back to the app, keeps the place. */
    @Test fun keepsThePlace() { open(); chai(); tap("Say it as you do it"); tap("Show me one way"); tap("Next"); tap("Show me one way"); scenario.recreate(); ui.waitForIdle(); assertTrue(has("2 of 8")); assertTrue(has("One way to say it")) }

    @Test fun nothingInEnglish() { org.robolectric.RuntimeEnvironment.setQualifiers("w360dp-h640dp-xhdpi"); org.robolectric.RuntimeEnvironment.setFontScale(1.5f)
        for (hi in listOf(false, true)) { app.store.update { it.copy(urduOnly = true, showHi = hi, readsHi = hi, readsUr = !hi, showUr = !hi, showRo = false) }; if (hi) scenario.close(); open()
            t = { k -> (app.words.find(k, hi, app.store.settings.hindiFirst) ?: k).replace(Regex("\\{([^/}]*)/[^}]*\\}"), "$1") }; chai(); shot("only-start-$hi")
            for ((part, n) in listOf("Do it as you're told" to 8, "Say it as you do it" to 8, "Teach somebody who gets it wrong" to 6)) { tap(part); val id = part.take(3)
                repeat(n) { if (id == "Do ") tap("I've done it. What's next?") else { if (it == 0) shot("only-$id-$hi"); tap("Show me one way to say it"); if (it == 0) shot("only-$id-shown-$hi"); tap("Next") } }
                shot("only-$id-end-$hi"); tap("Done") } }
    }
}
