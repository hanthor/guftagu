package app.guftagu

import androidx.compose.runtime.*
import platform.Foundation.NSBundle

/** Plays all or part of a recording, bundled in the folder "voices" of the language's assets or from a pack. Times are in seconds. */
class ClipPlayer(private val gear: Gear = PhoneGear, private val turns: Turns = phoneTurns) : Playing {
    override var playing by mutableStateOf(false); private set
    override var position by mutableFloatStateOf(0f); private set
    override var failed by mutableStateOf(false); private set
    override var onFail: () -> Unit = {}
    override var refused = false; private set
    /** The recording and starting point last played, for screens with several players. */
    private var what by mutableStateOf("" to 0f)
    override fun on(clip: Clip) = what.first == clip.id
    override fun on(clip: Clip, from: Float) = what == clip.id to from
    private var player: Tape? = null
    /** Whether a recording is to go on with the phone locked, as on the listening shelf. */
    var carried: (Clip) -> Boolean = { false }

    init { turns.join(stop = ::stop) }

    /** Does nothing while the learner records themselves. */
    override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) {
        refused = turns.recording
        if (refused) return
        stop()
        what = clip.id to from
        failed = false
        position = from
        var p: Tape? = null
        fun end() { if (player === p) { stop(); position = to; onEnd() } }
        p = (clip.file ?: NSBundle.mainBundle.pathForResource(clip.id, "ogg", "assets/${Language.folder()}/voices"))?.let {
            gear.player(it, from, slow) { ok -> if (ok) end() else if (player === p) { stop(); failed = true; onFail() } }
        }
        val tape = p
        if (tape == null) { failed = true; return }
        fun watch() {
            if (player !== tape) return
            // At its very end a recording goes back to the start; the player says so then.
            if (tape.running) position = tape.at.toFloat()
            if (position >= to) end() else later(50, ::watch)
        }
        player = tape
        refused = !turns.play(carried(clip))
        if (!refused && tape.start()) { playing = true; watch() } else { stop(); failed = true }
    }

    override fun stop() { playing = false; player?.stop(); player = null }
}
