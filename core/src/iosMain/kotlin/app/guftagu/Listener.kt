@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import androidx.compose.runtime.*
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioEngine
import platform.Foundation.*
import platform.Speech.*

/** Speech recognition by Apple, in Urdu, or in Hindi where it doesn't know Urdu. */
class Listener(private val allowed: MicLeave = AskPhone) {
    private val language by lazy { hearing(SFSpeechRecognizer.supportedLocales().mapNotNull { (it as? NSLocale)?.localeIdentifier }) }
    val available get() = language != null
    var listening by mutableStateOf(false)
        private set
    var problem by mutableStateOf<String?>(null)
    /** Which attempt this is; answers to an earlier one are ignored. */
    private var turn = 0
    private var engine: AVAudioEngine? = null
    private var request: SFSpeechAudioBufferRecognitionRequest? = null
    private var task: SFSpeechRecognitionTask? = null

    init { Audio.onCall { if (engine != null) cancel() } }

    /** Runs [then] if the microphone is allowed, asking if need be. Otherwise only says why not, in [problem]. */
    fun withMic(then: () -> Unit) = allowed.microphone { ok -> if (ok) then() else problem = Trouble.MICROPHONE }

    fun start(onHeard: (String) -> Unit) {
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
        val recognizer = language?.let { l -> runCatching { SFSpeechRecognizer(NSLocale(localeIdentifier = l)) }.getOrNull() } ?: return fail(Trouble.BROKEN)
        // What the phone can do by itself needn't go to Apple.
        val alone = recognizer.supportsOnDeviceRecognition()
        if (!alone && !recognizer.available) return fail(Trouble.OFFLINE)
        val r = SFSpeechAudioBufferRecognitionRequest()
        r.shouldReportPartialResults = true
        r.requiresOnDeviceRecognition = alone
        if (!Audio.record()) return fail(Trouble.BROKEN)
        val e = AVAudioEngine()
        engine = e
        val format = e.inputNode.outputFormatForBus(0u)
        // Without a working microphone the format is empty, and listening with it would crash.
        if (format.sampleRate <= 0.0 || format.channelCount == 0u) return fail(Trouble.BROKEN)
        e.inputNode.installTapOnBus(0u, 1024u, format) { sound, _ -> sound?.let(r::appendAudioPCMBuffer) }
        e.prepare()
        if (!e.startAndReturnError(null)) return fail(Trouble.BROKEN)
        request = r

        var text = ""
        fun finish(error: NSError?) {
            cancel()
            if (text.isNotBlank()) onHeard(text)
            else problem = if (error == null) Trouble.UNHEARD else Trouble.of(error.domain, error.code)
        }
        task = recognizer.recognitionTaskWithRequest(r) { result, error ->
            onMain {
                if (mine == turn) {
                    result?.bestTranscription?.formattedString?.takeIf { it.isNotBlank() }?.let { text = it }
                    if (error != null || result?.isFinal() == true) finish(error)
                }
            }
        }
        val hush = Hush()
        var waited = 0
        fun watch() {
            if (mine != turn) return
            if (engine != null) { if (hush.over(text, (NSProcessInfo.processInfo.systemUptime * 1000).toLong())) stop() }
            // The last word on it may never come.
            else if (++waited > 25) return finish(null)
            later(200, ::watch)
        }
        watch()
    }

    /** Stops listening; what was heard still comes. */
    fun stop() { val r = request; if (r == null) cancel() else { hangUp(); r.endAudio() } }
    fun cancel() { turn++; listening = false; hangUp(); task?.cancel(); task = null; request = null }

    private fun hangUp() {
        val e = engine ?: return
        engine = null
        e.inputNode.removeTapOnBus(0u); e.stop()
        Audio.rest()
    }
}
