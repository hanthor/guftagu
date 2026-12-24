@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import androidx.compose.runtime.*
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSBundle

/** Plays all or part of a recording, bundled in the folder "voices" or from a pack. Times are in seconds. */
class ClipPlayer {
    var playing by mutableStateOf(false); private set
    var position by mutableFloatStateOf(0f); private set
    var failed by mutableStateOf(false); private set
    /** The recording and starting point last played, for screens with several players. */
    private var what by mutableStateOf("" to 0f)
    fun on(clip: Clip) = what.first == clip.id
    fun on(clip: Clip, from: Float) = what == clip.id to from
    private var player: AVAudioPlayer? = null
    private var played: Played? = null

    init { Audio.onCall(::stop) }

    fun play(clip: Clip, from: Float = 0f, to: Float = clip.seconds, slow: Boolean = false, onEnd: () -> Unit = {}) {
        stop()
        what = clip.id to from
        failed = false
        position = from
        val p = (clip.file ?: NSBundle.mainBundle.pathForResource(clip.id, "ogg", "voices"))?.let(::player)
        if (p == null) { failed = true; return }
        fun end() { if (player === p) { stop(); position = to; onEnd() } }
        fun watch() {
            if (player !== p) return
            // At its very end a recording goes back to the start; Played ends it then.
            if (p.playing) position = p.currentTime.toFloat()
            if (position >= to) end() else later(50, ::watch)
        }
        player = p
        played = Played { ok -> if (ok) end() else if (player === p) { stop(); failed = true } }
        p.delegate = played
        p.enableRate = true
        p.rate = if (slow) 0.75f else 1f
        val ready = p.prepareToPlay()
        p.currentTime = from.toDouble()
        if (ready && Audio.play() && p.play()) { playing = true; watch() } else { stop(); failed = true }
    }

    fun stop() { playing = false; player?.stop(); player = null; played = null }
}
