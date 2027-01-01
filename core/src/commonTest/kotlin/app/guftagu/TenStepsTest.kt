package app.guftagu

import kotlin.test.*

/** Going through one recording in ten steps, a part a day if it is long. */
class TenStepsTest {
    private var today = 100L
    private var saved = ""
    private val store = Store(null, { today }) { saved = it }
    private fun w(id: String = "a") = store.worked.getValue(id)
    private fun onTo(step: TenStep, id: String = "a") { while (w(id).step != step) TenSteps.next(id, store) }
    private fun clip(id: String, seconds: Float, people: Int = 2, private: Boolean = false) = Clip(id, 1, "x", "", "", seconds, List(people) { "p$it" }, emptyList(), emptyList(), emptyList(), private = private)

    @Test fun everyStepTellsALearnerWithAGuideAndOneAloneWhatToDo() {
        assertEquals(10, TenStep.entries.size)
        for (s in TenStep.entries) for (alone in listOf(false, true)) {
            val h = TenSteps.help(s, alone); assertTrue(h.todo.isNotEmpty(), "$s $alone")
            for (l in h.todo + h.say) { listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), l.en) }; assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi), l.en)
                assertTrue(l.ur.last() in "۔؟" && l.hi.last() in "।?" && l.ro.last() in ".?" && l.en.last() in ".?", l.en) }
            if (alone) for (l in h.todo + h.say) assertFalse("guide" in l.en || "rehnuma" in l.ro, "nobody is there: ${l.en}")
        }
        assertTrue(TenStep.entries.filter { it != TenStep.LISTEN && it != TenStep.NOTICE }.all { s -> TenSteps.help(s, false).todo.any { "guide" in it.en } })
    }

    @Test fun aShortRecordingIsGoneThroughInOneGo() {
        TenSteps.begin("a", 70f, store); val seen = mutableListOf(w().step)
        while (!w().over) { assertFalse(TenSteps.rests(w(), today)); TenSteps.next("a", store); if (!w().over) seen += w().step }
        assertEquals(TenStep.entries - TenStep.CHOOSE, seen); assertTrue(TenSteps.key("a") in store.finished && "clip:a" in store.finished)
        TenSteps.next("a", store); assertTrue(w().over)
    }

    @Test fun aLongOneTakesSeveralDays() {
        TenSteps.begin("a", 890f, store); assertEquals(3, w().parts)
        onTo(TenStep.CLEAR); assertEquals(0, w().part); assertTrue(TenSteps.rests(w(), today), "hearing it whole is enough for the first day")
        for (part in 0..2) {
            today++; assertFalse(TenSteps.rests(w(), today)); assertEquals(part, w().part); assertEquals(TenStep.CLEAR, w().step)
            TenSteps.next("a", store); assertFalse(TenSteps.rests(w(), today)); onTo(TenStep.EXPAND); TenSteps.next("a", store); assertTrue(TenSteps.rests(w(), today), "a part a day")
        }
        assertEquals(TenStep.ASK, w().step); today++; assertFalse(TenSteps.rests(w(), today)); onTo(TenStep.TELL); TenSteps.next("a", store); assertTrue(w().over); assertEquals(listOf(100L, 101, 102, 103), w().days)
    }

    @Test fun goingBackComesPastTheSameSteps() {
        TenSteps.begin("a", 600f, store); val way = mutableListOf<Worked>()
        while (!w().over) { way += w(); TenSteps.next("a", store) }
        for (old in way.reversed()) { TenSteps.back("a", store); assertEquals(old, w()) }
        TenSteps.back("a", store); assertEquals(way.first(), w())
    }

    @Test fun theRecordingIsCutBetweenSentences() {
        assertEquals(listOf(1, 1, 1, 2, 6), listOf(10f, 300f, 449f, 480f, 1800f).map(TenSteps::parts))
        assertEquals(listOf(0f to 300f, 300f to 600f), TenSteps.cuts(600f, 2)); assertEquals(listOf(0f to 70f), TenSteps.cuts(70f, 1))
        fun piece(from: Float, to: Float) = Segment(from, to, 0, Line("", "", "", ""))
        assertEquals(listOf(0f to 291f, 291f to 600f), TenSteps.cuts(600f, 2, listOf(piece(0f, 290f), piece(291f, 330f), piece(330f, 600f))))
        assertEquals(listOf(0f to 300f, 300f to 600f), TenSteps.cuts(600f, 2, listOf(piece(0f, 200f), piece(200f, 600f))), "no gap nearby")
    }

    @Test fun placesAreMarkedByWhatTheyAreFor() {
        var x = Worked("a", 1, 2); x = TenSteps.mark(x, TenStep.CLEAR, 320f); x = TenSteps.mark(x, TenStep.CLEAR, 12f); x = TenSteps.mark(x, TenStep.CLEAR, 12.8f)
        assertEquals(listOf(12f, 320f), x.unclear.map { it.at }, "a second tap in one breath marks nothing new")
        x = TenSteps.mark(x, TenStep.WORDS, 12f); x = TenSteps.mark(x, TenStep.NOTICE, note = " the wedding "); assertEquals(listOf("the wedding"), x.life.map { it.note }); assertEquals(1, TenSteps.open(x))
        assertEquals(4, (x.unclear + x.words + x.life).map { it.n }.toSet().size)
        val (one, two) = TenSteps.cuts(600f, 2); assertEquals(listOf(12f), TenSteps.here(x, TenStep.CLEAR, one, false).map { it.at }); assertEquals(listOf(320f), TenSteps.here(x, TenStep.CLEAR, two, true).map { it.at }); assertEquals(1, TenSteps.here(x, TenStep.EXPAND, two, true).size)
        x = TenSteps.change(x, TenStep.EXPAND, x.life[0].copy(done = true, note = "found out")); assertEquals(0, TenSteps.open(x)); assertEquals("found out", x.life[0].note)
        assertTrue(TenSteps.drop(x, TenStep.NOTICE, x.life[0].n).life.isEmpty())
    }

    @Test fun whatIsSaidAloudIsKnownByItsPlace() {
        val id = "private_1-2_ab"; TenSteps.begin(id, 900f, store); onTo(TenStep.SAY, id)
        val first = TenSteps.round(w(id)); onTo(TenStep.CLEAR, id); onTo(TenStep.EXPAND, id); TenSteps.next(id, store); val part = TenSteps.round(w(id)); onTo(TenStep.TELL, id); val end = TenSteps.round(w(id))
        assertEquals(3, setOf(first, part, end).size); for (r in listOf(first, part, end)) { assertEquals(id, TenSteps.of(r)); assertEquals(r, TenSteps.asked(r)!!.id) }
        assertEquals(TenSteps.first(id), first); assertEquals(TenSteps.end(id), end); assertEquals(3, listOf(first, part, end).map { TenSteps.asked(it)!!.line.en }.toSet().size)
        assertNull(TenSteps.of("tale-1")); assertNull(TenSteps.asked(null)); assertNull(TenSteps.asked("steps"))
        val all = listOf(Telling(1, 1, 9f, round = first), Telling(2, 2, 9f, round = first), Telling(3, 2, 9f, round = end)); assertEquals(2, TenSteps.last(all, first)?.id)
    }

    @Test fun whoHasNobodyBeginsAlone() {
        assertFalse(TenSteps.begin("a", 70f, store).alone); store.update { it.copy(alone = true) }; assertTrue(TenSteps.begin("b", 70f, store).alone); assertFalse(TenSteps.begin("a", 70f, store).alone, "as it was begun")
        while (!w().over) TenSteps.next("a", store); assertEquals(TenStep.LISTEN, TenSteps.begin("a", 70f, store).step, "once more from the start")
    }

    @Test fun whatCanGoOnTodayLeadsAndTodayAsksForIt() {
        val has = { _: String -> true }; TenSteps.begin("a", 900f, store); onTo(TenStep.CLEAR); TenSteps.begin("b", 60f, store)
        assertEquals(listOf("b", "a"), TenSteps.going(store, has).map { it.id }); assertNull(TenSteps.waiting(store, has), "nothing is left over from another day")
        assertEquals(listOf("a"), TenSteps.going(store) { it == "a" }.map { it.id })
        today++; val next = TenSteps.waiting(store, has)!!; store.pass(TenSteps.key(next.id)); assertNull(TenSteps.waiting(store, has)); today++; assertNotNull(TenSteps.waiting(store, has)); today += 20; assertNull(TenSteps.waiting(store, has))
        while (!w().over) TenSteps.next("a", store); assertEquals(listOf("a"), TenSteps.done(store, has).map { it.id })
    }

    @Test fun peopleTalkingToEachOtherComeFirst() {
        val all = listOf(clip("one", 80f, 1), clip("hard", 80f), clip("easy", 80f), clip("short", 20f), clip("mine", 80f, private = true), clip("begun", 80f)); TenSteps.begin("begun", 80f, store)
        assertEquals(listOf("easy", "hard", "one"), TenSteps.offers(all, store) { if (it.id == "easy") 1 else 2 }.map { it.id })
    }

    @Test fun itIsKeptInABackup() {
        store.finish("clip:x"); assertFalse("\"worked\"" in saved)
        TenSteps.begin("a", 900f, store); onTo(TenStep.EXPAND); store.work(TenSteps.mark(w(), TenStep.NOTICE, 9.5f, "شادی \"میں\"").copy(sum = "two\nlines", found = "more", answer = "private_2"))
        val again = Store(saved, { today }) {}; assertEquals(store.worked.toMap(), again.worked.toMap())
        val other = Store(null, { today }) {}; TenSteps.begin("a", 900f, other); assertTrue(w().reach > other.worked.getValue("a").reach)
        store.unwork("a"); assertTrue(store.worked.isEmpty())
    }
}
