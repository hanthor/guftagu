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

/** What a learner tells a helper, up to the helper's own telling of it. */
class TalesScreensTest {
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
                Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, Packs(File("build/no-packs-tales").toOkioPath()) { throw okio.IOException("offline") }, NoPost, phone,
                    lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }, { it() }, back, privateLibrary = lib, storyRecorder = tape)
            }
        }
        go(Tales.PAGE)
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String, part: Boolean = false) = ui.onAllNodesWithText(text, substring = part).fetchSemanticsNodes().isNotEmpty()
    private fun begin(text: String) { ui.onNodeWithTag("tale").performTextInput(text); ui.onNodeWithContentDescription("Add").performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun helper() { tap("Your helper tells it"); tap("Start recording"); tap("Stop recording"); tap("Keep this recording") }
    private val one get() = store.tales.values.single()

    @Test fun aLongStoryGoesOnFromWhereItStopped() {
        open(); tap("A long story, in parts"); begin("My grandmother"); assertFalse(shows("Your helper tells it"), "first the learner tells it")
        tap("Tell it"); ui.onNodeWithTag("note").performTextInput("she sells the house"); tap("I've told it"); assertEquals("she sells the house", one.part.note)
        assertFalse(shows("Tell the next part")); helper(); assertEquals(lib.all.single().id, one.part.story); assertEquals("My grandmother", lib.all.single().title)
        tap("Clear it up"); tap("It's all clear now"); assertTrue("clip:${lib.all.single().id}" in store.finished, "on the listening shelf")
        go(Tales.PAGE); assertTrue(shows("It stopped at: she sells the house", part = true)); tap("My grandmother")
        tap("Tell the next part"); assertEquals(2, one.parts.size); assertTrue(shows("Where you had got to")); assertTrue(shows("she sells the house")); assertTrue(shows("Hear the last part again before you go on."))
        // What is typed stays, though nobody said the part was done.
        ui.onNodeWithTag("note").performTextInput("the train"); go(Tales.PAGE); assertEquals("the train", one.part.note); assertFalse(one.part.told)
        go("${Tales.ONE}:${one.id}"); tap("Tell it"); assertTrue(shows("she sells the house"), "still the last part that was told"); tap("I've told it"); helper(); assertEquals("My grandmother · 2", lib.all.last().title)
        tap("Clear it up"); tap("It's all clear now"); tap("That was the end of the story"); assertTrue(one.over); assertTrue(shows("This story is finished.")); assertFalse(shows("Tell the next part"))
        tap("Remove"); assertEquals(1, store.tales.size, "asked first"); tap("Remove"); assertTrue(store.tales.isEmpty()); assertEquals(2, lib.all.size, "the recordings stay")
    }

    @Test fun somethingFromLifeEndsWithTheHelpersTelling() {
        open(); tap("A story from my life"); tap("When I got lost"); tap("Tell it"); tap("Record myself telling it"); assertTrue(shows("Start talking"))
        // Recording it is as for anything else.
        store.tell(Telling(1, store.day(), 60f, round = Tales.round(one))); go("told:1"); assertTrue(shows("When I got lost", part = true)); go("${Tales.ONE}:${one.id}"); tap("Tell it"); assertTrue(shows("Your own telling")); assertTrue(shows("Record myself again"))
        tap("I've told it"); assertFalse(Tales.done(one, lib.all)); helper(); tap("Clear it up"); tap("It's all clear now"); assertTrue(Tales.done(one, lib.all)); assertFalse(shows("Tell the next part"))
    }

    @Test fun whatPeopleTalkAboutIsComeBackTo() {
        open(Tape(false)); tap("What everyone is talking about"); tap("Rising prices"); tap("Tell it"); tap("We've talked it over"); tap("Your helper tells it"); tap("Go on without a recording")
        assertTrue(one.part.clear); tap("What's new about it?"); assertTrue(shows("what's new since last time?", part = true))
    }

    @Test fun aViewIsArguedForDays() {
        open(); assertFalse(shows("Argue for a view"), "it has a page of its own"); go(Tales.STRETCH_PAGE); listOf("Argue for a view", "Explain what you do", "Give a short talk", "A long story, in parts").forEach { assertTrue(shows(it), it) }
        tap("Argue for a view"); tap("Exams"); tap("Tell it"); assertTrue(shows("What is your view, and why?", part = true)); assertTrue(shows("Speak for the other side", part = true)); assertTrue(shows("I believe that", part = true) || shows("mera maanna hai ki") || shows("میرا ماننا ہے کہ"))
        tap("We've talked it over"); assertFalse(shows("Go on with the next question")); tap("Go on without a recording"); tap("Go on with the next question"); assertEquals(2, one.parts.size); assertTrue(shows("who has learnt what?", part = true))
        go("${Tales.ONE}:${one.id}"); assertTrue(shows("Day 1")); assertTrue(shows("Day 2")); go(Tales.STRETCH_PAGE); assertTrue(shows("Subjects so far: 1")); go(Tales.PAGE); assertFalse(shows("Exams"))
    }

    @Test fun aTalkIsRecordedMarkedAndGivenAgain() {
        open(); go(Tales.STRETCH_PAGE); tap("Give a short talk"); tap("Saving water"); tap("Tell it"); tap("Record myself talking"); assertTrue(shows("up to fifteen", part = true)); assertTrue(shows("Start talking"))
        store.tell(Telling(1, store.day(), 400f, round = Tales.round(one))); go("${Tales.ONE}:${one.id}"); tap("Listen to yourself and mark it · 6:40"); assertTrue(shows("Listen back")); assertTrue(shows("Saving water", part = true))
        go("${Tales.ONE}:${one.id}"); tap("Give it again"); assertTrue(shows("Last time you talked for 6:40", part = true)); assertTrue(shows("Start talking"))
    }

    @Test fun aStoryHeardInTheAppIsOfferedToTellBack() {
        val st = content.allStories[0]; store.finish("story:${st.id}"); open(); tap("Tell a story back"); tap(st.title); assertEquals("story:${st.id}", one.about); assertTrue(shows(st.title))
    }
}
