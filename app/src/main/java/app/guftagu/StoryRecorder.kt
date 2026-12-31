package app.guftagu

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.UUID
import kotlin.concurrent.thread

/** Records 16 kHz mono 16-bit PCM WAV then encodes locally to compact AAC .m4a (96 kbps). */
class StoryRecorder(context: Context) : StoryAudioRecorder {
    private val stagingDir = File(context.noBackupFilesDir, "nurturer/staging")
    private val main = Handler(Looper.getMainLooper())
    override val available: Boolean = true
    override var recording by mutableStateOf(false); private set
    override var elapsedSeconds by mutableFloatStateOf(0f); private set

    override val canHold: Boolean = true
    override var held by mutableStateOf(false); private set

    @Volatile private var active = false
    @Volatile private var holding = false
    private var worker: Thread? = null
    private var wavFile: File? = null

    override fun hold(on: Boolean) {
        if (!recording) return
        holding = on
        held = on
    }

    @SuppressLint("MissingPermission")
    override fun start(onError: (String) -> Unit): Boolean {
        if (active) return false
        stagingDir.mkdirs()
        val sampleRate = AudioDecoder.TARGET_RATE
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) {
            onError("Could not start microphone.")
            return false
        }
        val bufSize = maxOf(minBuf, sampleRate * 2)
        val rec = runCatching {
            AudioRecord(MediaRecorder.AudioSource.MIC, sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize)
        }.getOrElse {
            onError("Could not open microphone.")
            return false
        }
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            rec.release()
            onError("Microphone isn't ready.")
            return false
        }
        val targetWav = File(stagingDir, "rec_${UUID.randomUUID().toString().take(8)}.wav")
        wavFile = targetWav
        active = true
        recording = true
        holding = false
        held = false
        elapsedSeconds = 0f

        worker = thread(name = "guftagu-story-rec") {
            val readBuf = ByteArray(4096)
            var pcmBytes = 0L
            try {
                FileOutputStream(targetWav).use { out ->
                    out.write(wavHeader(0L, sampleRate))
                    rec.startRecording()
                    while (active) {
                        val n = rec.read(readBuf, 0, readBuf.size)
                        // While it's held the microphone stays open, and what it hears is thrown away.
                        if (n > 0 && !holding) {
                            out.write(readBuf, 0, n)
                            pcmBytes += n
                            val sec = pcmBytes / (sampleRate * 2f)
                            main.post { elapsedSeconds = sec }
                            if (sec >= PairProtocol.MAX_AUDIO_SECONDS) active = false
                        }
                    }
                    runCatching { rec.stop() }
                }
                RandomAccessFile(targetWav, "rw").use { raf ->
                    raf.seek(0)
                    raf.write(wavHeader(pcmBytes, sampleRate))
                }
            } catch (_: Exception) {
                active = false
            } finally {
                runCatching { rec.release() }
            }
        }
        return true
    }

    override fun stop(onDone: (Result<AudioImport>) -> Unit) {
        val wav = wavFile ?: return onDone(Result.failure(IllegalStateException("Nothing recording.")))
        active = false
        val t = worker
        worker = null
        recording = false
        held = false
        thread(name = "guftagu-story-encode") {
            t?.join(3000)
            if (!wav.isFile || wav.length() <= 44) {
                wav.delete()
                main.post { onDone(Result.failure(IllegalStateException("No audio was recorded."))) }
                return@thread
            }
            val seconds = ((wav.length() - 44L) / (AudioDecoder.TARGET_RATE * 2f)).coerceAtLeast(1f)
            val m4a = File(stagingDir, wav.nameWithoutExtension + ".m4a")
            val finalFile = if (encodeWavToM4a(wav, m4a)) {
                wav.delete()
                m4a
            } else {
                m4a.delete()
                wav
            }
            val result = AudioImport(finalFile.absolutePath, finalFile.extension, finalFile.name, finalFile.length(), seconds)
            main.post { onDone(Result.success(result)) }
        }
    }

    override fun cancel() {
        active = false
        recording = false
        held = false
        val old = wavFile
        wavFile = null
        worker = null
        thread { old?.delete() }
    }

    private fun encodeWavToM4a(wav: File, outM4a: File): Boolean = runCatching {
        val pcm = wav.readBytes().copyOfRange(44, wav.length().toInt())
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, AudioDecoder.TARGET_RATE, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val muxer = MediaMuxer(outM4a.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIndex = -1
        var started = false
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var offset = 0
            var inputDone = false
            var outputDone = false
            var totalSamples = 0L

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        inBuf.clear()
                        val chunk = minOf(inBuf.remaining(), pcm.size - offset)
                        if (chunk <= 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, totalSamples * 1_000_000L / AudioDecoder.TARGET_RATE, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            inBuf.put(pcm, offset, chunk)
                            val pts = totalSamples * 1_000_000L / AudioDecoder.TARGET_RATE
                            codec.queueInputBuffer(inIdx, 0, chunk, pts, 0)
                            offset += chunk
                            totalSamples += chunk / 2
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        trackIndex = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        started = true
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)!!
                        if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            info.size = 0
                        }
                        if (info.size > 0 && started) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            muxer.writeSampleData(trackIndex, outBuf, info)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                    }
                }
            }
            outM4a.isFile && outM4a.length() > 0L
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            if (started) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }.getOrDefault(false)

    private fun wavHeader(pcmLen: Long, sampleRate: Int): ByteArray {
        val total = pcmLen + 36
        val byteRate = sampleRate * 2L
        val out = ByteArrayOutputStream(44)
        fun writeAscii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF); out.write((v ushr 8) and 0xFF)
            out.write((v ushr 16) and 0xFF); out.write((v ushr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) { out.write(v and 0xFF); out.write((v ushr 8) and 0xFF) }
        writeAscii("RIFF"); writeIntLE(total.toInt()); writeAscii("WAVE")
        writeAscii("fmt "); writeIntLE(16); writeShortLE(1); writeShortLE(1)
        writeIntLE(sampleRate); writeIntLE(byteRate.toInt()); writeShortLE(2); writeShortLE(16)
        writeAscii("data"); writeIntLE(pcmLen.toInt())
        return out.toByteArray()
    }
}
