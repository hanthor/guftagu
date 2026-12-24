package app.guftagu

import kotlin.test.*

class LifeTest {
    private val child = Life.STORIES[0]; private val journey = Life.STORIES[1]
    private fun told(id: Int, p: Prompt, day: Long, first: Int = 0) = Telling(id, day, 60f, first = first, round = p.id)

    @Test fun everyThreeMonths() {
        assertNull(Life.due(emptyList(), 500), "the learner begins"); val l = listOf(told(1, child, 100), told(2, journey, 90))
        assertNull(Life.due(l, 179)); assertEquals(journey, Life.due(l, 180)); assertEquals(1, Life.wait(l, child, 189)); assertEquals(0, Life.wait(l, Life.STORIES[2], 189))
        val more = l + told(3, journey, 185, 2); assertEquals(child, Life.due(more, 190)); assertEquals(3, Life.last(more, journey)!!.id); assertEquals(85, Life.wait(more, journey, 190))
        assertEquals(90, Life.wait(listOf(told(1, child, 100)), child, 50), "a clock set back doesn't make it longer")
    }
    @Test fun notOfferedTheNextDay() { assertNull(Telling.again(listOf(told(1, child, 100)), 101)); assertNotNull(Telling.again(listOf(Telling(1, 100, 60f)), 101)) }

    @Test fun talksAreKept() {
        val s = Store(null, { 100L }) {}; assertFalse("talks" in s.export()); s.talked(Talk(1, 100, "day", "وہ پانچ بجے اٹھتے ہیں", "\"kheti\" ke baare mein")); s.talked(Talk(2, 100, "food")); s.talked(Talk(2, 100, "food", "x"))
        val copy = Store(s.export(), { 100L }) {}; assertEquals(s.talks.toMap(), copy.talks.toMap()); assertEquals(2, copy.talks.size); copy.untalked(1); assertEquals(setOf(2), copy.talks.keys.toSet())
        copy.restore(Store(null, { 100L }) {}.export()); assertTrue(copy.talks.isEmpty())
    }
    @Test fun everyLineIsWhole() {
        assertEquals(Asking.OPENERS.size, Asking.OPENERS.map { it.first }.toSet().size)
        (Life.STORIES.map { it.line } + Asking.OPENERS.map { it.second } + Asking.MORE).forEach { l -> listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank()) }; assertTrue(l.ur.none { it in 'a'..'z' || it in '\u0900'..'\u097F' }); assertTrue(l.hi.none { it in 'a'..'z' || it in '\u0600'..'\u06FF' }); assertTrue(l.ro.none { it > '\u007F' }) }
    }
}
