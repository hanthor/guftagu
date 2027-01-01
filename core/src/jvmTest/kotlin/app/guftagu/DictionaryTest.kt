package app.guftagu

import java.io.File
import kotlin.test.*

class DictionaryTest {
    private fun root(name: String) = File("").absoluteFile.let { d -> if (File(d, name).exists()) File(d, name) else File(d.parentFile, name) }
    private val text = root("app/src/main/assets/languages/ur/dictionary/words.tsv").readText()
    private val twinsText = root("app/src/main/assets/languages/ur/dictionary/twins.tsv").readText()
    private val book = Dictionary(text, twinsText)
    private val content = Content { testFiles.getValue(it) }
    private fun line(ur: String, hi: String) = Line(ur, hi, "", "")
    private fun find(ur: String, hi: String) = book.find(line(ur, hi))
    private fun top(q: String) = book.search(q).map { it.found.head.line.hi }

    @Test fun findsWhatTheToolThatMadeItFinds() {
        val lines = root("core/src/jvmTest/data/finds.txt").readLines()
        assertEquals(800, lines.size)
        val wrong = lines.filter { l -> val (u, h, head, at) = l.split('|'); val f = find(u, h); (f?.head?.line?.hi ?: "") != head || f != null && "${f.at}" != at }
        assertEquals(emptyList(), wrong)
    }

    @Test fun everyEntryIsWhole() {
        assertTrue(text.lineSequence().first().contains("CC BY-SA 4.0"))
        val kinds = setOf("n", "v", "adj", "adv", "pron", "det", "post", "conj", "part", "num", "intj", "name", "phrase", "suf", "loan")
        val labels = setOf("", "slur", "vulgar", "insult", "old", "rare", "slang", "bookish", "casual", "local", "image", "polite")
        for (h in book.heads) {
            assertTrue(h.line.ur.isNotBlank() && h.line.hi.isNotBlank() && h.line.ro.isNotBlank() && h.parts.isNotEmpty(), h.id)
            for (p in h.parts) { assertTrue(p.kind in kinds, "${h.id} ${p.kind}"); assertTrue(p.gender in setOf("", "m", "f", "mf"), h.id); assertTrue(p.senses.isNotEmpty() && p.senses.all { it.text.isNotBlank() && it.label in labels }, h.id) }
        }
        // Our own entries stay few beside Wiktionary's 12,000, and everything rude in English carries a label.
        assertTrue(book.heads.count { it.ours } < 480)
        val rude = Regex("\\b(fuck|cunt|whore|slut|bastard|arse|shit|faggot|nigger)\\b", RegexOption.IGNORE_CASE)
        assertEquals(emptyList(), book.heads.filter { h -> h.parts.any { p -> p.senses.any { rude.containsMatchIn(it.text) && !it.rude } } }.map { it.id })
    }

    /** A tap on any word of the texts for adults has to lead somewhere. The one without an entry is the letter T, in G.T. Road. */
    @Test fun everyWordToReadIsInIt() {
        val lost = Reads.all.flatMap { r -> (r.lines + r.title).flatMap { l -> Follow.words(l.hi).filter { at -> l.hi.substring(at).any { it in '\u0900'..'\u0963' } }.map { Follow.cut(l, Follow.range(l.hi, l.ur, it.first)!!) } } }.filter { book.find(it) == null }
        assertEquals(listOf("टी"), lost.map { it.hi })
    }

    @Test fun formsLeadToTheirHeadword() {
        for ((ur, hi, head) in listOf(Triple("خوشیاں", "ख़ुशियाँ", "ख़ुशी"), Triple("گئے", "गए", "जाना"), Triple("کریں گے", "करेंगे", "करना"), Triple("میں", "में", "में"), Triple("میں", "मैं", "मैं"),
            Triple("آپ کو", "आपको", "आप"), Triple("لڑکیوں", "लड़कियों", "लड़की"), Triple("بڑی", "बड़ी", "बड़ा"), Triple("کتابیں", "किताबें", "किताब")))
            assertEquals(head, find(ur, hi)?.head?.line?.hi, "$ur $hi")
        assertEquals("n", find("کھانا", "खाना")!!.part.kind); assertEquals("v", find("کھاتے", "खाते")!!.part.kind)
        assertNull(find("ژژژ", "झ़झ़झ़")); assertNull(find("", ""))
    }

    /** Holding any word of the app's own texts finds it, in the way the screens cut it out of its line. What is left in the longer stories is names. */
    @Test fun knowsTheWordsOfTheAppsOwnTexts() {
        val make = content.make; val real = content.real
        fun told(s: Story) = s.lines + s.questions.map { it.line }
        val texts = mapOf(
            "tales" to content.tales.flatMap(::told), "stories" to content.stories.flatMap(::told),
            "make" to listOf(make.title, make.needs, make.thanks) + make.steps.flatMap { listOf(it.told, it.cue, it.doing) } + make.slips.flatMap { listOf(it.wrong, it.right) },
            "real" to real.recorded.flatMap { s -> listOf(s.title, s.notice, s.task) + s.lines.flatMap { listOfNotNull(it.said.line, it.before?.line) } } + real.proverbs.flatMap { listOf(it.moment, it.line, it.meaning) },
            "rounds" to content.prompts.map { it.line })
        for ((name, lines) in texts) {
            val words = lines.map { it.forSpeaker(false) }.flatMap { l -> Regex("\\S+").findAll(l.ur).map { Follow.cut(l, it.range) }.filter { it.ur.any(Char::isLetter) } }
            val lost = words.filter { book.find(it) == null }; val share = 1 - lost.size.toDouble() / words.size
            println("dictionary: $name ${words.size} words, ${(share * 1000).toInt() / 10.0}% found")
            assertTrue(words.size > 100 && share >= if (name == "tales") 0.97 else 0.985, "$name $share ${lost.map { it.ur + " " + it.hi }.distinct()}")
        }
    }

    @Test fun searchTakesAnyScriptAndLooseRoman() {
        for (q in listOf("khushi", "khushii", "kushi", "Khushee", "خوشی", "ख़ुशी", "खुशी", "خوشیاں", "happiness")) assertTrue("ख़ुशी" in top(q).take(3), "$q: ${top(q).take(5)}")
        for ((q, hi) in listOf("pani" to "पानी", "paani" to "पानी", "water" to "पानी", "book" to "किताब", "kitab" to "किताब", "kitaabein" to "किताब", "to go" to "जाना", "zindagi" to "ज़िंदगी", "jindagi" to "ज़िंदगी",
            "waqt" to "वक़्त", "vakt" to "वक़्त", "tired" to "थका", "friend" to "दोस्त", "dost" to "दोस्त", "bohot" to "बहुत", "bahut" to "बहुत", "mausam" to "मौसम", "weather" to "मौसम", "ghar" to "घर", "house" to "घर", "gaya" to "जाना"))
            assertTrue(hi in top(q).take(5), "$q: ${top(q).take(6)}")
        assertTrue("किताब" in top("kit") && "किताब" in top("کتا"), "as you type")
        assertEquals(emptyList(), book.search("  ")); assertEquals(emptyList(), book.search("؟")); assertEquals(emptyList(), book.search("qqqzzzxxy"))
        assertNotNull(book.search("water").first().gloss); assertNull(book.search("paani").first().gloss)
        // A rude word is found by itself, not by its English.
        assertTrue(book.search("bastard").none { it.gloss != null })
    }

    @Test fun formsAreShownOnce() {
        val f = find("خوشی", "ख़ुशी")!!; val shown = f.part.shown(f.head.line)
        assertTrue("ख़ुशियां" in shown && "खुशियां" !in shown && "खुशी" !in shown && "ख़ोशियां" !in shown, "$shown")
        assertTrue(book.heads.none { h -> h.parts.any { p -> p.shown(h.line).size > 6 } })
    }

    @Test fun synonymsAreOtherWords() {
        val kitab = find("کتاب", "किताब")!!.head
        assertTrue("पुस्तक" in book.same(kitab).map { it.line.hi })
        assertTrue(book.heads.all { h -> h !in book.same(h) })
        assertEquals(kitab, book.named(kitab.id))
    }

    @Test fun examplesHaveTheWordInAnyForm() {
        val f = find("بات", "बात")!!; val forms = book.forms(f)
        val got = Examples.of(forms, f.head.line, content.clips, content.common, 1000)
        assertTrue(got.isNotEmpty()); assertEquals(got.size, got.map { it.clip.id }.toSet().size)
        got.forEach { assertNotNull(forms.spot(it.segment.line), it.segment.line.ur) }
        // میں "in" is not میں "I", though Urdu spells them alike.
        val i = book.forms(find("میں", "मैं")!!)
        assertNull(i.spot(line("گھر میں", "घर में"))); assertNotNull(i.spot(line("میں گھر", "मैं घर")))
        assertTrue(Examples.own(forms, content, false).isNotEmpty())
    }

    @Test fun meaningsComeFromTheAppsListsThenTheDictionary() {
        val words = Words(testFiles.getValue("urdu.txt"))
        val m = Meanings.of(line("کتاب", "किताब"), line("یہ کتاب ہے", "यह किताब है"), content, words, dictionary = book)
        assertTrue(m.exact && m.short == "book" || m.english.isNotEmpty(), m.short); assertTrue(m.part == null && m.phrase == null)
        val own = content.stories.first().vocab.first()
        assertEquals(own.en, Meanings.of(own, own, content, words, dictionary = book).short)
    }

    @Test fun lookupsAreRememberedAndOldBackupsLoad() {
        var saved = ""
        val s = Store(null, { 5 }) { saved = it }
        repeat(40) { s.look("w$it") }; s.look("w20")
        assertEquals(30, s.looked.size); assertEquals(listOf("w20", "w39"), s.looked.take(2))
        assertEquals(s.looked, Store(saved, { 5 }) {}.looked)
        s.restore(testFiles.getValue("backup-1.4.json")); assertEquals(emptyList(), s.looked)
    }

    @Test fun twinsDatabaseCoversIconicPairsAndOrdersBySpectrum() {
        assertTrue(book.twins.size >= 4000, "twins.size=${book.twins.size}")
        assertTrue(book.twins.withTwins >= 3000, "withTwins=${book.twins.withTwins}")
        val pairs = listOf(
            "किताब" to "पुस्तक",
            "वक़्त" to "समय",
            "शुक्रिया" to "धन्यवाद",
            "पानी" to "जल",
            "पानी" to "आब",
            "इंतज़ार" to "प्रतीक्षा",
            "मुश्किल" to "कठिन",
            "दोस्त" to "मित्र",
            "सेहत" to "स्वास्थ्य",
        )
        for ((a, b) in pairs) {
            val ha = book.heads.first { it.line.hi == a }
            val hb = book.heads.first { it.line.hi == b }
            assertTrue(b in book.twinsOf(ha, spectrum = 2, limit = 12).map { it.line.hi }, "$a -> $b missing")
            assertTrue(a in book.twinsOf(hb, spectrum = 2, limit = 12).map { it.line.hi }, "$b -> $a missing")
        }
        val pani = book.heads.first { it.line.hi == "पानी" }
        val hiFirst = book.twinsOf(pani, spectrum = 0)
        val urFirst = book.twinsOf(pani, spectrum = 4)
        assertTrue(hiFirst.first().stop <= 1, "पानी @0: $hiFirst")
        assertTrue(urFirst.first().stop >= 3, "पानी @4: $urFirst")
        assertEquals("आब", urFirst.first().line.hi)
        val kitab = book.heads.first { it.line.hi == "किताब" }
        assertTrue(book.twinsOf(kitab, spectrum = 0).first().stop <= 1)
        assertTrue(book.twinsOf(kitab, spectrum = 4).first().stop >= 3)
    }

    @Test fun loadsQuickly() {
        repeat(3) { Dictionary(text, twinsText) }
        val t = System.nanoTime(); Dictionary(text, twinsText); val load = (System.nanoTime() - t) / 1_000_000
        book.search("pani"); val u = System.nanoTime(); book.search("kitab"); val search = (System.nanoTime() - u) / 1_000_000
        println("dictionary: ${book.heads.size} headwords, ${book.twins.size} twin rows, loads in $load ms, searches in $search ms")
        assertTrue(load < 3000 && search < 1000, "$load $search")
    }
}
