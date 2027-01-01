package app.guftagu

import kotlinx.serialization.json.*

/** All nurturer-sent and learner-imported personal audio IDs share this prefix so crowd telemetry never sees them. */
const val PRIVATE_PREFIX = "private_"

fun isPrivateClipId(id: String): Boolean = id.startsWith(PRIVATE_PREFIX)

enum class StorySource(val wire: String) {
    NURTURER("nurturer"),
    IMPORT("import");

    companion object {
        fun fromWire(value: String): StorySource = if (value == "import") IMPORT else NURTURER
    }
}

data class PeerInfo(
    val id: String,
    val alias: String,
    val role: String,
    val script: String,
    val ticket: String = "",
    val lastSeen: Long = 0L,
) {
    companion object {
        fun encodeList(peers: List<PeerInfo>): String = JsonArray(peers.map { p ->
            buildJsonObject {
                put("id", p.id)
                put("alias", p.alias)
                put("role", p.role)
                put("script", p.script)
                put("ticket", p.ticket)
                put("lastSeen", p.lastSeen)
            }
        }).toString()

        fun decodeList(raw: String): List<PeerInfo> = runCatching {
            Json.parseToJsonElement(raw).jsonArray.map { el ->
                val o = el.jsonObject
                PeerInfo(
                    id = o["id"]?.jsonPrimitive?.content.orEmpty(),
                    alias = guideName(o["alias"]?.jsonPrimitive?.content.orEmpty()),
                    role = o["role"]?.jsonPrimitive?.content ?: "learner",
                    script = o["script"]?.jsonPrimitive?.content ?: "hi",
                    ticket = o["ticket"]?.jsonPrimitive?.content.orEmpty(),
                    lastSeen = o["lastSeen"]?.jsonPrimitive?.longOrNull ?: 0L,
                )
            }.filter { it.id.isNotEmpty() }
        }.getOrDefault(emptyList())
    }
}

data class NurturerProfile(
    val alias: String = "",
    val script: String = "hi",
    val audioFirst: Boolean = false,
) {
    companion object {
        fun encode(profile: NurturerProfile): String = buildJsonObject {
            put("alias", profile.alias)
            put("script", profile.script)
            put("audioFirst", profile.audioFirst)
        }.toString()

        fun decode(raw: String): NurturerProfile = runCatching {
            val o = Json.parseToJsonElement(raw).jsonObject
            NurturerProfile(
                alias = guideName(o["alias"]?.jsonPrimitive?.content.orEmpty()),
                script = o["script"]?.jsonPrimitive?.content ?: "hi",
                audioFirst = o["audioFirst"]?.jsonPrimitive?.booleanOrNull ?: false,
            )
        }.getOrDefault(NurturerProfile())
    }
}

data class LinkedWord(
    val surface: String,
    val ur: String,
    val hi: String,
    val ro: String,
    val headId: String?,
    val gloss: String,
    val rank: Int,
    val isNew: Boolean,
)

data class StoryDraftSegment(
    val start: Float,
    val end: Float,
    val ur: String,
    val hi: String,
    val ro: String,
    val beats: String = "",
)

/** A short local Word-Sentence-Word clarification clip attached to a private story. */
data class WordClarification(
    val id: String,
    val word: String,
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val audioFile: String,
    val audioExt: String = "m4a",
    val seconds: Float = 0f,
    val sha256: String = "",
) {
    /** When it was recorded, in milliseconds since 1970, which its id tells ("wsw_1767000000000_a1b2c3"), or 0. */
    val made: Long get() = id.split('_').getOrNull(1)?.toLongOrNull() ?: 0L
}

/** A private personal story (from a paired nurturer or imported by the learner). */
data class PrivateStory(
    val id: String,
    val title: String,
    val speaker: String,
    val source: StorySource,
    val audioFile: String,
    val audioExt: String = "m4a",
    val seconds: Float,
    val createdAt: Long = 0L,
    val script: String = "hi",
    val segments: List<StoryDraftSegment>,
    val linkedWords: List<LinkedWord> = emptyList(),
    val sent: Boolean = true,
    val sha256: String = "",
    val clarifications: List<WordClarification> = emptyList(),
    val sketch: SketchData? = null,
    /** Set when this is one new word from a picture story, not a story. */
    val newWord: NewWord? = null,
    /** Set when this is a picture story told in the past, which has its pictures. */
    val retold: Retold? = null,
    /** Set when this is a talk about another recording, which plays in it. */
    val discussion: Discussion? = null,
    /** The learner's own photos that were looked at while this was told, in order; see [Shared]. */
    val photos: List<Shown> = emptyList(),
    /** The id of a story that this tells once more, to somebody who speaks the language; see [ToFriend]. */
    val friend: String = "",
) {
    fun toClip(): Clip {
        val label = speaker.ifBlank { if (source == StorySource.NURTURER) "Guide" else "Personal" }
        val cleanTitle = title.ifBlank { label }
        return Clip(
            id = id,
            step = 1,
            title = cleanTitle,
            sub = if (source == StorySource.NURTURER) "From $label" else "Imported · $label",
            who = label,
            seconds = seconds.coerceAtLeast(1f),
            roles = emptyList(),
            segments = segments.map { Segment(it.start, it.end, -1, Line(it.ur, it.hi, it.ro, ""), it.beats) },
            questions = emptyList(),
            vocab = linkedWords.filter { it.isNew }.take(12).map { Line(it.ur, it.hi, it.ro, it.gloss) },
            file = audioFile,
            fromHindi = script == "hi",
            name = Line(cleanTitle, cleanTitle, cleanTitle, cleanTitle),
            private = true,
            source = source.wire,
        )
    }

    companion object {
        fun newId(nowMs: Long, randHex: String): String = "${PRIVATE_PREFIX}${nowMs}_${randHex.take(6)}"

        fun encode(s: PrivateStory): String = buildJsonObject {
            put("id", s.id)
            put("title", s.title)
            put("speaker", s.speaker)
            put("source", s.source.wire)
            put("audioFile", s.audioFile)
            put("audioExt", s.audioExt)
            put("seconds", s.seconds)
            put("createdAt", s.createdAt)
            put("script", s.script)
            put("sent", s.sent)
            put("sha256", s.sha256)
            put("segments", JsonArray(s.segments.map { seg ->
                buildJsonObject {
                    put("start", seg.start)
                    put("end", seg.end)
                    put("ur", seg.ur)
                    put("hi", seg.hi)
                    put("ro", seg.ro)
                    if (seg.beats.isNotEmpty()) put("beats", seg.beats)
                }
            }))
            put("linkedWords", JsonArray(s.linkedWords.map { w ->
                buildJsonObject {
                    put("surface", w.surface)
                    put("ur", w.ur)
                    put("hi", w.hi)
                    put("ro", w.ro)
                    w.headId?.let { put("headId", it) }
                    put("gloss", w.gloss)
                    put("rank", w.rank)
                    put("isNew", w.isNew)
                }
            }))
            if (s.clarifications.isNotEmpty()) {
                put("clarifications", JsonArray(s.clarifications.map { c ->
                    buildJsonObject {
                        put("id", c.id)
                        put("word", c.word)
                        put("startMs", c.startMs)
                        put("endMs", c.endMs)
                        put("audioFile", c.audioFile)
                        put("audioExt", c.audioExt)
                        put("seconds", c.seconds)
                        put("sha256", c.sha256)
                    }
                }))
            }
            s.newWord?.let { w ->
                put("newWord", buildJsonObject {
                    put("set", w.set)
                    put("number", w.number)
                    put("mark", NewWords.write(listOf(w.mark)))
                })
            }
            s.retold?.let { r ->
                put("retold", buildJsonObject {
                    put("set", r.set)
                    put("page", r.page)
                    put("way", r.way.name.lowercase())
                    put("turns", Retellings.write(r.turns))
                })
            }
            s.discussion?.let { put("discussion", it.json()) }
            if (s.friend.isNotEmpty()) put("friend", s.friend)
            if (s.photos.isNotEmpty()) put("photos", Shared.write(s.photos))
            s.sketch?.let { sk -> put("sketch", Json.parseToJsonElement(SketchData.encode(sk))) }
        }.toString()

        fun decode(raw: String): PrivateStory {
            val o = Json.parseToJsonElement(raw).jsonObject
            val id = o["id"]?.jsonPrimitive?.content ?: error("story missing id")
            val segs = o["segments"]?.jsonArray.orEmpty().map { el ->
                val so = el.jsonObject
                StoryDraftSegment(
                    start = so["start"]?.jsonPrimitive?.floatOrNull ?: 0f,
                    end = so["end"]?.jsonPrimitive?.floatOrNull ?: 0f,
                    ur = so["ur"]?.jsonPrimitive?.content.orEmpty(),
                    hi = so["hi"]?.jsonPrimitive?.content.orEmpty(),
                    ro = so["ro"]?.jsonPrimitive?.content.orEmpty(),
                    beats = so["beats"]?.jsonPrimitive?.content.orEmpty(),
                )
            }
            val words = o["linkedWords"]?.jsonArray.orEmpty().map { el ->
                val wo = el.jsonObject
                LinkedWord(
                    surface = wo["surface"]?.jsonPrimitive?.content.orEmpty(),
                    ur = wo["ur"]?.jsonPrimitive?.content.orEmpty(),
                    hi = wo["hi"]?.jsonPrimitive?.content.orEmpty(),
                    ro = wo["ro"]?.jsonPrimitive?.content.orEmpty(),
                    headId = wo["headId"]?.jsonPrimitive?.contentOrNull,
                    gloss = wo["gloss"]?.jsonPrimitive?.content.orEmpty(),
                    rank = wo["rank"]?.jsonPrimitive?.intOrNull ?: 0,
                    isNew = wo["isNew"]?.jsonPrimitive?.booleanOrNull ?: false,
                )
            }
            val clars = o["clarifications"]?.jsonArray.orEmpty().mapNotNull { el ->
                val co = el.jsonObject
                val cid = co["id"]?.jsonPrimitive?.content.orEmpty()
                val word = co["word"]?.jsonPrimitive?.content.orEmpty()
                val file = co["audioFile"]?.jsonPrimitive?.content.orEmpty()
                if (cid.isBlank() || word.isBlank() || file.isBlank()) null
                else WordClarification(
                    id = cid,
                    word = word,
                    startMs = co["startMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                    endMs = co["endMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                    audioFile = file,
                    audioExt = co["audioExt"]?.jsonPrimitive?.content ?: "m4a",
                    seconds = co["seconds"]?.jsonPrimitive?.floatOrNull ?: 0f,
                    sha256 = co["sha256"]?.jsonPrimitive?.content.orEmpty(),
                )
            }
            val sketch = o["sketch"]?.let { el -> SketchData.decode(el.toString()) }
            val newWord = o["newWord"]?.jsonObject?.let { wo ->
                val mark = NewWords.read(wo["mark"]?.jsonPrimitive?.content.orEmpty()).firstOrNull()
                val number = wo["number"]?.jsonPrimitive?.intOrNull
                if (mark == null || number == null) null else NewWord(wo["set"]?.jsonPrimitive?.content.orEmpty(), number, mark)
            }
            val retold = o["retold"]?.jsonObject?.let { ro ->
                val way = Way.entries.find { it.name.lowercase() == ro["way"]?.jsonPrimitive?.content }
                val page = ro["page"]?.jsonPrimitive?.content.orEmpty()
                if (way == null || page.isEmpty()) null else Retold(ro["set"]?.jsonPrimitive?.content.orEmpty(), page, way, Retellings.read(ro["turns"]?.jsonPrimitive?.content.orEmpty()))
            }
            val title = o["title"]?.jsonPrimitive?.content.orEmpty(); val speaker = o["speaker"]?.jsonPrimitive?.content.orEmpty()
            return PrivateStory(
                id = id,
                // One without a title was called after its speaker.
                title = if (title == speaker) guideName(title) else title,
                speaker = guideName(speaker),
                source = StorySource.fromWire(o["source"]?.jsonPrimitive?.content ?: "nurturer"),
                audioFile = o["audioFile"]?.jsonPrimitive?.content.orEmpty(),
                audioExt = o["audioExt"]?.jsonPrimitive?.content ?: "m4a",
                seconds = o["seconds"]?.jsonPrimitive?.floatOrNull ?: 0f,
                createdAt = o["createdAt"]?.jsonPrimitive?.longOrNull ?: 0L,
                script = o["script"]?.jsonPrimitive?.content ?: "hi",
                segments = segs,
                linkedWords = words,
                sent = o["sent"]?.jsonPrimitive?.booleanOrNull ?: true,
                sha256 = o["sha256"]?.jsonPrimitive?.content.orEmpty(),
                clarifications = clars,
                sketch = sketch,
                newWord = newWord,
                retold = retold,
                discussion = o["discussion"]?.jsonObject?.let(Discussion::of),
                photos = o["photos"]?.jsonArray?.let(Shared::read).orEmpty(),
                friend = o["friend"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            )
        }
    }
}

enum class PeerConnectionState { IDLE, LISTENING, CONNECTING, CONNECTED, ERROR }

enum class PeerPathKind { NONE, DIRECT_WIFI, ENCRYPTED_RELAY }

data class AudioImport(
    val stagedPath: String,
    val ext: String,
    val displayName: String,
    val bytes: Long,
    val seconds: Float,
)

data class TranscribeSegment(
    val start: Float,
    val end: Float,
    val text: String,
    val wordStarts: List<Float> = emptyList(),
)

data class AsrModelState(
    val downloaded: Boolean = false,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val sizeMb: Int = 190,
    val error: String? = null,
)

/** Local-only store for paired peers, nurturer profile, and private audio stories. */
interface PrivateLibrary {
    val clips: List<Clip>
    val stories: List<PrivateStory>
    val peers: List<PeerInfo>
    val profile: NurturerProfile
    fun saveProfile(profile: NurturerProfile)
    fun savePeer(peer: PeerInfo)
    fun removePeer(peerId: String)
    fun saveStory(story: PrivateStory): PrivateStory
    fun markSent(id: String)
    fun delete(id: String)
    fun story(id: String): PrivateStory?
    fun outbox(): List<PrivateStory>
    fun saveClarification(storyId: String, clarification: WordClarification): WordClarification = clarification
    fun deleteClarification(storyId: String, clarificationId: String) {}
    fun saveSketch(storyId: String, sketch: SketchData) {}
    fun clearEphemeral() {}
}

object NoPrivateLibrary : PrivateLibrary {
    override val clips: List<Clip> = emptyList()
    override val stories: List<PrivateStory> = emptyList()
    override val peers: List<PeerInfo> = emptyList()
    override val profile: NurturerProfile = NurturerProfile()
    override fun saveProfile(profile: NurturerProfile) {}
    override fun savePeer(peer: PeerInfo) {}
    override fun removePeer(peerId: String) {}
    override fun saveStory(story: PrivateStory): PrivateStory = story
    override fun markSent(id: String) {}
    override fun delete(id: String) {}
    override fun story(id: String): PrivateStory? = null
    override fun outbox(): List<PrivateStory> = emptyList()
}

/** Encrypted peer-to-peer transport (implemented on Android via iroh). */
interface PeerTransport {
    val available: Boolean
    val state: PeerConnectionState
    val pathKind: PeerPathKind
    val connectedPeer: PeerInfo?
    val localTicket: String?
    val activeNonce: String?
    val statusNote: String?
    fun startListening(role: String, alias: String, script: String, onStoryReceived: (PrivateStory) -> Unit)
    fun connectWithUri(uri: String, localRole: String, localAlias: String, localScript: String, onStoryReceived: (PrivateStory) -> Unit)
    fun reconnect(peer: PeerInfo, localRole: String, localAlias: String, localScript: String, onStoryReceived: (PrivateStory) -> Unit)
    fun sendStory(story: PrivateStory, onResult: (Boolean, String?) -> Unit)
    fun setLiveListener(onFrame: ((PairProtocol.ControlFrame) -> Unit)?, onPanelAudio: ((PanelClip) -> Unit)?) {}
    fun sendControl(frame: PairProtocol.ControlFrame, onResult: (Boolean, String?) -> Unit = { _, _ -> }) =
        onResult(false, "Pairing isn't available on this device.")
    fun sendPanelRecording(meta: PairProtocol.ControlFrame.PanelRecording, audioFilePath: String, onResult: (Boolean, String?) -> Unit) =
        onResult(false, "Pairing isn't available on this device.")
    fun stop()
}

object NoPeerTransport : PeerTransport {
    override val available: Boolean = false
    override val state: PeerConnectionState = PeerConnectionState.IDLE
    override val pathKind: PeerPathKind = PeerPathKind.NONE
    override val connectedPeer: PeerInfo? = null
    override val localTicket: String? = null
    override val activeNonce: String? = null
    override val statusNote: String? = null
    override fun startListening(role: String, alias: String, script: String, onStoryReceived: (PrivateStory) -> Unit) {}
    override fun connectWithUri(uri: String, localRole: String, localAlias: String, localScript: String, onStoryReceived: (PrivateStory) -> Unit) {}
    override fun reconnect(peer: PeerInfo, localRole: String, localAlias: String, localScript: String, onStoryReceived: (PrivateStory) -> Unit) {}
    override fun sendStory(story: PrivateStory, onResult: (Boolean, String?) -> Unit) = onResult(false, "Pairing isn't available on this device.")
    override fun stop() {}
}

/** On-device offline speech-to-text (implemented on Android via sherpa-onnx). */
interface StoryTranscriber {
    val available: Boolean
    fun state(lang: String): AsrModelState
    fun download(lang: String, onDone: (Boolean, String?) -> Unit)
    fun transcribe(audioPath: String, lang: String, onDone: (Result<List<TranscribeSegment>>) -> Unit)
}

object NoStoryTranscriber : StoryTranscriber {
    override val available: Boolean = false
    override fun state(lang: String): AsrModelState = AsrModelState()
    override fun download(lang: String, onDone: (Boolean, String?) -> Unit) = onDone(false, "Offline transcription isn't available on this device.")
    override fun transcribe(audioPath: String, lang: String, onDone: (Result<List<TranscribeSegment>>) -> Unit) =
        onDone(Result.failure(UnsupportedOperationException("Offline transcription isn't available on this device.")))
}

/** Records 16 kHz mono PCM and encodes to .m4a for compact local storage and peer transfer. */
interface StoryAudioRecorder {
    val available: Boolean
    val recording: Boolean
    /** How long the recording is so far, without the time it was [held]. */
    val elapsedSeconds: Float
    /** Whether a recording can be held for a while and then carried on. */
    val canHold: Boolean get() = false
    val held: Boolean get() = false
    fun hold(on: Boolean) {}
    fun start(onError: (String) -> Unit): Boolean
    fun stop(onDone: (Result<AudioImport>) -> Unit)
    fun cancel()
}

object NoStoryAudioRecorder : StoryAudioRecorder {
    override val available: Boolean = false
    override val recording: Boolean = false
    override val elapsedSeconds: Float = 0f
    override fun start(onError: (String) -> Unit): Boolean {
        onError("Recording isn't available on this device.")
        return false
    }
    override fun stop(onDone: (Result<AudioImport>) -> Unit) =
        onDone(Result.failure(UnsupportedOperationException("Recording isn't available on this device.")))
    override fun cancel() {}
}

/** Warm GPA Phase 3-4 life-story prompts shown in the nurturer's chosen script. */
object NurturerPrompts {
    val PROMPTS: List<Line> = listOf(
        Line(
            "اپنے بچپن کے گھر کے بارے میں بتائیے — وہ کیسا تھا؟",
            "अपने बचपन के घर के बारे में बताइए — वह कैसा था?",
            "apne bachpan ke ghar ke baare mein bataaiye — vo kaisa tha?",
            "Tell me about your childhood home — what was it like?",
        ),
        Line(
            "آپ کو کون سا کھانا سب سے زیادہ پسند ہے اور یہ کس نے بنانا سکھایا؟",
            "आपको कौन सा खाना सबसे ज़्यादा पसंद है और यह किसने बनाना सिखाया?",
            "aapko kaun sa khaana sabse zyaada pasand hai aur yeh kisne banaana sikhaaya?",
            "What is your favourite dish and who taught you to make it?",
        ),
        Line(
            "کسی ایسے سفر کی کہانی سنائیے جو آپ کو آج بھی یاد ہے۔",
            "किसी ऐसे सफ़र की कहानी सुनाइए जो आपको आज भी याद है।",
            "kisi aise safar ki kahaani sunaaiye jo aapko aaj bhi yaad hai.",
            "Tell a story about a journey you still remember.",
        ),
        Line(
            "کسی تہوار یا شادی کی ایک اچھی یاد سنائیے۔",
            "किसी त्योहार या शादी की एक अच्छी याद सुनाइए।",
            "kisi tyohaar ya shaadi ki ek achchhi yaad sunaaiye.",
            "Share a fond memory of a festival or wedding.",
        ),
        Line(
            "آپ کا ایک عام دن صبح سے شام تک کیسا گزرتا ہے؟",
            "आपका एक आम दिन सुबह से शाम तक कैसा गुज़रता है?",
            "aapka ek aam din subah se shaam tak kaisa guzarta hai?",
            "What is an ordinary day like for you from morning to evening?",
        ),
        Line(
            "کبھی کوئی مزے دار غلط فہمی یا دلچسپ واقعہ ہوا ہو تو سنائیے۔",
            "कभी कोई मज़ेदार ग़लतफ़हमी या दिलचस्प वाक़या हुआ हो तो सुनाइए।",
            "kabhi koi mazedaar ghalatfehmi ya dilchasp waaqya hua ho to sunaaiye.",
            "Tell about a funny misunderstanding or interesting moment.",
        ),
        Line(
            "کسی ایسے شخص کے بارے میں بتائیے جس نے آپ پر گہرا اثر ڈالا۔",
            "किसी ऐसे शख़्स के बारे में बताइए जिसने आप पर गहरा असर डाला।",
            "kisi aise shakhs ke baare mein bataaiye jisne aap par gehra asar daala.",
            "Tell me about someone who shaped who you are.",
        ),
        Line(
            "پچھلے دس سالوں میں آپ کے محلے یا شہر میں کیا بدلا ہے؟",
            "पिछले दस सालों में आपके मोहल्ले या शहर में क्या बदला है?",
            "pichhle das saalon mein aapke mohalle ya shehar mein kya badla hai?",
            "What has changed in your neighbourhood or city over the last ten years?",
        ),
    )
}
