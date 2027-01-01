package app.guftagu

import kotlin.math.hypot
import kotlin.test.*

class PlacesTest {
    private val content = Content { testFiles.getValue(it) }
    private val all = content.boards
    private val room = all.first { it.id == "room" }

    /** Goes through a session, answering as [right] says, and hands each step to [see]. Says what was answered. */
    private fun play(board: Board, seed: Int, right: (MoveStep) -> Boolean = { true }, see: (MoveRun, MoveStep) -> Unit = { _, _ -> }): Pair<MoveRun, String> {
        val run = MoveRun(board, seed); val answers = mutableListOf<String>()
        while (true) {
            val s = run.step ?: break; see(run, s); val ok = s.part == Moving.LOOK || right(s)
            val place = if (ok || s.part == Moving.PUT) s.place else s.places.first { it != s.place }; val thing = if (ok || s.part != Moving.PUT) s.thing else s.things.first { it != s.thing }
            val a = if (s.part == Moving.PUT) "${thing.id}>${place.id}" else place.id
            assertEquals(ok, run.take(a), a); answers += a; assertTrue(answers.size < 300, "never ends")
        }
        return run to answers.joinToString(" ")
    }

    @Test fun thereIsARoomAMarketAndATown() {
        assertEquals(listOf("room", "market", "town"), all.map { it.id })
        // Between them, everything the entry in docs/spec/phase-1.md names.
        assertEquals(setOf("in", "on", "under", "beside", "front", "behind"), all.flatMap { it.places }.map { it.how }.toSet())
        all.forEach { b ->
            assertTrue(b.places.size >= 6 && b.things.size == 4 && b.needs.isNotBlank(), b.id); assertTrue(b.cover in content.art.pictures, b.cover)
            assertEquals(b.places.size, b.places.map { it.id }.toSet().size); assertEquals(4, b.things.map { it.id }.toSet().size)
            // One thing on the board has several places, so that hearing its name alone isn't enough.
            assertTrue(b.places.groupBy { it.by }.values.any { it.size >= 2 }, b.id)
            (b.places.map { it.line } + b.things.map { it.line }).forEach { l -> listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), "$l") } }
        }
    }

    @Test fun placesCanBeToldApartByAFinger() = all.forEach { b ->
        b.places.forEach { p ->
            assertTrue(p.spot.x in 8f..112f && p.spot.y in 8f..75f, "${b.id}: ${p.id}")
            b.places.forEach { q -> if (p !== q) assertTrue(hypot(p.spot.x - q.spot.x, p.spot.y - q.spot.y) >= 15, "${b.id}: ${p.id} and ${q.id}") }
        }
    }

    @Test fun everythingStandsWhereItWasPut() = all.forEach { b ->
        val bare = b.picture(content.art.drawings, emptyMap()).shapes
        b.places.forEach { p -> b.things.forEach { t ->
            val shapes = b.picture(content.art.drawings, mapOf(p to t)).shapes; val new = shapes - bare.toSet(); assertTrue(new.isNotEmpty(), "${t.id} ${p.id}")
            val box = new.map { ArtPath(it.path).box }.reduce { a, o -> a.and(o) }
            assertTrue(box.left >= -.5f && box.right <= 120.5f && box.top >= 0 && box.bottom <= 80.5f, "${b.id}: ${t.id} ${p.id} $box")
            assertEquals(p.spot.x, box.middle, 2.5f); assertEquals(p.spot.floor, box.bottom, 1.5f)
            // Something is drawn over what is inside or behind, and nothing over the rest but what stands in front.
            if (p.how == "in" || p.how == "behind") assertTrue(shapes.indexOfLast { it in new } < shapes.lastIndex, "${t.id} ${p.id}")
        } }
    }

    @Test fun itIsSaidInWholeSentences() {
        val ball = room.things[0]; val under = room.places.first { it.id == "under_table" }
        assertEquals(Line("گیند میز کے نیچے ہے۔", "गेंद मेज़ के नीचे है।", "gend mez ke neeche hai.", "The ball is under the table."), room.isAt(ball, under))
        assertEquals("Put the ball under the table.", room.put(ball, under).en); assertEquals("अब गेंद मेज़ के नीचे रखिए।", room.put(ball, under, now = true).hi)
        assertEquals(room.places.size, room.lines.toSet().size)
    }

    @Test fun placesComeTwoAndThenOneMoreAndThingsAfterThem() = all.forEach { b -> repeat(30) { seed ->
        var places = 0; var things = 1; var put = false; var last: MoveStep? = null
        play(b, seed) { run, s ->
            assertTrue(run.places - places in 0..1 && run.things - things in 0..1)
            if (run.places > places) { assertEquals(Moving.LOOK, s.part); assertEquals(b.places[run.places - 1], s.place); assertEquals(b.things[0], s.thing); assertFalse(put) }
            if (run.things > things) { assertEquals(Moving.LOOK, s.part); assertEquals(b.things[run.things - 1], s.thing); assertEquals(b.places.size, run.places) }
            if (s.part == Moving.WHERE) assertTrue(run.places >= 2)
            // While looking, the thing is where the voice says. While asking, it isn't, and nothing else is there either.
            if (s.part == Moving.LOOK) assertEquals(s.thing, s.at[s.place]) else assertNull(s.at[s.place])
            if (s.part == Moving.PUT) { put = true; assertTrue(s.things.size >= 2, "which thing has to be heard too"); assertEquals(b.places, s.places) }
            if (last?.part == Moving.PUT && s.part == Moving.PUT) assertNotEquals(last!!.thing, s.thing)
            if (last?.part != Moving.LOOK && last != null) assertNotEquals(last!!.say.hi, s.say.hi)
            places = run.places; things = run.things; last = s
        }
        assertEquals(b.places.size, places); assertEquals(b.things.size, things)
    } }

    @Test fun thingsStayWhereTheyArePutUntilTheyAreMoved() = all.forEach { b -> repeat(30) { seed ->
        var before: Map<Site, Movable>? = null; var moves = 0; val used = mutableSetOf<Site>()
        val (run, answers) = play(b, seed) { _, s ->
            if (s.part == Moving.PUT) { before?.let { assertEquals(it, s.at) }; if (s.thing in s.at.values) moves++; used += s.place }
            before = if (s.part == Moving.WHERE) null else if (s.part == Moving.PUT || s.at.size > 1 || before != null) s.after else null
        }
        assertEquals(b.places.toSet(), used, "something is put in every place"); assertTrue(moves > 0, "nothing was moved")
        assertEquals(before, run.now); assertEquals(b.things.toSet(), run.now.values.toSet()); assertEquals(b.places.size, run.known); assertTrue(run.missedLines.isEmpty())
        assertTrue(answers.split(' ').size in 20..70, "${answers.split(' ').size} steps")
    } }

    @Test fun aMissIsShownAndAskedForAgain() {
        val run = MoveRun(room, 2); repeat(2) { run.take(run.step!!.place.id) }
        val s = run.step!!; assertEquals(Moving.WHERE, s.part); assertFalse(run.tap(s.places.first { it != s.place }))
        assertEquals(Moving.LOOK, run.step!!.part); assertEquals(s.place, run.step!!.place)
        assertFalse(run.tap(s.places.first { it != s.place }), "only the right one does anything while looking"); assertEquals(s.place, run.step!!.place)
        run.tap(s.place); var back = false; while (run.places == 2) { val n = run.step!!; if (n.part == Moving.WHERE && n.place == s.place) back = true; run.take(n.place.id) }
        assertTrue(back); assertTrue(s.place.line in run.missedLines)
    }

    @Test fun theWrongThingIsNotTheWrongPlace() {
        val run = MoveRun(room, 5); while (run.step!!.part != Moving.PUT) run.take(run.step!!.place.id)
        val s = run.step!!; assertFalse(run.put(s.things.first { it != s.thing }, s.place))
        assertEquals(listOf(s.thing.line), run.missedLines); assertEquals(s.thing, run.step!!.at[s.place])
    }

    @Test fun itEndsHoweverItGoes() = all.forEach { b -> repeat(10) { seed ->
        play(b, seed, { false }).let { (run, _) -> assertEquals(0, run.known) }
        play(b, seed, { it.say.en.length % 3 != 0 }); var n = 0; play(b, seed, { n++ % 2 == 0 })
        val helped = MoveRun(b, seed); var k = 0; while (helped.step != null) { helped.take(if (k % 3 == 2) "-" else "+"); assertTrue(++k < 300) }
    } }

    @Test fun theSameAnswersGiveTheSameSession() {
        var n = 0; val (run, answers) = play(room, 11, { n++ % 4 != 3 }); val again = MoveRun.replay(room, 11, answers)
        assertNull(again.step); assertEquals(run.now, again.now); assertEquals(run.missedLines, again.missedLines)
        val half = answers.split(' ').let { it.take(it.size / 2) }; val part = MoveRun(room, 11); half.forEach(part::take); assertEquals(part.step, MoveRun.replay(room, 11, half.joinToString(" ")).step)
    }

    @Test fun aHelperSeesHowItShouldBe() {
        val run = MoveRun(room, 3); while (run.step!!.part != Moving.PUT) run.did(true)
        val s = run.step!!; assertEquals(s.thing, s.after[s.place]); assertEquals(1, s.after.values.count { it == s.thing }); run.did(true); assertEquals(s.after, run.now)
        val t = run.step!!; if (t.part == Moving.PUT) { run.did(false); assertEquals(Moving.LOOK, run.step!!.part) }
    }

    @Test fun aBeginnerIsOfferedTheRoomOnceTheyKnowSomeNames() {
        var day = 100L; val store = Store(null, { day }) {}
        store.update { it.withSpectrum(2).withPhase(1, pinned = true).copy(welcomed = true) }
        assertTrue(Guide.today(content, emptyList(), store).items.none { it.kind == Act.PUT })
        content.pointing.take(2).forEach { store.finish(it.key) }; day++
        val key = (0..6).firstNotNullOfOrNull { val a = Guide.today(content, emptyList(), store); store.offer(a); val k = a.items.find { it.kind == Act.PUT }?.key; a.items.forEach { store.finish(it.key) }; store.addTime(600); day++; k }
        assertEquals(room.key, key); store.finish(room.key); assertEquals("market", Board.next(all, store, day)!!.id)
    }
}
