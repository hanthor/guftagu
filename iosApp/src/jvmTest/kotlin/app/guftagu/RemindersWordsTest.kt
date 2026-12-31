package app.guftagu

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/** What the iPhone's reminders page says, read from its source, since the screen itself only compiles for an iPhone. */
class RemindersWordsTest {
    private val page = File("src/iosMain/kotlin/app/guftagu/RemindersScreen.kt").readText()

    /** The iPhone's daily reminder is a title and a line of text, with nothing to press. */
    @Test fun `the daily reminder promises no buttons`() {
        val said = assertNotNull(Regex("Kind\\(\"Daily reminder\", \"([^\"]+)\"").find(page)).groupValues[1]
        assertFalse("button" in said, said)
        val words = File("../app/src/main/assets/languages/ur/urdu.txt").readLines()
        assertNotNull(words.find { it.startsWith("$said | ") }, "no Urdu and Hindi for: $said")
    }
}
