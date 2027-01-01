package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.dp
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** A story from somebody's life, from the first question to telling it back. */
class LifeTalkScreensTest {
    @get:Rule val ui = createComposeRule()
    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, level = 4) } }

    private val lib = object : PrivateLibrary by NoPrivateLibrary {
        val all = mutableStateListOf<PrivateStory>()
        override val stories get() = all; override val clips get() = all.map { it.toClip() }
        override fun saveStory(story: PrivateStory) = story.also { all.removeAll { o -> o.id == it.id }; all += it }
        override fun story(id: String) = all.find { it.id == id }
        override fun delete(id: String) { all.removeAll { it.id == id } }
    }
    private val recorder = object : StoryAudioRecorder {
        override var available = true; override var recording by mutableStateOf(false); override val elapsedSeconds = 60f
        override fun start(onError: (String) -> Unit): Boolean { recording = true; return true }
        override fun stop(onDone: (Result<AudioImport>) -> Unit) { recording = false; onDone(Result.success(AudioImport("/tmp/story.m4a", "m4a", "story.m4a", 1L, 60f))) }
        override fun cancel() { recording = false }
    }
    /** A player whose place the test sets. */
    private val player = object : Playing {
        override var playing by mutableStateOf(false); override var position by mutableFloatStateOf(0f); override val failed = false
        var what by mutableStateOf("" to 0f); var to = 0f; var end = {}
        override fun on(clip: Clip) = what.first == clip.id
        override fun on(clip: Clip, from: Float) = what == clip.id to from
        override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) { what = clip.id to from; position = from; this.to = to; end = onEnd; playing = true }
        override fun stop() { playing = false }
        fun finish() { playing = false; position = to; end() }
    }
    private val shared = mutableListOf<String>()
    private var asked by mutableStateOf<String?>(null)

    private fun mount(pairs: Boolean = true) {
        val phone = object : Phone by FakePhone() { override val canPair = pairs; override val canImportAudio = pairs; override fun share(text: String) = shared.add(text) }
        ui.setContent { Box(Modifier.requiredSize(400.dp, 760.dp)) { Practice(language.words, fonts, asked, { asked = null }, null) { back ->
            Env(language.content, store, Mute, Deaf, NoTape, player, NoDownloads, packs, NoPost, phone, language.dictionary, { it() }, back, lib, storyRecorder = recorder) } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { val n = ui.onNode(hasText(text) and hasClickAction()); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    private fun write(label: String, text: String) { ui.onNode(hasText(label) and hasSetTextAction()).performScrollTo().performTextInput(text); ui.waitForIdle() }
    private fun step(title: String) = assertTrue(shows(title), "not at: $title")
    private val talk get() = store.lives.getValue(1)

    @Test fun fromTheQuestionToTellingItBack() {
        mount(); go("asking"); tap("Tell me the story of your life. Start wherever you like."); tap("Go step by step")
        step("Ask, listen and record"); assertTrue(shows("You're there to listen")); Asking.HEARING.forEach { assertTrue(shows(it.forSpeaker(false).hi) || shows(it.forSpeaker(false).ur), it.en) }
        ui.onNodeWithText("Next step").assertIsNotEnabled()
        write("Who is telling it? This stays on the phone.", "Naani"); tap("Start recording")
        assertTrue(shows("You're there to listen"), "the reminder stays while they talk"); ui.onNodeWithText("Next step").assertDoesNotExist(); tap("Stop recording")
        assertEquals("Naani", lib.all.single().speaker); assertFalse("Naani" in store.export(), "a name never leaves the phone in a backup"); tap("Next step")

        step("Listen to it on your own"); ui.onNodeWithText("Next step").assertIsNotEnabled(); ui.onNodeWithText("Not clear here").assertIsNotEnabled()
        tap("Play"); player.position = 20f; tap("Not clear here"); assertEquals(20f, talk.unclear.single().at); assertTrue(player.playing, "marking doesn't stop the story")
        tap("Back a little"); assertEquals(15f, player.position); tap("Stop"); tap("Play"); assertEquals(15f, player.position, "it goes on from where it stopped")
        player.finish(); ui.waitForIdle(); tap("Next step")

        step("Clear it up together"); assertTrue(shows("Still to clear up: 1")); assertTrue(shows("What did you say here?")); tap("0:20"); assertEquals(14f to 23f, player.position to player.to)
        tap("Clear now"); assertTrue(shows("Everything you marked is clear now.")); ui.onNodeWithText("Keep the new words").assertExists(); tap("Next step")

        step("Find what to ask more about"); player.position = 40f; tap("Ask more about this"); write("Something they mentioned", "gaaon ka mela"); tap("Add it"); assertEquals(2, talk.more.size)
        // Left here, it carries on here.
        go("asking"); ui.onNode(hasText("Step 4 of 7", substring = true) and hasClickAction()).performClick(); ui.waitForIdle(); step("Find what to ask more about"); assertTrue(shows("gaaon ka mela"))
    }

    @Test fun carryingOnToTheEnd() {
        lib.saveStory(story("private_1", "First", 60f)); store.live(LifeTalk(1, 99, "life", LifeStep.FIND, "private_1", more = listOf(Moment(1, 40f), Moment(2, note = "gaaon ka mela"))))
        mount(); go("asking"); ui.onNodeWithText("Carry on with a story").assertExists(); ui.onNode(hasText("Step 4 of 7", substring = true) and hasClickAction()).performClick(); ui.waitForIdle()
        tap("Next step"); step("Record more about one thing"); assertTrue(shows("Tell me more about it.")); ui.onAllNodes(hasText("Ask about this") and hasClickAction()).onLast().performScrollTo().performClick(); ui.waitForIdle(); assertEquals(2, talk.pick)
        ui.onNodeWithText("Next step").assertIsNotEnabled(); tap("Start recording"); tap("Stop recording"); assertEquals("gaaon ka mela", lib.all.last().title); assertEquals(lib.all.last().id, talk.picked!!.story); tap("Next step")
        step("Listen to it all again"); assertTrue(shows("First")); assertTrue(shows("gaaon ka mela")); tap("Next step"); assertTrue("clip:private_1" in store.finished)
        step("Tell them what you understood"); assertTrue(shows("Did I get it right?")); ui.onNodeWithText("Finish").assertIsNotEnabled(); write("A few words are enough", "She grew up by a river."); tap("Finish")
        assertTrue(shows("Finished")); assertEquals("She grew up by a river.", store.talks.values.single().fresh); assertTrue(store.asked(100))
        tap("Ask about something else"); step("Find what to ask more about")
    }

    @Test fun fromAnotherPhone() {
        store.live(LifeTalk(1, 100, "day")); mount(); go("lifetalk:1"); tap("They're far away"); ui.onNodeWithText("Start recording").assertDoesNotExist()
        tap("Send them the question"); assertTrue(Asking.OPENERS.first { it.first == "day" }.second.let { it.hi in shared.single() || it.ur in shared.single() }); ui.onNodeWithText("Pair the two phones").assertExists(); ui.onNodeWithText("Import a recording").assertExists()
        assertTrue(shows("When their recording is on this phone")); lib.saveStory(story("private_9", "Mera din", 90f).copy(source = StorySource.NURTURER)); lib.saveStory(story("private_w", "Naya lafz", 5f).copy(newWord = NewWord("set", 1, WordMark("page")))); lib.saveStory(story("private_r", "Dobara", 30f).copy(retold = Retold("set", "page", Way.FLOW))); ui.waitForIdle(); assertFalse(shows("Naya lafz"), "a single word isn't a story"); assertFalse(shows("Dobara"), "nor is a picture story told again")
        tap("Mera din"); assertEquals("private_9", talk.story); tap("Next step"); tap("Skip ahead"); tap("Next step"); assertTrue(shows("Call them, play them each place you marked"))
    }

    @Test fun withoutARecorder() {
        recorder.available = false; store.live(LifeTalk(1, 100, "life")); mount(pairs = false); go("lifetalk:1"); ui.onNodeWithText("Start recording").assertDoesNotExist(); ui.onNodeWithText("Import a recording").assertDoesNotExist()
        tap("I have it outside the app, or they'd rather not be recorded"); tap("Next step"); write("Something that wasn't clear", "ek lafz"); tap("Add it"); assertEquals("ek lafz", talk.unclear.single().note); tap("Next step"); tap("Clear now"); assertEquals(0, talk.leftUnclear)
        tap("Next step"); tap("Next step"); step("Listen to it all again"); tap("Next step"); step("Tell them what you understood")
    }

    @Test fun aRecordingDeletedMeanwhile() {
        store.live(LifeTalk(1, 100, "life", LifeStep.CLEAR, "private_gone")); mount(); go("lifetalk:1"); step("Ask, listen and record")
        tap("Remove these steps"); tap("Remove"); assertTrue(store.lives.isEmpty())
    }

    @Test fun oneStoryOpensMore() {
        lib.saveStory(story("private_1", "First", 60f)); store.live(LifeTalk(1, 100, "life", LifeStep.LISTEN, "private_1")); mount(); go("lifetalk:1")
        ui.onNode(hasText("Ask more about this") and hasClickAction()).assertIsNotEnabled(); tap("Play"); player.position = 30f; tap("Ask more about this"); assertTrue(player.playing, "marking doesn't stop the story"); assertEquals(30f, talk.more.single().at); assertTrue(talk.unclear.isEmpty()); assertTrue(shows("On your list from this recording: 1"))
        go("asking"); tap("What to ask more about"); assertTrue(shows("Ask only about what they brought up")); assertTrue(shows("From: Tell me the story of your life.")); ui.onAllNodesWithContentDescription("Recorded: Not yet").assertCountEquals(1)
        tap("Something they said at 0:30"); assertTrue(shows("Only what they brought up themselves.")); write("What is it about?", "the mela"); tap("Start recording"); tap("Stop recording")
        val answer = lib.all.last(); assertEquals("the mela", answer.title); assertEquals(answer.id, talk.more.single().story); ui.onNodeWithContentDescription("Recorded: Done").assertExists()
        tap("Play"); player.position = 10f; tap("Not clear here"); tap("Ask more about this"); assertEquals(answer.id, talk.unclear.single().from); assertEquals(answer.id, talk.more.single { it.at == 10f }.from)
        ui.onNodeWithText("It's all clear now").assertIsNotEnabled(); tap("Clear now"); tap("It's all clear now"); ui.onNodeWithContentDescription("Cleared up: Done").assertExists()
        ui.onNodeWithText("Keep the new words").assertExists(); tap("That's all of them"); tap("Step before"); ui.onNodeWithContentDescription("New words: Not yet").assertExists(); tap("That's all of them"); tap("I've looked all through it"); assertTrue(shows("What this one opened")); tap("I've heard it again")
        AskStep.entries.forEach { ui.onNodeWithContentDescription("${it.title}: Done").assertExists() }
        tap("Something they said at 0:10"); assertTrue(shows("From: the mela")); tap("0:10"); assertEquals(answer.id, player.what.first, "it plays the recording it was said in")
        tap("Take it off the list"); tap("Remove"); assertEquals(1, talk.more.size)
        go("clip:${answer.id}"); assertTrue(shows("This came from another story")); assertTrue(shows("Tell me the story of your life."))
    }

    @Test fun fromAnyPersonalRecording() {
        lib.saveStory(story("private_9", "Nani's well", 60f)); mount(); go(AskMore.PAGE); assertTrue(shows("Nothing here yet.")); go("clip:private_9"); assertFalse(shows("This came from another story"))
        tap("Play"); player.position = 12f; tap("Ask more about this"); assertEquals("private_9", talk.story); assertEquals(12f, talk.more.single().at); go(AskMore.PAGE); assertTrue(shows("From: Nani's well")); go("asking"); assertTrue(shows("Nani's well"))
    }

    @Test fun nothingInEnglish() {
        lib.saveStory(story("private_1", "کہانی", 60f)); val latin = Regex("[A-Za-z]")
        store.update { it.copy(urduOnly = true, showHi = true, readsHi = true, showUr = false, showRo = false) }; mount()
        for (far in listOf(false, true)) for (st in LifeStep.entries) {
            store.live(LifeTalk(1, 100, "life", st, if (st == LifeStep.RECORD) "" else "private_1", far, listOf(Moment(1, 5f)), listOf(Moment(1, 9f), Moment(2, 20f)), 1)); go("day"); go("lifetalk:1")
            val said = ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
            assertEquals(emptyList(), said.filter { latin.containsMatchIn(it) || '{' in it }, "$st, far $far")
        }
        go("asking"); assertFalse(shows("Step"))
        fun english(at: String) = assertEquals(emptyList(), ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }.filter { latin.containsMatchIn(it) || '{' in it }, at)
        go(AskMore.PAGE); english("the list")
        for (n in 0..AskStep.AFTER.size) { store.live(LifeTalk(1, 100, "life", LifeStep.DONE, "private_1", more = listOf(Moment(1, 9f, story = if (n == 0) "" else "private_2", did = AskStep.AFTER.take(maxOf(0, n - 1)).toSet()), Moment(2, 9f, from = "private_2")), unclear = listOf(Moment(1, 5f, from = "private_2"))))
            if (n == 1) lib.saveStory(story("private_2", "میلا", 60f)); go("day"); go("${AskMore.ONE}:1:1"); english("a line, step $n") }
        store.live(talk.changeMore(talk.more[0].copy(did = AskStep.AFTER.toSet()))); go("day"); go("${AskMore.ONE}:1:1"); english("a finished line")
    }

    private fun story(id: String, title: String, seconds: Float) = PrivateStory(id, title, "Naani", StorySource.IMPORT, "/tmp/$id.m4a", "m4a", seconds, segments = listOf(StoryDraftSegment(0f, seconds, "", "", "")))
}
