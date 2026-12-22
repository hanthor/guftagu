package app.guftagu

import kotlin.test.*

/** What the phones must agree on. */
class SharedTest {
    /** Written by the Android app 1.4, before this code was shared. */
    @Test fun progressFromVersion14Loads() {
        val s = Store(null, { 20446L }) {}
        s.restore(testFiles.getValue("backup-1.4.json"))
        assertEquals(52, s.memory.size)
        assertEquals(Memory(4.546029441066126, 5.108058534895454, 20444, 20449, 2, 0), s.memory["mehmaan0:P"])
        assertEquals(Memory(8.2956, 1.0, 20442, 20450, 1, 0), s.memory["mehmaan0:L"])
        assertEquals(DayLog(10, 8, 5, 62, setOf("talk:mehmaan", "script:3")), s.days[20441])
        assertEquals(6, s.days.size)
        assertEquals(mapOf("talk:mehmaan" to 20441L, "script:3" to 20441L), s.finished.toMap())
        assertEquals(mapOf("آپ/\"\\" to 12), s.scriptMisses.toMap())
        assertEquals(Settings(showRo = false, feminine = true, newPerDay = 5, voice = "hi", welcomed = true, urduOnly = true,
            nudges = Nudges(1110, setOf(1, 2, 3, 6), true, 3, true, false, 8, 22, true)), s.settings)
        val again = Store(s.export(), { 20446L }) {}
        assertEquals(s.memory.toMap(), again.memory.toMap()); assertEquals(s.settings, again.settings)
    }

    @Test fun numbersAndWordsGoWhereTheyShould() {
        val t = Tongue(Words("%d of %s | %d ur %s | %d hi %s"), urduOnly = false, devanagari = false)
        assertEquals("3 of chai", t.say("%d of %s", 3, "chai"))
        assertEquals("a $1 %d b", t.say("a %s b", "$1 %d"), "what goes in is left as it is")
        assertEquals("2:05", t.say("%d:%02d", 2, 5)); assertEquals("100%", t.say("100%"))
        assertEquals("0:07", clock(6.5f)); assertEquals("18:00", clock(1080f))
    }
}
