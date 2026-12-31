package app.guftagu

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** One everyday event, from its first short telling to the learner's own. */
class EventScreensTest {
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
    private val bus = Events.all(content).first { it.id == "city_bus" }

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
        val voice = object : Recording by NoTape {
            override var recording by mutableStateOf(false)
            override fun record(name: String): Boolean { recording = true; return true }
            override fun stopRecording(): Boolean { recording = false; return true }
            override fun keep(from: String, to: String, copy: Boolean) = true
        }
        ui.setContent {
            Practice(Words(assets.resolve("urdu.txt").readText(), assets.resolve("hindi.txt").readText()), Fonts(FontFamily.Default, FontFamily.Default), asked, { asked = null }, null) { back ->
                Env(content, store, Mute, Deaf, voice, NoClips, NoDownloads, Packs(File("build/no-packs-events").toOkioPath()) { throw okio.IOException("offline") }, NoPost, phone,
                    lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }, { it() }, back, privateLibrary = lib, storyRecorder = tape)
            }
        }
        asked = Events.PAGE; ui.waitForIdle()
    }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); ui.waitForIdle() }
    private fun write(tag: String, text: String) { ui.onNodeWithTag(tag).performTextInput(text); ui.onNodeWithContentDescription("Add").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); ui.waitForIdle() }

    @Test fun fromTheFirstTellingToTheirOwn() {
        val tape = Tape(true); open(tape)
        tap("Mark what you've done yourself"); tap("Taking a city bus"); assertTrue(store.event(bus.id).lived)
        tap("Back to the list"); ui.onNodeWithText("You've done this yourself").assertExists(); tap("Taking a city bus")

        tap("List the steps"); listOf("wait", "get on", "get off").forEach { write("cue", it) }; tap("That's the short version")
        tap("Fill in the gaps"); ui.onNodeWithTag("add_2").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); ui.waitForIdle(); write("cue", "ticket"); tap("Nothing is missing now")
        assertEquals(listOf("wait", "get on", "ticket", "get off"), store.event(bus.id).cues)

        tap("Record it"); tap("Start recording")
        for (at in listOf(5f, 12f, 20f)) { tape.elapsedSeconds = at; tap("Next step") }
        ui.onNodeWithText("Next step").assertDoesNotExist(); tap("Stop recording"); tap("Keep this recording")
        val story = lib.all.single(); assertEquals(listOf(0f, 5f, 12f, 20f), story.segments.map { it.start }); assertTrue(story.sent, "it isn't waiting to go anywhere")
        assertTrue(Shelf.all(lib.clips, store, stories = lib.stories).isEmpty())

        tap("Clear it up"); ui.onNodeWithText("ticket").assertExists(); write("word", "kiraaya"); tap("It's all clear now")
        tap("Keep the new words"); tap("Record the explanation"); tap("Stop recording"); tap("That's all of them")
        assertEquals(setOf(story.id, "clar_" + lib.all.single().clarifications.single().id), Shelf.all(lib.clips, store, stories = lib.stories).map { it.id }.toSet())

        assertFalse(Events.key(bus.id) in store.finished)
        tap("Tell it back"); tap("Start talking"); tap("I've finished")
        assertEquals(Events.round(bus.id), store.told.values.single().round); assertTrue(Events.key(bus.id) in store.finished)
    }

    @Test fun noStepOpensBeforeItsTurn() {
        open(Tape(true)); asked = "${Events.STEP}:${bus.id}:${EventStep.TELL.ordinal}"; ui.waitForIdle()
        ui.onNodeWithText("Start talking").assertDoesNotExist(); ui.onAllNodes(hasText("Tell it back") and hasClickAction()).assertCountEquals(0)
        tap("List the steps"); ui.onNodeWithText("That's the short version").assertIsNotEnabled()
    }

    @Test fun aThingInTheirHandsIsTalkedAboutAndRecorded() {
        val tape = Tape(true); open(tape); asked = Familiar.PAGE; ui.waitForIdle(); tap("A lock and key")
        ui.onNodeWithText("Draw a map of it together").assertDoesNotExist(); tap("We have one here"); assertTrue(store.event("thing_lock").lived)
        tap("Say what it's for"); listOf("open", "shut").forEach { write("cue", it) }; ui.onNodeWithText("At least 3 things.").assertExists(); write("cue", "hide"); tap("That's the short version")
        tap("Try everything with it"); ui.onNodeWithText("Open it, then close it.").assertExists(); tap("Something else to do"); ui.onNodeWithText("Open it, then close it.").assertDoesNotExist(); tap("Nothing is missing now")
        tap("Record it"); tap("Start recording"); ui.onNodeWithText("Open it, then close it.").assertExists(); tap("Stop recording"); tap("Keep this recording")
        assertEquals(lib.all.single().id, store.event("thing_lock").story); tap("Clear it up"); ui.onNodeWithText("It's all clear now").assertExists()
    }

    @Test fun aPlaceTheyBothKnowCanBeDrawnAndPutOnTheirList() {
        open(Tape(true)); asked = Familiar.PAGE; ui.waitForIdle(); tap("The park"); ui.onNodeWithText("Draw a map of it together").assertExists(); ui.onNodeWithText("Now you take your helper through it.").assertExists()
        tap("We both know this place"); asked = "${Lists.PAGE}:place"; ui.waitForIdle(); ui.onNodeWithText("The park").assertExists(); tap("Choose from places and things"); ui.onNodeWithText("We both know this place").assertExists()
    }

    @Test fun aPhoneThatCannotRecordGoesOnWithout() {
        store.event(bus.id) { EventRun(cues = listOf("a", "b", "c"), done = EventStep.RECORD.ordinal) }
        open(Tape(false)); tap("Taking a city bus"); tap("Record it"); tap("Go on without a recording"); tap("Tell it back")
        ui.onNodeWithText("Start talking").assertExists()
    }

    /** The other guides have no steps: a day in someone's work is a page of questions, from the whole day to its parts. */
    @Test fun aDayInSomeonesWork() {
        open(Tape(true)); asked = "interviews"; ui.waitForIdle()
        ui.onNodeWithText("A day in someone's work").assertExists(); tap("A nurse's day")
        val nurse = content.interviews.first { it.id == "work_nurse" }
        (listOf("Before you begin") + WorkAsk.entries.map { it.label }).forEach { ui.onNodeWithText(it).assertExists() }
        (Interviews.BEFORE + nurse.questions + Interviews.SMALLER).forEach { ui.onNodeWithText(it.en).assertExists() }
        tap("Mark finished"); assertTrue(Events.key(nurse.id) in store.finished)
    }
}
