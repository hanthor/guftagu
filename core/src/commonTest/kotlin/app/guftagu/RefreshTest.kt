package app.guftagu

import kotlin.test.*

class RefreshTest {
    private val content = Content { testFiles.getValue(it) }
    private val rules = Refresh(content)
    private val packs = content.pointing
    private var day = 100L
    private fun store(saved: String? = null) = Store(saved, { day }) {}
    private fun RefreshRun.right(player: Int = 0) = tap(player, step!!.item.picture)
    private fun RefreshRun.wrong(player: Int = 0) = tap(player, step!!.board.first { it != step!!.item }.picture)

    @Test fun everythingMetComesTheLongestUnheardFirst() {
        val s = store(); s.meet(packs[5].items.map { it.picture }); day = 103; s.meet(packs[0].items.map { it.picture } + PictureBook.deeds(content.routines[0]).map { it.picture })
        day = 110; s.meet(packs[1].items.map { it.picture } + packs[2].items.map { it.picture })
        // Hearing one again sends it to the back.
        s.hear(packs[5].items[0].picture)
        val order = Refresh.order(content, s, 4); val heard = Refresh.heard(content, s)
        assertEquals(PictureBook.items(content, s).toSet(), order.toSet()); assertEquals(s.pictures.size, order.size)
        order.chunked(Refresh.SITTING).map { sitting -> sitting.map { heard.getValue(it.picture) } }.zipWithNext { a, b -> assertTrue(a.max() <= b.min()) }
        assertTrue(packs[5].items.drop(1).all { it in order.take(Refresh.SITTING) }); assertFalse(packs[5].items[0] in order.take(Refresh.SITTING))
        assertNotEquals(order, Refresh.order(content, s, 5))
        // It goes to its end, and each is asked for once.
        val run = RefreshRun(rules, order, 1); val asked = mutableListOf<PointItem>(); while (run.step != null) { asked += run.step!!.item; run.right() }
        assertEquals(order, asked); assertEquals(order, run.known); assertEquals(1f, run.progress); assertEquals(0, run.left)
    }

    @Test fun daysAreKeptAndWhatWasFinishedBeforeCounts() {
        val s = store(); s.finish(packs[1].key); day = 104; s.meet(packs[0].items[0].picture); s.hear(packs[1].items[0].picture)
        val heard = Refresh.heard(content, store(s.export()))
        assertEquals(104L, heard[packs[0].items[0].picture]); assertEquals(104L, heard[packs[1].items[0].picture]); assertEquals(100L, heard[packs[1].items[1].picture])
        val other = store(); day = 109; other.hear(packs[0].items[0].picture); s.merge(other.export()); assertEquals(109L, s.named[packs[0].items[0].picture]); assertEquals(104L, s.named[packs[1].items[0].picture])
    }

    @Test fun onlyOnePictureFitsWhatIsHeard() {
        val all = (packs.flatMap { it.items } + content.routines.flatMap { PictureBook.deeds(it) }).distinctBy { it.picture }; val run = RefreshRun(rules, all, 7)
        while (run.step != null) { val (i, say, board) = run.step!!
            assertTrue(board.size in 3..PointRun.WIDEST, "${i.picture}: ${board.map { it.picture }}"); assertEquals(1, board.count { it == i }); assertEquals(board.size, board.toSet().size)
            assertTrue((board - i).none { it.clashes(i) }, i.picture); assertTrue(i.line.hi in say.hi, say.hi)
            run.right() }
        // Commands are only ever said, not asked about.
        assertEquals("Stand up.", rules.ask(all.first { it.picture == "do_stand" }, 1).en)
    }

    @Test fun aMissIsShownAndComesBackLater() {
        val order = packs[1].items + packs[2].items; val run = RefreshRun(rules, order, 3); val i = run.step!!.item
        run.wrong(); assertEquals(Answered(i, false), run.answered); assertTrue(run.telling); assertEquals(i.name(1), run.step!!.say)
        // Only the right one goes on.
        run.wrong(); assertTrue(run.telling); run.right(); assertFalse(run.telling); assertNull(run.answered); assertNotEquals(i, run.step!!.item)
        var n = 0; while (run.step!!.item != i) { run.right(); n++ }; assertEquals(4, n)
        run.giveUp(); assertNull(run.answered, "only the first try says something"); run.right()
        while (run.step != null) run.right(); assertEquals(listOf(i), run.missed); assertEquals(order.size - 1, run.known.size)
        // It ends even for someone who knows nothing.
        val none = RefreshRun(rules, order, 3); n = 0; while (none.step != null) { none.giveUp(); none.right(); assertTrue(++n <= order.size * 3) }; assertEquals(0, none.known.size)
    }

    @Test fun twoPlayersRaceForEachPicture() {
        val order = packs.take(4).flatMap { it.items }; val g = RefreshRun(rules, order, 2, players = 2); val i = g.step!!.item
        g.wrong(1); assertEquals(setOf(1), g.waiting); assertFalse(g.telling); g.right(1); assertNull(g.finder, "one try each")
        g.right(0); assertEquals(0, g.finder); assertEquals(listOf(1, 0), g.scores); assertEquals(Answered(i, true), g.answered); g.right(1); assertEquals(listOf(1, 0), g.scores, "too late")
        g.goOn(); assertNotEquals(i, g.step!!.item); assertEquals(emptySet(), g.waiting)
        // When both are wrong it is shown, and nobody wins it yet.
        val j = g.step!!.item; g.wrong(0); g.wrong(1); assertTrue(g.telling); g.right(0); assertEquals(listOf(1, 0), g.scores); g.goOn()
        var again = false; while (g.step != null) { if (g.step!!.item == j) again = true; g.right(1); g.goOn() }
        assertTrue(again); assertEquals(RefreshRun.WIN, g.scores[1]); assertEquals(1, g.winner); assertEquals(1f, g.progress)
        // With few pictures it ends when they do, and it can be a draw.
        val few = RefreshRun(rules, packs[1].items.take(6), 2, 2); var p = 0; while (few.step != null) { few.right(p++ % 2); few.goOn() }; assertEquals(listOf(3, 3), few.scores); assertNull(few.winner)
    }

    @Test fun aClosedPageOpensWhereItWas() {
        val order = packs[1].items + packs[2].items; val a = RefreshRun(rules, order, 5); val moves = mutableListOf<String>()
        repeat(9) { val s = a.step!!; if (it == 3) { a.giveUp(); moves += RefreshRun.GIVE_UP } else { a.tap(0, s.item.picture); moves += "0-${s.item.picture}" } }
        val b = RefreshRun.replay(rules, order, 5, 1, moves.joinToString(" ")); assertEquals(a.step, b.step); assertEquals(a.known, b.known); assertEquals(a.missed, b.missed)
    }

    @Test fun itIsKeptAsItGoesAndAGameSaysNothingAboutWords() {
        val s = store(); s.meet(packs[1].items.map { it.picture }); day = 120; val i = packs[1].items[0]
        Refresh.keep(s, content.common, 100, Answered(i, true), alone = false); assertEquals(120L, s.named[i.picture]); assertTrue(s.words.isEmpty())
        Refresh.keep(s, content.common, 100, Answered(i, true), alone = true); assertTrue(s.words.values.all { it.sure > 0 } && s.words.isNotEmpty())
        // Left after one picture, it goes on with the others the next time.
        assertEquals(i, Refresh.order(content, s, 1).let { o -> val h = Refresh.heard(content, s); o.maxBy { h.getValue(it.picture) } })
    }

    @Test fun itJoinsTheDayWhenEnoughHasRested() {
        val s = store(); s.update { it.withSpectrum(2).withPhase(1, pinned = true).copy(welcomed = true) }; assertFalse(Refresh.due(content, s, day))
        s.meet(packs.flatMap { it.items }.take(Refresh.SITTING).map { it.picture }); assertFalse(Refresh.due(content, s, day)); assertFalse(Refresh.due(content, s, day + 6)); assertTrue(Refresh.due(content, s, day + 7))
        // Doing some of the packs again is hearing them too, so it takes more than one sitting for a whole week of days.
        s.meet(packs.take(8).flatMap { it.items }.map { it.picture }); day += 7; assertTrue((0..6).any { val a = Guide.today(content, emptyList(), s); s.offer(a); val k = a.items.any { it.kind == Act.REFRESH }; a.items.forEach { s.finish(it.key) }; s.addTime(600); day++; k })
        s.hear(s.pictures.drop(10)); assertFalse(Refresh.due(content, s, day))
    }
}
