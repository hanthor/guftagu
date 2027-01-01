package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.*
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** One thing to ask of the voting service: a POST of [body] to [path], or a GET without one. */
data class Errand(val path: String, val body: String?)

/**
 * The learner's part in the votes on recordings. Nothing is noted down or sent until they say [yes]. It does no networking:
 * the app takes the [next] errand, runs it and reports back with [answered], all on one thread.
 * This is kept apart from [Store], so that the phone's random number is in no backup and in nothing the learner shares.
 */
class Votes(initial: String?, private val persist: (String) -> Unit) {
    var on by mutableStateOf(false); private set
    /** Whether the service may hold something from this phone. */
    var sent by mutableStateOf(false); private set
    /** Numbers whose votes are still to be deleted. */
    private var erase by mutableStateOf<Set<String>>(emptySet())
    val erasing get() = erase.isNotEmpty()
    var crowd by mutableStateOf(Crowd()); private set
    private var phone = ""
    private val waiting = LinkedHashMap<String, JsonObject>()
    val left get() = waiting.size
    private val notes = mutableListOf<JsonObject>()
    var notesLeft by mutableStateOf(0); private set
    private var sendingNote: JsonObject? = null
    private var batch = emptyMap<String, JsonObject>()
    /** What they say of the activities. Like feedback it is sent whether or not votes on recordings are on, because each is a tap of its own. */
    var ratings = Ratings { rated() }; private set
    private var sendingRatings: JsonArray? = null
    private var summary = ""
    /** When the summary last came, and until when to leave the service alone, in milliseconds. */
    private var got = -DAY; private var rest = 0L

    init { if (initial != null) runCatching { load(initial) } }

    @OptIn(ExperimentalUuidApi::class) fun yes() {
        if (phone.isEmpty()) phone = Uuid.random().toHexString()
        on = true; rest = 0; crowd = Crowd(true); got = -DAY; save()
    }
    @OptIn(ExperimentalUuidApi::class) private fun rated() { if (phone.isEmpty()) phone = Uuid.random().toHexString(); rest = 0; save() }
    /** Stops. What was sent stays there until [forget]. */
    fun no() { on = false; waiting.clear(); summary = ""; crowd = Crowd(); save() }
    /** Stops, and has everything from this phone deleted, now or as soon as the service can be reached. The number is never used again. */
    fun forget() { if (sent) erase = erase + phone; phone = ""; sent = false; rest = 0; notes.clear(); notesLeft = 0; sendingNote = null; ratings.clear(); sendingRatings = null; no() }

    /** Queues a voluntary content feedback note without enabling automatic recording votes. */
    @OptIn(ExperimentalUuidApi::class) fun addFeedback(note: FeedbackNote): Boolean {
        val clean = FeedbackNote.sanitize(note.kind, note.target, note.tags, note.note, note.phase, note.spectrum, note.app, note.surface) ?: return false
        if (phone.isEmpty()) phone = Uuid.random().toHexString()
        notes += clean.toJsonObject()
        while (notes.size > 50) notes.removeAt(0)
        notesLeft = notes.size; rest = 0; save()
        return true
    }

    /** Notes what [store] now says of a recording. A later answer replaces an earlier one, and one taken back is taken back there too. */
    fun add(store: Store, id: String) {
        if (!on || isPrivateClipId(id)) return
        val h = store.heard[id]
        waiting.remove(id)
        waiting[id] = buildJsonObject {
            put("id", id)
            if (h != null) {
                h.felt?.let { put("felt", it.name.lowercase()) }; h.sounded?.let { put("sounded", it.name.lowercase()) }; h.fault?.let { put("fault", it.name.lowercase()) }
                put("right", h.right.coerceIn(0, 9)); put("asked", h.asked.coerceIn(0, 9)); put("done", "clip:$id" in store.finished); put("plays", h.plays.coerceIn(0, 9)); put("level", store.settings.level.coerceIn(0, 4)); h.again?.let { put("again", it.coerceIn(0, 30)) }
            }
        }
        while (waiting.size > 500) waiting.remove(waiting.keys.first())
        save()
    }

    /** What to do now, if anything. Deleting comes first, then voluntary feedback, then votes and totals. */
    fun next(now: Long): Errand? {
        if (now < rest) return null
        erase.firstOrNull()?.let { return Errand("delete", buildJsonObject { put("phone", it) }.toString()) }
        if (notes.isNotEmpty()) {
            if (!sent) { sent = true; save() }
            sendingNote = notes.first()
            return Errand("feedback", buildJsonObject { put("phone", phone); put("feedback", sendingNote!!) }.toString())
        }
        ratings.batch()?.let { b ->
            if (!sent) { sent = true; save() }
            sendingRatings = b
            return Errand("activities", buildJsonObject { put("phone", phone); put("activities", b) }.toString())
        }
        if (!on) return null
        if (waiting.isNotEmpty()) {
            batch = waiting.entries.take(50).associate { it.key to it.value }
            // Noted before it leaves: it may arrive even if no answer comes back.
            if (!sent) { sent = true; save() }
            return Errand("votes", buildJsonObject { put("phone", phone); put("votes", JsonArray(batch.values.toList())) }.toString())
        }
        return if (now - got >= DAY || got > now) Errand("summary", null) else null
    }

    /** What came of [e]: an HTTP status, or 0 if the service couldn't be reached. */
    fun answered(e: Errand, code: Int, body: String, now: Long) {
        val ok = code == 200
        when (e.path) {
            "delete" -> if (ok) erase = erase.filter { it !in e.body!! }.toSet()
            "feedback" -> if (ok || code in listOf(400, 413, 422)) {
                if (notes.firstOrNull() === sendingNote) notes.removeAt(0)
                sendingNote = null; notesLeft = notes.size
            }
            "activities" -> { if (ok || code in listOf(400, 413, 422)) sendingRatings?.let(ratings::sent); sendingRatings = null }
            // A refusal of what was sent won't change by sending it again.
            "votes" -> if (ok || code in listOf(400, 413, 422)) batch.forEach { (id, v) -> if (waiting[id] === v) waiting.remove(id) }
            "summary" -> if (ok && on) runCatching { read(body) }.onSuccess { crowd = it; summary = body; got = now }.onFailure { rest = now + HOUR }
        }
        if (!ok) rest = now + HOUR
        save()
    }

    private fun read(text: String): Crowd {
        require(text.length <= 1_000_000)
        val o = Json.parseToJsonElement(text).jsonObject
        require(o.getValue("format").jsonPrimitive.int == 1)
        val hidden = o.getValue("hidden").jsonArray.map { it.jsonPrimitive.content }.toSet()
        val said = o.getValue("said").jsonObject.mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive.int.coerceAtLeast(0) }.let { Said(it[0], it[1], it[2]) } }
        val hard = o["hard"]?.jsonObject.orEmpty().mapValues { (_, v) -> (v.jsonArray[0].jsonPrimitive.int / 100f).coerceIn(-2f, 2f) }
        // A list this long means something has gone wrong there, and not that so many recordings are bad.
        return Crowd(true, said, if (hidden.size > 100) emptySet() else hidden, hard)
    }

    private fun save() = persist(buildJsonObject {
        put("on", on); put("phone", phone); put("sent", sent); put("erase", JsonArray(erase.map(::JsonPrimitive))); put("waiting", JsonArray(waiting.values.toList())); put("notes", JsonArray(notes.toList())); put("got", got); put("summary", summary); put("ratings", ratings.save())
    }.toString())

    private fun load(json: String) {
        val o = Json.parseToJsonElement(json).jsonObject
        fun text(k: String) = o.getValue(k).jsonPrimitive.content
        phone = text("phone"); sent = o.getValue("sent").jsonPrimitive.boolean; erase = o.getValue("erase").jsonArray.map { it.jsonPrimitive.content }.toSet()
        on = o.getValue("on").jsonPrimitive.boolean && phone.isNotEmpty()
        o.getValue("waiting").jsonArray.forEach { waiting[it.jsonObject.getValue("id").jsonPrimitive.content] = it.jsonObject }
        o["notes"]?.jsonArray?.forEach { notes += it.jsonObject }
        notesLeft = notes.size
        o["ratings"]?.let { ratings = Ratings(it.toString()) { rated() } }
        if (on) { crowd = Crowd(true); summary = text("summary"); runCatching { read(summary) }.onSuccess { crowd = it; got = o.getValue("got").jsonPrimitive.long } }
    }

    private companion object { const val HOUR = 3_600_000L; const val DAY = 24 * HOUR }
}
