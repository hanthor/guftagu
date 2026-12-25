package app.guftagu

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import java.io.File
import java.nio.ByteOrder
import kotlin.math.roundToInt

/** On-device audio duration probe and decoder to 16 kHz mono float samples for sherpa-onnx. */
object AudioDecoder {
    const val TARGET_RATE = 16_000

    fun probeDurationSeconds(path: String): Float {
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(path)
                val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                if (ms > 0L) return ms / 1000f
            } finally {
                runCatching { retriever.release() }
            }
        }
        return runCatching {
            val ex = MediaExtractor()
            try {
                ex.setDataSource(path)
                for (i in 0 until ex.trackCount) {
                    val fmt = ex.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/") && fmt.containsKey(MediaFormat.KEY_DURATION)) {
                        return@runCatching fmt.getLong(MediaFormat.KEY_DURATION) / 1_000_000f
                    }
                }
                0f
            } finally {
                runCatching { ex.release() }
            }
        }.getOrDefault(0f)
    }

    /** Fast path for 16 kHz mono 16-bit PCM WAV written by [StoryRecorder]. */
    fun readWav16kMono(file: File): FloatArray {
        val bytes = file.readBytes()
        if (bytes.size <= 44) return FloatArray(0)
        // Find "data" chunk cleanly in case extra chunks appear before it.
        var pos = 12
        var dataStart = 44
        var dataLen = bytes.size - 44
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.US_ASCII)
            val len = ((bytes[pos + 4].toInt() and 0xFF)) or
                ((bytes[pos + 5].toInt() and 0xFF) shl 8) or
                ((bytes[pos + 6].toInt() and 0xFF) shl 16) or
                ((bytes[pos + 7].toInt() and 0xFF) shl 24)
            if (id == "data") {
                dataStart = pos + 8
                dataLen = minOf(len, bytes.size - dataStart).coerceAtLeast(0)
                break
            }
            pos += 8 + len
        }
        val samples = dataLen / 2
        val out = FloatArray(samples)
        var i = 0
        while (i < samples) {
            val lo = bytes[dataStart + i * 2].toInt() and 0xFF
            val hi = bytes[dataStart + i * 2 + 1].toInt()
            val s = ((hi shl 8) or lo).toShort()
            out[i] = s / 32768f
            i++
        }
        return out
    }

    /** Decodes any Android-supported audio container to 16 kHz mono PCM floats using MediaExtractor + MediaCodec. */
    fun decodeTo16kMono(path: String, maxSeconds: Float = PairProtocol.MAX_AUDIO_SECONDS): FloatArray {
        val file = File(path)
        if (file.extension.equals("wav", ignoreCase = true)) {
            val wav = readWav16kMono(file)
            if (wav.isNotEmpty()) return wav
        }
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(path)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = fmt
                    break
                }
            }
            require(trackIndex >= 0 && format != null) { "No audio track found." }
            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val maxInputSamples = (maxSeconds * sampleRate).toLong()
            val chunks = ArrayList<FloatArray>()
            var totalMono = 0L
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val read = extractor.readSampleData(inBuf, 0)
                        if (read < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val newFmt = codec.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                    }
                    outIdx >= 0 -> {
                        if (info.size > 0) {
                            val outBuf = codec.getOutputBuffer(outIdx)!!
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val shorts = ShortArray(shortBuf.remaining())
                            shortBuf.get(shorts)
                            val frames = shorts.size / channels
                            val mono = FloatArray(frames)
                            for (f in 0 until frames) {
                                var sum = 0f
                                for (ch in 0 until channels) sum += shorts[f * channels + ch] / 32768f
                                mono[f] = sum / channels
                            }
                            chunks += mono
                            totalMono += frames
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0 || totalMono >= maxInputSamples) {
                            outputDone = true
                        }
                    }
                }
            }

            if (totalMono == 0L) return FloatArray(0)
            val combined = FloatArray(totalMono.toInt())
            var off = 0
            for (c in chunks) {
                c.copyInto(combined, off)
                off += c.size
            }
            return resampleLinear(combined, sampleRate, TARGET_RATE)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    internal fun resampleLinear(input: FloatArray, fromRate: Int, toRate: Int): FloatArray {
        if (input.isEmpty() || fromRate <= 0 || fromRate == toRate) return input
        val ratio = fromRate.toDouble() / toRate.toDouble()
        val outLen = (input.size / ratio).roundToInt().coerceAtLeast(1)
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val idx = srcPos.toInt().coerceIn(0, input.lastIndex)
            val next = (idx + 1).coerceAtMost(input.lastIndex)
            val frac = (srcPos - idx).toFloat()
            out[i] = input[idx] * (1f - frac) + input[next] * frac
        }
        return out
    }
}
