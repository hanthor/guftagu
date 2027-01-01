package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.*

/** One photo that a recording was made with, and the second [at] which the teller came to it, or below 0 if they never did. */
data class Shown(val photo: String, val at: Float)

/**
 * The learner's own photos of the days they shared with a guide, in the order of what happened: for each day, by the id of its [Idea], what its photos are called.
 * Other people are in them, so like [People] this isn't part of [Store], which goes into backups. Each platform gives it a file of its own on the device, written through [persist], and keeps the pictures beside it.
 */
class DayPhotos(initial: String? = null, private val persist: (String) -> Unit = {}) {
    var all by mutableStateOf(emptyMap<String, List<String>>()); private set

    init { initial?.let { runCatching { Json.parseToJsonElement(it).jsonObject.mapValues { (_, l) -> l.jsonArray.map { p -> p.jsonPrimitive.content }.filter(Shared::mine) }.filterValues { l -> l.isNotEmpty() } }.getOrNull() }?.let { all = it } }

    fun of(day: String) = all[day].orEmpty()
    fun room(day: String) = (Shared.PHOTOS - of(day).size).coerceAtLeast(0)
    /** Puts [new] ones after those there are. Gives the ones there was no room for, whose pictures can go. */
    fun add(day: String, new: List<String>): List<String> { val fit = (new - of(day).toSet()).take(room(day)); put(day, of(day) + fit); return new - of(day).toSet() }
    /** Moves the one at [n] so that it stands at [to]. */
    fun move(day: String, n: Int, to: Int) { val l = of(day); if (n in l.indices && to in l.indices && n != to) put(day, l.toMutableList().apply { add(to, removeAt(n)) }) }
    fun drop(day: String, photo: String) = put(day, of(day) - photo)
    /** Forgets all of [day]'s. Gives them, for their pictures to go too. */
    fun forget(day: String): List<String> = of(day).also { put(day, emptyList()) }
    /** The days with photos that are on no list any more, as after an older backup took the place of what was here. */
    fun lost(ideas: Set<String>) = all.keys - ideas

    private fun put(day: String, photos: List<String>) {
        if (photos == of(day)) return
        all = if (photos.isEmpty()) all - day else all + (day to photos)
        persist(JsonObject(all.mapValues { (_, l) -> JsonArray(l.map(::JsonPrimitive)) }).toString())
    }
}

/**
 * "Remember when we…": the two do something together, and the next time they meet they talk it over. The learner was there, so they know what the story is about before they hear it.
 * Each day is an [Idea] on the list of [ListKind.DAYS] and goes through the steps of [Events]. Photos of it are its pictures: for putting it in order, for the recording, and for telling it back.
 */
object Shared {
    /** The page with the days, the one with a day's photos, and the one where its recording plays with them. The last two come before the id of the day. */
    const val PAGE = "remember"
    const val ALBUM = "photos"
    const val HEAR = "remembered"
    /** The file in core/src/texts, which the web version fetches when a page needs it. */
    const val TEXTS = "shared.txt"
    /** The most photos one day can have. More than these nobody goes through in one story. */
    const val PHOTOS = 12
    /** What the name of every photo begins with. It tells them from the app's own pictures. */
    private const val MINE = "mine/"
    private val NAME = Regex("mine/[a-z0-9]{6,40}")
    private val texts by lazy { HeldTexts(TEXTS) }

    /** Something to do together, for a pair with no idea of their own. */
    val ideas by lazy { texts.of("ideas").map { it.line(0) } }
    /** The idea whose name, in any script, is what a day on the list was put down as. On the web that is known once the file is there. */
    fun idea(text: String): Line? = if (holdsText(TEXTS)) ideas.find { text == it.en || text == it.ur || text == it.hi } else null
    /** What to say while they are at it. */
    val during by lazy { texts.of("during").map { it.line(0) } }
    /** What to ask about a photo. */
    val asks by lazy { texts.of("photo").map { it.line(0) } }

    fun name(id: String) = MINE + id
    /** Whether [picture] is one of the learner's photos. Nothing else passes, so a name can be part of a file's. */
    fun mine(picture: String) = NAME.matches(picture)
    fun file(photo: String) = photo.removePrefix(MINE)

    fun day(g: InterviewGuide) = g.list == ListKind.DAYS
    /** Whether the day is over and there is something to remember. One that was talked about before this was asked is. */
    fun over(run: EventRun) = run.lived || run.done > 0 || run.cues.isNotEmpty()
    /** What the day waits for before the first of its steps. */
    const val DO = "Do it together"
    const val DO_SUB = "Go somewhere or make something, and talk while you're at it."
    /** What to do next, as a button says it. */
    fun next(l: OnList, run: EventRun) = if (l.kind == ListKind.DAYS && !over(run)) DO else Lists.step(l.kind, l.next ?: l.kind.first).label

    /** The days to go through: what is under way leads, then what was done and not talked about, then what is still to do, and what was told back comes last. */
    fun days(all: List<OnList>, store: Store) = all.filter { it.kind == ListKind.DAYS }.sortedBy { if (it.told) 3 else if (it.begun) 0 else if (over(store.event(it.id))) 1 else 2 }

    /** What [photos] were, for a recording in which the teller went on to the next at each of [turns]. */
    fun shown(photos: List<String>, turns: List<Float>) = photos.mapIndexed { i, p -> Shown(p, if (i == 0) 0f else turns.getOrElse(i - 1) { -1f }) }
    /** Those that [day] still has, for one may have been taken out since. */
    fun still(shown: List<Shown>, day: List<String>) = shown.filter { it.photo in day }
    /** The place in [shown] of the photo that is talked about [at] this second. */
    fun at(shown: List<Shown>, at: Float) = shown.indexOfLast { it.at in 0f..at }.coerceAtLeast(0)
    /** The same for a piece of the recording that begins at [start]. One that was turned past in a moment isn't what the piece is about. */
    fun of(shown: List<Shown>, start: Float): String? = shown.getOrNull(at(shown, start + Events.SHORT))?.photo

    fun write(shown: List<Shown>) = JsonArray(shown.map { buildJsonObject { put("photo", it.photo); put("at", it.at) } })
    fun read(l: JsonArray) = l.map { it.jsonObject }.map { Shown(it["photo"]?.jsonPrimitive?.content.orEmpty(), it["at"]?.jsonPrimitive?.floatOrNull ?: -1f) }.filter { mine(it.photo) }
}
