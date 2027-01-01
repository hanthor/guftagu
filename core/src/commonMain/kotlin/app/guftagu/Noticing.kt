package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.*

/** What a note is. [WONDER] is a question or a guess of the learner's own, which is kept apart from what they saw. */
enum class NoteSort(val wire: String) { SEEN("seen"), WONDER("wonder"), VOICE("voice"), DRAWING("drawing"), PHOTO("photo") }

/** One quick note, by its number [n] in its [Sight]. [what] is its words, the name of its sound or its photo, or a [SketchData] written out. [seconds] is how long the sound is. */
data class SightNote(val n: Int, val sort: NoteSort, val what: String, val seconds: Float = 0f)

/** Somebody who was told what was seen, and said what it meant: in the recording [story], or unrecorded if that is empty. */
data class Explained(val day: Long, val who: String, val story: String = "")

/** Something the learner sat and watched: [place] is where, and [between] is what they made of it once several people had explained it. */
data class Sight(val id: Int, val day: Long, val place: String, val notes: List<SightNote> = emptyList(), val asked: List<Explained> = emptyList(), val between: String = "") {
    fun of(vararg sorts: NoteSort) = notes.filter { it.sort in sorts }
    /** Whether there is anything to describe. What one only wonders about isn't. */
    val seen get() = notes.any { it.sort != NoteSort.WONDER }
    /** How many different people have explained it. */
    val people get() = asked.distinctBy { it.who.lowercase() }.size
    /** The last day anything was done about it. */
    val last get() = asked.maxOfOrNull { it.day } ?: day
}

/**
 * The learner's notes of what they watched. Other people are in them, so like [People] this isn't part of [Store], which goes into backups.
 * Each platform gives it a file of its own on the device, written through [persist], and keeps the sounds and photos beside it.
 */
class Sights(initial: String? = null, private val persist: (String) -> Unit = {}) {
    /** The latest first. */
    var all by mutableStateOf(emptyList<Sight>()); private set

    init { initial?.let { runCatching { decode(it) }.getOrNull() }?.let { all = it } }

    fun of(id: Int) = all.find { it.id == id }
    /** Begins notes about [place]. Null if that says nothing. */
    fun begin(place: String, day: Long): Sight? {
        val name = place.trim().take(Meeting.WHO); if (name.isEmpty()) return null
        return Sight((all.maxOfOrNull { it.id } ?: 0) + 1, day, name).also { all = listOf(it) + all; save() }
    }
    /** What the next note of [id] is numbered, so that its sound can be kept before the note is. */
    fun next(id: Int) = (of(id)?.notes?.maxOfOrNull { it.n } ?: 0) + 1
    /** Adds a note to [id]. Null, and nothing is kept, if it is empty or there is no room. */
    fun note(id: Int, sort: NoteSort, what: String, seconds: Float = 0f): SightNote? {
        val s = of(id) ?: return null; val text = if (sort == NoteSort.SEEN || sort == NoteSort.WONDER) what.trim().take(Meeting.LETTERS) else what
        if (text.isEmpty() || Noticing.room(s, sort) == 0 || sort == NoteSort.PHOTO && !Shared.mine(text)) return null
        return SightNote(next(id), sort, text, seconds).also { put(s.copy(notes = s.notes + it)) }
    }
    /** Takes note [n] out. Gives it, for its sound or photo to go too. */
    fun drop(id: Int, n: Int): SightNote? { val s = of(id) ?: return null; return s.notes.find { it.n == n }?.also { put(s.copy(notes = s.notes - it)) } }
    /** [who] has explained it, in the recording [story] if there is one. False if nobody is named. */
    fun explained(id: Int, who: String, story: String, day: Long): Boolean {
        val s = of(id) ?: return false; val name = who.trim().take(Meeting.WHO); if (name.isEmpty()) return false
        put(s.copy(asked = s.asked + Explained(day, name, story))); return true
    }
    fun unexplained(id: Int, at: Int) { of(id)?.let { s -> put(s.copy(asked = s.asked.filterIndexed { i, _ -> i != at })) } }
    fun compare(id: Int, text: String) { of(id)?.let { put(it.copy(between = text.trim().take(Meeting.LETTERS))) } }
    /** Forgets [id]. Gives it, for what is kept beside it to go too. */
    fun forget(id: Int): Sight? = of(id)?.also { s -> all = all - s; save() }

    /** The names of every sound, which [Recording.tidy] must leave alone. */
    fun sounds(): Set<String> = all.flatMap { it.of(NoteSort.VOICE) }.map { it.what }.toSet()
    /** The recordings of what people said. They were made for this, so they aren't offered as stories for anything else. */
    fun stories(): Set<String> = all.flatMap { it.asked }.map { it.story }.filter { it.isNotEmpty() }.toSet()

    private fun put(s: Sight) { all = all.map { if (it.id == s.id) s else it }; save() }
    private fun save() = persist(JsonArray(all.map { s -> buildJsonObject {
        put("id", s.id); put("day", s.day); put("place", s.place); put("between", s.between)
        put("notes", JsonArray(s.notes.map { n -> buildJsonObject { put("n", n.n); put("sort", n.sort.wire); put("what", n.what); if (n.seconds > 0) put("seconds", n.seconds) } }))
        put("asked", JsonArray(s.asked.map { a -> buildJsonObject { put("day", a.day); put("who", a.who); put("story", a.story) } }))
    } }).toString())
    private fun decode(json: String) = Json.parseToJsonElement(json).jsonArray.map { it.jsonObject }.map { o ->
        fun JsonObject.text(key: String) = get(key)?.jsonPrimitive?.content.orEmpty()
        Sight(o.text("id").toInt(), o.text("day").toLong(), o.text("place"),
            // A sort this version doesn't know is left out, and so is anything that couldn't be the name of a photo.
            o["notes"]?.jsonArray.orEmpty().map { it.jsonObject }.mapNotNull { n -> NoteSort.entries.find { it.wire == n.text("sort") }?.let { SightNote(n.text("n").toInt(), it, n.text("what"), n["seconds"]?.jsonPrimitive?.floatOrNull ?: 0f) } }.filter { it.sort != NoteSort.PHOTO || Shared.mine(it.what) },
            o["asked"]?.jsonArray.orEmpty().map { it.jsonObject }.map { a -> Explained(a.text("day").toLong(), a.text("who"), a.text("story")) }, o.text("between"))
    }
}

/**
 * "Look closely, then talk it over": the learner sits somewhere and notes what they see. Then they describe it to somebody and explain nothing, and that person says what was going on.
 * Another person may see it differently, so a second and a third are asked too.
 */
object Noticing {
    /** The page with everything noted, or with one [Sight] by its id, and the one where somebody hears about it and explains it. */
    const val PAGE = "noticing"
    const val ASK = "explained"
    const val TITLE = "Look closely, then talk it over"
    const val SUB = "Sit at a tea stall and note everything. Then find out what it meant."
    /** The file in core/src/texts, which the web version fetches when a page needs it. */
    const val TEXTS = "noticing.txt"
    /** How many people to ask. */
    const val PEOPLE = 3
    /** How many days later the next person is suggested, for how many it's quiet after that was done or left, and after how many a sight is let go. */
    const val REST = 2
    const val QUIET = 1
    const val OLD = 30
    /** The level for which this is meant. */
    const val FROM = 4
    /** How many seconds a spoken note can be. */
    const val SECONDS = 120

    private val texts by lazy { HeldTexts(TEXTS) }
    private fun lines(part: String) = texts.of(part).map { it.line(0) }
    /** Where to sit, and what to look for there. */
    val places by lazy { lines("places") }
    val watch by lazy { lines("watch") }
    /** How to begin telling about it, and what keeps to what was seen. */
    val begin by lazy { lines("begin").single() }
    val describe by lazy { lines("describe") }
    /** What to ask once it is described, and after that. */
    val ask by lazy { lines("ask").single() }
    val more by lazy { lines("more") }
    /** What to look for in several people's words: the questions for comparing them that the app has anyway. */
    fun compare(content: Content): List<Line> = content.interviews.find { it.id == "triangulate_topic" }?.questions.orEmpty()

    /** How many more notes of this [sort] fit. Drawings and photos take space, and nobody goes through dozens of them. */
    fun room(s: Sight, sort: NoteSort): Int = (when (sort) { NoteSort.SEEN -> 60; NoteSort.WONDER -> 20; NoteSort.VOICE -> 12; NoteSort.DRAWING -> 8; NoteSort.PHOTO -> Shared.PHOTOS } - s.of(sort).size).coerceAtLeast(0)
    /** What the sound of note [n] is called. */
    fun sound(id: Int, n: Int) = "noticing/$id-$n"

    /** Whether [s] waits for somebody to hear about it. */
    fun open(s: Sight) = s.seen && s.people < PEOPLE
    /** Those to take to somebody next. What has waited longest comes first. */
    fun due(all: List<Sight>, today: Long) = all.filter { open(it) && today - it.last in (if (it.asked.isEmpty()) 1 else REST)..OLD }.sortedBy { it.last }
    /** What Today reminds of, or null if it's not the time. */
    fun today(all: List<Sight>, store: Store): Sight? = if (store.settings.listenOnly || listOfNotNull(store.finished[PAGE], store.passed[PAGE]).any { store.day() - it < QUIET }) null else due(all, store.day()).firstOrNull()
    /** What to do next with [s], as a button says it. Null once enough people have been asked. */
    fun next(s: Sight): String? = if (!open(s)) null else NEXT[s.people]
    private val NEXT = listOf("Tell someone what you saw", "Ask a second person too", "Ask a third person too")

    /** Whom the learner knows and hasn't asked about [s]. */
    fun others(s: Sight, sights: Sights, people: People): List<String> { val had = s.asked.mapTo(HashSet()) { it.who.lowercase() }
        return (sights.all.flatMap { it.asked }.sortedByDescending { it.day }.map { it.who } + people.all.map { it.who }).distinctBy { it.lowercase() }.filter { it.lowercase() !in had } }

    /** [who] has explained [id]. The progress only keeps that somebody was asked. */
    fun explained(id: Int, who: String, story: String, sights: Sights, store: Store) = sights.explained(id, who, story, store.day()).also { if (it) store.finish(PAGE) }
}
