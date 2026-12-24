package app.guftagu

/** What comes from outside the app while the listening shelf plays: the lock screen's buttons, a call, headphones coming out. */
enum class Signal { PLAY, PAUSE, TOGGLE, NEXT, BACK, CALL, CALL_OVER, CALL_OVER_CARRY_ON, UNPLUGGED }

/** What the lock screen shows. Times are in seconds. */
data class Showing(val title: String, val artist: String, val seconds: Float, val position: Float, val on: Boolean)

/** The phone's controls for sound outside the app, and its news about sound. */
interface Outside {
    /** Starts listening; [hear] gets what happens, on the main thread. */
    fun open(hear: (Signal) -> Unit)
    fun show(now: Showing)
    /** Takes away what was shown and stops listening. */
    fun close()
}

/**
 * Looks after a [ShelfRun], which does the playing, so that it goes on with the phone locked. It does what Android's ShelfService does:
 * it gives way to calls and to other sound, and stops when headphones come out.
 */
class Carrier(private val outside: Outside, private val turns: Turns, private val tongue: () -> Tongue) {
    private var run: ShelfRun? = null
    /** Whether a call paused it, so that it may carry on afterwards. */
    private var waiting = false
    val on get() = run?.on == true

    /** Whether [clip] is being played by the shelf, and so is to be heard with the phone locked. */
    fun carries(clip: Clip) = run?.let { it.on && it.clip == clip } == true

    /** Looks after [shelf] until it stops or ends. */
    fun carry(shelf: ShelfRun) {
        if (shelf === run) return
        run?.let { it.pause(); drop() }
        run = shelf; shelf.changed = ::changed; outside.open(::hear)
    }

    /** The app has gone to the background: [rest] stops what never goes on there, and [recordings] the player, which a shelf that is on still needs. */
    fun leftApp(rest: () -> Unit, recordings: () -> Unit) { rest(); if (!on) recordings() }

    private fun hear(what: Signal) {
        val r = run ?: return
        if (what == Signal.CALL) { if (r.on) { waiting = true; r.pause() }; return }
        val resume = waiting
        waiting = false
        when (what) {
            Signal.PLAY -> r.play()
            Signal.PAUSE, Signal.UNPLUGGED -> r.pause()
            Signal.TOGGLE -> r.toggle()
            Signal.NEXT -> r.next()
            Signal.BACK -> r.back()
            Signal.CALL_OVER_CARRY_ON -> if (resume) r.play()
            Signal.CALL, Signal.CALL_OVER -> {}
        }
    }

    private fun changed() {
        val r = run ?: return
        val c = r.clip
        if (c == null || r.over) return drop()
        if (r.on) waiting = false
        val t = tongue()
        outside.show(Showing(t.name(c), t.say("Your listening shelf"), c.seconds, r.position, r.on))
    }

    private fun drop() {
        run?.changed = {}; run = null; waiting = false
        outside.close(); turns.leave()
    }
}
