package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.*
import okio.Path.Companion.toOkioPath

/** Verifies single-tapping a word plays from that word's timestamp even with both scripts enabled, and long-press opens the word sheet. */
@OptIn(ExperimentalTestApi::class)
class TapWordPlaybackTest {
    private val app = File(System.getProperty("app"))
    private val font = { name: String -> app.resolve("res/font/$name.ttf") }
    private val fonts = Fonts(
        FontFamily(Font(font("noto_nastaliq"))),
        FontFamily(Font(font("mukta")), Font(font("mukta_bold"), FontWeight.Bold)),
    )
    private val content = Content { app.resolve("assets/languages/ur/$it").readText() }
    private val dictionary = lazy { Dictionary(app.resolve("assets/languages/ur/dictionary/words.tsv").readText()) }
    private val packs = Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }

    private class RecordingClips : Playing {
        val calls = mutableListOf<Triple<String, Float, Float>>()
        override val playing = false
        override val position = 0f
        override val failed = false
        override fun on(clip: Clip) = false
        override fun on(clip: Clip, from: Float) = false
        override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) {
            calls += Triple(clip.id, from, to)
        }
        override fun stop() {}
    }

    private fun SemanticsNodeInteraction.wordCenter(word: String): Offset {
        val layouts = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
        val layout = layouts.first()
        val text = layout.layoutInput.text.text
        val start = text.lastIndexOf(word)
        assertTrue(start >= 0, "word '$word' not found in '$text'")
        return layout.getBoundingBox(start + word.length / 2).center
    }

    @Test fun `single tap on a later word seeks past segment start with both scripts on and long press opens word sheet`() = runComposeUiTest {
        val clip = content.clips.first { c -> c.segments.any { it.beats.isNotEmpty() && it.line.hi.split(" ").size >= 5 } }
        val seg = clip.segments.first { it.beats.isNotEmpty() && it.line.hi.split(" ").size >= 5 }
        val store = Store(null, { 20810 }) {}
        store.update { Settings().copy(showHi = true, showUr = true, showRo = false, welcomed = true) }
        val recorder = RecordingClips()
        var opened = 0
        var panelClicked = 0
        var askedCount = 0
        val env = Env(content, store, Mute, Deaf, NoTape, recorder, NoDownloads, packs, NoPost, FakePhone(), dictionary, { it() }, {})

        setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(1f, 1f),
                LocalClips provides recorder,
                LocalSpeaker provides Mute,
                LocalAsk provides { askedCount++ },
            ) {
                GuftaguTheme(fonts, dark = false) {
                    Box(Modifier.requiredSize(360.dp, 600.dp)) {
                        SegmentText(
                            env = env,
                            clip = clip,
                            seg = seg,
                            english = false,
                            onOpen = { opened++ },
                            onClick = {
                                panelClicked++
                                recorder.play(clip, seg.start, seg.end)
                            },
                        )
                    }
                }
            }
        }
        waitForIdle()

        val lastHiWord = seg.line.hi.split(" ").last { it.isNotBlank() }.trimEnd('।', '.', '?', '!', ',')
        val hiNode = onNodeWithText(seg.line.hi, useUnmergedTree = true)
        val hiPos = hiNode.wordCenter(lastHiWord)
        hiNode.performTouchInput { click(hiPos) }
        waitForIdle()
        assertEquals(1, recorder.calls.size, "calls=${recorder.calls}, panelClicked=$panelClicked, opened=$opened")
        assertEquals(0, panelClicked, "consumed word tap should not fire enclosing Panel onClick")
        assertEquals(1, opened, "word tap should still invoke onOpen")
        assertEquals(0, askedCount, "short tap should not trigger long-press ask")
        assertTrue(recorder.calls[0].second > seg.start, "expected startAt > ${seg.start}, got ${recorder.calls[0].second}")
        assertEquals(seg.end, recorder.calls[0].third)

        // Single tap on the last content word in Nastaliq.
        recorder.calls.clear()
        val lastUrWord = seg.line.ur.split(" ").last { it.isNotBlank() }.trimEnd('۔', '،', '؟', '.', '!')
        val urNode = onNodeWithText(seg.line.ur, useUnmergedTree = true)
        val urPos = urNode.wordCenter(lastUrWord)
        urNode.performTouchInput { click(urPos) }
        waitForIdle()
        assertEquals(1, recorder.calls.size, "calls=${recorder.calls}, panelClicked=$panelClicked")
        assertEquals(0, panelClicked, "consumed Nastaliq word tap should not fire enclosing Panel onClick")
        assertEquals(0, askedCount, "short Nastaliq tap should not trigger long-press ask")
        assertTrue(recorder.calls[0].second > seg.start, "expected Nastaliq startAt > ${seg.start}, got ${recorder.calls[0].second}")

        // Long press on a word opens the word sheet without playing or clicking the panel.
        recorder.calls.clear()
        hiNode.performTouchInput { longClick(hiPos) }
        waitForIdle()
        assertEquals(1, askedCount, "long press should trigger LocalAsk")
        assertEquals(0, panelClicked, "long press should not fire enclosing Panel onClick")
        assertTrue(recorder.calls.isEmpty(), "long press should not trigger playback")
    }
}
