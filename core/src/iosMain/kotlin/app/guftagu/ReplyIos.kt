package app.guftagu

import platform.UserNotifications.*
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * A line of a conversation, answered in its notification. What was typed is only compared with the known replies: it is never stored,
 * logged or sent. Android repeats it in the notification, but an iPhone keeps delivered notifications, so here it is left out.
 */
object LineNotice {
    const val CATEGORY = "line"
    /** The buttons. [WHOLE] opens the app, which then shows the conversation named under [DIALOGUE]. */
    const val REPLY = "reply"
    const val WHOLE = "whole"
    /** Where the line is, in the notification's userInfo. Both are text, since numbers may come back from the phone as another type. */
    const val DIALOGUE = "dialogue"
    const val TURN = "turn"

    /** The buttons under a question, in the learner's language. One set serves every line, so it names no goal. */
    fun category(t: Tongue): UNNotificationCategory {
        val reply = UNTextInputNotificationAction.actionWithIdentifier(REPLY, t.say("Reply"), UNNotificationActionOptionNone, t.say("Reply"), "")
        val whole = UNNotificationAction.actionWithIdentifier(WHOLE, t.say("Whole conversation"), UNNotificationActionOptionForeground)
        return UNNotificationCategory.categoryWithIdentifier(CATEGORY, listOf(reply, whole), emptyList<Any>(), UNNotificationCategoryOptionNone)
    }

    fun question(a: AskedLine, set: Settings, t: Tongue) = UNMutableNotificationContent().apply {
        setTitle(t.say(a.dialogue.title))
        setSubtitle(t.say(a.turn.goal))
        setBody(set.face(a.turn.partner.forSpeaker(set.feminine)))
        setCategoryIdentifier(CATEGORY)
        setUserInfo(place(a))
    }

    /** What to show after [said] was typed: a good answer, or the question again if nothing was. Null if the line can't be found. */
    fun next(userInfo: Map<Any?, *>, said: String, content: Content, set: Settings, t: Tongue): UNMutableNotificationContent? {
        val id = userInfo[DIALOGUE] as? String ?: return null
        val index = (userInfo[TURN] as? String)?.toIntOrNull() ?: return null
        val a = AskedLine.find(content, id, index) ?: return null
        val judged = a.judge(said, set) ?: return question(a, set, t)
        // Without the buttons, as it is already answered. Its place stays, so that a tap can open the conversation.
        return UNMutableNotificationContent().apply {
            setTitle(t.say("A good answer"))
            setBody(judged.text(t, set))
            setUserInfo(place(a))
        }
    }

    /**
     * For the app's notification delegate: puts the answer in the question's place. Anything but a typed reply is left to the app.
     * Always calls [done], the phone's completion handler, once.
     */
    fun answered(response: UNNotificationResponse, content: Content, set: Settings, t: Tongue, done: () -> Unit) {
        val asked = response.notification.request
        val next = if (response is UNTextInputNotificationResponse && response.actionIdentifier == REPLY) next(asked.content.userInfo, response.userText, content, set, t) else null
        if (next == null) { done(); return }
        UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(UNNotificationRequest.requestWithIdentifier(asked.identifier, next, null)) {
            // This arrives on another thread, but the phone wants its handler called on the main one.
            dispatch_async(dispatch_get_main_queue()) { done() }
        }
    }

    private fun place(a: AskedLine) = mapOf<Any?, Any?>(DIALOGUE to a.dialogue.id, TURN to "${a.index}")
}
