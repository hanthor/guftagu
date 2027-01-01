package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** A journal written to a real person, shown or sent to them only by the learner, with room for their answer. */
class WritingScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 100L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 4, readsHi = true, teacher = false) } }
    private var saved = ""
    private val people = People()
    private val journal = MyJournal { saved = it }
    private val sent = mutableListOf<String>()
    private val phone = object : Phone by FakePhone() { override fun share(text: String) = sent.add(text) }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)

    private fun env(back: () -> Unit = {}) = Env(language.content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, NoPost, phone, language.dictionary, { it() }, back, people = people, journal = journal)
    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { env(it) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String) { ui.onAllNodes(hasText(text) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "writing-$name.png")) }

    private fun type(tag: String, text: String) { ui.onNodeWithTag(tag).performTextInput(text); ui.waitForIdle() }

    @Test fun aPageIsWrittenShownAndAnswered() {
        people.keep(Met(0, 90, "Nida")); mount(); go(Writing.PAGE); assertTrue(shows("Nobody sees a page unless you show it or send it.")); shot("empty"); tap("Write a page"); ui.onNodeWithText("Keep this page").assertIsNotEnabled()
        val idea = Writing.ideas[0]; assertTrue(shows(idea.todo.en)); shot("new"); tap("Nida"); tap("हिन्दी"); tap("Begin with this"); assertEquals(idea.begin.hi + " ", journal.draft.text); assertFalse(shows(idea.todo.en), "the idea makes room")
        type("write-text", "मैंने gaya"); ui.waitUntil(20_000) { shows("गया") }; shot("letters"); tap("गया"); assertEquals(idea.begin.hi + " मैंने गया ", journal.draft.text); tap("Add this question"); assertTrue(journal.draft.text.endsWith(idea.ask.hi + " ")); shot("written")
        // Leaving loses nothing.
        go("asking"); go(Writing.PAGE); tap("Carry on writing"); ui.onNodeWithText("Keep this page").assertIsEnabled(); tap("Keep this page"); val p = journal.all.single(); assertEquals("Nida", p.to); assertTrue(shows("To Nida")); assertNull(p.shown); assertTrue(sent.isEmpty()); shot("page")
        tap("Change it"); ui.onNodeWithTag("write-text").performTextReplacement("मैं बाज़ार गया। आप कैसी हैं?"); tap("Keep this page"); assertEquals("मैं बाज़ार गया। आप कैसी हैं?", journal.all.single().text); assertTrue(shows("To Nida")); val page = journal.all.single().text
        // What they see has this page alone, in their language, and in either script.
        tap("Show it to them"); assertEquals(100, journal.of(p.id)!!.shown); assertTrue(shows(Writing.reader.hi)); assertTrue(shows(Writing.theirs.hi)); shot("reader"); tap("اردو"); ui.waitForIdle(); assertTrue(shows("بازار")); assertTrue(shows(Writing.better.ur)); assertTrue(shows("a word may be spelled wrong")); shot("reader-urdu"); tap("हिन्दी"); assertTrue(shows(page))
        type("read-answer", "अच्छा! क्या ख़रीदा?"); type("read-better", "मैं बाज़ार गया था।"); shot("answering"); tap("Done"); assertEquals("अच्छा! क्या ख़रीदा?", journal.of(p.id)!!.answer); assertTrue(shows("How they'd write it")); assertFalse(shows("Change it")); shot("answered")
        ui.onAllNodesWithText("Look at it word by word").onFirst().performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle(); assertTrue(shows("Tap any word to see what it means")); shot("words"); tap("Share"); assertEquals(listOf(page), sent)
        assertEquals(journal.all, MyJournal(saved).all); assertFalse("Nida" in store.export() || "बाज़ार" in store.export(), "not in what a backup takes"); assertTrue(Writing.PAGE in store.finished)
        tap("Write back to them"); assertEquals("Nida", journal.draft.who); assertTrue(shows(Writing.ideas[1].todo.en)); go("asking"); go(Writing.PAGE); assertTrue(shows("They've answered")); shot("list")
        go("${Writing.ONE}:${p.id}"); tap("Remove this page"); assertEquals(1, journal.all.size, "asked first"); tap("Tap again to remove it"); assertTrue(journal.all.isEmpty())
    }

    @Test fun anAnswerThatCameAnotherWayIsPutIn() {
        for ((who, text) in listOf("Nida" to "آج بارش ہوئی۔", "Salim" to "میرا دن اچھا رہا۔")) { journal.draft(Draft(who, text)); journal.keep(99) }
        mount(); go(Writing.PAGE); tap("Salim"); assertFalse(shows("آج بارش")); tap("Everyone"); tap("آج بارش ہوئی۔"); ui.onNodeWithText("Keep their answer").assertIsNotEnabled(); type("write-answer", "یہاں بھی!"); tap("Keep their answer"); assertEquals(100, journal.of(1)!!.answered); assertTrue(shows("یہاں بھی!")); assertFalse(shows("How they'd write it"))
        tap("Change their answer"); ui.onNodeWithTag("write-answer").performTextClearance(); tap("Keep their answer"); assertNull(journal.of(1)!!.answered)
    }

    @Test fun aTabletHasRoomForIt() { size = 1280 to 800; journal.draft(Draft("Nida", "آج بارش ہوئی۔")); journal.keep(99); journal.answer(1, "یہاں بھی!", "آج بہت بارش ہوئی۔", 100); mount(); go("${Writing.ONE}:1"); assertTrue(shows("یہاں بھی!")); shot("tablet") }
}
