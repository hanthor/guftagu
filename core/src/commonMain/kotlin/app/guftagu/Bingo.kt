package app.guftagu

import kotlin.random.Random

/**
 * Number bingo for two or more, as docs/spec/phase-1.md sets out under P1-09. Numbers up to [top] are called, and whoever has one marks it. The first with a full card wins.
 * With [players], everyone has a card on the screen, and a number that somebody missed is called again later. With none, they write their own cards from the [pool].
 * The same [seed] and moves always give the same game, so a page can be closed and opened again.
 */
class Bingo(val top: Int, val players: Int, seed: Int) {
    private val luck = Random(seed)
    /** How many numbers there are on a card. */
    val size = if (top <= SMALL) 4 else 9
    private val drawn = (1..top).shuffled(luck)
    /** How many numbers the cards are made from. Each shares about half of its own with others, so that players race but don't have the same card. */
    private val dealt = if (players == 0) 0 else minOf(top, size * players * 4 / 5)
    /** Every number that is called. One or two may be on nobody's card. */
    val pool: List<Int> = drawn.take(if (players == 0) size * 2 else dealt + 2).sorted()
    /** In order of size, so that looking for a number takes no longer than hearing it. */
    val cards: List<List<Int>> = List(players) { i -> List(size) { drawn[(i * (dealt / players) + it) % dealt] }.sorted() }
    private val marked = MutableList(players) { emptySet<Int>() }
    /** What each player has marked. */
    val marks: List<Set<Int>> get() = marked
    private val waiting = pool.shuffled(luck).toMutableList()
    private val before = mutableListOf<Int>()
    /** What has been called up to now, the last one first. */
    val past: List<Int> get() = before.asReversed()
    /** The number to listen for. Null once every number has been called for cards on paper. */
    var called: Int? = waiting.removeAt(0); private set
    /** Who filled their card first, or null. */
    var winner: Int? = null; private set

    /** Takes in a tap by [player] on [number], and says whether it was the one that was called. */
    fun tap(player: Int, number: Int): Boolean {
        if (winner != null || number != called || number !in cards[player]) return false
        marked[player] += number
        if (marks[player].size == size) winner = player
        return true
    }

    fun next() {
        if (winner != null) return
        val last = called ?: return
        if (last !in before) before += last
        if (waiting.isEmpty()) waiting += cards.flatMapIndexed { i, c -> c - marks[i] }.distinct().shuffled(luck).sortedBy { it == last }
        called = waiting.removeFirstOrNull()
    }

    fun keep(store: Store) { store.finish(KEY); store.finish(TOGETHER) }

    companion object {
        const val KEY = "bingo"
        private const val SMALL = 10
        /** What the numbers can go up to. */
        val TOPS = listOf(SMALL, 20, 100)
        const val MOST_PLAYERS = 4

        /** [moves] has "0-47" for the first player's tap on 47, and "+" for the next number. */
        fun replay(top: Int, players: Int, seed: Int, moves: String) = Bingo(top, players, seed).also { b ->
            moves.split(' ').filter { it.isNotEmpty() }.forEach { m -> if (m == "+") b.next() else m.split('-').let { (p, n) -> b.tap(p.toInt(), n.toInt()) } }
        }
    }
}
