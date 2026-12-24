@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import androidx.compose.runtime.*
import kotlinx.cinterop.*
import platform.AVFAudio.*
import platform.Foundation.NSRange
import platform.darwin.NSObject

/** The voices on this phone, in any language. */
private fun phoneVoices() = AVSpeechSynthesisVoice.speechVoices().filterIsInstance<AVSpeechSynthesisVoice>().map { v ->
    PhoneVoice(v.identifier, v.language, when (v.gender) {
        AVSpeechSynthesisVoiceGender.AVSpeechSynthesisVoiceGenderMale -> true
        AVSpeechSynthesisVoiceGender.AVSpeechSynthesisVoiceGenderFemale -> false
        else -> null
    }, v.quality.toInt())
}

/** Reads lines aloud with the phone's Hindi voice, reading the Devanagari, or else its Urdu one. */
class Speaker(
    private val voices: () -> List<PhoneVoice> = ::phoneVoices, private val synthesizer: AVSpeechSynthesizer = AVSpeechSynthesizer(), private val turns: Turns = phoneTurns,
    private val preference: () -> String,
) {
    var voice by mutableStateOf(Voice.LOADING)
        private set
    /** Index in the list being read, or -1. */
    var playing by mutableIntStateOf(-1)
        private set
    /** The word being spoken. */
    var at by mutableStateOf<Spot?>(null)
        private set
    /** True once the phone has refused to let the voice sound, until it does or [connect] is called. */
    var silent by mutableStateOf(false)
        private set
    private var cast = Cast(emptyList(), false)
    /** The instruction being spoken, and what to do once it has been. */
    private var lesson: Line? = null
    private var next: (() -> Unit)? = null

    /** A line given to the voice; [index] is -1 for an instruction. */
    private class Said(val utterance: AVSpeechUtterance, val line: Line, val text: String, val index: Int)
    /** What is being read or waits to be. News of anything else is old. */
    private var queue = listOf<Said>()
    private fun find(u: AVSpeechUtterance) = queue.firstOrNull { it.utterance == u }

    private val news = object : NSObject(), AVSpeechSynthesizerDelegateProtocol {
        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didStartSpeechUtterance: AVSpeechUtterance) =
            onMain { find(didStartSpeechUtterance)?.let { at = null; if (it.index >= 0) playing = it.index } }
        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didFinishSpeechUtterance: AVSpeechUtterance) =
            onMain { find(didFinishSpeechUtterance)?.let(::finished) }
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, willSpeakRangeOfSpeechString: CValue<NSRange>, utterance: AVSpeechUtterance) {
            val start = willSpeakRangeOfSpeechString.useContents { location.toInt() }
            onMain { find(utterance)?.let { at = Spot(it.line, it.text, start) } }
        }
    }
    // It speaks under the app's own sound settings, so the silent switch holds for it too.
    init { synthesizer.delegate = news; connect(); turns.join(stop = ::stop) }

    /** Looks again at which voices there are, as after a visit to the phone's settings. */
    fun connect() = choose()
    fun choose() {
        silent = false
        cast = Cast(voices(), urduFirst = preference() == "ur")
        voice = cast.voice
    }

    private fun finished(said: Said) {
        queue = queue - said
        at = null
        if (said.index >= 0) playing = -1
        else { lesson = null; next.also { next = null }?.invoke() }
    }

    val available get() = voice == Voice.URDU || voice == Voice.HINDI
    /** Safe to rely on sound alone, with the text hidden. Whether the silent switch is on, iOS doesn't tell. */
    val audible get() = available && !silent

    /** With [after], waits for the teacher to finish; otherwise cuts in. Like the rest, does nothing while the learner records themselves. */
    fun say(line: Line, slow: Boolean = false, after: Boolean = false) = sayAll(listOf(line), slow, after)

    /** An instruction from the teacher. [then] runs when it has been said, unless something else cuts in, or at once if it can't be said. */
    fun teach(line: Line, then: (() -> Unit)? = null) {
        if (!audible || turns.recording) { then?.invoke(); return }
        stop()
        if (!sound()) { then?.invoke(); return }
        lesson = line; next = then
        speak(line, -1, null, slow = false, pause = false)
    }

    fun sayAll(lines: List<Line>, slow: Boolean = false, after: Boolean = false) {
        if (!available || turns.recording) return
        if (!after || lesson == null) stop()
        if (!sound()) return
        lines.forEachIndexed { i, l -> speak(l, i, l.man, slow, pause = lines.size > 1) }
    }

    private fun sound() = turns.play().also { silent = !it }

    private fun speak(line: Line, index: Int, man: Boolean?, slow: Boolean, pause: Boolean) {
        val (who, pitch) = cast.of(man) ?: return
        val text = if (voice == Voice.HINDI) line.hi else line.ur
        val u = AVSpeechUtterance(string = text)
        u.voice = AVSpeechSynthesisVoice.voiceWithIdentifier(who.id)
        u.pitchMultiplier = pitch
        u.rate = AVSpeechUtteranceDefaultSpeechRate * if (slow) 0.6f else 0.95f
        if (pause) u.postUtteranceDelay = 0.35
        queue = queue + Said(u, line, text, index)
        synthesizer.speakUtterance(u)
    }

    fun stop() {
        queue = emptyList(); playing = -1; at = null; lesson = null; next = null
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
    }
}
