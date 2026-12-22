package app.guftagu

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowMediaPlayer
import java.io.File

/** Walks through every screen as a learner would, on a phone without an Urdu voice. Pictures land in build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class ScreensTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp

    @Before fun pastWelcome() { shot("welcome"); tap("Start") }

    private fun tap(text: String) {
        val node = ui.onAllNodes(hasText(text, substring = true) and hasClickAction()).onFirst()
        runCatching { node.performScrollTo() }
        node.performClick(); ui.waitForIdle()
    }
    private fun has(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) {
        ui.waitForIdle()
        val v = ui.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun recallSession() {
        shot("today")
        tap("Recall")
        shot("recall-front")
        var n = 0
        while (has("Show meaning")) {
            assertTrue(n < 20)
            tap("Show meaning")
            if (n == 0) shot("recall-back")
            tap(if (n == 1) "Again" else "Good"); n++
        }
        assertEquals("8 new cards plus one repeat", 9, n)
        shot("recall-end")
        assertEquals(8, app.store.memory.size)
        tap("Back to today"); assertTrue(has("Shall I remind you?")); tap("No, thank you"); assertFalse(has("Shall I remind you?"))
        assertTrue(has("Done for today")); assertTrue(has("1 day in a row"))
        shot("today-done")
    }

    @Test fun conversation() {
        tap("Library"); tap("Conversations"); shot("library")
        tap("An unexpected guest"); shot("talk-turn")
        val turns = app.content.dialogues[0].turns
        turns.forEachIndexed { i, t ->
            tap("Show replies")
            if (i == 0) {
                shot("talk-options")
                tap(t.replies[2].line.ro)
                assertTrue(has("Misses the mark")); assertTrue(has("Try another"))
                ui.onNode(hasText("Continue") and hasClickAction()).assertIsNotEnabled()
            }
            tap(t.replies[0].line.ro)
            assertTrue(has("Lucknow style"))
            if (i == 0) shot("talk-judged")
            tap(if (i == turns.lastIndex) "End the conversation" else "Continue")
        }
        assertTrue("first pick counts, not the retry", has("3 of 4 replies")); shot("talk-end")
        assertTrue("talk:mehmaan" in app.store.finished)
    }

    @Test fun realVoiceFromShortToWhole() {
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(60_000, 0) }
        shot("today-voices"); tap("Library"); shot("voices"); tap("Mastering fear"); shot("clip-listen")
        ui.onNode(hasText("Answer the questions") and hasClickAction()).assertIsNotEnabled()
        tap("Play"); assertTrue(has("Stop"))
        assertFalse("the text stays hidden", has("qaabu"))
        tap("Stop"); tap("Skip ahead"); tap("Answer the questions")
        tap("Some fears never leave"); tap("Trees"); shot("clip-questions")
        tap("Build it up"); assertTrue(has("Part 1 of 2")); assertFalse(has("qaabu rahe"))
        tap("Show me the words"); assertTrue(has("qaabu rahe")); shot("clip-piece")
        tap("Next"); assertTrue(has("Part 2 of 2")); assertFalse(has("qaabu"))
        tap("I followed that"); assertTrue(has("The whole recording"))
        tap("I followed that"); tap("aur phir wahaan"); assertTrue(has("Beyond fear lies victory")); shot("clip-read")
        tap("Finish"); assertTrue("clip:dar" in app.store.finished)
        tap("Progress"); assertTrue(has("0:19"))
        tap("Library"); tap("Haggling for fish"); tap("Skip ahead"); tap("Answer the questions")
        tap("1,200"); tap("100 rupees"); tap("To come to the shop"); tap("Build it up"); tap("Show me the words"); shot("clip-call")
        assertTrue(has("Fish-seller"))
    }

    @Test fun missingRecordingDoesNotTrapYou() {
        ShadowMediaPlayer.setMediaInfoProvider { null }
        tap("Real voices"); tap("Play"); assertTrue(has("didn't play")); tap("Answer the questions"); assertTrue(has("Mumbai"))
    }

    @Test fun story() {
        tap("Library"); tap("Stories"); tap("The train and")
        tap("do nawaab"); assertTrue(has("Two nawabs were standing")); shot("story")
        tap("Check my understanding")
        tap("They arrived late"); shot("story-question"); tap("They didn't dare")
        tap("Finish")
        assertTrue("story:nawab" in app.store.finished)
    }

    @Test fun script() {
        tap("Library"); tap("Script"); shot("script-list"); tap("Breath and hamza"); shot("script-letters"); tap("Start reading"); shot("script-read")
        val words = app.content.script[6].words
        var n = 0
        var missed = false
        while (has("What does this say?") || has("Which one is this?")) {
            assertTrue(n++ < 30)
            val read = has("What does this say?")
            val w = words.first { ui.onAllNodes(hasText(if (read) it.ur else it.hi) and hasClickAction().not()).fetchSemanticsNodes().isNotEmpty() }
            if (!read && !missed) {
                missed = true
                val wrong = ui.onAllNodes(hasClickAction() and hasText(w.ur).not() and hasText("Next").not() and hasContentDescription("Back").not()).onFirst()
                wrong.performScrollTo().performClick(); ui.waitForIdle(); shot("script-wrong")
            } else tap(if (read) w.hi else w.ur)
            tap("Next")
        }
        assertEquals("18 tasks and one repeat", 19, n)
        assertTrue(has("with 1 to look at again")); assertTrue("script:6" in app.store.finished); shot("script-end")
    }

    @Test fun speakingAndProgress() {
        tap("Library"); tap("Speaking"); tap("Describe an ordinary day"); shot("topic")
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        tap("Phrases"); 
        shot("phrases"); tap("Sher-o-shayari"); shot("deck")
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        tap("Progress"); shot("progress"); tap("karti hoon"); tap("Roman"); tap("देवनागरी"); tap("Urdu")
        assertTrue(app.store.settings.feminine); assertTrue("one script stays on", app.store.settings.showUr)
        assertFalse(app.store.settings.showRo)
        tap("Reminders"); shot("nudges-off"); tap("Turn on the usual set"); assertEquals(Nudges.ON, app.store.settings.nudges); shot("nudges")
        ui.onAllNodesWithContentDescription("More")[0].performScrollTo().performClick(); assertEquals(18 * 60 + 30, app.store.settings.nudges.practice)
        tap("Sun"); assertFalse(7 in app.store.settings.nudges.days); shot("nudges-end")
        assertTrue(has("At most 5 a day"))
    }

    @Test @Config(qualifiers = "w360dp-h740dp-night-xhdpi", fontScale = 1.3f) fun darkLargeText() {
        shot("dark-today"); tap("Recall"); tap("Show meaning"); shot("dark-recall")
    }
}
