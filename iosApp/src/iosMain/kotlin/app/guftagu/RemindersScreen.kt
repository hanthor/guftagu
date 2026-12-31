package app.guftagu

import androidx.compose.runtime.*
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationWillEnterForegroundNotification

/** [RemindersPage] with what the iPhone says about notifications. [notify] asks for the phone's permission once the learner has chosen reminders. */
@Composable fun RemindersScreen(env: Env, notify: Notify) {
    var allowed by remember { mutableStateOf(Allowed.GRANTED) }
    fun check() = notify.allowed { allowed = it }
    LaunchedEffect(Unit) { check() }
    // The learner may have changed it in the phone's settings.
    DisposableEffect(Unit) {
        val watch = NSNotificationCenter.defaultCenter.addObserverForName(UIApplicationWillEnterForegroundNotification, null, NSOperationQueue.mainQueue) { check() }
        onDispose { NSNotificationCenter.defaultCenter.removeObserver(watch) }
    }
    RemindersPage(env, allowed, changed = { notify.mayAsk { check() } }, openSettings = ::openPhoneSettings)
}
