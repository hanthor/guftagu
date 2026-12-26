package app.guftagu

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.IntentFilter
import android.os.Bundle
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSpeechRecognizer
import org.robolectric.shadows.ShadowTextToSpeech
import java.util.Locale

/** The audio-first paths, against simulated Android voice and recogniser services. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class SpeechTest {
    @get:Rule val ui = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val app = ApplicationProvider.getApplicationContext<Application>() as GuftaguApp

    @Before fun services() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined   // otherwise the test clock redraws on whichever thread finished the work
        ShadowTextToSpeech.reset()
        val service = ComponentName("speech", "speech.Service")
        shadowOf(app.packageManager).run { addServiceIfNotPresent(service); addIntentFilterForService(service, IntentFilter(RecognitionService.SERVICE_INTERFACE)) }
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        app.store.update { it.copy(welcomed = true, teacher = false) }
    }
    @After fun close() = scenario.close()

    private fun launch(vararg voices: Locale) {
        voices.forEach { ShadowTextToSpeech.addLanguageAvailability(it) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        scenario.onActivity { shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).onInitListener.onInit(TextToSpeech.SUCCESS) }
        ui.waitForIdle()
    }
    private fun spoken() = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).spokenTextList
    private fun has(t: String) = ui.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun tap(t: String) { val n = ui.onAllNodes(hasText(t, substring = true) and hasClickAction()).onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun hear(text: String) {
        scenario.onActivity { shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer()).triggerOnResults(Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(text)) }) }
        ui.waitForIdle()
    }

    @Test fun pakistanIsReadInPakistaniUrdu() {
        app.store.update { it.withSpectrum(3).withPlace(Places.PAKISTAN) }
        launch(Locale.forLanguageTag("hi-IN"), Locale.forLanguageTag("ur-IN"), Locale.forLanguageTag("ur-PK"))
        var read: Locale? = null
        scenario.onActivity { read = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).currentLanguage }
        assertEquals("ur-PK", read?.toLanguageTag())
    }

    @Test fun aMansLineIsReadByAPakistaniManRatherThanAnIndianOne() {
        app.store.update { it.withSpectrum(3).withPlace(Places.PAKISTAN) }
        val pakistani = Locale.forLanguageTag("ur-PK")
        // By name alone the Indian one would come first.
        listOf("ur-in-x-male_1" to Locale.forLanguageTag("ur-IN"), "ur-pk-x-male_1" to pakistani).forEach { (name, locale) ->
            ShadowTextToSpeech.addVoice(android.speech.tts.Voice(name, locale, 400, 200, false, emptySet()))
        }
        launch(Locale.forLanguageTag("ur-IN"), pakistani)
        var read: String? = null
        scenario.onActivity {
            it.env.speaker.say(Line("آئیے", "आइए", "aaiye", "Come", man = true))
            read = ShadowTextToSpeech.getLastTextToSpeechInstance().voice?.name
        }
        assertEquals("ur-pk-x-male_1", read)
    }

    private fun checkSpeech() { tap("Recall"); tap("Show meaning"); tap("Check me") }
    /** The language the latest recogniser was asked to listen in. */
    private fun asked() = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer()).lastRecognizerIntent.getStringExtra("android.speech.extra.LANGUAGE")
    private fun refuse(error: Int = 12) { scenario.onActivity { shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer()).triggerOnError(error) }; ui.waitForIdle() }

    @Test fun withPakistanAndUrduLeadingItsUrduIsTriedThenIndiasThenHindi() {
        app.store.update { it.withSpectrum(3).withPlace(Places.PAKISTAN) }
        launch(Locale("ur", "PK"))
        checkSpeech(); assertEquals("ur-PK", asked())
        refuse(); assertEquals("ur-IN", asked())
        refuse(); assertEquals("hi-IN", asked())
        val last = ShadowSpeechRecognizer.getLatestSpeechRecognizer()
        refuse()
        assertSame("each is tried once", last, ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        assertTrue(has("isn't working right now"))
    }

    @Test fun withPakistanAndHindiLeadingPakistaniUrduComesAfterHindi() {
        app.store.update { it.withSpectrum(2).withPlace(Places.PAKISTAN) }
        launch(Locale("ur", "PK"))
        checkSpeech(); assertEquals("hi-IN", asked())
        refuse(); assertEquals("ur-PK", asked())
    }

    @Test fun indianUrduFailingDoesNotRuleOutPakistani() {
        app.store.update { it.withSpectrum(3) }
        launch(Locale("ur", "PK"))
        checkSpeech(); assertEquals("ur-IN", asked())
        refuse(); assertEquals("hi-IN", asked())
        refuse(SpeechRecognizer.ERROR_NETWORK)
        app.store.update { it.withPlace(Places.PAKISTAN) }; ui.waitForIdle()
        tap("Check me"); assertEquals("ur-PK", asked())
    }

    @Test fun voiceHidesTextUntilAsked() {
        launch(Locale("ur", "PK"), Locale("hi", "IN"))
        assertFalse(has("No Urdu or Hindi voice"))
        tap("Recall")
        val first = app.content.phrases.getValue("t01").line
        assertEquals("Hindi is preferred", listOf(first.hi), spoken())
        assertFalse("text stays hidden while listening", has(first.ro))
        tap("Show the text"); assertTrue(has(first.ro)); assertFalse(has(first.en))
        tap("Show meaning"); assertTrue(has(first.en))
    }

    @Test fun urduVoiceOnRequestOrWhenAlone() {
        app.store.update { it.copy(voice = "ur") }
        launch(Locale("ur", "PK"), Locale("hi", "IN"))
        tap("Recall")
        assertEquals(app.content.phrases.getValue("t01").line.ur, spoken().last())
    }

    @Test fun claimedButMissingVoiceFallsBackThenShowsText() {
        launch(Locale("ur", "PK"), Locale("hi", "IN"))
        tap("Recall")
        val line = app.content.phrases.getValue("t01").line
        fun fail() {
            // Utterances are numbered by batch; only the latest one counts.
            scenario.onActivity { (1..20).forEach { b -> @Suppress("DEPRECATION") shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).utteranceProgressListener.onError("$b:0") } }
            ui.waitForIdle()
        }
        assertFalse(has(line.ro))
        scenario.onActivity { @Suppress("DEPRECATION") shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).utteranceProgressListener.onError("1:0") }; ui.waitForIdle()
        assertEquals("Urdu voice takes over", line.ur, spoken().last()); assertFalse(has(line.ro))
        fail()
        assertTrue("text appears when nothing can speak", has(line.ro)); assertTrue(has("The voice didn't play"))
    }

    @Test fun noVoiceExplainsWhatToDo() { launch(); assertTrue(has("No Urdu or Hindi voice yet")); tap("Recall"); assertTrue(has("tashreef")) }

    @Test fun recogniserChecksWords() {
        launch(Locale("ur", "PK"))
        tap("Recall"); tap("Show meaning"); tap("Check me")
        assertTrue(has("Listening"))
        hear("آئیے تشریف رکھیے"); assertTrue(has("3 of 3 words matched"))
        tap("Check me"); hear("आइए बैठिए"); assertTrue(has("1 of 3 words matched"))
    }

    @Test fun recogniserFallsBackToHindiAndExplainsFailure() {
        launch(Locale("ur", "PK"))
        tap("Recall"); tap("Show meaning"); tap("Check me")
        val hindiFirst = ShadowSpeechRecognizer.getLatestSpeechRecognizer()
        assertEquals("hi-IN", shadowOf(hindiFirst).lastRecognizerIntent.getStringExtra("android.speech.extra.LANGUAGE"))
        scenario.onActivity { shadowOf(hindiFirst).triggerOnError(12) }; ui.waitForIdle()
        val urduFallback = ShadowSpeechRecognizer.getLatestSpeechRecognizer()
        assertEquals("ur-IN", shadowOf(urduFallback).lastRecognizerIntent.getStringExtra("android.speech.extra.LANGUAGE"))
        scenario.onActivity { shadowOf(urduFallback).triggerOnError(SpeechRecognizer.ERROR_NETWORK) }; ui.waitForIdle()
        assertTrue(has("needs a connection"))

        scenario.close()
        app.store.update { it.withSpectrum(3) }
        launch(Locale("ur", "PK"))
        tap("Recall"); tap("Show meaning"); tap("Check me")
        val urdu = ShadowSpeechRecognizer.getLatestSpeechRecognizer()
        assertEquals("ur-IN", shadowOf(urdu).lastRecognizerIntent.getStringExtra("android.speech.extra.LANGUAGE"))
        scenario.onActivity { shadowOf(urdu).triggerOnError(12) }; ui.waitForIdle()
        val hindi = ShadowSpeechRecognizer.getLatestSpeechRecognizer()
        assertEquals("hi-IN", shadowOf(hindi).lastRecognizerIntent.getStringExtra("android.speech.extra.LANGUAGE"))
        scenario.onActivity { shadowOf(hindi).triggerOnError(SpeechRecognizer.ERROR_NETWORK) }; ui.waitForIdle()
        assertTrue(has("needs a connection"))
    }

    @Test fun storyIsHeardBeforeItIsRead() {
        launch(Locale("ur", "PK"))
        tap("Library"); tap("Stories"); tap("The first rain")
        val lines = app.content.stories[1].lines
        assertFalse(has(lines[0].ro))
        tap("Play the story"); assertEquals(lines.map { it.ur }, spoken())
        tap("Now read it"); assertTrue(has(lines[0].ro))
    }
}
