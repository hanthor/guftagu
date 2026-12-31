package app.guftagu

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.AudioManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.ShadowTextToSpeech
import java.io.File
import java.util.concurrent.TimeUnit

/** The listening shelf, on the screen and with the phone locked. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class ShelfTest {
    @get:Rule val ui = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>() as GuftaguApp
    private var day = 20500L
    private val sound = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    @Before fun start() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }; app.today = { day }
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(400_000, 0) }
        app.store.update { it.copy(welcomed = true, level = 3, teacher = false) }
    }
    @After fun close() { scenario.close() }
    private fun open(heard: Int) { app.content.clips.take(heard).forEach { app.store.finish("clip:${it.id}") }; day += 2; scenario = ActivityScenario.launch(MainActivity::class.java); ui.waitForIdle() }
    private fun tap(k: String) { val n = ui.onAllNodes(hasText(k) and hasClickAction()).onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun has(k: String) = ui.onAllNodesWithText(k, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun pass(seconds: Long) { ShadowLooper.idleMainLooper(seconds, TimeUnit.SECONDS); ui.waitForIdle() }
    private fun shot(name: String) {
        ui.waitForIdle(); val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last()
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); scenario.onActivity { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("shelf-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (app.store.settings.urduOnly) ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).forEach { assertFalse("$name shows \"$it\"", Regex("[A-Za-z{}]").containsMatchIn(it)) } }
    }
    private fun shelf() { tap("Library"); tap("Real voices"); tap("Your listening shelf") }
    private val shown get() = shadowOf(app.getSystemService(NotificationManager::class.java)).getNotification(ShelfService.ID)

    @Test fun notBeforeThereIsSomethingToHear() { open(2); tap("Library"); tap("Real voices"); assertFalse(has("Your listening shelf")) }

    @Test fun keepListening() {
        open(0); tap("Library"); tap("Real voices"); tap("Keep listening"); shot("keep"); tap("Start listening")
        val run = app.shelf!!; val first = run.clip!!; assertTrue(run.on); pass(100); assertTrue("goes on by itself", run.at > 0)
        assertTrue(app.store.finished.containsKey(Flow.key(first))); assertFalse(app.store.finished.containsKey("clip:${first.id}"))
        tap("Pause"); assertTrue(has("You've listened here for"))
    }

    @Test fun onTheScreen() {
        open(5); shelf(); assertTrue(has("You can lock the phone")); assertTrue(has("Heard 2 days ago")); shot("start"); tap("Start listening")
        assertTrue(has("1 of 5")); scenario.onActivity { assertTrue(it.env.shelf.on) }; pass(2); shot("playing")
        tap("Pause"); scenario.onActivity { assertFalse(it.env.shelf.on); assertFalse(it.env.clips.playing) }; assertTrue(has("Carry on")); tap("Carry on"); tap("Skip"); assertTrue(has("2 of 5"))
        val before = app.store.log().seconds; pass(400); assertTrue("time counts", app.store.log().seconds > before + 30)
        pass(3000); assertTrue(has("That's the whole mix.")); shot("over"); tap("Play them again"); assertTrue(has("1 of 5"))
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle(); scenario.onActivity { assertFalse("leaving stops it", it.env.clips.playing) }
    }

    /** From the first phase there is something to hear again: what the phone's voice reads, with the phone locked too. */
    @Test fun picturePacksAreReadWithThePhoneLocked() {
        ShadowTextToSpeech.reset(); ShadowTextToSpeech.addLanguageAvailability(java.util.Locale("hi", "IN"))
        val packs = app.content.pointing.take(3); packs.forEach { app.store.finish(it.key) }
        day += 1; scenario = ActivityScenario.launch(MainActivity::class.java)
        val voice = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        scenario.onActivity { voice.onInitListener.onInit(android.speech.tts.TextToSpeech.SUCCESS) }; ui.waitForIdle()
        shelf(); assertTrue(has("Heard yesterday")); assertTrue(has(packs[0].title)); shot("spoken")
        // The simulated voice takes no time to say a line, so the whole mix is over at once.
        tap("Start listening"); pass(1); val run = app.shelf!!; assertEquals(packs.map { it.key }.toSet(), run.list.map { it.id }.toSet())
        packs.forEach { p -> assertTrue(p.id, voice.spokenTextList.containsAll(p.items.map { it.name().hi })) }
        assertTrue(run.over); assertTrue(has("That's the whole mix."))
        val phone = InstrumentationRegistry.getInstrumentation()
        scenario.onActivity {
            run.start(run.list); assertTrue(it.speaker.reading)
            phone.callActivityOnPause(it); phone.callActivityOnStop(it)
            assertTrue("it reads on", run.on && it.speaker.reading)
        }
        pass(1); assertTrue("to the end", run.over)
        scenario.onActivity { phone.callActivityOnRestart(it); phone.callActivityOnStart(it); phone.callActivityOnResume(it) }
    }

    @Test fun choosingALength() {
        app.packs.install(PacksTest.pack(clips = (1..30).joinToString("") { "# r$it | 1 | Cooking | Lucknow | Man, 30-45 | 60.0\n= 0.2 | 59.5 | پہلے پانی گرم کرتے ہیں | पहले पानी गरम करते हैं | | \n" }, sounds = "r1" to "r2", all = (1..30).map { "r$it" }).inputStream())
        (1..30).forEach { app.store.finish("clip:r$it") }; day += 1; scenario = ActivityScenario.launch(MainActivity::class.java); ui.waitForIdle(); shelf(); shot("full")
        assertFalse(has("still short")); tap("20 min"); tap("Start listening"); assertTrue(has("1 of 20")); assertFalse("not while it plays", has("How long?")); tap("Pause")
    }

    @Test fun withThePhoneLocked() {
        open(5); shelf(); tap("Start listening"); val run = app.shelf!!
        val asked = generateSequence { shadowOf(app).nextStartedService }.first { it.component!!.className.endsWith("ShelfService") }
        val c = Robolectric.buildService(ShelfService::class.java, asked).create().startCommand(0, 1); val n = shadowOf(c.get()).lastForegroundNotification
        assertNotNull(shadowOf(sound).lastAudioFocusRequest); assertEquals(app.content.clips.map { it.name?.en ?: it.title }.first { it == n.extras.getString(Notification.EXTRA_TITLE) }, n.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(listOf("Go back", "Pause", "Skip"), n.actions.map { it.title.toString() })

        scenario.moveToState(Lifecycle.State.CREATED); assertTrue("it plays on", run.on); val first = run.at; pass(200); assertTrue("and goes on to the next", run.at > first || run.over)
        if (run.over) run.start(run.list)
        fun press(i: Int) { val p = shadowOf(shadowOf(c.get()).lastForegroundNotification.actions[i].actionIntent).savedIntent; c.get().onStartCommand(p, 0, 2) }
        press(1); assertFalse(run.on); assertEquals("Carry on", shadowOf(c.get()).lastForegroundNotification.actions[1].title.toString()); press(1); assertTrue(run.on)
        val at = run.at; press(2); assertEquals(at + 1, run.at)

        // A call comes and goes.
        val focus = shadowOf(sound).lastAudioFocusRequest.audioFocusRequest.onAudioFocusChangeListenerForTest()
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); assertFalse(run.on); focus(AudioManager.AUDIOFOCUS_GAIN); assertTrue(run.on)
        // Paused by hand, it doesn't start again by itself after a call.
        press(1); focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); focus(AudioManager.AUDIOFOCUS_GAIN); assertFalse(run.on); press(1)
        app.sendBroadcast(Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY)); pass(0); assertFalse("the headphones came out", run.on)
        // Forgotten, it goes away.
        pass(11 * 60); assertTrue(shadowOf(c.get()).isStoppedBySelf); c.destroy(); assertFalse(run.on)
        scenario.moveToState(Lifecycle.State.RESUMED); ui.waitForIdle(); tap("Carry on"); assertTrue(run.on)
    }
    private fun android.media.AudioFocusRequest.onAudioFocusChangeListenerForTest(): (Int) -> Unit {
        val l = javaClass.getDeclaredField("mFocusListener").apply { isAccessible = true }.get(this) as AudioManager.OnAudioFocusChangeListener; return { l.onAudioFocusChange(it) }
    }

    @Test fun inUrduAndLarge() { org.robolectric.RuntimeEnvironment.setQualifiers("w360dp-h640dp-xhdpi"); org.robolectric.RuntimeEnvironment.setFontScale(1.5f)
        for (hi in listOf(false, true)) { app.store.update { it.copy(urduOnly = true, showHi = hi, readsHi = hi, readsUr = !hi, showUr = !hi, showRo = false) }
            if (hi) scenario.close(); open(5); val t = { k: String -> app.words.find(k, hi, app.store.settings.hindiFirst)!! }
            tap(t("Library")); tap(t("Real voices")); tap(t("Your listening shelf")); shot("only-$hi"); tap(t("Start listening")); shot("only-playing-$hi"); tap(t("Pause")) }
    }
}
