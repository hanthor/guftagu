package app.guftagu

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** A story from the guide's life: drawn and recorded, heard with its drawing, and told back. */
class GuideStoriesScreensTest {
    @get:Rule val ui = createComposeRule()

    private val assets = File(System.getProperty("app")!!).resolve("assets/languages/ur")
    private val content = Content { assets.resolve(it).readText() }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, teacher = false) } }
    private val lib = object : PrivateLibrary by NoPrivateLibrary {
        val all = mutableStateListOf<PrivateStory>()
        override val clips get() = all.map { it.toClip() }
        override val stories: List<PrivateStory> get() = all
        override fun story(id: String) = all.find { it.id == id }
        override fun saveStory(story: PrivateStory): PrivateStory { all.removeAll { it.id == story.id }; all += story; return story }
        override fun delete(id: String) { all.removeAll { it.id == id } }
    }
    private val tape = object : StoryAudioRecorder {
        override val available = true
        override var recording by mutableStateOf(false)
        override var elapsedSeconds by mutableFloatStateOf(0f)
        override fun start(onError: (String) -> Unit): Boolean { elapsedSeconds = 7f; recording = true; return true }
        override fun stop(onDone: (Result<AudioImport>) -> Unit) { recording = false; onDone(Result.success(AudioImport("/tmp/g.m4a", "m4a", "g.m4a", 4096L, 30f))) }
        override fun cancel() { recording = false }
    }
    private var asked by mutableStateOf<String?>(null)

    private fun open(route: String) {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        val phone = object : Phone {
            @Composable override fun saver(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit = { {} }
            @Composable override fun opener(done: (String?) -> Unit): () -> Unit = { {} }
            @Composable override fun packer(picked: (install: () -> Unit) -> Unit): () -> Unit = { {} }
            @Composable override fun StayAwake(on: Boolean) {}
            override fun share(text: String) = true
            override fun copy(text: String) {}
            override fun lookUp(word: String) = null
            override fun installVoice() {}
            override fun remind() {}
        }
        ui.setContent {
            Practice(Words(assets.resolve("urdu.txt").readText(), assets.resolve("hindi.txt").readText()), Fonts(FontFamily.Default, FontFamily.Default), asked, { asked = null }, null) { back ->
                Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, Packs(File("build/no-packs-theirs").toOkioPath()) { throw okio.IOException("offline") }, NoPost, phone,
                    lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }, { it() }, back, privateLibrary = lib, storyRecorder = tape)
            }
        }
        go(route)
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String, part: Boolean = false) = ui.onAllNodesWithText(text, substring = part).fetchSemanticsNodes().isNotEmpty()
    private fun drawn(guide: Boolean = true) = lib.saveStory(PrivateStory("private_1", "The flood", "Dadi", StorySource.NURTURER, "/tmp/1.m4a", seconds = 40f, segments = emptyList(), sketch = SketchData(strokes = listOf(SketchStroke(points = listOf(SketchPoint(.1f, .2f), SketchPoint(.5f, .5f)))), byGuide = guide)))

    @Test fun theGuideDrawsAndTellsAndTheLearnerTellsItBack() {
        open(GuideStories.PAGE); tap("Draw and tell a new one"); assertTrue(shows(GuideStories.DRAW.ur) || shows(GuideStories.DRAW.hi)); tap("Record story"); tap("Stop recording"); tap("Save sketch story")
        val s = lib.all.single(); assertTrue(s.sketch!!.byGuide); assertTrue(store.finished.keys.none { it.startsWith(Road.SKETCH) }, "that is for the learner's own")
        // Straight on to hearing it, and then it's the learner's turn.
        assertTrue(shows("If something isn't clear")); tap("Now tell it yourself"); assertTrue(shows("Start talking")); assertTrue(shows("It happened to your guide, so say \"they\", not \"I\"."))
        store.tell(Telling(1, store.day(), 40f, round = GuideStories.key(s.id)))
        go(GuideStories.key(s.id)); assertTrue(shows("Your own telling")); assertTrue(shows("Tell it again")); assertFalse(shows("I've told it without recording"))
    }

    @Test fun itCanBeToldWithoutRecordingAndDeleted() {
        drawn(); open(RECORDINGS); assertTrue(shows("Ready to tell back: The flood")); tap("The flood"); tap("I've told it without recording"); assertTrue(GuideStories.done("private_1", store)); assertFalse(shows("Ready to tell back", part = true))
        go(GuideStories.key("private_1")); tap("Delete this recording"); assertEquals(1, lib.all.size, "asked first"); tap("Delete"); assertTrue(lib.all.isEmpty())
    }

    @Test fun nobodyWhoOnlyListensIsAskedToTell() {
        drawn(); store.update { it.copy(listenOnly = true) }; open(GuideStories.key("private_1")); assertFalse(shows("Now tell it yourself")); assertTrue(shows("Finish"))
    }

    @Test fun theLearnersOwnDrawingsStayWhereTheyWere() {
        drawn(guide = false); open(GuideStories.PAGE); assertFalse(shows("The flood")); go("${GuideStories.PAGE}:private_1"); assertTrue(shows("These recordings aren't on this phone any more."))
    }

    @Test fun aLineInAFrameIsDrawnWhereTheFingerWas() {
        var got: SketchStroke? = null
        ui.setContent { GuftaguTheme(Fonts(FontFamily.Default, FontFamily.Default), false) { SketchCanvas(SketchData(SketchMode.FRAMES), activeFrame = 3, onAddStroke = { got = it }) } }
        ui.onRoot().performTouchInput { down(Offset(width * .75f, width * .75f * .75f)); moveBy(Offset(60f, 0f)); moveBy(Offset(60f, 0f)); up() }
        // The middle of the last of four frames.
        val p = got!!.points.first(); assertEquals(3, got!!.frame); assertEquals(.5f, p.y, .05f); assertTrue(p.x in .45f.. .75f, "${p.x}")
    }
}
