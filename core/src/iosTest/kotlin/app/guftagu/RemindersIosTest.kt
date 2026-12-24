package app.guftagu

import kotlinx.datetime.LocalDate
import kotlinx.datetime.atTime
import kotlinx.datetime.number
import platform.Foundation.NSDateComponentUndefined
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNNotificationRequest
import kotlin.test.*

/** Handing the plan to an iPhone. Tests have no app around them, so a stand-in takes the place of the phone's notification centre. */
class RemindersIosTest {
    private class Pretend : NoticeCentre {
        val waiting = linkedMapOf<String, UNNotificationRequest>()
        val delivered = mutableSetOf<String>()
        override fun clearWaiting() = waiting.clear()
        override fun add(request: UNNotificationRequest) { waiting[request.identifier] = request }
        override fun clearDelivered(ids: List<String>) { delivered -= ids.toSet() }
    }

    private val content = Content { testFiles.getValue(it) }
    private val words = Words(testFiles.getValue("urdu.txt"))
    private val monday = LocalDate(2026, 1, 5)
    private val morning = monday.atTime(8, 0)
    private val store = Store(null, { monday.toEpochDays() }) {}.also { s ->
        s.update { it.copy(nudges = Nudges.ON) }; for (ago in 1..2) s.days[s.day() - ago] = DayLog(reviews = 10)
    }
    private val centre = Pretend()
    private val reminders = Reminders(content, store, words) { centre }
    private fun plan() = Notices.ahead(content, store, Tongue(words, false, true), morning)
    private val practice = Notices.id(Nudge.PRACTICE, monday)
    private val streak = Notices.id(Nudge.STREAK, monday)

    @Test fun thePlanIsAddedAndAskingAgainChangesNothing() {
        repeat(2) {
            reminders.replan(morning)
            assertEquals(plan().map { listOf(it.id, it.title, it.body) }, centre.waiting.values.map { listOf(it.identifier, it.content.title, it.content.body) })
        }
        assertTrue(practice in centre.waiting && streak in centre.waiting)
    }

    @Test fun aNewPlanAfterPractisingLeavesNothingOfTheOld() {
        reminders.replan(morning)
        val weekly = Notices.id(Nudge.WEEKLY, monday)
        centre.delivered += listOf(practice, streak, weekly)
        reminders.replan(morning); assertEquals(setOf(practice, streak, weekly), centre.delivered, "still true before practising")
        PhraseCards.waiting(content, store).forEach { store.grade(it, Grade.GOOD) }
        reminders.replan(morning)
        assertEquals(plan().map { it.id }, centre.waiting.keys.toList())
        assertFalse(practice in centre.waiting || streak in centre.waiting)
        assertEquals(setOf(weekly), centre.delivered)
    }

    @Test fun turningRemindersOffLeavesNoneWaiting() {
        reminders.replan(morning); store.update { it.copy(nudges = Nudges()) }
        reminders.replan(morning); assertTrue(centre.waiting.isEmpty())
    }

    @Test fun theTriggerFollowsTheLearnersClock() {
        reminders.replan(morning)
        for (n in plan()) {
            val trigger = centre.waiting.getValue(n.id).trigger as UNCalendarNotificationTrigger
            assertFalse(trigger.repeats)
            trigger.dateComponents.run {
                assertEquals(listOf(n.at.year, n.at.date.month.number, n.at.date.day, n.at.hour, n.at.minute).map { it.toLong() }, listOf(year, month, day, hour, minute))
                assertEquals(NSDateComponentUndefined, second); assertNull(timeZone)
            }
        }
    }

    @Test fun thePhonesOwnCentreIsNotAskedForUntilAPlanIsMade() {
        var asked = 0
        val r = Reminders(content, store, words) { asked++; centre }
        assertEquals(0, asked); repeat(2) { r.replan(morning) }; assertEquals(1, asked)
    }
}
