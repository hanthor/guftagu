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

/** Reads lines aloud with the phone's Hindi voice, reading the Devanagari, or else its Urdu one. A Bengali language is read by its Bengali voice. */
class Speaker(
    private val voices: () -> List<PhoneVoice> = ::phoneVoices, private val synthesizer: AVSpeechSynthesizer = AVSpeechSynthesizer(), private val turns: Turns = phoneTurns,
    /** The voices the language's settings name. Without any, it is Urdu and Hindi. */
    private val languages: () -> List<String> = { emptyList() },
    private val pakistan: () -> Boolean = { false },
    private val preference: () -> String,
) : Speaking {
    override var voice by mutableStateOf(Voice.LOADING)
        private set
    /** Index in the list being read, or -1. */
    override var playing by mutableIntStateOf(-1)
        private set
    /** The word being spoken. */
    override var at by mutableStateOf<Spot?>(null)
        private set
    /** True once the phone has refused to let the voice sound, until it does or [connect] is called. */
    override var silent by mutableStateOf(false)
        private set
    private var cast = Cast(emptyList(), false)
    /** The instruction being spoken, and what to do once it has been. */
    private var lesson: Line? = null
    private var next: (() -> Unit)? = null
    /** What to tell whoever had something read through for the listening shelf. */
    private class Read(val step: (Int) -> Unit, val over: (Boolean) -> Unit)
    private var read by mutableStateOf<Read?>(null)
    override val reading get() = read != null

    /** A line given to the voice; [index] is -1 for an instruction. */
    private class Said(val utterance: AVSpeechUtterance, val line: Line, val text: String, val index: Int)
    /** What is being read or waits to be. News of anything else is old. */
    private var queue = listOf<Said>()
    private fun find(u: AVSpeechUtterance) = queue.firstOrNull { it.utterance == u }

    private val news = object : NSObject(), AVSpeechSynthesizerDelegateProtocol {
        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didStartSpeechUtterance: AVSpeechUtterance) =
            onMain { find(didStartSpeechUtterance)?.let { at = null; if (it.index >= 0) { playing = it.index; read?.step?.invoke(it.index) } } }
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
    override fun connect() = choose()
    override fun choose() {
        silent = false
        cast = Cast(voices(), urduFirst = preference() == "ur", languages = languages(), pakistan = pakistan())
        voice = cast.voice
    }

    private fun finished(said: Said) {
        queue = queue - said
        at = null
        if (said.index >= 0) { playing = -1; if (queue.isEmpty()) read?.let { read = null; it.over(true) } }
        else { lesson = null; next.also { next = null }?.invoke() }
    }

    override val available get() = voice.reads
    /** Safe to rely on sound alone, with the text hidden. Whether the silent switch is on, iOS doesn't tell. */
    override val audible get() = available && !silent

    /** With [after], waits for the teacher to finish; otherwise cuts in. Like the rest, does nothing while the learner records themselves. */
    override fun say(line: Line, slow: Boolean, after: Boolean) = sayAll(listOf(line), slow, after)

    /** An instruction from the teacher. [then] runs when it has been said, unless something else cuts in, or at once if it can't be said. */
    override fun teach(line: Line, then: (() -> Unit)?) {
        if (!audible || turns.recording) { then?.invoke(); return }
        stop()
        if (!sound()) { then?.invoke(); return }
        lesson = line; next = then
        speak(line, -1, null, slow = false, pause = false)
    }

    override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) {
        if (!available || turns.recording) return
        if (!after || lesson == null) stop()
        read = null
        if (!sound()) return
        lines.forEachIndexed { i, l -> speak(l, i, l.man, slow, pause = lines.size > 1) }
    }

    /** Unlike the rest, this is heard with the silent switch on and the phone locked, as recordings on the shelf are. */
    override fun read(lines: List<Line>, step: (Int) -> Unit, over: (Boolean) -> Unit): Boolean {
        if (turns.recording) return false
        stop()
        if (!turns.play(carried = true)) return false
        if (!available || lines.isEmpty()) { over(false); return true }
        read = Read(step, over)
        lines.forEachIndexed { i, l -> speak(l, i, l.man, slow = false, pause = i < lines.lastIndex) }
        return true
    }

    private fun sound() = turns.play().also { silent = !it }

    private fun speak(line: Line, index: Int, man: Boolean?, slow: Boolean, pause: Boolean) {
        val (who, pitch) = cast.of(man) ?: return
        val text = voice.text(line)
        val u = AVSpeechUtterance(string = text)
        u.voice = AVSpeechSynthesisVoice.voiceWithIdentifier(who.id)
        u.pitchMultiplier = pitch
        u.rate = AVSpeechUtteranceDefaultSpeechRate * if (slow) 0.6f else 0.95f
        if (pause) u.postUtteranceDelay = 0.35
        queue = queue + Said(u, line, text, index)
        synthesizer.speakUtterance(u)
    }

    override fun stop() {
        queue = emptyList(); playing = -1; at = null; lesson = null; next = null; read = null
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
    }
}
