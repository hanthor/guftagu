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

/** A role-play in which the helper plays the learner first. */
class SwapScreensTest {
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
                Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, Packs(File("build/no-packs-swaps").toOkioPath()) { throw okio.IOException("offline") }, NoPost, phone,
                    lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }, { it() }, back, privateLibrary = lib, storyRecorder = tape)
            }
        }
        go(Swaps.PAGE)
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String, part: Boolean = false) = ui.onAllNodesWithText(text, substring = part).fetchSemanticsNodes().isNotEmpty()
    private val play = content.rolePlays[0]
    private fun run(round: Int) = store.event(Swaps.id(play, round))
    /** Through the cards to the talk. */
    private fun cards(learner: RolePart, helper: RolePart, round: Int) {
        tap("Act it out"); assertTrue(shows(learner.who.en)); assertTrue(shows(learner.news[round].en)); assertFalse(shows(helper.news[round].en, part = true))
        tap("Hide it and pass the phone"); assertFalse(shows(learner.news[round].en)); tap(RolePlay.READY.hi)
        assertTrue(shows(helper.news[round].hi)); assertTrue(shows(Swaps.ASK[round].hi)); assertFalse(shows(learner.news[round].hi)); tap(RolePlay.BEGIN.hi); assertTrue(shows("Now talk"))
    }
    private fun record() { tap("Start recording"); assertFalse(shows("Go on without a recording")); tap("Stop recording"); tap("Keep this recording") }

    @Test fun bothRoundsAreRecordedAndClearedUp() {
        open(); tap(play.title.en)
        cards(play.parts[1], play.parts[0], 0); record(); assertEquals(lib.all.single().id, run(0).story)
        tap("Clear it up"); ui.onNodeWithTag("word").performTextInput("taaza"); ui.onNodeWithContentDescription("Add").performSemanticsAction(SemanticsActions.OnClick); tap("It's all clear now")
        tap("Keep the new words"); assertTrue(shows("taaza")); tap("That's all of them"); assertTrue("clip:${lib.all.single().id}" in store.finished, "on the listening shelf")
        go(Swaps.PAGE); assertTrue(shows("Next: Now you're yourself", part = true)); tap(play.title.en)
        cards(play.parts[0], play.parts[1], 1); record(); assertEquals(2, lib.all.map { it.title }.toSet().size)
        tap("Clear it up"); assertTrue(shows(Swaps.BETTER[0].hi, part = true)); tap("It's all clear now")
        assertTrue(Swaps.key(play) in store.finished); assertTrue(shows("Act it out again"))
    }

    @Test fun itCanBePlayedWithoutRecording() {
        open(Tape(false)); tap(play.title.en)
        for (round in 0..1) { cards(play.parts[1 - round], play.parts[round], round); tap("The learner's card"); assertTrue(shows(play.parts[1 - round].news[round].en)); tap("Go on without a recording") }
        assertTrue(Swaps.key(play) in store.finished); assertTrue(lib.all.isEmpty())
    }

    @Test fun noStepIsOpenTooEarly() {
        open(); go("${Swaps.key(play)}:1:${EventStep.RECORD.ordinal}"); assertFalse(shows("Hide it and pass the phone")); assertTrue(shows("Your helper is you"))
        go("${Swaps.key(play)}:0:${EventStep.CLEAR.ordinal}"); assertFalse(shows("It's all clear now"))
    }
}
