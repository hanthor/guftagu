package app.guftagu

import kotlin.random.Random
import kotlin.test.*

class QuestionsTest {
    private val drawings = Drawings(testFiles.getValue("art.txt"), testFiles.getValue("drawings.txt"))
    private fun all(l: Line) = listOf(l.ur, l.hi, l.ro, l.en)

    @Test fun everyPictureIsDrawnAndEveryReasonHasAPlace() {
        assertEquals(emptySet(), Questions.drawn - drawings.pictures.keys)
        val places = Questions.choices.getValue(Ask.WHERE).map { it[0] }; val reasons = Questions.choices.getValue(Ask.WHY)
        assertEquals(places.toSet(), reasons.flatMap { it[1].split(' ') }.toSet())
        // No picture answers two different questions, or a tap couldn't be judged.
        val owned = Questions.choices.filterKeys { it != Ask.WHOSE }.values.flatten().map { it[0] }; assertEquals(owned.size, owned.toSet().size)
    }

    @Test fun everySentenceIsWhole() = repeat(60) { seed ->
        val t = Questions.trip(Random(seed), null)
        val lines = t.told(Ask.entries) + t.told(listOf(Ask.WHO)) + Ask.entries.flatMap { listOf(t.question(it), t.answer(it), t.answer(it, any = true), Questions.asked.getValue(it)) }
        lines.flatMap(::all).forEach { assertFalse('{' in it || "  " in it || it.isBlank(), it) }
        assertEquals(3, t.told(Ask.entries).size)
        lines.forEach { l -> assertTrue(l.ur.last() in "۔؟" && l.hi.last() in "।?" && l.ro.last() in ".?" && l.en.last() in ".?", "$l") }
    }

    @Test fun allEightAreHeardOneAtATime() = repeat(40) { seed ->
        val run = QuestionRun(seed); val shown = mutableListOf<Ask>(); val asked = mutableListOf<Ask>(); assertEquals(14, run.total)
        while (true) { val s = run.step ?: break
            assertTrue(s.ask in s.shown && Ask.WHO in s.shown && s.shown.size in 2..QuestionRun.MOST); assertEquals(s.shown.size, s.tiles.map { it.picture to it.small }.toSet().size)
            if (Ask.MANY == s.ask || Ask.WHOSE == s.ask) assertTrue(Ask.WHAT in s.shown)
            // Nothing is asked, or stands there, before it has been shown.
            if (s.showing) shown += s.ask else { assertTrue(s.ask in shown); asked += s.ask }
            assertTrue(run.tap(s.ask))
        }
        assertEquals(Ask.entries.toList(), shown); assertEquals(Ask.entries.toSet(), asked.toSet()); assertEquals(run.total, run.right); assertEquals(1f, run.progress); assertEquals(emptyList(), run.hard)
    }

    @Test fun aMissIsShownAndComesBack() {
        val run = QuestionRun(3); run.goOn(); run.goOn(); val s = run.step!!; val other = s.shown.first { it != s.ask }
        assertFalse(run.tap(other)); assertTrue(run.telling); assertEquals(s.trip.answer(s.ask), run.step!!.say.last())
        assertFalse(run.tap(other), "only the right picture goes on"); assertTrue(run.telling); run.goOn(); assertFalse(run.telling)
        var back = false; while (true) { val n = run.step ?: break; if (n == s) back = true; run.tap(n.ask) }
        assertTrue(back); assertEquals(run.total - 1, run.right); assertEquals(listOf(s.ask), run.hard)
        val a = QuestionRun.replay(3, "++${other.ordinal}+"); val b = QuestionRun.replay(3, "++${other.ordinal}+"); assertEquals(a.step, b.step)
        val store = Store(null, { 100L }) {}; run.keep(store, emptyMap(), 100); assertTrue(Questions.KEY in store.finished)
    }

    @Test fun noOneAnswerFindsTheJourney() = repeat(80) { seed ->
        val g = AskGame(seed); val offered = mutableSetOf<Ask>()
        while (!g.over) {
            assertEquals(AskGame.ASKS, g.asks.size); offered += g.asks; assertEquals(AskGame.CARDS, g.cards.size)
            assertEquals(AskGame.CARDS, g.cards.indices.map { g.tiles(it).map { t -> t.picture } }.toSet().size)
            g.asks.forEach { a -> g.cards.groupBy { it.picture(a) }.values.forEach { assertTrue(it.size >= 2, "$a gives it away") } }
            g.point(0); assertNull(g.found); assertTrue(g.out.isEmpty(), "something has to be asked first")
            g.asks.forEach(g::ask)
            // What was answered leaves exactly one.
            val left = g.cards.indices.filter { c -> g.asks.all { g.cards[c].answer(it, Ask.WHAT !in g.asks) == g.answer(it) } }; assertEquals(1, left.size)
            val wrong = g.cards.indices.first { it !in left }; g.point(wrong); assertNull(g.found); assertEquals(setOf(wrong), g.out)
            g.point(left[0]); assertEquals(left[0], g.found); g.goOn()
        }
        assertEquals(Ask.entries.toSet(), offered); assertEquals(List(AskGame.ROUNDS) { AskGame.ASKS }, g.counts); assertEquals(1f, g.progress)
    }

    @Test fun theQuestionsInTheGameGiveNothingAway() {
        val names = (Questions.choices.getValue(Ask.WHO) + Questions.choices.getValue(Ask.WHAT)).map { it[2] }
        Questions.asked.values.forEach { q -> assertTrue(names.none { it in q.ur } && "رہی" !in q.ur, q.en) }
    }

    @Test fun withSomebodyBesideThemTheySayWhetherItIsTheOne() {
        val g = AskGame(5, guided = true); g.point(2); assertEquals(2, g.pointed); g.point(3); assertEquals(2, g.pointed)
        g.say(false); assertEquals(setOf(2), g.out); g.point(2); assertNull(g.pointed); g.point(4); g.say(true); assertEquals(4, g.found); g.goOn(); assertEquals(1, g.round)
        assertEquals(1, AskGame.replay(5, true, "cncey+").round); assertEquals(setOf(2), AskGame.replay(5, true, "c0n").out)
    }

    @Test fun theDaySuggestsItOnceTheWordsAreKnown() {
        val content = Content { testFiles.getValue(it) }; var day = 100L; val store = Store(null, { day }) {}; assertNull(Questions.due(content, store, day))
        content.pointing.take(8).forEach { store.finish(it.key) }; assertEquals(Questions.KEY, Questions.due(content, store, day))
        store.finish(Questions.KEY); assertNull(Questions.due(content, store, day)); day++; assertEquals(Questions.GAME, Questions.due(content, store, day))
        store.finish(Questions.GAME); assertNull(Questions.due(content, store, day + 3)); assertEquals(Questions.KEY, Questions.due(content, store, day + 4))
    }
}
