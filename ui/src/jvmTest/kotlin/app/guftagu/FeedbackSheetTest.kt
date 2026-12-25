package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.test.*
import okio.Path.Companion.toOkioPath

@OptIn(ExperimentalTestApi::class)
class FeedbackSheetTest {
    private val app = File(System.getProperty("app"))
    private val font = { name: String -> app.resolve("res/font/$name.ttf") }
    private val fonts = Fonts(FontFamily(Font(font("noto_nastaliq"))), FontFamily(Font(font("mukta")), Font(font("mukta_bold"), FontWeight.Bold)))
    private val content = Content { app.resolve("assets/languages/ur/$it").readText() }
    private val words = Words(app.resolve("assets/languages/ur/urdu.txt").readText())
    private val phone = FakePhone()
    private val packs = Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }

    private fun makeEnv(post: Posting, store: Store = Store(null, { 20810 }) {}.apply { update { it.copy(level = 2, phase = 3, spectrum = 1, welcomed = true) } }) =
        Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, packs, post, phone,
            lazy { Dictionary(app.resolve("assets/languages/ur/dictionary/words.tsv").readText()) }, { it() }, {})

    private fun fakePost(open: Boolean = true, captured: MutableList<FeedbackNote> = mutableListOf()) = object : Posting {
        override val votes = Votes(null) {}
        override val open = open
        override fun yes() {}
        override fun no() {}
        override fun forget() {}
        override fun sendFeedback(note: FeedbackNote): Boolean {
            captured += note
            return true
        }
    }

    private fun ComposeUiTest.show(
        env: Env,
        feedbackTarget: FeedbackTarget? = null,
        scale: Float = 1f,
        screen: @Composable () -> Unit,
    ) = setContent {
        val tongue = Tongue(words, env.settings.urduOnly, env.settings.appInHi, env.settings.hindiFirst)
        CompositionLocalProvider(
            LocalDensity provides Density(1f, scale),
            LocalTongue provides tongue,
            LocalFeedbackTarget provides feedbackTarget,
        ) {
            GuftaguTheme(fonts, dark = false) {
                Box(Modifier.requiredSize(360.dp, 640.dp).testTag("screen")) {
                    Surface(color = MaterialTheme.colorScheme.background) { screen() }
                }
            }
        }
    }

    @Test fun `feedback button appears on public content and hides on private clips or when closed`() {
        val book = content.books.first()
        val openEnv = makeEnv(fakePost(open = true))
        val closedEnv = makeEnv(fakePost(open = false))
        val privateClip = content.clips.first().copy(id = "private_story_1", private = true)
        val asked = Asked(Line("پانی", "पानी", "paani", "water"), Line("پانی لاؤ", "पानी लाओ", "paani laao", "bring water"))

        runComposeUiTest {
            show(openEnv, FeedbackNote.targetForRoute("book:${book.id}")) { BookScreen(openEnv, book) {} }
            onNodeWithContentDescription("Send feedback").assertIsDisplayed()
        }
        runComposeUiTest {
            show(openEnv, null) { WordPage(openEnv, asked) {} }
            onNodeWithContentDescription("Send feedback").assertIsDisplayed()
        }
        runComposeUiTest {
            show(openEnv, FeedbackNote.targetForRoute("clip:${privateClip.id}")) { ClipScreen(openEnv, privateClip) }
            onNodeWithContentDescription("Send feedback").assertDoesNotExist()
        }
        runComposeUiTest {
            show(closedEnv, FeedbackNote.targetForRoute("book:${book.id}")) { BookScreen(closedEnv, book) {} }
            onNodeWithContentDescription("Send feedback").assertDoesNotExist()
        }
    }

    @Test fun `selecting tags and free-form note dispatches exact FeedbackNote at 360dp and 1_5x`() {
        val captured = mutableListOf<FeedbackNote>()
        val env = makeEnv(fakePost(open = true, captured = captured))
        val book = content.books.first()

        runComposeUiTest {
            assertFalse(env.post.votes.on)
            show(env, FeedbackNote.targetForRoute("book:${book.id}"), scale = 1.5f) { BookScreen(env, book) {} }
            onNodeWithContentDescription("Send feedback").performClick()
            waitForIdle()
            onNodeWithText("Send feedback").assertIsDisplayed()
            onNode(hasText("Send") and hasClickAction()).assertIsNotEnabled()

            onNode(hasText("Wrong word or script") and hasClickAction()).performScrollTo().performClick()
            onNode(hasText("Suggestion") and hasClickAction()).performScrollTo().performClick()
            onNode(hasSetTextAction()).performScrollTo().performTextInput("Second page reads oddly")
            waitForIdle()

            onNode(hasText("Send") and hasClickAction()).assertIsEnabled().performClick()
            waitForIdle()

            assertFalse(env.post.votes.on)
            assertEquals(1, captured.size)
            val sent = captured.single()
            assertEquals("book", sent.kind)
            assertEquals(book.id, sent.target)
            assertEquals(listOf("wrong_word", "idea"), sent.tags)
            assertEquals("Second page reads oddly", sent.note)
            assertEquals(3, sent.phase)
            assertEquals(1, sent.spectrum)
            assertEquals("en", sent.app)
            assertEquals("android", sent.surface)
            onNodeWithText("Thanks — your feedback was sent.").assertIsDisplayed()
        }
    }
}
