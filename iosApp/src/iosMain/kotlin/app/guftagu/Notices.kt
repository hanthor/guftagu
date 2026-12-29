package app.guftagu

import platform.UserNotifications.UNNotificationAttachment
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationResponse

/**
 * What the app does with a button pressed on a phrase card in a notification, apart from the phone's own part of it, which tests can't have.
 * It reads the app's content, progress and settings only when a button is pressed, so it may be made before any of those is ready.
 * [PhraseNotice] saves the mark in [store] before it calls [done], and counts a card only once, also if the learner answered it in the app.
 */
internal class CardAnswers(
    private val content: () -> Content,
    private val store: () -> Store,
    private val tongue: () -> Tongue,
    private val picture: (String) -> UNNotificationAttachment?,
) {
    /** What the phone hands over when a button is pressed. */
    fun answered(response: UNNotificationResponse, done: () -> Unit) =
        PhraseNotice.answered(response, content(), store(), tongue(), picture, done)

    /** The same for a notification and a button, which a test can make without iOS's response. [shade] stands for the phone's notification centre. */
    fun answered(asked: UNNotificationRequest, action: String, shade: PhraseNotice.Shade, done: () -> Unit) =
        PhraseNotice.answered(asked, action, content(), store(), tongue(), picture, shade, done)
}
