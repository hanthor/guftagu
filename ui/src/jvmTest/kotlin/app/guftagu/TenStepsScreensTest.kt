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

/** One recording, from hearing it once to telling it back: with a guide, alone, and a long one over several days. */
class TenStepsScreensTest {
    @get:Rule val ui = createComposeRule()

    private val assets = File(System.getProperty("app")!!).resolve("assets/languages/ur")
    private val content = Content { assets.resolve(it).readText() }
    private var today = 100L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, teacher = false, level = 4) } }
    private val lib = Lib()
    private class Lib : PrivateLibrary by NoPrivateLibrary {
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
                Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, Packs(File("build/no-packs-steps").toOkioPath()) { throw okio.IOException("offline") }, NoPost, phone,
                    lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }, { it() }, back, privateLibrary = lib, storyRecorder = tape)
            }
        }
        go(route)
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String, part: Boolean = false) = ui.onAllNodesWithText(text, substring = part).fetchSemanticsNodes().isNotEmpty()
    private fun story(id: String, seconds: Float) = lib.saveStory(PrivateStory(id, "The flood $id", "Dadi", StorySource.NURTURER, "/tmp/$id.m4a", seconds = seconds, createdAt = 1, segments = emptyList()))
    private fun work(id: String) = store.worked.getValue(id)

    @Test fun aGuideLeadsThroughAllTen() {
        story("a", 60f); open(TenSteps.PAGE); assertTrue(shows("Choose a recording")); tap("The flood a")
        assertTrue(shows("Step 2 of 10", true)); ui.onNodeWithText("Next step").assertIsNotEnabled(); tap("I've heard it"); tap("Next step")
        ui.onNodeWithTag("steps-sum").performTextInput("A river came into the house"); tap("Next step")
        // The guide answers, in a recording of their own that is kept beside this one.
        assertTrue(shows("A river came into the house")); tap("Record your guide's answer"); tap("Start recording"); tap("Stop recording"); tap("Keep this recording")
        val answer = lib.all.single { it.id != "a" }; assertEquals(answer.id, work("a").answer); assertEquals("a", answer.discussion?.of); assertTrue(shows("What your guide said"))
        tap("Next step"); assertEquals(TenStep.CLEAR, work("a").step); assertFalse(shows("That part is done"), "a short one doesn't wait for tomorrow")
        tap("Next step"); assertTrue(shows("Record the talk about a word")); tap("Next step"); assertEquals(TenStep.NOTICE, work("a").step)
        store.work(TenSteps.mark(work("a"), TenStep.NOTICE, 12f, "why they painted the door")); tap("Next step"); assertTrue(shows("Still open: 1", true)); tap("I know now"); assertFalse(shows("Still open", true))
        tap("Next step"); assertTrue(shows("What was really going on?"), "what to talk over"); tap("Next step"); assertEquals(TenStep.TELL, work("a").step); tap("Finish")
        assertTrue(shows("You went all the way through it")); assertTrue(TenSteps.key("a") in store.finished); assertTrue("clip:a" in store.finished)
    }
    @Test fun aloneEachStepWorksWithoutAnybody() {
        story("a", 60f); store.update { it.copy(alone = true) }; open(TenSteps.PAGE); tap("The flood a"); tap("I've heard it"); tap("Next step"); tap("Next step")
        assertEquals(TenStep.ANSWER, work("a").step); assertFalse(shows("Record your guide's answer")); ui.onNodeWithTag("steps-found").performTextInput("It was the rain"); assertEquals("It was the rain", work("a").found)
        // It can change with the day.
        tap("With my guide"); assertTrue(shows("Record your guide's answer")); assertFalse(work("a").alone); tap("On my own"); tap("Step before"); assertEquals(TenStep.SAY, work("a").step)
    }
    @Test fun aLongOneGoesAPartADay() {
        story("a", 900f); open(TenSteps.PAGE); tap("The flood a"); tap("I've heard it"); repeat(3) { tap("Next step") }
        assertTrue(shows("You've heard all of it")); assertFalse(shows("Go through it bit by bit")); today++; go("about"); go(TenSteps.key("a"))
        assertTrue(shows("Go through it bit by bit")); assertTrue(shows("Part 1 of 3", true)); repeat(4) { tap("Next step") }
        assertTrue(shows("That part is done")); tap("Go on now"); assertTrue(shows("Part 2 of 3", true)); assertTrue(shows("First, the part before this"))
        // Left for another day, it waits on Today.
        today++; go("about"); go(TenSteps.PAGE); assertTrue(shows("Go on with")); assertTrue(shows("Part 2 of 3", true))
    }
    @Test fun whatWasDoneGoesWithTheRecordingOrWithoutIt() {
        story("a", 60f); TenSteps.begin("a", 60f, store); open(TenSteps.key("a")); tap("Remove these steps"); assertEquals(1, store.worked.size); tap("Tap again to remove them. The recording stays."); assertTrue(store.worked.isEmpty()); assertEquals(1, lib.all.size)
    }
}
