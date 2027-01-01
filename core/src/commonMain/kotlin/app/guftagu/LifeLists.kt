package app.guftagu

/** A way in which things belong together: what it's called, and an [example] of it. */
data class Tie(val id: String, val label: String, val example: String)

/** Something on a list, in the learner's own words. [by] is which of [LifeList.asked] said it, and 0 whoever brought it up. */
data class LifeItem(val text: String, val by: Int = 0)

/** What can still be done for a list, in this order. */
enum class ListStep(val title: String) { MORE("Ask what else there is"), OTHERS("Ask other people"), NAME("Ask what it's called") }

/**
 * Things that belong together in the lives of people the learner knows, as those people see it. [id] is when it was begun. [about] is what the learner calls it until they know better, and [tie] how the things on it belong together, by its id.
 * [asked] are the people who were asked for more, in words that don't name them. [names] is what people call all of it, the one chosen first, and [nameless] is set when they say that there is no word for it.
 * [story] is the recording it was heard in, at [at] seconds, or "".
 */
data class LifeList(val id: Long, val about: String, val tie: String, val items: List<LifeItem> = emptyList(), val asked: List<String> = emptyList(), val names: List<String> = emptyList(), val nameless: Boolean = false, val story: String = "", val at: Float = 0f) {
    val title get() = names.firstOrNull() ?: about
    /** How many people had a part in it, whoever brought it up among them. */
    val people get() = asked.size + 1
    fun did(step: ListStep) = when (step) { ListStep.MORE -> items.size >= LifeLists.ENOUGH; ListStep.OTHERS -> people >= LifeLists.PEOPLE; ListStep.NAME -> nameless || names.isNotEmpty() }
    /** What to do next, or null when all of it is done. More can always be added. */
    val next get() = ListStep.entries.firstOrNull { !did(it) }
    /** How much is in it, to tell which of two copies got further. */
    val reach get() = items.size + asked.size + names.size + if (nameless) 1 else 0

    /** With [text] on it, said by person [by]. The same thing isn't put down twice. */
    fun add(text: String, by: Int): LifeList { val t = text.trim().take(LifeLists.LETTERS)
        return if (t.isEmpty() || items.size >= LifeLists.MOST || items.any { it.text.equals(t, ignoreCase = true) }) this else copy(items = items + LifeItem(t, by.coerceIn(0, asked.size))) }
    fun drop(n: Int) = copy(items = items.filterIndexed { i, _ -> i != n })
    /** Item [n] one place nearer to the beginning, for what goes in order. */
    fun earlier(n: Int) = if (n !in 1..items.lastIndex) this else copy(items = items.toMutableList().apply { add(n - 1, removeAt(n)) })
    /** Somebody else is being asked. Two people may be called the same: two neighbours are still two people. */
    fun ask(who: String): LifeList { val w = who.trim().take(LifeLists.LETTERS); return if (w.isEmpty() || asked.size >= LifeLists.MOST) this else copy(asked = asked + w) }
    /** Person [by] wasn't asked after all. What they said stays, as if it had been there from the beginning. */
    fun unask(by: Int) = if (by !in 1..asked.size) this else copy(asked = asked.filterIndexed { i, _ -> i != by - 1 }, items = items.map { it.copy(by = if (it.by == by) 0 else if (it.by > by) it.by - 1 else it.by) })
    /** People call it [text]. The first name stays the title until another is chosen. */
    fun name(text: String): LifeList { val t = text.trim().take(LifeLists.LETTERS); return if (t.isEmpty() || names.any { it.equals(t, ignoreCase = true) }) this else copy(names = names + t, nameless = false) }
    fun choose(name: String) = if (name !in names) this else copy(names = listOf(name) + (names - name))
    fun unname(name: String) = copy(names = names - name)
}

/** Where a list comes from: a recording and the place in it, and what it was about, if the learner has noted that. */
data class ListSource(val story: String, val at: Float, val about: String)

/** Lists that show how people divide up their life: begun from something heard, filled in with one person after another, and at last given the name they have for it. */
object LifeLists {
    /** The page with every list and a place to begin one. After a ":" it may say what was heard, as [heard] and [line] write it. */
    const val PAGE = "lifelists"
    /** The page with one list, by its id. */
    const val ONE = "lifelist"
    /** The file in core/src/texts, which the web version fetches when a page opens. */
    const val TEXTS = "lifelists.txt"
    const val LETTERS = 80
    const val MOST = 60
    /** How many things make a list worth showing to somebody else, and how many people make one that isn't only one person's view. */
    const val ENOUGH = 4
    const val PEOPLE = 3
    private const val LINE = "line:"
    private val texts by lazy { HeldTexts(TEXTS) }

    val ties: List<Tie> by lazy { texts.of("ties").map { Tie(it[0], it[1], it[2]) } }
    fun tie(id: String) = ties.find { it.id == id } ?: ties.first()
    /** Whether the order on such a list means something. */
    fun ordered(l: LifeList) = l.tie == "step"

    private fun lines(part: String) = texts.of(part).map { it.line(0) }
    /** What to ask person [by] for more: whoever brought it up, or somebody who hears the list for the first time. */
    fun more(l: LifeList, by: Int): List<Line> = lines(if (by == 0) "first" else "again") + lines("more ${tie(l.tie).id}")
    val name: List<Line> get() = lines("name")
    val differ: List<Line> get() = lines("differ")

    /** A new list, or null if nothing says what it is of. */
    fun begin(about: String, tie: String, now: Long, all: Collection<LifeList>, source: ListSource? = null): LifeList? {
        val t = about.trim().take(LETTERS); if (t.isEmpty()) return null
        return LifeList(generateSequence(now) { it + 1 }.first { n -> all.none { it.id == n } }, t, tie, story = source?.story.orEmpty(), at = source?.at ?: 0f)
    }
    /** What opens [PAGE] to begin a list from the place [at] in [recording], or from a line of [AskMore] by its key. */
    fun heard(recording: String, at: Float) = "$recording@${(at * 10).toInt()}"
    fun line(key: String) = LINE + key
    /** And back again. Null if it says nothing, or the line is gone. */
    fun source(arg: String, lives: Map<Int, LifeTalk>): ListSource? = when {
        arg.startsWith(LINE) -> AskMore.find(arg.removePrefix(LINE), lives) { true }?.let { l -> ListSource(l.from.takeIf { it != LifeTalk.ELSEWHERE && l.moment.placed }.orEmpty(), l.moment.at.coerceAtLeast(0f), l.moment.note.trim().take(LETTERS)) }
        '@' in arg -> arg.substringAfterLast('@').toIntOrNull()?.takeIf { it >= 0 }?.let { ListSource(arg.substringBeforeLast('@'), it / 10f, "") }
        else -> null
    }
    /** What to play of a recording [seconds] long to hear it mentioned. */
    fun span(l: LifeList, seconds: Float) = (l.at - LifeTalk.BEFORE).coerceAtLeast(0f) to (l.at + LifeTalk.AFTER).coerceAtMost(seconds)
    /** What to go on with first: the latest begun leading, and at the end what is done. */
    fun order(all: Collection<LifeList>) = all.sortedByDescending { it.id }.sortedBy { it.next == null }
}
