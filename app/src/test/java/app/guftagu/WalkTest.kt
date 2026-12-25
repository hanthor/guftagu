package app.guftagu

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.ShadowTextToSpeech
import java.io.File
import java.util.Locale

/**
 * Whole days of practice, done from first opening to "That's today's practice" through the app's own buttons, with the published recordings and a voice.
 * What each learner sees and hears is written to build/walk. Only on request: GUFTAGU_PACKS=folder of pack zips, once LearnerTest has unpacked them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class WalkTest {
    init { ShadowTextToSpeech.reset(); ShadowTextToSpeech.addLanguageAvailability(Locale("hi", "IN")); ShadowTextToSpeech.addLanguageAvailability(Locale("ur", "PK")) }
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as GuftaguApp
    private val log = StringBuilder(); private var who = ""; private var n = 0; private var day = 20400L
    private var spoken = 0

    @Before fun packs() {
        val zips = System.getenv("GUFTAGU_PACKS"); assumeTrue(zips != null)
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; app.fetch = { throw java.io.IOException("offline") }; app.today = { day }
        val to = File(app.filesDir, "packs"); to.deleteRecursively(); java.nio.file.Files.createSymbolicLink(to.toPath(), File(zips!!, "installed").toPath())
        app.packs.load(); app.packs.remove(emptyList()); assertTrue(app.packs.clips.size > 1000)
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(400_000, 0) }
        voice()
    }
    private fun voice() { ui.runOnUiThread { shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).onInitListener.onInit(android.speech.tts.TextToSpeech.SUCCESS) }; ui.waitForIdle() }

    private fun all(m: SemanticsMatcher) = ui.onAllNodes(m, useUnmergedTree = false)
    private fun has(t: String) = all(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty()
    private fun button(t: String) = hasText(t, substring = true) and hasClickAction()
    private fun can(t: String) = all(button(t) and isEnabled()).fetchSemanticsNodes().isNotEmpty()
    private fun tap(t: String) { val x = all(button(t) and isEnabled()).onFirst(); runCatching { x.performScrollTo() }; x.performClick(); ui.waitForIdle(); log.append("    > $t\n") }
    private fun back() { ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle(); log.append("    > (back)\n") }
    /** Writes down every text on the screen, and what the voice was asked to say. */
    private fun look(name: String, picture: Boolean = false) {
        ui.waitForIdle()
        val texts = mutableListOf<String>()
        fun walk(x: androidx.compose.ui.semantics.SemanticsNode) { x.config.getOrNull(SemanticsProperties.Text)?.let { t -> texts += t.joinToString(" / ") { it.text } + if (x.config.contains(SemanticsProperties.Disabled)) " (off)" else "" }
            x.config.getOrNull(SemanticsProperties.ContentDescription)?.let { texts += "[${it.joinToString()}]" }; x.children.forEach(::walk) }
        ui.onAllNodes(isRoot()).fetchSemanticsNodes().forEach(::walk)
        val said = ShadowTextToSpeech.getLastTextToSpeechInstance()?.let { shadowOf(it).spokenTextList }.orEmpty()
        log.append("\n--- $name\n").append(texts.joinToString(" | ")).append('\n')
        if (said.size > spoken) { log.append("  voice: ${said.drop(spoken).joinToString(" ‖ ")}\n"); spoken = said.size }
        if (picture) { val v = android.view.inspector.WindowInspector.getGlobalWindowViews().last(); val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); ui.runOnUiThread { v.draw(Canvas(b)) }
            File("build/walk").apply { mkdirs() }.resolve("$who-${"%02d".format(++n)}-$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 90, it) } }
        File("build/walk").apply { mkdirs() }.resolve("$who.txt").writeText(log.toString())
    }

    /** Presses and holds the middle of a word in the first text holding it. */
    private fun hold(word: String) {
        val x = all(hasText(word, substring = true)).fetchSemanticsNodes().let { ui.onAllNodes(hasText(word, substring = true), useUnmergedTree = true).onFirst() }
        runCatching { x.performScrollTo() }
        val got = mutableListOf<TextLayoutResult>(); x.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(got)
        val i = got[0].layoutInput.text.text.indexOf(word); val box = got[0].getBoundingBox(i + word.length / 2)
        x.performTouchInput { longClick(box.center) }; ui.waitForIdle(); log.append("    > (hold $word)\n")
    }

    private fun waitFor(t: String) { ui.waitUntil(30_000) { has(t) && !has("One moment…") } }
    private fun leaveWord() { ui.onNode(hasContentDescription("Back") and hasAnyAncestor(isDialog())).performClick(); ui.waitForIdle(); log.append("    > (leave the word)\n") }

    private fun recall(t: (String) -> String) {
        var i = 0
        val opens = listOf("Show meaning", "Show the answer", "Show the word").map(t)
        while (opens.any(::can) || has(t("Your own sentence")) && can(t("Not now"))) {
            // A word kept on an earlier day.
            if (opens.none(::can)) { look("own-sentence", true); val f = ui.onNode(hasSetTextAction()); f.performScrollTo(); f.performTextInput("ek din " + app.store.kept.values.first { has(it.word.ro) }.word.ro + " aaya"); tap(t("Keep my sentence")); continue }
            if (has(t("A word you kept"))) { Thread.sleep(1500); look("kept-word", true); tap(opens.first(::can)); look("kept-word-open", true); tap(t("Good")); i++; continue }
            assertTrue("recall never ends", i < 60)
            if (i < 3) look("recall-front", i == 0); tap(opens.first(::can)); Thread.sleep(if (i < 3) 400 else 0); if (i < 3) look("recall-back", i == 0)
            tap(t(if (i % 5 == 4) "Again" else "Good")); i++ }
        look("recall-end"); tap(t("Back to today"))
    }
    /** Reads as someone who knows the words by ear and gets one in six wrong. */
    private fun lesson(t: (String) -> String) {
        look("lesson-start", true); if (can(t("Start reading"))) tap(t("Start reading")); if (can(t("Skip writing"))) { look("lesson-write", true); tap(t("Skip writing")) }
        val lessons = Script.entries.flatMap { app.content.lessons.getValue(it) }
        val asks = listOf("Which sound is this?", "What does this say?", "Which one is this?", "Which one did you hear?").map(t)
        fun press(m: SemanticsMatcher) { val x = all(m and hasClickAction() and isEnabled()).onFirst(); runCatching { x.performScrollTo() }; x.performClick(); ui.waitForIdle() }
        fun texts(m: SemanticsMatcher) = all(m).fetchSemanticsNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty().map { x -> x.text } }
        fun said() = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).lastSpokenText
        var i = 0; val asked = mutableSetOf<String>()
        while (!can(t("Finish"))) { assertTrue("lesson never ends", i++ < 120)
            val shown = texts(hasClickAction().not()); val options = texts(hasClickAction() and isEnabled())
            fun ScriptWord.here() = ro in shown || hi in shown || ur in shown
            if (has(t("Spell the word"))) { if (asked.add("spell")) look("lesson-spell", true)
                val pieces = lessons.flatMap { l -> l.words.filter { it.here() }.map { Reading.pieces(it.written(l.script)).map(String::trim) } }.first { p -> options.map { it.removePrefix("◌") }.containsAll(p) }
                pieces.forEach { p -> press(SemanticsMatcher("tile") { x -> x.config.getOrNull(SemanticsProperties.Text)?.any { it.text.removePrefix("◌") == p } == true }) }
            } else {
                val kind = asks.first { it in shown }; if (asked.add(kind)) look("lesson-choice-${asked.size}", true)
                val right = lessons.flatMap { l -> l.letters.filter { shown(it) in shown }.flatMap { listOf(it.sound, it.other) } + l.words.filter { w -> w.here() || kind == asks[3] && (w.hi == said() || w.ur == said()) }.flatMap { listOf(it.ro, it.hi, it.ur) } }.filter { it in options }
                assertTrue("no right answer on offer: $shown $options", right.isNotEmpty())
                val wrong = options.first { o -> o !in right && lessons.any { l -> l.words.any { w -> o == w.ro || o == w.hi || o == w.ur } || l.letters.any { o == it.sound || o == it.other } } }
                press(hasTextExactly(if (i % 6 == 5) wrong else right[0])); if (i == 5) look("lesson-wrong", true) }
            tap(t("Next")) }
        look("lesson-end", true); tap(t("Finish"))
    }
    private fun recording(t: (String) -> String) {
        look("clip-listen", true); val id = app.packs.clips.find { c -> has(c.name?.let { if (!app.store.settings.urduOnly) it.en else if (app.store.settings.appInHi) it.hi else it.ur } ?: c.title) && has(t(c.sub)) }; log.append("    (words on the phone: ${id?.id})\n")
        if (can(t("Skip ahead"))) tap(t("Skip ahead")); val none = can(t("Build it up")); if (!none) { tap(t("Answer the questions")); assertFalse("an empty page of questions", can(t("Build it up"))); look("clip-questions", true) }
        val opts = app.packs.clips + app.content.clips
        var k = 0
        while (!none && !can(t("Build it up"))) { assertTrue("questions never end", k < 30); val c = all(hasClickAction() and isEnabled() and hasContentDescription(t("Back")).not() and hasText(t("Play again")).not() and hasText(t("Slower")).not()); val x = c[minOf(k, c.fetchSemanticsNodes().size - 1)]
            runCatching { x.performScrollTo() }; x.performClick(); ui.waitForIdle(); k++ }
        look("clip-answered"); tap(t("Build it up")); look("clip-piece", true)
        var i = 0
        while (can(t("I followed that"))) { assertTrue(i++ < 40); if (i == 2) { tap(t("Show me the words")); look("clip-words", true); tap(t("Next")) } else tap(t("I followed that")) }
        look("clip-read", true); tap(t("Just right")); 
    }
    private fun talk(t: (String) -> String) {
        var i = 0
        while (!can(t("Finish"))) { assertTrue(i++ < 20); look("talk-turn", i == 1); tap(t("I've said it. Show replies")); look("talk-replies", i == 1)
            var k = 0; while (!can(t("Continue")) && !can(t("End the conversation"))) { assertTrue(k < 9)
                val c = all(hasClickAction() and isEnabled() and hasContentDescription(t("Back")).not()); val texts = c.fetchSemanticsNodes()
                val replies = app.content.dialogues.flatMap { it.turns }.flatMap { it.replies }.map { it.line.forSpeaker(app.store.settings.feminine) }
                val hit = texts.indices.filter { j -> texts[j].config.getOrNull(SemanticsProperties.Text)?.any { x -> replies.any { r -> x.text == r.ur || x.text == r.hi || x.text == r.ro } } == true }
                val x = c[hit[k % hit.size]]; runCatching { x.performScrollTo() }; x.performClick(); ui.waitForIdle(); k++ }
            if (i == 1) look("talk-judged", true); tap(if (can(t("Continue"))) t("Continue") else t("End the conversation")) }
        look("talk-end", true); tap(t("Finish"))
    }
    private fun story(t: (String) -> String) {
        look("story-listen", true); if (can(t("Now read it"))) tap(t("Now read it")); look("story-read", true); tap(t("Check my understanding")); look("story-questions")
        var k = 0; while (!can(t("Finish"))) { assertTrue(k < 30); val c = all(hasClickAction() and isEnabled() and hasContentDescription(t("Back")).not()); c[minOf(k, c.fetchSemanticsNodes().size - 1)].let { runCatching { it.performScrollTo() }; it.performClick() }; ui.waitForIdle(); k++ }
        tap(t("Finish"))
    }
    /** Looks through a picture book, guesses at the pictures, and looks at the words. */
    private fun book(t: (String) -> String) {
        val b = app.content.books.first { b -> b.leaves.any { ui.activity.env.clips.on(b.clip, it.start) } }; look("book-first", true); while (can(t("Next page"))) tap(t("Next page")); look("book-last"); tap(t("Now find the pictures"))
        var i = 0
        while (has(t("Which picture is this about?"))) { assertTrue(i++ < 9); look("book-which", i == 1); val pics = all(hasContentDescription(t("Picture %d").substringBefore("%d"), substring = true) and hasClickAction() and isEnabled())
            assertTrue(pics.fetchSemanticsNodes().size in 3..4); pics[i % 3].let { runCatching { it.performScrollTo() }; it.performClick() }; ui.waitForIdle(); look("book-picked", i == 1); tap(if (can(t("Now see the words"))) t("Now see the words") else t("Next")) }
        look("book-text", true); tap(t("Finish")); assertTrue("book:${b.id}" in app.store.finished)
    }
    private fun topic(t: (String) -> String) {
        look("topic", true); shadowOf(app).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        repeat(3) { r -> tap(t("Start round %d").replace("%d", "${r + 1}")); tap(t("I've finished")); if (can(t("Tell it again"))) { look("topic-mend", true); tap(t("Tell it again")) }; if (r == 0) look("topic-2") }; look("topic-end", true); tap(t("Finish"))
    }

    private fun aDay(t: (String) -> String, extra: () -> Unit = {}) {
        log.append("\n======== day ${day - 20399}\n"); look("today", true)
        val start = if (can(t("Start today's practice"))) t("Start today's practice") else t("Carry on: %d left").substringBefore("%d")
        tap(start)
        var i = 0
        while (true) { assertTrue("the day never ends", i++ < 16)
            // These have walks of their own, in RoundTest, TellTest and LifeTest.
            while (can(t("Something else instead")) && app.store.offer!!.items.first { !Guide.done(app.content, app.store, it) }.kind in setOf(Act.VOICES, Act.RETELL, Act.LIFE, Act.ASK)) tap(t("Something else instead"))
            if (can(t("Continue")) || can(t("Begin"))) { look("day-between", i == 2); if (can(t("Finish"))) break; tap(if (can(t("Continue"))) t("Continue") else t("Begin")) }
            if (has(t("That's today's practice.")) && can(t("Finish"))) break
            when {
                has(t("Your turn")) -> talk(t)
                can(t("Show meaning")) || can(t("Show the answer")) -> recall(t)
                can(t("Start reading")) || has(t("Mixed practice")) -> lesson(t)
                can(t("Skip ahead")) -> { recording(t); extra(); tap(t("Finish")); if (can(t("Skip this"))) { look("sounded"); tap(t("Skip this")) } }
                can(t("Now read it")) || can(t("Check my understanding")) -> story(t)
                can(t("Next page")) -> book(t)
                can(t("Start round %d").substringBefore("%d")) -> topic(t)
                else -> { look("lost", true); fail("Nothing to do here") }
            } }
        look("day-end", true); tap(t("Finish")); look("today-after", true)
        val s = app.store; assertTrue(has(t("That's today's practice.")))
        log.append("\n  record: ${s.finished.filterValues { it == day }.keys}, ${s.log().reviews} cards, ${s.log().seconds}s\n"); day++
        // The next morning: the app is opened afresh.
        ui.activityRule.scenario.recreate(); voice(); spoken = 0
    }

    @Test fun gettingByLeaningHindi() { who = "hindi"
        look("welcome", true); tap("Mostly Hindi"); tap("Next"); look("reads", true); tap("Next"); look("phase"); tap("Phase 3: Shared stories"); tap("Next"); look("interests"); tap("Food"); tap("Work and study"); look("interests-2", true); tap("Next"); look("last"); tap("No, don't share"); tap("Start")
        aDay({ it }) {
            val seg = (app.packs.clips + app.content.clips).flatMap { it.segments }.first { x -> all(hasText(x.line.ro)).fetchSemanticsNodes().isNotEmpty() }
            val word = seg.line.ro.split(" ").map { it.trim(',', '.', '?') }.first { it.length > 4 }; hold(word); waitFor("What it means"); look("word", true)
            if (can("Play")) { tap("Play"); look("word-playing", true); assertEquals("only one player plays", 1, all(button("Stop") and hasAnyAncestor(isDialog())).fetchSemanticsNodes().size); tap("Stop") }
            if (can("Other examples")) { tap("Other examples"); look("word-more") }
            tap("Show the English"); look("word-english", true)
            ui.onNode(button("Keep this word") and hasAnyAncestor(isDialog())).performClick(); ui.waitForIdle(); look("word-kept", true)
            leaveWord(); assertTrue("back at the recording", has("How was it?"))
        }
        // Between days a word comes to mind: looked up by its sound, read, heard, and found again in the list.
        tap("Library"); look("library", true); tap("Search words, voices and stories"); ui.onNode(hasSetTextAction()).performTextInput("mausam"); waitFor("Noun"); look("search", true)
        // On the word's own page: the search behind it may list a recording about the weather.
        fun meant() = all(hasText("weather", substring = true) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        all(hasText("mausam") and hasClickAction() and !hasSetTextAction()).onFirst().performClick(); waitFor("Real people saying it"); look("search-word", true); assertFalse(meant()); tap("Show the English"); assertTrue(meant()); tap("Play"); tap("Stop"); leaveWord()
        ui.onNode(hasSetTextAction()).performTextClearance(); waitFor("Looked up lately"); look("search-lately", true); back(); tap("Today")
        repeat(3) { aDay({ it }) }; assertTrue("met it again", app.store.memory.keys.any { it.endsWith(":W") })
    }
    @Test fun justStartingNoReading() { who = "beginner"
        look("welcome", true); tap("Next"); tap("Not now"); tap("Next"); tap("Phase 1: Here and now"); tap("Next"); tap("Next"); tap("No, don't share"); tap("Start"); repeat(3) { aDay({ it }) } }
    @Test fun comfortableNoEnglish() { who = "urdu"
        tap("Mostly Urdu"); tap("Next"); tap("Next"); tap("Phase 4: Deep life sharing"); tap("Next"); tap("History and language"); tap("Next")
        ui.onAllNodes(isToggleable())[0].performScrollTo().performClick(); ui.waitForIdle()
        val t = { k: String -> app.words.find(k, app.store.settings.appInHi, app.store.settings.hindiFirst) ?: k }
        tap(t("No, don't share")); tap(t("Start")); repeat(2) { aDay(t) } }
    @Test fun gettingByInAyodhya() { who = "ayodhya"
        tap("Next"); tap("Next"); tap("Phase 3: Shared stories"); tap("Next"); tap("Ayodhya"); look("place", true); assertFalse("already on the phone", has("not on your phone yet")); tap("Family"); tap("Next"); tap("No, don't share"); tap("Start")
        var there = 0; repeat(4) { val p = Course.plan(app.content, app.packs.heard(app.store.settings), app.store); if (p.clip.sub == "Ayodhya") there++; log.append("  picked ${p.clip.name?.en ?: p.clip.title}, ${p.clip.sub}: ${p.why.why}\n"); aDay({ it }) }
        assertTrue("$there of four days", there in 1..3)
        tap("Library"); look("voices", true); tap("Real voices"); tap("What's cooking"); look("theme", true)
        ui.onNode(hasSetTextAction()).performTextInput("chai"); ui.waitUntil(20000) { has("Tea") || has("tea") }; look("search", true)
        // Those with tea in the title come first, then those where someone says it, with the line.
        all(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).onFirst().performScrollToNode(hasText("“", substring = true)); look("search-lines", true) }
    /** A small phone in the dark, with the text made large. */
    @Test @Config(qualifiers = "w360dp-h640dp-night-xhdpi", fontScale = 1.5f) fun smallDarkLarge() { who = "small"
        look("welcome", true); tap("Next"); tap("Next"); look("phase", true); tap("Phase 3: Shared stories"); tap("Next"); tap("Food"); look("interests", true); tap("Next"); look("last", true); tap("No, don't share"); tap("Start")
        aDay({ it }) { val seg = (app.packs.clips + app.content.clips).flatMap { it.segments }.first { x -> all(hasText(x.line.ro)).fetchSemanticsNodes().isNotEmpty() }
            hold(seg.line.ro.split(" ").map { it.trim(',', '.', '?') }.first { it.length > 4 }); Thread.sleep(800); look("word", true); leaveWord() }
    }
}
