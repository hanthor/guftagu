package app.guftagu

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import androidx.compose.runtime.*

/** Plays all or part of a bundled recording. Times are in seconds. */
class ClipPlayer(private val context: Context) : Playing {
    override var playing by mutableStateOf(false); private set
    override var position by mutableFloatStateOf(0f); private set
    override var failed by mutableStateOf(false); private set
    override var onFail: () -> Unit = {}
    /** The recording and starting point last played, for screens with several players. */
    private var what by mutableStateOf("" to 0f)
    override fun on(clip: Clip) = what.first == clip.id
    override fun on(clip: Clip, from: Float) = what == clip.id to from
    private var player: MediaPlayer? = null
    private val main = Handler(Looper.getMainLooper())

    override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) {
        stop()
        what = clip.id to from
        failed = false
        position = from
        val p = MediaPlayer()
        player = p
        fun end() { if (player === p) { stop(); position = to; onEnd() } }
        val watch = object : Runnable {
            override fun run() {
                if (player !== p) return
                position = p.currentPosition / 1000f
                if (position >= to) end() else main.postDelayed(this, 30) // Short words last a tenth of a second.
            }
        }
        runCatching {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            if (clip.file != null) p.setDataSource(clip.file)
            else context.assets.openFd("${Language.folder()}/voices/${clip.id}.ogg").use { p.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            // A locked phone may otherwise fall asleep in the middle of the listening shelf.
            p.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
            p.setOnErrorListener { _, _, _ -> if (player === p) { stop(); failed = true; onFail() }; true }
            p.setOnCompletionListener { end() }
            p.setOnSeekCompleteListener {
                if (player === p) {
                    // Setting a speed also starts playback.
                    if (slow) p.playbackParams = p.playbackParams.setSpeed(0.75f) else p.start()
                    main.post(watch)
                }
            }
            p.prepare()
            p.seekTo((from * 1000).toLong(), MediaPlayer.SEEK_CLOSEST)
            playing = true
        }.onFailure { stop(); failed = true }
    }

    override fun stop() { playing = false; player?.release(); player = null }
}
