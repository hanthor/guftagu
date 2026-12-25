package app.guftagu

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import androidx.compose.ui.semantics.SemanticsActions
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Clips from YouTube, as a learner keeps and reviews them. The browser view here is a stand-in that loads nothing: the test answers for the player. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class VideoTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp
    private var only: Boolean? = null
    private var day = 20810L

    @Before fun start() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }; app.today = { day }
        ui.runOnUiThread { app.store.update { it.copy(level = 2, welcomed = true) } }; ui.waitForIdle()
    }

    private fun say(en: String) = only?.let { app.words.find(en, it, app.store.settings.hindiFirst) ?: error("No Urdu for $en") } ?: en
    private fun tap(en: String) = say(en).let { t ->
        val node = ui.onAllNodes((hasText(t, substring = true) or hasContentDescription(t)) and hasClickAction()).onFirst(); runCatching { node.performScrollTo() }; node.performClick(); ui.waitForIdle() }
    private fun wrote(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun has(en: String) = ui.onAllNodesWithText(say(en), substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun type(label: String, text: String) { ui.onNode(hasText(say(label)) and hasSetTextAction()).run { runCatching { performScrollTo() }; performTextReplacement(text) }; ui.waitForIdle() }
    private fun back() { ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun players(v: View = ui.activity.window.decorView): List<WebView> = if (v is WebView) listOf(v) else if (v is ViewGroup) (0 until v.childCount).flatMap { players(v.getChildAt(it)) } else emptyList()
    /** Lets the app ask the player how things stand, and answers. Returns the calls made after that. */
    private fun player(answer: String): String {
        ui.mainClock.advanceTimeBy(300)
        val s = shadowOf(players().single()); var call = ""
        repeat(8) { if (s.lastEvaluatedJavascript != YouTube.ASK) ui.mainClock.advanceTimeBy(260) }
        assertEquals(YouTube.ASK, s.lastEvaluatedJavascript)
        ui.runOnUiThread { s.lastEvaluatedJavascriptCallback.onReceiveValue("\"$answer\""); call = s.lastEvaluatedJavascript }
        ui.waitForIdle(); return call
    }
    private fun shot(name: String) {
        ui.waitForIdle()
        if (only != null) ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            (n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + listOfNotNull(n.config.getOrNull(SemanticsActions.OnClick)?.label))
                .forEach { assertFalse("$name shows \"$it\"", Regex("[A-Za-z]").containsMatchIn(it)) } }
        val v = ui.activity.window.decorView; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("video-${if (only == null) "" else "only-"}$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Keeps a clip from a listed video, and meets it again the next day. */
    private fun journey() {
        tap("Library"); tap("Out in the world"); shot("shows"); tap("A Mumbai taxi driver"); shot("offer")
        assertTrue("nothing is loaded yet", players().isEmpty()); assertTrue(has("Nothing comes from YouTube until you tap. Then its own player opens here, and YouTube and Google learn your internet address and what you watch. They may show ads."))
        tap("Watch it here. YouTube will see your visit")
        val web = players().single(); val s = shadowOf(web); val loaded = s.lastLoadDataWithBaseURL
        assertEquals("https://app.guftagu", loaded.baseUrl); assertEquals("https://" + ui.activity.packageName, loaded.baseUrl)
        assertTrue("https://www.youtube-nocookie.com/embed/AkT0UAjMT00?" in loaded.data); assertEquals(only != null, "&amp;hl=" in loaded.data)
        File("build/player.html").writeText(loaded.data)
        assertFalse(web.settings.allowFileAccess); assertFalse(web.settings.allowContentAccess); assertFalse(web.settings.domStorageEnabled)
        ui.onNodeWithText(say("Start here")).assertIsNotEnabled()
        assertEquals("starts once it's ready, since the tap asked for that", YouTube.GO, player("1,5,0,180,0")); assertEquals(YouTube.ASK, player("1,1,61.8,180,0"))
        tap("Start here"); shot("start"); ui.onNodeWithText(say("Stop here")).assertIsNotEnabled()
        player("1,1,67.6,180,0"); tap("Stop here"); assertEquals("stops to let them write", YouTube.REST, s.lastEvaluatedJavascript); shot("marked")
        say("%s, one second earlier").replace("%s", say("The start")).let { ui.onNodeWithContentDescription(it).performScrollTo().performClick() }; ui.waitForIdle()
        tap("Play just this clip"); assertEquals("play(60.8,67.6)", s.lastEvaluatedJavascript)
        type("A question to ask yourself later, if you like", "वो कहाँ जाता है?"); type("What was said, in your own words, if you like", "یہاں میرا نوٹ ہے"); shot("words")
        tap("Keep this clip"); assertTrue(has("Kept. It comes back in Recall from tomorrow.")); assertTrue(has("Your clips from this video")); shot("kept")
        val c = app.store.scenes.values.single(); assertEquals(Scene("AkT0UAjMT00", c.from, c.to, "A Mumbai taxi driver", day, "वो कहाँ जाता है?", "یہاں میرا نوٹ ہے"), c)
        tap("I've listened. Ask me about it"); assertTrue("the player goes with the page", players().isEmpty()); assertTrue(s.wasDestroyCalled()); back()

        day++; ui.activityRule.scenario.recreate(); ui.waitForIdle()
        ui.runOnUiThread { app.store.update { it.copy(newPerDay = 1) } }; ui.waitForIdle()
        ui.onAllNodes(hasText(say("Recall")) and hasClickAction()).onFirst().run { runCatching { performScrollTo() }; performClick() }; ui.waitForIdle()
        assertTrue(has("A clip you kept")); assertTrue(wrote("वो कहाँ जाता है?")); assertFalse("the note waits", wrote("نوٹ")); assertTrue(players().isEmpty()); shot("recall")
        tap("Play the clip. YouTube will see your visit"); assertEquals("only the clip", "play(60.8,67.6)", player("1,-1,60,180,0")); player("1,2,67.6,180,0"); shot("recall-played")
        tap("Show my note"); assertTrue(wrote("یہاں میرا نوٹ ہے")); shot("recall-open"); tap("Good")
        assertTrue(c.card in app.store.memory); assertEquals(1, app.store.log().reviews); assertTrue(players().isEmpty())
    }

    @Test fun keepingAClipAndMeetingItAgain() = journey()

    @Test fun ownLinks() {
        tap("Library"); tap("Out in the world"); tap("Clips from YouTube"); shot("own-empty")
        ui.onNodeWithText("Go to this video").assertIsNotEnabled()
        type("Link to a video", "https://www.youtube.com/@HUMTV"); assertTrue(has("That isn't a link to one video on YouTube.")); ui.onNodeWithText("Go to this video").assertIsNotEnabled(); shot("own-wrong")
        type("Link to a video", "https://youtu.be/abcDEF123_-?t=1m30s"); tap("Go to this video"); assertTrue(players().isEmpty()); assertTrue(has("A video from YouTube"))
        tap("Watch it here"); assertTrue("&amp;start=90" in shadowOf(players().single()).lastLoadDataWithBaseURL.data)
        player("1,1,91,600,0"); tap("Start here"); player("1,1,95,600,0"); tap("Stop here"); type("A name for this video, if you like", "Meri film"); tap("Keep this clip")
        assertEquals("Meri film", app.store.scenes.values.single().title); assertEquals("", app.store.scenes.values.single().note)
        back(); assertTrue(has("Your clips")); shot("own-list"); tap("Meri film"); shot("own-one")
        type("What was said, in your own words, if you like", "kuchh to kaha"); tap("Save it"); assertEquals("kuchh to kaha", app.store.scenes.values.single().note); assertFalse(has("Save it"))
        tap("Remove this clip"); ui.onNodeWithText("Remove").performClick(); ui.waitForIdle(); assertTrue(app.store.scenes.isEmpty()); assertTrue("back to the list", has("Link to a video"))
    }

    @Test fun whenItDoesNotWork() {
        tap("Library"); tap("Out in the world"); tap("A tale from Lucknow"); tap("Watch it here"); player("0,-1,0,0,-1")
        assertTrue(has("YouTube didn't answer.")); assertTrue("a broken player isn't left there", players().isEmpty()); shot("offline")
        tap("Try again"); player("1,-1,0,0,150"); assertTrue(has("YouTube won't play this video here.")); tap("Try again"); player("1,-1,0,0,100"); assertTrue(has("YouTube won't play this video here.")); assertFalse(has("Try again")); assertFalse(has("Start here")); shot("refused")
        tap("Open it on YouTube instead"); shadowOf(app).nextStartedActivity.let { assertEquals(Intent.ACTION_VIEW, it.action); assertEquals("https://www.youtube.com/watch?v=6tOKy90Udv0", it.dataString) }
        assertTrue("the questions are still there", has("Ask me about it"))
    }

    /** A tap on the player's own logo or on an ad opens outside; the player's inner pages stay where they are; anything odd goes nowhere. */
    @Test fun linksInThePlayerOpenOutside() {
        tap("Library"); tap("Out in the world"); tap("A tale from Lucknow"); tap("Watch it here")
        val web = players().single(); val client = shadowOf(web).webViewClient
        fun go(url: String, main: Boolean) = client.shouldOverrideUrlLoading(web, object : WebResourceRequest {
            override fun getUrl() = Uri.parse(url); override fun isForMainFrame() = main; override fun isRedirect() = false; override fun hasGesture() = true; override fun getMethod() = "GET"; override fun getRequestHeaders() = emptyMap<String, String>() })
        assertFalse(go("https://www.youtube-nocookie.com/embed/x", false)); assertNull(shadowOf(app).nextStartedActivity)
        assertTrue(go("https://www.youtube.com/watch?v=6tOKy90Udv0", true)); assertEquals("https://www.youtube.com/watch?v=6tOKy90Udv0", shadowOf(app).nextStartedActivity.dataString)
        for (odd in listOf("intent://x#Intent;end", "file:///data/data/app.guftagu/files/progress.json", "javascript:1")) { assertTrue(go(odd, true)); assertNull(odd, shadowOf(app).nextStartedActivity) }
        // Leaving the app stops it, as YouTube asks.
        player("1,1,5,100,0"); ui.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED); assertEquals(YouTube.REST, shadowOf(web).lastEvaluatedJavascript); assertTrue(shadowOf(web).wasOnPauseCalled())
    }

    /** With No English on. YouTube's own player isn't looked into: its texts are YouTube's, though it's asked to use Hindi or Urdu. */
    @Test fun withoutEnglishInHindi() { ui.runOnUiThread { app.store.update { it.copy(urduOnly = true, readsHi = true) } }; ui.waitForIdle(); only = true; journey(); clipsList() }
    @Test fun withoutEnglishInUrdu() { ui.runOnUiThread { app.store.update { it.copy(urduOnly = true, readsUr = true, showHi = false) } }; ui.waitForIdle(); only = false; journey(); clipsList() }
    private fun clipsList() {
        back(); tap("Library"); tap("Out in the world"); tap("Clips from YouTube"); shot("list"); ui.onAllNodes(hasText("वो कहाँ", substring = true) and hasClickAction()).onFirst().performScrollTo().performClick(); ui.waitForIdle(); shot("one")
        tap("Play the clip. YouTube will see your visit"); player("0,-1,0,0,-1"); shot("one-offline"); tap("Try again"); player("1,-1,0,0,101"); shot("one-refused"); tap("Remove this clip")
    }
}
