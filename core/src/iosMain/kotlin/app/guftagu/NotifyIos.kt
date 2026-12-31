package app.guftagu

import platform.UserNotifications.*
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** What the phone says about [status], in the words of [NotifyAsk]. A provisional or ephemeral permission delivers too. */
internal fun allowedBy(status: Long) = when (status) {
    UNAuthorizationStatusNotDetermined -> Allowed.UNASKED
    UNAuthorizationStatusDenied -> Allowed.REFUSED
    else -> Allowed.GRANTED
}

/** What [Notify] needs of the phone's permission for notifications. Both calls answer on the main thread. */
interface NoticePermission {
    fun allowed(heard: (Allowed) -> Unit)
    /** Shows the phone's question, which it does only once. [answered] hears the answer, whichever it is. */
    fun request(answered: () -> Unit)
}

private class PhonePermission : NoticePermission {
    private val centre = UNUserNotificationCenter.currentNotificationCenter()
    override fun allowed(heard: (Allowed) -> Unit) = centre.getNotificationSettingsWithCompletionHandler { settings ->
        val status = settings?.authorizationStatus ?: UNAuthorizationStatusNotDetermined
        dispatch_async(dispatch_get_main_queue()) { heard(allowedBy(status)) }
    }
    override fun request(answered: () -> Unit) = centre.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { _, _ ->
        dispatch_async(dispatch_get_main_queue()) { answered() }
    }
}

/**
 * Asks the phone's permission for notifications at the right time, once: an iPhone shows its question only the first time.
 * [answered] is called after the learner has answered it, to plan with the new permission.
 * Reminders of other [kinds] than the app sends are no reason to ask.
 */
class Notify(private val store: Store, private val permission: NoticePermission = PhonePermission(), private val kinds: Set<Nudge> = Nudge.ON_IPHONE,
             private val answered: () -> Unit) {
    private var asking = false

    /** Tells [heard] what the learner has allowed. */
    fun allowed(heard: (Allowed) -> Unit) = permission.allowed(heard)

    /**
     * Shows the phone's question if [NotifyAsk] says it is time. Call it, on the main thread, when a practice ends and when reminders change.
     * [then] is called after the learner has answered.
     */
    fun mayAsk(then: () -> Unit = {}) = permission.allowed { allowed ->
        if (asking || NotifyAsk.of(store, allowed, kinds) != NotifyAsk.NOW) return@allowed
        asking = true
        permission.request { asking = false; answered(); then() }
    }
}
