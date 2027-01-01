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

/** A story the learner knows, told once more to a friend: asked for, recorded on either phone, and kept beside the first. */
class ToFriendScreensTest {
    @get:Rule val ui = createComposeRule()

    private val assets = File(System.getProperty("app")!!).resolve("assets/languages/ur")
    private val content = Content { assets.resolve(it).readText() }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, teacher = false) } }
    private val lib = Lib()
    private class Lib : PrivateLibrary by NoPrivateLibrary {
        var named = NurturerProfile(); override val profile get() = named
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
    private var sent = ""
    private var asked by mutableStateOf<String?>(null)

    private fun open(route: String) {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        val phone = object : Phone {
            @Composable override fun saver(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit = { {} }
            @Composable override fun opener(done: (String?) -> Unit): () -> Unit = { {} }
            @Composable override fun packer(picked: (install: () -> Unit) -> Unit): () -> Unit = { {} }
            @Composable override fun StayAwake(on: Boolean) {}
            override fun share(text: String): Boolean { sent = text; return true }
            override fun copy(text: String) {}
            override fun lookUp(word: String) = null
            override fun installVoice() {}
            override fun remind() {}
        }
        ui.setContent {
            Practice(Words(assets.resolve("urdu.txt").readText(), assets.resolve("hindi.txt").readText()), Fonts(FontFamily.Default, FontFamily.Default), asked, { asked = null }, null) { back ->
                Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, Packs(File("build/no-packs-friend").toOkioPath()) { throw okio.IOException("offline") }, NoPost, phone,
                    lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }, { it() }, back, privateLibrary = lib, storyRecorder = tape)
            }
        }
        go(route)
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String, part: Boolean = false) = ui.onAllNodesWithText(text, substring = part).fetchSemanticsNodes().isNotEmpty()
    private fun told(n: Int, friend: String = "") = lib.saveStory(PrivateStory("private_$n", "The flood $n", "Dadi", StorySource.NURTURER, "/tmp/$n.m4a", seconds = 40f, createdAt = n.toLong(), segments = emptyList(), friend = friend))

    @Test fun theGuideIsAskedAndBothAreKeptSideBySide() {
        told(1); open(ToFriend.PAGE); tap("The flood 1"); assertTrue(shows(ToFriend.ASK.hi) || shows(ToFriend.ASK.ur)); tap("Send them the question"); assertTrue(sent.startsWith("The flood 1\n\n"))
        tap("Record it on this phone"); tap("Start recording"); tap("Stop recording"); tap("Keep this recording")
        val again = lib.all.single { it.id != "private_1" }; assertEquals("private_1", again.friend); assertTrue(again.sent); assertEquals(2, lib.all.size)
        assertTrue(shows("Told to you")); assertTrue(shows("Told to a friend"))
        go(ToFriend.PAGE); assertTrue(shows("Here both ways")); assertFalse(shows("Pick an old story")); tap("The flood 1"); tap("I can follow it now"); assertTrue(ToFriend.done("private_1", store)); assertTrue("clip:${again.id}" in store.finished, "it goes on the listening shelf")
        // Among all the recordings it leads to the two of them.
        go(RECORDINGS); tap(ToFriend.title(lib.story("private_1")!!)); assertTrue(shows("Told to you"))
    }

    @Test fun oneThatIsHereAlreadyIsChosenAndLetGoAgain() {
        told(1); told(2); open(ToFriend.key("private_1")); tap("It's on this phone already"); tap("The flood 2"); assertEquals("private_1", lib.story("private_2")!!.friend); assertTrue(shows("Told to a friend"))
        tap("These two aren't the same story"); assertEquals("", lib.story("private_2")!!.friend); assertTrue(shows("Record it on this phone"))
    }

    @Test fun deletingItLeavesTheFirst() {
        told(1); told(2, "private_1"); open(ToFriend.key("private_1")); tap("Delete the telling to a friend"); assertEquals(2, lib.all.size, "asked first"); tap("Delete recording"); assertEquals(listOf("private_1"), lib.all.map { it.id }); assertTrue(shows("Record it on this phone"))
        lib.delete("private_1"); go("speaking"); go(ToFriend.PAGE); assertTrue(shows("First you need a story from your guide. Once you know one well, come back here."))
    }

    @Test fun theGuideRecordsItOnTheirOwnPhoneToSend() {
        told(1); lib.named = NurturerProfile("Dadi", "hi"); open("nurturer"); tap("यही कहानी किसी दोस्त को सुनाइए"); tap("Start recording"); tap("Stop recording"); tap("Keep this recording")
        val again = lib.all.single { it.id != "private_1" }; assertEquals("private_1", again.friend); assertFalse(again.sent, "it waits to be sent")
        assertFalse(shows("यही कहानी किसी दोस्त को सुनाइए"), "once is enough")
    }
}
