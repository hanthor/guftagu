package app.guftagu

import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** The address of the voting service (see votes/README.md), such as "https://votes.example.com". While it's empty the app never mentions votes and contacts nobody. */
const val VOTES = "https://guftagu-votes.trogdor30001.workers.dev"

/** Sending votes on recordings, as the screens see it. */
interface Posting {
    val votes: Votes
    val open: Boolean
    fun yes()
    fun no()
    fun forget()
    fun sendFeedback(note: FeedbackNote): Boolean = false
    /** Sends what they said of the activities since the last time. Called on leaving a page, so that several taps go together. */
    fun sendRatings() {}
}

/**
 * Runs the errands of [votes] in the [background], one after another. Everything but the network itself is on the main thread, which [main] leads back to.
 * [send] is how the service is reached: it takes an address and what to post there, if anything, and gives the status and the text. Tests put their own here.
 */
@OptIn(ExperimentalTime::class)
class Post(override val votes: Votes, private val store: Store, private val at: () -> String, var send: (String, String?) -> Pair<Int, String>,
           private val background: (() -> Unit) -> Unit = ::inBackground, private val main: (() -> Unit) -> Unit) : Posting {
    var now: () -> Long = { Clock.System.now().toEpochMilliseconds() }
    private var busy = false
    override val open get() = at().isNotEmpty()

    init { store.crowd = if (open) votes.crowd else Crowd(); store.answered = { id -> if (open) { votes.add(store, id); go() } } }

    /** Does whatever there is to do. */
    fun go() {
        if (!open || busy) return
        val e = votes.next(now()) ?: return
        busy = true
        background {
            val (code, text) = try { send(at().trimEnd('/') + "/" + e.path, e.body) } catch (x: Exception) { 0 to "" }
            main { busy = false; votes.answered(e, code, text, now()); store.crowd = votes.crowd; go() }
        }
    }
    override fun yes() { votes.yes(); store.crowd = votes.crowd; go() }
    override fun no() { votes.no(); store.crowd = votes.crowd }
    override fun forget() { votes.forget(); store.crowd = votes.crowd; go() }
    override fun sendFeedback(note: FeedbackNote): Boolean = if (!open) false else votes.addFeedback(note).also { if (it) go() }
    override fun sendRatings() { if (votes.ratings.left > 0) go() }
}
