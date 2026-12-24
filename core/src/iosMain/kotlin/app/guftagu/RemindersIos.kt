package app.guftagu

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import platform.Foundation.*
import platform.UserNotifications.*
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** What [Reminders] needs of the phone's notification centre, which can't be had in a test. */
interface NoticeCentre {
    fun clearWaiting()
    fun add(request: UNNotificationRequest)
    /** Takes away the notifications still showing whose id is [outdated], which may be asked later and on another thread. */
    fun clearDelivered(outdated: (id: String) -> Boolean)
}

private class PhoneCentre : NoticeCentre {
    private val centre = UNUserNotificationCenter.currentNotificationCenter()
    override fun clearWaiting() = centre.removeAllPendingNotificationRequests()
    override fun add(request: UNNotificationRequest) = centre.addNotificationRequest(request, null)
    override fun clearDelivered(outdated: (id: String) -> Boolean) = centre.getDeliveredNotificationsWithCompletionHandler { shown ->
        val ids = shown.orEmpty().map { (it as UNNotification).request.identifier }.filter(outdated)
        if (ids.isNotEmpty()) centre.removeDeliveredNotificationsWithIdentifiers(ids)
    }
}

/**
 * The date and time of [at] as this calendar counts them. A trigger's numbers are read in the calendar the phone is set to, where the year 2026
 * may be long past or centuries away. They name neither that calendar nor a time zone, so that they follow the learner's clock when they travel.
 */
@OptIn(ExperimentalTime::class)
internal fun NSCalendar.parts(at: LocalDateTime): NSDateComponents {
    // Both sides count in UTC, so no change of the clocks can shift the time.
    val utc = NSCalendar.calendarWithIdentifier(calendarIdentifier)!!.also { it.timeZone = NSTimeZone.timeZoneForSecondsFromGMT(0) }
    val date = NSDate.dateWithTimeIntervalSince1970(at.toInstant(TimeZone.UTC).epochSeconds.toDouble())
    return utc.components(NSCalendarUnitEra or NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay or NSCalendarUnitHour or NSCalendarUnitMinute, date)
}

/** Keeps the iPhone's waiting notifications in step with the learner's practice. */
class Reminders(private val content: Content, private val store: Store, private val words: Words,
                private val calendar: () -> NSCalendar = { NSCalendar.currentCalendar }, centre: () -> NoticeCentre = { PhoneCentre() }) {
    private val centre by lazy(centre)

    /**
     * Replaces every waiting notification with a new plan and takes away those still showing that are out of date; calling it again does no
     * harm. An iPhone doesn't run the app when a notification is due, so the app must call this when it opens, when practice is done, when
     * settings change, and when iOS allows a background refresh.
     * It doesn't ask for permission; see [NotifyAsk].
     */
    @OptIn(ExperimentalTime::class)
    fun replan(now: LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())) {
        val plan = Notices.ahead(content, store, store.settings.let { Tongue(words, it.urduOnly, it.appInHi) }, now)
        centre.clearWaiting()
        val calendar = calendar()
        plan.forEach { centre.add(request(it, calendar)) }
        val practised = store.log(now.date.toEpochDays()).active
        centre.clearDelivered { Notices.outdated(it, now.date, practised) }
    }

    private fun request(n: Notice, calendar: NSCalendar): UNNotificationRequest {
        val text = UNMutableNotificationContent().apply { setTitle(n.title); setBody(n.body) }
        return UNNotificationRequest.requestWithIdentifier(n.id, text, UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(calendar.parts(n.at), false))
    }
}
