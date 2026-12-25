package app.guftagu

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateMapOf
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineNemoEncDecCtcModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

/**
 * Offline on-device speech-to-text via sherpa-onnx (Silero VAD + AI4Bharat IndicConformer CTC int8).
 * Models are downloaded once on demand into `noBackupFilesDir/asr/` with SHA-256 verification.
 */
class SherpaTranscriber(context: Context) : StoryTranscriber {
    private val modelRoot = File(context.noBackupFilesDir, "asr")
    private val main = Handler(Looper.getMainLooper())
    private val states = mutableStateMapOf<String, AsrModelState>()

    override val available: Boolean = true

    private data class RemoteFile(val relPath: String, val url: String, val bytes: Long, val sha256: String)

    private val vadFile = RemoteFile(
        relPath = "silero_vad.onnx",
        url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx",
        bytes = 643_854L,
        sha256 = "9e2449e1087496d8d4caba907f23e0bd3f78d91fa552479bb9c23ac09cbb1fd6",
    )
    private val tokensFile = RemoteFile(
        relPath = "tokens.txt",
        url = "https://huggingface.co/parismitaglobalsolutions/indicconformer-sherpa-onnx/resolve/main/tokens.txt",
        bytes = 67_605L,
        sha256 = "ee60967630213f31951817ac8b402b92ec18cce80718a24a49b388e56672dfb2",
    )
    private val langModels = mapOf(
        "hi" to RemoteFile(
            relPath = "hi/model.int8.onnx",
            url = "https://huggingface.co/parismitaglobalsolutions/indicconformer-sherpa-onnx/resolve/main/hi/model.int8.onnx",
            bytes = 197_595_593L,
            sha256 = "915c71e04dd7e5378a4057fdebb252b3a587188e4e99db6d7ce0909ad5ad05fa",
        ),
        "ur" to RemoteFile(
            relPath = "ur/model.int8.onnx",
            url = "https://huggingface.co/parismitaglobalsolutions/indicconformer-sherpa-onnx/resolve/main/ur/model.int8.onnx",
            bytes = 197_585_089L,
            sha256 = "0239f1c371a38f7623f29a8d7bae79f91f16f58aba45ea67103630dbb425cb07",
        ),
    )

    init {
        refreshStates()
    }

    private fun refreshStates() {
        langModels.keys.forEach { lang ->
            val ok = isDownloaded(lang)
            states[lang] = (states[lang] ?: AsrModelState()).copy(downloaded = ok, sizeMb = 190)
        }
    }

    private fun isDownloaded(lang: String): Boolean {
        val m = langModels[lang] ?: return false
        return File(modelRoot, vadFile.relPath).isFile &&
            File(modelRoot, tokensFile.relPath).isFile &&
            File(modelRoot, m.relPath).isFile
    }

    override fun state(lang: String): AsrModelState =
        states[lang] ?: AsrModelState(downloaded = isDownloaded(lang), sizeMb = 190)

    override fun download(lang: String, onDone: (Boolean, String?) -> Unit) {
        val model = langModels[lang] ?: return onDone(false, "Unsupported language: $lang")
        if (state(lang).downloading) return
        val needed = listOf(vadFile, tokensFile, model).filter { !File(modelRoot, it.relPath).isFile }
        if (needed.isEmpty()) {
            states[lang] = AsrModelState(downloaded = true, sizeMb = 190)
            onDone(true, null)
            return
        }
        val totalBytes = needed.sumOf { it.bytes }.coerceAtLeast(1L)
        states[lang] = AsrModelState(downloaded = false, downloading = true, progress = 0f, sizeMb = 190)

        thread(name = "guftagu-asr-dl-$lang") {
            var doneBytes = 0L
            try {
                for (rf in needed) {
                    downloadVerified(rf) { added ->
                        doneBytes += added
                        val pct = (doneBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
                        main.post {
                            states[lang] = AsrModelState(downloaded = false, downloading = true, progress = pct, sizeMb = 190)
                        }
                    }
                }
                main.post {
                    states[lang] = AsrModelState(downloaded = true, downloading = false, progress = 1f, sizeMb = 190)
                    onDone(true, null)
                }
            } catch (e: Exception) {
                main.post {
                    states[lang] = AsrModelState(downloaded = false, downloading = false, progress = 0f, sizeMb = 190, error = e.message)
                    onDone(false, e.message ?: "Download failed.")
                }
            }
        }
    }

    override fun transcribe(audioPath: String, lang: String, onDone: (Result<List<TranscribeSegment>>) -> Unit) {
        val model = langModels[lang] ?: return onDone(Result.failure(IllegalArgumentException("Unsupported language: $lang")))
        if (!isDownloaded(lang)) {
            return onDone(Result.failure(IllegalStateException("Download the offline model first.")))
        }
        thread(name = "guftagu-asr-run-$lang") {
            val result = runCatching {
                val samples = AudioDecoder.decodeTo16kMono(audioPath)
                if (samples.isEmpty()) return@runCatching emptyList()
                val vadPath = File(modelRoot, vadFile.relPath).absolutePath
                val tokensPath = File(modelRoot, tokensFile.relPath).absolutePath
                val modelPath = File(modelRoot, model.relPath).absolutePath

                val vadConfig = VadModelConfig(
                    sileroVadModelConfig = SileroVadModelConfig(
                        model = vadPath,
                        threshold = 0.5f,
                        minSilenceDuration = 0.5f,
                        minSpeechDuration = 0.25f,
                        windowSize = 512,
                        maxSpeechDuration = 12f,
                    ),
                    sampleRate = AudioDecoder.TARGET_RATE,
                    numThreads = 2,
                )
                val asrConfig = OfflineRecognizerConfig(
                    modelConfig = OfflineModelConfig(
                        nemo = OfflineNemoEncDecCtcModelConfig(model = modelPath),
                        tokens = tokensPath,
                        numThreads = 2,
                    ),
                    decodingMethod = "greedy_search",
                )

                val vad = Vad(assetManager = null, config = vadConfig)
                val recognizer = OfflineRecognizer(assetManager = null, config = asrConfig)
                val out = mutableListOf<TranscribeSegment>()
                try {
                    val window = 512
                    var idx = 0
                    while (idx < samples.size) {
                        val end = minOf(idx + window, samples.size)
                        vad.acceptWaveform(samples.copyOfRange(idx, end))
                        idx = end
                    }
                    vad.flush()
                    while (!vad.empty()) {
                        val seg = vad.front()
                        vad.pop()
                        val startSec = seg.start / AudioDecoder.TARGET_RATE.toFloat()
                        val endSec = startSec + seg.samples.size / AudioDecoder.TARGET_RATE.toFloat()
                        val stream = recognizer.createStream()
                        try {
                            stream.acceptWaveform(seg.samples, AudioDecoder.TARGET_RATE)
                            recognizer.decode(stream)
                            val r = recognizer.getResult(stream)
                            val text = r.text.trim()
                            if (text.isNotEmpty()) {
                                val wordStarts = collapseWordStarts(r.tokens, r.timestamps)
                                out += TranscribeSegment(startSec, endSec, text, wordStarts)
                            }
                        } finally {
                            stream.release()
                        }
                    }
                    // Fallback when VAD finds no paused speech boundaries on a short clip.
                    if (out.isEmpty()) {
                        val stream = recognizer.createStream()
                        try {
                            stream.acceptWaveform(samples, AudioDecoder.TARGET_RATE)
                            recognizer.decode(stream)
                            val r = recognizer.getResult(stream)
                            val text = r.text.trim()
                            if (text.isNotEmpty()) {
                                out += TranscribeSegment(
                                    0f,
                                    samples.size / AudioDecoder.TARGET_RATE.toFloat(),
                                    text,
                                    collapseWordStarts(r.tokens, r.timestamps),
                                )
                            }
                        } finally {
                            stream.release()
                        }
                    }
                    out
                } finally {
                    recognizer.release()
                    vad.release()
                }
            }
            main.post { onDone(result) }
        }
    }

    private fun downloadVerified(rf: RemoteFile, onChunk: (Long) -> Unit) {
        val target = File(modelRoot, rf.relPath)
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".part")
        var url = URL(rf.url)
        var conn: HttpURLConnection
        var redirects = 0
        while (true) {
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308) && redirects < 6) {
                val loc = conn.getHeaderField("Location") ?: error("Redirect missing Location.")
                conn.disconnect()
                url = URL(url, loc)
                redirects++
                continue
            }
            if (code != 200) {
                conn.disconnect()
                error("Could not download ${rf.relPath} (HTTP $code).")
            }
            break
        }
        val md = MessageDigest.getInstance("SHA-256")
        try {
            conn.inputStream.use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        md.update(buf, 0, n)
                        output.write(buf, 0, n)
                        onChunk(n.toLong())
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        val actual = md.digest().joinToString("") { "%02x".format(it) }
        if (!actual.equals(rf.sha256, ignoreCase = true)) {
            tmp.delete()
            error("Checksum mismatch for ${rf.relPath}.")
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    companion object {
        /** Collapses SentencePiece '▁'-prefixed CTC tokens into per-word start timestamps. */
        internal fun collapseWordStarts(tokens: Array<String>, timestamps: FloatArray): List<Float> {
            if (tokens.isEmpty() || timestamps.isEmpty()) return emptyList()
            val out = mutableListOf<Float>()
            val limit = minOf(tokens.size, timestamps.size)
            for (i in 0 until limit) {
                val tok = tokens[i]
                if (tok.isEmpty() || tok == "<unk>" || tok == "<blk>") continue
                if (i == 0 || tok.startsWith("▁") || tok.startsWith(" ")) {
                    out += timestamps[i].coerceAtLeast(0f)
                }
            }
            return out
        }
    }
}
