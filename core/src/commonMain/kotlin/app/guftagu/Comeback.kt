package app.guftagu

/** How far somebody who came back has got: they started again on [day] from [level], and are at session [at], of which they [did] these and opened one last. After the last session [at] is one more than [Comeback.COUNT]. */
data class Restart(val day: Long, val level: Int, val at: Int = 1, val did: Set<String> = emptySet(), val opened: String = "") { val over get() = at > Comeback.COUNT }

/** One thing to do in such a session. [id] is what it is called in comeback.txt. [page] opens it in the app and [web] on the web. */
class Again(val id: String, val stage: Stage, val title: String, val sub: String, val picture: String, val page: String, val web: String)

/**
 * For somebody who comes back after a long break, as docs/spec/phase-6.md sets it out under P6-04: what they can still follow, which level to start from, and six sessions to get going again.
 *
 * They say what they can still follow, and the checks of [LevelCheck] go up or down from there. Nothing moves until they say so, and nothing they did before is lost.
 * Nothing here goes by the calendar after that: the next session waits for as long as it has to.
 */
object Comeback {
    const val PAGE = "comeback"
    const val TITLE = "Coming back after a break"
    const val SUB = "See what you can still follow, then six sessions to get going again"
    /** The file in core/src/texts, which the web version fetches when the page opens. */
    const val TEXTS = "comeback.txt"
    const val COUNT = 6
    /** Days without any practice that make a long break. */
    const val AWAY = 30
    /** Days of practice before it. With fewer, somebody has hardly begun, and has nothing to come back to. */
    const val HAD = 5
    /** For how many days after they're back Today asks about it, unless they answer. */
    const val ASKS = 14
    private const val SHELF = "shelf"

    // ---- Who has come back, and where they start.
    /** The last day before the last long break, if they're just back from it. */
    private fun before(store: Store): Long? {
        val today = store.day(); val active = store.days.filter { it.value.active && it.key <= today }.keys.sorted(); val all = active + today
        val at = (1..all.lastIndex).lastOrNull { all[it] - all[it - 1] >= AWAY } ?: return null
        return all[at - 1].takeIf { at >= HAD && today - all[at] < ASKS }
    }
    /** Whether Today should ask what they can still follow. An answer holds until the next long break, whether or not they practised after it. */
    fun due(store: Store): Boolean {
        val before = before(store) ?: return false; val answered = maxOf(store.restart?.day ?: -1, store.passed[PAGE] ?: -1)
        return answered <= before || store.day() - answered >= AWAY
    }
    /** They'd rather just go on. The page stays where it is. */
    fun later(store: Store) = store.pass(PAGE)

    /** The checks for somebody who says they can still follow what [level] is about. They go on until they settle it, and may lead to the last level, as the check for it is the one for moving up to it. */
    fun checks(level: Int) = PlacementSession(level, LevelCheck.LAST + 1, LevelCheck.LAST)
    /** Starts again at [level], with six sessions. Nothing done before is lost, and for a week nobody asks whether they're ready for the next level because of it. */
    fun start(store: Store, level: Int) {
        val l = level.coerceIn(1, 6); store.update { it.withPhase(l, pinned = false).copy(placed = true) }
        if (l < 6) PhaseEngine.snooze(store, l + 1); store.restart(Restart(store.day(), l))
    }

    // ---- The six sessions.
    private val TEXT by lazy { HeldTexts(TEXTS) }
    /** The stage of each place in a line. */
    private val STAGES = listOf(Stage.REMEMBER, Stage.TAKE_IN, Stage.USE)
    /** What session [n] at [level] could hold, the best first in each of its places. */
    internal fun plan(level: Int, n: Int): List<List<String>> = TEXT.of("level ${level.coerceIn(1, LevelCheck.LAST)}")[n - 1].map { it.split(' ') }

    /** Whether there is something behind them for [page] to bring back. */
    private fun ready(page: String, content: Content, store: Store) = when (page) {
        Refresh.KEY, YesNo.KEY, Sayable.PAGE -> PictureBook.items(content, store).size >= Refresh.FEWEST
        Snags.KEY -> store.snags.isNotEmpty()
        SHELF -> store.finished.keys.count { it.startsWith("clip:") || it.startsWith("book:") } >= Shelf.FEWEST
        else -> true
    }
    /** [id] as it is offered, or null where it doesn't suit. What is [old] was done or opened already. */
    private fun find(id: String, stage: Stage, tally: Tally, web: Boolean, old: Boolean = false): Again? {
        val set = tally.store.settings
        if (id == SHELF) return Again(id, stage, Shelf.NAME, "What you've already worked through, one after another", "ear", SHELF, "/shelf").takeIf { old || ready(SHELF, tally.content, tally.store) }
        val x = Road.ALL.find { "${it.entry}:${it.start}" == id } ?: return null
        if (x.helper && set.alone || x.speaks && set.listenOnly || web && !x.onWeb || !old && !ready(x.start, tally.content, tally.store)) return null
        return Again(id, stage, x.title, x.sub, x.picture, x.page(tally), x.web(tally))
    }
    /** What to do in the session they're at: something to remember, to take in and to use. What is done stays as it was done, even if something else would suit by now. */
    fun parts(run: Restart, tally: Tally, web: Boolean = false): List<Again> =
        if (run.over) emptyList() else plan(run.level, run.at).mapIndexedNotNull { i, all ->
            val kept = all.find { it in run.did || it == run.opened }
            kept?.let { find(it, STAGES[i], tally, web, old = true) } ?: all.firstNotNullOfOrNull { find(it, STAGES[i], tally, web) }
        }

    /** What a page finishes, where that isn't called like the page. */
    private val FINISHES = mapOf(
        "watching" to listOf("watch"), "part:books" to listOf("book"), "part:stories" to listOf("story"), "part:voices" to listOf("clip"), "part:world" to listOf("show"), "part:talks" to listOf("talk"),
        "strips" to listOf("strip"), "routines" to listOf("make", "chai"), "roles" to listOf(RolePlay.KIND), "silents" to listOf("silent"), "things" to listOf("topic"), "forms" to listOf("form"), "acts" to listOf("act"), "stories3" to listOf("tell"),
        Events.PAGE to listOf("interview"), Familiar.PAGE to listOf("interview"), "interviews" to listOf("interview"), Swaps.PAGE to listOf(Swaps.ONE), Ways.PAGE to listOf(Ways.ONE), "asking" to listOf(ASKED), Unseen.KIND to listOf(Unseen.KIND, Unseen.FIRST),
    )
    private fun finished(id: String, store: Store): Boolean { val page = if (id == SHELF) SHELF else id.substringAfter(':')
        return (FINISHES[page] ?: listOf(page)).any { name -> store.finished.any { (k, d) -> d == store.day() && (k == name || k.startsWith("$name:")) } } }

    fun open(id: String, store: Store) { store.restart?.let { store.restart(it.copy(opened = id)) } }
    /** Back from what was opened: it counts if something of its kind was finished today. */
    fun returned(tally: Tally, web: Boolean = false) { val id = tally.store.restart?.opened?.ifEmpty { null } ?: return; if (finished(id, tally.store)) did(id, tally, web) }
    /** [id] is done. The last one ends the session. */
    fun did(id: String, tally: Tally, web: Boolean = false) {
        val r = tally.store.restart?.takeIf { !it.over } ?: return; val now = r.copy(did = r.did + id, opened = if (r.opened == id) "" else r.opened)
        tally.store.restart(now); if (parts(now, tally, web).all { it.id in now.did }) end(tally.store)
    }
    /** On to the next session. What was left out isn't missed. */
    fun end(store: Store) { val r = store.restart?.takeIf { !it.over } ?: return; store.restart(Restart(r.day, r.level, r.at + 1)); store.finish(PAGE) }
}
