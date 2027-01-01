package app.guftagu

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.Locale

/** Whether a voice is a man's, going by its name; Android itself doesn't say. The four named are Google's Hindi ones. Null when unknown. */
fun manly(name: String): Boolean? = name.lowercase().let { n -> when {
    "female" in n || "hi-in-x-hia" in n || "hi-in-x-hic" in n -> false
    "male" in n || "hi-in-x-hid" in n || "hi-in-x-hie" in n -> true
    else -> null
} }

/**
 * Reads lines aloud with the phone's Hindi voice, reading the Devanagari, or else its Urdu one. Android's Hindi voice pronounces even Urdu words better.
 * A Bengali language is read by its Bengali voice. [languages] are the voices its settings name; without any, it is Urdu and Hindi.
 */
class Speaker(private val context: Context, private val languages: () -> List<String> = { emptyList() }, private val pakistan: () -> Boolean = { false }, private val preference: () -> String) : Speaking {
    override var voice by mutableStateOf(Voice.LOADING)
        private set
    /** Index in the list being read, or -1. */
    override var playing by mutableIntStateOf(-1)
        private set
    /** The word being spoken, where the engine says. */
    override var at by mutableStateOf<Spot?>(null)
        private set
    /** Engines can claim a voice that isn't downloaded and then fail to speak; true once every voice has failed. */
    override var silent by mutableStateOf(false)
        private set
    private val main = Handler(Looper.getMainLooper())
    private var batch = 0
    private var last: Pair<List<Line>, Boolean>? = null
    /** The instruction being spoken, and what to do once it has been. */
    private var lesson: Line? = null
    private var next: (() -> Unit)? = null
    private var tts: TextToSpeech? = null
    /** Voices that were claimed but failed to speak. */
    private val broken = mutableSetOf<Voice>()
    /** Men's and women's voices that failed to speak, and those in use now. */
    private val lost = mutableSetOf<String>()
    private val cast = mutableSetOf<String>()
    private var locale: Locale? = null
    /** What is being read through for the listening shelf, from line [first] of what was asked. */
    private class Read(val lines: List<Line>, val first: Int, val step: (Int) -> Unit, val over: (Boolean) -> Unit)
    private var read by mutableStateOf<Read?>(null)
    override val reading get() = read != null

    init { connect() }

    override fun connect() {
        tts?.shutdown()
        voice = Voice.LOADING
        tts = TextToSpeech(context) { status -> main.post { if (status == TextToSpeech.SUCCESS) choose() else voice = Voice.NONE } }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) = step(id) { it }
            override fun onAudioAvailable(id: String, audio: ByteArray) { main.post { silent = false } }
            override fun onDone(id: String) = step(id) { -1 }
            override fun onRangeStart(id: String, start: Int, end: Int, frame: Int) {
                val (b, i) = id.split(":").map { it.toInt() }
                main.post { if (b == batch) (if (i < 0) lesson else last?.first?.getOrNull(i))?.let { at = Spot(it, face(it), start) } }
            }
            @Deprecated("Deprecated in Java") override fun onError(id: String) = failed(id)
        })
    }

    private fun step(id: String, f: (Int) -> Int) {
        val (b, i) = id.split(":").map { it.toInt() }
        main.post {
            if (b != batch) return@post
            at = null
            if (i >= 0) {
                val r = read
                playing = f(i)
                // The last line has no silence after it, so once it has been said all is.
                if (r != null) if (playing >= 0) r.step(r.first + i) else if (i == r.lines.lastIndex) { read = null; r.over(true) }
            }
            else if (f(i) != i) { lesson = null; next.also { next = null }?.invoke() }
        }
    }

    private fun failed(id: String) {
        main.post {
            if (id.substringBefore(':').toInt() != batch) return@post
            val r = read; val i = maxOf(playing, id.substringAfter(':').toInt(), 0)
            playing = -1; at = null
            val told = lesson; val then = next; val content = last
            val before = voice
            // A man's or woman's voice may not be downloaded; the usual one still may.
            if (cast.isNotEmpty()) { lost += cast; cast.clear() } else { broken += voice; pick() }
            if (r != null) {
                // With another voice it goes on from the line that failed.
                read = null
                if (available) begin(Read(r.lines.drop(i), r.first + i, r.step, r.over)) else { voice = before; stop(); silent = true; r.over(false) }
            } else if (available) {
                if (told != null) teach(told, then)
                content?.let { (lines, slow) -> sayAll(lines, slow, after = told != null) }
            } else { voice = before; stop(); silent = true; then?.invoke() }
        }
    }

    override fun choose() {
        silent = false; broken.clear(); lost.clear()
        pick()
    }

    private fun pick() {
        val t = tts ?: return
        val found = Voice.wanted(languages(), preference() == "ur", pakistan()).filter { it.first !in broken }
            .map { (v, tag) -> v to Locale.forLanguageTag(tag) }
            .firstOrNull { (_, l) -> runCatching { t.isLanguageAvailable(l) }.getOrDefault(-2) >= TextToSpeech.LANG_AVAILABLE }
        locale = found?.second
        val ok = found != null && t.setLanguage(found.second) >= TextToSpeech.LANG_AVAILABLE
        voice = if (ok) found!!.first else Voice.NONE
    }

    private fun face(l: Line) = voice.text(l)

    /** Sets the voice for the next line. Without a man's or woman's voice of its own, the phone's usual one is made deeper or higher. */
    private fun cast(t: TextToSpeech, man: Boolean?) {
        val l = locale ?: return
        t.setLanguage(l); t.setPitch(1f)
        if (man == null) return
        val usual = runCatching { t.voice?.name }.getOrNull()?.let(::manly) ?: false
        if (usual == man) return
        val other = runCatching { t.voices }.getOrNull().orEmpty()
            .filter { runCatching { it.locale.isO3Language == l.isO3Language }.getOrDefault(false) && manly(it.name) == man && it.name !in lost && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
            .minWithOrNull(compareBy({ it.locale.country != l.country }, { it.isNetworkConnectionRequired }, { it.name }))
        if (other != null && t.setVoice(other) == TextToSpeech.SUCCESS) cast += other.name
        else { t.setLanguage(l); t.setPitch(if (man) 0.75f else 1.25f) }
    }

    override val available get() = voice.reads
    /** Safe to rely on sound alone, with the text hidden. */
    override val audible get() = available && !silent

    /** With [after], waits for the teacher to finish; otherwise cuts in. */
    override fun say(line: Line, slow: Boolean, after: Boolean) = sayAll(listOf(line), slow, after)

    /** An instruction from the teacher. [then] runs when it has been said, unless something else cuts in. */
    override fun teach(line: Line, then: (() -> Unit)?) {
        val t = tts
        if (t == null || !audible) { then?.invoke(); return }
        batch++; playing = -1; at = null; last = null; read = null; lesson = line; next = then
        cast.clear(); cast(t, null)
        t.setSpeechRate(0.95f)
        t.speak(face(line), TextToSpeech.QUEUE_FLUSH, null, "$batch:-1")
    }

    override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) {
        val t = tts ?: return
        if (!available) return
        val wait = after && lesson != null
        read = null
        if (!wait) { batch++; lesson = null; next = null; at = null; cast.clear() }
        last = lines to slow
        t.setSpeechRate(if (slow) 0.6f else 0.95f)
        lines.forEachIndexed { i, l ->
            cast(t, l.man)
            t.speak(face(l), if (i == 0 && !wait) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "$batch:$i")
            if (lines.size > 1) t.playSilentUtterance(350, TextToSpeech.QUEUE_ADD, "$batch:$i")
        }
    }

    override fun read(lines: List<Line>, step: (Int) -> Unit, over: (Boolean) -> Unit): Boolean { stop(); begin(Read(lines, 0, step, over)); return true }

    private fun begin(r: Read) {
        val t = tts
        if (t == null || !available || r.lines.isEmpty()) { r.over(false); return }
        batch++; playing = -1; at = null; lesson = null; next = null; last = r.lines to false; cast.clear(); read = r
        t.setSpeechRate(0.95f)
        r.lines.forEachIndexed { i, l ->
            cast(t, l.man)
            t.speak(face(l), if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "$batch:$i")
            if (i < r.lines.lastIndex) t.playSilentUtterance(600, TextToSpeech.QUEUE_ADD, "$batch:$i")
        }
    }

    override fun stop() { batch++; playing = -1; at = null; lesson = null; next = null; read = null; tts?.stop() }
}

/** Speech recognition; orders Hindi and Urdu by [hindiFirst] and falls back if the phone lacks the first. With [pakistan], it tries Pakistan's Urdu before India's. */
class Listener(private val context: Context, private val pakistan: () -> Boolean = { false }, private val hindiFirst: () -> Boolean = { true }) : Listening {
    override val available = SpeechRecognizer.isRecognitionAvailable(context)
    override var listening by mutableStateOf(false)
        private set
    override var problem by mutableStateOf<String?>(null)
    private var recognizer: SpeechRecognizer? = null
    /** Languages the phone has turned down. */
    private val refused = mutableSetOf<String>()

    /** The best language to listen in, of those not in [without]; see [hearing]. */
    private fun language(without: Set<String>) = hearing(listOf("hi-IN", "ur-IN", "ur-PK") - without, hindiFirst(), pakistan())

    // When all have been turned down, the first is asked once more.
    override fun start(onHeard: (String) -> Unit) = start(language(refused) ?: language(emptySet())!!, onHeard)

    private fun start(language: String, onHeard: (String) -> Unit) {
        cancel()
        problem = null
        listening = true
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(b: Bundle) {
                    listening = false
                    b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(onHeard)
                        ?: run { problem = "Didn't catch that. Try once more." }
                }
                override fun onError(e: Int) {
                    listening = false
                    // 12 and 13: language not supported / not downloaded.
                    if (e == 12 || e == 13 || e == SpeechRecognizer.ERROR_CLIENT) {
                        refused += language
                        language(refused)?.let { start(it, onHeard); return }
                    }
                    problem = when (e) {
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech check needs a connection. Say it aloud anyway, then reveal."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "The microphone isn't allowed. Turn it on in the phone's app settings."
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch that. Try once more."
                        else -> "Speech check isn't working right now. Say it aloud anyway, then reveal."
                    }
                }
                override fun onReadyForSpeech(p: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(b: Bundle?) {}
                override fun onEvent(t: Int, b: Bundle?) {}
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName))
        }
    }

    override fun stop() { recognizer?.stopListening() }
    override fun cancel() { listening = false; recognizer?.destroy(); recognizer = null }
}

/** Records the learner's own voice to the cache and plays it back. A recording to be kept moves to a folder that phone backups leave out, under a name with a slash. Nothing leaves the phone. */
class VoiceNote(private val context: Context) : Recording {
    override var recording by mutableStateOf(false)
        private set
    override var playing by mutableStateOf<String?>(null)
        private set
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null

    /** The last recording that couldn't be played. */
    override var failed by mutableStateOf<String?>(null)
        private set

    private fun file(name: String) = File(if ('/' in name) File(context.noBackupFilesDir, "mine") else context.cacheDir, "$name.m4a")
    override fun has(name: String) = file(name).length() > 0
    override fun path(name: String): String = file(name).path
    /** Keeps the recording [from] as [to], in place of any before it. With [copy] the first stays too. False if there was nothing to keep. */
    override fun keep(from: String, to: String, copy: Boolean): Boolean {
        stop()
        return has(from) && runCatching { file(to).parentFile!!.mkdirs(); file(from).copyTo(file(to), overwrite = true); if (!copy) file(from).delete() }.isSuccess
    }
    /** Deletes every kept recording except [names], once a backup has replaced what they belonged to. */
    override fun tidy(names: Set<String>) { stop(); val keep = names.map(::file).toSet(); File(context.noBackupFilesDir, "mine").walk().filter { it.isFile && it !in keep }.toList().forEach { it.delete() } }
    override fun delete(name: String) { stop(); file(name).delete() }

    override fun record(name: String): Boolean {
        stop()
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        return runCatching {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44100)
            r.setAudioEncodingBitRate(96000)
            r.setOutputFile(file(name).path)
            r.prepare(); r.start()
            recorder = r; recording = true
        }.onFailure { r.release() }.isSuccess
    }

    /** Returns false if nothing usable was recorded. */
    override fun stopRecording(): Boolean {
        val r = recorder ?: return false
        recorder = null; recording = false
        val ok = runCatching { r.stop() }.isSuccess
        r.release()
        return ok
    }

    override fun play(name: String) {
        stop(); failed = null
        val p = MediaPlayer()
        runCatching {
            p.setDataSource(file(name).path)
            p.setOnCompletionListener { stop() }
            p.prepare(); p.start()
            player = p; playing = name
        }.onFailure { p.release(); failed = name }
    }

    override fun stop() { stopRecording(); player?.release(); player = null; playing = null }
}
