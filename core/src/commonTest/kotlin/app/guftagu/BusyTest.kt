package app.guftagu

import kotlin.random.Random
import kotlin.test.*

/** Busy pictures to talk about (docs/spec/phase-1.md, P1-20). */
class BusyTest {
    private fun steps(t: Together) = generateSequence(t) { it.tap(true) }.takeWhile { it.step != null }.map { it.step!! }.toList()

    @Test fun sixteenPicturesWithQuestionsFromWhereToWhy() {
        assertTrue(Busy.PICTURES.size >= 16); assertEquals(Busy.PICTURES.size, Busy.PICTURES.map { it.id }.toSet().size)
        for (p in Busy.PICTURES) {
            // Each script asks the same thing: where, then anything else, then why.
            fun kinds(line: (Line) -> String, where: String, why: String) = p.asks.map { l -> line(l).let { if (where in it) 0 else if (why in it) 2 else 1 } }
            val order = List(3) { 0 } + List(3) { 1 } + List(2) { 2 }
            assertEquals(order, kinds({ it.ur }, "کہاں", "کیوں"), p.id); assertEquals(order, kinds({ it.hi }, "कहाँ", "क्यों"), p.id); assertEquals(order, kinds({ it.ro }, "kahaan", "kyon"), p.id); assertEquals(order, kinds({ it.en }, "Where ", "Why "), p.id)
            assertEquals(p.asks.size, p.asks.toSet().size, p.id)
            for (l in p.asks) {
                assertTrue(l.ur.endsWith("؟") && listOf(l.hi, l.ro, l.en).all { it.endsWith("?") }, "a question, not a script: ${l.en}")
                assertTrue(l.ur.none { it in 'A'..'z' || it in '\u0900'..'\u097f' } && l.hi.none { it in 'A'..'z' || it in '\u0621'..'\u06d3' }, l.en)
            }
        }
    }

    @Test fun aFingerIsEnoughUntilWhoAndWhat() {
        for (p in Busy.PICTURES) {
            val l = steps(Busy.session(p.id))
            assertEquals(List(3) { Doing.POINT } + List(5) { Doing.TALK }, l.map { it.part }); assertEquals(p.asks, l.map { it.word }); assertEquals(setOf(listOf("busy/${p.id}.jpg")), l.map { it.pages }.toSet()); assertEquals(8, l.map { it.id }.toSet().size)
            for (s in l) assertTrue(s.word.ur in s.helper.ur && s.word.hi in s.helper.hi && s.word.ro in s.helper.ro && s.word.en in s.helper.en)
        }
        val once = Busy.session("market").tap(false); assertEquals(listOf(Busy.PICTURES[0].asks[0]), once.notYet); assertEquals(8, once.left, "what wasn't found comes back once")
    }

    @Test fun someoneWhoOnlyListensIsNeverAskedToSpeak() {
        val l = steps(Busy.session("rain", listenOnly = true)); assertEquals(8, l.size)
        assertTrue(l.filter { it.part == Doing.TALK }.all { "needn't speak" in it.learner.en && "answer it yourself" in it.helper.en })
    }

    @Test fun picturesTakeTurnsAndAWordSessionEndsWithOne() {
        val s = Store(null, { 100L }) {}
        val told = List(Busy.PICTURES.size) { Busy.next(s.finished).also { id -> Busy.session(id).keep(s, emptyMap()) } }
        assertEquals(Busy.PICTURES.map { it.id }, told); assertTrue(Busy.next(s.finished) in told)
        val seen = (0..200).map { seed -> steps(Together.plan(Together.choose(s, seed), seed)).takeLast(2).also { two ->
            assertTrue(two.all { it.part == Doing.TALK }); assertEquals(1, two.map { it.pages }.toSet().size); assertTrue("کہاں" in two[0].word.ur && "کہاں" !in two[1].word.ur)
        }.first().pages.single() }.toSet()
        assertEquals(Busy.PICTURES.map { it.page }.toSet(), seen)
        assertEquals(2, Busy.taste(Busy.PICTURES[0], Random(1)).size)
    }
}
