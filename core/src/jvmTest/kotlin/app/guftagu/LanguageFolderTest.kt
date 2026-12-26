package app.guftagu

import kotlin.test.*

/** What the phone apps open from a language's folder. */
class LanguageFolderTest {
    /** The made-up recordings-only language, which has no urdu.txt or hindi.txt. */
    private val bengali = LanguageFolder { name -> javaClass.getResource("/${Language.folder("bn")}/$name")?.readText() ?: error("no $name") }

    @Test fun aLanguageWithoutACourseOpensWithoutItsWords() {
        assertEquals("t1", bengali.content.clips.single().id)
        assertEquals("বড়", bengali.dictionary.value.search("বড়").first().found.head.line.ur)
        assertEquals("Progress", Tongue(bengali.words, urduOnly = true, devanagari = true).say("Progress"))
    }

    @Test fun aLanguageWithACourseNeedsItsWords() {
        val folder = LanguageFolder { if (it == "urdu.txt") error("no $it") else testFiles.getValue(it) }
        assertEquals("no urdu.txt", assertFailsWith<IllegalStateException> { folder.words }.message)
    }

    @Test fun nothingIsReadBeforeItIsAskedFor() {
        val read = mutableListOf<String>()
        val folder = LanguageFolder { read += it; testFiles.getValue(it) }
        assertEquals(emptyList(), read)
        folder.words
        assertEquals(listOf("urdu.txt", "hindi.txt"), read)
    }
}
