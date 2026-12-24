package app.guftagu

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import platform.Foundation.*
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNNotificationRequest
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** Handing the plan to an iPhone. Tests have no app around them, so a stand-in takes the place of the phone's notification centre. */
class RemindersIosTest {
    private class Pretend : NoticeCentre {
        val waiting = linkedMapOf<String, UNNotificationRequest>()
        val delivered = mutableSetOf<String>()
        override fun clearWaiting() = waiting.clear()
        override fun add(request: UNNotificationRequest) { waiting[request.identifier] = request }
        override fun clearDelivered(outdated: (id: String) -> Boolean) { delivered.removeAll(outdated) }
    }

    private val content = Content { testFiles.getValue(it) }
    private val words = Words(testFiles.getValue("urdu.txt"))
    private val monday = LocalDate(2026, 1, 5)
    private val morning = monday.atTime(8, 0)
    private val store = Store(null, { monday.toEpochDays() }) {}.also { s ->
        s.update { it.copy(nudges = Nudges.ON) }; for (ago in 1..2) s.days[s.day() - ago] = DayLog(reviews = 10)
    }
    private val centre = Pretend()
    private val reminders = Reminders(content, store, words, { calendar(NSCalendarIdentifierGregorian) }) { centre }
    private fun calendar(id: String?) = NSCalendar.calendarWithIdentifier(id!!)!!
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

    @Test fun noticesOfEarlierDaysAreTakenAway() {
        val old = listOf(Nudge.PRACTICE, Nudge.STREAK).flatMap { kind -> listOf(1, 2, 14).map { Notices.id(kind, monday.minus(it, DateTimeUnit.DAY)) } }
        val sunday = Notices.id(Nudge.WEEKLY, monday.minus(1, DateTimeUnit.DAY))
        centre.delivered += old + Notices.id(Nudge.WEEKLY, monday.minus(8, DateTimeUnit.DAY)) + sunday + practice + "another"
        reminders.replan(morning)
        assertEquals(setOf(sunday, practice, "another"), centre.delivered, "today isn't practised yet")
        centre.delivered += old; store.finish("talk:mehmaan"); reminders.replan(morning)
        assertEquals(setOf(sunday, "another"), centre.delivered)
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
                assertEquals(NSDateComponentUndefined, second); assertNull(timeZone); assertNull(calendar)
            }
        }
    }

    @Test fun theDateIsCountedInThePhonesCalendar() {
        val dates = mapOf(NSCalendarIdentifierBuddhist to listOf(2569, 1, 5), NSCalendarIdentifierIslamicCivil to listOf(1447, 7, 16),
            NSCalendarIdentifierRepublicOfChina to listOf(115, 1, 5), NSCalendarIdentifierJapanese to listOf(8, 1, 5))
        for ((id, date) in dates) {
            Reminders(content, store, words, { calendar(id) }) { centre }.replan(morning)
            (centre.waiting.getValue(practice).trigger as UNCalendarNotificationTrigger).dateComponents.run {
                assertEquals((date + listOf(18, 0)).map { it.toLong() }, listOf(year, month, day, hour, minute), id)
                assertNull(timeZone); assertNull(calendar)
            }
        }
    }

    /** Read back in the same calendar, the parts give the planned time on the clock of wherever the learner is. */
    @OptIn(ExperimentalTime::class)
    @Test fun thePartsGiveThePlannedTimeWhereverTheLearnerIs() {
        val ids = listOf(NSCalendarIdentifierGregorian, NSCalendarIdentifierBuddhist, NSCalendarIdentifierIslamicCivil, NSCalendarIdentifierIslamicUmmAlQura,
            NSCalendarIdentifierRepublicOfChina, NSCalendarIdentifierJapanese, NSCalendarIdentifierPersian, NSCalendarIdentifierHebrew)
        for (id in ids) for (zone in listOf("Asia/Karachi", "America/New_York")) {
            val there = calendar(id).also { it.timeZone = NSTimeZone.timeZoneWithName(zone)!! }
            for (days in 0..400 step 5) {
                val at = monday.plus(days, DateTimeUnit.DAY).atTime(18, 30)
                assertEquals(at.toInstant(TimeZone.of(zone)).epochSeconds.toDouble(), there.dateFromComponents(there.parts(at))?.timeIntervalSince1970, "$id $zone $at")
            }
        }
    }

    /** What iOS itself makes of the triggers, in the calendar and time zone this phone is set to. */
    @OptIn(ExperimentalTime::class)
    @Test fun thisPhoneWouldShowThemAtThePlannedTimes() {
        val here = TimeZone.currentSystemDefault()
        val now = Clock.System.now().toLocalDateTime(here)
        val store = Store(null, { now.date.toEpochDays() }) {}.also { s -> s.update { it.copy(nudges = Nudges.ON) }; s.days[s.day()] = DayLog(reviews = 10) }
        Reminders(content, store, words) { centre }.replan(now)
        val plan = Notices.ahead(content, store, Tongue(words, false, true), now).filter { it.at.date > now.date }
        assertTrue(plan.isNotEmpty())
        for (n in plan) assertEquals(n.at.toInstant(here).epochSeconds.toDouble(), (centre.waiting.getValue(n.id).trigger as UNCalendarNotificationTrigger).nextTriggerDate()?.timeIntervalSince1970, n.id)
    }

    @Test fun thePhonesOwnCentreIsNotAskedForUntilAPlanIsMade() {
        var asked = 0
        val r = Reminders(content, store, words, centre = { asked++; centre })
        assertEquals(0, asked); repeat(2) { r.replan(morning) }; assertEquals(1, asked)
    }
}
