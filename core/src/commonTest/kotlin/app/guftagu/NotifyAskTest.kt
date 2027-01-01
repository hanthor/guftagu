package app.guftagu

import kotlin.test.*

class NotifyAskTest {
    private val store = Store(null, { 20446L }) {}
    private fun choose(n: Nudges) = store.update { it.copy(nudges = n) }
    private fun ask(allowed: Allowed) = NotifyAsk.of(store, allowed)

    @Test fun asksOnlyAfterPractisingAndChoosingReminders() {
        assertEquals(NotifyAsk.WAIT, ask(Allowed.UNASKED), "neither")
        choose(Nudges.ON); assertEquals(NotifyAsk.WAIT, ask(Allowed.UNASKED), "chosen before any practice")
        store.addTime(60); assertEquals(NotifyAsk.WAIT, ask(Allowed.UNASKED), "looking around isn't practice")
        store.finish("talk:mehmaan"); assertEquals(NotifyAsk.NOW, ask(Allowed.UNASKED))
        choose(Nudges(offered = true)); assertEquals(NotifyAsk.WAIT, ask(Allowed.UNASKED), "said no to the app's own offer")
    }

    @Test fun reviewingCardsIsPractice() {
        choose(Nudges.ON); store.days[store.day() - 3] = DayLog(reviews = 5)
        assertEquals(NotifyAsk.NOW, ask(Allowed.UNASKED))
    }

    @Test fun anyKindOfReminderCounts() {
        store.finish("talk:mehmaan")
        for (n in listOf(Nudges(practice = 0), Nudges(streak = true), Nudges(phrases = 1), Nudges(message = true), Nudges(weekly = true))) {
            choose(n); assertEquals(NotifyAsk.NOW, ask(Allowed.UNASKED), "$n")
        }
    }

    @Test fun kindsThePhoneDoesNotSendAskNothing() {
        store.finish("talk:mehmaan")
        fun onIPhone() = NotifyAsk.of(store, Allowed.UNASKED, Nudge.ON_IPHONE)
        choose(Nudges(message = true)); assertEquals(NotifyAsk.WAIT, onIPhone(), "a restored Android backup")
        choose(Nudges(phrases = 2, message = true)); assertEquals(NotifyAsk.NOW, onIPhone())
        choose(Nudges(weekly = true, message = true)); assertEquals(NotifyAsk.NOW, onIPhone())
    }

    @Test fun neverAsksAgainOnceAnswered() {
        fun check() { assertEquals(NotifyAsk.TURN_ON_LATER, ask(Allowed.REFUSED)); assertEquals(NotifyAsk.NOTHING, ask(Allowed.GRANTED)) }
        check(); choose(Nudges.ON); check(); store.finish("talk:mehmaan"); check(); choose(Nudges()); check()
    }
}
