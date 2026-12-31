package app.guftagu

import platform.UserNotifications.*
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** A phrase card, revealed and marked in its notification without opening the app. It says what [PhraseNote] and [MarkedNote] say on Android. */
object PhraseNotice {
    /** The categories. An iPhone ties buttons to one of these, so each step of a card has its own. */
    const val LISTEN = "phrase-listen"
    const val SPEAK = "phrase-speak"
    const val REVEALED = "phrase-revealed"
    /** A marked card, while others are waiting. */
    const val MARKED = "phrase-marked"
    /** The buttons, besides one [action] for each mark. */
    const val REVEAL = "reveal"
    const val NEXT = "next"
    /** The card's key, in the notification's userInfo. Nothing else goes there, least of all the answer. */
    const val CARD = "card"

    /** The steps at which a card still has to be marked. */
    internal val unanswered = setOf(LISTEN, SPEAK, REVEALED)
    private val steps = unanswered + MARKED

    /** The button that gives a card the mark [g]. */
    fun action(g: Grade) = "grade-${g.name.lowercase()}"

    /** The buttons for every step, in the learner's language. */
    fun categories(t: Tongue): List<UNNotificationCategory> = listOf(
        category(LISTEN, PhraseNote.buttons(Mode.LISTEN, t, false).map(::button)),
        category(SPEAK, PhraseNote.buttons(Mode.SPEAK, t, false).map(::button)),
        category(REVEALED, marks(t).map(::button)),
        category(MARKED, listOf(button(NEXT, MarkedNote.next(t)))))

    /** [picture] draws a line in Nastaliq, as [PhrasePicture.attachment] does. It is only asked for a line that may show, and may return null. */
    fun card(card: Card, set: Settings, t: Tongue, revealed: Boolean, picture: (String) -> UNNotificationAttachment? = { null }): UNMutableNotificationContent {
        val n = PhraseNote.of(card, set, t, revealed)
        val (body, drawn) = illustrated(n, picture)
        return UNMutableNotificationContent().apply {
            setTitle(n.title)
            setBody(body)
            if (drawn != null) setAttachments(listOf(drawn))
            setCategoryIdentifier(if (revealed) REVEALED else if (card.mode == Mode.LISTEN) LISTEN else SPEAK)
            setUserInfo(place(n.key))
        }
    }

    /** The text of a card and its picture. Without one, the text shows the line in the phone's own typeface. */
    internal fun <P : Any> illustrated(n: PhraseNote, picture: (String) -> P?): Pair<String, P?> {
        val drawn = n.urdu?.let(picture)
        return (n.caption?.takeIf { drawn != null } ?: n.expanded) to drawn
    }

    /**
     * What to show after the button [action] on a card. Null, with nothing changed in [store], if the card was already answered, here or in the app,
     * or if the card or the button isn't known.
     */
    fun next(userInfo: Map<Any?, *>, action: String, content: Content, store: Store, t: Tongue, picture: (String) -> UNNotificationAttachment? = { null }): UNMutableNotificationContent? {
        val key = userInfo[CARD] as? String ?: return null
        if (action == REVEAL) return PhraseCards.find(content, store, key)?.let { card(it, store.settings, t, true, picture) }
        // Next is on a card already marked, which no longer waits, so it is only looked up among the phrases.
        if (action == NEXT) return if (known(content, key)) PhraseCards.waiting(content, store).firstOrNull()?.let { card(it, store.settings, t, false, picture) } else null
        val grade = marks(t).firstNotNullOfOrNull { b -> b.grade?.takeIf { action(it) == action } } ?: return null
        PhraseCards.mark(content, store, key, grade) ?: return null
        val n = MarkedNote.of(content, store, key, t)
        return UNMutableNotificationContent().apply {
            setTitle(n.title)
            setBody(n.text)
            if (n.next != null) setCategoryIdentifier(MARKED)
            setUserInfo(place(key))
        }
    }

    /** What [answered] needs of the phone's notification centre, which can't be had in a test. */
    interface Shade {
        /** Takes the notification [id] away. */
        fun remove(id: String)
        /** Puts [next] in the place of the notification [id], then calls [then] on the main thread. */
        fun replace(id: String, next: UNNotificationContent, then: () -> Unit)
    }

    private object Phone : Shade {
        override fun remove(id: String) = UNUserNotificationCenter.currentNotificationCenter().removeDeliveredNotificationsWithIdentifiers(listOf(id))
        override fun replace(id: String, next: UNNotificationContent, then: () -> Unit) =
            UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(UNNotificationRequest.requestWithIdentifier(id, next, null)) {
                // This arrives on another thread, but the phone wants its handler called on the main one.
                dispatch_async(dispatch_get_main_queue()) { then() }
            }
    }

    /**
     * For the app's notification delegate: puts the next step in the card's place, or takes the card away if it is out of date.
     * Other notifications, taps and dismissals are left to the app. Always calls [done], the phone's completion handler, once.
     */
    fun answered(response: UNNotificationResponse, content: Content, store: Store, t: Tongue, picture: (String) -> UNNotificationAttachment? = { null }, done: () -> Unit) =
        answered(response.notification.request, response.actionIdentifier, content, store, t, picture, Phone, done)

    /** [answered] for the notification [asked] and the button [action], which a test can make without iOS's response. */
    fun answered(asked: UNNotificationRequest, action: String, content: Content, store: Store, t: Tongue, picture: (String) -> UNNotificationAttachment? = { null }, shade: Shade, done: () -> Unit) {
        // Taps go first: a notification without buttons may have no category at all.
        if (action == UNNotificationDefaultActionIdentifier || action == UNNotificationDismissActionIdentifier || asked.content.categoryIdentifier !in steps) { done(); return }
        val next = next(asked.content.userInfo, action, content, store, t, picture)
        if (next == null) {
            shade.remove(asked.identifier)
            done(); return
        }
        shade.replace(asked.identifier, next, done)
    }

    /** The category and the card's key of a notification, each null if it has none. iOS leaves out what was never set, though its headers promise it. */
    internal fun read(n: UNNotificationContent): Pair<String?, String?> {
        val (category, info) = listOf<Any?>(n.categoryIdentifier, n.userInfo)
        return category as? String to (info as? Map<*, *>)?.get(CARD) as? String
    }

    private fun marks(t: Tongue) = PhraseNote.buttons(Mode.LISTEN, t, true)
    private fun known(content: Content, key: String) = content.phrases[key.substringBefore(':')]?.let { p -> Mode.entries.any { Card(p, it, false).key == key } } ?: false
    private fun place(key: String) = mapOf<Any?, Any?>(CARD to key)
    private fun button(b: PhraseNote.Button) = button(b.grade?.let(::action) ?: REVEAL, b.label)
    /** None of them opens the app. */
    private fun button(id: String, label: String) = UNNotificationAction.actionWithIdentifier(id, label, UNNotificationActionOptionNone)
    private fun category(id: String, buttons: List<UNNotificationAction>) =
        UNNotificationCategory.categoryWithIdentifier(id, buttons, emptyList<Any>(), UNNotificationCategoryOptionNone)
}
