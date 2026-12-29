package app.guftagu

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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowMediaPlayer
import java.io.File
import android.graphics.Bitmap
import android.graphics.Canvas

/** Goes through the whole app in Urdu-only mode and fails on the first Latin letter shown or read out. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class UrduOnlyTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp
    private var devanagari = true

    @Before fun turnOn() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(60_000, 0) }
        app.packs.install(PacksTest.pack().inputStream())
        fun press(x: String) { ui.onAllNodes(hasText(x, substring = true) and hasClickAction()).onFirst().performClick(); ui.waitForIdle() }
        press("Next"); press("Next"); press("Phase 4: Deep life sharing"); press("Next"); press("Next")
        ui.onAllNodes(isToggleable())[0].performScrollTo().performClick()
        assertTrue(app.store.settings.urduOnly)
        look("welcome"); repeat(4) { ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle(); look("welcome-${3 - it}") }
        repeat(4) { tap("Next") }; tap("No, don't share"); tap("Start")
    }

    /** Checks everything on screen, drawn or spoken, and saves a picture. */
    private fun look(name: String) {
        ui.waitForIdle()
        ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            val said = n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                listOfNotNull(n.config.getOrNull(SemanticsProperties.StateDescription), n.config.getOrNull(SemanticsActions.OnClick)?.label)
            said.forEach { assertFalse("$name shows \"$it\"", LATIN.containsMatchIn(it)); assertFalse("$name: markup in $it", it.contains('{') || it.contains("null")) }
        }
        val v = ui.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("only-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun ur(en: String) = app.words.find(en, devanagari, app.store.settings.hindiFirst) ?: error("No Urdu for $en")
    /** The four at the bottom are matched in full: "Practise with someone" and "You take one side" are not them. */
    private fun tapText(text: String, tab: Boolean = false) {
        val all = ui.onAllNodes(hasText(text, substring = !tab) and hasClickAction())
        val node = if (tab) all.onLast() else all.onFirst()
        runCatching { node.performScrollTo() }
        node.performClick(); ui.waitForIdle()
    }
    private fun tap(en: String) = tapText(ur(en), en in listOf("Today", "Library", "Practise", "You"))
    private fun shows(en: String) = ui.onAllNodesWithText(ur(en), substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun back() { ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }

    @Test fun todayAndRecall() {
        look("today"); tap("Recall")
        var n = 0
        while (shows("Show meaning")) {
            look("listen"); tap("Show meaning"); look("listen-open"); assertTrue(shows("In simpler words"))
            tap("Good"); assertTrue(++n < 20)
        }
        look("recall-end")
    }

    @Test fun speakingCard() {
        // Meet a phrase, then come back the next day, when its speaking card opens.
        val p = app.content.phrases.keys.first()
        ui.runOnUiThread {
            app.store.memory["$p:L"] = Fsrs.review(null, Grade.GOOD, app.store.day() - 1)
        }
        ui.waitForIdle(); tap("Recall")
        var n = 0
        while (!shows("Say this more beautifully") && shows("Show meaning")) { tap("Show meaning"); tap("Good"); assertTrue(++n < 30) }
        assertTrue("a speaking card turned up", shows("Say this more beautifully"))
        look("speak"); tap("Give me a hint"); look("speak-hint"); tap("Show the answer"); look("speak-open")
    }

    @Test fun everyConversationAndStoryTitle() {
        tap("Library")
        for (part in listOf("Real voices", "Stories", "Phrases")) { tap(part); look("library-" + part.take(6)); back() }
        tap("Practise")
        for (part in listOf("Conversations", "Speaking")) { tap(part); look("practise-" + part.take(6)); back() }
    }

    @Test fun conversation() {
        tap("Practise"); tap("Conversations"); tap("An unexpected guest"); look("talk")
        tap("I've said it. Show replies"); look("talk-replies")
        val best = app.content.dialogues[0].turns[0].replies
        for (r in best.reversed()) if (!shows("Compare them all")) tapText(r.line.forSpeaker(false).hi)
        look("talk-compare"); tap("Continue"); look("talk-next")
    }

    @Test fun storyAndScript() {
        tap("Library"); tap("Stories"); tapText(ur(app.content.stories[0].title)); look("story"); tapText(app.content.stories[0].lines[0].forSpeaker(false).hi); look("story-line")
        tap("Check my understanding"); look("story-questions"); back()
    }

    @Test fun longerStory() {
        val t = app.content.tales.last()
        tap("Library"); tap("Stories"); ui.onNodeWithText(ur(t.title)).performScrollTo(); look("tales"); tapText(ur(t.title)); look("tale"); if (shows("Now read it")) tap("Now read it"); look("tale-read"); ui.onNodeWithText(ur("A story from Pratham Books. See the original and who made it")).performScrollTo(); look("tale-credit"); tap("Check my understanding"); look("tale-questions"); back()
    }

    /** Someone who reads only Nastaliq gets the app in it, and Devanagari lessons answered in it. */
    @Test fun appSpeaksTheScriptYouRead() {
        ui.onNode(hasText(ur("Practise")) and hasClickAction()).performClick(); tap("Learn to read"); assertTrue(shows("Leave both off if you're learning both."))
        ui.onAllNodes(hasText("نستعلیق") and hasClickAction())[1].performScrollTo().performClick(); ui.waitForIdle()
        devanagari = false; assertTrue(app.store.settings.readsUr); look("reads-nastaliq")
        tapText("1. " + ur(app.content.lessons.getValue(Script.DEVANAGARI)[0].title)); look("reads-nastaliq-lesson")
    }

    @Test fun course() {
        tap("Where you are"); look("phase")
        tapText(ur("Open Phase %d activities").replace("%d", "${app.store.settings.effectivePhase}")); look("phase-buffet")
        Phase.entries.forEach { p -> tapText(ur("Phase %d").replace("%d", "${p.number}")); look("buffet-${p.number}") }
        back()
        tap("By theme"); look("course")
        app.content.course.forEach { u -> tapText("${u.index + 1}. " + ur(u.title)); look("unit-${u.id}"); back() }
    }

    @Test fun placeSwitch() {
        tap("Library"); tap("Real voices"); tap("Get more recordings"); look("places-top")
        val row = ui.onAllNodes(isToggleable()).filterToOne(hasText(app.words.find("Lucknow", devanagari)!!) and SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Switch))
        row.performScrollTo(); look("places"); row.performClick(); ui.waitForIdle()
        assertEquals(setOf("Lucknow"), app.store.settings.placesOff); assertTrue(app.packs.heard(app.store.settings).isEmpty()); look("places-off")
    }

    /** Every state of the download page, with a queue that stops partway. */
    @Test fun downloading() {
        // As if they had said "Not now" in the welcome, which asked for everything while there was no connection.
        ui.waitUntil(5000) { !app.downloads.running }; app.downloads.stop(app.downloads.left); app.store.update { it.copy(askedMore = false) }; ui.waitForIdle()
        val a = PacksTest.numbered("bihar-x", "Bihar", 5); val b = PacksTest.numbered("delhi-x", "Delhi", 6)
        var broken = true
        app.fetch = { url -> when { url.endsWith("catalog.json") -> PacksTest.catalog(listOf(Triple("bihar-x", "Bihar", a), Triple("delhi-x", "Delhi", b))).byteInputStream(); broken -> throw java.io.IOException("cut"); else -> (if ("bihar" in url) a else b).inputStream() } }
        tap("Library"); tap("Real voices"); tap("Get more recordings"); ui.waitUntil(5000) { app.downloads.left.size == 2 }; look("places-offers")
        tap("Download everything"); ui.waitUntil(5000) { !app.downloads.running }; look("places-stopped"); assertTrue(shows("The download stopped partway."))
        broken = false; tap("Continue"); ui.waitUntil(5000) { app.packs.installed.size == 3 && !app.downloads.running }; look("places-done"); assertTrue(shows("You have every recording there is so far."))
    }

    @Test fun show() { tap("Library"); tap("Shows and podcasts"); look("shows"); tap("Growing up in Karachi"); look("show-life"); back(); tap("Urdunama"); look("show"); tap("I've listened. Ask me about it"); look("show-question"); repeat(4) { tap("Next") }; look("show-retell"); tap("Finish"); assertTrue("show:urdunama" in app.store.finished) }

    @Test fun reading() {
        ui.onNode(hasText(ur("Practise")) and hasClickAction()).performClick(); tap("Learn to read")   // exactly: Today has a card that starts the same
        for ((script, name) in listOf(Script.DEVANAGARI to "देवनागरी", Script.NASTALIQ to "نستعلیق")) {
            val lessons = app.content.lessons.getValue(script)
            tapText(name); look("reading-$script")
            for (i in lessons.indices) { tapText("${i + 1}. " + ur(lessons[i].title)); look("lesson-$script-$i"); if (i == 7) { tap("Start reading"); look("write-$script"); tap("Skip writing"); look("task-$script") }; back() }
            tap("All the letters"); tapText(lessons[0].letters[0].glyph); look("chart-$script"); back()
            tap("Read whole lines"); tap("Check"); look("line-$script"); back()
        }
    }

    @Test fun recording() {
        tap("Library"); tap("Real voices"); tap("And then what happened"); look("theme"); tap("Mastering fear"); look("clip"); tap("Play"); look("clip-playing"); tap("Stop")
        tap("Skip ahead"); tap("Answer the questions"); look("clip-questions")
        app.content.clips.first { it.id == "dar" }.questions.forEach { tap(it.options[0]) }
        tap("Build it up"); tap("Show me the words"); look("clip-piece")
        tap("Next"); tap("I followed that"); tap("I followed that"); look("clip-read"); tap("Too hard"); tap("Finish")
        tap("Mastering fear"); assertTrue(shows("This one was hard last time. See how much more you catch now.")); tap("Something's wrong with this one"); look("clip-fault"); tap("The words don't match"); back(); look("library-hidden")
        ui.runOnUiThread { app.store.flag("dar", null) }
    }

    @Test fun libraryRecording() {
        ui.runOnUiThread { app.packs.label("# version 99\nxa | food | How I make biryani | میری بریانی | मेरी बिरयानी\nxb | shopping | A call from the shop | دکان سے فون | दुकान से फ़ोन\n") }; ui.waitForIdle()
        tap("Library"); look("voices"); tap("Real voices"); tap("What's cooking"); look("more-cooking"); back(); tap("All recordings"); look("more"); tap("Not heard yet"); tap("Under 20 s"); look("more-chips")
        ui.onNode(hasSetTextAction()).performTextInput("बिरयानी"); ui.waitUntil(5000) { assertFalse("never says so while there are some", shows("Nothing found. Try another spelling, or fewer letters.")); shows("1 recording") }; look("search")
        tapText("मेरी बिरयानी"); look("pack-clip")
        tap("Skip ahead"); tap("Answer the questions"); look("pack-questions"); assertTrue(shows("Which of these did you hear?"))
        app.packs.clips.first { it.title == "Cooking" }.segments.forEach { s -> runCatching { tapText(s.line.hi) } }
        tap("Build it up"); tap("Show me the words"); look("pack-piece")
        while (shows("Next") || shows("I followed that")) if (shows("I followed that")) tap("I followed that") else tap("Next")
        look("pack-read"); tap("Finish")
        assertTrue(app.packs.clips.any { "clip:${it.id}" in app.store.finished })
    }

    @Test fun speakingAndProgress() {
        tap("Practise"); tap("Speaking"); tap("Things to talk about"); tapText(app.content.topics[0].line.hi); look("topic"); back(); back()
        tap("Library"); tap("Phrases"); tap(app.content.decks[1].title); look("deck"); back(); back()
        tap("You"); look("progress")
        tap("Reminders"); look("nudges-off"); tap("Turn on the usual set"); look("nudges"); tap("Sun"); look("nudges-end"); back()
        ui.onAllNodesWithText(ur("Restore"), substring = true).onFirst().performScrollTo(); look("progress-end")
        // Without Devanagari the app itself switches to Urdu script.
        tapText("देवनागरी"); devanagari = false; look("progress-urdu")
        tap("Today"); look("today-urdu"); tap("Library"); tap("Real voices"); look("library-urdu"); tap("And then what happened"); tap("Mastering fear"); look("clip-urdu"); back(); back(); back()
        tap("You"); tap("Urdu"); assertTrue("one script stays on", app.store.settings.showUr)
        ui.onNodeWithTag("no_english").performScrollTo().performClick()
        assertFalse(app.store.settings.urduOnly); assertTrue("English is back", ui.onAllNodesWithText("Settings").fetchSemanticsNodes().isNotEmpty())
    }

    private companion object { val LATIN = Regex("[A-Za-z\\u00C0-\\u024F]") }
}
