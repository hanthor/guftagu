package app.guftagu

/** Places someone who arrives knowing some of the language, by the checks in [LevelCheck] that learners take on the way up. Never writes to [Store.finished] or [Store.heard]. */
object PlacementCheck {
    /** Pictures to point at for each of the first two levels: half as many as in the check for moving up. */
    const val ROUNDS = 5

    /** Starts at [placedPhase]. Level 6 is earned or chosen by hand, never given here. */
    fun apply(store: Store, placedPhase: Int) {
        val target = placedPhase.coerceIn(1, LevelCheck.LAST)
        store.update { it.withPhase(target, pinned = false).copy(placed = true) }
    }
}

/** At most three checks, starting with the one for the level the learner says is theirs: up while they pass, down while they don't, and done once it turns. */
class PlacementSession(startCanDo: Int) {
    private val results = mutableListOf<Pair<Int, Boolean>>()
    /** How many checks they have done. */
    val done get() = results.size
    val startCanDo: Int = startCanDo.coerceIn(1, 6)
    /** The level now being tried for, or null at the end. Its check is the one for leaving the level below. */
    var current: Int? = this.startCanDo.coerceIn(2, LevelCheck.LAST)
        private set

    fun record(passed: Boolean): Int? {
        val level = current ?: return null
        results += level to passed
        val next = if (passed) level + 1 else level - 1
        current = next.takeIf { results.size < MOST && it in 2..LevelCheck.LAST && results.none { r -> r.first == it } }
        return current
    }

    /** The highest level whose check they passed, or the first. */
    fun placedPhase(): Int = if (results.isEmpty()) startCanDo.coerceIn(1, LevelCheck.LAST) else results.filter { it.second }.maxOfOrNull { it.first } ?: 1

    companion object { const val MOST = 3 }
}
