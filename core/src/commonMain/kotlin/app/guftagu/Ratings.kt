package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.*

/** What somebody would do with an activity. [wire] is what the service knows it by (votes/src/index.js). */
enum class Verdict(val wire: String, val label: String) { KEEP("keep", "Keep it"), IMPROVE("improve", "Improve it"), DROP("drop", "Drop it") }

/** Why an activity should change or go. */
enum class Flaw(val wire: String, val label: String) {
    CONFUSING("confusing", "Hard to see what to do"), HARD("too_hard", "Too hard"), EASY("too_easy", "Too easy"), DULL("dull", "Not interesting"),
    LONG("too_long", "Takes too long"), UNNATURAL("unnatural", "Unnatural Hindi or Urdu"), BROKEN("broken", "Something's broken"), USELESS("useless", "Doesn't help me learn"),
}

data class Rating(val verdict: Verdict, val why: Set<Flaw> = emptySet())

/**
 * What the learner says of each activity of the [Road], by [RoadItem.id]: one vote for each, which they can change or take back. It does no networking: what is new waits in [batch] until it is [sent].
 * It is kept apart from [Store], beside the random number it is sent with, and so is in no backup.
 */
class Ratings(initial: String? = null, private val persist: () -> Unit) {
    var given by mutableStateOf<Map<String, Rating>>(emptyMap()); private set
    /** What is still to be sent, and how often each had been done when it was voted on. */
    private val waiting = LinkedHashMap<String, Int>()
    val left get() = waiting.size
    /** Those they'd rather not be asked about, and the day they last answered. */
    private var passed = emptySet<String>(); private var answered: Long? = null

    init { if (initial != null) runCatching { load(Json.parseToJsonElement(initial).jsonObject) } }

    /** Votes, or takes the vote back if it was the same. [done] is how often they have done the activity. */
    fun vote(id: String, verdict: Verdict, done: Int, day: Long) {
        val old = given[id]
        given = if (old?.verdict == verdict) given - id else given + (id to Rating(verdict, if (verdict == Verdict.KEEP) emptySet() else old?.why.orEmpty()))
        answered = day; note(id, done)
    }
    /** Adds a reason or takes it away. What is to stay needs none. */
    fun why(id: String, why: Flaw, done: Int) {
        val r = given[id]?.takeIf { it.verdict != Verdict.KEEP } ?: return
        given = given + (id to r.copy(why = if (why in r.why) r.why - why else r.why + why)); note(id, done)
    }
    fun pass(id: String, day: Long) { passed = passed + id; answered = day; persist() }
    private fun note(id: String, done: Int) { waiting.remove(id); waiting[id] = done.coerceIn(0, 9); persist() }

    /** The activity to ask about today: one they have done a few times and said nothing of. Never twice within [REST] days, so that it stays a favour and no chore. */
    fun ask(tally: Tally, day: Long): RoadItem? {
        answered?.let { if (day - it in 0 until REST) return null }
        return Road.activities.find { a -> a.id !in given && a.id !in passed && a.enough > 0 && Road.done(a.id, tally) >= FEW }
    }

    /** The next to send, as the service reads it, or null. A vote taken back goes as its name alone. */
    fun batch(): JsonArray? = waiting.entries.take(50).takeIf { it.isNotEmpty() }?.let { l -> JsonArray(l.map { (id, done) -> buildJsonObject {
        put("id", id)
        given[id]?.let { r -> put("vote", r.verdict.wire); if (r.why.isNotEmpty()) put("why", JsonArray(r.why.sorted().map { JsonPrimitive(it.wire) })); put("done", done) }
    } }) }
    /** [batch] has arrived, or was refused for good. What changed since then still waits. */
    fun sent(batch: JsonArray) { val now = this.batch().orEmpty().toSet(); batch.filter { it in now }.forEach { waiting.remove(it.jsonObject.getValue("id").jsonPrimitive.content) } }
    /** Forgets every vote, for somebody who has them deleted. */
    fun clear() { given = emptyMap(); waiting.clear() }

    fun save(): JsonObject = buildJsonObject {
        put("given", JsonObject(given.mapValues { (_, r) -> JsonArray((listOf(r.verdict.wire) + r.why.sorted().map { it.wire }).map(::JsonPrimitive)) }))
        put("waiting", JsonObject(waiting.mapValues { JsonPrimitive(it.value) })); put("passed", JsonArray(passed.map(::JsonPrimitive))); answered?.let { put("answered", it) }
    }
    private fun load(o: JsonObject) {
        given = o.getValue("given").jsonObject.mapNotNull { (id, r) -> val w = r.jsonArray.map { it.jsonPrimitive.content }
            Verdict.entries.find { it.wire == w[0] }?.let { v -> id to Rating(v, Flaw.entries.filter { it.wire in w.drop(1) }.toSet()) } }.toMap()
        o.getValue("waiting").jsonObject.forEach { (id, n) -> waiting[id] = n.jsonPrimitive.int }
        passed = o.getValue("passed").jsonArray.map { it.jsonPrimitive.content }.toSet(); answered = o["answered"]?.jsonPrimitive?.long
    }

    companion object {
        const val PAGE = "rate"
        /** How many days to leave them in peace after an answer, and how often an activity has been done before they're asked about it. */
        const val REST = 3L; const val FEW = 2
    }
}
