@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.*
import platform.Foundation.*
import platform.MediaPlayer.*

/** The lock screen's controls for sound, and what the iPhone says about calls and headphones. */
class PhoneOutside : Outside {
    /** Undoes what [open] did. */
    private var undo = listOf<() -> Unit>()

    override fun open(hear: (Signal) -> Unit) {
        close()
        val commands = MPRemoteCommandCenter.sharedCommandCenter()
        fun button(command: MPRemoteCommand, what: Signal): () -> Unit {
            val target = command.addTargetWithHandler { _ -> hear(what); MPRemoteCommandHandlerStatusSuccess }
            command.enabled = true
            return { command.removeTarget(target) }
        }
        fun on(news: String?, run: (Map<Any?, *>) -> Unit): () -> Unit {
            val watch = NSNotificationCenter.defaultCenter.addObserverForName(news, null, NSOperationQueue.mainQueue) { n -> n?.userInfo?.let(run) }
            return { NSNotificationCenter.defaultCenter.removeObserver(watch) }
        }
        // As text, because a number may arrive as Kotlin's or as Apple's.
        fun Map<Any?, *>.number(key: String?) = get(key)?.toString()?.toLongOrNull() ?: 0L
        undo = listOf(
            button(commands.playCommand, Signal.PLAY), button(commands.pauseCommand, Signal.PAUSE), button(commands.togglePlayPauseCommand, Signal.TOGGLE),
            button(commands.nextTrackCommand, Signal.NEXT), button(commands.previousTrackCommand, Signal.BACK),
            on(AVAudioSessionInterruptionNotification) { news ->
                when (news.number(AVAudioSessionInterruptionTypeKey)) {
                    AVAudioSessionInterruptionTypeBegan.toLong() -> hear(Signal.CALL)
                    AVAudioSessionInterruptionTypeEnded.toLong() -> hear(
                        if (news.number(AVAudioSessionInterruptionOptionKey) and AVAudioSessionInterruptionOptionShouldResume.toLong() != 0L) Signal.CALL_OVER_CARRY_ON else Signal.CALL_OVER)
                }
            },
            on(AVAudioSessionRouteChangeNotification) { news ->
                if (news.number(AVAudioSessionRouteChangeReasonKey) == AVAudioSessionRouteChangeReasonOldDeviceUnavailable.toLong()) hear(Signal.UNPLUGGED)
            },
        )
    }

    override fun show(now: Showing) {
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = mapOf<Any?, Any?>(
            MPMediaItemPropertyTitle to now.title, MPMediaItemPropertyArtist to now.artist, MPMediaItemPropertyPlaybackDuration to now.seconds.toDouble(),
            // The phone counts on from here by itself.
            MPNowPlayingInfoPropertyElapsedPlaybackTime to now.position.toDouble(), MPNowPlayingInfoPropertyPlaybackRate to if (now.on) 1.0 else 0.0,
        )
    }

    override fun close() {
        if (undo.isEmpty()) return
        undo.forEach { it() }; undo = emptyList()
        MPNowPlayingInfoCenter.defaultCenter().nowPlayingInfo = null
    }
}
