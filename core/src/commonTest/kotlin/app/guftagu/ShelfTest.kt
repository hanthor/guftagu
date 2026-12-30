package app.guftagu

import kotlin.test.*

class ShelfTest {
    private var day = 20000L
    private val store = Store(null, { day }) {}
    private fun clip(id: String, seconds: Float = 60f, held: Boolean = false) = Clip(id, 1, "Cooking", "Lucknow", "Man", seconds, emptyList(), listOf(Segment(0f, seconds, -1, Line("چائے", "चाय", "", ""))), emptyList(), emptyList(), held = held)

    @Test fun onlyWhatTheyHaveManaged() {
        val l = listOf(clip("done"), clip("new"), clip("hard"), clip("held", held = true), clip("easy"))
        for (c in l) if (c.id != "new") store.finish("clip:${c.id}")
        store.rate("hard", Felt.HARD, 1, 3); store.rate("easy", Felt.EASY, 3, 3)
        assertEquals(listOf("done", "easy"), Shelf.all(l + l, store).map { it.id })
    }

    @Test fun recentOnesOftenAndOldOnesNowAndThen() {
        val l = (1..60).map { clip("c$it") }
        l.take(40).forEach { store.finish("clip:${it.id}") }; day += 60; l.drop(40).forEach { store.finish("clip:${it.id}") }
        var recent = 0; var old = 0; val met = mutableSetOf<String>()
        repeat(60) { t -> val m = Shelf.mix(l, store, 10, t); assertEquals(10, m.size); assertEquals(10, m.toSet().size); m.forEach { if (it.id.drop(1).toInt() > 40) recent++ else { old++; met += it.id } } }
        assertTrue(recent > old * 2, "$recent recent, $old old"); assertTrue(old > 60, "at least one or so in each mix: $old"); assertTrue(met.size > 30, "and not always the same: ${met.size}")
        assertEquals(Shelf.mix(l, store, 10), Shelf.mix(l.reversed(), store, 10), "settled for the day"); assertNotEquals(Shelf.mix(l, store, 10), Shelf.mix(l, store, 10, 1))
        val m = Shelf.mix(l, store, 10); day++; assertNotEquals(m, Shelf.mix(l, store, 10))
    }

    @Test fun neverLongerThanAskedUnlessOneIsAllThereIs() {
        val l = listOf(clip("a", 500f), clip("b", 400f), clip("c", 30f)); l.forEach { store.finish("clip:${it.id}") }
        repeat(9) { t -> assertTrue(Shelf.mix(l, store, 10, t).sumOf { it.seconds.toInt() } <= 600) }
        assertEquals(1, Shelf.mix(listOf(clip("a", 900f)), store, 10).size); assertTrue(Shelf.mix(emptyList(), store, 10).isEmpty())
    }

    /** A player whose time passes when told. */
    private class Tape : Playing {
        override var playing = false; override var position = 0f; override var failed = false; override var onFail: () -> Unit = {}
        var what = ""; var to = 0f; var end: () -> Unit = {}; val bad = mutableSetOf<String>()
        override fun on(clip: Clip) = clip.id == what
        override fun on(clip: Clip, from: Float) = on(clip)
        override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) { failed = clip.id in bad; playing = !failed; what = clip.id; position = from; this.to = to; end = onEnd }
        override fun stop() { playing = false }
        fun pass(seconds: Float) { var left = seconds; while (playing && left > 0) { val n = minOf(left, to - position); position += n; left -= n; if (position >= to) { playing = false; end() } } }
    }

    @Test fun keepListeningPlaysWhatIsNewAtTheLevelFirst() {
        val content = Content { testFiles.getValue(it) }
        val l = listOf(clip("short", 10f), clip("mid", 30f), clip("long", 60f), clip("held", 30f, held = true), clip("hard", 30f), clip("old", 30f))
        store.rate("hard", Felt.HARD, 1, 3); store.finish("clip:old"); day += 1
        fun ids(level: Int) = Flow.queue(l + l, content, store, level).map { it.id }
        assertEquals(emptyList(), ids(1))
        assertEquals(listOf("short", "mid", "old"), ids(2), "a step above, once the level's own are through")
        assertEquals(listOf("mid", "short", "long", "old"), ids(3))
        store.played(l[1]); assertEquals(listOf("short", "long", "old", "mid"), ids(3))
        assertEquals(listOf("old"), Shelf.all(l, store).map { it.id }, "only listening doesn't put it on the shelf")
        store.addListening(Flow.GOAL * 60); assertTrue(Flow.ITEM in store.log().done)
        val other = Store(null, { day }) {}; other.merge(store.export())
        assertEquals(Flow.GOAL * 60, other.listened); assertEquals(Flow.GOAL * 60, other.log().listened)
    }

    @Test fun itPlaysThroughByItself() {
        val t = Tape(); var heard = 0; val r = ShelfRun(t) { heard += it }; var told = 0; r.changed = { told++ }
        val l = listOf(clip("a", 10.4f), clip("b", 20.4f), clip("c", 30.4f))
        r.start(l); assertTrue(r.on); t.pass(15f); assertEquals("b", r.clip!!.id); assertEquals(4.6f, r.position, .01f)
        r.pause(); assertFalse(t.playing); assertFalse(r.on); assertEquals(15, heard); assertEquals(2.6f, r.position, .01f)
        r.toggle(); t.pass(100f); assertTrue(r.over); assertFalse(r.on); assertEquals(63, heard, "61 seconds, and two of them twice"); assertTrue(told >= 5)
        r.play(); assertEquals("a", r.clip!!.id); assertFalse(r.over); r.stop(); assertNull(r.clip); assertFalse(t.playing)
    }

    @Test fun onAndBack() {
        val t = Tape(); val r = ShelfRun(t) {}; r.start(listOf(clip("a"), clip("b"), clip("c")), 1); assertEquals("b", t.what)
        t.pass(10f); r.back(); assertEquals("b" to 0f, t.what to t.position); r.back(); assertEquals("a", t.what); r.back(); assertEquals("a", t.what)
        r.next(); r.pause(); r.next(); assertEquals("c", t.what); assertTrue(r.on); r.next(); assertTrue(r.over); assertFalse(t.playing)
    }

    @Test fun whatWontPlayIsPassedOver() {
        val t = Tape().apply { bad += listOf("a", "c") }; val r = ShelfRun(t) {}
        r.start(listOf(clip("a"), clip("b"), clip("c"))); assertEquals("b", r.clip!!.id); t.pass(60f); assertTrue(r.over); assertFalse(r.on)
        r.start(listOf(clip("b"), clip("d"))); t.pass(5f); t.playing = false; t.failed = true; t.onFail(); assertEquals("d", t.what, "one that gives out halfway"); assertTrue(r.on)
        t.bad += "b"; r.start(listOf(clip("a"), clip("b"))); assertTrue(r.over); assertFalse(r.on)
    }
}
