package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.*

/** How somebody becomes part of a group, in order. [about] says what to do there for now, and [onward] asks about leaving the one before. */
enum class Joining(val wire: String, val label: String, val about: String, val onward: String) {
    LISTEN("listen", "Listen first", "Sit with them and listen. They're talking to each other, so you needn't follow it all, and nobody expects you to say much.", ""),
    JOBS("jobs", "Small jobs", "Take on something small. While you do it together, people tell you things and ask you things.", "You've been there a few times now. Is there a small job you could do?"),
    TALK("talk", "Talking", "They know you now. Say a little more each time: an answer, a story, what you think.", "They know you by now. Would you like to talk a little more?"),
}

/** Something that people do together, with a few words [about] it. [find] is how to look for such a group, by where the learner lives. */
data class GroupKind(val id: String, val label: String, val about: String, val pic: String, val find: Map<Living, GroupIdea>)

/** Something to try: what to do, and something to [say] when it comes to it. */
data class GroupIdea(val id: String, val todo: Line, val say: Line)

/** One time the learner was with the group, what they noted, and how they took part then. */
data class Visit(val day: Long, val at: Joining, val note: String = "")

/** A group the learner has found: its [kind] by id, what they call it, and how they take part [at] present. [done] are the ideas they've tried, and the latest of [visits] comes first. */
data class MyGroup(val id: Int, val day: Long, val kind: String, val name: String, val at: Joining = Joining.LISTEN, val done: Set<String> = emptySet(), val visits: List<Visit> = emptyList())

/**
 * The groups the learner belongs to. It tells where they go and whom they're with, and maybe what they believe, so like [People] it isn't part of [Store], which goes into backups.
 * Each platform gives it a file of its own on the device, written through [persist]. Nothing here is scored.
 */
class MyGroups(initial: String? = null, private val persist: (String) -> Unit = {}) {
    /** The latest found first. */
    var all by mutableStateOf(emptyList<MyGroup>()); private set

    init { initial?.let { runCatching { decode(it) }.getOrNull() }?.let { all = it } }

    /** Keeps a group just found, and gives its id. Null without a name to know it by. */
    fun join(kind: String, name: String, day: Long): Int? {
        val whole = name.trim().take(Meeting.WHO); if (whole.isEmpty()) return null
        val id = (all.maxOfOrNull { it.id } ?: 0) + 1
        all = listOf(MyGroup(id, day, kind, whole)) + all; save(); return id
    }
    /** How they take part is theirs to say, forwards or back. */
    fun move(id: Int, at: Joining) = change(id) { it.copy(at = at) }
    fun tried(id: Int, idea: String) = change(id) { it.copy(done = it.done + idea) }
    fun went(id: Int, day: Long, note: String) = change(id) { it.copy(visits = listOf(Visit(day, it.at, note.trim().take(Meeting.LETTERS))) + it.visits) }
    /** Takes away the visit at [n] in the list. */
    fun unvisit(id: Int, n: Int) = change(id) { it.copy(visits = it.visits.filterIndexed { i, _ -> i != n }) }
    fun leave(id: Int) { all = all.filter { it.id != id }; save() }

    private fun change(id: Int, to: (MyGroup) -> MyGroup) { all = all.map { if (it.id == id) to(it) else it }; save() }
    private fun save() = persist(buildJsonObject {
        put("groups", JsonArray(all.map { g -> buildJsonObject {
            put("id", g.id); put("day", g.day); put("kind", g.kind); put("name", g.name); put("at", g.at.wire); put("done", JsonArray(g.done.map(::JsonPrimitive)))
            put("visits", JsonArray(g.visits.map { v -> buildJsonObject { put("day", v.day); put("at", v.at.wire); put("note", v.note) } }))
        } }))
    }.toString())
    private fun decode(json: String): List<MyGroup> = Json.parseToJsonElement(json).jsonObject["groups"]?.jsonArray.orEmpty().map { e -> e.jsonObject.run {
        fun JsonObject.text(key: String) = get(key)?.jsonPrimitive?.content.orEmpty()
        fun JsonObject.at() = Joining.entries.find { it.wire == text("at") } ?: Joining.LISTEN
        MyGroup(text("id").toInt(), text("day").toLong(), text("kind"), text("name"), at(), get("done")?.jsonArray.orEmpty().map { it.jsonPrimitive.content }.toSet(),
            get("visits")?.jsonArray.orEmpty().map { v -> v.jsonObject.run { Visit(text("day").toLong(), at(), text("note")) } })
    } }
}

/** Finding a group that does something the learner likes, and taking part in it: first listening, then small jobs, then talking. */
object Groups {
    /** The page with the learner's groups and what they might like, or how to find a group of one kind by its id. */
    const val PAGE = "groups"
    /** The page with one of the learner's groups, by its id. */
    const val ONE = "group"
    /** The file in core/src/texts, which the web version fetches when the page opens. */
    const val TEXTS = "groups.txt"
    /** After how many visits it's time to ask whether they'd like to do more. Only they decide. */
    const val ENOUGH = 3
    private val texts by lazy { HeldTexts(TEXTS) }

    val kinds: List<GroupKind> by lazy {
        val find = texts.all("find").toMap()
        texts.of("kinds").map { k -> GroupKind(k[0], k[1], k[2], k[3], find.getValue(k[0]).associate { l -> Living.entries.first { it.wire == l[0] } to l.idea("") }) }
    }
    fun kind(id: String): GroupKind? = kinds.find { it.id == id }

    /** How to find a group of this [kind] for someone who lives at [where]: its own way, and then one that suits anything. */
    fun ways(kind: GroupKind, where: Living): List<GroupIdea> = listOfNotNull(kind, kind("other")).distinct().map { it.find.getValue(where) }

    /** What to try in a group of this [kind] at this point: the first for every group, then those for its kind, then the others. */
    fun ideas(kind: String, at: Joining): List<GroupIdea> {
        val every = texts.of(at.wire); val own = texts.all(at.wire).find { it.first == kind }?.second.orEmpty()
        return (every.take(1) + own + every.drop(1)).map { it.idea("${at.wire}:") }
    }
    /** The same for a group of the learner's, with those they haven't tried first. */
    fun ideas(g: MyGroup): List<GroupIdea> = ideas(g.kind, g.at).sortedBy { it.id in g.done }

    /** What to ask about next, once they've been there often enough as they are now. Who only listens isn't asked to talk. */
    fun next(g: MyGroup, listenOnly: Boolean): Joining? = Joining.entries.getOrNull(g.at.ordinal + 1)?.takeIf { n -> g.visits.count { it.at == g.at } >= ENOUGH && !(listenOnly && n == Joining.TALK) }

    private fun List<String>.idea(before: String) = GroupIdea(before + this[0], line(1), line(5))
}
