package app.guftagu

import kotlin.test.*

class PlotsTest {
    private val content = Content { testFiles.getValue(it) }
    private var day = 200L
    private val store = Store(null, { day }) {}.also { s -> s.update { it.withPhase(3) } }
    private val plot = Plots.find("kuan")!!
    private fun Store.today() = Guide.today(content, emptyList(), this).also(::offer).items

    @Test fun everyStoryFromHereHasItsPlotInParts() {
        assertEquals(39, Plots.stories(content).size)
        for (s in Plots.stories(content)) {
            val p = assertNotNull(Plots.find(s.id), s.id); assertTrue(p.parts.size in 2..5, s.id)
            p.parts.forEach { assertTrue(it.length in 100..400 && it.last() in ".!?", "${s.id}: ${it.length} $it") }
        }
        content.bridge.forEach { assertNull(Plots.find(it.id), "${it.id} is known already") }
        // None for a story that isn't there.
        assertEquals(Plots.stories(content).map { it.id }.toSet(), testFiles.getValue("plots.txt").lines().filter { it.startsWith("# plot ") }.map { it.substringAfterLast(' ') }.toSet())
    }

    @Test fun itIsReadAPartADayAndThenHeard() {
        for (n in plot.parts.indices) {
            assertEquals(n, Plots.read(plot, store)); assertEquals(Plots.Step.READ, Plots.step(plot, store)); assertFalse(Plots.known(plot.id, store)); Plots.finish(plot, store)
            assertEquals(if (n < plot.parts.lastIndex) Plots.Step.WAIT else Plots.Step.SLEEP, Plots.step(plot, store)); assertFalse(Plots.waiting(store)); assertNull(Plots.ready(store)); assertTrue(Plots.holds(plot.id, store)); day++; assertTrue(Plots.waiting(store))
        }
        assertEquals(Plots.Step.HEAR, Plots.step(plot, store)); assertEquals("kuan", Plots.ready(store)); assertFalse(Plots.holds(plot.id, store))
        val kept = store.finished.toMap(); Plots.finish(plot, store); assertEquals(kept, store.finished.toMap(), "nothing more to read")
        store.finish("story:kuan"); assertEquals(Plots.Step.HEARD, Plots.step(plot, store)); assertFalse(Plots.waiting(store)); assertNull(Plots.ready(store))
    }

    @Test fun theNextPartCanBeReadAtOnce() {
        repeat(plot.parts.size) { Plots.finish(plot, store) }
        assertTrue(Plots.known(plot.id, store)); assertEquals(plot.parts.size, Plots.read(plot, store)); assertEquals(1, Tally(content, emptyList(), store).plots())
    }

    @Test fun whatIsBeingReadComesFirstAndWhatWasHeardLast() {
        store.finish("story:nawab"); Plots.finish(plot, store)
        val order = Plots.order(content, store).map { it.id }; assertEquals("kuan", order.first()); assertEquals("nawab", order.last()); assertEquals(39, order.toSet().size)
    }

    @Test fun todayAsksForAPartADayAndThenForTheStory() {
        repeat(3) { store.finish("book:tom"); day++ }
        var id = ""; var parts = 0
        while (true) {
            val items = store.today(); val item = items.single { it.kind == Act.PLOT }; id = item.key.split(':')[1]; val p = Plots.find(id)!!
            assertEquals(p.key(parts), item.key); assertTrue(items.none { it.key == "story:$id" }, "not before its plot is known"); assertTrue(items.any { it.kind.stage == Stage.TAKE_IN && it.kind != Act.PLOT }, "it takes nobody's place")
            assertFalse(Guide.done(content, store, item)); Plots.finish(p, store); assertTrue(Guide.done(content, store, item)); assertEquals(items, store.today(), "the list stays as it was")
            parts++; day++; if (parts == p.parts.size) break
        }
        val items = store.today(); assertTrue(items.any { it.key == "story:$id" }); assertTrue(items.none { it.kind == Act.PLOT })
        store.finish("story:$id"); repeat(Plots.REST) { assertTrue(store.today().none { it.kind == Act.PLOT && it.key.split(':')[1] != id }); day++ }
        val next = store.today().single { it.kind == Act.PLOT }.key; assertNotEquals(id, next.split(':')[1]); assertTrue(next.endsWith(":0"))
    }

    @Test fun whatIsTurnedDownOrGivenUpDoesNotComeBack() {
        repeat(3) { store.finish("book:tom"); day++ }
        val item = store.today().single { it.kind == Act.PLOT }; val swapped = Guide.swap(content, emptyList(), store, item); assertTrue(swapped.items.none { it.kind == Act.PLOT })
        day++; Plots.finish(plot, store); day += Plots.HELD; assertFalse(Plots.holds(plot.id, store)); assertNotEquals("kuan", Plots.next(Plots.stories(content), store, true)?.split(':')?.get(1))
        // Who heard the story in the middle of its plot needs no more of it.
        Plots.finish(plot, store); store.finish("story:kuan"); day++; assertFalse(Plots.waiting(store)); assertNull(Plots.next(emptyList(), store, true))
    }

    @Test fun whoWantsNoEnglishIsNotSentToRead() {
        repeat(3) { store.finish("book:tom"); day++ }; Plots.finish(plot, store); day++; store.update { it.copy(urduOnly = true) }
        assertFalse(Plots.waiting(store)); assertTrue(store.today().none { it.kind == Act.PLOT }); assertTrue(Road.of(3, Tally(content, emptyList(), store)).none { it.step.page(Tally(content, emptyList(), store)) == Plots.PAGE })
        store.update { it.copy(urduOnly = false) }; assertTrue(Road.of(3, Tally(content, emptyList(), store)).any { it.step.title == "Know the plot first" })
    }
}
