@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import kotlinx.cinterop.ExperimentalForeignApi
import okio.Buffer
import okio.ByteString
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import okio.Source
import okio.Timeout
import platform.Foundation.*
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue

/** The library on an iPhone. [times] are the word times that came with the app. */
fun phonePacks(times: (String) -> String? = { null }) = Packs(outOfBackup("packs"), times, ::https)

/** The download queue on an iPhone. [catalog] is the catalogue's address; [bundled] and [titles] are the copies the app was built with. [unmetered] and [mobile] say what a download now would use. */
fun phoneDownloads(packs: Packs, catalog: String, bundled: String?, titles: String?, unmetered: () -> Boolean, mobile: () -> Boolean) =
    Downloads(packs, catalog, outOfBackup("downloads") / "downloads.json", bundled, unmetered, mobile, titles = titles)

/** The app's own folder [name], for what stays out of the phone's backup, as on Android: what can be downloaded again, and the votes. */
internal fun outOfBackup(name: String): Path {
    val support = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String
    val dir = support.toPath() / name
    FileSystem.SYSTEM.createDirectories(dir)
    NSURL.fileURLWithPath(dir.toString()).setResourceValue(true, NSURLIsExcludedFromBackupKey, null)
    return dir
}

/** Adds a pack picked in Files. The phone lets the app read [file] only between start and stop. */
fun Packs.install(file: NSURL): Pack {
    val path = file.path ?: throw IOException("This isn't a Guftagu pack.")
    val asked = file.startAccessingSecurityScopedResource()
    try { return install(FileSystem.SYSTEM.source(path.toPath())) } finally { if (asked) file.stopAccessingSecurityScopedResource() }
}

fun https(url: String): Source {
    val u = NSURL.URLWithString(url)
    if (u?.scheme?.lowercase() != "https") throw IOException("Only secure downloads are allowed.")
    return fetch(u)
}

/** Reads [url] as it arrives. Blocks until the answer begins. */
internal fun fetch(url: NSURL): Source {
    val arriving = Arriving()
    val setup = NSURLSessionConfiguration.ephemeralSessionConfiguration.apply { timeoutIntervalForRequest = 30.0 }
    val session = NSURLSession.sessionWithConfiguration(setup, Arrivals(arriving), null)
    session.dataTaskWithURL(url).resume()
    // Lets the session go once its one task is over.
    session.finishTasksAndInvalidate()
    arriving.stop = { session.invalidateAndCancel() }
    try { arriving.begin() } catch (e: IOException) { arriving.close(); throw e }
    return arriving
}

/** Passes what the session's own thread receives to the thread that reads. */
private class Arriving : Source {
    private val turn = NSCondition()
    private val waiting = Buffer()
    private var begun = false
    private var over = false
    private var failed = false
    private var closed = false
    var stop: () -> Unit = {}

    private fun <T> own(job: () -> T): T { turn.lock(); try { return job() } finally { turn.broadcast(); turn.unlock() } }
    private fun check() { if (failed) throw IOException("The library can't be reached right now.") }

    fun begin() = own { while (!begun && !over) turn.wait(); check() }
    override fun read(sink: Buffer, byteCount: Long): Long = own {
        while (waiting.size == 0L && !over) turn.wait()
        check()
        waiting.read(sink, byteCount)
    }
    override fun timeout() = Timeout.NONE
    override fun close() { own { closed = true; waiting.clear() }; stop() }

    fun answered(fine: Boolean) = own { begun = true; if (!fine) failed = true }
    fun add(data: ByteString) = own {
        // Holds the connection back when the reader is slower.
        while (waiting.size > 4_000_000 && !closed) turn.wait()
        if (!closed) waiting.write(data)
    }
    fun ended(well: Boolean) = own { if (!well) failed = true; over = true }
}

private class Arrivals(private val to: Arriving) : NSObject(), NSURLSessionDataDelegateProtocol {
    override fun URLSession(session: NSURLSession, dataTask: NSURLSessionDataTask, didReceiveResponse: NSURLResponse, completionHandler: (NSURLSessionResponseDisposition) -> Unit) {
        val fine = didReceiveResponse !is NSHTTPURLResponse || didReceiveResponse.statusCode == 200L
        to.answered(fine)
        completionHandler(if (fine) NSURLSessionResponseAllow else NSURLSessionResponseCancel)
    }
    override fun URLSession(session: NSURLSession, dataTask: NSURLSessionDataTask, didReceiveData: NSData) { to.add(didReceiveData.toByteString()) }
    override fun URLSession(session: NSURLSession, task: NSURLSessionTask, didCompleteWithError: NSError?) { to.ended(didCompleteWithError == null) }
    /** A redirect may not leave https. */
    override fun URLSession(session: NSURLSession, task: NSURLSessionTask, willPerformHTTPRedirection: NSHTTPURLResponse, newRequest: NSURLRequest, completionHandler: (NSURLRequest?) -> Unit) =
        completionHandler(newRequest.takeIf { it.URL?.scheme?.lowercase() == "https" })
}

internal actual fun lock() = object : Lock {
    private val l = NSRecursiveLock()
    override fun <T> hold(job: () -> T): T { l.lock(); try { return job() } finally { l.unlock() } }
}
internal actual fun inBackground(job: () -> Unit) = dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u), job)
internal actual fun freeSpace(dir: Path) =
    // Kotlin may hand an Apple number over as one of its own.
    when (val n = NSFileManager.defaultManager.attributesOfFileSystemForPath(dir.toString(), null)?.get(NSFileSystemFreeSize)) {
        is NSNumber -> n.longLongValue
        is Number -> n.toLong()
        is ULong -> n.toLong()
        else -> Long.MAX_VALUE
    }
internal actual fun address(base: String, link: String) =
    NSURL.URLWithString(link, NSURL.URLWithString(base))?.absoluteString ?: throw IOException("The library can't be reached right now.")
