package app.guftagu

import androidx.compose.ui.test.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import java.io.File
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class AppTest {
    private val app = File(System.getProperty("app"))
    private val content = Content { app.resolve("assets/$it").readText() }
    private val fonts = Fonts(FontFamily(Font(app.resolve("res/font/noto_nastaliq.ttf"))), FontFamily.Default)

    private fun shows(day: Long, phrase: Phrase) = runComposeUiTest {
        setContent { App(content, day, fonts) }
        phrase.line.forSpeaker(false).run { listOf(ur, hi, ro, en) }.forEach { onNodeWithText(it).assertIsDisplayed() }
    }

    @Test fun `it opens on a phrase in every script`() = shows(0, content.decks.first().phrases.first())
    @Test fun `the next day brings the next phrase`() = shows(1, content.decks.first().phrases[1])
    @Test fun `after the last phrase it starts again`() = shows(content.decks.sumOf { it.phrases.size }.toLong(), content.decks.first().phrases.first())
}
