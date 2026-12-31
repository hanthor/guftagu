package app.guftagu

import kotlin.random.Random

/**
 * What the big review asks and in which order, as docs/spec/phase-1.md sets out under P1-14: every picture the learner has met, in packs, in routines, on boards or with a helper,
 * the longest unheard first. The pictures to choose from are always of one pack or routine, so that what is heard is told apart from what is most like it.
 */
class Refresh(content: Content) {
    private val deeds = content.routines.map { PictureBook.deeds(it) }
    /** For each picture, all that belong with it. A picture that has a name in a pack is asked for by that name. */
    private val home = (deeds + content.pointing.map { it.items }).flatMap { g -> g.map { it.picture to g } }.toMap()
    private val commands = deeds.flatten().map { it.picture }.toSet() - content.pointing.flatMap { p -> p.items.map { it.picture } }.toSet()

    /** What is said for [i]. A command is only ever said as it is. */
    fun ask(i: PointItem, turn: Int) = if (i.picture in commands) i.name() else i.ask(turn)

    /** What [i] is to be told apart from: the two known ones most like it, others that are known, and then the rest of its pack. Nothing is there that its name fits as well. */
    fun beside(i: PointItem, known: Set<String>, luck: Random): List<PointItem> {
        val pack = home[i.picture].orEmpty().filter { it.picture != i.picture && !it.clashes(i) }.distinctBy { it.picture }.shuffled(luck)
        val from = pack.filterNot { YesNo.fits(i, it) }.ifEmpty { pack }
        val near = from.filter { it.picture in known && it.near(i) > 0 }.sortedByDescending { it.near(i) }.take(LIKE)
        return (near + (from - near.toSet()).sortedBy { it.picture !in known }).take(PointRun.WIDEST - 1)
    }

    companion object {
        const val KEY = "refresh"
        /** The same review for two players: "refresh:two". */
        const val TWO = "two"
        /** Fewer pictures than this, and there is nothing to review yet. */
        const val FEWEST = 6
        /** How many come before the ones heard after them. Within these the order is left to luck, so that a pack doesn't come back in one piece. */
        const val SITTING = 20
        private const val LIKE = 2
        /** After this many days without being heard, a picture is worth hearing again. */
        private const val REST = 7

        /** The day each picture was last named or asked for. What was finished counts too, since the days of single pictures weren't always kept. */
        fun heard(content: Content, store: Store): Map<String, Long> {
            val all = HashMap(store.named)
            fun add(key: String, items: List<PointItem>) { store.finished[key]?.let { d -> items.forEach { all[it.picture] = maxOf(all[it.picture] ?: d, d) } } }
            content.pointing.forEach { add(it.key, it.items) }; content.routines.forEach { add(it.key, PictureBook.deeds(it)) }
            return all
        }

        /** Everything met so far, the longest unheard first. What nobody knows the day of comes before all others. */
        fun order(content: Content, store: Store, seed: Int): List<PointItem> {
            val luck = Random(seed); val heard = heard(content, store)
            return PictureBook.items(content, store).shuffled(luck).sortedBy { heard[it.picture] ?: 0L }.chunked(SITTING).flatMap { it.shuffled(luck) }
        }

        /** It joins the day once there is a sitting of pictures that haven't been heard for a week. */
        fun due(content: Content, store: Store, today: Long): Boolean {
            if (store.pictures.isEmpty()) return false
            val heard = heard(content, store); return PictureBook.items(content, store).count { today - (heard[it.picture] ?: 0L) >= REST } >= SITTING
        }

        /** Keeps one answer at once, so that a review can be left at any time and goes on from there. In a game nobody can tell whose answer it was, so it says nothing about what the learner knows. */
        fun keep(store: Store, common: Map<String, Int>, words: Int, answer: Answered, alone: Boolean) {
            store.hear(answer.item.picture); if (!alone) return
            if (answer.right) Lexicon.followed(store, common, listOf(answer.item.line), 0.35f) else Lexicon.stopped(store, common, listOf(answer.item.line), words, 0.35f)
        }
    }
}

/** What to find now on the [board]. */
data class RefreshStep(val item: PointItem, val say: Line, val board: List<PointItem>)
/** How the first try at a picture went. */
data class Answered(val item: PointItem, val right: Boolean)

/**
 * One review by ear, alone or as a game for two. A picture that isn't found is shown and named, and comes back a little later, twice at most.
 * In a game both players have the same pictures and hear the same voice. The first to tap the right one wins it, a wrong tap leaves it to the other, and the first with [WIN] pictures wins.
 * The same [order], [seed] and moves always give the same review, so a page can be closed and opened again.
 */
class RefreshRun(private val rules: Refresh, val order: List<PointItem>, seed: Int, val players: Int = 1) {
    private val luck = Random(seed)
    private val names = order.map { it.picture }.toSet()
    private val queue = ArrayDeque(order)
    private val back = mutableMapOf<PointItem, Int>()
    private val out = mutableSetOf<Int>()
    private val won = MutableList(players) { 0 }
    private val rightly = mutableListOf<PointItem>()
    private val wrongly = mutableListOf<PointItem>()

    /** What to find, or null at the end. */
    var step: RefreshStep? = null; private set
    /** Whether nobody found it, and it is being shown. */
    var telling = false; private set
    /** Who has just found it, in a game, until it goes on. */
    var finder: Int? = null; private set
    /** The answer that the last move gave, if it was the first about its picture. */
    var answered: Answered? = null; private set
    init { if (queue.isNotEmpty()) ask() }

    /** What was found the first time, and what wasn't. */
    val known: List<PointItem> get() = rightly
    val missed: List<PointItem> get() = wrongly
    /** How many haven't been asked for yet. */
    val left get() = order.size - rightly.size - wrongly.size
    /** How many pictures each player has won, and who can't try again until the next one. */
    val scores: List<Int> get() = won
    val waiting: Set<Int> get() = out
    /** Who has won the game, once it's over, or null if nobody has more than the other. */
    val winner: Int? get() = if (step != null || players < 2 || won.distinct().size == 1) null else won.indexOf(won.max())
    /** From 0 to 1. */
    val progress get() = if (step == null) 1f else maxOf(1 - queue.toSet().size / order.size.toFloat(), if (players > 1) won.max() / WIN.toFloat() else 0f)

    /** Takes in a tap by [player]. While a picture is being shown to someone alone, only that one does anything. */
    fun tap(player: Int, picture: String) {
        answered = null; val s = step ?: return
        if (telling) { if (players == 1 && picture == s.item.picture) next(); return }
        if (finder != null || player in out || s.board.none { it.picture == picture }) return
        if (picture != s.item.picture) { out += player; if (out.size == players) show(); return }
        first(true); if (players == 1) next() else { won[player]++; finder = player }
    }
    /** Nobody knows which it is. */
    fun giveUp() { answered = null; if (step != null && !telling && finder == null) show() }
    /** Goes on to the next one, in a game. */
    fun goOn() { answered = null; if (telling || finder != null) next() }

    private fun first(right: Boolean) { val i = step!!.item; if (i in rightly || i in wrongly) return; (if (right) rightly else wrongly) += i; answered = Answered(i, right) }
    private fun show() {
        first(false); val i = step!!.item; telling = true; step = step!!.copy(say = i.name(1))
        val times = back[i] ?: 0; if (times < BACK) { back[i] = times + 1; queue.add(minOf(queue.size, 1 + LATER), i) }
    }
    private fun next() { queue.removeFirst(); telling = false; finder = null; out.clear(); if (queue.isEmpty() || players > 1 && won.max() >= WIN) step = null else ask() }
    private fun ask() { val i = queue.first(); step = RefreshStep(i, rules.ask(i, luck.nextInt(PointItem.WAYS)), (rules.beside(i, names, luck) + i).shuffled(luck)) }

    companion object {
        /** Pictures it takes to win a game. */
        const val WIN = 10
        /** How often a missed picture comes back, and after how many others. */
        private const val BACK = 2
        private const val LATER = 4
        const val GIVE_UP = "?"
        const val ON = "+"

        /** [moves] has "0-cat" for the first player's tap on the cat, [GIVE_UP] and [ON]. */
        fun replay(rules: Refresh, order: List<PointItem>, seed: Int, players: Int, moves: String) = RefreshRun(rules, order, seed, players).also { r ->
            moves.split(' ').filter { it.isNotEmpty() }.forEach { m -> when (m) { GIVE_UP -> r.giveUp(); ON -> r.goOn(); else -> r.tap(m.substringBefore('-').toInt(), m.substringAfter('-')) } }
        }
    }
}
