package app.guftagu

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlin.concurrent.thread

/** The address of the voting service (see votes/README.md), such as "https://votes.example.com". While it's empty the app never mentions votes and contacts nobody. */
const val VOTES = "https://guftagu-votes.trogdor30001.workers.dev"

/** Runs the errands of [votes] in the background, one after another. Everything but the network itself is on the main thread. */
class Post(val votes: Votes, private val store: Store, private val at: () -> String) {
    /** How the service is reached; tests put their own here. Gives the status and the text. */
    var send: (String, String?) -> Pair<Int, String> = ::https
    var now: () -> Long = System::currentTimeMillis
    private val main = Handler(Looper.getMainLooper())
    private var busy = false
    val open get() = at().isNotEmpty()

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
    fun yes() { votes.yes(); store.crowd = votes.crowd; go() }
    fun no() { votes.no(); store.crowd = votes.crowd }
    fun forget() { votes.forget(); store.crowd = votes.crowd; go() }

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

/** What is sent, in full. The same list is in docs/privacy.md. */
private val SENT = listOf("The recording's number, and what you said about it: how hard it was, how they sounded, and anything wrong with it", "How many first answers were right, whether you finished, and how often you played it",
    "The level you gave at the start, from 1 to 4", "A random number made for this phone, so that each vote counts once and can be deleted")

/** In or out of the votes on recordings, and taking back what was sent. */
@Composable fun VotesPanel(env: Env) {
    val post = env.post; val votes = post.votes
    if (!post.open) return
    var asking by remember { mutableStateOf(false) }
    var sure by remember { mutableStateOf(false) }
    var gone by remember { mutableStateOf(false) }
    Panel {
        Row(Modifier.fillMaxWidth().toggleable(votes.on, role = Role.Switch) { yes -> if (yes) asking = true else post.no() }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Vote on the recordings"), style = MaterialTheme.typography.titleMedium)
                Quiet(if (votes.on) "Your answers are sent as you practise, and the ones people like come first." else "Sends your answers about each recording, so that everyone gets better ones. You'll see what is sent before it starts.")
            }
            Switch(votes.on, null, Modifier.padding(start = 12.dp))
        }
        val aside = env.store.crowd.hidden.let { h -> if (h.isEmpty()) 0 else (env.content.clips + env.packs.clips).count { it.id in h && it.id !in env.store.hidden } }
        if (aside > 0) Quiet(if (aside == 1) "One recording is set aside, because listeners found something wrong with it." else tr("%d recordings are set aside, because listeners found something wrong with them.", aside))
        if (votes.sent) TextButton({ if (sure) { sure = false; gone = true; post.forget() } else sure = true }) { Text(tr(if (sure) "Tap again to delete and stop" else "Delete what I sent")) }
        if (votes.erasing) Quiet("What you sent will be deleted as soon as the phone can reach the service.") else if (gone && !votes.on) Quiet("What you sent has been deleted.")
    }
    if (asking) AlertDialog({ asking = false }, confirmButton = { TextButton({ asking = false; gone = false; post.yes() }) { Text(tr("Yes, send them")) } }, dismissButton = { TextButton({ asking = false }) { Text(tr("No, thank you")) } },
        title = { Text(tr("Send your answers?")) }, text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("From now on, for each recording you hear, the app will send:"))
                SENT.forEach { Row { Text("•", Modifier.padding(end = 8.dp)); Text(tr(it)) } }
                Text(tr("Never your voice, your sentences, your name or your other practice."), style = MaterialTheme.typography.titleSmall)
                Text(tr("It goes to a small service of ours, kept at Cloudflare. They see your internet address, as any website does. We don't store it. Once a day the app also fetches what others said."))
                Text(tr("You can stop, or delete what you sent, whenever you like."))
            }
        })
}
