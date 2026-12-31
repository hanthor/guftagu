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
    /** Sets the buttons a notification can have, in place of all those set before. */
    fun register(categories: List<UNNotificationCategory>)
    /** Takes away the notifications still showing that are [outdated], going by the id, the category and the phrase card's key. It may be asked later and on another thread. */
    fun clearDelivered(outdated: (id: String, category: String?, card: String?) -> Boolean)
}

private class PhoneCentre : NoticeCentre {
    private val centre = UNUserNotificationCenter.currentNotificationCenter()
    override fun clearWaiting() = centre.removeAllPendingNotificationRequests()
    override fun add(request: UNNotificationRequest) = centre.addNotificationRequest(request, null)
    override fun register(categories: List<UNNotificationCategory>) = centre.setNotificationCategories(categories.toSet())
    override fun clearDelivered(outdated: (id: String, category: String?, card: String?) -> Boolean) = centre.getDeliveredNotificationsWithCompletionHandler { shown ->
        val ids = shown.orEmpty().map { (it as UNNotification).request }.filter { r -> PhraseNotice.read(r.content).let { (category, card) -> outdated(r.identifier, category, card) } }.map { it.identifier }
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

/**
 * Keeps the iPhone's waiting notifications in step with the learner's practice.
 * [picture] draws the line of a phrase card, as [PhrasePicture.attachment] does; it may return null.
 * Only [kinds] are planned, so that a kind the app can't yet handle when it is tapped isn't set.
 */
class Reminders(private val content: Content, private val store: Store, private val words: Words,
                private val calendar: () -> NSCalendar = { NSCalendar.currentCalendar },
                private val picture: (String) -> UNNotificationAttachment? = { null }, private val kinds: Set<Nudge> = Notices.KINDS,
                centre: () -> NoticeCentre = { PhoneCentre() }) {
    private val centre by lazy(centre)

    /**
     * Replaces every waiting notification with a new plan and takes away those still showing that are out of date, such as a phrase card
     * answered in the app. It also sets the buttons, in the app's language. Calling it again does no harm.
     * An iPhone doesn't run the app when a notification is due, so the app must call this when it opens, when practice is done, when
     * settings change, and when iOS allows a background refresh.
     * It doesn't ask for permission; see [NotifyAsk].
     */
    @OptIn(ExperimentalTime::class)
    fun replan(now: LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())) {
        val t = store.settings.let { Tongue(words, it.urduOnly, it.appInHi, it.hindiFirst) }
        val plan = Notices.ahead(content, store, t, now, kinds = kinds)
        // Even with no reminders on: a card may still be showing.
        centre.register(PhraseNotice.categories(t) + LineNotice.category(t))
        centre.clearWaiting()
        val calendar = calendar()
        plan.forEach { centre.add(request(it, t, calendar)) }
        // All worked out now, because the store may not be read on another thread.
        val today = now.date.toEpochDays()
        val practised = store.log(today).active
        val waiting = PhraseCards.waiting(content, store, today).map { it.key }.toSet()
        val answered = store.memory.filterValues { it.last == today }.keys.toSet()
        centre.clearDelivered { id, category, card ->
            if (category in PhraseNotice.unanswered) card !in waiting
            // The learner may still be reading what a mark did, even on a card that came yesterday.
            else card !in answered && Notices.outdated(id, now.date, practised)
        }
    }

    private fun request(n: Notice, t: Tongue, calendar: NSCalendar): UNNotificationRequest {
        val text = if (n.card != null) PhraseNotice.card(n.card, store.settings, t, false, picture) else UNMutableNotificationContent().apply { setTitle(n.title); setBody(n.body) }
        return UNNotificationRequest.requestWithIdentifier(n.id, text, UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(calendar.parts(n.at), false))
    }
}
