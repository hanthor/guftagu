@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM
import platform.Foundation.*
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIViewController
import platform.UserNotifications.UNNotificationResponse
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue

/** The whole app, for Swift to put on screen. */
fun mainViewController(): UIViewController = App.run {
    ComposeUIViewController {
        Practice(words, fonts, asked = null, arrived = {}, nudges = null) { back ->
            Env(content, store, speaker, listener, voiceNote, clips, downloads, packs, post, IPhone(packs, shelf), dictionary, listener::withMic, back)
        }
    }
}

/**
 * Makes the app hear what the learner presses in a notification. Swift calls it before the app has finished launching, so that it also runs when
 * iOS starts the app in the background to deliver a button press, with no screen. Calling it again changes nothing.
 */
fun setUpNotifications() {
    if (notices != null) return
    notices = Notices().also { UNUserNotificationCenter.currentNotificationCenter().delegate = it }
}

/** The phone keeps its delegate only weakly, so the app holds it. It is the only one: whatever else the notifications need plugs in here. */
private var notices: Notices? = null

private class Notices : NSObject(), UNUserNotificationCenterDelegateProtocol {
    private val cards = CardAnswers({ App.content }, { App.store }, { App.store.settings.let { Tongue(App.words, it.urduOnly, it.appInHi, it.hindiFirst) } }, { App.pictures.attachment(it) })

    override fun userNotificationCenter(center: UNUserNotificationCenter, didReceiveNotificationResponse: UNNotificationResponse, withCompletionHandler: () -> Unit) {
        dispatch_async(dispatch_get_main_queue()) { cards.answered(didReceiveNotificationResponse, withCompletionHandler) }
    }
}

/** What lives as long as the app, however often its screens are made. */
private object App {
    private val language = LanguageFolder { text("assets/${Language.folder()}/$it") }
    val content get() = language.content
    val words get() = language.words
    val dictionary get() = language.dictionary
    /** Draws the lines of phrase cards. Made when the first one is needed. */
    val pictures by lazy { PhrasePicture(bundled("noto_nastaliq.ttf")) }
    val fonts = Fonts(FontFamily(font("noto_nastaliq")), FontFamily(font("mukta"), font("mukta_bold", FontWeight.Bold)))
    /** The phone's own backup takes this along. */
    val store = storeIn((NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String).toPath() / "progress.json")
    /** Votes on recordings. Nothing is sent until the learner says yes. */
    val post = phonePost(store)
    val packs = phonePacks { id -> runCatching { text("assets/${Language.folder()}/times/$id.txt") }.getOrNull() }
    val speaker = Speaker(languages = { content.language.voices }, pakistan = { store.settings.pakistani }) { store.settings.voice }
    val listener = Listener(pakistan = { store.settings.pakistani }, hindiFirst = { store.settings.hindiFirst })
    val voiceNote = VoiceNote()
    val clips = ClipPlayer()
    /** Keeps the listening shelf playing when the phone is locked. */
    val shelf = Carrier(PhoneOutside(), phoneTurns) { store.settings.let { Tongue(words, it.urduOnly, it.appInHi, it.hindiFirst) } }.also { clips.carried = it::carries }
    private val network = Network()
    /** One queue for as long as the app lives. */
    val downloads = phoneDownloads(packs, CATALOG, runCatching { text("catalog.json") }.getOrNull(), runCatching { text("titles.txt") }.getOrNull(),
        unmetered = { network.now.unmetered }, mobile = { network.now.mobile })

    init {
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) { packs.load(); downloads.load() }
        on(UIApplicationDidEnterBackgroundNotification) { shelf.leftApp({ speaker.stop(); listener.cancel(); voiceNote.stop() }, clips::stop) }
        on(UIApplicationWillEnterForegroundNotification) {
            // A voice may have been installed while we were away.
            if (speaker.voice == Voice.NONE || speaker.silent) speaker.connect()
            post.go()
            wake()
        }
        post.go()
        // Not before the phone has said what the connection is: until then nothing is fetched.
        network.start(::wake)
    }

    /** Continues an unfinished download, and looks for new recordings if the learner asked for that. */
    private fun wake() = store.settings.let { downloads.wake(it.keepUp, it.placesOff) }

    private fun on(news: String?, run: () -> Unit) { NSNotificationCenter.defaultCenter.addObserverForName(news, null, NSOperationQueue.mainQueue) { run() } }
}

/** A file Xcode copied into the app from the rest of the project. */
internal fun bundled(name: String) = FileSystem.SYSTEM.read(NSBundle.mainBundle.resourcePath!!.toPath() / name) { readByteArray() }
private fun text(name: String) = bundled(name).decodeToString()
private fun font(name: String, weight: FontWeight = FontWeight.Normal) = Font(name, bundled("$name.ttf"), weight)
