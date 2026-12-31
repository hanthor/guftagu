package app.guftagu

import kotlin.random.Random
import kotlin.test.*

class BingoTest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun everyoneGetsACardOfTheirOwn() = Bingo.TOPS.forEach { top -> (2..Bingo.MOST_PLAYERS).forEach { players -> repeat(30) { seed ->
        val b = Bingo(top, players, seed)
        assertEquals(players, b.cards.size); assertEquals(b.pool.size, b.pool.toSet().size)
        b.cards.forEach { c -> assertEquals(b.size, c.toSet().size); assertEquals(c.sorted(), c); assertTrue(c.all { it in 1..top && it in b.pool && it in content.numbers }) }
        for (i in b.cards.indices) for (j in 0 until i) assertTrue(b.cards[i].count { it in b.cards[j] } <= if (top == 100) b.size / 2 + 1 else b.size - 1, "$top $players: ${b.cards}")
    } } }

    @Test fun whoeverHearsEverythingFillsTheirCard() = repeat(40) { seed ->
        val b = Bingo(100, 2, seed); var n = 0
        while (b.winner == null) { b.tap(1, b.called!!); if (b.winner == null) b.next(); assertTrue(++n <= b.pool.size, "all are called once before any comes back") }
        assertEquals(1, b.winner); assertEquals(b.cards[1].toSet(), b.marks[1]); assertTrue(b.marks[0].isEmpty())
        val last = b.called; b.next(); assertEquals(last, b.called, "nothing is called after someone wins"); assertFalse(b.tap(0, b.cards[0][0]))
    }

    @Test fun onlyTheNumberThatWasCalledCanBeMarked() {
        val b = Bingo(20, 2, 4); val wrong = b.cards[0].first { it != b.called }
        assertFalse(b.tap(0, wrong)); assertTrue(b.marks[0].isEmpty())
        while (b.called in b.cards[0]) b.next()
        assertFalse(b.tap(0, b.called!!), "it isn't on this card")
    }

    @Test fun aMissedNumberComesBack() = repeat(20) { seed ->
        val b = Bingo(100, 3, seed); val luck = Random(seed); var n = 0
        // Each hears two in three.
        while (b.winner == null) { b.players.let { p -> (0 until p).shuffled(luck).forEach { if (luck.nextInt(3) > 0) b.tap(it, b.called!!) } }; val was = b.called; b.next()
            if (b.winner == null && b.cards.indices.sumOf { b.size - b.marks[it].size } > 3) assertNotEquals(was, b.called); assertTrue(++n < 200, "never ends") }
    }

    @Test fun onPaperEachNumberIsCalledOnce() = Bingo.TOPS.forEach { top ->
        val b = Bingo(top, 0, 9); val heard = mutableListOf<Int>(); while (true) { heard += b.called ?: break; b.next() }
        assertEquals(b.pool, heard.sorted()); assertEquals(heard.reversed(), b.past); assertTrue(b.pool.size >= b.size * 3 / 2)
    }

    @Test fun theSameMovesGiveTheSameGame() {
        val b = Bingo(100, 2, 7); var moves = ""; val luck = Random(1)
        repeat(12) { val p = luck.nextInt(2); b.tap(p, b.called!!); moves += " $p-${b.called}"; b.next(); moves += " +"
            val again = Bingo.replay(100, 2, 7, moves); assertEquals(b.called, again.called); assertEquals(b.marks, again.marks); assertEquals(b.past, again.past) }
    }

    @Test fun playingCountsAsTimeWithSomeone() { val s = Store(null, { 3L }) {}; Bingo(20, 2, 1).keep(s); assertEquals(3L, s.finished[Bingo.KEY]); assertTrue(TOGETHER in s.finished) }
}
