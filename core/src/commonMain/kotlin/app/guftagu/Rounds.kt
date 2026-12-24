package app.guftagu

/** A question that several people answer in the recordings, put as one would ask it. [asked] holds what the speakers themselves were asked. */
data class Prompt(val id: String, val line: Line, val asked: Set<String>)

/** One question and the people who answer it, the easiest first. */
data class Round(val prompt: Prompt, val clips: List<Clip>) {
    /** Its key in the learner's record. */
    val key get() = "round:${prompt.id}"

    /**
     * Up to [most] words that at least two of these people use, those used by most of them first. The commonest [PLAIN] are left out, since everybody says them everywhere,
     * and so are the question's own and those that aren't in [common], which may be slips of the transcript.
     */
    fun shared(common: Map<String, Int>, most: Int = 6): List<Line> {
        val asked = Content.words(prompt.line.ur).toSet()
        val said = clips.map { c -> c.segments.flatMap { s -> Content.words(s.line.ur).map { it to s.line } }.filter { (w, _) -> w.length > 2 && w !in asked && (common[w] ?: -1) >= PLAIN }.toMap() }
        return said.flatMap { it.keys }.groupingBy { it }.eachCount().filter { it.value > 1 }.entries.sortedWith(compareBy({ -it.value }, { common.getValue(it.key) }))
            .mapNotNull { (w, _) -> said.firstNotNullOf { it[w] }.let { l -> Examples.spot(l.ur, w)?.let { Follow.cut(l, it) } } }.take(most)
    }
}

private const val PLAIN = 350

/** Listening to several people on one thing, and then answering it oneself. */
object Rounds {
    const val FEWEST = 3
    const val MOST = 5
    /** Days before a round comes back, and between one and the next. */
    const val REST = 60
    const val APART = 2

    fun key(ur: String) = Content.words(ur).joinToString("")

    /**
     * What can be played now: questions with at least [FEWEST] answers the learner would manage. A recording doesn't say who is speaking, so two people from one place, of one sex and age,
     * may be the same person, and only one of them is taken.
     */
    fun all(content: Content, library: List<Clip>, aim: Aim): List<Round> {
        val by = content.prompts.flatMap { p -> p.asked.map { it to p } }.toMap()
        return library.filter { !it.held && it.ask != null && it.roles.isEmpty() && it.seconds >= Content.SHORT && aim.suits(it) }.groupBy { by[key(it.ask!!.ur)] }.mapNotNull { (p, l) ->
            if (p == null) return@mapNotNull null
            val best = l.groupBy { it.sub to it.who }.values.map { g -> g.minBy(aim::miss) }.sortedBy(aim::miss).take(MOST)
            if (best.size < FEWEST) null else Round(p, best.sortedBy { it.need(aim.common).toFloat() / aim.words + it.seconds / aim.seconds })
        }.sortedBy { r -> r.clips.sumOf { aim.miss(it).toDouble() } / r.clips.size }
    }

    /** The one for Today: every other day at most, one they haven't played or not for long. [liked] themes come first. Null on their first day, which is full enough. */
    fun today(rounds: List<Round>, store: Store): Round? {
        val day = store.day(); val last = store.finished.filterKeys { it.startsWith("round:") }
        rounds.find { last[it.key] == day }?.let { return it }
        if (store.finished.none { it.key.startsWith("clip:") && it.value < day } || last.values.any { day - it < APART }) return null
        val liked = store.settings.interests.flatMap { Course.INTERESTS[it].orEmpty() }.toSet()
        val open = rounds.filter { r -> last[r.key]?.let { day - it >= REST } != false }
        return open.minWithOrNull(compareBy({ it.key in last }, { r -> r.clips.none { c -> c.about.any { it in liked } } }))
    }
}
