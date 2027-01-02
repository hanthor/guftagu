package app.guftagu

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** The lists a pair keeps, from putting something down to telling it back. */
class ListsScreensTest {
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
    }
    private inner class Tape(override val available: Boolean) : StoryAudioRecorder {
        override var recording by mutableStateOf(false)
        override var elapsedSeconds by mutableFloatStateOf(0f)
        override fun start(onError: (String) -> Unit): Boolean { elapsedSeconds = 0f; recording = true; return true }
        override fun stop(onDone: (Result<AudioImport>) -> Unit) { recording = false; onDone(Result.success(AudioImport("/tmp/bus.m4a", "m4a", "bus.m4a", 4096L, 30f))) }
        override fun cancel() { recording = false }
    }
    private var asked by mutableStateOf<String?>(null)

    private fun open(tape: Tape) {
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
                Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, Packs(File("build/no-packs-lists").toOkioPath()) { throw okio.IOException("offline") }, NoPost, phone,
                    lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }, { it() }, back, privateLibrary = lib, storyRecorder = tape)
            }
        }
        asked = Lists.PAGE; ui.waitForIdle()
    }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); ui.waitForIdle() }
    private fun write(tag: String, text: String) { ui.onNodeWithTag(tag).performTextInput(text); ui.onNodeWithContentDescription("Add").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); ui.waitForIdle() }

    private fun marks(vararg done: Boolean) = listOf("Recorded", "Cleared up", "Told back").zip(done.toList()).forEach { (m, d) -> ui.onAllNodesWithContentDescription("$m: " + if (d) "Done" else "Not yet").onFirst().assertExists() }

    @Test fun aPlaceFromTheListToToldBack() {
        val tape = Tape(true); open(tape)
        tap("Places we both know"); write("idea", "The bus stand"); val id = store.ideas.keys.single(); marks(false, false, false); ui.onNodeWithText("This is next").assertExists()
        tap("The bus stand"); tap("Name what's there"); listOf("gate", "tea stall", "buses").forEach { write("cue", it) }; tap("That's the short version")
        tap("Fill in the gaps"); tap("Nothing is missing now")
        tap("Record it"); tap("Start recording"); tap("Stop recording"); tap("Keep this recording")
        asked = Lists.PAGE; ui.waitForIdle(); ui.onNodeWithText("The bus stand").assertExists(); marks(true, false, false)
        tap("Clear it up"); tap("It's all clear now"); marks(true, true, false)
        tap("Keep the new words"); tap("That's all of them"); tap("Tell it back"); ui.onNodeWithText("Start talking").assertExists()
        // Recording it is as for any everyday event.
        store.tell(Telling(1, store.day(), 60f, round = Events.round(id)))
        asked = "${Lists.PAGE}:place"; ui.waitForIdle(); marks(true, true, true); ui.onNodeWithText("This is next").assertDoesNotExist()
        ui.onNodeWithContentDescription("Remove").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); ui.waitForIdle(); assertEquals(1, store.ideas.size, "asked first")
        tap("Remove"); assertTrue(store.ideas.isEmpty()); assertEquals(1, lib.all.size, "the recording stays")
    }

    @Test fun thePairChoosesWhatIsNext() {
        open(Tape(true)); tap("Situations to act out"); val play = content.rolePlays[1]; tap(play.title.en); assertEquals(play.id, store.ideas.values.single().play)
        write("idea", "A broken phone"); tap("Do this next"); assertEquals("A broken phone", store.ideas.getValue(store.chosen).text)
        asked = Lists.PAGE; ui.waitForIdle(); ui.onNodeWithText("A broken phone").assertExists(); tap("Something else instead"); ui.onNodeWithText(play.title.en).assertExists()
        tap("All the steps"); ui.onNodeWithText("List the steps").assertDoesNotExist(); ui.onAllNodesWithText("Record it").onFirst().assertExists(); tap("Act it out with the cards first"); ui.onNodeWithText(play.scene.en).assertExists()
    }

    @Test fun aGuideTellsThePlotOfAFilmTheyBothKnow() {
        open(Tape(true)); tap("Plots of films and books"); KnownPlots.GROUPS.forEach { ui.onNodeWithText(it.second).assertExists() }; val (id, title) = KnownPlots.of("here").first(); tap(title.en); assertEquals(id, store.ideas.values.single().play); tap(title.en)
        ui.onNodeWithText("Act it out with the cards first").assertDoesNotExist(); tap("What happens, in short"); listOf("do dost", "gaon", "badla").forEach { write("cue", it) }; tap("That's the short version")
        tap("Fill in the gaps"); tap("Nothing is missing now"); tap("Record it"); tap("Start recording"); tap("Stop recording"); tap("Keep this recording"); tap("Clear it up"); tap("It's all clear now")
        asked = "${Lists.PAGE}:plot"; ui.waitForIdle(); marks(true, true, false); assertEquals(1, lib.all.size)
    }

    @Test fun anEverydayEventIsOnTheListOnceItWasLived() {
        store.event("city_bus") { it.copy(lived = true) }; open(Tape(true)); ui.onNodeWithText("Taking a city bus").assertExists()
        tap("Everyday events"); tap("Choose from everyday events"); ui.onNodeWithText("Mark what you've done yourself").assertExists()
    }

    @Test fun aFamiliarStoryStepsDownWhenClearingTakesLong() {
        store.update { it.copy(phase = 3) }
        open(Tape(true)); tap("Plots of films and books")
        ui.onNodeWithText("Good fit for now").assertExists()
        tap("Put on the list")
        assertEquals("br_hare", store.ideas.values.single().play)
        val bears = KnownPlots.find("br_bears")!!.en
        tap(bears)
        tap(bears)
        tap("What happens, in short"); listOf("ladki", "ghar", "bhalu").forEach { write("cue", it) }; tap("That's the short version")
        tap("Fill in the gaps"); tap("Nothing is missing now")
        tap("Record it"); tap("Start recording"); tap("Stop recording"); tap("Keep this recording")
        tap("Clear it up")
        ui.onNodeWithText("How long did clearing up take?").assertExists()
        tap("More than thirty minutes")
        tap("It's all clear now")
        assertEquals(Events.CLEAR_OVER_30, store.event("plot-br_bears").clearPace)
        asked = "${Lists.PAGE}:plot"; ui.waitForIdle()
        ui.onNodeWithText("The last story took more than thirty minutes to clear up — try a shorter one next.").assertExists()
    }
}
