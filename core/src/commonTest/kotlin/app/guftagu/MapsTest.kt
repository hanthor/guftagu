package app.guftagu

import kotlin.math.abs
import kotlin.test.*

class MapsTest {
    private val content = Content { testFiles.getValue(it) }
    private val all = content.maps
    private val near = all.first { it.id == "near" }; private val river = all.first { it.id == "river" }; private val city = all.first { it.id == "city" }
    private fun TownMap.halt(id: String) = halts.first { it.id == id }
    private fun TownMap.place(name: String) = places.first { it.drawn == name }
    private fun TownMap.goes(at: String, facing: Heading, vararg orders: Order) = follow(Parked(halt(at), facing), orders.toList()).joinToString("") { it.to.at.id }

    /** Goes through a session, right or wrong as [right] says, and hands each step to [see]. Any of the right answers is chosen, by [pick]. */
    private fun play(map: TownMap, seed: Int, right: (WayStep) -> Boolean = { true }, pick: (WayStep) -> Reached = { it.goals.first() }, see: (WayRun, WayStep) -> Unit = { _, _ -> }): Pair<WayRun, String> {
        val run = WayRun(map, seed); val answers = mutableListOf<String>()
        while (true) {
            val s = run.step ?: break; see(run, s)
            val good = s.showing || right(s)
            val a = if (s.showing) s.goals[0].to.at else if (good) pick(s).to.at else map.halts.first { h -> h != s.from.at && s.goals.none { it.to.at == h } }
            assertEquals(good, run.take(a.id)); answers += a.id; assertTrue(answers.size < 300, "never ends")
        }
        return run to answers.joinToString(" ")
    }

    @Test fun mapsAreWhole() {
        assertTrue(all.size >= 3); assertEquals(Bearing.entries.toSet(), all.flatMap { it.ways }.toSet())
        all.forEach { m ->
            assertTrue(m.places.size >= 6); assertEquals(Bearing.TO, m.ways[0]); assertEquals(m.ways.size, m.ways.toSet().size); assertTrue(m.cover in content.art.pictures)
            // Far enough apart for a finger, and inside the map.
            m.halts.forEach { a -> assertTrue(a.x in 7.5f..112.5f && a.y in 7.5f..75f, a.id); m.halts.forEach { b -> if (a != b) assertTrue(abs(a.x - b.x) >= 15 || abs(a.y - b.y) >= 15, "${m.id} ${a.id} ${b.id}") } }
            m.halts.forEach { h -> assertTrue(Heading.entries.count { m.next(h, it) != null } >= 2, "${m.id} ${h.id} is a dead end"); Heading.entries.forEach { w -> m.next(h, w)?.let { assertEquals(h, m.next(it, w.back)) } } }
            m.places.forEach { p -> assertTrue(content.art.drawings.standing(p.drawn, p.spot.x, p.spot.floor, p.spot.high).isNotEmpty()); assertEquals(p.at.x, p.spot.x); assertTrue(p.at.y - p.spot.floor in 5f..8f) }
            m.lines.forEach { l -> listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue('@' !in it && it.isNotBlank(), it) } }
        }
    }

    @Test fun whatIsSaidMeansOneThing() {
        val bank = Order(Bearing.PAST, river.place("bank")); val right = Order(Bearing.RIGHT); val left = Order(Bearing.LEFT)
        assertEquals("ba", near.goes("c", Heading.WEST, Order(Bearing.STRAIGHT))); assertEquals("a", river.goes("c", Heading.WEST, bank)); assertEquals("", river.goes("a", Heading.WEST, bank))
        // Right and left are the driver's own.
        assertEquals("c", near.goes("h", Heading.EAST, left)); assertEquals("m", near.goes("h", Heading.EAST, right)); assertEquals("gf", near.goes("h", Heading.SOUTH, right))
        // Between two corners it is the next one, and further on if there is no road there.
        assertEquals("c", near.goes("g", Heading.EAST, left)); assertEquals("je", near.goes("n", Heading.EAST, left)); assertEquals("", near.goes("n", Heading.EAST, right))
        assertEquals("ij", near.goes("g", Heading.EAST, Order(Bearing.CROSS))); assertEquals("", near.goes("b", Heading.EAST, Order(Bearing.CROSS)), "only three roads meet there"); assertEquals("", near.goes("h", Heading.EAST, Order(Bearing.CROSS)))
        assertEquals("pqr", river.goes("n", Heading.EAST, Order(Bearing.BRIDGE))); assertEquals("onm", river.goes("p", Heading.WEST, Order(Bearing.BRIDGE))); assertEquals("", river.goes("n", Heading.WEST, Order(Bearing.BRIDGE)))
        assertEquals("n", river.goes("b", Heading.WEST, Order(Bearing.TO, river.place("sweet_shop"))), "anywhere on the map")
        // One after another.
        assertEquals("d", city.goes("h", Heading.EAST, Order(Bearing.BRIDGE), left)); assertEquals("q", river.goes("i", Heading.SOUTH, left, Order(Bearing.STOP, river.place("fort"))))
        assertEquals("e", near.goes("l", Heading.EAST, Order(Bearing.PAST, near.place("house")), left).takeLast(1)); assertEquals("", near.goes("l", Heading.EAST, Order(Bearing.TO, near.place("school")), right), "on the way, only what lies ahead")
        assertEquals("Go past the bank, then turn right.", river.say(listOf(bank, right)).en); assertEquals("बैंक से आगे जाइए, फिर दाएँ मुड़िए।", river.say(listOf(bank, right)).hi)
    }

    @Test fun eachThingIsShownBeforeItIsAskedFor() = all.forEach { m -> var threes = 0; repeat(30) { seed ->
        val met = mutableSetOf<Bearing>(); var open = 0; var longest = 0
        val (run) = play(m, seed, pick = { it.goals.random(kotlin.random.Random(seed)) }) { r, s ->
            assertTrue(r.open - open <= 1); open = r.open; assertTrue(s.goals.isNotEmpty())
            s.orders.forEach { if (s.showing) met += it.way else assertTrue(it.way in met, "${it.way} wasn't shown") }
            assertTrue(s.goals.none { it.to.at == s.from.at }); longest = maxOf(longest, s.orders.size)
            if (s.orders.size > 1) { assertEquals(m.ways.size, r.open); assertTrue(s.goals.size <= s.orders.size) }
            assertTrue(s.trail.zipWithNext().all { (a, b) -> a != b && (a.x == b.x || a.y == b.y) }, "the trail leaves the road")
        }
        assertEquals(m.ways.toSet(), met); assertTrue(longest in 2..3); if (longest == 3) threes++; assertEquals(m.ways.size, run.known); assertTrue(run.missedLines.isEmpty()); assertEquals(m.ways.size, run.knownLines.size); assertEquals(1f, run.progress)
    }; assertTrue(threes >= 24, "${m.id}: only $threes of 30 come to three parts") }

    @Test fun itIsSoonDoneByThoseWhoKnow() = all.forEach { m -> repeat(30) { seed -> var n = 0; play(m, seed) { _, _ -> n++ }; assertTrue(n in 20..60, "$n steps") } }

    @Test fun aMissIsShownAndComesBack() = all.forEach { m -> repeat(20) { seed ->
        var missed: WayStep? = null; var shown = false; var back = false; var k = 0
        val (run) = play(m, seed, { s -> s.orders.size > 1 || k++ != 6 }) { _, s ->
            if (missed != null && !shown) { shown = true; assertEquals(missed!!.copy(showing = true), s) } else if (shown && s.orders.any { it.way == missed!!.orders[0].way }) back = true
            if (missed == null && !s.showing && s.orders.size == 1 && k == 6) missed = s
        }
        assertTrue(shown && back); assertEquals(m.ways.size - 1, run.known, "${m.id} $seed"); assertEquals(1, run.missedLines.size)
    }; repeat(20) { seed -> val (run) = play(m, seed, { false }); assertEquals(0, run.known) } }

    @Test fun aGuideSaysHowItWent() = all.forEach { m ->
        val run = WayRun(m, 4); var k = 0; while (run.step != null) { run.take(if (run.step!!.showing || k % 3 != 2) "+" else "-"); assertTrue(++k < 300) }
        assertTrue(run.known in 0 until m.ways.size + 1)
    }

    @Test fun aSessionCanBeOpenedAgain() {
        var n = 0; val (run, answers) = play(river, 11, { n++ % 9 != 8 })
        assertEquals(run.known, WayRun.replay(river, 11, answers).known); assertNull(WayRun.replay(river, 11, answers).step)
        val part = answers.split(' ').take(9); assertEquals(WayRun(river, 11).also { r -> part.forEach(r::take) }.step, WayRun.replay(river, 11, part.joinToString(" ")).step)
    }

    @Test fun todayOffersItOnceTheBoardsAreDone() {
        var day = 10L; val store = Store(null, { day }) {}; store.update { it.copy(welcomed = true, level = 1, phase = 1) }
        assertTrue(Guide.today(content, emptyList(), store).items.none { it.kind == Act.WAY })
        content.pointing.take(3).forEach { store.finish(it.key) }; content.boards.forEach { store.finish(it.key) }; day++
        val key = (0..8).firstNotNullOfOrNull { val a = Guide.today(content, emptyList(), store); store.offer(a); val k = a.items.find { it.kind == Act.WAY }?.key; a.items.forEach { store.finish(it.key) }; store.addTime(600); day++; k }
        assertEquals(near.key, key); store.finish(near.key); assertEquals("river", TownMap.next(all, store, day)!!.id)
    }
}
