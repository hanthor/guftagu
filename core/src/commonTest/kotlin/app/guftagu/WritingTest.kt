package app.guftagu

import app.guftagu.Writing.written
import kotlin.test.*

/** A journal in either script, written to a real person, with room for their answer. */
class WritingTest {
    /** A few words as the dictionary has them. */
    private val dict = Dictionary(listOf(
        "ہونا\tहोना\thona\tv#to be~है हैं हूँ था~ہے ہیں ہوں تھا\t\t", "میں\tमैं\tmain\tpron#I~~\t\t", "میں\tमें\tmein\tpost#in~~\t\t", "جانا\tजाना\tjaana\tv#to go~गया गई जाता~گیا گئی جاتا\t\t",
        "گھر\tघर\tghar\tn m#house, home~घरों~گھروں\t\t", "کتا\tकुत्ता\tkutta\tn m#dog~कुत्ते~کتے\t\t", "پانی\tपानी\tpaani\tn m#water~~\t\t").joinToString("\n"))

    @Test fun aPageIsWrittenToSomebodyAndAnswered() {
        var saved = ""; val j = MyJournal { saved = it }
        j.draft(Draft(" ", "आज बारिश हुई।", Script.DEVANAGARI)); assertNull(j.keep(100), "nobody to write to"); j.draft(j.draft.copy(who = " Nida ", text = "  ")); assertNull(j.keep(100), "nothing written")
        j.draft(j.draft.copy(text = "आज \"बारिश\" हुई।\nआप कैसी हैं? ")); assertEquals(j.draft, MyJournal(saved).draft, "every letter is kept"); assertEquals(1, j.keep(100))
        assertEquals(Penned(1, 100, "Nida", "आज \"बारिश\" हुई।\nआप कैसी हैं?"), j.all.single()); assertEquals(Draft(" Nida ", "", Script.DEVANAGARI), j.draft)
        j.draft(Draft("سلیم", "آج بارش ہوئی۔", Script.NASTALIQ)); assertEquals(2, j.keep(101)); assertEquals(listOf(2, 1), j.all.map { it.id })
        j.rewrite(1, "आज धूप थी।"); j.shown(1, 102); j.answer(1, "अच्छा!", "", 103); j.answer(1, "अच्छा! यहाँ भी।", "आज धूप निकली थी।", 109)
        assertEquals(Penned(1, 100, "Nida", "आज धूप थी।", 102, "अच्छा! यहाँ भी।", "आज धूप निकली थी।", 103), j.of(1))
        j.rewrite(1, "कुछ और"); assertEquals("आज धूप थी।", j.of(1)!!.text, "it stays as they read it"); assertEquals(j.all, MyJournal(saved).all)
        j.answer(1, " ", "", 110); assertNull(j.of(1)!!.answered); j.remove(1); assertEquals(listOf(2), MyJournal(saved).all.map { it.id }); assertTrue(MyJournal("not json").all.isEmpty())
    }

    @Test fun whomToWriteTo() {
        val j = MyJournal(); val met = People(); met.keep(Met(0, 90, "Nida")); met.keep(Met(0, 91, "the tailor")); for (who in listOf("Salim", "nida")) { j.draft(Draft(who, "x")); j.keep(1) }
        assertEquals(listOf("nida", "Salim", "the tailor"), Writing.people(j, met))
    }

    @Test fun everyIdeaIsWholeAndEndsInAQuestion() {
        val all = Writing.ideas; assertTrue(all.size >= 12); assertEquals(all.size, all.map { it.id }.toSet().size)
        for (l in all.flatMap { listOf(it.todo, it.begin, it.ask) } + listOf(Writing.reader, Writing.theirs, Writing.better)) {
            listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), l.en) }; assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi), l.en)
            for (woman in listOf(false, true)) l.forSpeaker(woman).let { assertFalse(Regex("[{}]").containsMatchIn(it.ur + it.hi + it.ro), l.en) }
            assertEquals('{' in l.hi, '{' in l.ur, l.en); assertEquals('{' in l.hi, '{' in l.ro, l.en)
        }
        for (i in all) { assertTrue(i.ask.ur.endsWith("؟") && i.ask.hi.endsWith("?"), i.id); assertTrue(i.begin.ur.endsWith("۔") && i.begin.hi.endsWith("।"), i.id); assertFalse('{' in i.todo.hi + i.ask.hi, "only what the learner says depends on them") }
    }

    @Test fun eitherScriptIsKnownAndReadInTheOther() {
        assertEquals(Script.DEVANAGARI, Writing.script("मैं Delhi गया")); assertEquals(Script.NASTALIQ, Writing.script("میں گھر گیا۔")); assertNull(Writing.script("main ghar gaya"))
        val l = Writing.lines("मैं घर गया।\n\nपानी", dict); assertEquals(listOf("میں گھر گیا۔", "پانی"), l.map { it.written(Script.NASTALIQ) }); assertEquals("मैं घर गया।", l[0].hi); assertTrue(l[0].ro.startsWith("main ghar"))
        val u = Writing.lines("میں گھر گیا۔", dict).single(); assertEquals("میں گھر گیا۔", u.ur); assertTrue("घर गया।" in u.hi, u.hi); assertTrue(Writing.lines("hello", dict).isEmpty())
    }

    @Test fun aWordInLatinLettersIsOfferedInTheScript() {
        assertEquals("gaya", Writing.latin("मैं घर gaya")); assertNull(Writing.latin("मैं घर")); assertNull(Writing.latin("मैं a"))
        assertEquals("मैं घर गया ", Writing.put("मैं घर gaya", "गया")); assertEquals("मैं घर गया।", Writing.put("मैं घर gaya।", "गया")); assertEquals("मैं", Writing.put("मैं", "घर"))
        fun hi(w: String) = Writing.spell(w, Script.DEVANAGARI, dict)
        fun ur(w: String) = Writing.spell(w, Script.NASTALIQ, dict)
        assertEquals("गया", hi("gaya").first()); assertEquals("گیا", ur("gaya").first()); assertEquals("घर", hi("ghar").first()); assertEquals("گھر", ur("ghar").first()); assertEquals("था", hi("tha").first())
        assertEquals("मैं", hi("main").first()); assertEquals("में", hi("mein").first()); assertEquals(1, ur("main").size, "one spelling for both")
        assertEquals(listOf("कुत्ता"), hi("dog"), "in English"); assertEquals("पानी", hi("pani").first()); assertTrue(hi("zzz").isEmpty())
        assertEquals("मैं घर। ", Writing.add("मैं ", "घर।")); assertEquals("घर। ", Writing.add(" ", "घर।"))
    }
}
