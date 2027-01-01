package app.guftagu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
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
class RateScreenTest {
    private val app = File(System.getProperty("app"))
    private val font = { name: String -> app.resolve("res/font/$name.ttf") }
    private val fonts = Fonts(FontFamily(Font(font("noto_nastaliq"))), FontFamily(Font(font("mukta")), Font(font("mukta_bold"), FontWeight.Bold)))
    private val content = Content { app.resolve("assets/languages/ur/$it").readText() }
    private val words = Words(app.resolve("assets/languages/ur/urdu.txt").readText())
    private var day = 20810L
    private val store = Store(null, { day }) {}.apply { update { it.copy(level = 2, welcomed = true) } }
    private var sends = 0
    private val post = object : Posting {
        override val votes = Votes(null) {}
        override val open = true
        override fun yes() {}
        override fun no() {}
        override fun forget() {}
        override fun sendRatings() { sends++ }
    }
    private val env = Env(content, store, Mute, Deaf, NoTape, NoClips, NoDownloads, Packs(File("build/no-packs").toOkioPath()) { throw okio.IOException("offline") }, post, FakePhone(),
        lazy { Dictionary(app.resolve("assets/languages/ur/dictionary/words.tsv").readText()) }, { it() }, {})
    private val yesNo = "P1-10:yesno"

    private fun ComposeUiTest.show(scale: Float = 1f, activity: String? = null, scrolls: Boolean = false, screen: @Composable () -> Unit) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, scale), LocalTongue provides Tongue(words, env.settings.urduOnly, env.settings.appInHi, env.settings.hindiFirst), LocalActivity provides activity) {
            GuftaguTheme(fonts, dark = false) { Box(Modifier.requiredSize(360.dp, 640.dp)) { Surface(color = MaterialTheme.colorScheme.background) { Column(Modifier.then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)) { screen() } } } }
        }
    }
    private fun ComposeUiTest.tap(text: String, n: Int = 0) { onAllNodes(hasText(text) and hasClickAction())[n].performScrollTo().performSemanticsAction(SemanticsActions.OnClick); waitForIdle() }

    @Test fun `a vote is one tap, and only a wish for change asks why`() = runComposeUiTest {
        var open by mutableStateOf(true); show(scale = 1.5f) { if (open) RateScreen(env) }
        val first = Road.activities.first { it.phase == env.settings.effectivePhase }.id
        tap("Keep it"); assertEquals(Rating(Verdict.KEEP), post.votes.ratings.given[first]); onAllNodesWithText("What's wrong with it? (optional)").assertCountEquals(0)
        tap("Improve it"); tap("Takes too long"); assertEquals(Rating(Verdict.IMPROVE, setOf(Flaw.LONG)), post.votes.ratings.given[first])
        tap("Improve it"); assertTrue(post.votes.ratings.given.isEmpty(), "the same again takes it back")
        val before = sends; tap("Level 6"); assertTrue(onAllNodesWithText("Making room in the week").fetchSemanticsNodes().isNotEmpty()); assertTrue(sends > before)
        open = false; waitForIdle(); assertFalse(post.votes.on)
    }

    @Test fun `today asks about what was done twice, and takes no for an answer`() {
        repeat(2) { store.finish(YesNo.KEY); day++ }
        runComposeUiTest { show(scrolls = true) { RateCard(env) }; onNodeWithText("Yes or no?").assertExists(); tap("Drop it"); onNodeWithText("Thank you. This helps us decide.").assertExists(); tap("Not interesting"); assertEquals(Rating(Verdict.DROP, setOf(Flaw.DULL)), post.votes.ratings.given[yesNo]) }
        repeat(2) { store.finish(Questions.KEY); day++ }; day += Ratings.REST
        runComposeUiTest { show(scrolls = true) { RateCard(env) }; tap("Not now"); onNodeWithText("Should we keep this activity?").assertDoesNotExist() }
        day += Ratings.REST; assertNull(post.votes.ratings.ask(Tally(content, emptyList(), store), day))
    }

    @Test fun `feedback from an activity's own page begins with the vote`() = runComposeUiTest {
        show(activity = Road.at("yesno")?.id) { FeedbackOverlay(env, FeedbackTarget("page", "yesno"), {}, {}) }
        tap("Drop it"); assertEquals(Rating(Verdict.DROP), post.votes.ratings.given[yesNo]); onAllNodesWithText("What's wrong with it? (optional)").assertCountEquals(0); onNode(hasText("Send") and hasClickAction()).assertIsNotEnabled()
    }
}
