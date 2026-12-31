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

/** Going through one's own recording a sentence at a time, up to telling it again. */
class SentencesScreensTest {
    @get:Rule val ui = createComposeRule()

    private val assets = File(System.getProperty("app")!!).resolve("assets/languages/ur")
    private val content = Content { assets.resolve(it).readText() }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, teacher = false) }; tell(Telling(1, 100, 20f)) }
    private var asked by mutableStateOf<String?>(null)

    /** Stands where the test puts it, and runs to the end when told to. */
    private inner class Player : Playing {
        override var playing by mutableStateOf(false)
        override var position by mutableFloatStateOf(0f)
        override val failed = false
        var from by mutableFloatStateOf(0f); var to = 0f; private var clip by mutableStateOf(""); private var end = {}
        override fun on(clip: Clip) = this.clip == clip.id
        override fun on(clip: Clip, from: Float) = on(clip) && this.from == from
        override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) { this.clip = clip.id; this.from = from; this.to = to; position = from; end = onEnd; playing = true }
        override fun stop() { playing = false }
        fun finish() { playing = false; position = to; end() }
    }
    private inner class Tape(private val works: Boolean) : Recording {
        val files = mutableStateMapOf("day/1" to "me")
        override var recording by mutableStateOf(false)
        override var playing by mutableStateOf<String?>(null)
        override val failed = null
        private var name = ""
        override fun has(name: String) = name in files
        override fun path(name: String) = name
        override fun keep(from: String, to: String, copy: Boolean): Boolean { files[to] = files[from] ?: return false; if (!copy) files.remove(from); return true }
        override fun tidy(names: Set<String>) { files.keys.retainAll(names) }
        override fun delete(name: String) { files.remove(name) }
        override fun record(name: String): Boolean { if (works) { this.name = name; recording = true }; return works }
        override fun stopRecording(): Boolean { if (!recording) return false; recording = false; files[name] = "helper"; return true }
        override fun play(name: String) { playing = name }
        override fun stop() { stopRecording(); playing = null }
    }
    private val p = Player()
    private lateinit var tape: Tape

    private fun open(route: String, works: Boolean = true) {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined; tape = Tape(works)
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
                Env(content, store, Mute, Deaf, tape, p, NoDownloads, Packs(File("build/no-packs-sentences").toOkioPath()) { throw okio.IOException("offline") }, NoPost, phone,
                    lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }, { it() }, back)
            }
        }
        go(route)
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun button(text: String) = ui.onAllNodes(hasText(text) and hasClickAction()).onLast()
    private fun tap(text: String) { button(text).assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String, part: Boolean = false) = ui.onAllNodesWithText(text, substring = part).fetchSemanticsNodes().isNotEmpty()
    private fun at(second: Float) { p.position = second; ui.waitForIdle() }
    private fun write(tag: String, text: String) { ui.onNodeWithTag(tag).performTextReplacement(text); ui.waitForIdle() }
    private val one get() = store.told.getValue(1)

    @Test fun aHelperPutsTheirVersionBesideEachSentence() {
        open(Sentences.PAGE); tap("How was your day? Tell me from the beginning."); tap("Listen from the start"); assertEquals(0f, p.from); button("The sentence ends here").assertIsNotEnabled()
        at(4f); tap("The sentence ends here"); assertFalse(p.playing); assertTrue(shows("Do people here say it like that?")); tap("Hear it again"); assertEquals(0f to 4f, p.from to p.to)
        tap("Yes, just like that"); assertEquals(4f, one.far); assertTrue(one.said.isEmpty()); assertTrue(p.playing, "straight on to the next"); assertEquals(3.5f, p.from)
        // Stopped too soon: it is still the same sentence.
        at(7f); tap("The sentence ends here"); tap("The sentence goes on"); assertEquals(6.5f, p.from); at(9f); tap("The sentence ends here"); tap("They'd say it another way")
        button("Keep it").assertIsNotEnabled(); tap("Hear what I said"); assertEquals(3.5f to 9f, p.from to p.to)
        tap("Record your helper"); assertFalse(p.playing); tap("Stop recording"); tap("Hear how they say it"); assertEquals("theirs", tape.playing); write("mine", "main khaana khaaya"); write("theirs", "maine khaana khaaya"); tap("Keep it")
        val x = one.said.single(); assertEquals("day/1-1", Sentences.file(one, x)); assertEquals("helper", tape.files["day/1-1"]); assertFalse("theirs" in tape.files); assertTrue(x.next); assertEquals(3.5f to 9f, x.from to x.to); assertFalse(p.playing, "time to talk about it")
        assertTrue(shows("maine khaana khaaya")); assertFalse(shows("This keeps coming up")); tap("Hear how they say it"); assertEquals("day/1-1", tape.playing)
        tap("Go on listening"); assertNull(tape.playing); assertEquals(8.5f, p.from); p.finish(); ui.waitForIdle(); tap("They'd say it another way"); write("mine", "main use dekha"); write("theirs", "maine use dekha"); tap("Keep it")
        assertTrue(shows("That's the whole recording.")); assertTrue(shows("This keeps coming up")); assertTrue(shows("2 times so far. Hear how people use it."))
        tap("Tell it again"); assertTrue(shows("This time, say it like this")); assertTrue(shows("maine use dekha")); assertTrue(shows("Hear how they say it"))
    }

    @Test fun whatComesUpOftenOpensItsForm() {
        store.tell(Sentences.put(Sentences.put(one, Sentence(1, 0f, 5f, 100, "", "maine dekha")), Sentence(2, 5f, 19.8f, 100, "", "usne kaha"))); open("${Sentences.PAGE}:1")
        tap(content.real.forms.first { it.id == "ne" }.title.en); assertFalse(shows("This keeps coming up")); assertFalse(shows("That's the whole recording."))
    }

    @Test fun withoutAMicrophoneItCanBeWritten() {
        open("told:1", works = false); tap("Go through it"); tap("Listen from the start"); at(3f); tap("The sentence ends here"); tap("They'd say it another way")
        tap("Record your helper"); assertTrue(shows("Nothing was recorded.", part = true)); write("theirs", "bas theek hoon"); tap("Keep it"); assertEquals("bas theek hoon", one.said.single().theirs); assertEquals(0f, one.said.single().voice); assertFalse(shows("Hear how they say it"))
        tap("Write it down"); write("why", "shorter"); tap("Keep it"); assertEquals("shorter", one.said.single().why); assertTrue(shows("shorter")); assertEquals(3f, one.far)
        tap("Say it like this next time"); assertFalse(one.said.single().next)
        ui.onNodeWithContentDescription("Remove").performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); assertTrue(one.said.isEmpty()); assertEquals(3f, one.far)
    }

    @Test fun theHelpersVoiceGoesWithTheRecording() {
        store.tell(Sentences.put(one, Sentence(1, 0f, 5f, 100, voice = 2f))); open("told:1"); tape.files["day/1-1"] = "helper"; tape.files["day/2"] = "other"
        assertTrue(shows("How your helper says it is kept beside what you said.")); tap("Delete this recording"); tap("Delete"); assertEquals(setOf("day/2"), tape.files.keys.toSet()); assertTrue(store.told.isEmpty())
    }

    @Test fun aRecordingThatIsGoneCanStillBeRead() {
        store.tell(Sentences.put(one, Sentence(1, 0f, 5f, 100, "x y", "y x", voice = 2f))); open("${Sentences.PAGE}:1"); tape.files.clear(); ui.waitForIdle()
        assertTrue(shows("This recording isn't on the phone any more.")); assertTrue(shows("y x")); assertFalse(shows("Hear how they say it")); assertFalse(shows("Hear what I said"))
        go(Sentences.PAGE); assertTrue(shows("First record yourself telling something."))
    }
}
