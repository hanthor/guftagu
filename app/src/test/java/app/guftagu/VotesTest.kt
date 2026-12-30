package app.guftagu

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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

/** Saying what's wrong with a recording, how it sounded, and taking part in the votes, as a learner would. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class VotesTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp
    private val asked = java.util.Collections.synchronizedList(mutableListOf<Pair<String, String?>>())
    private var code = 200
    private var summary = """{"format":1,"hidden":["dar"],"said":{}}"""

    @Before fun start() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }; ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(60_000, 0) }
        app.post.send = { url, body -> asked += url to body; code to if (url.endsWith("summary")) summary else "{}" }
        tap("Next"); tap("Next"); tap("Level 4: Deep life sharing"); tap("Next"); tap("Next"); tap("No, don't share"); tap("Start")
    }
    /** The four at the bottom are matched in full: "Practise with someone" and "You take one side" are not them. */
    private fun tap(text: String, tab: Boolean = text in listOf("Today", "Library", "Practise", "You")) { val all = ui.onAllNodes(hasText(text, substring = !tab) and hasClickAction()); val n = if (tab) all.onLast() else all.onFirst(); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle(); if (tab) openSettings() }
    /** Settings on You are shut until asked for. */
    private fun openSettings() { val shut = ui.onAllNodesWithTag("fold_shut"); if (shut.fetchSemanticsNodes().isNotEmpty()) { shut.onFirst().run { runCatching { performScrollTo() }; performClick() }; ui.waitForIdle() } }
    private fun has(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun back() { ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun shot(name: String) { ui.waitForIdle(); val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last(); val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("votes-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    private fun until(what: () -> Boolean) { ui.waitUntil(5000) { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); what() }; ui.waitForIdle() }

    /** "Mastering fear", from its page to Finish. */
    private fun hear() {
        tap("Library"); tap("Real voices"); tap("And then what happened"); tap("Mastering fear"); tap("Skip ahead"); tap("Answer the questions"); tap("Some fears never leave"); tap("Trees"); tap("Build it up")
        repeat(3) { tap("I followed that") }; tap("Just right"); tap("Finish")
    }
    private fun two() = ui.runOnUiThread { app.store.finish("clip:one"); app.store.finish("clip:two") }

    @Test fun howDidTheySound() {
        hear(); assertFalse("not after the first", has("How did they sound?")); assertEquals(Heard(Felt.RIGHT, 1, 2), app.store.heard["dar"]); back()
        ui.runOnUiThread { app.store.finished.remove("clip:dar"); app.store.heard.clear() }; two()
        hear(); assertTrue(has("How did they sound?")); assertFalse("a question of its own", has("How was it?")); shot("sounded")
        assertEquals("kept already, whatever happens here", Felt.RIGHT, app.store.heard["dar"]!!.felt); assertTrue("clip:dar" in app.store.finished)
        tap("Reading aloud"); assertEquals(Heard(Felt.RIGHT, 1, 2, null, Sounded.READ), app.store.heard["dar"]); assertTrue("back to the theme", has("Search by word or title")); assertTrue(app.store.hidden.isEmpty())
        back(); hear(); assertFalse("never twice", has("How did they sound?"))
    }
    @Test fun theQuestionCanBeSkipped() { two(); hear(); tap("Skip this"); assertNull(app.store.heard["dar"]!!.sounded); assertTrue(has("Search by word or title")) }

    @Test fun everyReasonCanBeGiven() {
        tap("Library"); tap("Real voices"); tap("And then what happened"); tap("Mastering fear"); tap("Something's wrong"); shot("faults")
        listOf("It sounds read out", "Too slow or too clear", "The sound is bad", "The words don't match", "It's cut off", "It isn't suitable").forEach { assertTrue(it, has(it)) }
        tap("It's cut off"); assertEquals(Fault.CUT, app.store.heard["dar"]!!.fault); back(); assertTrue(has("It's cut off")); tap("Bring back"); assertTrue(app.store.heard.isEmpty())
    }

    /** With no address, nothing is offered and nothing is tried. */
    @Test fun withoutAServiceThereAreNoVotes() {
        app.votesAt = ""; two(); hear(); tap("Just talking"); back(); tap("You"); assertTrue(has("Share how it's going")); assertFalse(has("Vote on the recordings"))
        ui.activityRule.scenario.recreate(); ui.waitForIdle(); assertTrue(asked.isEmpty()); assertFalse(File(app.noBackupFilesDir, "votes.json").exists())
    }

    @Test fun fromConsentToDeletion() {
        ui.runOnUiThread { app.votesAt = "https://votes.test/" }; two(); hear(); tap("Just talking"); back(); assertTrue("nothing before yes", asked.isEmpty())
        tap("You"); ui.onNodeWithText("Vote on the recordings").performScrollTo(); shot("off"); assertFalse(has("Delete what I sent"))
        tap("Vote on the recordings"); shot("consent"); listOf("From now on", "recording's number", "first answers", "level you gave", "random number", "Never your voice", "internet address").forEach { assertTrue(it, has(it)) }
        tap("No, thank you"); assertFalse(app.post.votes.on); assertTrue(asked.isEmpty())
        tap("Vote on the recordings"); tap("Yes, send them"); until { app.store.crowd.hidden.isNotEmpty() }; assertEquals(listOf("https://votes.test/summary" to null), asked.toList())
        assertTrue(has("One recording is set aside")); tap("Library"); tap("Real voices"); tap("And then what happened"); assertFalse("not offered", has("Mastering fear"))
        // The next recording is sent by itself.
        back(); asked.clear(); tap("Up the cliff".let { if (has(it)) it else "All recordings" }); if (has("All recordings")) tap("Up the cliff"); tap("Something's wrong"); tap("Too slow"); until { asked.isNotEmpty() && app.post.votes.left == 0 }
        assertTrue(asked.single().second!!.contains("\"id\":\"pahaad\",\"fault\":\"slow\"")); if (!has("Vote on")) { while (ui.onAllNodes(hasText("You") and hasClickAction()).fetchSemanticsNodes().isEmpty()) back(); tap("You") }
        assertFalse("not in a backup", Regex("\"phone\":\"(\\w+)").find(asked.single().second!!)!!.groupValues[1] in app.store.export())
        // Deleting with no connection is finished off later.
        code = 0; ui.onNodeWithText("Delete what I sent").performScrollTo(); shot("on"); tap("Delete what I sent"); assertTrue(app.post.votes.on); tap("Tap again to delete"); until { asked.size == 2 }
        assertFalse(app.post.votes.on); assertTrue(has("will be deleted as soon as")); shot("deleting"); assertTrue(app.store.crowd.hidden.isEmpty())
        code = 200; val t = System.currentTimeMillis(); app.post.now = { t + 2 * 3_600_000L }; ui.runOnUiThread { app.post.go() }; until { !app.post.votes.erasing }; assertTrue(has("What you sent has been deleted.")); assertEquals("https://votes.test/delete", asked.last().first)
    }

    @Test fun theServiceBeingDownChangesNothing() {
        ui.runOnUiThread { app.votesAt = "https://votes.test" }; app.post.send = { _, _ -> throw java.io.IOException("down") }
        tap("You"); tap("Vote on the recordings"); tap("Yes, send them"); two(); hear(); tap("A bit stiff"); until { true }
        assertEquals(1, app.post.votes.left); assertEquals(Sounded.STIFF, app.store.heard["dar"]!!.sounded); back(); tap("Today"); tap("Carry on"); assertFalse("a practice opened", has("Carry on"))
    }

    @Test @Config(qualifiers = "w360dp-h640dp-night-xhdpi", fontScale = 1.5f) fun smallAndLarge() {
        ui.runOnUiThread { app.votesAt = "https://votes.test" }; two(); hear(); shot("small-sounded"); tap("Skip this"); tap("Mastering fear"); tap("Something's wrong"); shot("small-faults"); tap("Cancel"); back(); back()
        tap("You"); tap("Vote on the recordings"); shot("small-consent")
    }

    /** With No English, every new text has both scripts and no Latin letters. */
    @Test fun noEnglish() {
        ui.runOnUiThread { app.votesAt = "https://votes.test"; app.store.update { it.copy(urduOnly = true) } }; two(); ui.waitForIdle()
        fun hi(en: String) = app.words.find(en, app.store.settings.appInHi, app.store.settings.hindiFirst) ?: error("No Urdu for $en")
        fun look(name: String) { ui.waitForIdle(); ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.forEach { assertFalse("$name shows ${it.text}", Regex("[A-Za-z]").containsMatchIn(it.text)) }; shot("only-$name") }
        fun go(en: String) = tap(hi(en), en in listOf("Today", "Library", "Practise", "You"))
        go("Library"); go("Real voices"); go("And then what happened"); go("Mastering fear"); go("Something's wrong with this one"); look("faults"); go("Cancel"); go("Skip ahead"); go("Answer the questions")
        app.content.clips.first { it.id == "dar" }.questions.forEach { go(it.options[0]) }; go("Build it up"); repeat(3) { go("I followed that") }; go("Finish"); look("sounded"); go("A bit stiff"); back()
        go("You"); go("Vote on the recordings"); look("consent"); go("Yes, send them"); until { app.store.crowd.hidden.isNotEmpty() }; go("Library"); go("Real voices"); go("All recordings"); go("Up the cliff"); go("Something's wrong with this one"); go("It's cut off"); until { app.post.votes.sent }
        back(); go("You"); look("on"); go("Delete what I sent"); look("sure"); code = 0; go("Tap again to delete and stop"); look("deleting")
    }

    /** Opt-out at the start: Start is enabled right away, full details open from "See what is sent", and votes only begin after Start. */
    @Test fun askedInTheWelcome() {
        val scenario = ui.activityRule.scenario; app.store.update { Settings() }; scenario.recreate(); ui.waitForIdle(); tap("Next"); tap("Next"); tap("Level 4: Deep life sharing"); tap("Next"); tap("Next"); shot("welcome")
        ui.onNode(hasText("Start") and hasClickAction()).assertIsEnabled()
        assertFalse(app.post.votes.on)
        tap("See what is sent"); assertTrue(has("From now on, for each recording you hear")); shot("welcome-sent"); tap("No, thank you")
        assertFalse(app.post.votes.on)
        tap("Yes, share"); assertFalse("only from Start on", app.post.votes.on)
        tap("Start"); until { app.post.votes.on }
    }

    /** Leaving the default on enables votes on Start; turning votes off still lets learners send feedback on any public recording. */
    @Test fun optOutDefaultAndFeedbackRegardlessOfSetting() {
        val scenario = ui.activityRule.scenario
        app.store.update { Settings() }
        scenario.recreate(); ui.waitForIdle()
        ui.runOnUiThread { app.votesAt = "https://votes.test" }
        tap("Next"); tap("Next"); tap("Level 4: Deep life sharing"); tap("Next"); tap("Next")
        tap("Start"); until { app.post.votes.on }

        tap("You")
        ui.onNodeWithText("Vote on the recordings").performScrollTo().performClick(); ui.waitForIdle()
        assertFalse(app.post.votes.on)

        tap("Library"); tap("Real voices"); tap("And then what happened"); tap("Mastering fear")
        ui.onNodeWithContentDescription("Send feedback").performClick(); ui.waitForIdle()
        tap("Audio or playback issue")
        ui.onNode(hasSetTextAction()).performScrollTo().performTextInput("Quiet voice")
        ui.onNode(hasText("Send") and hasClickAction()).performClick(); ui.waitForIdle()
        until { asked.any { it.first == "https://votes.test/feedback" } }
        val req = asked.first { it.first == "https://votes.test/feedback" }
        assertTrue(req.second!!.contains("\"kind\":\"clip\""))
        assertTrue(req.second!!.contains("\"target\":\"dar\""))
        assertTrue(req.second!!.contains("\"tags\":[\"audio\"]"))
        assertTrue(req.second!!.contains("\"note\":\"Quiet voice\""))
        assertFalse(app.post.votes.on)
    }

    /** Voluntary feedback posts without turning recording votes on, and works with zero Latin letters under No English. */
    @Test fun feedbackSendsWithoutVotesAndInNoEnglish() {
        ui.runOnUiThread { app.votesAt = "https://votes.test" }
        assertFalse(app.post.votes.on)
        tap("You")
        ui.onAllNodes(hasText("Send feedback") and hasClickAction()).onFirst().run { performScrollTo(); performClick() }; ui.waitForIdle()
        tap("Suggestion")
        ui.onNode(hasSetTextAction()).performScrollTo().performTextInput("Nice app")
        ui.onNode(hasText("Send") and hasClickAction()).performClick(); ui.waitForIdle()
        until { asked.any { it.first.endsWith("/feedback") } }
        assertFalse("feedback must not enable recording votes", app.post.votes.on)
        val req = asked.first { it.first.endsWith("/feedback") }
        assertEquals("https://votes.test/feedback", req.first)
        assertTrue(req.second!!.contains("\"tags\":[\"idea\"]"))
        assertTrue(req.second!!.contains("\"note\":\"Nice app\""))

        // Under No English, the feedback dialog shows zero Latin letters.
        ui.runOnUiThread { app.store.update { it.copy(urduOnly = true) } }; ui.waitForIdle()
        fun ur(en: String) = app.words.find(en, app.store.settings.appInHi, app.store.settings.hindiFirst) ?: error("No Urdu for $en")
        ui.onAllNodes(hasText(ur("Send feedback")) and hasClickAction()).onFirst().run { performScrollTo(); performClick() }; ui.waitForIdle()
        ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .forEach { assertFalse("feedback No English shows ${it.text}", Regex("[A-Za-z]").containsMatchIn(it.text)) }
        tap(ur("Cancel"))
    }
}
