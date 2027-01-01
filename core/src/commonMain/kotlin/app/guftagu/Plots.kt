package app.guftagu

/** What happens in one story, in [parts] to read on different days. */
class Plot(val id: String, val parts: List<String>) {
    /** What is finished once the whole plot has been read. */
    val key get() = "${Plots.KIND}:$id"
    /** What is finished once part [n] has been read, from 0. Today asks for a part by this name too. */
    fun key(n: Int) = "$key:$n"
}

/**
 * Knowing the plot before hearing the story (docs/spec/phase-3.md, P3-10). People here grew up with these stories and the learner didn't, so the learner reads what happens first, in English, a part a day.
 * The plots are in core/src/texts/plots.txt. The familiar stories have none, because their plots are known already.
 * It is a page for whoever likes it: a story can always be heard without, and the next part read at once.
 */
object Plots {
    const val PAGE = "plots"; const val KIND = "plot"
    /** Days from hearing one story to Today's suggesting the plot of another. */
    const val REST = 3
    /** Days for which Today keeps a story back while its plot is being read. After that it was given up. */
    const val HELD = 14
    private val file by lazy { HeldTexts("plots.txt") }
    private val all by lazy { file.all(KIND).associate { (id, parts) -> id to Plot(id, parts.map { it.single() }) } }
    fun find(id: String): Plot? = all[id]
    /** Plots are in English, so there are none for someone who wants to see no English. */
    fun on(set: Settings) = !set.urduOnly
    /** The stories whose plot isn't known already, in the order of the Library. */
    fun stories(content: Content) = content.stories + content.tales

    /** Where a learner is with a plot: a part to [READ], [WAIT] for tomorrow's part, all read and to [SLEEP] on, ready to [HEAR] the story, or the story [HEARD] since. */
    enum class Step { READ, WAIT, SLEEP, HEAR, HEARD }

    /** How many parts of it have been read. */
    fun read(p: Plot, store: Store) = p.parts.indices.takeWhile { p.key(it) in store.finished }.size
    fun step(p: Plot, store: Store): Step {
        val n = read(p, store); val today = store.day(); val last = if (n == 0) null else store.finished.getValue(p.key(n - 1))
        return when {
            n < p.parts.size -> if (last == null || last < today) Step.READ else Step.WAIT
            heard(p.id, last!!, store) -> Step.HEARD
            last < today -> Step.HEAR
            else -> Step.SLEEP
        }
    }
    /** The next part has been read. What was read before keeps its day. */
    fun finish(p: Plot, store: Store) {
        val n = read(p, store); if (n == p.parts.size) return
        store.finish(p.key(n)); if (n == p.parts.lastIndex) store.finish(p.key)
    }
    /** Whether the learner has read all of it. */
    fun known(id: String, store: Store) = "$KIND:$id" in store.finished
    private fun heard(id: String, since: Long, store: Store) = (store.finished["story:$id"] ?: -1L) >= since
    /** Each story of which some of the plot was read, with the day of the last part. The plots themselves needn't be here. */
    private fun begun(store: Store): Map<String, Long> = HashMap<String, Long>().apply { store.finished.forEach { (k, d) -> if (k.startsWith("$KIND:")) k.split(':')[1].let { put(it, maxOf(this[it] ?: d, d)) } } }
    /** Those that haven't been heard since. */
    private fun open(store: Store) = begun(store).filter { (id, d) -> !heard(id, d, store) }
    /** Whether something begun on another day goes on today: the next part, or the story itself. */
    fun waiting(store: Store) = on(store.settings) && open(store).values.any { it < store.day() }

    /** The stories to choose from: those being read, then the ones not heard yet, those that suit how the learner speaks first, and then the rest. */
    fun order(content: Content, store: Store): List<Story> {
        val open = open(store); val stop = store.settings.effectiveSpectrum
        return stories(content).sortedBy { s -> when { s.id in open -> 0; "story:${s.id}" in store.finished -> 3; stop in Curriculum.storyRegister(s, content.metadata) -> 1; else -> 2 } }
    }

    /** The part that Today asks for, by [Plot.key]: the next one of a plot begun on another day, or else, if [begin] and nothing is open, the first of a new one from [pool]. */
    fun next(pool: List<Story>, store: Store, begin: Boolean, skip: (String) -> Boolean = { false }): String? {
        if (!on(store.settings)) return null
        val today = store.day(); fun Plot.now() = key(minOf(read(this, store), parts.lastIndex))
        val open = open(store).filter { (_, d) -> today - d < HELD }.entries.sortedByDescending { it.value }.mapNotNull { find(it.key) }.filter { !skip(it.now()) }
        open.firstOrNull { step(it, store) == Step.READ }?.let { return it.now() }
        if (!begin || open.isNotEmpty()) return null
        if (begun(store).keys.any { id -> store.finished["story:$id"]?.let { today - it < REST } == true }) return null
        return pool.firstNotNullOfOrNull { s -> find(s.id)?.takeIf { "story:${s.id}" !in store.finished && it.key(0) !in store.finished && !skip(it.key(0)) } }?.key(0)
    }
    /** The story that Today should offer because its plot was known by another day, or null. */
    fun ready(store: Store, skip: (String) -> Boolean = { false }): String? = if (!on(store.settings)) null else
        open(store).entries.filter { (id, d) -> known(id, store) && d < store.day() && store.day() - d < HELD && !skip("story:$id") }.maxByOrNull { it.value }?.key
    /** Whether Today keeps story [id] back, because its plot is still being read. */
    fun holds(id: String, store: Store) = on(store.settings) && open(store)[id]?.let { d -> store.day() - d < HELD && (!known(id, store) || d == store.day()) } == true
}
