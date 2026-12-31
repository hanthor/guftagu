package app.guftagu

import kotlin.test.*

class HalvesTest {
    private val content = Content { testFiles.getValue(it) }
    private val drawings = content.art.drawings
    private fun boards(kind: BarrierKind) = (0 until 300).map { Barrier.build(kind, 1000 + it * 37, it % 5, content.halves) }
    private val Line.all get() = listOf(ur, hi, ro, en)

    @Test fun thereAreThreeMoreGames() {
        assertEquals(listOf("grid16", "bazaar", "train", "place", "draw", "differ"), Barrier.kinds(content.halves).map { it.wire })
        // A language without boards has only the first three.
        assertEquals(3, Barrier.kinds(Halves.NONE).size); assertFailsWith<IllegalArgumentException> { Barrier.build(BarrierKind.DRAW, 5) }
        BarrierKind.entries.filter { it.scene }.forEach { k -> assertEquals(Barrier.build(k, 77, 2, content.halves), Barrier.build(k, 77, 2, Content { testFiles.getValue(it) }.halves)) }
    }

    @Test fun roundsGoThroughTheRoomTheMarketAndTheTown() = listOf(BarrierKind.PLACE, BarrierKind.DIFFER).forEach { k ->
        assertEquals(setOf("room", "market", "town"), (0..2).map { Barrier.build(k, 4242, it, content.halves).scene!!.board.id }.toSet())
    }

    @Test fun fourThingsGoToPlacesThatOnlyOneSideKnows() = boards(BarrierKind.PLACE).forEach { b ->
        val h = BarrierRole.HELPER; val l = BarrierRole.LEARNER; val s = b.scene!!
        assertEquals(4, b.slots.size); assertEquals(4, b.slots.map { it.answer }.toSet().size); assertEquals(4, b.slots.indices.map { b.thing(it) }.toSet().size)
        assertEquals(s.mine, b.standing(h, emptyMap())); assertTrue(b.standing(l, emptyMap()).isEmpty()); assertTrue(b.facts(l).isEmpty())
        // What is said is where the thing goes.
        b.facts(h).forEachIndexed { i, f -> assertEquals(s.board.put(b.thing(i), s.board.places.first { it.id == b.slots[i].answer }), f.line) }
        // Each of two players has half of them on the board.
        val known = listOf(BarrierRole.PEER_A, BarrierRole.PEER_B).map { b.standing(it, emptyMap()) }; assertEquals(listOf(2, 2), known.map { it.size }); assertEquals(s.mine, known[0] + known[1])
        val picks = b.slots.associate { it.index to it.answer }; assertEquals(4, b.right(l, picks)); assertEquals(s.mine, b.standing(l, picks))
        assertEquals(3, b.right(l, picks + (0 to s.board.places.first { it !in s.mine }.id)))
    }

    @Test fun twoPicturesDifferInThreePlaces() {
        val kinds = mutableSetOf<Boolean>()
        boards(BarrierKind.DIFFER).forEach { b ->
            val s = b.scene!!; val differ = s.board.places.filter { s.mine[it] != s.theirs[it] }
            assertEquals(Halves.DIFFERENT, differ.size); assertEquals(differ.map { it.id }, b.slots.map { it.answer }); assertTrue(s.board.places.count { s.mine[it] != null && s.mine[it] == s.theirs[it] } >= 2)
            // A colour, a thing, and something that is gone.
            val both = differ.filter { it in s.mine && it in s.theirs }; assertEquals(2, both.size); kinds += s.mine.size > s.theirs.size
            assertEquals(setOf(true, false), both.map { s.mine.getValue(it).id == s.theirs.getValue(it).id }.toSet())
            both.forEach { p -> val (x, y) = listOf(s.mine, s.theirs).map { it.getValue(p).drawn.split(' ') }; assertEquals(1, x.zip(y).count { (m, n) -> m != n }) }
            // Nothing is twice on a picture in the same colour, so every sentence is about one thing.
            listOf(s.mine, s.theirs).forEach { m -> assertEquals(m.size, m.values.map { it.drawn }.toSet().size) }
            val said = listOf(BarrierRole.HELPER, BarrierRole.PEER_B).map { r -> b.facts(r).map { it.line } }; assertEquals(3, said[0].zip(said[1]).count { (x, y) -> x != y })
            assertEquals(s.theirs, b.standing(BarrierRole.LEARNER, emptyMap())); assertTrue(b.facts(BarrierRole.LEARNER).isEmpty())
        }
        assertEquals(setOf(true, false), kinds)
    }

    @Test fun theDifferencesCanBeFoundInAnyOrder() {
        val b = Barrier.build(BarrierKind.DIFFER, 9, 0, content.halves); val same = b.scene!!.board.places.first { p -> b.slots.none { it.answer == p.id } }.id
        listOf(BarrierRole.LEARNER, BarrierRole.PEER_A, BarrierRole.PEER_B).forEach { r ->
            var picks = emptyMap<Int, String>(); fun tap(id: String) { b.mark(picks, id)?.let { picks = picks + it } }
            tap(b.slots[2].answer); tap(same); tap(b.slots[0].answer); assertEquals(2, b.right(r, picks))
            assertNull(b.mark(picks, b.slots[1].answer)); tap(same); tap(b.slots[1].answer); assertEquals(3, b.right(r, picks))
        }
    }

    @Test fun aDrawingHasFourThingsApartFromEachOther() = boards(BarrierKind.DRAW).forEach { b ->
        assertEquals(4, b.sheet.size); assertEquals(4, b.sheet.map { it.at }.toSet().size); assertEquals(4, b.sheet.map { it.drawn }.toSet().size)
        val boxes = b.sheet.map { p -> p.shapes(drawings).map { ArtPath(it.path).box }.reduce { a, o -> a.and(o) } }
        boxes.forEachIndexed { i, x -> assertTrue(x.left >= 1 && x.right <= 119 && x.top >= 1 && x.bottom <= 79, "${b.sheet[i].line.en} $x"); assertTrue(x.width >= 4.5f && x.height >= 4.5f, "${b.sheet[i].line.en} $x")
            boxes.drop(i + 1).forEach { y -> assertTrue(x.right <= y.left + 1 || y.right <= x.left + 1 || x.bottom <= y.top + 1 || y.bottom <= x.top + 1, "$x $y") } }
        // A learner begins with an empty sheet, and each of two players with half of the things.
        assertTrue(b.drawing(BarrierRole.LEARNER, drawings).shapes.isEmpty()); val whole = b.drawing(BarrierRole.HELPER, drawings); assertEquals(whole, b.drawing(BarrierRole.LEARNER, drawings, whole = true))
        assertEquals(whole.shapes.toSet(), listOf(BarrierRole.PEER_A, BarrierRole.PEER_B).flatMap { b.drawing(it, drawings).shapes }.toSet())
    }

    @Test fun everythingIsSaidInWholeSentences() {
        val sheets = boards(BarrierKind.DRAW).flatMap { it.sheet }.map { it.line }.toSet()
        listOf("ऊपर बाईं तरफ़ एक बड़ी मछली है।", "नीचे दाईं तरफ़ दो तारे हैं।", "बीच में सूरज है।", "नीचे बाईं तरफ़ तीन मछलियाँ हैं।").forEach { x -> assertTrue(sheets.any { it.hi == x }, x) }
        assertTrue(sheets.any { it.en == "At the bottom on the left there are three fish." } && sheets.any { it.en == "At the top on the left there is an umbrella." })
        val said = boards(BarrierKind.DIFFER).flatMap { b -> b.facts(BarrierRole.HELPER) + b.facts(BarrierRole.PEER_B) }.map { it.line }.toSet()
        listOf("नीली गेंद मेज़ के नीचे है।", "नीला कप मेज़ के नीचे है।", "मेज़ के नीचे कुछ नहीं है।").forEach { x -> assertTrue(said.any { it.hi == x }, x) }
        assertTrue(said.any { it.en == "There's nothing under the table." })
        (sheets + said).forEach { l -> l.all.forEach { assertTrue(it.isNotBlank() && "  " !in it, "$l") } }
    }

    @Test fun aDrawingGoesToTheOtherPhoneAsAPick() {
        val drawn = SketchData.encode(SketchData(strokes = listOf(SketchStroke(points = listOf(SketchPoint(.1f, .2f), SketchPoint(.3f, .4f))))))
        val frame = PairProtocol.ControlFrame.BarrierPick("s", 0, Barrier.sheetOf(BarrierRole.LEARNER), drawn, BarrierRole.LEARNER.wire); assertEquals(frame, PairProtocol.decodeFrame(PairProtocol.encodeFrame(frame)))
        val state = BarrierSync.apply(BarrierSync.start(PairProtocol.ControlFrame.BarrierStart("s", BarrierRole.LEARNER.wire, "draw", 7), BarrierRole.HELPER), frame)
        assertEquals(BarrierKind.DRAW, state.kind); assertEquals(1, SketchData.decode(state.peerPicks.getValue(Barrier.sheetOf(BarrierRole.LEARNER)))!!.strokes.size)
        assertNotEquals(Barrier.sheetOf(BarrierRole.PEER_A), Barrier.sheetOf(BarrierRole.PEER_B))
    }
}
