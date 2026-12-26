package app.guftagu

import java.io.File
import kotlin.test.*

/** Whether a language's settings file says what the code does. */
class LanguageTest {
    private val root = File("").absoluteFile.let { if (File(it, "iosApp").exists()) it else it.parentFile }
    private val folder = File(root, "app/src/main/assets/${Language.folder()}")
    private val language = Language.parse(File(folder, "language.txt").readText())

    @Test fun itsScriptsAreTheOnesTaught() {
        assertEquals("Urdu and Hindi", language.name)
        assertTrue(language.course)
        assertEquals(Script.entries.map { it.id }.toSet(), language.scripts.toSet())
        assertEquals(Script.entries.toSet(), Content { File(folder, it).readText() }.lessons.filterValues { it.isNotEmpty() }.keys)
    }

    @Test fun itsVoicesAreTheOnesAskedFor() {
        assertEquals(listOf("ur-IN", "ur-PK", "hi-IN"), language.voices)
        assertEquals("ur-IN", hearing(language.voices))
        assertEquals("hi-IN", hearing(language.voices - "ur-IN"))
        language.voices.forEach { assertNotEquals(Voice.NONE, Cast(listOf(PhoneVoice("v", it, null, 1)), false).voice, it) }
    }

    @Test fun itsPlacesAreThoseOfThePacks() {
        val titles = Regex("\"title\": *\"([^\"]+)\"").findAll(File(root, "library/catalog.json").readText()).map { it.groupValues[1] }.toSet()
        assertEquals(titles, language.places.toSet())
    }

    @Test fun itsCreditsAreReadWhereItHasThem() {
        val text = File(root, "core/src/jvmTest/resources/languages/bn/language.txt").readText()
        val bn = Language.parse(text)
        assertEquals(Source("Test data: made-up recordings credit.", "https://example.org/recordings", "https://example.org/recordings-licence"), bn.recordings)
        assertEquals(Source("Test data: made-up word help credit.", "https://example.org/words", "https://example.org/words-licence"), bn.words)
        val without = Language.parse(text.lines().filterNot { "credit |" in it }.joinToString("\n"))
        assertNull(without.recordings); assertNull(without.words)
        assertNull(language.recordings); assertNull(language.words)
    }

    /** A file left beside the languages is one the app no longer finds. */
    @Test fun everyContentFileIsInALanguagesFolder() = assertEquals(listOf("languages"), File(root, "app/src/main/assets").list().orEmpty().toList())
}
