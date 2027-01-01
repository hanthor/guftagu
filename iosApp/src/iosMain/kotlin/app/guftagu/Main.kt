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
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSObject
import platform.darwin.dispatch_after
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time

/** The whole app, for Swift to put on screen. */
fun mainViewController(): UIViewController = App.run {
    ComposeUIViewController {
        Practice(words, fonts, asked = null, arrived = {}, nudges = { RemindersScreen(it, notify) }) { back ->
            // Leaving a page may be the end of a practice, which is when the phone's permission for reminders is asked, if the learner has chosen any.
            Env(content, store, speaker, listener, voiceNote, clips, downloads, packs, post, IPhone(packs, shelf, Plans.replans::now), dictionary, listener::withMic, back = { back(); notify.mayAsk() }, smallNotes = smallNotes, people = people, week = week, passed = passed, groups = groups, journal = journal, sights = sights)
        }
    }
}

/**
 * Makes the app hear what the learner presses in a notification. Swift calls it before the app has finished launching, so that it also runs when
 * iOS starts the app in the background to deliver a button press, with no screen. Calling it again changes nothing.
 */
fun setUpNotifications() {
    if (noticeDelegate != null) return
    noticeDelegate = NoticeDelegate().also { UNUserNotificationCenter.currentNotificationCenter().delegate = it }
}

/** The phone keeps its delegate only weakly, so the app holds it. It is the only one: whatever else the notifications need plugs in here. */
private var noticeDelegate: NoticeDelegate? = null

/** Uses [Plans], not [App], because a press may wake the app with no screen, where nothing should go to the network. */
private class NoticeDelegate : NSObject(), UNUserNotificationCenterDelegateProtocol {
    private val cards = CardAnswers({ Plans.language.content }, { Plans.store },
        { Plans.store.settings.let { Tongue(Plans.language.words, it.urduOnly, it.appInHi, it.hindiFirst) } }, { Plans.pictures.attachment(it) })

    override fun userNotificationCenter(center: UNUserNotificationCenter, didReceiveNotificationResponse: UNNotificationResponse, withCompletionHandler: () -> Unit) {
        dispatch_async(dispatch_get_main_queue()) {
            cards.answered(didReceiveNotificationResponse) {
                // Once the phone is told, it may suspend the app, so what a mark changes is planned first.
                Plans.replans.settle()
                withCompletionHandler()
            }
        }
    }
}

/** Plans the reminders again, as iOS allows for a background refresh. Swift calls it when the app has been woken with no screen, so it must not need one. */
fun refreshReminders() = Plans.replans.now()

/**
 * What planning reminders needs, apart from [App] so that it alone is made when iOS wakes the app in the background.
 * The plan is made again when the app opens or comes forward, shortly after practice or settings change, and before the app goes to the background.
 */
private object Plans {
    val language = LanguageFolder { text("assets/${Language.folder()}/$it") }
    /** The phone's own backup takes this along. */
    val store: Store = storeIn((NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String).toPath() / "progress.json", saved = { replans.saved() })
    /** Draws the lines of phrase cards. Made when the first one is needed. */
    val pictures by lazy { PhrasePicture(bundled("noto_nastaliq.ttf")) }
    /** Only the kinds the app can handle when they are tapped. */
    private val reminders = Reminders(language.content, store, language.words, picture = { pictures.attachment(it) }, kinds = Nudge.ON_IPHONE)
    /** A few seconds' wait lets all that a practice changes, or a run of taps on a setting, be planned once. */
    val replans = Replans(store, { reminders.replan() }) { block -> dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 3_000_000_000L), dispatch_get_main_queue()) { block() } }
}

/** What lives as long as the app, however often its screens are made. */
private object App {
    private val language = Plans.language
    val content get() = language.content
    val words get() = language.words
    val dictionary get() = language.dictionary
    val fonts = Fonts(FontFamily(font("noto_nastaliq")), FontFamily(font("mukta"), font("mukta_bold", FontWeight.Bold)))
    val store = Plans.store
    /** Asks for the phone's permission to remind, when it is time. */
    val notify = Notify(store) { Plans.replans.now() }
    /** Votes on recordings. Nothing is sent until the learner says yes. */
    val post = phonePost(store)
    val smallNotes = phoneSmallNotes()
    val people = phonePeople()
    val week = phoneWeek()
    val passed = phonePassed()
    val groups = phoneGroups()
    val journal = phoneJournal()
    val sights = phoneSights()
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
        on(UIApplicationDidEnterBackgroundNotification) {
            // Nothing runs once the app is away, so the last change is planned now.
            Plans.replans.settle()
            shelf.leftApp({ listener.cancel(); voiceNote.stop() }) { speaker.stop(); clips.stop() }
        }
        on(UIApplicationWillEnterForegroundNotification) {
            Plans.replans.now()
            // A voice may have been installed while we were away.
            if (speaker.voice == Voice.NONE || speaker.silent) speaker.connect()
            post.go()
            wake()
        }
        post.go()
        Plans.replans.now()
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
