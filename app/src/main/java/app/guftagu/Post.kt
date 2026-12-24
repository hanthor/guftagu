package app.guftagu

import android.os.Handler
import android.os.Looper
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** The shared sender of votes, with Android's connections and main thread. */
fun Post(votes: Votes, store: Store, at: () -> String): Post {
    val main = Handler(Looper.getMainLooper())
    return Post(votes, store, at, ::https) { main.post(it) }
}

private const val MOST = 1_000_000
private fun https(url: String, body: String?): Pair<Int, String> {
    val c = URL(url).openConnection() as HttpsURLConnection
    try {
        c.connectTimeout = 15_000; c.readTimeout = 30_000; c.instanceFollowRedirects = false; c.useCaches = false
        // Android would name the phone's model here.
        c.setRequestProperty("User-Agent", "Guftagu")
        if (body != null) {
            c.requestMethod = "POST"; c.doOutput = true; c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.encodeToByteArray()) }
        }
        val code = c.responseCode
        if (code != 200) return code to ""
        val out = java.io.ByteArrayOutputStream(); val buffer = ByteArray(1 shl 14)
        c.inputStream.use { while (true) { val n = it.read(buffer); if (n < 0) break; out.write(buffer, 0, n); if (out.size() > MOST) return 0 to "" } }
        return code to out.toString("UTF-8")
    } finally { c.disconnect() }
}
