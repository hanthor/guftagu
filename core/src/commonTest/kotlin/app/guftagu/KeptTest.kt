package app.guftagu

import kotlin.test.*

class KeptTest {
    private val content = Content { testFiles.getValue(it) }
    private val words = Words(testFiles.getValue("urdu.txt"))
    private var day = 100L
    private fun store() = Store(null, { day }) {}
    private fun kept(ur: String, hi: String = "", ro: String = "", line: Line = Line("$ur ہے یہاں", "", "", "")) = Kept(Line(ur, hi, ro, ""), line, day)

    @Test fun comesBackFromTheNextDayWithinTheDaysLimit() {
        val s = store(); fun q() = Queue.build(content, s.memory, emptySet(), s.log().fresh, 8, day, kept = s.kept)
        repeat(10) { s.keep(kept("لفظ" + "ابپتٹجچحخد"[it])) }; s.keep(kept("لفظا")); assertEquals(10, s.kept.size, "once is enough")
        assertEquals(0, q().count { it.mode == Mode.WORD }, "not on the day itself")
        day++
        assertEquals(8, q().count { it.isNew }, "words and phrases share the limit"); assertEquals(6, q().count { it.mode == Mode.WORD })
        q().forEach { s.grade(it, Grade.GOOD) }; assertEquals(8, s.log().fresh); assertTrue(q().isEmpty())
        assertTrue(Queue.build(content, emptyMap(), emptySet(), 0, 0, day, kept = s.kept).isEmpty(), "none when new cards are off")
        val left = s.kept.values.first { it.card in s.memory }; s.drop(left.id); assertFalse(left.card in s.memory)
    }

    @Test fun cuesFollowWhatIsKnown() {
        val s = store(); val k = kept("بازار", "बाज़ार", "baazaar"); s.keep(k); day++
        assertEquals(Cue.LINE, k.cue(s.memory[k.card], day)); val c = Card(k.phrase, Mode.WORD, true)
        assertFalse(Kept.ready(null, Grade.GOOD, day)); s.grade(c, Grade.AGAIN); assertEquals(Cue.LINE, k.cue(s.memory[k.card], day), "the same line until the day is over")
        assertFalse(Kept.ready(s.memory[k.card], Grade.GOOD, day), "right on the second try of one day isn't knowing it"); s.grade(c, Grade.GOOD)
        day = s.memory.getValue(k.card).due; assertEquals(Cue.ELSEWHERE, k.cue(s.memory[k.card], day)); assertTrue(Kept.ready(s.memory[k.card], Grade.GOOD, day)); assertFalse(Kept.ready(s.memory[k.card], Grade.HARD, day))
        s.grade(c, Grade.GOOD); assertTrue(s.memory.getValue(k.card).due > day + 1)
        s.own(k.id, " मैं रोज़ बाज़ार जाता हूँ ", false); assertEquals(day + 1, s.memory.getValue(k.card).due, "shown back the next day")
        val now = s.kept.getValue(k.id); assertEquals(Cue.OWN, now.cue(s.memory[k.card], day + 1)); assertEquals("मैं रोज़ ____ जाता हूँ", now.gap())
        s.own(k.id, " ", false); assertNull(s.kept.getValue(k.id).own)
    }

    @Test fun findsTheWordInTheirSentence() {
        fun gap(k: Kept, t: String) = k.copy(own = Own(t, false, 1)).gap()
        val eat = kept("کھانا", "खाना", "khaana")
        assertEquals("main roz ____ banaata hoon", gap(eat, "main roz khaana banaata hoon")); assertEquals("mere ____ mein", gap(eat, "mere khaane mein")); assertEquals("میں ____ پکاتا ہوں", gap(eat, "میں کھانا پکاتا ہوں"))
        assertNull(gap(eat, "main ghar gaya")); assertNull(eat.gap())
        assertEquals("woh ____ laaye", gap(kept("تشریف رکھنا", "तशरीफ़ रखना", "tashreef rakhna"), "woh tashreef rakhne laaye"))
    }

    @Test fun meaningsAreOnlyWhatTheAppHas() {
        val v = content.stories[0].vocab.first { it.ro == "bechain" }; val line = Line("میں بے چین ہوں", "", "", "")
        Meanings.of(v, line, content, words).run { assertEquals("restless", english); assertNotNull(simple); assertTrue(exact) }
        val t = content.phrases.getValue("t01").line
        Meanings.of(Line("تشریف", "तशरीफ़", "tashreef", ""), t, content, words).run { assertEquals("", english); assertFalse(exact); assertNotNull(plainLine); assertEquals(t.en, lineEnglish) }
        // Its note says what tashreef means.
        assertTrue(Meanings.explains(Meanings.of(Line("تشریف", "तशरीफ़", "tashreef", ""), line, content, words).phrase!!.line.note, "tashreef"))
        assertEquals(Meaning(), Meanings.of(Line("قسطنطنیہ", "", "", ""), Line("قسطنطنیہ", "", "", ""), content, words))
        assertNull(Meanings.of(Line("ہے", "है", "hai", ""), line, content, words).phrase, "too common to explain anything")
        content.allStories.flatMap { it.vocab }.forEach { assertTrue(Meanings.of(it, it, content, words).exact, it.ro) }
    }

    @Test fun laterItIsSomeoneElse() {
        val all = content.clips; val c = all.first { it.id == "dar" }; val seg = c.segments.first()
        val w = Content.words(seg.line.ur).first { x -> all.count { o -> o.id != "dar" && Examples.find(x, listOf(o), content.common, 3000).isNotEmpty() } >= 2 }
        val k = Kept(Line(w, "", "", ""), seg.line, 1, c.id, seg.start); assertEquals(seg, Examples.source(k, c)!!.segment); assertNull(Examples.source(k, null))
        val got = (0..1).map { Examples.elsewhere(k, all, content.common, 3000, it)!! }; assertTrue(got.none { it.clip.id == "dar" }); assertNotEquals(got[0].clip.id, got[1].clip.id)
        assertNull(Examples.elsewhere(k, listOf(c), content.common, 3000, 0))
    }

    @Test fun backupsHoldWords() {
        val s = store(); s.keep(Kept(Line("ڈر", "डर", "dar", ""), Line("ڈر لگا", "डर लगा", "dar laga", "I was afraid"), day, "dar", 7.42f)); s.keep(kept("بات")); s.grade(Card(s.kept.values.first().phrase, Mode.WORD, true), Grade.GOOD)
        s.mean("w-ڈر", "fear | \"dar\""); s.own("w-ڈر", "mujhe dar lagta hai", true)
        val again = Store(s.export(), { day }) {}; assertEquals(s.kept.toMap(), again.kept.toMap()); assertEquals(s.memory.toMap(), again.memory.toMap()); assertEquals(setOf(s.kept.getValue("w-ڈر").file), again.recordings())
        // From before words could be kept.
        again.restore(testFiles.getValue("backup-1.4.json")); assertTrue(again.kept.isEmpty())
    }
}
