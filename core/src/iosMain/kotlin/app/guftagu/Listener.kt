package app.guftagu

import androidx.compose.runtime.*
import platform.Foundation.*

/** Speech recognition by Apple, ordering Hindi and Urdu by [hindiFirst]. */
class Listener(private val allowed: MicLeave = AskPhone, private val gear: Gear = PhoneGear, private val turns: Turns = phoneTurns, private val pakistan: () -> Boolean = { false }, private val hindiFirst: () -> Boolean = { true }) : Listening {
    private val language get() = hearing(gear.languages, hindiFirst(), pakistan())
    override val available get() = language != null
    override var listening by mutableStateOf(false)
        private set
    override var problem by mutableStateOf<String?>(null)
    /** Which attempt this is; answers to an earlier one are ignored. */
    private var turn = 0
    private var ears: Ears? = null
    /** Whether the microphone is closed and only the last of the text is still to come. That needs no sound, so nothing need end it. */
    private var closed = false
    private val me = turns.join { if (!closed) cancel() }

    /** Runs [then] if the microphone is allowed, asking if need be. Otherwise only says why not, in [problem]. */
    fun withMic(then: () -> Unit) {
        val mine = turn
        allowed.microphone { ok -> if (!ok) problem = Trouble.MICROPHONE else if (mine == turn) then() }
    }

    override fun start(onHeard: (String) -> Unit) {
        cancel()
        problem = null
        listening = true
        val mine = turn
        allowed.microphone { mic ->
            if (mine == turn) if (!mic) fail(Trouble.MICROPHONE) else allowed.speech { ok ->
                if (mine == turn) if (!ok) fail(Trouble.SPEECH) else hear(mine, onHeard)
            }
        }
    }

    private fun fail(why: String) { cancel(); problem = why }

    private fun hear(mine: Int, onHeard: (String) -> Unit) {
        val e = language?.let(gear::ears) ?: return fail(Trouble.BROKEN)
        if (!turns.record(me)) return fail(Trouble.BROKEN)
        ears = e
        var text = ""
        fun finish(error: NSError?) {
            cancel()
            if (text.isNotBlank()) onHeard(text)
            else problem = if (error == null) Trouble.UNHEARD else Trouble.of(error.domain, error.code)
        }
        val wrong = e.open { heard, over, error ->
            if (mine == turn) {
                heard?.takeIf { it.isNotBlank() }?.let { text = it }
                if (over) finish(error)
            }
        }
        if (wrong != null) return fail(wrong)
        val hush = Hush()
        var waited = 0
        fun watch() {
            if (mine != turn) return
            if (!closed) { if (hush.over(text, (NSProcessInfo.processInfo.systemUptime * 1000).toLong())) stop() }
            // The last word on it may never come.
            else if (++waited > 25) return finish(null)
            later(200, ::watch)
        }
        watch()
    }

    /** Stops listening; what was heard still comes. */
    override fun stop() {
        val e = ears ?: return cancel()
        if (closed) return
        closed = true; e.close(); turns.done(me)
    }
    override fun cancel() { allowed.drop(); turn++; listening = false; closed = false; ears?.cancel(); ears = null; turns.done(me) }
}
