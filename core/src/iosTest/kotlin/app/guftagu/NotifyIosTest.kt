package app.guftagu

import platform.UserNotifications.*
import kotlin.test.*

/** When the phone's question about notifications is shown. A stand-in takes the place of the phone. */
class NotifyIosTest {
    private class Pretend(var allowed: Allowed) : NoticePermission {
        var asked = 0
        /** What to do when the learner answers; null while no question is showing. */
        var answer: (() -> Unit)? = null
        override fun allowed(heard: (Allowed) -> Unit) = heard(allowed)
        override fun request(answered: () -> Unit) { asked++; answer = { allowed = Allowed.GRANTED; answered() } }
    }

    private val store = Store(null, { 20446L }) {}
    private val phone = Pretend(Allowed.UNASKED)
    private var planned = 0
    private val notify = Notify(store, phone) { planned++ }

    @Test fun asksOnlyAfterPractiseAndChoosingReminders() {
        notify.mayAsk(); assertEquals(0, phone.asked, "nothing yet")
        store.update { it.copy(nudges = Nudges.ON) }; notify.mayAsk(); assertEquals(0, phone.asked, "no practice yet")
        store.finish("talk:mehmaan"); notify.mayAsk(); assertEquals(1, phone.asked)
    }

    @Test fun neverAsksForWhatTheAppDoesNotSend() {
        store.update { it.copy(nudges = Nudges(phrases = 2, message = true)) }; store.finish("talk:mehmaan")
        notify.mayAsk(); assertEquals(0, phone.asked)
    }

    @Test fun asksOnceAndPlansWhenAnswered() {
        store.update { it.copy(nudges = Nudges.ON) }; store.finish("talk:mehmaan")
        var heard = 0
        notify.mayAsk { heard++ }; notify.mayAsk { heard++ }
        assertEquals(1, phone.asked, "the question is already showing")
        phone.answer!!(); notify.mayAsk()
        assertEquals(1, phone.asked); assertEquals(1, planned); assertEquals(1, heard)
    }

    @Test fun neverAsksWhenTheLearnerHasAnswered() {
        store.update { it.copy(nudges = Nudges.ON) }; store.finish("talk:mehmaan")
        for (a in listOf(Allowed.GRANTED, Allowed.REFUSED)) { phone.allowed = a; notify.mayAsk() }
        assertEquals(0, phone.asked)
    }

    @Test fun thePhonesAnswersAreUnderstood() {
        assertEquals(Allowed.UNASKED, allowedBy(UNAuthorizationStatusNotDetermined))
        assertEquals(Allowed.REFUSED, allowedBy(UNAuthorizationStatusDenied))
        for (s in listOf(UNAuthorizationStatusAuthorized, UNAuthorizationStatusProvisional, UNAuthorizationStatusEphemeral)) assertEquals(Allowed.GRANTED, allowedBy(s))
    }
}
