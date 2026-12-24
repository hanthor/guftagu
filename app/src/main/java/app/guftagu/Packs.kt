package app.guftagu

import okio.Path.Companion.toOkioPath
import okio.source
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.concurrent.thread

/** The shared recordings library, with Android's files and connections. */
fun Packs(dir: File, times: (String) -> String? = { null }, open: (String) -> InputStream = ::https) = Packs(dir.toOkioPath(), times) { url: String -> open(url).source() }
fun Packs.install(zip: InputStream) = install(zip.source())

/** The shared download queue, kept in an Android [file]. */
fun Downloads(packs: Packs, catalog: String, file: File, bundled: String? = null, unmetered: () -> Boolean = { true }, mobile: () -> Boolean = { false }, now: () -> Long = System::currentTimeMillis,
              titles: String? = null, background: (() -> Unit) -> Unit = { thread(block = it) }) = Downloads(packs, catalog, file.toOkioPath(), bundled, unmetered, mobile, now, titles, background)

fun https(url: String): InputStream {
    val c = URL(url).openConnection() as? HttpsURLConnection ?: throw IOException("Only secure downloads are allowed.")
    c.connectTimeout = 15_000; c.readTimeout = 30_000
    if (c.responseCode != 200) throw IOException("The library can't be reached right now.")
    return c.inputStream
}
