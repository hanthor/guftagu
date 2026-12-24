@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.*
import platform.CoreAudioTypes.kAudioFormatMPEG4AAC
import platform.Foundation.*
import platform.Speech.*
import platform.darwin.NSObject

/** A recording being played or made. */
interface Tape {
    val running: Boolean
    /** In seconds. */
    val at: Double
    fun start(): Boolean
    fun stop()
}

/** The microphone together with Apple's recogniser, for one attempt. */
interface Ears {
    /** Starts listening. Gives what went wrong, or null. [news] brings all the text so far, and at the end whether it is over and why; it comes on the main thread. */
    fun open(news: (text: String?, over: Boolean, error: NSError?) -> Unit): String?
    /** Closes the microphone; what was heard still comes. */
    fun close()
    fun cancel()
}

/** What makes and takes sound. Tests, which have neither, put their own in its place. */
interface Gear {
    /** The languages the recogniser knows. */
    val languages: List<String>
    /** For the file at [path], or null if it can't be played. [end] says on the main thread that it has played to its end, or couldn't. */
    fun player(path: String, from: Float = 0f, slow: Boolean = false, end: (Boolean) -> Unit): Tape?
    fun recorder(path: String): Tape?
    fun ears(language: String): Ears
}

object PhoneGear : Gear {
    override val languages by lazy { SFSpeechRecognizer.supportedLocales().mapNotNull { (it as? NSLocale)?.localeIdentifier } }
    override fun player(path: String, from: Float, slow: Boolean, end: (Boolean) -> Unit): Tape? =
        if (!NSFileManager.defaultManager.fileExistsAtPath(path)) null
        // Where Apple gives nothing back, Kotlin throws.
        else runCatching { AVAudioPlayer(NSURL.fileURLWithPath(path), null) }.getOrNull()?.let { PlayerTape(it, from, slow, end) }
    override fun recorder(path: String): Tape? {
        val settings = mapOf<Any?, Any?>(AVFormatIDKey to kAudioFormatMPEG4AAC, AVSampleRateKey to 44100.0, AVNumberOfChannelsKey to 1, AVEncoderBitRateKey to 96000)
        return runCatching { AVAudioRecorder(NSURL.fileURLWithPath(path), settings, null) }.getOrNull()?.let(::RecorderTape)
    }
    override fun ears(language: String): Ears = AppleEars(language)
}

private class PlayerTape(private val player: AVAudioPlayer, private val from: Float, slow: Boolean, end: (Boolean) -> Unit) : Tape {
    // iOS doesn't keep its delegates.
    private val played = Played(end)
    init { player.delegate = played; player.enableRate = true; player.rate = if (slow) 0.75f else 1f }
    override val running get() = player.playing
    override val at get() = player.currentTime
    override fun start(): Boolean {
        if (!player.prepareToPlay()) return false
        player.currentTime = from.toDouble()
        return player.play()
    }
    override fun stop() = player.stop()
}

/** Says when a recording has played to its end, or couldn't. */
private class Played(private val end: (Boolean) -> Unit) : NSObject(), AVAudioPlayerDelegateProtocol {
    override fun audioPlayerDidFinishPlaying(player: AVAudioPlayer, successfully: Boolean) = onMain { end(successfully) }
    override fun audioPlayerDecodeErrorDidOccur(player: AVAudioPlayer, error: NSError?) = onMain { end(false) }
}

private class RecorderTape(private val recorder: AVAudioRecorder) : Tape {
    override val running get() = recorder.recording
    override val at get() = recorder.currentTime
    override fun start() = recorder.record()
    override fun stop() = recorder.stop()
}

private class AppleEars(private val language: String) : Ears {
    private var engine: AVAudioEngine? = null
    private var request: SFSpeechAudioBufferRecognitionRequest? = null
    private var task: SFSpeechRecognitionTask? = null

    override fun open(news: (text: String?, over: Boolean, error: NSError?) -> Unit): String? {
        val recognizer = runCatching { SFSpeechRecognizer(NSLocale(localeIdentifier = language)) }.getOrNull() ?: return Trouble.BROKEN
        // What the phone can do by itself needn't go to Apple.
        val alone = recognizer.supportsOnDeviceRecognition()
        if (!alone && !recognizer.available) return Trouble.OFFLINE
        val r = SFSpeechAudioBufferRecognitionRequest()
        r.shouldReportPartialResults = true
        r.requiresOnDeviceRecognition = alone
        val e = AVAudioEngine()
        val format = e.inputNode.outputFormatForBus(0u)
        // Without a working microphone the format is empty, and listening with it would crash.
        if (format.sampleRate <= 0.0 || format.channelCount == 0u) return Trouble.BROKEN
        e.inputNode.installTapOnBus(0u, 1024u, format) { sound, _ -> sound?.let(r::appendAudioPCMBuffer) }
        engine = e
        e.prepare()
        if (!e.startAndReturnError(null)) return Trouble.BROKEN
        request = r
        task = recognizer.recognitionTaskWithRequest(r) { result, error ->
            onMain { news(result?.bestTranscription?.formattedString, error != null || result?.isFinal() == true, error) }
        }
        return null
    }
    private fun hangUp() { engine?.let { it.inputNode.removeTapOnBus(0u); it.stop() }; engine = null }
    override fun close() { hangUp(); request?.endAudio() }
    override fun cancel() { hangUp(); task?.cancel(); task = null; request = null }
}
