package app.guftagu

import kotlin.js.json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebOwnTest {
    private var today = 100.0
    private var saved: String? = null
    private fun own() = Web({ testFiles[it] ?: "" }, "", "", saved, { today }, { saved = it }).mine

    @Test fun aTellingIsKeptMarkedAndToldAgain() {
        val o = own(); assertNull(o.ask("nothing", 0)); assertNull(o.ask("", 7))
        assertEquals("day/1", o.nextFile()); assertEquals(1, o.told(0.4, "", -1, 0)); o.mark(1, 0.3, "STUCK"); o.mend(1, arrayOf(" a ", "a", "b", "c"))
        val again = o.ask("", 1); assertEquals(1, again.first); assertEquals(listOf("a", "b"), (again.fixes as Array<String>).toList())
        today += 1; assertEquals(1, o.due().id); assertEquals(2, o.told(500.0, "", -1, 1)); assertNull(o.due())
        // Another visit reads the same back.
        val t = own().telling(2); assertEquals(180f, t.it.seconds); assertEquals(1, t.first.id); assertTrue(t.latest as Boolean); assertFalse(own().telling(1).latest as Boolean); assertNull(own().telling(3))
    }

    @Test fun theThreeStoriesWait() {
        val o = own(); val id = Life.STORIES[0].id; o.told(20.0, id, -1, 0)
        assertEquals(90, o.life()[0].asDynamic().wait); today += 90; assertEquals(0, o.life()[0].asDynamic().wait); assertEquals(1, o.ask(id, 0).first, "told again, it is heard beside the first")
    }

    @Test fun aStoryNeedsItsRecording() {
        val o = own(); val id = o.begin("life"); fun step() = o.story(id).step as String
        fun row(n: String, apart: Boolean = false) = json("id" to n, "title" to n, "speaker" to "", "seconds" to 9.0, "createdAt" to 1.0, "apart" to apart)
        o.onward(id); assertEquals("RECORD", step()); o.holds(arrayOf(row("private_1"), row("private_2", true))); assertEquals(1, (o.story(id).free as Array<*>).size, "not one made for something else")
        o.recorded(id, "private_1"); o.onward(id); assertEquals("LISTEN", step()); o.spot(id, false, 3.0, ""); o.spotNote(id, false, 1, "x"); assertEquals("x", o.story(id).unclear[0].note)
        o.holds(emptyArray()); assertEquals("RECORD", step(), "deleted, or in another browser"); o.elsewhere(id); o.onward(id); assertEquals("LISTEN", step())
    }
}
