package app.guftagu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Whether the web version opens a language's folder, with Urdu's own and with a made-up recordings-only one, as the phone apps do through [LanguageFolder]. */
class WebFolderTest {
    /** Invented Bengali-style files, not real Bengali: a language with recordings and word help, and no course, no urdu.txt and no hindi.txt. */
    private val bengali = mapOf(
        "language.txt" to "name | Test language\nparts | recordings\nscripts | beng\nvoices | bn-IN\nplaces | Test Town\n",
        "voices.txt" to "# t1 | 1 | Test recording | Test data | Test speaker | 6.0\n= 0.0 | 6.0 | এটা বড় পরীক্ষা। |  | eta boro porikkha | This is a big test\n",
        "times.txt" to "#t1\nAZ\n",
        "pace.txt" to "t1 2.5 1\n",
        "common.txt" to "এটা\nবড়\nপরীক্ষা\n",
        "doubts.txt" to "",
        "dictionary/words.tsv" to "# Test data. The Devanagari column is blank.\nবড়\t\tboro\tadj#big~~\tপরীক্ষা\t\nপরীক্ষা\t\tporikkha\tn#test~~পরীক্ষার\t\t\n",
    )
    private var today = 100.0
    private var saved: String? = null
    /** Throws for a file that isn't there, as the phones' readers do. */
    private fun from(files: Map<String, String>) = { name: String -> files[name] ?: error("no $name") }
    private fun web(files: Map<String, String>) = Web(from(files), "", "", saved, { today }, { saved = it })

    @Test fun aRecordingsOnlyFolderOpensWithoutItsCourseOrScreenWords() {
        val web = web(bengali)
        web.opened()
        assertEquals("t1", web.all("").rows[0].id)
        assertEquals("t1", web.next().today.id)
        assertEquals(0, web.recallDue())
        assertEquals(0, web.recall().size)
        assertEquals(0, web.stories().size)
        assertEquals(0, web.themes().size)
        assertEquals(0, web.rounds().size)
        assertTrue(!web.hasPhrases() && !web.hasTalks() && !web.hasStories() && !web.hasTales() && !web.hasLessons() && !web.hasShows() && !web.hasRounds())
        assertEquals("Progress", web.say("Progress", emptyArray()))
    }

    @Test fun itsWordHelpKeptWordsAndRecallWork() {
        val web = web(bengali)
        web.opened()
        val line = web.open("t1").lines[0].line
        val word = js("({ur: 'পরীক্ষা', hi: '', ro: 'porikkha', en: ''})")
        assertEquals("test", web.entry(word).parts[0].senses[0])
        web.keepWord(word, line, "t1")
        assertEquals(1, web.keptWords().size)
        // A word kept today comes back tomorrow.
        assertEquals(0, web.recall().size)
        today += 1
        assertEquals(1, web.recall().size)
        assertEquals(1, web.recallDue())
        val key = web.recall()[0].asDynamic().key as String
        web.grade(key, Grade.GOOD.ordinal)
        assertEquals(0, web.recall().size)
        assertEquals(1, web.keptWords().size)
    }

    @Test fun aLanguageWithACourseStillNeedsItsWords() {
        val files = testFiles.filterKeys { it != "urdu.txt" }
        assertEquals("no urdu.txt", assertFailsWith<IllegalStateException> { web(files).opened() }.message)
    }

    @Test fun urduOpensAsItDid() {
        val web = Web({ testFiles[it] ?: "" }, "", "", null, { today }, {})
        val rows = web.all("").rows.length as Int
        assertTrue(rows > 0 && web.hasPhrases() && web.stories().size > 0)
        // What the web build does for it: the screen words come when they are wanted.
        web.tongues(testFiles.getValue("urdu.txt"), testFiles.getValue("hindi.txt"))
        assertEquals(rows, web.all("").rows.length as Int)
        // And what a phone does, from a folder that has everything.
        val folder = testFiles + ("dictionary/words.tsv" to "")
        val phone = web(folder)
        phone.opened()
        assertEquals(rows, phone.all("").rows.length as Int)
        assertTrue(phone.hasPhrases() && phone.stories().size > 0)
    }
}
