package app.guftagu

import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** A story made up by turns, up to the learner telling all of it alone. */
class TurnsScreensTest {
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
        override fun stop(onDone: (Result<AudioImport>) -> Unit) { recording = false; onDone(Result.success(AudioImport("/tmp/part.m4a", "m4a", "part.m4a", 4096L, 30f))) }
        override fun cancel() { recording = false }
    }
    private var asked by mutableStateOf<String?>(null)

    private fun open(tape: Tape = Tape(true)) {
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
                Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, Packs(File("build/no-packs-turns").toOkioPath()) { throw okio.IOException("offline") }, NoPost, phone,
                    lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }, { it() }, back, privateLibrary = lib, storyRecorder = tape)
            }
        }
        go(Tales.PAGE)
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String, part: Boolean = false) = ui.onAllNodesWithText(text, substring = part).fetchSemanticsNodes().isNotEmpty()
    private fun begin(text: String) { ui.onNodeWithTag("tale").performTextInput(text); ui.onNodeWithContentDescription("Add").performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun say(words: String = "") { if (words.isNotEmpty()) ui.onNodeWithTag("turn").performTextInput(words); tap("Said it") }
    private val one get() = store.tales.values.single()

    @Test fun aStoryIsMadeUpByTurnsAndTheGuideTellsAllOfIt() {
        val tape = Tape(true); open(tape); tap("Make up a story by turns"); tap("An old key"); tap("Make it up"); assertTrue(shows("It begins like this")); assertTrue(shows("Your turn")); assertTrue(shows("You could begin with this:"))
        say("a box"); assertTrue(shows("Your guide's turn")); assertFalse(shows("You could begin with this:"), "the guide needs no help"); say(); assertTrue(shows("Your turn"))
        tap("Take back the last sentence"); assertEquals(listOf("a box"), one.part.turns); say(); assertFalse(shows("That was the end of the story"))
        // Leaving in the middle loses nothing.
        go(Tales.PAGE); tap("An old key"); tap("Make it up"); assertTrue(shows("a box")); repeat(3) { say() }; say("a letter")
        ui.onNodeWithTag("turn").performTextInput("home again"); tap("That was the end of the story"); assertEquals(listOf("a box", "", "", "", "", "a letter", "home again"), one.part.turns); assertTrue(one.part.told)
        tap("Your guide tells it"); tap("Start recording"); repeat(3) { tape.elapsedSeconds += 7; tap("Next step") }; tap("Stop recording"); tap("Keep this recording"); assertEquals(lib.all.single().id, one.part.story)
        assertFalse(shows("Tell all of it yourself")); tap("Clear it up"); assertTrue(shows("4. home again"), "a piece for each thing put down, after the first sentence"); tap("It's all clear now"); assertTrue(Tales.done(one, lib.all))
        tap("Tell all of it yourself"); assertTrue(shows("Start talking")); assertTrue(shows("now tell the whole story yourself", part = true))
    }

    @Test fun theGuideBeginsAStoryOfTheirOwnAndNeedNotBeRecorded() {
        open(); tap("Make up a story by turns"); begin("A lost camel"); tap("Make it up"); assertFalse(shows("It begins like this")); assertTrue(shows("They begin the story with one sentence."))
        repeat(ByTurns.LEAST) { say() }; tap("That was the end of the story"); tap("Go on without a recording"); assertTrue(Tales.done(one, lib.all)); assertTrue(shows("Tell all of it yourself"))
    }
}
