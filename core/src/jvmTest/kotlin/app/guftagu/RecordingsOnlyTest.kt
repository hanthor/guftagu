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

    /** A dictionary of [entries], each a Bengali headword, its roman, its other forms, and the words like it. */
    private fun written(vararg entries: List<String>) = Dictionary(entries.joinToString("\n") { (word, forms, same) -> "$word\t\tro\tn#$word~~$forms\t$same\t$same" })

    private fun said(text: String) = Line(text, "", "", "")

    @Test fun aHeadwordComesBeforeAnotherWordsForm() {
        val book = written(listOf("করা", "করে", ""), listOf("করে", "", ""))
        assertEquals("করে", book.find(said("করে"))?.head?.line?.ur)
        assertEquals(listOf("করে", "করা"), book.search("করে").map { it.found.head.line.ur })
    }

    @Test fun formsAreFoundHoweverTheyAreSpelled() {
        // ড়, ঢ় and য় as one character, a joiner, and the vowels o and au as two.
        val written = listOf("বা\u09DCির", "আষা\u09DD", "সম\u09DF", "র\u200D\u09CDযাব", "ভাল\u09C7\u09BE", "ন\u09C7\u09D7কা")
        val typed = listOf("বা\u09A1\u09BCির", "আষা\u09A2\u09BC", "সম\u09AF\u09BC", "র\u09CDযাব", "ভাল\u09CB", "ন\u09CCকা")
        written.zip(typed).forEach { (form, other) ->
            val book = written(listOf("শব্দ", form, ""))
            listOf(form, other).forEach {
                assertEquals("শব্দ", book.find(said(it))?.head?.line?.ur, it)
                assertEquals("শব্দ", book.search(it).firstOrNull()?.found?.head?.line?.ur, it)
            }
            val forms = book.forms(book.find(said("শব্দ"))!!)
            assertNotNull(forms.spot(said("এটা $other")), other)
            assertEquals(1, Search(listOf(Doc("d", emptyList(), listOf(said("এটা $other"))))).find("meaning", listOf(forms)).size, other)
        }
    }

    @Test fun headwordsAreNamedHoweverTheyAreSpelled() {
        listOf("ব\u09DC" to "ব\u09A1\u09BC", "ভাল\u09C7\u09BE" to "ভাল\u09CB").forEach { (one, two) ->
            listOf(one to two, two to one).forEach { (head, named) ->
                val book = written(listOf(head, "", ""), listOf("বিরাট", "", named))
                val other = book.find(said("বিরাট"))!!.head
                assertEquals(listOf(head), book.same(other).map { it.line.ur })
                assertEquals(listOf(head), book.near(other).map { it.line.ur })
                val found = book.find(said(head))!!.head
                assertEquals(found, book.named(found.id))
                assertEquals(head, book.named("$named|")?.line?.ur ?: head)
            }
        }
    }

    @Test fun commonWordsAreReadHoweverTheyAreSpelled() {
        val common = Content { if (it == "common.txt") "এটা\nব\u09DC\nভাল\u09C7\u09BE\nর\u200D\u09CDযাব\nভাল\u09CB\nন\u09C7\u09D7কা" else read(it) }.common
        assertEquals(mapOf("এটা" to 0, "ব\u09A1\u09BC" to 1, "ভাল\u09CB" to 2, "র\u09CDযাব" to 3, "ন\u09CCকা" to 4), common)
    }

    @Test fun vowelsWrittenAsTwoPartsAreTheSame() {
        listOf("ভাল\u09CB" to "ভাল\u09C7\u09BE", "ন\u09CCকা" to "ন\u09C7\u09D7কা").forEach { (one, two) ->
            assertEquals(Content.words(one), Content.words(two))
            assertEquals(Dictionary.urKey(one), Dictionary.urKey(two))
            listOf(one to two, two to one).forEach { (line, typed) ->
                assertNotNull(Search(listOf(Doc("d", emptyList(), listOf(said(line))))).find(typed).singleOrNull()?.mark, typed)
            }
        }
    }

    @Test fun twoWordsFindTheFirst() {
        val book = written(listOf("করা", "", ""), listOf("করে", "", ""))
        assertEquals("করা", book.find(said("করা করে"))?.head?.line?.ur)
    }

    @Test fun consonantsMatchWordsThatDivideDifferently() {
        // Two roman words answer to each of the first two Bengali ones, so place alone picks wrongly.
        val line = Line("আমরা তারপর কথা", "", "am ra tar por kotha", "")
        fun roman(word: String) = line.ur.indexOf(word).let { Follow.cut(line, it until it + word.length).ro }
        assertEquals(listOf("am ra", "tar por", "kotha"), listOf("আমরা", "তারপর", "কথা").map(::roman))
    }

    @Test fun dottedLettersSoundAsRomanWritesThem() {
        // ড় and ঢ় are said as r, as র is, in either spelling.
        listOf("\u09DC", "\u09A1\u09BC", "\u09DD", "\u09A2\u09BC").forEach { assertEquals(Follow.match("বর দা", "r d ro"), Follow.match("ব$it দা", "r d ro"), it) }
        // য় is no consonant, in either spelling.
        listOf("\u09DF", "\u09AF\u09BC").forEach { assertEquals(Follow.match("ক রা", "b ro da"), Follow.match("${it}ক রা", "b ro da"), it) }
    }

    @Test fun aJoinerInsideAWordDoesNotCutItInSearch() {
        val search = Search(listOf(Doc("d", emptyList(), listOf(said("এটা র\u200C\u09CDযাব")))))
        listOf("র\u09CDযাব", "র\u200C\u09CDযাব").forEach { assertEquals(4..9, search.find(it).singleOrNull()?.mark, it) }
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
