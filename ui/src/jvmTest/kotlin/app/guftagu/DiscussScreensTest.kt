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

/** Playing somebody's recording to them while a second one keeps the talk about it. */
class DiscussScreensTest {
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
        override var available = true; override var recording by mutableStateOf(false); override var elapsedSeconds by mutableFloatStateOf(0f)
        override fun start(onError: (String) -> Unit): Boolean { elapsedSeconds = 0f; recording = true; return true }
        override fun stop(onDone: (Result<AudioImport>) -> Unit) { recording = false; onDone(Result.success(AudioImport("/tmp/talk.m4a", "m4a", "talk.m4a", 1L, elapsedSeconds))) }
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
    private var asked by mutableStateOf<String?>(null)

    private fun mount() {
        ui.setContent { Box(Modifier.requiredSize(400.dp, 760.dp)) { Practice(language.words, fonts, asked, { asked = null }, null) { back ->
            Env(language.content, store, Mute, Deaf, NoTape, player, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back, lib, storyRecorder = recorder) } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { val n = ui.onNode(hasText(text) and hasClickAction()); runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    private fun at(seconds: Float) { recorder.elapsedSeconds = seconds; ui.waitForIdle() }
    private fun story(id: String, title: String, seconds: Float) = PrivateStory(id, title, "Naani", StorySource.IMPORT, "/tmp/$id.m4a", "m4a", seconds, segments = listOf(StoryDraftSegment(0f, seconds, "", "", "")))
    private val talks get() = lib.all.filter { it.discussion != null }

    @Test fun theTalkIsRecordedWhileTheStoryPlays() {
        lib.saveStory(story("private_1", "Nani's life", 300f)); store.live(LifeTalk(1, 100, "life", LifeStep.CLEAR, "private_1", unclear = listOf(Moment(1, 50f)))); mount(); go("lifetalk:1")
        tap("Talk about it, and record the talk"); assertTrue(shows("May I record this")); assertTrue(shows("not through headphones")); tap("Record our talk"); assertTrue(recorder.recording)
        tap("Play"); assertTrue(player.playing); assertTrue(recorder.recording, "both at once"); player.position = 40f; tap("Ask more about this"); assertEquals(40f, store.lives.getValue(1).more.single().at)
        tap("Clear now"); assertEquals(0, store.lives.getValue(1).leftUnclear); assertTrue(shows("What did you say here?")); assertTrue(ui.onAllNodesWithText("Listen").fetchSemanticsNodes().isEmpty(), "the phone's voice stays out of it")
        at(100f); tap("They've begun a story"); assertFalse(player.playing, "the recording makes way"); assertTrue(shows("You're there to listen")); ui.onNodeWithText("Play").assertDoesNotExist()
        at(180f); tap("The story is over"); ui.onNodeWithText("Play").assertExists(); at(400f); tap("They've begun a story"); at(460f); tap("Stop recording")
        val t = talks.single(); assertEquals("private_1", t.discussion!!.of); assertEquals("Talk: Nani's life", t.title); assertEquals("Naani", t.speaker); assertEquals(460f, t.seconds)
        assertEquals(listOf(Inner(95f, 180f), Inner(395f, 460f)), t.discussion!!.stories, "one still being told ends with the talk")
        // Straight on to what was kept, where each is heard by itself.
        assertTrue(shows("Stories inside")); assertTrue(shows("This talk is about it")); tap("The story at 1:35 · 1:25"); assertEquals(Triple(t.id, 95f, 180f), Triple(player.what.first, player.what.second, player.to))
        assertFalse(store.export().contains("Nani"), "nothing about it is in a backup")
    }

    @Test fun storiesMarkedAfterwards() {
        lib.saveStory(story("private_1", "Nani's life", 300f)); lib.saveStory(story("private_2", "Talk: Nani's life", 600f).copy(discussion = Discussion("private_1"))); mount(); go("clip:private_1"); ui.onNode(hasText("Talk: Nani's life") and hasClickAction()).performScrollTo().performClick(); ui.waitForIdle()
        assertTrue(shows("None marked yet.")); tap("Play"); player.position = 65f; tap("A story begins here"); assertTrue(shows("It begins at 1:00")); assertTrue(player.playing, "marking doesn't stop it"); player.position = 200f; tap("The story ends here")
        ui.onNode(hasText("What is it about?") and hasSetTextAction()).performScrollTo().performTextInput("the well"); ui.waitForIdle(); assertEquals(listOf(Inner(60f, 200f, "the well")), lib.story("private_2")!!.discussion!!.stories)
        tap("Begin a little earlier"); tap("End a little later"); assertEquals(Inner(55f, 205f, "the well"), lib.story("private_2")!!.discussion!!.stories.single()); assertTrue(shows("the well · 2:30"))
        tap("Play"); player.finish(); ui.waitForIdle(); assertTrue("clip:private_2" in store.finished, "heard to the end, it is on the shelf")
        tap("Talk about it, and record the talk"); assertTrue(shows("the well · 2:30"), "the stories in a talk can be talked about too"); go("discussed:private_2"); tap("Remove the mark"); assertTrue(lib.story("private_2")!!.discussion!!.stories.isEmpty())
        go(RECORDINGS); assertTrue(shows("A talk about a recording")); go("lifetalk:9"); store.live(LifeTalk(2, 100, "day")); go("lifetalk:2"); assertTrue(shows("Nani's life")); assertFalse(shows("Talk: Nani's life"), "a talk isn't somebody's answer")
    }

    @Test fun itIsKeptWhenThePageIsLeftOrItIsFull() {
        lib.saveStory(story("private_1", "Nani's life", 300f)); mount(); go("discuss:private_1"); tap("Record our talk"); at(90f); go("day"); assertFalse(recorder.recording); assertEquals(90f, talks.single().seconds)
        go("discuss:private_1"); assertTrue(shows("Your talks about it")); tap("Record our talk"); at(Discussions.MOST); ui.waitForIdle(); assertFalse(recorder.recording); assertEquals(2, talks.size); assertTrue(shows("half an hour")); assertTrue(shows("Your talks about it"))
        ui.onNodeWithText("Record our talk").assertIsEnabled()
    }

    @Test fun deletingARecordingAndWhatHasPiecesOfIt() {
        lib.saveStory(story("private_1", "One", 60f)); lib.saveStory(story("private_2", "Two", 60f).copy(discussion = Discussion("private_1"))); lib.saveStory(story("private_3", "Three", 60f).copy(discussion = Discussion("private_2"))); lib.saveStory(story("private_4", "Four", 60f)); mount()
        go("clip:private_1"); tap("Delete recording"); assertTrue(shows("Pieces of it can still be heard")); tap("Delete the talks too"); assertEquals(listOf("private_4"), lib.all.map { it.id })
        go("clip:private_4"); tap("Delete recording"); ui.onNodeWithText("Delete the talks too").assertDoesNotExist(); ui.onAllNodes(hasText("Delete recording") and hasClickAction()).onLast().performClick(); ui.waitForIdle(); assertTrue(lib.all.isEmpty())
    }

    @Test fun withoutARecorder() {
        recorder.available = false; lib.saveStory(story("private_1", "One", 60f)); mount(); go("clip:private_1"); ui.onNodeWithText("Talk about it, and record the talk").assertDoesNotExist(); go("discuss:private_gone"); go("discussed:private_1")
    }

    @Test fun nothingInEnglish() {
        lib.saveStory(story("private_1", "کہانی", 60f)); val latin = Regex("[A-Za-z]"); store.live(LifeTalk(1, 100, "life", LifeStep.CLEAR, "private_1", unclear = listOf(Moment(1, 5f))))
        store.update { it.copy(urduOnly = true, showHi = true, readsHi = true, showUr = false, showRo = false) }; mount()
        fun english(at: String) = assertEquals(emptyList(), ui.onAllNodes(SemanticsMatcher("any") { true }, useUnmergedTree = true).fetchSemanticsNodes().flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }.filter { latin.containsMatchIn(it) || '{' in it }, at)
        go("lifetalk:1"); english("a story being cleared up"); go("discuss:private_1"); english("before"); tap("हमारी बातचीत रिकॉर्ड कीजिए"); english("talking"); at(20f); tap("वे कोई कहानी सुनाने लगे हैं"); english("a story in it"); at(50f); tap("रिकॉर्डिंग रोकें"); english("what was kept")
        assertEquals(1, talks.single().discussion!!.stories.size); lib.saveStory(story("private_3", "और बात", 60f).copy(discussion = Discussion(talks.single().id))); tap("रिकॉर्डिंग हटाएँ"); assertTrue(shows("वह बातचीत भी हटाएँ")); english("deleting it")
    }
}
