package app.guftagu

import kotlin.test.*

class TellingTest {
    private val words = Words(testFiles.getValue("urdu.txt"))
    private fun report(t: Telling, s: Settings, kept: List<Kept> = emptyList()) = Tongue(words, s.urduOnly, s.appInHi).let { x -> Report.of(t, Telling.DAY.line, s, kept, say = { en, a -> x.say(en, *a) }) }
    private val t = Telling(1, 100, 80f, text = " aaj main office gaya, bahut 100% kaam {tha} ", marks = listOf(Mark(3f, Slip.STUCK), Mark(9f, Slip.STUCK), Mark(12f, Slip.ENGLISH)))

    @Test fun reportSaysWhatItShould() {
        val r = report(t, Settings(level = 3, lean = "ur", readsUr = true), listOf(Kept(Line("ڈر", "डर", "dar", ""), Line("", "", "", ""), 5)))
        listOf("aaj main office gaya, bahut 100% kaam {tha}", "got stuck: 2. Places where I used English: 1.", "Comfortable (I can talk about most things", "- ڈر / डर / dar", "everyday Urdu. Write in Urdu script", "at most three", "only a hint first", "aren't sure", "bookish", "I wrote this down myself", "words I'm learning would have fitted").forEach { assertTrue(it in r, "$it\n$r") }
        assertTrue("everyday Hindi. Write in roman" in report(t, Settings(lean = "hi"))); assertTrue("Hindi and Urdu share. Write in Devanagari" in report(t, Settings(readsHi = true)))
        assertTrue("everyday Hindi. Write in Devanagari" in report(t, Settings(spectrum = 0, readsHi = true, readsUr = true)))
        assertTrue("Building stories" in report(t, Settings(phase = 2, spectrum = 2, readsHi = true)))
        val p1 = Telling.nextPrompt(emptyList(), 10L)
        val p2 = Telling.nextPrompt(listOf(t.copy(round = p1.id)), 10L)
        assertNotEquals(p1.id, p2.id, "nextPrompt rotates away from recent prompts")
        report(t.copy(byPhone = true, marks = emptyList()), Settings()).let { assertTrue("may be the phone's" in it); assertFalse("My level" in it); assertFalse("Words I'm" in it); assertFalse("Listening back" in it) }
        assertEquals(Report.WORDS, report(t, Settings(), (1..30).map { Kept(Line("ڈر", "डर", "dar$it", ""), Line("", "", "", ""), it.toLong()) }).lines().count { it.startsWith("- ") })
    }

    @Test fun reportWithoutEnglish() = listOf(true, false).forEach { hi -> for (f in listOf(true, false)) {
        val r = report(t.copy(text = "ठीक", fixes = listOf("ठीक")), Settings(urduOnly = true, showHi = hi, readsUr = !hi, level = 2, feminine = f), listOf(Kept(Line("ڈر", "डर", "dar", ""), Line("", "", "", ""), 5)))
        assertFalse(Regex("[A-Za-z{}]").containsMatchIn(r), r)
    } }

    @Test fun offeredAgainOnceOnALaterDay() {
        val s = Store(null, { 100L }) {}; fun again(day: Long) = Telling.again(s.told.values, day)?.id
        assertNull(again(100)); s.tell(t); assertNull(again(100), "not the same day"); assertEquals(1, again(101)); assertEquals(1, again(107)); assertNull(again(108))
        s.tell(t.copy(id = 2, day = 101)); assertEquals(2, again(102)); s.tell(t.copy(id = 3, day = 102, first = 2)); assertEquals(1, again(103), "a repeat isn't itself repeated")
        s.tell(t.copy(rest = true)); assertNull(again(103))
        val copy = Store(s.export(), { 100L }) {}; assertEquals(s.told.toMap(), copy.told.toMap()); assertEquals(setOf("day/1", "day/2", "day/3"), copy.recordings())
        s.untell(2); assertEquals(0, s.told.getValue(3).first); assertNull(again(103))
    }

    @Test fun mendingBetweenTellings() {
        val s = Store(null, { 100L }) {}; val all = s.told.values
        s.tell(t.copy(fixes = listOf("मैं पहुँचा ही था", "100% {x}"))); s.tell(t.copy(id = 2, first = 1)); s.tell(t.copy(id = 9, day = 99))
        assertEquals(listOf(1, 2), Telling.chain(all, s.told.getValue(2)).map { it.id }); assertEquals(2, Telling.toMend(all, s.told.getValue(1)).size)
        assertEquals(2, Telling.toMend(all, s.told.getValue(2), before = true).size); assertTrue(Telling.toMend(all, s.told.getValue(1), before = true).isEmpty()); assertTrue(Telling.toMend(all, s.told.getValue(9)).isEmpty())
        s.tell(t.copy(id = 2, first = 1, fixes = listOf("बस"))); assertEquals(listOf("बस"), Telling.toMend(all, s.told.getValue(1)), "the latest wish"); assertEquals(2, Telling.toMend(all, s.told.getValue(2), before = true).size)
        assertEquals(1, Telling.again(all.filter { it.id != 9 }, 101)?.id, "told twice on one day, it's still worth telling tomorrow"); s.tell(t.copy(id = 3, first = 1, day = 101)); assertNull(Telling.again(all.filter { it.id != 9 }, 102))
        assertEquals(s.told.toMap(), Store(s.export(), { 100L }) {}.told.toMap()); assertTrue("- 100% {x}" in report(s.told.getValue(1), Settings()))
    }
}
