package app.guftagu

import kotlin.test.*

/** The app's own reason for a permission, shown before the phone's question. */
class SayFirstTest {
    private val first = SayFirst()
    private var asked = 0

    @Test fun whileThePhoneHasYetToAskTheReasonComesFirstAndItAsksOnce() {
        first.before(true, "why") { asked++ }
        assertEquals("why", first.why); assertEquals(0, asked)
        first.go(); first.go()
        assertNull(first.why); assertEquals(1, asked)
    }

    @Test fun onceThePhoneHasItsAnswerNothingExtraIsShown() {
        first.before(false, "why") { asked++ }
        assertNull(first.why); assertEquals(1, asked)
    }

    @Test fun whatWasCancelledNeverAsks() {
        first.before(true, "why") { asked++ }
        first.drop(); first.go()
        assertNull(first.why); assertEquals(0, asked)
    }

    @Test fun aLaterAttemptTakesThePlaceOfAnEarlierOne() {
        var earlier = false
        first.before(true, "why") { earlier = true }
        first.before(true, "why") { asked++ }
        first.go(); first.go()
        assertFalse(earlier); assertEquals(1, asked)
    }
}
