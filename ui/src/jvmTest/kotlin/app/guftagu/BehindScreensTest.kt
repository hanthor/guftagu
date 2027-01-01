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

/** Talking over what really went on in a recording, and what is kept to ask a friend. */
class BehindScreensTest {
    @get:Rule val ui = createComposeRule()

    private val app = File(System.getProperty("app")!!)
    private val language = LanguageFolder { app.resolve("assets/languages/ur/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily(Font(app.resolve("res/font/mukta.ttf"))))
    private val packs = Packs(java.nio.file.Files.createTempDirectory("packs").toFile().toOkioPath()) { throw okio.IOException("offline") }
    private var today = 100L
    private val store = Store(null, { today }) {}.apply { update { it.copy(welcomed = true, level = 4, teacher = false, phase = 5) } }
    private val clip = language.content.clips.first { it.roles.size > 1 }
    private var asked by mutableStateOf<String?>(null)
    private var size by mutableStateOf(400 to 860)
    /** A player whose place the test sets. */
    private val player = object : Playing {
        override var playing by mutableStateOf(false); override var position by mutableFloatStateOf(0f); override val failed = false
        var what by mutableStateOf("" to 0f); var to = 0f
        override fun on(clip: Clip) = what.first == clip.id
        override fun on(clip: Clip, from: Float) = what == clip.id to from
        override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) { what = clip.id to from; position = from; this.to = to; playing = true }
        override fun stop() { playing = false }
    }

    private fun mount() {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        ui.setContent { CompositionLocalProvider(LocalDensity provides Density(.75f)) { Box(contentAlignment = Alignment.TopStart) { Box(Modifier.requiredSize(size.first.dp, size.second.dp)) {
            Practice(language.words, fonts, asked, { asked = null }, null) { back -> Env(language.content, store, Mute, Deaf, NoTape, player, NoDownloads, packs, NoPost, FakePhone(), language.dictionary, { it() }, back) }
        } } } }
        ui.waitForIdle()
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun tap(text: String, n: Int = 0) { ui.onAllNodes(hasText(text) and hasClickAction())[n].performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String) = ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun shot(name: String) = System.getProperty("shots")?.let { dir -> File(dir).mkdirs()
        val w = (size.first * .75f).toInt(); val h = (size.second * .75f).toInt()
        javax.imageio.ImageIO.write(ui.onRoot().captureToImage().toAwtImage().let { it.getSubimage(0, 0, minOf(w, it.width), minOf(h, it.height)) }, "png", File(dir, "behind-$name.png")) }
    private fun asks(kind: BehindKind, side: BehindSide) = Behind.asks(kind, side).map { it.line.en }

    @Test fun aConversationIsTalkedOverAndAFriendExplainsTheRest() {
        mount(); go(Behind.PAGE); assertTrue(shows("Once you've heard a recording")); store.finish("clip:${clip.id}"); ui.waitForIdle(); assertFalse(shows("Once you've heard a recording")); shot("start")
        go(Behind.key(clip.id)); asks(BehindKind.TALK, BehindSide.WHO).forEach { assertTrue(shows(it), it) }; shot("talk")
        tap("A speech"); asks(BehindKind.SPEECH, BehindSide.WHO).forEach { assertTrue(shows(it), it) }; tap("A conversation")
        tap("Ask a friend"); assertEquals("t_who", store.toAsk.values.single().ask); tap("Ask a friend"); assertTrue(store.toAsk.isEmpty(), "a second tap takes it off"); tap("Ask a friend")
        player.play(clip, 0f, clip.seconds, false) {}; player.position = 7f; ui.waitForIdle(); tap("Ask a friend about this place"); assertEquals(7f, store.toAsk.getValue(2).at)
        for (s in BehindSide.entries.drop(1)) { tap("Next"); asks(BehindKind.TALK, s).forEach { assertTrue(shows(it), it) } }
        ui.onNode(hasSetTextAction()).performTextInput("why does everyone laugh?"); tap("Add it"); assertEquals("why does everyone laugh?", store.toAsk.getValue(3).note); shot("last")
        tap("We've talked it over"); assertTrue(Behind.key(clip.id) in store.finished)

        // Nothing comes up on the same day. On the next, Today does.
        go(Behind.ASK); assertTrue(shows("Nobody has explained it yet")); shot("list")
        today++; go("${Behind.ASK}:2"); assertTrue(shows("Something they said at 0:07")); assertTrue(shows("Play them this place")); tap("Play"); assertEquals(1f to 10f, player.what.second to player.to); shot("one")
        ui.onAllNodes(hasSetTextAction())[1].performTextInput("They're teasing him"); tap("Add it"); assertEquals(listOf(FriendSaid(101, "They're teasing him")), store.toAsk.getValue(2).said); assertTrue(shows("Ask somebody else too"))
        tap("It's clear now"); assertTrue(store.toAsk.getValue(2).clear); assertFalse(shows("Ways to ask")); shot("clear"); tap("Remove"); assertEquals(3, store.toAsk.size, "asked first"); tap("Tap again to remove it"); assertEquals(setOf(1, 3), store.toAsk.keys.toSet())
    }

    @Test fun todayBringsItUpAgain() {
        Behind.keep(store, clip.id, "t_who"); mount(); assertFalse(shows("Who are these people")); today++; store.finish("clip:${clip.id}"); go(Behind.PAGE); ui.runOnIdle { asked = "asking" }; ui.waitForIdle()
        ui.runOnIdle { }; assertEquals(1, Behind.today(store)?.id)
    }

    @Test fun aFilmIsTalkedOverByItsName() {
        mount(); go(Behind.key("story")); asks(BehindKind.STORY, BehindSide.WHO).forEach { assertTrue(shows(it), it) }; ui.onNodeWithText("Ask a friend about this place").assertDoesNotExist()
        ui.onNode(hasSetTextAction()).performTextInput("Piku"); tap("Ask a friend"); store.toAsk.values.single().let { assertEquals("" to "Piku", it.recording to it.note) }; shot("film")
        go("${Behind.ASK}:1"); assertTrue(shows("From: Piku"))
    }

    @Test fun aRecordingLeadsHereFromTheFourthLevel() {
        mount(); go(Behind.key("gone")); assertFalse(shows("Who are they?"), "no such recording")
        Behind.keep(store, "gone", "t_who"); go("${Behind.ASK}:1"); assertTrue(shows("A recording that isn't here any more"))
    }

    @Test fun aTabletHasRoomForIt() { size = 1280 to 800; mount(); go(Behind.key(clip.id)); assertTrue(shows("Who are they?")); shot("tablet") }
}
