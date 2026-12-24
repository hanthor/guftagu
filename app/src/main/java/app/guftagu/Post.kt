package app.guftagu

import android.os.Handler
import android.os.Looper
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.concurrent.thread

/** The address of the voting service (see votes/README.md), such as "https://votes.example.com". While it's empty the app never mentions votes and contacts nobody. */
const val VOTES = "https://guftagu-votes.trogdor30001.workers.dev"

/** Runs the errands of [votes] in the background, one after another. Everything but the network itself is on the main thread. */
class Post(override val votes: Votes, private val store: Store, private val at: () -> String) : Posting {
    /** How the service is reached; tests put their own here. Gives the status and the text. */
    var send: (String, String?) -> Pair<Int, String> = ::https
    var now: () -> Long = System::currentTimeMillis
    private val main = Handler(Looper.getMainLooper())
    private var busy = false
    override val open get() = at().isNotEmpty()

    init { store.crowd = if (open) votes.crowd else Crowd(); store.answered = { id -> if (open) { votes.add(store, id); go() } } }

    /** Does whatever there is to do. */
    fun go() {
        if (!open || busy) return
        val e = votes.next(now()) ?: return
        busy = true
        thread {
            val (code, text) = try { send(at().trimEnd('/') + "/" + e.path, e.body) } catch (x: Exception) { 0 to "" }
            main.post { busy = false; votes.answered(e, code, text, now()); store.crowd = votes.crowd; go() }
        }
    }
    override fun yes() { votes.yes(); store.crowd = votes.crowd; go() }
    override fun no() { votes.no(); store.crowd = votes.crowd }
    override fun forget() { votes.forget(); store.crowd = votes.crowd; go() }

    private companion object {
        const val MOST = 1_000_000
        fun https(url: String, body: String?): Pair<Int, String> {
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
    }
}
