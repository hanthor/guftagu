package app.guftagu

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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

/** Pictures for the Google Play page, in store/en-US. Only on request: python3 store/make.py */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h731dp-420dpi")
class StoreShots {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp

    @Before fun ready() {
        assumeTrue(System.getenv("GUFTAGU_SHOTS") != null)
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(60_000, 0) }
        tap("Next"); tap("Next"); tap("Level 4: Deep life sharing"); tap("Next"); tap("Next"); tap("No, don't share"); tap("Start")
        ui.runOnUiThread {
            val s = app.store; val today = s.day()
            for (d in 1L..5L) s.days[today - d] = DayLog(20, 17, 4, 900, setOf("x"))
            app.content.course[0].let { u -> u.phrases.forEach { s.memory["$it:L"] = Memory(30.0, 5.0, today - 2, today + 20, 4, 0) }; u.steps.dropLast(1).forEach { s.finished[it] = today - 2 } }
            s.update { it.copy(nudges = it.nudges.copy(offered = true)) }
        }
        ui.waitForIdle()
    }

    private fun tap(text: String) {
        val node = ui.onAllNodes(hasText(text, substring = true) and hasClickAction()).onFirst()
        runCatching { node.performScrollTo() }
        node.performClick(); ui.waitForIdle()
    }
    private fun back() { ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun shot(n: Int, name: String) {
        ui.waitForIdle()
        val v = ui.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/store").apply { mkdirs() }.resolve("phone-$n-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun pictures() {
        shot(1, "today")
        tap("Library"); tap("Real voices"); tap("And then what happened"); tap("Mastering fear"); shot(2, "listen")
        tap("Skip ahead"); tap("Answer the questions"); tap("Some fears never leave"); shot(3, "questions"); tap("Trees")
        tap("Build it up"); tap("I followed that"); tap("I followed that"); tap("I followed that"); tap("Just right"); shot(4, "read"); back(); back(); back()
        tap("Conversations"); tap("An unexpected guest"); tap("Show replies"); shot(5, "talk"); back(); back()
        tap("Practise"); tap("Learn to read"); shot(6, "reading"); tap("Today")
        tap("Where you are"); shot(7, "phase")
    }
}
