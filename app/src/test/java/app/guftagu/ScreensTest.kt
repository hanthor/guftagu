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

/** Walks through every screen as a learner would, on a phone without an Urdu voice. Pictures land in build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class ScreensTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp

    @Before fun pastWelcome() { slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }; shot("welcome")
        tap("Next"); shot("welcome-1")
        tap("Next"); shot("welcome-2")
        ui.onNode(hasText("Next") and hasClickAction()).assertIsNotEnabled()
        tap("Phase 4: Deep life sharing"); tap("Next"); shot("welcome-3")
        tap("Next"); shot("welcome-4")
        tap("No, don't share"); tap("Start") }

    /** The four at the bottom are matched in full: "Practise with someone" and "You take one side" are not them. */
    private fun tap(text: String) {
        val tab = text in listOf("Today", "Library", "Practise", "You")
        val all = ui.onAllNodes(hasText(text, substring = !tab) and hasClickAction())
        val node = if (tab) all.onLast() else all.onFirst()
        runCatching { node.performScrollTo() }
        node.performClick(); ui.waitForIdle()
    }
    private fun has(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun back() { ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun shot(name: String) {
        ui.waitForIdle()
        val v = ui.activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        ui.runOnUiThread { v.draw(Canvas(b)) }
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** A dialog is a window of its own, so [shot] misses it. */
    private fun shotDialog(name: String) {
        ui.waitForIdle()
        val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last(); assertNotSame(ui.activity.window.decorView, v)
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
        tap("Practise"); tap("Conversations"); shot("library")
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
        shot("today-voices"); tap("Library"); shot("voices"); tap("Real voices"); tap("And then what happened"); shot("theme"); tap("Mastering fear"); shot("clip-listen")
        ui.onNode(hasText("Answer the questions") and hasClickAction()).assertIsNotEnabled()
        tap("Play"); assertTrue(has("Stop"))
        assertFalse("the text stays hidden", has("qaabu"))
        tap("Stop"); tap("Skip ahead"); tap("Answer the questions")
        tap("Some fears never leave"); tap("Trees"); shot("clip-questions")
        tap("Build it up"); assertTrue(has("Part 1 of 2")); assertFalse(has("qaabu rahe"))
        tap("Show me the words"); assertTrue(has("qaabu rahe")); shot("clip-piece")
        tap("Next"); assertTrue(has("Part 2 of 2")); assertFalse(has("qaabu"))
        tap("I followed that"); assertTrue(has("The whole recording"))
        tap("I followed that"); tap("aur phir wahaan"); assertTrue(has("Beyond fear lies victory")); tap("Too hard"); shot("clip-read")
        tap("Finish"); assertTrue("clip:dar" in app.store.finished)
        assertEquals(Heard(Felt.HARD, 1, 2), app.store.heard["dar"])
        assertTrue("back to the theme, not the start", has("Search by word or title")); back(); assertTrue("back among the themes", has("By theme")); back()
        tap("You"); assertTrue(has("0:19"))
        tap("Library"); tap("Real voices"); tap("Whole conversations"); tap("Haggling for fish"); tap("Skip ahead"); tap("Answer the questions")
        tap("1,200"); tap("100 rupees"); tap("To come to the shop"); tap("Build it up"); tap("Show me the words"); shot("clip-call")
        assertTrue(has("Fish-seller"))
    }

    /** Someone who is lost on the first listen may see the words. What they answer then says nothing about their listening. */
    @Test fun theWordsOnTheFirstListen() {
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(60_000, 0) }
        tap("Library"); tap("Real voices"); tap("And then what happened"); tap("Mastering fear"); assertFalse(has("qaabu"))
        tap("Show me the words"); assertTrue(has("qaabu rahe")); shot("clip-words"); tap("Hide the words"); assertFalse(has("qaabu"))
        tap("Skip ahead"); tap("Answer the questions"); tap("Some fears never leave"); tap("Trees"); tap("Build it up"); tap("I followed that"); tap("I followed that"); tap("I followed that"); tap("Just right"); tap("Finish")
        assertEquals(Heard(Felt.RIGHT, 0, 0), app.store.heard["dar"]); assertTrue("clip:dar" in app.store.finished)
    }

    @Test fun placesThatStoppedThemComeBackOnce() {
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(60_000, 0) }
        tap("Library"); tap("Real voices"); tap("And then what happened"); tap("Mastering fear"); tap("Skip ahead"); tap("Answer the questions"); tap("Some fears never leave"); tap("Trees"); tap("Build it up")
        assertFalse("only once the words are asked for", has("What stopped you?")); tap("Show me the words"); tap("A new word"); tap("It went too fast"); shot("stuck-ask")
        tap("Next"); tap("Show me the words"); tap("I'm not sure what they meant"); tap("Next")
        assertTrue(has("Where you got stuck: 1 of 2")); assertTrue(has("Play it slower once")); assertFalse("hidden again", has("qaabu rahe")); shot("stuck-fast")
        tap("Next place"); assertTrue(has("2 of 2")); assertTrue(has("what came just before")); tap("Show me the words"); assertTrue("the line before as well", has("qaabu rahe") && has("qaabu pa chuka")); shot("stuck-meaning"); tap("On to longer pieces")
        assertTrue(has("The whole recording")); tap("I followed that"); tap("Finish")
        val want = mapOf(Stop.FAST to 1, Stop.MEANING to 1); assertEquals(want, app.store.heard.getValue("dar").stops); assertEquals(want, Store(app.store.export()) {}.heard.getValue("dar").stops)
        back(); tap("You"); assertFalse("too little to tell", has("What stops you"))
        app.store.rate("x", Felt.HARD, 1, 2, 1, mapOf(Stop.FAST to 4)); assertEquals(listOf(Stop.FAST to 5, Stop.MEANING to 1), app.store.stops())
        ui.waitForIdle(); ui.onNodeWithText("What stops you in recordings").performScrollTo(); assertTrue(has("Mostly speed")); shot("stuck-progress")
    }

    @Test fun faultyRecordingIsHiddenAndBroughtBack() {
        tap("Library"); tap("Real voices"); tap("And then what happened"); tap("Mastering fear"); tap("Something's wrong"); shotDialog("clip-fault"); tap("The sound is bad")
        assertFalse(has("Mastering fear")); assertEquals(setOf("dar"), app.store.hidden)
        back(); assertTrue(has("The sound is bad")); ui.onNodeWithText("Bring back").performScrollTo(); shot("library-hidden"); tap("Bring back"); assertTrue(app.store.heard.isEmpty())
        tap("And then what happened"); assertTrue(has("Mastering fear"))
    }

    /** From an empty library to one tap, with practice going on while the packs arrive, and one place removed again. */
    @Test fun downloadingPlaces() {
        ui.waitUntil(5000) { has("Your recordings are waiting for Wi-Fi.") }; shot("today-waiting")
        // As if they had said "Not now" in the welcome, which asked for everything while there was no connection.
        ui.waitUntil(5000) { !app.downloads.running }; app.downloads.stop(app.downloads.left); app.store.update { it.copy(askedMore = false) }; ui.waitForIdle()
        val hold = java.util.concurrent.CountDownLatch(1)
        val zips = listOf("luck" to "Lucknow", "luck-2" to "Lucknow", "hyd" to "Hyderabad").mapIndexed { i, (id, place) -> "$id.zip" to (id to place to PacksTest.numbered(id, place, i)) }.toMap()
        app.fetch = { url ->
            if (url.endsWith("catalog.json")) PacksTest.catalog(zips.values.map { (p, z) -> Triple(p.first, p.second, z) }).byteInputStream()
            else { if (!url.endsWith("/luck.zip")) hold.await(); zips.getValue(url.substringAfterLast('/')).second.inputStream() }
        }
        ui.waitUntil(5000) { app.downloads.left.isNotEmpty() }; ui.waitForIdle()
        ui.onNodeWithText("Choose places").performScrollTo(); shot("today-more"); tap("Library"); shot("voices-empty"); tap("Real voices"); tap("Get more recordings"); shot("places-built-in")
        ui.waitUntil(5000) { app.downloads.left.size == 3 }; shot("places-empty")
        tap("Download everything"); ui.waitUntil(5000) { app.packs.installed.size == 1 }; ui.waitForIdle()
        assertTrue(has("4 to go")); shot("places-loading"); back(); assertTrue(has("Downloading recordings")); assertTrue("usable at once", has("What's cooking")); shot("voices-loading")
        hold.countDown(); ui.waitUntil(5000) { !app.downloads.running }; ui.waitForIdle()
        assertEquals(3, app.packs.installed.size); tap("Get more recordings"); assertTrue(has("You have every recording")); shot("places-full")
        ui.onAllNodes(hasText("Remove") and hasClickAction())[1].performScrollTo().performClick(); tap("Tap again"); ui.waitUntil(5000) { app.packs.places == listOf("Lucknow") }
        back(); tap("What's cooking"); assertTrue(has("Search by word or title")); shot("theme-full")
        back(); tap("All recordings"); shot("library-all"); tap("Not heard yet"); tap("Under 20 s")
    }

    @Test fun sharingShowsEverythingFirst() {
        tap("You"); assertFalse(has("Share how it's going"))
        ui.runOnUiThread { app.store.rate("dar", Felt.EASY, 2, 2) }
        tap("Share how it's going"); assertTrue(has("dar easy 2/2 -")); assertNull(org.robolectric.Shadows.shadowOf(app).nextStartedActivity); shotDialog("share")
        ui.onNode(hasText("Share") and hasClickAction()).performClick(); ui.waitForIdle()
        val sent = org.robolectric.Shadows.shadowOf(app).nextStartedActivity.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)!!
        assertEquals(app.store.report(), sent.getStringExtra(android.content.Intent.EXTRA_TEXT))
        tap("Share how it's going"); tap("Send to the makers")
        val page = org.robolectric.Shadows.shadowOf(app).nextStartedActivity.data!!
        assertEquals("/hanthor/guftagu/issues/new", page.path); assertTrue(app.store.report() in page.getQueryParameter("body")!!)
        ui.runOnUiThread { repeat(300) { app.store.rate("x%010d".format(it), Felt.RIGHT, 10, 10) }; app.store.flag("x0000000299", Fault.UNSUITABLE) }
        assertTrue("GitHub refuses longer addresses", issue(app.store).length < 8000); assertTrue("x0000000299 right" in android.net.Uri.parse(issue(app.store)).getQueryParameter("body")!!)
        tap("Share how it's going"); assertTrue(has("only the first 120")); ui.onNode(hasText("Cancel") and hasClickAction()).performClick()
        tap("Privacy policy"); assertEquals(PRIVACY, org.robolectric.Shadows.shadowOf(app).nextStartedActivity.dataString)
    }

    @Test fun missingRecordingDoesNotTrapYou() {
        ShadowMediaPlayer.setMediaInfoProvider { null }
        val offeredId = Guide.today(app.content, app.packs.clips, app.store).items.first { it.kind == Act.HEAR }.key.substringAfter(':')
        tap("Real voices"); tap("Play"); assertTrue(has("didn't play")); tap("Answer the questions"); assertTrue(has(app.content.clips.first { it.id == offeredId }.questions[0].options[0]))
    }

    @Test fun story() {
        tap("Library"); tap("Stories"); tap("The train and")
        tap("do nawaab"); assertTrue(has("Two nawabs were standing")); shot("story")
        tap("Check my understanding")
        tap("They arrived late"); shot("story-question"); tap("They didn't dare")
        tap("Finish")
        assertTrue("story:nawab" in app.store.finished)
    }

    @Test fun longerStories() = tale("")
    @Test @Config(qualifiers = "w360dp-h640dp-night-xhdpi", fontScale = 1.5f) fun longerStoriesInHindiLarge() { ui.runOnUiThread { app.store.update { it.copy(showUr = false, showRo = false) } }; tale("-large") }
    private fun tale(as_: String) {
        val t = app.content.longer.first()
        tap("Library"); tap("Stories"); assertTrue(has("Longer stories, the easiest first")); ui.onAllNodesWithText(app.content.longer[1].title).onFirst().performScrollTo(); shot("tales$as_")
        tap(t.title); shot("tale$as_"); if (has("Now read it")) tap("Now read it"); tap(t.lines[0].hi); assertTrue(has(t.lines[0].en)); shot("tale-read$as_")
        ui.onNodeWithText("Published by Pratham Books on StoryWeaver", substring = true).performScrollTo(); shot("tale-credit$as_")
        tap("Check my understanding"); shot("tale-questions$as_"); t.questions.forEach { tap(it.options[0]) }; tap("Finish"); assertTrue("story:${t.id}" in app.store.finished)
    }

    /** The old tales stand on a shelf of their own, with their drawings whole. */
    @Test fun oldTales() = fable("")
    @Test @Config(qualifiers = "w360dp-h640dp-night-xhdpi", fontScale = 1.5f) fun oldTalesInHindiLarge() { ui.runOnUiThread { app.store.update { it.copy(showUr = false, showRo = false) } }; fable("-large") }
    private fun fable(as_: String) {
        tap("Library"); tap("Stories"); ui.onNodeWithText("Old tales, the easiest first").performScrollTo(); ui.onAllNodesWithText(app.content.fables[1].title).onFirst().performScrollTo(); shot("fables$as_"); assertEquals(8, app.content.fables.size)
        val t = app.content.fables.first { it.id == "kuan" }; tap(t.title); shot("fable$as_"); ui.onNodeWithText("Drawing by E. Boyd Smith", substring = true).performScrollTo(); shot("fable-credit$as_"); assertFalse(has("Pratham")); if (has("Now read it")) tap("Now read it"); tap(t.lines[0].hi); assertTrue(has(t.lines[0].en))
        tap("Check my understanding"); t.questions.forEach { tap(it.options[0]) }; tap("Finish"); assertTrue("story:kuan" in app.store.finished)
    }

    /** Answers a whole lesson as a learner who misses one word, and returns the number of tasks. */
    private fun readThrough(lesson: ScriptLesson, name: String): Int {
        val questions = listOf("Which sound is this?", "What does this say?", "Which one is this?", "Which one did you hear?")
        var n = 0
        var missed = false
        val seen = mutableSetOf<String>()
        // Each new letter is written first: over the model, then from memory.
        fun draw() { ui.onNodeWithContentDescription("Writing area").performScrollTo().performTouchInput { swipe(percentOffset(.7f, .3f), percentOffset(.3f, .7f)) }; ui.waitForIdle() }
        var written = 0
        while (has("Trace it with your finger")) {
            if (written == 0) { ui.onNodeWithText("Now from memory").assertIsNotEnabled(); draw(); shot("$name-trace") } else draw()
            tap("Now from memory"); draw(); tap("Compare"); if (written++ == 0) shot("$name-compare")
            tap("Next")
            if (written == 2) tap("Skip writing")
        }
        assertEquals(2, written)
        while (true) {
            val q = questions.firstOrNull { has(it) } ?: break
            assertTrue(n++ < 50); if (seen.add(q)) shot("$name-${q.substringAfterLast(' ').dropLast(1)}")
            fun face(text: String) = ui.onAllNodes(hasText(text) and hasClickAction().not()).fetchSemanticsNodes().isNotEmpty()
            val answer = when (q) {
                questions[0] -> lesson.letters.first { face(shown(it)) }.sound
                questions[1] -> lesson.words.first { face(it.written(lesson.script)) }.ro
                else -> lesson.words.first { face(it.ro) }.written(lesson.script)
            }
            if (q == questions[2] && !missed) {
                missed = true
                ui.onAllNodes(hasClickAction() and hasText(answer).not() and hasText("Next").not() and hasContentDescription("Back").not()).onFirst().performScrollTo().performClick(); ui.waitForIdle(); shot("$name-wrong")
            } else ui.onAllNodes(hasText(answer) and hasClickAction()).onFirst().performScrollTo().performClick()
            tap("Next")
        }
        repeat(4) { i ->
            assertTrue(has("Spell the word"))
            val w = lesson.words.first { ui.onAllNodes(hasText(it.ro)).fetchSemanticsNodes().isNotEmpty() }
            Reading.pieces(w.written(lesson.script)).forEachIndexed { j, p ->
                val tile = p.trim().let { if (it[0] in '\u093E'..'\u094C' || it[0] in '\u0900'..'\u0903') "◌$it" else it }
                ui.onAllNodes(hasClickAction() and SemanticsMatcher("tile $tile") { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == tile } == true }).onFirst().performScrollTo().performClick(); ui.waitForIdle()
                if (i == 0 && j == 1) shot("$name-spell")
            }
            tap("Next")
        }
        return n
    }

    @Test fun learnToReadNastaliq() {
        tap("Practise"); tap("Learn to read"); tap("نستعلیق"); shot("read-nastaliq"); tap("Breath and hamza"); shot("read-nastaliq-letters"); tap("Start reading")
        assertEquals("3 letters, 16 words and one repeat", 20, readThrough(app.content.lessons.getValue(Script.NASTALIQ)[6], "read-nastaliq"))
        assertTrue(has("with 1 to look at again")); assertTrue("script:6" in app.store.finished); shot("read-nastaliq-end")
        tap("Finish"); assertTrue(has("1 tricky words come first")); tap("Mixed practice"); assertTrue(has("What does this say?"))
    }

    @Test fun learnToReadDevanagari() {
        tap("Practise"); tap("Learn to read"); tap("देवनागरी"); shot("read-devanagari"); tap("Short i, long ee"); shot("read-devanagari-letters"); tap("Start reading")
        assertEquals("7 letters, 16 words and one repeat", 24, readThrough(app.content.lessons.getValue(Script.DEVANAGARI)[2], "read-devanagari"))
        assertTrue("deva:2" in app.store.finished); tap("Finish")
        tap("All the letters"); tap("ज़"); shot("read-chart")
    }

    @Test fun answersComeInTheScriptYouRead() {
        tap("Practise"); tap("Learn to read"); assertTrue(has("Leave both off if you're learning both.")); shot("reads-none")
        ui.onAllNodes(hasText("देवनागरी") and hasClickAction())[1].performClick(); ui.waitForIdle()
        assertTrue(app.store.settings.readsHi)
        tap("Boats and dots"); assertTrue(has("बात")); assertFalse(has("baat")); shot("reads-devanagari-lesson"); tap("Start reading"); tap("Skip writing"); assertFalse(has("naana"))
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle()
        tap("You"); assertTrue(has("Reading lessons are off"))
        ui.onAllNodes(hasText("نستعلیق") and hasClickAction())[1].performScrollTo().performClick(); ui.waitForIdle()
        assertTrue(has("You're learning Nastaliq. Lessons give the answers in Devanagari."))
        ui.onAllNodes(hasText("نستعلیق") and hasClickAction()).onFirst().performScrollTo().performClick(); ui.waitForIdle(); shot("reads-both")
        assertTrue(has("You read both")); tap("Today"); assertFalse(has("Learn to read"))
    }

    @Test fun courseLeadsToday() {
        assertFalse(has("Unit 1 of 13")); shot("today-course")
        tap("Activities for Phase"); shot("phase-buffet")
        assertTrue(has("Pick anything that fits this phase"))
        tap("Phase 1"); assertTrue(has("Videos for beginners")); assertFalse(has("Real voices"))
        back()
        tap("Where you are"); tap("By theme"); shot("course")
        tap("Come in, sit down"); shot("unit"); assertTrue(has("An unexpected guest")); assertTrue(has("Calling a restaurant"))
        tap("Phrases"); assertTrue(has("Please come in, have a seat.") || has("aaiye")); shot("unit-phrases")
        back(); assertTrue("back to the unit", has("Calling a restaurant")); back()
        tap("What's cooking"); assertTrue(has("Get more recordings")); assertFalse(has("Work on this unit")); shot("unit-food")
    }

    @Test fun writingModelsFit() {
        for ((script, name, n) in listOf(Triple(Script.NASTALIQ, "نستعلیق", 1), Triple(Script.NASTALIQ, "نستعلیق", 5), Triple(Script.DEVANAGARI, "देवनागरी", 3))) {
            if (has("Namaste") || has("Aadaab")) { tap("Practise"); tap("Learn to read") }; tap(name); val l = app.content.lessons.getValue(script)[n]; tap("${n + 1}. ${l.title}"); tap("Start reading"); shot("model-$script-$n")
            ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle()
        }
    }

    @Test fun assignmentOutside() {
        tap("Library"); tap("Shows and podcasts"); shot("shows"); tap("Urdu Bagh"); shot("show"); tap("Open it")
        val sent = org.robolectric.Shadows.shadowOf(app).nextStartedActivity
        assertEquals(android.content.Intent.ACTION_VIEW, sent.action); assertEquals(app.content.shows.first { it.id == "urdubagh" }.url, sent.dataString)
        tap("I've listened"); assertTrue(has("Question 1 of 4")); shot("show-question"); repeat(4) { tap("Next") }
        assertTrue(has("in one minute")); assertFalse("show:urdubagh" in app.store.finished); tap("Finish"); assertTrue("show:urdubagh" in app.store.finished)
    }

    @Test fun readWholeLines() {
        ui.runOnUiThread { app.content.lessons.getValue(Script.DEVANAGARI).take(9).forEach { app.store.finish(it.id) } }
        tap("Practise"); tap("Learn to read"); tap("देवनागरी"); assertTrue(has("Four lines made only of letters")); tap("Read whole lines"); shot("read-line")
        repeat(4) { i ->
            tap("Check")
            if (i == 2) tap("Next line") else { tap("Read it again"); tap("I've read it"); tap("Read it again"); tap("I've read it"); if (i == 3) shot("read-line-open"); tap("Next line") }
        }
        assertTrue(has("Lines read: 4")); assertTrue(has("First reading")); shot("read-lines-end"); assertTrue("lines:deva" in app.store.finished)
    }

    @Test fun speakingAndProgress() {
        tap("Practise"); tap("Speaking"); tap("Things to talk about"); tap("Describe an ordinary day"); shot("topic")
        repeat(2) { ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
        tap("Library"); tap("Phrases")
        shot("phrases"); tap("Sher-o-shayari"); shot("deck")
        repeat(2) { ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
        tap("You"); shot("progress"); tap("karti hoon"); tap("Roman"); tap("देवनागरी"); tap("Urdu")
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

    /** Someone who had the app before the questions existed: asked once on Today, and nothing they had chosen is lost. */
    @Test fun questionsForPeopleWhoHaveTheApp() {
        ui.runOnUiThread { app.store.update { it.copy(phase = 0, level = 0, newPerDay = 12, placesOff = setOf("Hyderabad")) }; app.store.finish("story:nawab") }; ui.waitForIdle()
        assertTrue(has("Make it yours")); tap("Answer them"); assertFalse("no skipping out of it here", has("Skip the questions")); tap("Mostly Hindi"); tap("Next")
        tap("Not now"); tap("Next"); tap("Phase 1: Here and now"); tap("Next"); tap("Food"); tap("Health"); tap("Technology"); ui.onNode(hasText("Sport and games", substring = true) and hasClickAction()).assertIsNotEnabled(); tap("Technology"); tap("Next"); tap("Start")
        val s = app.store.settings; assertEquals(1, s.effectivePhase); assertEquals(1, s.effectiveSpectrum); assertEquals("hi", s.lean); assertEquals(setOf("Food", "Health"), s.interests); assertTrue(s.noReading); assertFalse(s.showUr)
        assertEquals("their own number of phrases stays", 12, s.newPerDay); assertEquals(setOf("Hyderabad"), s.placesOff); assertTrue("story:nawab" in app.store.finished)
        assertFalse(has("Make it yours")); assertFalse(has("Learn to read")); assertTrue(has("नमस्ते")); shot("today-hindi")
        tap("You"); tap("Level, reading, place and interests"); assertTrue(has("Where on the Hindi–Urdu spectrum?")); tap("Next"); tap("Yes, a little each day"); back(); back(); tap("Today"); assertTrue(has("Learn to read: Hindi script") || has("Where you are"))
    }

    /** Leaving one out, stopping halfway, turning the phone, and carrying on. */
    @Test fun aDayWithInterruptions() {
        ui.runOnUiThread { for (d in 20806L..20809L) app.store.days[d] = DayLog(reviews = 1, seconds = 900); app.store.memory["e01:L"] = Memory(1.0, 5.0, 20809L, 20810L); app.today = { 20810 } }; ui.activityRule.scenario.recreate(); ui.waitForIdle()   // a day with a story; they come every other day
        tap("Start today's practice"); assertTrue(has("Show meaning")); tap("Show meaning"); tap("Good"); back()
        assertTrue("back between tasks; some days have four", has("0 of 6 done") || has("0 of 5 done") || has("0 of 4 done")); shot("day"); tap("Something else instead"); assertFalse(has("Recall"))
        val swapped = app.store.offer!!.items.first(); assertNotEquals(Act.RECALL, swapped.kind)
        ui.activityRule.scenario.recreate(); ui.waitForIdle(); assertEquals("still past recall after turning the phone", swapped, app.store.offer!!.items.first()); tap("Begin"); assertFalse(has("Something else instead")); back()
        // What they turn down goes, something of another kind comes, and it's the same after they come back.
        val seen = mutableSetOf<String>(); repeat(8) { val now = app.store.offer!!.items.first { !Guide.done(app.content, app.store, it) }.key; assertTrue("$now came back", seen.add(now)); tap("Something else instead") }; shot("day-else")
        val left = app.store.offer; ui.activityRule.scenario.recreate(); ui.waitForIdle(); assertEquals(left, app.store.offer); assertFalse("nothing was done", app.store.finished.isNotEmpty())
    }

    @Test fun holdingAWordOutsideRecordings() {
        tap("Library"); tap("Stories"); tap("The train and")
        val x = ui.onAllNodes(hasText("do nawaab", substring = true), useUnmergedTree = true).onFirst(); val out = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        x.performScrollTo(); x.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action!!(out)
        val text = out[0].layoutInput.text.text; val at = out[0].getBoundingBox(text.indexOf("station") + 3).center
        x.performTouchInput { longClick(at) }; ui.waitForIdle(); ui.waitUntil(5000) { has("on your phone") || has("Real people saying it") }; shotDialog("word-none"); assertTrue(has("station")); assertFalse("a hold isn't a tap", has("Two nawabs were standing"))
        ui.runOnUiThread { ui.activity.env.answered() }; ui.waitForIdle(); assertFalse(has("What it means")); tap("do nawaab"); assertTrue(has("Two nawabs were standing"))
    }

    private val named = "# version 9\n" + (0..23).joinToString("") { "p${it}a | ${if (it == 3) "faith!, " else ""}food | Rice, way ${it + 1} | چاول ${"ا".repeat(it + 1)} | चावल ${"अ".repeat(it + 1)}\np${it}b | work | Shop call ${it + 1} | دکان ${"ا".repeat(it + 1)} | दुकान ${"अ".repeat(it + 1)}\n" }
    /** Two packs, with a catalogue that says where their recordings are from and has titles beside it. */
    private fun offerPlaces() {
        fun many(ids: IntRange, place: String) = ids.joinToString("") { n -> PacksTest.CLIPS.replace("# xa", "# p${n}a").replace("# xb", "# p${n}b").replace("| Lucknow |", "| $place |").replace("| Mau |", "| $place |").replace("12.0", "${8 + n}.0").replace("80.0", "${60 + n}.0") }
        val zips = listOf(Triple("up", "Uttar Pradesh", PacksTest.pack("up", title = "Uttar Pradesh", clips = many(0..11, "Ayodhya"), all = (0..11).flatMap { listOf("p${it}a", "p${it}b") })), Triple("luck", "Lucknow", PacksTest.pack("luck", clips = many(12..23, "Lucknow"), all = (12..23).flatMap { listOf("p${it}a", "p${it}b") })))
        val catalog = PacksTest.catalog(zips, mapOf("up" to "Ayodhya", "luck" to "Lucknow"), 24, named)
        app.fetch = { url -> when { url.endsWith("catalog.json") -> catalog.byteInputStream(); url.endsWith("titles.txt") -> named.byteInputStream(); else -> zips.first { url.endsWith("/${it.first}.zip") }.third.inputStream() } }
        ui.runOnUiThread { app.downloads.look() }; ui.waitUntil(5000) { !app.downloads.checking && app.downloads.left.map { it.id }.containsAll(listOf("up", "luck")) && app.packs.labels.version == 9 }; ui.waitForIdle()
    }

    /** Someone picks Ayodhya, gets its recordings, and then hears it more than other places but not only. */
    @Test fun choosingAPlaceBeforeItsRecordingsAreHere() {
        offerPlaces(); tap("You"); tap("Level, reading, place and interests"); repeat(3) { tap("Next") }
        assertTrue(has("Which place do you want to hear most?")); tap("Ayodhya"); assertEquals("Ayodhya", app.store.settings.place)
        assertTrue(has("not on your phone yet")); ui.onNode(hasText("Download ·", substring = true) and hasClickAction()).performScrollTo(); shot("place-pick"); back()
        back(); back(); back(); tap("Today"); assertTrue(has("Voices from Ayodhya"))
        shot("today-place"); tap("Not now"); assertFalse(has("Voices from Ayodhya"))
        tap("You"); tap("Level, reading, place and interests"); repeat(3) { tap("Next") }; tap("Download ·"); ui.waitUntil(5000) { app.packs.installed.size == 1 && !app.downloads.running }; ui.waitForIdle()
        assertFalse(has("not on your phone yet")); assertEquals(listOf("up"), app.packs.installed.map { it.id }); shot("place-here"); repeat(4) { back() }
        // The next days: one from Ayodhya, and why.
        ui.runOnUiThread { app.content.clips.take(3).forEach { app.store.finished["clip:${it.id}"] = 1L }; app.today = { 20004L } }; ui.waitForIdle()
        val hear = Guide.today(app.content, app.packs.clips, app.store).items.first { it.kind == Act.HEAR }
        val clip = (app.content.clips + app.packs.clips).first { "clip:${it.id}" == hear.key }
        assertTrue(hear.note.startsWith(Why.PLACE.name)); assertEquals("Ayodhya", clip.sub)
        ui.activityRule.scenario.recreate(); ui.waitForIdle(); tap("Today"); ui.onNodeWithText(clip.name!!.en, substring = true).performScrollTo(); shot("today-why")
        tap("Start today's practice"); back(); while (!has("Why this one?")) tap("Something else instead"); assertTrue(has("Someone from Ayodhya, the place you chose.")); shot("day-why")
        tap("Begin"); assertTrue(has("Someone from Ayodhya, the place you chose.")); assertTrue(has(clip.name!!.en)); shot("clip-why")
    }

    /** A theme opens with everything in it, the shortest first, and a search. Each row helps to choose. */
    @Test fun findingARecording() {
        offerPlaces(); ui.runOnUiThread { app.downloads.get(app.downloads.left) }; ui.waitUntil(5000) { app.packs.installed.size == 2 && !app.downloads.running }; ui.waitForIdle()
        tap("Library"); tap("Real voices"); tap("What's cooking"); assertTrue(has("Under 20 s · ") || has("20–45 s · ")); shot("theme-all")
        ui.onNode(hasSetTextAction()).performTextInput("way 4"); ui.waitUntil(5000) { has("1 recording") }; assertTrue("but can be found", has("Rice, way 4")); shot("search-title")
        ui.onNode(hasSetTextAction()).performTextReplacement("biryani"); ui.waitUntil(5000) { has("“") }; shot("search-word")
        ui.onNode(hasSetTextAction()).performTextReplacement("qwerty"); ui.waitUntil(5000) { has("Nothing found") }; shot("search-none")
        ui.onNodeWithContentDescription("Clear").performClick(); ui.waitForIdle(); assertTrue(has("Under 20 s"))
        back(); back(); shot("voices-full"); assertFalse("no list calls a recording by its kind alone", ui.onAllNodesWithText("Phone call").fetchSemanticsNodes().isNotEmpty())
    }

    /** An interest with little to offer says so, and one with nothing isn't offered. */
    @Test fun thinInterestsSaySo() {
        tap("You"); tap("Level, reading, place and interests"); repeat(3) { tap("Next") }; assertFalse("held back until they're checked", has("Faith and festivals")); tap("Love and marriage")
        assertTrue(has("Love and marriage: only")); shot("interest-thin"); tap("Food"); assertFalse(has("Food: only"))
    }
}
