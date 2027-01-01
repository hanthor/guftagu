package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.*
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** What a learner sees somewhere: noting it, describing it to somebody, and hearing what it meant from one person after another. */
class NoticingScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 100L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 4, phase = 4, teacher = false, urduOnly = false) } }
    private var asked by mutableStateOf<String?>(null)
    private val lib = object : PrivateLibrary by NoPrivateLibrary {
        val all = mutableStateListOf<PrivateStory>()
        override val clips get() = all.map { it.toClip() }
        override val stories: List<PrivateStory> get() = all
        override fun story(id: String) = all.find { it.id == id }
        override fun saveStory(story: PrivateStory): PrivateStory { all.removeAll { it.id == story.id }; all += story; return story }
    }
    private val tape = object : StoryAudioRecorder {
        override val available = true
        override var recording by mutableStateOf(false)
        override var elapsedSeconds by mutableFloatStateOf(0f)
        override fun start(onError: (String) -> Unit): Boolean { recording = true; return true }
        override fun stop(onDone: (Result<AudioImport>) -> Unit) { recording = false; onDone(Result.success(AudioImport("/tmp/tea.m4a", "m4a", "tea.m4a", 4096L, 30f))) }
        override fun cancel() { recording = false }
    }
    /** The learner's own voice, by name. The phone ends each recording by itself, for a test's clock would run on to its last second. */
    private val voice = object : Recording by NoTape {
        val files = mutableSetOf<String>()
        override fun has(name: String) = name in files
        override fun record(name: String) = files.add(name)
        override fun stopRecording() = true
        override fun keep(from: String, to: String, copy: Boolean) = files.remove(from) && files.add(to)
        override fun delete(name: String) { files -= name }
    }
    private val sights = Sights(); private val people = People()
    private val photo = Shared.name("aaaaaa")
    private val fake = FakePhone().apply { picked = listOf(photo) }
    private val drawn = app.resolve("assets/languages/ur/busy").listFiles()!!.first { it.extension in setOf("webp", "jpg", "png") }

    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        val phone = object : Phone by fake { override fun image(path: String) = (if (path == photo) drawn else app.resolve("assets/languages/ur/$path")).takeIf { it.isFile }?.let { org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap() } }
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(400.dp, 900.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { Env(language.content, store, Mute, Deaf, voice, NoClips, NoDownloads, packs, NoPost, phone, language.dictionary, { f -> f() }, it, privateLibrary = lib, storyRecorder = tape, people = people, sights = sights) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes((hasText(text) or hasContentDescription(text)) and hasClickAction() and isEnabled()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun write(tag: String, text: String) { ui.onNodeWithTag(tag).performTextInput(text); ui.waitForIdle() }
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs(); javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(300, it.width), minOf(675, it.height)) }, "png", File(dir, "noticing-$name.png")) }
    private val sight get() = sights.all.single()
    private fun noted() = sights.begin("A tea stall", today)!!.id.also { sights.note(it, NoteSort.SEEN, "A man poured tea from high up"); sights.note(it, NoteSort.WONDER, "To cool it?") }

    @Test fun fourWaysToNoteAndGuessesKeptApart() {
        mount(); go(Noticing.PAGE); shot("start"); tap("A tea stall"); assertEquals("A tea stall", sight.place); ui.onNodeWithText("Tell someone what you saw").assertDoesNotExist()
        write("seen", "A man poured tea from high up"); ui.onAllNodesWithContentDescription("Add").onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle()
        tap("Say it"); assertEquals(setOf("noticing/1-2"), voice.files); assertEquals(voice.files, sights.sounds())
        tap("Draw it"); ui.onNodeWithText("Keep it").assertIsNotEnabled(); ui.onNodeWithText("Undo").performScrollTo(); shot("drawing")
        ui.onRoot().performTouchInput { down(Offset(100f, 300f)); repeat(5) { moveBy(Offset(15f, 10f)) }; up() }; ui.waitForIdle(); tap("Keep it"); assertEquals(1, SketchData.decode(sight.of(NoteSort.DRAWING).single().what)!!.strokes.size)
        tap("Add photos"); assertEquals(photo, sight.of(NoteSort.PHOTO).single().what)
        write("wonder", "To cool it?"); ui.onAllNodesWithContentDescription("Add").onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); assertEquals(5, sight.notes.size); shot("notes")
        ui.onAllNodesWithContentDescription("Remove")[1].performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); assertTrue(voice.files.isEmpty(), "its sound goes too")
        tap("Delete these notes"); tap("Delete"); assertTrue(sights.all.isEmpty()); assertEquals(listOf(photo), fake.droppedPhotos)
    }

    @Test fun describedFirstAndThenExplainedByOneAfterAnother() {
        people.keep(Met(0, 1, "Nida")); val id = noted(); mount(); go("${Noticing.PAGE}:$id"); tap("Tell someone what you saw")
        assertTrue(shows("explain nothing")); assertTrue(shows("A man poured tea")); assertFalse(shows("To cool it?"), "a guess waits"); ui.onNodeWithText("I've described it").assertIsNotEnabled(); shot("describe")
        tap("Nida"); tap("I've described it"); assertTrue(shows("What was going on there?")); assertTrue(shows("To cool it?")); shot("explain")
        tap("Start recording"); assertFalse(shows("They'd rather not be recorded")); tap("Stop recording"); tap("Keep this recording")
        val story = lib.all.single(); assertEquals("Nida", story.speaker); assertEquals(Explained(100, "Nida", story.id), sight.asked.single()); assertTrue(shows("What people told you")); assertTrue(shows("Ask a second person too")); shot("explained")
        go(PassOn.PAGE); assertFalse(shows("May you pass this on?"), "it isn't a story to tell on")

        go("progress"); tap("Today"); assertFalse(shows("A tea stall")); today = 102; go("progress"); tap("Today"); assertTrue(shows("Ask a second person too")); shot("today"); tap("Not now"); assertFalse(shows("A tea stall"))
        go("${Noticing.ASK}:$id"); assertTrue(shows("or they may just agree")); write("who", "Ravi"); tap("I've described it"); tap("They'd rather not be recorded")
        assertEquals("", sight.asked.last().story); go("${Noticing.PAGE}:$id"); assertTrue(shows("Where do they agree, and where not?")); write("between", "Both said it cools"); assertEquals("Both said it cools", sight.between); shot("compared")
        assertFalse("Nida" in store.export() || "tea" in store.export().replace("teacher", ""), "in no backup")
    }

    @Test fun aRecordingDeletedElsewhereIsMissed() { val id = noted(); sights.explained(id, "Nida", "private_9", 100); mount(); go("${Noticing.PAGE}:$id"); assertTrue(shows("This recording isn't on the phone any more.")); assertTrue(shows("Nida")) }
}
