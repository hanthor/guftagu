@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.*
import platform.Foundation.*
import platform.Speech.SFSpeechRecognizer
import platform.Speech.SFSpeechRecognizerAuthorizationStatus
import platform.darwin.*

internal fun onMain(run: () -> Unit) = dispatch_async(dispatch_get_main_queue(), run)
internal fun later(ms: Long, run: () -> Unit) = dispatch_after(dispatch_time(DISPATCH_TIME_NOW, ms * 1_000_000), dispatch_get_main_queue(), run)

/** The app's share of the phone's sound. */
internal object Audio {
    /** Before playing anything: the silent switch then silences the app, as it does a game. False if the phone won't allow sound now, as in a call. */
    fun play() = use(AVAudioSessionCategorySoloAmbient)
    /** Before using the microphone. Playing under this would ignore the silent switch, so [play] always sets its own. */
    fun record() = use(AVAudioSessionCategoryRecord)
    /** After using the microphone, so that other apps' sound may go on. */
    fun rest() { AVAudioSession.sharedInstance().setActive(false, AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, null) }
    private fun use(category: String?) = AVAudioSession.sharedInstance().run { setCategory(category, null) && setActive(true, null) }

    /** Runs [stop] when a call, an alarm or Siri takes the sound. Nothing starts again by itself afterwards. For things that live as long as the app. */
    fun onCall(stop: () -> Unit) {
        NSNotificationCenter.defaultCenter.addObserverForName(AVAudioSessionInterruptionNotification, null, null) { n ->
            // As text, because the number may arrive as Kotlin's or as Apple's.
            if (n?.userInfo?.get(AVAudioSessionInterruptionTypeKey)?.toString() == "$AVAudioSessionInterruptionTypeBegan") stop()
        }
    }
}

/** What the learner lets the app use. iOS asks them once and remembers; after that the answer comes straight away. Answers arrive on the main thread. */
interface MicLeave {
    /** Whether the microphone may be used now, without asking. */
    val canRecord: Boolean
    fun microphone(answer: (Boolean) -> Unit)
    fun speech(answer: (Boolean) -> Unit)
}

/** iOS ends an app that asks without NSMicrophoneUsageDescription and NSSpeechRecognitionUsageDescription in its Info.plist. */
object AskPhone : MicLeave {
    override val canRecord get() = AVAudioSession.sharedInstance().recordPermission == AVAudioSessionRecordPermissionGranted
    override fun microphone(answer: (Boolean) -> Unit) = AVAudioSession.sharedInstance().requestRecordPermission { ok -> onMain { answer(ok) } }
    override fun speech(answer: (Boolean) -> Unit) = SFSpeechRecognizer.requestAuthorization { s ->
        onMain { answer(s == SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusAuthorized) }
    }
}

/** Says when a recording has played to its end, or couldn't. iOS doesn't keep its delegates, so whoever plays must. */
internal class Played(private val end: (Boolean) -> Unit) : NSObject(), AVAudioPlayerDelegateProtocol {
    override fun audioPlayerDidFinishPlaying(player: AVAudioPlayer, successfully: Boolean) = onMain { end(successfully) }
    override fun audioPlayerDecodeErrorDidOccur(player: AVAudioPlayer, error: NSError?) = onMain { end(false) }
}

/** A player for the file at [path], or null if it can't be played. */
internal fun player(path: String): AVAudioPlayer? =
    if (!NSFileManager.defaultManager.fileExistsAtPath(path)) null
    // Where Apple gives nothing back, Kotlin throws.
    else runCatching { AVAudioPlayer(NSURL.fileURLWithPath(path), null) }.getOrNull()
