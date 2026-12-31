package app.guftagu

import kotlin.js.json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What the web version sees of listening without stopping, the level checks, and the lines picked from the recordings. */
class WebPlayTest {
    private var today = 100.0
    private var saved: String? = null
    private fun web() = Web({ testFiles[it] ?: "" }, "", "", saved, { today }, { saved = it })

    @Test fun theShelfPlaysThroughAndCounts() {
        val w = web(); assertFalse(w.play.shelved(true)); listOf("pahaad", "order", "dar").forEach { w.finished("clip", it) }; assertTrue(w.play.shelved(false)); assertEquals(0, w.play.wants(true).size)
        assertEquals(1, (w.play.shelf(10, 0, false, arrayOf("dar")).items as Array<*>).size); assertEquals(3, (w.play.shelf(10, 0, false, null).items as Array<*>).size)
        var end = {}; var at = 0f; var playing = false; val heard = ArrayList<String>()
        val out = json("playing" to { playing }, "at" to { at }, "line" to { 0 }, "stop" to { playing = false }, "play" to { id: String, from: Float, _: Float, onEnd: () -> Unit -> heard += id; at = from; playing = true; end = onEnd })
        val run = w.play.run(out, false); run.start(0); at = 5f; run.pause(); assertEquals(5, w.export().substringAfter("\"listened\":").takeWhile { it.isDigit() }.toInt()); run.play(); assertEquals(3f, at, "it goes back a little")
        repeat(3) { end() }; assertTrue(run.now().over as Boolean); assertEquals(4, heard.size); assertEquals(3, heard.toSet().size)
    }

    @Test fun aNewcomerIsPlacedAndALevelIsLeft() {
        val w = web(); w.phase(3); val p = w.play.placing(); assertEquals(3, p.level); p.record(true); assertEquals(4, p.level); p.record(false); assertEquals(0, p.level); assertEquals(3, p.placed)
        assertTrue(w.play.offer().`try` as Boolean); val c = w.play.check(3, false, false, null); assertTrue(c.id as String in LevelCheck.STORIES); assertTrue(c.tells as Boolean); assertFalse(c.two as Boolean)
        assertTrue(w.play.checked(2, 2, 0, 9, 9).passed as Boolean); assertFalse(w.play.checked(2, 2, 0, 9, 1).passed as Boolean); assertFalse(w.play.checked(2, 2, 9, 9, -1).followed as Boolean)
        w.play.snooze(4); assertFalse(w.play.offer().`try` as Boolean); w.play.moveUp(4); assertEquals(4, w.play.offer().level)
        assertEquals(5, (w.play.check(1, true, true, null).rounds as Array<*>).size)
    }

    @Test fun theOtherFilesAreReadWhenWanted() {
        // The page starts without these two.
        val m = Web({ if (it == "real.txt" || it == "make.txt") "" else testFiles[it] ?: "" }, "", "", null, { today }, {}).more; assertFalse(m.hasReal()); assertFalse(m.hasMakes()); m.loadReal(testFiles.getValue("real.txt")); assertTrue(m.hasReal()); assertNull(m.set("form", "nothing")); val s = m.saying(0); assertTrue(m.saying(1).id != s.id); m.saidIt(s.id as String)
        m.loadMakes(testFiles.getValue("make.txt")); val one = (m.makes()[0].asDynamic().id) as String; assertEquals(3, (m.make(one).parts as Array<*>).size)
    }
}
