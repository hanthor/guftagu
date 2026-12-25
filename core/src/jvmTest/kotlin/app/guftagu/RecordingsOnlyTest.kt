package app.guftagu

import kotlin.test.*

/** Whether a second language, with recordings and word help but no course, opens from the same code. Its files, in resources, are made up. */
class RecordingsOnlyTest {
    /** Throws for a file that isn't there, as the phones' readers do. */
    private fun read(name: String) = javaClass.getResource("/${Language.folder("bn")}/$name")?.readText() ?: error("no $name")
    private val content = Content(::read)

    @Test fun itsRecordingsLoad() {
        val clip = content.clips.single()
        assertEquals("t1", clip.id)
        assertTrue(clip.segments.single().beats.isNotEmpty())
        assertEquals(Pace(2.5f, 1), content.pace["t1"])
        assertEquals(mapOf("ہے" to 0, "آزمائش" to 1), content.common)
        assertEquals(emptySet(), content.doubts)
    }

    @Test fun itsWordHelpLoads() {
        val dictionary = Dictionary(read("dictionary/words.tsv"))
        val word = Line("آزمائش", "परीक्षा", "porikkha", "")
        val meaning = Meanings.of(word, content.clips.single().segments.single().line, content, Words(""), dictionary = dictionary)
        assertEquals("test", meaning.found?.part?.senses?.single()?.text)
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
