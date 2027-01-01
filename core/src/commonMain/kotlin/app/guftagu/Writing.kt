package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.*

/** Something to write about: what, how it could begin, and a question to end with, so that there is something to answer. */
data class WritingIdea(val id: String, val todo: Line, val begin: Line, val ask: Line)

/** What is being written and isn't kept yet. */
data class Draft(val who: String = "", val text: String = "", val script: Script? = null) { val empty get() = text.isBlank() }

/** A page of the journal, written [to] somebody on [day]. [shown] is when the learner last showed or sent it. [answer] is what they wrote back, and [better] how they'd have written it themselves. */
data class Penned(val id: Int, val day: Long, val to: String, val text: String, val shown: Long? = null, val answer: String = "", val better: String = "", val answered: Long? = null)

/**
 * The learner's journal, each page of it written to a real person. It holds what they think and feel, and what somebody else answered, so like [People] it isn't part of [Store], which goes into backups.
 * Each platform gives it a file of its own on the device, written through [persist]. Nothing here is scored, and nothing leaves the device unless the learner shows or sends a page.
 */
class MyJournal(initial: String? = null, private val persist: (String) -> Unit = {}) {
    /** The latest written first. */
    var all by mutableStateOf(emptyList<Penned>()); private set
    var draft by mutableStateOf(Draft()); private set

    init { initial?.let { runCatching { decode(Json.parseToJsonElement(it).jsonObject) } } }

    fun of(id: Int) = all.find { it.id == id }
    /** Kept with each letter, so that leaving the page loses nothing. */
    fun draft(to: Draft) { draft = to.copy(who = to.who.take(Meeting.WHO), text = to.text.take(Writing.LETTERS)); save() }
    /** Keeps the draft as a page and clears it, leaving whom it was to and the script. Null without somebody to write to, or anything written. */
    fun keep(day: Long): Int? {
        val who = draft.who.trim(); val text = draft.text.trim(); if (who.isEmpty() || text.isEmpty()) return null
        val id = (all.maxOfOrNull { it.id } ?: 0) + 1
        all = listOf(Penned(id, day, who, text)) + all; draft = draft.copy(text = ""); save(); return id
    }
    /** Changes what was written, until it has been answered: then it stays as they read it. */
    fun rewrite(id: Int, text: String) { val t = text.trim().take(Writing.LETTERS); if (t.isNotEmpty()) change(id) { if (it.answered == null) it.copy(text = t) else it } }
    fun shown(id: Int, day: Long) = change(id) { it.copy(shown = day) }
    /** Puts down what they answered and how they'd have written it. Either may be blank, and both take the answer away. */
    fun answer(id: Int, answer: String, better: String, day: Long) = change(id) {
        val a = answer.take(Writing.LETTERS); val b = better.take(Writing.LETTERS)
        it.copy(answer = a, better = b, answered = if (a.isBlank() && b.isBlank()) null else it.answered ?: day)
    }
    fun remove(id: Int) { all = all.filter { it.id != id }; save() }

    private fun change(id: Int, to: (Penned) -> Penned) { all = all.map { if (it.id == id) to(it) else it }; save() }
    private fun save() = persist(buildJsonObject {
        putJsonObject("draft") { put("who", draft.who); put("text", draft.text); put("script", draft.script?.id.orEmpty()) }
        put("pages", JsonArray(all.map { p -> buildJsonObject {
            put("id", p.id); put("day", p.day); put("to", p.to); put("text", p.text); p.shown?.let { put("shown", it) }; put("answer", p.answer); put("better", p.better); p.answered?.let { put("answered", it) }
        } }))
    }.toString())
    private fun decode(o: JsonObject) {
        fun JsonObject.text(key: String) = get(key)?.jsonPrimitive?.content.orEmpty()
        all = o["pages"]?.jsonArray.orEmpty().map { e -> e.jsonObject.run { Penned(text("id").toInt(), text("day").toLong(), text("to"), text("text"), text("shown").toLongOrNull(), text("answer"), text("better"), text("answered").toLongOrNull()) } }
        o["draft"]?.jsonObject?.run { draft = Draft(text("who"), text("text"), Script.entries.find { it.id == text("script") }) }
    }
}

/** A journal in either script, written to a real person, with room for their answer. */
object Writing {
    /** The journal, or after it "new" or the number of a page to change. */
    const val PAGE = "writing"
    /** One page by its number, and with ":$READ" after that, as the person it's for reads it. */
    const val ONE = "written"
    const val READ = "read"
    /** The file in core/src/texts, which the web version fetches when the page opens. */
    const val TEXTS = "writing.txt"
    const val LETTERS = 4000
    private val texts by lazy { HeldTexts(TEXTS) }

    val ideas: List<WritingIdea> by lazy { texts.of("ideas").map { WritingIdea(it[0], it.line(1), it.line(5), it.line(9)) } }
    /** What the page says to the person it's for, in their language: to read and answer, where the answer goes, and where to put how they'd have written it. */
    val reader: Line by lazy { texts.of("reader")[0].line(0) }
    val theirs: Line by lazy { texts.of("reader")[1].line(0) }
    val better: Line by lazy { texts.of("reader")[2].line(0) }

    /** The script most of [text] is in, or null if it's in neither. */
    fun script(text: String): Script? {
        val ur = text.count { it in '\u0600'..'\u06FF' }; val hi = text.count { it in '\u0900'..'\u097F' }
        return if (ur + hi == 0) null else if (ur > hi) Script.NASTALIQ else Script.DEVANAGARI
    }
    fun Line.written(script: Script) = if (script == Script.NASTALIQ) ur else hi
    /** [text] with [more] as its next sentence. */
    fun add(text: String, more: String) = (if (text.isBlank()) "" else text.trimEnd() + " ") + more + " "

    /** Whom to write to: those written to before, the latest first, then those the learner has met. */
    fun people(journal: MyJournal, people: People): List<String> = (journal.all.map { it.to } + people.all.map { it.who }).distinctBy { it.lowercase() }

    /** What was written, a line at a time and in both scripts, to look words up in and for somebody who reads the other one. The script it wasn't written in is made by rule and from the [dictionary][dict], so a word of it may be off. Empty if it's in neither. */
    fun lines(text: String, dict: Dictionary?): List<Line> {
        val from = script(text) ?: return emptyList()
        return text.lines().filter { it.isNotBlank() }.map { l -> val s = l.trim()
            val hi = if (from == Script.DEVANAGARI) s else ScriptLink.urToHi(s, dict)
            Line(if (from == Script.DEVANAGARI) ScriptLink.hiToUr(s, dict) else s, hi, Roman.of(hi), "") }
    }

    // ---- For a keyboard without the letters: a word typed in Latin letters is offered in the script.
    private val LATIN = Regex("[A-Za-z]+")
    /** The last word of [text] in Latin letters, if it's long enough to look for. */
    fun latin(text: String): String? = LATIN.findAll(text).lastOrNull()?.value?.takeIf { it.length > 1 }
    /** [text] with that word written as [word], and room for the next one if it was the last. */
    fun put(text: String, word: String): String { val at = LATIN.findAll(text).lastOrNull()?.range ?: return text; val rest = text.substring(at.last + 1)
        return text.substring(0, at.first) + word + rest.ifEmpty { " " } }
    /** What [typed] could be in [script], the likeliest first: words that sound like it in the form that does, or else the words for it if it's English. */
    fun spell(typed: String, script: Script, dict: Dictionary, most: Int = 4): List<String> {
        val sound = Dictionary.fold(typed); val hits = dict.search(typed, 40)
        val alike = hits.flatMap { h -> val head = h.found.head
            val forms = (listOf(head.line.hi) + head.parts.flatMap { it.hi }).filter { it.isNotEmpty() }.distinct()
            forms.map { f -> val ro = if (f == head.line.hi) head.line.ro else Roman.of(f); Triple(if (ro.equals(typed, true)) 0 else if (Dictionary.fold(ro) == sound) 1 else 2, f, head) }
                .filter { it.first < 2 || h.gloss == null && h.sure && it.second == head.line.hi }
        }.sortedBy { it.first }
        return alike.map { (_, f, head) -> if (script == Script.DEVANAGARI) f else if (f == head.line.hi && head.line.ur.isNotEmpty()) head.line.ur else ScriptLink.hiToUr(f, dict) }
            .ifEmpty { hits.filter { it.gloss != null && it.sure && !it.found.part.senses.all { s -> s.rude } }.map { it.found.head.line.written(script) } }
            .filter { it.isNotEmpty() }.distinctBy { if (script == Script.DEVANAGARI) Dictionary.hiKey(it).replace("़", "") else Dictionary.urKey(it) }.take(most)
    }
}
