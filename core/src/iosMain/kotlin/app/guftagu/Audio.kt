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

/** The sound settings of the app. */
internal object PhoneSession : Session {
    /** The silent switch then silences the app, as it does a game. */
    override fun play() = use(AVAudioSessionCategorySoloAmbient)
    /** Only this goes on with the phone locked, and it pays no heed to the silent switch. Also needs UIBackgroundModes in Info.plist. */
    override fun carry() = use(AVAudioSessionCategoryPlayback)
    override fun leave() { rest(); AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategorySoloAmbient, null) }
    /** Playing under this would ignore the silent switch, so [play] always sets its own. */
    override fun record() = use(AVAudioSessionCategoryRecord)
    override fun rest() { AVAudioSession.sharedInstance().setActive(false, AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, null) }
    private fun use(category: String?) = AVAudioSession.sharedInstance().run { setCategory(category, null) && setActive(true, null) }
}

/** Stops everyone when a call, an alarm or Siri takes the sound. */
internal fun Turns.heedCalls() = apply {
    NSNotificationCenter.defaultCenter.addObserverForName(AVAudioSessionInterruptionNotification, null, null) { n ->
        // As text, because the number may arrive as Kotlin's or as Apple's.
        if (n?.userInfo?.get(AVAudioSessionInterruptionTypeKey)?.toString() == "$AVAudioSessionInterruptionTypeBegan") stopAll()
    }
}

/** Everything in the app that plays or listens takes turns here. */
val phoneTurns = Turns(PhoneSession).heedCalls()

/** What the learner lets the app use. iOS asks them once and remembers; after that the answer comes straight away. Answers arrive on the main thread. */
interface MicLeave {
    /** Whether the microphone may be used now, without asking. */
    val canRecord: Boolean
    fun microphone(answer: (Boolean) -> Unit)
    fun speech(answer: (Boolean) -> Unit)
    /** Forgets a request that still waits for the learner to read why. */
    fun drop() {}
}

/** iOS ends an app that asks without NSMicrophoneUsageDescription and NSSpeechRecognitionUsageDescription in its Info.plist. */
object AskPhone : MicLeave {
    override val canRecord get() = AVAudioSession.sharedInstance().recordPermission == AVAudioSessionRecordPermissionGranted
    /** What the screens show before iOS asks for the first time. */
    val sayFirst = SayFirst()
    override fun drop() = sayFirst.drop()
    override fun microphone(answer: (Boolean) -> Unit) = sayFirst.before(AVAudioSession.sharedInstance().recordPermission == AVAudioSessionRecordPermissionUndetermined, why("NSMicrophoneUsageDescription")) {
        AVAudioSession.sharedInstance().requestRecordPermission { ok -> onMain { answer(ok) } }
    }
    override fun speech(answer: (Boolean) -> Unit) = sayFirst.before(SFSpeechRecognizer.authorizationStatus() == SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusNotDetermined, why("NSSpeechRecognitionUsageDescription")) {
        SFSpeechRecognizer.requestAuthorization { s ->
            onMain { answer(s == SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusAuthorized) }
        }
    }
    private fun why(key: String) = Prompts.reasons.getValue(key)
}
