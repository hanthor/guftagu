@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package app.guftagu

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import okio.Buffer
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.SYSTEM
import platform.Foundation.*
import platform.darwin.DISPATCH_TIME_FOREVER
import platform.darwin.NSObject
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait

/** Sends votes from an iPhone to the service at [VOTES], once the learner has said yes. */
fun phonePost(store: Store) = Post(phoneVotes(), store, { VOTES }, ::sendVotes, main = ::onMain)

/** The learner's part in the votes, in a file of its own. It holds the phone's random number, so it stays out of the phone's backup, as on Android. */
internal fun phoneVotes(): Votes {
    val file = outOfBackup("votes") / "votes.json"
    return Votes(runCatching { FileSystem.SYSTEM.read(file) { readUtf8() } }.getOrNull()) { json -> runCatching { replace(file, json) } }
}

/** What the learner notes about the people they talk to, in a file of its own that stays out of the phone's backup, as on Android. */
fun phoneSmallNotes(): SmallNotes {
    val file = outOfBackup("smalltalk") / "smalltalk.json"
    return SmallNotes(runCatching { FileSystem.SYSTEM.read(file) { readUtf8() } }.getOrNull()) { json -> runCatching { replace(file, json) } }
}

/** Whom the learner has met, kept in the same way. */
fun phonePeople(): People {
    val file = outOfBackup("people") / "people.json"
    return People(runCatching { FileSystem.SYSTEM.read(file) { readUtf8() } }.getOrNull()) { json -> runCatching { replace(file, json) } }
}

/** What the learner notes about their own week, kept in the same way. */
fun phoneWeek(): MyWeek {
    val file = outOfBackup("week") / "week.json"
    return MyWeek(runCatching { FileSystem.SYSTEM.read(file) { readUtf8() } }.getOrNull()) { json -> runCatching { replace(file, json) } }
}

/** Which stories may be told to others and who has heard them, kept in the same way. */
fun phonePassed(): PassedOn {
    val file = outOfBackup("passed") / "passed.json"
    return PassedOn(runCatching { FileSystem.SYSTEM.read(file) { readUtf8() } }.getOrNull()) { json -> runCatching { replace(file, json) } }
}

/** The groups the learner belongs to, kept in the same way. */
fun phoneGroups(): MyGroups {
    val file = outOfBackup("groups") / "groups.json"
    return MyGroups(runCatching { FileSystem.SYSTEM.read(file) { readUtf8() } }.getOrNull()) { json -> runCatching { replace(file, json) } }
}

/** The learner's journal, each page written to somebody, kept in the same way. */
fun phoneJournal(): MyJournal {
    val file = outOfBackup("journal") / "journal.json"
    return MyJournal(runCatching { FileSystem.SYSTEM.read(file) { readUtf8() } }.getOrNull()) { json -> runCatching { replace(file, json) } }
}

/** What the learner noted while they watched something, kept in the same way. */
fun phoneSights(): Sights {
    val file = outOfBackup("noticing") / "noticing.json"
    return Sights(runCatching { FileSystem.SYSTEM.read(file) { readUtf8() } }.getOrNull()) { json -> runCatching { replace(file, json) } }
}

/** Posts [body] as JSON to [url], or only reads it if there is none. Gives the status and the text, or 0 for any failure. Blocks until it's over. */
internal fun sendVotes(url: String, body: String?): Pair<Int, String> {
    val u = NSURL.URLWithString(url)
    return if (u?.scheme?.lowercase() == "https") exchange(u, body) else 0 to ""
}

internal fun exchange(url: NSURL, body: String?): Pair<Int, String> {
    val ask = NSMutableURLRequest.requestWithURL(url).apply {
        // iOS would name its version here, and the learner's languages.
        setValue("Guftagu", forHTTPHeaderField = "User-Agent"); setValue("*", forHTTPHeaderField = "Accept-Language")
        if (body != null) {
            setHTTPMethod("POST"); setValue("application/json", forHTTPHeaderField = "Content-Type")
            setHTTPBody(NSString.create(string = body).dataUsingEncoding(NSUTF8StringEncoding))
        }
    }
    val setup = NSURLSessionConfiguration.ephemeralSessionConfiguration.apply {
        timeoutIntervalForRequest = 30.0; timeoutIntervalForResource = 60.0
        HTTPShouldSetCookies = false; HTTPCookieAcceptPolicy = NSHTTPCookieAcceptPolicy.NSHTTPCookieAcceptPolicyNever; HTTPCookieStorage = null
        URLCache = null; requestCachePolicy = NSURLRequestReloadIgnoringLocalCacheData
    }
    val reply = Reply()
    val session = NSURLSession.sessionWithConfiguration(setup, reply, null)
    session.dataTaskWithRequest(ask).resume()
    // Lets the session go once its one task is over.
    session.finishTasksAndInvalidate()
    return reply.wait()
}

/** More than this is no answer of ours. */
private const val MOST = 1_000_000

/** Gathers one answer, on the session's own thread, for the thread that waits. */
private class Reply : NSObject(), NSURLSessionDataDelegateProtocol {
    private val over = dispatch_semaphore_create(0)
    private var code = 0
    private val text = Buffer()

    fun wait(): Pair<Int, String> { dispatch_semaphore_wait(over, DISPATCH_TIME_FOREVER); return code to if (code == 200) text.readUtf8() else "" }

    override fun URLSession(session: NSURLSession, dataTask: NSURLSessionDataTask, didReceiveResponse: NSURLResponse, completionHandler: (NSURLSessionResponseDisposition) -> Unit) {
        // Only a test reads something other than HTTP.
        code = if (didReceiveResponse is NSHTTPURLResponse) didReceiveResponse.statusCode.toInt() else 200
        completionHandler(if (code == 200) NSURLSessionResponseAllow else NSURLSessionResponseCancel)
    }
    override fun URLSession(session: NSURLSession, dataTask: NSURLSessionDataTask, didReceiveData: NSData) {
        if (code == 200) text.write(didReceiveData.toByteString())
        if (text.size > MOST) { code = 0; text.clear(); dataTask.cancel() }
    }
    override fun URLSession(session: NSURLSession, task: NSURLSessionTask, didCompleteWithError: NSError?) {
        // Any other status was cut off on purpose.
        if (didCompleteWithError != null && code == 200) code = 0
        dispatch_semaphore_signal(over)
    }
    /** Votes go to the one address, and nowhere it may point to. */
    override fun URLSession(session: NSURLSession, task: NSURLSessionTask, willPerformHTTPRedirection: NSHTTPURLResponse, newRequest: NSURLRequest, completionHandler: (NSURLRequest?) -> Unit) = completionHandler(null)
}
