package app.guftagu

import kotlin.test.*

/** Whether a second language, with recordings and word help but no course, opens from the same code. Its files, in resources, are made up. */
class RecordingsOnlyTest {
    /** Throws for a file that isn't there, as the phones' readers do. */
    private fun read(name: String) = javaClass.getResource("/${Language.folder("bn")}/$name")?.readText() ?: error("no $name")
    private val content = Content(::read)

    private val clip = content.clips.single()
    private val line = clip.segments.single().line
    private val dictionary by lazy { Dictionary(read("dictionary/words.tsv")) }

    @Test fun itsRecordingsLoad() {
        assertEquals("t1", clip.id)
        assertEquals("", line.hi)
        // Word times go by the Devanagari words, so without any a line lights up whole.
        assertEquals("", clip.segments.single().beats)
        assertEquals(Pace(2.5f, 1), content.pace["t1"])
        assertEquals(emptySet(), content.doubts)
    }

    @Test fun itsWordsAreSplitAndLevelled() {
        assertEquals(listOf("এটা", "বড়", "পরীক্ষা"), Content.words(line.ur))
        // The letter written as one character or as two is the same word.
        assertEquals(Content.words("বড়"), Content.words("ব\u09DC"))
        // A joiner inside a word doesn't cut it.
        assertEquals(listOf("র\u09CDযা"), Content.words("র\u200D\u09CDযা"))
        assertEquals(3, clip.need(content.common))
    }

    @Test fun tappingAWordFindsItsMeaning() {
        val word = Follow.cut(line, line.ur.indexOf("পরীক্ষা") until line.ur.length)
        assertEquals(Line("পরীক্ষা", "", "porikkha", ""), word)
        val meaning = Meanings.of(word, line, content, Words(""), dictionary = dictionary)
        assertEquals("test", meaning.found?.part?.senses?.single()?.text)
    }

    @Test fun theDictionaryFindsItsScript() {
        listOf("পরীক্ষা", "পরীক্ষা।", "পরী", "পরীক্ষার").forEach { assertEquals("পরীক্ষা", dictionary.search(it).first().found.head.line.ur, it) }
        assertEquals("বড়", dictionary.search("ব\u09DC").first().found.head.line.ur)
        assertEquals(listOf("পরীক্ষা"), dictionary.same(dictionary.search("বড়").first().found.head).map { it.line.ur })
    }

    @Test fun searchFindsItsScript() {
        val search = Search.clips(content.clips)
        listOf("পরীক্ষা", "পরী", "ব\u09DC পরীক্ষা").forEach { typed ->
            val found = search.find(typed).single()
            assertEquals(0, found.at, typed)
            assertTrue(found.mark != null, typed)
        }
        // The dictionary's forms of a word find it too.
        val forms = dictionary.forms(dictionary.search("পরীক্ষা").first().found)
        assertEquals("পরীক্ষা", line.ur.substring(search.find("meaning", listOf(forms)).single().mark!!).trim('।'))
    }

    @Test fun itHasNoCourse() {
        assertFalse(content.language.course)
        assertEquals(emptyList(), content.course)
        assertEquals(emptyList(), content.decks)
        assertEquals(emptyList(), content.dialogues)
        assertEquals(emptyList(), content.allStories)
        assertEquals(emptyList(), content.books)
        assertEquals(emptyList(), content.shows)
        assertEquals(emptyMap(), content.phrases)
        assertEquals(emptyMap(), content.teacher)
        assertTrue(content.lessons.values.all { it.isEmpty() })
    }

    /** Urdu and Hindi has a course, so every one of its files must be there. */
    @Test fun aLanguageWithACourseStillNeedsEveryFile() {
        val missing = assertFailsWith<IllegalStateException> { Content { if (it == "course.txt") error("no $it") else testFiles.getValue(it) } }
        assertEquals("no course.txt", missing.message)
    }

    /** Lessons are read only for the scripts the settings list, so the other script's file isn't needed. */
    @Test fun aCourseInOneScriptLoadsOnlyItsLessons() {
        mapOf(Script.DEVANAGARI to "script.txt", Script.NASTALIQ to "devanagari.txt").forEach { (script, other) ->
            val settings = testFiles.getValue("language.txt").replace("scripts | script | deva", "scripts | ${script.id}")
            val lessons = Content { if (it == other) error("no $it") else if (it == "language.txt") settings else testFiles.getValue(it) }.lessons
            assertEquals(setOf(script), lessons.filterValues { it.isNotEmpty() }.keys)
        }
    }
}
