package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.*

/** The parts a week is made of. [about] says what belongs to one, and [pic] is the drawing that stands for it. */
enum class WeekPart(val wire: String, val label: String, val about: String, val pic: String) {
    HOME("home", "At home", "Meals, chores, and whoever you live with", "home"),
    WORK("work", "Work or study", "Colleagues, classes, breaks and lists", "computer"),
    FREE("free", "Free time", "Sport, cooking, outings and hobbies", "bat"),
    FRIENDS("friends", "Friends and family", "The people you see, ring and write to", "friends"),
    FAITH("faith", "Faith and festivals", "Worship, songs and special days, if they're part of your life", "candle"),
    MEDIA("media", "What you watch and hear", "News, music, films and series", "radio"),
}

/** What the learner says about a part of their week: some of it is already lived in the language, it could be, or it's to be left out. */
enum class WeekHow(val wire: String, val label: String, val heading: String) {
    LIVED("lived", "Some of it is in the language already", "Already in the language"),
    COULD("could", "It could be in the language", "Could be in the language"),
    OUT("out", "Leave this part as it is", "Left as it is"),
}

/** Whose week there is to be more room in. */
enum class RoomFor(val wire: String, val label: String) { ONE("one", "Just me"), FAMILY("family", "My family"), TEAM("team", "My team") }

/** Where room can be made, and the [part] of the week it belongs to. */
enum class RoomIn(val wire: String, val label: String, val part: WeekPart) { HOME("home", "Home", WeekPart.HOME), WORK("work", "Work", WeekPart.WORK), STUDY("study", "Study", WeekPart.WORK), FRIENDS("friends", "Friends", WeekPart.FRIENDS) }

/** What a bigger change has besides: [whose] week it is for, [where] in it, and the first step, [start]. */
data class Making(val whose: RoomFor, val where: RoomIn, val start: Line)

/** One small change the learner has chosen for a [part] of their week: an [idea] of ours by its id, or their [own] words. [kept] once it's an ordinary part of the week, and [note] is how it goes. */
data class WeekChange(val id: Int, val day: Long, val part: WeekPart, val idea: String = "", val own: String = "", val kept: Boolean = false, val note: String = "")

/**
 * What the learner notes about their own week. It tells how they live and what they believe, so like [People] it isn't part of [Store], which goes into backups.
 * Each platform gives it a file of its own on the device, written through [persist]. Nothing here is counted or scored.
 */
class MyWeek(initial: String? = null, private val persist: (String) -> Unit = {}) {
    var how by mutableStateOf(emptyMap<WeekPart, WeekHow>()); private set
    /** The latest chosen first. */
    var changes by mutableStateOf(emptyList<WeekChange>()); private set
    /** Whose week they last looked for room in, or null before they have said. */
    var whose by mutableStateOf<RoomFor?>(null); private set
    /** The ideas let go of. They come up again, after the others. */
    private var let = emptyList<String>()

    init { initial?.let { runCatching { decode(it) } } }

    val trying get() = changes.filter { !it.kept }
    /** Whether there's room for another. A few small changes at a time are easier to hold on to than many. */
    val room get() = trying.size < Week.AT_ONCE
    fun has(idea: String) = changes.any { it.idea == idea }
    fun parts(how: WeekHow?) = WeekPart.entries.filter { this.how[it] == how }

    fun mark(part: WeekPart, now: WeekHow) { how = how + (part to now); save() }
    /** Takes up one of ours. False if there's no room for it, or it has been taken up already. */
    fun choose(idea: WeekIdea, day: Long): Boolean = !has(idea.id) && add(WeekChange(0, day, idea.part, idea.id))
    /** Takes up something the learner thought of. */
    fun choose(part: WeekPart, own: String, day: Long): Boolean = own.isNotBlank() && add(WeekChange(0, day, part, own = own.trim().take(Meeting.LETTERS)))
    private fun add(c: WeekChange): Boolean {
        if (!room) return false
        changes = listOf(c.copy(id = (changes.maxOfOrNull { it.id } ?: 0) + 1)) + changes; let = let - c.idea
        // Trying something there says that it could be lived in the language.
        if (how[c.part] != WeekHow.LIVED) how = how + (c.part to WeekHow.COULD)
        save(); return true
    }
    fun note(id: Int, text: String) = change(id) { it.copy(note = text.trim().take(Meeting.LETTERS)) }
    /** It's an ordinary part of the week now, and so that part is lived in the language. */
    fun keep(id: Int) { changes.find { it.id == id }?.let { how = how + (it.part to WeekHow.LIVED) }; change(id) { it.copy(kept = true) } }
    fun drop(id: Int) { changes.find { it.id == id }?.let { c -> if (c.idea.isNotEmpty()) let = let - c.idea + c.idea }; changes = changes.filter { it.id != id }; save() }
    fun makeRoom(whose: RoomFor) { this.whose = whose; save() }
    /** Leaves one of our ideas for now. It comes up again after the others. */
    fun pass(idea: String) { let = let - idea + idea; save() }
    /** The bigger changes among [all] for [whose] week, [at] one place in it or anywhere, for someone who lives at [where]: those never passed over first. They're shown one at a time. */
    fun making(all: List<WeekIdea>, whose: RoomFor, at: RoomIn?, where: Living): List<WeekIdea> =
        all.filter { i -> i.making?.let { it.whose == whose && (at == null || it.where == at) } == true && where in i.where && !has(i.id) }.sortedBy { let.indexOf(it.id) }
    /** What small changes there are of [all] to take up for [part], for someone who lives at [where]: those never let go of first. */
    fun ideas(all: List<WeekIdea>, part: WeekPart, where: Living): List<WeekIdea> = all.filter { it.making == null && it.part == part && where in it.where && !has(it.id) }.sortedBy { let.indexOf(it.id) }

    private fun change(id: Int, to: (WeekChange) -> WeekChange) { changes = changes.map { if (it.id == id) to(it) else it }; save() }
    private fun save() = persist(buildJsonObject {
        put("how", JsonObject(how.entries.associate { (p, h) -> p.wire to JsonPrimitive(h.wire) }))
        put("changes", JsonArray(changes.map { c -> buildJsonObject { put("id", c.id); put("day", c.day); put("part", c.part.wire); put("idea", c.idea); put("own", c.own); put("kept", c.kept); put("note", c.note) } }))
        whose?.let { put("whose", it.wire) }
        put("let", JsonArray(let.map(::JsonPrimitive)))
    }.toString())
    private fun decode(json: String) {
        val o = Json.parseToJsonElement(json).jsonObject
        val hows = o["how"]?.jsonObject.orEmpty().mapNotNull { (p, h) -> (WeekPart.entries.find { it.wire == p } ?: return@mapNotNull null) to (WeekHow.entries.find { it.wire == h.jsonPrimitive.content } ?: return@mapNotNull null) }.toMap()
        val all = o["changes"]?.jsonArray.orEmpty().mapNotNull { e -> e.jsonObject.run {
            fun text(key: String) = get(key)?.jsonPrimitive?.content.orEmpty()
            WeekChange(text("id").toInt(), text("day").toLong(), WeekPart.entries.find { it.wire == text("part") } ?: return@mapNotNull null, text("idea"), text("own"), text("kept") == "true", text("note"))
        } }
        whose = o["whose"]?.jsonPrimitive?.content?.let { w -> RoomFor.entries.find { it.wire == w } }
        how = hows; changes = all; let = o["let"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content }
    }
}

/** One change to a [part] of the week. [todo] is what to do, and [say] something to say along the way. It suits those who live in one of [where]. With [making] it is a bigger one, that makes room in the week. */
data class WeekIdea(val id: String, val part: WeekPart, val where: Set<Living>, val todo: Line, val say: Line, val making: Making? = null)

/** Small changes that let an ordinary week be lived in the language, part by part. The learner chooses which, and nothing is scored. */
object Week {
    /** The page with the whole week, or with one part of it by its [WeekPart.wire]. */
    const val PAGE = "week"
    /** The page with one change the learner has chosen, by its id. */
    const val ONE = "change"
    /** The page that makes room in the week, one bigger change at a time. */
    const val ROOM = "room"
    /** How many changes someone tries at a time. */
    const val AT_ONCE = 3

    /** Reads week.txt. */
    fun read(text: String): List<WeekIdea> = Content.blocks(text.lines().filterNot { it.startsWith("//") }.joinToString("\n")).map { (h, body) ->
        val lines = body.map { Content.line(Content.cells(it.drop(1))) }; val where = h[2].split(' ').map { w -> Living.entries.first { it.wire == w } }.toSet()
        if (h.size < 4) WeekIdea(h[0], WeekPart.entries.first { it.wire == h[1] }, where, lines[0], lines[1])
        else { val place = RoomIn.entries.first { it.wire == h[1] }; WeekIdea(h[0], place.part, where, lines[0], lines[2], Making(RoomFor.entries.first { it.wire == h[3] }, place, lines[1])) }
    }
}
