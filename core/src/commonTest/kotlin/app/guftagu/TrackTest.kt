package app.guftagu

import kotlin.random.Random
import kotlin.test.*

class TrackTest {
    private var day = 20000L
    private val store = Store(null, { day }) {}
    private val seg = Segment(0f, 3f, -1, Line("چائے", "चाय", "", ""))
    private val clip = Clip("a", 1, "Cooking", "Lucknow", "Man", 9f, emptyList(), listOf(seg), emptyList(), emptyList())
    private fun kept(i: Int) = Kept(Line("لفظ" + ('ا' + i), "", "", ""), Line("x", "", "", ""), day)
    private fun track(n: Int, seed: Int = 1) = Track((1..n).map { InLine(kept(it), Example(clip, seg)) }, Random(seed))

    @Test fun roundAndRoundButNeverTwiceRunning() = repeat(20) { seed ->
        val t = track(5, seed); val heard = (1..50).map { t.now!!.also { t.next() } }
        heard.chunked(5).forEach { assertEquals(5, it.toSet().size, "each once in a round") }
        heard.zipWithNext().forEach { (a, b) -> assertNotEquals(a, b) }; assertTrue(heard.chunked(5).toSet().size > 3, "in another order"); assertEquals(50, t.turn)
    }

    @Test fun easyOnesLeaveUntilNoneAreLeft() = repeat(20) { seed ->
        val t = track(6, seed); val dice = Random(seed); var turn = t.turn
        while (t.now != null) { val w = t.now!!; if (dice.nextBoolean()) { t.easy(); assertFalse(w in t.left); assertEquals(w, t.out.last()); assertNotEquals(w, t.now) } else t.next(); assertTrue(t.turn > turn); turn = t.turn; assertEquals(6, t.left.size + t.out.size) }
        assertEquals(6, t.out.toSet().size); t.next(); t.easy(); assertEquals(6, t.out.size)
        val w = t.out[2]; t.back(w); assertEquals(w, t.now); assertEquals(5, t.out.size); t.back(w); assertEquals(1, t.left.size); t.next(); assertEquals(w, t.now, "alone, it comes again")
    }

    @Test fun takingOneOutSkipsNobody() { val t = track(4); val order = t.left; t.next(); t.easy(); assertEquals(order[2], t.now); t.next(); assertEquals(order[3], t.now) }

    @Test fun whichWords() {
        (1..14).forEach { store.keep(kept(it)); day++ }; val all = Track.words(store); assertEquals(14, all.size); assertEquals(kept(14).id, all[0].id, "the latest first")
        store.easy(all[0].id, true); assertEquals(13, Track.words(store).size)
        val copy = Store(store.export(), { day }) {}; assertEquals(13, Track.words(copy).size, "kept in a backup")
        store.easy(all[0].id, false); assertEquals(14, Track.words(store).size)
        store.easy(all[1].id, true); store.drop(all[1].id); store.keep(all[1]); assertEquals(14, Track.words(store).size, "kept anew, it starts anew")
        val e = Example(clip, seg); val f = Example(clip, seg.copy(start = 1f))
        assertEquals(Track.MOST, Track.fill(all, { e }, { fail("not needed") }).size)
        assertEquals(listOf(f, e), Track.fill(all.take(3), { if (it == all[1]) e else null }, { if (it == all[0]) f else null }).map { it.from })
    }
}
