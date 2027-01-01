package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.*

/** How near the learner lives to people who speak the language. */
enum class Living(val wire: String, val label: String) {
    AMONG("among", "Where most people speak the language"),
    NEAR("near", "Where some people speak the language"),
    FAR("far", "Where I know nobody who speaks it"),
}

/** Somebody the learner has met: [who] they are, as the learner will remember them, a [note] about them, and what to ask [next]. [day] is when they met. */
data class Met(val id: Int, val day: Long, val who: String, val note: String = "", val next: String = "")

/**
 * The people the learner has met beyond their helper, and how near speakers live. It is about other people, so like [SmallNotes] it isn't part of [Store], which goes into backups.
 * Each platform gives it a file of its own on the device, written through [persist].
 */
class People(initial: String? = null, private val persist: (String) -> Unit = {}) {
    /** The latest met first. */
    var all by mutableStateOf(emptyList<Met>()); private set
    /** Null until the learner has said. */
    var living by mutableStateOf<Living?>(null); private set

    init { initial?.let { runCatching { decode(it) }.getOrNull() }?.let { (l, m) -> living = l; all = m } }

    fun live(where: Living?) { living = where; persist(encode()) }
    /** Keeps [m] in place of what was noted about the same person, or as somebody new if its id is 0. Nobody is kept without a word on who they are. */
    fun keep(m: Met) {
        fun cut(s: String, most: Int) = s.trim().take(most)
        val whole = m.copy(id = if (m.id > 0) m.id else (all.maxOfOrNull { it.id } ?: 0) + 1, who = cut(m.who, Meeting.WHO), note = cut(m.note, Meeting.LETTERS), next = cut(m.next, Meeting.LETTERS))
        if (whole.who.isEmpty()) return
        all = (all.filter { it.id != whole.id } + whole).sortedWith(compareByDescending<Met> { it.day }.thenByDescending { it.id }); persist(encode())
    }
    fun forget(id: Int) { all = all.filter { it.id != id }; persist(encode()) }

    private fun encode() = buildJsonObject {
        living?.let { put("living", it.wire) }
        put("met", JsonArray(all.map { m -> buildJsonObject { put("id", m.id); put("day", m.day); put("who", m.who); put("note", m.note); put("next", m.next) } }))
    }.toString()
    private fun decode(json: String) = Json.parseToJsonElement(json).jsonObject.let { o ->
        Living.entries.find { it.wire == o["living"]?.jsonPrimitive?.content } to o["met"]?.jsonArray.orEmpty().map { e -> e.jsonObject.run {
            fun text(key: String) = get(key)?.jsonPrimitive?.content.orEmpty()
            Met(text("id").toInt(), text("day").toLong(), text("who"), text("note"), text("next"))
        } }
    }
}

/** One way to meet somebody. [todo] is what to do, and [say] something to say when it comes to it. It suits those who live in one of [where]. */
data class MeetingIdea(val id: String, val where: Set<Living>, val todo: Line, val say: Line)

/**
 * Ways to meet people beyond the helper, a few at a time, that suit where the learner lives.
 * Which have been tried is in [Store.begun], and which came up lately in [Store.passed]. That says nothing about anyone, so it goes along in a backup.
 */
object Meeting {
    /** The page with the ideas and the people met. */
    const val PAGE = "meeting"
    /** The page with one person, by id, or 0 for somebody new. */
    const val ONE = "met"
    /** How many ideas are shown at a time. */
    const val AT_ONCE = 3
    /** The longest a note and a name may be. */
    const val LETTERS = 500
    const val WHO = 80
    private const val TRIED = "meet:"

    fun tried(id: String, store: Store) = TRIED + id in store.begun
    fun attempt(id: String, store: Store) { store.begin(TRIED + id); store.pass(TRIED + id) }
    /** Leaves the idea [id], or the question of where they live if it's null, for another time. */
    fun later(id: String?, store: Store) = store.pass(TRIED + (id ?: "where"))

    /**
     * Every idea for someone who lives at [where], those that haven't come up yet first, and then the others, the one from longest ago leading.
     * Who has no helper is told how to look for one, and not what to ask of one.
     */
    fun suited(where: Living, store: Store): List<MeetingIdea> = IDEAS.filter { where in it.where && it.id != if (store.settings.alone) "friend" else "helper" }
        .sortedBy { maxOf(store.begun[TRIED + it.id] ?: Long.MIN_VALUE, store.passed[TRIED + it.id] ?: Long.MIN_VALUE) }

    /** The level from which Today keeps suggesting ways to find people. */
    const val FROM = 3
    /** How many days Today is quiet about it after an idea was tried or left. */
    const val REST = 7
    /** Whether it's time for Today to suggest meeting somebody: about once a week, for good. */
    fun due(store: Store) = store.settings.effectivePhase >= FROM && store.passed.none { (k, d) -> k.startsWith(TRIED) && store.day() - d < REST }
    /** Those of [all] on [turn], counted from 0: a few, then a few others, and round again. None comes twice in one turn. */
    fun <T> few(all: List<T>, turn: Int): List<T> = List(minOf(AT_ONCE, all.size)) { all[(turn * AT_ONCE + it) % all.size] }

    /** The file in core/src/texts, which the web version fetches when a page needs it. */
    const val TEXTS = "meeting.txt"
    /** The easiest first. The file calls the first one "guide", but phones have saved it as "helper", so it keeps that id. */
    val IDEAS: List<MeetingIdea> by lazy { HeldTexts(TEXTS).of("ideas").map { i -> MeetingIdea(if (i[0] == "guide") "helper" else i[0], i[1].split(' ').map { w -> Living.entries.first { it.wire == w } }.toSet(), i.line(2), i.line(6)) } }
}
