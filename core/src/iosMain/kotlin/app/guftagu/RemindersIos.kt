package app.guftagu

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import platform.Foundation.NSDateComponents
import platform.UserNotifications.*
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** What [Reminders] needs of the phone's notification centre, which can't be had in a test. */
interface NoticeCentre {
    fun clearWaiting()
    fun add(request: UNNotificationRequest)
    /** Takes those with these [ids] away again if the phone is still showing them. */
    fun clearDelivered(ids: List<String>)
}

private class PhoneCentre : NoticeCentre {
    private val centre = UNUserNotificationCenter.currentNotificationCenter()
    override fun clearWaiting() = centre.removeAllPendingNotificationRequests()
    override fun add(request: UNNotificationRequest) = centre.addNotificationRequest(request, null)
    override fun clearDelivered(ids: List<String>) = centre.removeDeliveredNotificationsWithIdentifiers(ids)
}

/** Keeps the iPhone's waiting notifications in step with the learner's practice. */
class Reminders(private val content: Content, private val store: Store, private val words: Words, centre: () -> NoticeCentre = { PhoneCentre() }) {
    private val centre by lazy(centre)

    /**
     * Replaces every waiting notification with a new plan; calling it again does no harm. An iPhone doesn't run the app when a notification
     * is due, so the app must call this when it opens, when practice is done, when settings change, and when iOS allows a background refresh.
     * It doesn't ask for permission; see [NotifyAsk].
     */
    @OptIn(ExperimentalTime::class)
    fun replan(now: LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())) {
        val plan = Notices.ahead(content, store, store.settings.let { Tongue(words, it.urduOnly, it.appInHi) }, now)
        centre.clearWaiting()
        plan.forEach { centre.add(request(it)) }
        if (store.log(now.date.toEpochDays()).active) centre.clearDelivered(listOf(Nudge.PRACTICE, Nudge.STREAK).map { Notices.id(it, now.date) })
    }

    private fun request(n: Notice): UNNotificationRequest {
        val text = UNMutableNotificationContent().apply { setTitle(n.title); setBody(n.body) }
        // Without a time zone, so that it follows the learner's clock when they travel.
        val time = NSDateComponents().apply {
            year = n.at.year.toLong(); month = n.at.date.month.number.toLong(); day = n.at.date.day.toLong(); hour = n.at.hour.toLong(); minute = n.at.minute.toLong()
        }
        return UNNotificationRequest.requestWithIdentifier(n.id, text, UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(time, false))
    }
}
