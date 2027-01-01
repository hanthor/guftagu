package app.guftagu

import kotlinx.serialization.json.*

/** Wire protocol constants and pure-KMP codecs for QR pairing and iroh peer transfers. */
object PairProtocol {
    const val ALPN = "guftagu/nurturer/1"
    const val PROTOCOL_VERSION = 1
    const val MAX_AUDIO_BYTES = 50L * 1024 * 1024
    const val MAX_AUDIO_SECONDS = 30f * 60f
    const val MAX_FRAME_BYTES = 1_048_576
    private const val URI_PREFIX = "guftagu://pair/v1?"
    private val VALID_ROLES = setOf("nurturer", "learner")
    private val VALID_SCRIPTS = setOf("hi", "ur", "ro")

    data class PairUri(
        val ticket: String,
        val alias: String,
        val role: String,
        val script: String,
        val nonce: String,
    )

    fun formatPairUri(uri: PairUri): String = buildString {
        append(URI_PREFIX)
        append("t=").append(percentEncode(uri.ticket))
        append("&n=").append(percentEncode(uri.alias))
        append("&r=").append(percentEncode(uri.role))
        append("&s=").append(percentEncode(uri.script))
        append("&c=").append(percentEncode(uri.nonce))
    }

    fun parsePairUri(raw: String): PairUri? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith(URI_PREFIX)) return null
        val params = LinkedHashMap<String, String>()
        trimmed.removePrefix(URI_PREFIX).split('&').forEach { pair ->
            if ('=' !in pair) return@forEach
            val k = pair.substringBefore('=')
            val v = percentDecode(pair.substringAfter('=')) ?: return null
            params[k] = v
        }
        val ticket = params["t"].orEmpty()
        val alias = params["n"].orEmpty()
        val role = params["r"].orEmpty()
        val script = params["s"].orEmpty()
        val nonce = params["c"].orEmpty()
        if (ticket.isBlank() || role !in VALID_ROLES || script !in VALID_SCRIPTS || nonce.isBlank()) return null
        return PairUri(ticket, guideName(alias.ifBlank { role }), role, script, nonce)
    }

    /** Only already-paired peers in [allowlist] or first-time callers holding the active single-use [activeNonce] pass. */
    fun authorizeHandshake(
        remotePeerId: String,
        helloNonce: String,
        activeNonce: String?,
        allowlist: Set<String>,
    ): Boolean {
        if (remotePeerId.isBlank()) return false
        if (remotePeerId in allowlist) return true
        return !activeNonce.isNullOrEmpty() && helloNonce == activeNonce
    }

    fun packLengthPrefixed(payload: ByteArray): ByteArray {
        val n = payload.size
        val out = ByteArray(4 + n)
        out[0] = ((n ushr 24) and 0xFF).toByte()
        out[1] = ((n ushr 16) and 0xFF).toByte()
        out[2] = ((n ushr 8) and 0xFF).toByte()
        out[3] = (n and 0xFF).toByte()
        payload.copyInto(out, 4)
        return out
    }

    fun unpackLength(header4: ByteArray): Int {
        require(header4.size == 4) { "Expected 4-byte length header" }
        return ((header4[0].toInt() and 0xFF) shl 24) or
            ((header4[1].toInt() and 0xFF) shl 16) or
            ((header4[2].toInt() and 0xFF) shl 8) or
            (header4[3].toInt() and 0xFF)
    }

    sealed class ControlFrame {
        data class Hello(
            val version: Int = PROTOCOL_VERSION,
            val role: String,
            val alias: String,
            val script: String,
            val nonce: String = "",
            val phase: Int = 1,
            val spectrum: Int = 2,
        ) : ControlFrame()

        data class HelloAck(
            val version: Int = PROTOCOL_VERSION,
            val accepted: Boolean,
            val role: String,
            val alias: String,
            val script: String,
            val reason: String = "",
        ) : ControlFrame()

        data class StoryOffer(
            val id: String,
            val title: String,
            val speaker: String,
            val audioExt: String,
            val bytes: Long,
            val sha256: String,
            val seconds: Float,
            val script: String,
            val createdAt: Long,
        ) : ControlFrame()

        data class StoryAccept(
            val id: String,
            val accepted: Boolean,
            val reason: String = "",
        ) : ControlFrame()

        data class StoryAck(
            val id: String,
            val received: Boolean,
            val reason: String = "",
        ) : ControlFrame()

        data class ErrorFrame(val message: String) : ControlFrame()

        /** Phase 2 split-role Together session frames over the same ALPN. */
        data class SessionStart(
            val sessionId: String,
            val hostRole: String,
            val mode: String,
            val tale: String = "",
            val chosen: List<String> = emptyList(),
            val seed: Int = 0,
            val none: Boolean = false,
            val listenOnly: Boolean = false,
            /** What the learner is to name, when they are the one who starts; see [SayWords]. */
            val say: List<String> = emptyList(),
        ) : ControlFrame()

        data class StepAdvance(
            val sessionId: String,
            val stepIndex: Int,
            val known: Boolean,
        ) : ControlFrame()

        data class LearnerTap(
            val sessionId: String,
            val stepIndex: Int,
            val pictureId: String,
        ) : ControlFrame()

        /** The new words marked so far in a picture story, all of them each time, as [NewWords.write] has them. Either phone may mark one. */
        data class WordMarks(
            val sessionId: String,
            val marks: String,
        ) : ControlFrame()

        /** The small talk that opens the session: the id of a question of [SmallTalk], or of today's date, time and weather ([When.Opening]), for the first time or [again]. Blank once it's over. What was answered never leaves the learner's phone. */
        data class SmallAsk(
            val sessionId: String,
            val ask: String,
            val again: Boolean = false,
        ) : ControlFrame()

        /** The learner's answer to a session the helper started: the pictures they know from an earlier one, to be named in this one. */
        data class SayWords(
            val sessionId: String,
            val say: List<String>,
        ) : ControlFrame()

        /** How a try at a word sounded to the helper: [rung] is a [Rung.mark], and [number] counts the tries before it. */
        data class Tried(
            val sessionId: String,
            val stepIndex: Int,
            val number: Int,
            val rung: String,
        ) : ControlFrame()

        data class PanelRecording(
            val sessionId: String,
            val stepId: String,
            val panelPath: String,
            val title: String,
            val speaker: String,
            val audioExt: String,
            val bytes: Long,
            val sha256: String,
            val seconds: Float,
            val script: String,
            val saveToLibrary: Boolean,
            val storyId: String = "",
        ) : ControlFrame()

        data class SessionEnd(
            val sessionId: String,
            val reason: String = "done",
        ) : ControlFrame()

        /** Live bidirectional barrier / information-gap game sync frames over the same ALPN. */
        data class BarrierStart(
            val sessionId: String,
            val hostRole: String,
            val game: String,
            val seed: Int,
            val symmetric: Boolean = false,
            val round: Int = 0,
        ) : ControlFrame()

        data class BarrierPick(
            val sessionId: String,
            val round: Int,
            val slotIndex: Int,
            val choice: String,
            val fromRole: String,
        ) : ControlFrame()

        data class BarrierRound(
            val sessionId: String,
            val round: Int,
            val reveal: Boolean = false,
        ) : ControlFrame()

        /** Phase 2B Word-Sentence-Word clarification clip attached to a private story (separate stream after STORY_ACK). */
        data class ClarificationClip(
            val storyId: String,
            val clarificationId: String,
            val word: String,
            val startMs: Long = 0L,
            val endMs: Long = 0L,
            val audioExt: String = "m4a",
            val bytes: Long,
            val sha256: String,
            val seconds: Float = 0f,
        ) : ControlFrame()

        /** Phase 2C sketch stroke/pin bundle attached to a private story (separate stream after STORY_ACK). */
        data class SketchBundle(
            val storyId: String,
            val sketchJson: String,
        ) : ControlFrame()
    }

    fun encodeFrame(frame: ControlFrame): String = when (frame) {
        is ControlFrame.Hello -> buildJsonObject {
            put("type", "HELLO")
            put("version", frame.version)
            put("role", frame.role)
            put("alias", frame.alias)
            put("script", frame.script)
            put("nonce", frame.nonce)
            put("phase", frame.phase)
            put("spectrum", frame.spectrum)
        }
        is ControlFrame.HelloAck -> buildJsonObject {
            put("type", "HELLO_ACK")
            put("version", frame.version)
            put("accepted", frame.accepted)
            put("role", frame.role)
            put("alias", frame.alias)
            put("script", frame.script)
            put("reason", frame.reason)
        }
        is ControlFrame.StoryOffer -> buildJsonObject {
            put("type", "STORY_OFFER")
            put("id", frame.id)
            put("title", frame.title)
            put("speaker", frame.speaker)
            put("audioExt", frame.audioExt)
            put("bytes", frame.bytes)
            put("sha256", frame.sha256)
            put("seconds", frame.seconds)
            put("script", frame.script)
            put("createdAt", frame.createdAt)
        }
        is ControlFrame.StoryAccept -> buildJsonObject {
            put("type", "STORY_ACCEPT")
            put("id", frame.id)
            put("accepted", frame.accepted)
            put("reason", frame.reason)
        }
        is ControlFrame.StoryAck -> buildJsonObject {
            put("type", "STORY_ACK")
            put("id", frame.id)
            put("received", frame.received)
            put("reason", frame.reason)
        }
        is ControlFrame.ErrorFrame -> buildJsonObject {
            put("type", "ERROR")
            put("message", frame.message)
        }
        is ControlFrame.SessionStart -> buildJsonObject {
            put("type", "SESSION_START")
            put("sessionId", frame.sessionId)
            put("hostRole", frame.hostRole)
            put("mode", frame.mode)
            put("tale", frame.tale)
            put("chosen", JsonArray(frame.chosen.map { JsonPrimitive(it) }))
            put("seed", frame.seed)
            put("none", frame.none)
            put("listenOnly", frame.listenOnly)
            put("say", frame.say.joinToString(" "))
        }
        is ControlFrame.StepAdvance -> buildJsonObject {
            put("type", "STEP_ADVANCE")
            put("sessionId", frame.sessionId)
            put("stepIndex", frame.stepIndex)
            put("known", frame.known)
        }
        is ControlFrame.LearnerTap -> buildJsonObject {
            put("type", "LEARNER_TAP")
            put("sessionId", frame.sessionId)
            put("stepIndex", frame.stepIndex)
            put("pictureId", frame.pictureId)
        }
        is ControlFrame.WordMarks -> buildJsonObject {
            put("type", "WORD_MARKS")
            put("sessionId", frame.sessionId)
            put("marks", frame.marks)
        }
        is ControlFrame.SmallAsk -> buildJsonObject {
            put("type", "SMALL_ASK")
            put("sessionId", frame.sessionId)
            put("ask", frame.ask)
            put("again", frame.again)
        }
        is ControlFrame.SayWords -> buildJsonObject {
            put("type", "SAY_WORDS")
            put("sessionId", frame.sessionId)
            put("say", frame.say.joinToString(" "))
        }
        is ControlFrame.Tried -> buildJsonObject {
            put("type", "TRIED")
            put("sessionId", frame.sessionId)
            put("stepIndex", frame.stepIndex)
            put("number", frame.number)
            put("rung", frame.rung)
        }
        is ControlFrame.PanelRecording -> buildJsonObject {
            put("type", "PANEL_RECORDING")
            put("sessionId", frame.sessionId)
            put("stepId", frame.stepId)
            put("panelPath", frame.panelPath)
            put("title", frame.title)
            put("speaker", frame.speaker)
            put("audioExt", frame.audioExt)
            put("bytes", frame.bytes)
            put("sha256", frame.sha256)
            put("seconds", frame.seconds)
            put("script", frame.script)
            put("saveToLibrary", frame.saveToLibrary)
            put("storyId", frame.storyId)
        }
        is ControlFrame.SessionEnd -> buildJsonObject {
            put("type", "SESSION_END")
            put("sessionId", frame.sessionId)
            put("reason", frame.reason)
        }
        is ControlFrame.BarrierStart -> buildJsonObject {
            put("type", "BARRIER_START")
            put("sessionId", frame.sessionId)
            put("hostRole", frame.hostRole)
            put("game", frame.game)
            put("seed", frame.seed)
            put("symmetric", frame.symmetric)
            put("round", frame.round)
        }
        is ControlFrame.BarrierPick -> buildJsonObject {
            put("type", "BARRIER_PICK")
            put("sessionId", frame.sessionId)
            put("round", frame.round)
            put("slotIndex", frame.slotIndex)
            put("choice", frame.choice)
            put("fromRole", frame.fromRole)
        }
        is ControlFrame.BarrierRound -> buildJsonObject {
            put("type", "BARRIER_ROUND")
            put("sessionId", frame.sessionId)
            put("round", frame.round)
            put("reveal", frame.reveal)
        }
        is ControlFrame.ClarificationClip -> buildJsonObject {
            put("type", "CLARIFICATION_CLIP")
            put("storyId", frame.storyId)
            put("clarificationId", frame.clarificationId)
            put("word", frame.word)
            put("startMs", frame.startMs)
            put("endMs", frame.endMs)
            put("audioExt", frame.audioExt)
            put("bytes", frame.bytes)
            put("sha256", frame.sha256)
            put("seconds", frame.seconds)
        }
        is ControlFrame.SketchBundle -> buildJsonObject {
            put("type", "SKETCH_BUNDLE")
            put("storyId", frame.storyId)
            put("sketchJson", frame.sketchJson)
        }
    }.toString()

    fun decodeFrame(raw: String): ControlFrame? = runCatching {
        val o = Json.parseToJsonElement(raw).jsonObject
        val type = o["type"]?.jsonPrimitive?.content ?: return null
        when (type) {
            "HELLO" -> ControlFrame.Hello(
                version = o["version"]?.jsonPrimitive?.intOrNull ?: PROTOCOL_VERSION,
                role = o["role"]?.jsonPrimitive?.content.orEmpty(),
                alias = guideName(o["alias"]?.jsonPrimitive?.content.orEmpty()),
                script = o["script"]?.jsonPrimitive?.content ?: "hi",
                nonce = o["nonce"]?.jsonPrimitive?.content.orEmpty(),
                phase = o["phase"]?.jsonPrimitive?.intOrNull ?: 1,
                spectrum = o["spectrum"]?.jsonPrimitive?.intOrNull ?: 2,
            )
            "HELLO_ACK" -> ControlFrame.HelloAck(
                version = o["version"]?.jsonPrimitive?.intOrNull ?: PROTOCOL_VERSION,
                accepted = o["accepted"]?.jsonPrimitive?.booleanOrNull ?: false,
                role = o["role"]?.jsonPrimitive?.content.orEmpty(),
                alias = guideName(o["alias"]?.jsonPrimitive?.content.orEmpty()),
                script = o["script"]?.jsonPrimitive?.content ?: "hi",
                reason = o["reason"]?.jsonPrimitive?.content.orEmpty(),
            )
            "STORY_OFFER" -> ControlFrame.StoryOffer(
                id = o["id"]?.jsonPrimitive?.content.orEmpty(),
                title = o["title"]?.jsonPrimitive?.content.orEmpty(),
                speaker = guideName(o["speaker"]?.jsonPrimitive?.content.orEmpty()),
                audioExt = o["audioExt"]?.jsonPrimitive?.content ?: "m4a",
                bytes = o["bytes"]?.jsonPrimitive?.longOrNull ?: 0L,
                sha256 = o["sha256"]?.jsonPrimitive?.content.orEmpty(),
                seconds = o["seconds"]?.jsonPrimitive?.floatOrNull ?: 0f,
                script = o["script"]?.jsonPrimitive?.content ?: "hi",
                createdAt = o["createdAt"]?.jsonPrimitive?.longOrNull ?: 0L,
            )
            "STORY_ACCEPT" -> ControlFrame.StoryAccept(
                id = o["id"]?.jsonPrimitive?.content.orEmpty(),
                accepted = o["accepted"]?.jsonPrimitive?.booleanOrNull ?: false,
                reason = o["reason"]?.jsonPrimitive?.content.orEmpty(),
            )
            "STORY_ACK" -> ControlFrame.StoryAck(
                id = o["id"]?.jsonPrimitive?.content.orEmpty(),
                received = o["received"]?.jsonPrimitive?.booleanOrNull ?: false,
                reason = o["reason"]?.jsonPrimitive?.content.orEmpty(),
            )
            "ERROR" -> ControlFrame.ErrorFrame(o["message"]?.jsonPrimitive?.content.orEmpty())
            "SESSION_START" -> ControlFrame.SessionStart(
                sessionId = o["sessionId"]?.jsonPrimitive?.content.orEmpty(),
                hostRole = o["hostRole"]?.jsonPrimitive?.content ?: "nurturer",
                mode = o["mode"]?.jsonPrimitive?.content ?: "point",
                tale = o["tale"]?.jsonPrimitive?.content.orEmpty(),
                chosen = o["chosen"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty(),
                seed = o["seed"]?.jsonPrimitive?.intOrNull ?: 0,
                none = o["none"]?.jsonPrimitive?.booleanOrNull ?: false,
                listenOnly = o["listenOnly"]?.jsonPrimitive?.booleanOrNull ?: false,
                say = o["say"]?.jsonPrimitive?.contentOrNull.orEmpty().split(' ').filter { it.isNotEmpty() },
            )
            "STEP_ADVANCE" -> ControlFrame.StepAdvance(
                sessionId = o["sessionId"]?.jsonPrimitive?.content.orEmpty(),
                stepIndex = o["stepIndex"]?.jsonPrimitive?.intOrNull ?: -1,
                known = o["known"]?.jsonPrimitive?.booleanOrNull ?: false,
            )
            "LEARNER_TAP" -> ControlFrame.LearnerTap(
                sessionId = o["sessionId"]?.jsonPrimitive?.content.orEmpty(),
                stepIndex = o["stepIndex"]?.jsonPrimitive?.intOrNull ?: -1,
                pictureId = o["pictureId"]?.jsonPrimitive?.content.orEmpty(),
            )
            "WORD_MARKS" -> ControlFrame.WordMarks(
                sessionId = o["sessionId"]?.jsonPrimitive?.content.orEmpty(),
                marks = o["marks"]?.jsonPrimitive?.content.orEmpty(),
            )
            "SMALL_ASK" -> ControlFrame.SmallAsk(
                sessionId = o["sessionId"]?.jsonPrimitive?.content.orEmpty(),
                ask = o["ask"]?.jsonPrimitive?.content.orEmpty(),
                again = o["again"]?.jsonPrimitive?.booleanOrNull ?: false,
            )
            "SAY_WORDS" -> ControlFrame.SayWords(
                sessionId = o["sessionId"]?.jsonPrimitive?.content.orEmpty(),
                say = o["say"]?.jsonPrimitive?.content.orEmpty().split(' ').filter { it.isNotEmpty() },
            )
            "TRIED" -> ControlFrame.Tried(
                sessionId = o["sessionId"]?.jsonPrimitive?.content.orEmpty(),
                stepIndex = o["stepIndex"]?.jsonPrimitive?.intOrNull ?: -1,
                number = o["number"]?.jsonPrimitive?.intOrNull ?: -1,
                rung = o["rung"]?.jsonPrimitive?.content.orEmpty(),
            )
            "PANEL_RECORDING" -> ControlFrame.PanelRecording(
                sessionId = o["sessionId"]?.jsonPrimitive?.content.orEmpty(),
                stepId = o["stepId"]?.jsonPrimitive?.content.orEmpty(),
                panelPath = o["panelPath"]?.jsonPrimitive?.content.orEmpty(),
                title = o["title"]?.jsonPrimitive?.content.orEmpty(),
                speaker = guideName(o["speaker"]?.jsonPrimitive?.content.orEmpty()),
                audioExt = o["audioExt"]?.jsonPrimitive?.content ?: "m4a",
                bytes = o["bytes"]?.jsonPrimitive?.longOrNull ?: 0L,
                sha256 = o["sha256"]?.jsonPrimitive?.content.orEmpty(),
                seconds = o["seconds"]?.jsonPrimitive?.floatOrNull ?: 0f,
                script = o["script"]?.jsonPrimitive?.content ?: "hi",
                saveToLibrary = o["saveToLibrary"]?.jsonPrimitive?.booleanOrNull ?: false,
                storyId = o["storyId"]?.jsonPrimitive?.content.orEmpty(),
            )
            "SESSION_END" -> ControlFrame.SessionEnd(
                sessionId = o["sessionId"]?.jsonPrimitive?.content.orEmpty(),
                reason = o["reason"]?.jsonPrimitive?.content ?: "done",
            )
            "BARRIER_START" -> ControlFrame.BarrierStart(
                sessionId = o["sessionId"]?.jsonPrimitive?.content.orEmpty(),
                hostRole = o["hostRole"]?.jsonPrimitive?.content ?: "learner",
                game = o["game"]?.jsonPrimitive?.content ?: "grid16",
                seed = o["seed"]?.jsonPrimitive?.intOrNull ?: 0,
                symmetric = o["symmetric"]?.jsonPrimitive?.booleanOrNull ?: false,
                round = o["round"]?.jsonPrimitive?.intOrNull ?: 0,
            )
            "BARRIER_PICK" -> ControlFrame.BarrierPick(
                sessionId = o["sessionId"]?.jsonPrimitive?.content.orEmpty(),
                round = o["round"]?.jsonPrimitive?.intOrNull ?: 0,
                slotIndex = o["slotIndex"]?.jsonPrimitive?.intOrNull ?: -1,
                choice = o["choice"]?.jsonPrimitive?.content.orEmpty(),
                fromRole = o["fromRole"]?.jsonPrimitive?.content.orEmpty(),
            )
            "BARRIER_ROUND" -> ControlFrame.BarrierRound(
                sessionId = o["sessionId"]?.jsonPrimitive?.content.orEmpty(),
                round = o["round"]?.jsonPrimitive?.intOrNull ?: 0,
                reveal = o["reveal"]?.jsonPrimitive?.booleanOrNull ?: false,
            )
            "CLARIFICATION_CLIP" -> ControlFrame.ClarificationClip(
                storyId = o["storyId"]?.jsonPrimitive?.content.orEmpty(),
                clarificationId = o["clarificationId"]?.jsonPrimitive?.content.orEmpty(),
                word = o["word"]?.jsonPrimitive?.content.orEmpty(),
                startMs = o["startMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                endMs = o["endMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                audioExt = o["audioExt"]?.jsonPrimitive?.content ?: "m4a",
                bytes = o["bytes"]?.jsonPrimitive?.longOrNull ?: 0L,
                sha256 = o["sha256"]?.jsonPrimitive?.content.orEmpty(),
                seconds = o["seconds"]?.jsonPrimitive?.floatOrNull ?: 0f,
            )
            "SKETCH_BUNDLE" -> ControlFrame.SketchBundle(
                storyId = o["storyId"]?.jsonPrimitive?.content.orEmpty(),
                sketchJson = o["sketchJson"]?.jsonPrimitive?.content.orEmpty(),
            )
            else -> null
        }
    }.getOrNull()

    private fun percentEncode(value: String): String = buildString {
        for (b in value.encodeToByteArray()) {
            val c = b.toInt() and 0xFF
            val ch = c.toChar()
            if (ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch in "-_.~") append(ch)
            else {
                append('%')
                append("0123456789ABCDEF"[c ushr 4])
                append("0123456789ABCDEF"[c and 0x0F])
            }
        }
    }

    private fun percentDecode(value: String): String? {
        val bytes = ArrayList<Byte>(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '%') {
                if (i + 2 >= value.length) return null
                val hi = value[i + 1].digitToIntOrNull(16) ?: return null
                val lo = value[i + 2].digitToIntOrNull(16) ?: return null
                bytes.add(((hi shl 4) or lo).toByte())
                i += 3
            } else if (c == '+') {
                bytes.add(' '.code.toByte())
                i++
            } else {
                for (b in c.toString().encodeToByteArray()) bytes.add(b)
                i++
            }
        }
        return bytes.toByteArray().decodeToString()
    }
}
