package app.guftagu

import kotlin.random.Random

/** Something on a stall. [form] is 0 for a masculine name, 1 for a feminine one and 2 for several things. Prices go in steps of [step], and what is asked lies between [low] and [high]. */
data class Good(val picture: String, val form: Int, val low: Int, val high: Int, val step: Int, val name: Line)
data class Stall(val id: String, val picture: String, val name: Line, val goods: List<Good>)

/** Money, as pieces that each have a value: notes and one coin, in drawings of our own. */
object Money {
    val PIECES = listOf(500, 100, 50, 20, 10, 5)
    fun picture(piece: Int) = if (piece < 10) "coin_$piece" else "note_$piece"
    /** [sum] in as few pieces as can be. */
    fun of(sum: Int): List<Int> { var left = sum; return PIECES.flatMap { p -> List(left / p) { p }.also { left %= p } } }
    /** Every sum that can be laid down exactly with some of [pieces]. */
    fun sums(pieces: List<Int>): Set<Int> = pieces.fold(setOf(0)) { all, p -> all + all.map { it + p } }
    /** Whether [paid] is enough for [price] and no piece of it could have stayed in the purse. */
    fun check(paid: List<Int>, price: Int) = when { paid.sum() < price -> Paid.LITTLE; paid.any { paid.sum() - it >= price } -> Paid.MUCH; else -> Paid.RIGHT }
    /** Money that covers [price] but can't make it exactly wherever that can be helped, so that there is change to count. */
    fun purse(price: Int, luck: Random): List<Int> {
        val all = if (price < 100) mutableListOf(100) else MutableList(price / 500 + 1) { 500 }
        val small = listOf(50, 20, 20, 10, 10, 5) + if (price < 100) emptyList() else listOf(100, 100, 50)
        small.shuffled(luck).forEach { if (price !in sums(all + it)) all += it }
        return all.sortedDescending()
    }
}
enum class Paid { LITTLE, MUCH, RIGHT }

/** What market.txt says: the stalls, and the lines that are said over them. [numbers] is how numbers are said, from numbers.txt. */
class Market(private val numbers: Map<Int, Line>) {
    private val t = HeldTexts(FILE)
    val stalls = t.all("stall").map { (id, rows) -> Stall(id, rows[0][0], rows[0].line(1), rows.drop(1).map { r -> Good(r[0], "mfp".indexOf(r[1]).also { require(it >= 0) { "${r[0]} needs m, f or p" } }, r[2].toInt(), r[3].toInt(), r[4].toInt(), r.line(5)) }) }
    private val said = t.all("say").toMap().mapValues { (_, rows) -> rows.map { it.line(0) } }
    val buyer = t.of("buyer").map { it.line(0) }
    val seller = t.of("seller").map { it.line(0) }
    private val table = t.of("table").map { it.line(0) }
    fun table(what: AtTable) = table[what.ordinal]
    private val sums = t.of("sums").map { it.line(0) }

    /** How [n] is said. The list has each number to a hundred and some beyond; the rest is put together: "three hundred twenty", and "three hundred with a half". English has the figures. */
    fun number(n: Int): Line {
        fun with(l: Line, h: Line) = Line(l.ur.replace("*", h.ur), l.hi.replace("*", h.hi), l.ro.replace("*", h.ro), "$n")
        numbers[n]?.let { return it.copy(en = "$n") }
        val hundreds = numbers.getValue(n / 100); val rest = n % 100
        if (rest == 50) return with(sums[0], hundreds)
        return with(sums[1], hundreds).let { h -> if (rest == 0) h else numbers.getValue(rest).let { r -> Line("${h.ur} ${r.ur}", "${h.hi} ${r.hi}", "${h.ro} ${r.ro}", "$n") } }
    }
    /** How many ways there are to say [what]. */
    fun ways(what: String) = said.getValue(what).size
    /** [what] is said about [good] with the sum [n], in one of the [ways], by a [man] or a woman. */
    fun line(what: String, good: Good, n: Int = 0, way: Int = 0, man: Boolean? = null) = said.getValue(what).let { it[way % it.size] }.let { l -> fill(l, good, n).copy(man = man) }
    /** A line of a card with a sum in it. */
    fun sum(l: Line, n: Int) = fill(l, null, n)
    private fun fill(l: Line, good: Good?, n: Int): Line { val num = if (n > 0) number(n) else null
        fun one(s: String, of: (Line) -> String) = FORMS.replace(s) { it.groupValues[1 + (good?.form ?: 0)] }.let { r -> good?.let { r.replace("@", of(it.name)) } ?: r }.let { r -> num?.let { r.replace("*", of(it)) } ?: r }
        return Line(one(l.ur) { it.ur }, one(l.hi) { it.hi }, one(l.ro) { it.ro }, one(l.en) { it.en }) }

    companion object {
        const val FILE = "market.txt"
        /** The page they are all on. After it come a part and a way of [TradeKind], or [TWO]. */
        const val KEY = "market"
        const val TWO = "two"
        /** How many goods are on a stall at a time. */
        const val SHOWN = 4
        private val FORMS = Regex("\\[([^/\\]]*)/([^/\\]]*)/([^\\]]*)\\]")
        /** What has been done with it: each way of being there alone, and with somebody. */
        fun done(store: Store, id: String) = "$KEY:$id" in store.finished
    }
}

/** What to do with the phone between two people, in the order of market.txt. */
enum class AtTable { PICK, PRICE, PAY, CHANGE, COUNT, NEEDLESS, SHORT }

/** Being at the market alone: buying or selling, by ear or aloud. They come in this order, since both parts are heard before either is said. */
enum class TradeKind(val id: String, val buys: Boolean, val aloud: Boolean, val label: String, val sub: String) {
    BUY_EAR("buy:ear", true, false, "Buy, by ear", "Hear the price, pay, and count your change"),
    SELL_EAR("sell:ear", false, false, "Sell, by ear", "Hear what they want and what they offer, and give change"),
    BUY_SAY("buy:say", true, true, "Buy, aloud", "Ask the price and bargain in your own voice"),
    SELL_SAY("sell:say", false, true, "Sell, aloud", "Name your price, and don't give in too soon");

    companion object {
        /** Those that suit the learner. Whoever only listens for now has nothing to say aloud. */
        fun of(store: Store) = entries.filter { !it.aloud || !store.settings.listenOnly }
        /** What to go on with: the first that isn't done yet, or the first of all. */
        fun next(store: Store) = of(store).let { all -> all.firstOrNull { !Market.done(store, it.id) } ?: all.first() }
    }
}

/** What is asked of the learner at one moment of a deal. */
enum class TradeAsk(val label: String) {
    /** Which thing they want. */ THING("What do they want?"),
    /** What it costs. */ PRICE("How much is it?"),
    /** What the other person offers. */ OFFER("How much do they offer?"),
    /** What is agreed in the end. */ LAST("What is the price now?"),
    /** To pay out of a purse. */ PAY("Pay for it"),
    /** Whether the change is right. */ COUNT("Is your change right?"),
    /** To give change. */ GIVE("Give them their change"),
    /** To say something aloud. */ SAY("Your turn to speak"),
    /** Only to hear how it ends. */ HEAR("It wasn't enough"),
}
/** What the learner is to say aloud, told without giving the words away. */
enum class TradeCue(val text: String) {
    ASK("Ask what it costs."), OFFER("Say it's too expensive, and offer %d."), AGREE("Agree to %d."), PAY("Hand over %d, and say so."), SHORT("Say it's too little. It should be %d."),
    PRICE("Tell them your price: %d."), COUNTER("Say no, and ask for %d."), ACCEPT("Agree to that."), BACK("Give them %d back, and say so."),
}

/** One moment of a deal over [good]. [said] is what is heard in it, and [answer] the sum, the place in [things], or 1 for yes and 0 for no that is right. [money] is the purse, the change that was given, or what the customer paid. [due] is what to pay or to give back. */
class Beat(val ask: TradeAsk, val good: Good, val said: List<Line>, val answer: Int = 0, val prices: List<Int> = emptyList(), val things: List<Good> = emptyList(), val money: List<Int> = emptyList(), val due: Int = 0, val price: Int = 0, val cue: TradeCue? = null)

/**
 * One visit to a stall alone: [DEALS] things bought or sold, each asked for, bargained over, paid, and the change counted. In [TradeKind.aloud] the learner's own lines are theirs to say.
 * The same seed and moves always give the same visit, so a page can be closed and opened again.
 */
class MarketRun(private val market: Market, val kind: TradeKind, seed: Int) {
    private val luck = Random(seed)
    val stall = market.stalls.random(luck)
    val goods = stall.goods.shuffled(luck).take(Market.SHOWN)
    private val left = ArrayDeque(goods.shuffled(luck).take(DEALS))
    /** Which deal has too little change given, if any. */
    private val shortAt = luck.nextInt(DEALS + 1)
    private val man = luck.nextBoolean()
    private val queue = ArrayDeque<Beat>()
    private var asked = 0
    private var deals = 0
    /** Everything that was said, for looking at afterwards, and what was understood at once or wasn't. */
    private val heard = mutableListOf<Line>(); private val rightly = mutableListOf<Line>(); private val wrongly = mutableListOf<Line>()
    val lines: List<Line> get() = heard.distinctBy { it.hi }
    init { deal() }

    /** What is going on, or null at the end. */
    val beat get() = queue.firstOrNull()
    /** What was tapped wrongly at this moment. */
    var missed = emptySet<Int>(); private set
    /** What is lying on the counter: places in the purse when paying, and values when giving change. */
    var down = emptyList<Int>(); private set
    /** What was wrong with the money when it was last handed over. */
    var wrong: Paid? = null; private set
    /** Whether the sum is being shown after a wrong answer about the change. */
    var telling = false; private set
    var right = 0; private set
    var total = 0; private set
    val progress get() = if (beat == null) 1f else ((deals - 1) + asked / (asked + queue.size).toFloat()) / DEALS
    /** What the pieces on the counter come to. */
    val laid get() = beat.let { b -> if (b?.ask == TradeAsk.PAY) down.sumOf { b.money[it] } else down.sum() }

    private fun mine(what: String, good: Good, n: Int = 0) = market.line(what, good, n, luck.nextInt(market.ways(what)), !man)
    private fun theirs(what: String, good: Good, n: Int = 0) = market.line(what, good, n, luck.nextInt(market.ways(what)), man)
    /** By ear the learner's own [line] is heard before what answers it. Aloud it's a moment of its own. */
    private class Mine(val line: Line, val cue: TradeCue, val n: Int)
    private fun add(own: List<Mine>, good: Good, make: (List<Line>) -> Beat) {
        if (kind.aloud) own.forEach { queue += Beat(TradeAsk.SAY, good, listOf(it.line), due = it.n, cue = it.cue) }
        queue += make(if (kind.aloud) emptyList() else own.map { it.line })
    }

    private fun deal() {
        val g = left.removeFirstOrNull() ?: return
        deals++; asked = 0
        // In steps of its price: what is asked, what is offered, and what is asked then.
        val most = luck.nextInt(g.low / g.step, g.high / g.step + 1); val least = (most * (50 + luck.nextInt(21)) / 100).coerceIn(1, most - 2); val between = luck.nextInt(least + 1, most)
        val ask = most * g.step; val offer = least * g.step; val counter = between * g.step
        fun among(right: Int): List<Int> { val near = (maxOf(1, least - 2)..most + 2).map { it * g.step }
            return (listOf(right) + (listOf(ask, offer, counter).filter { it != right }.take(2) + near.shuffled(luck)).filter { it != right }.distinct().take(3)).sorted() }
        if (kind.buys) {
            add(listOf(Mine(mine("ask", g), TradeCue.ASK, 0)), g) { Beat(TradeAsk.PRICE, g, it + theirs("price", g, ask), ask, among(ask)) }
            val gives = luck.nextInt(3) == 0; val price = if (gives) offer else counter
            add(listOf(Mine(mine("offer", g, offer), TradeCue.OFFER, offer)), g) { Beat(TradeAsk.LAST, g, it + if (gives) theirs("accept", g) else theirs("counter", g, counter), price, among(price)) }
            add(if (gives) emptyList() else listOf(Mine(mine("agree", g, price), TradeCue.AGREE, price)), g) { Beat(TradeAsk.PAY, g, it, money = Money.purse(price, luck), due = price, price = price) }
        } else {
            queue += Beat(TradeAsk.THING, g, listOf(theirs("want", g)), goods.indexOf(g), things = goods)
            add(listOf(Mine(mine("price", g, ask), TradeCue.PRICE, ask)), g) { Beat(TradeAsk.OFFER, g, it + theirs("offer", g, offer), offer, among(offer)) }
            // Now and then the customer meets the seller halfway.
            val half = if (between - least > 1 && luck.nextInt(3) > 0) luck.nextInt(least + 1, between) * g.step else counter
            add(listOf(Mine(mine("counter", g, counter), TradeCue.COUNTER, counter)), g) { Beat(TradeAsk.LAST, g, it + theirs(if (half == counter) "agree" else "settle", g, half), half, among(half)) }
            val paid = Money.purse(half, luck).let { purse -> purse.reversed().filter { it > half }.minOrNull()?.let(::listOf) ?: List(half / 500 + 1) { 500 } }
            add(if (half == counter) emptyList() else listOf(Mine(mine("accept", g), TradeCue.ACCEPT, 0)), g) { Beat(TradeAsk.GIVE, g, it + theirs("pay", g, paid.sum()), money = paid, due = paid.sum() - half, price = half) }
            if (kind.aloud) (paid.sum() - half).let { back -> queue += Beat(TradeAsk.SAY, g, listOf(mine("back", g, back)), due = back, cue = TradeCue.BACK) }
        }
    }

    /** What the learner handed over leads to change, which may be too little. */
    private fun change(b: Beat, paid: List<Int>) {
        val due = paid.sum() - b.price; if (due == 0) return
        val fair = Money.of(due); val short = deals - 1 == shortAt && due > Money.PIECES.last()
        val given = if (!short) fair else if (fair.size > 1) fair - fair[luck.nextInt(fair.size)] else Money.of(Money.PIECES.first { it < fair[0] })
        add(listOf(Mine(mine("pay", b.good, paid.sum()), TradeCue.PAY, paid.sum())), b.good) { Beat(TradeAsk.COUNT, b.good, it + theirs("back", b.good, given.sum()), if (short) 0 else 1, money = given, due = due, price = b.price) }
        if (short) { val say = mine("short", b.good, due); val sorry = theirs("sorry", b.good)
            if (kind.aloud) queue += Beat(TradeAsk.SAY, b.good, listOf(say, sorry), due = due, cue = TradeCue.SHORT) else queue += Beat(TradeAsk.HEAR, b.good, listOf(say, sorry), due = due) }
    }

    private fun next() {
        val b = queue.removeFirst(); heard += b.said; asked++
        if (b.ask != TradeAsk.SAY && b.ask != TradeAsk.HEAR) { total++; if (missed.isEmpty() && wrong == null && !telling) { right++; rightly += b.said } else wrongly += b.said }
        val paid = if (b.ask == TradeAsk.PAY) down.map { b.money[it] } else null
        missed = emptySet(); down = emptyList(); wrong = null; telling = false
        if (paid != null) change(b, paid)
        if (queue.isEmpty()) deal()
    }
    /** Takes in a sum, a thing, or yes and no as 1 and 0, and says whether it was right. */
    fun answer(a: Int): Boolean {
        val b = beat ?: return false; if (b.ask !in CHOSEN || telling || a in missed) return false
        if (a == b.answer) { next(); return true }
        if (b.ask == TradeAsk.COUNT) telling = true else missed += a
        return false
    }
    /** Puts a piece on the counter, or takes it back. When paying, [i] is a place in the purse. When giving change, it is a value to add, or below zero, one to take back. */
    fun money(i: Int) {
        val b = beat ?: return
        if (b.ask == TradeAsk.PAY && i in b.money.indices) down = if (i in down) down - i else down + i
        else if (b.ask == TradeAsk.GIVE && i in Money.PIECES && down.size < MOST) down = down + i else if (b.ask == TradeAsk.GIVE && -i in down) down = down - -i
    }
    /** Hands over what is on the counter, and says whether it was right. */
    fun hand(): Boolean {
        val b = beat ?: return false; if (b.ask != TradeAsk.PAY && b.ask != TradeAsk.GIVE) return false
        val how = if (b.ask == TradeAsk.PAY) Money.check(down.map { b.money[it] }, b.price) else if (laid < b.due) Paid.LITTLE else if (laid > b.due) Paid.MUCH else Paid.RIGHT
        if (how != Paid.RIGHT) { wrong = how; return false }
        next(); return true
    }
    /** Goes on after something was said, heard or told. */
    fun goOn() { val b = beat ?: return; if (telling || b.ask == TradeAsk.SAY || b.ask == TradeAsk.HEAR) next() }

    fun take(move: String) { when { move == "+" -> goOn(); move == "k" -> hand(); move[0] == 'a' -> answer(move.drop(1).toInt()); move[0] == 'm' -> money(move.drop(1).toInt()) } }
    /** Tells [store] what was understood. */
    fun keep(store: Store, common: Map<String, Int>, words: Int) {
        if (rightly.isNotEmpty()) Lexicon.followed(store, common, rightly, 0.35f)
        if (wrongly.isNotEmpty()) Lexicon.stopped(store, common, wrongly, words, 0.35f)
        store.finish("${Market.KEY}:${kind.id}")
    }

    companion object {
        /** How many things change hands in one visit. */
        const val DEALS = 3
        private const val MOST = 12
        private val CHOSEN = setOf(TradeAsk.THING, TradeAsk.PRICE, TradeAsk.OFFER, TradeAsk.LAST, TradeAsk.COUNT)
        /** [moves] has "a120" for an answer, "m3" for a piece of money, "k" to hand it over and "+" to go on. */
        fun replay(market: Market, kind: TradeKind, seed: Int, moves: String) = MarketRun(market, kind, seed).also { r -> moves.split(' ').filter { it.isNotEmpty() }.forEach(r::take) }
    }
}

/** What a stall asks for something, and the least it would take. */
data class Tagged(val good: Good, val ask: Int, val least: Int) {
    /** What the two may agree on. It reaches well below [least], so that the choice doesn't give the seller away. */
    val prices: List<Int> get() { val high = ask / good.step; val low = minOf(high / 3 + 1, least / good.step - 1); val by = (high - low) / 12 + 1; return (high downTo low step by).map { it * good.step }.sorted() }
}
data class Sold(val offer: Tagged, val price: Int)

/**
 * A stall with two people at it and one phone between them. [RoleRun] says who has which card, with the buyer as the first part and the seller as the second. They bargain in their own words, and the money is on the screen.
 * The second time it's another stall. The same seed and moves give the same table.
 */
class MarketTable(market: Market, seed: Int, time: Int) {
    private val luck = Random(seed + time * 7919)
    val stall = market.stalls.shuffled(Random(seed))[time % market.stalls.size]
    val offers = stall.goods.shuffled(luck).take(Market.SHOWN).map { g ->
        val ask = luck.nextInt(g.low / g.step + 1, g.high / g.step + 1); Tagged(g, ask * g.step, (ask * (60 + luck.nextInt(16)) / 100).coerceIn(1, ask - 2) * g.step) }
    /** The two things the buyer needs, and what they should not go beyond, which can always be done. */
    val wants = offers.shuffled(luck).take(WANTS)
    val limit = wants.sumOf { it.ask + it.least } / 2 / 5 * 5
    /** What the buyer has left. Change goes back into it. */
    var purse = (Money.of(wants.sumOf { it.ask }) + listOf(500, 100)).sortedDescending(); private set
    private val done = mutableListOf<Sold>()
    val sold: List<Sold> get() = done
    var now: Tagged? = null; private set
    var price = 0; private set
    var paid = emptyList<Int>(); private set
    /** Places in the purse, or values given back. */
    var down = emptyList<Int>(); private set
    var wrong: Paid? = null; private set
    val at get() = when { now == null -> AtTable.PICK; price == 0 -> AtTable.PRICE; paid.isEmpty() -> AtTable.PAY; else -> AtTable.CHANGE }
    /** What to put right about the money, if anything. */
    val problem get() = when (wrong) { null, Paid.RIGHT -> null; Paid.MUCH -> if (at == AtTable.PAY) AtTable.NEEDLESS else AtTable.COUNT; Paid.LITTLE -> AtTable.COUNT }
    val laid get() = if (at == AtTable.PAY) down.sumOf { purse[it] } else down.sum()
    /** Prices that are more than the buyer has left. They can be seen and not agreed on, and [AtTable.SHORT] says why. */
    val beyond: Set<Int> get() = if (at == AtTable.PRICE) now!!.prices.filter { it > purse.sum() }.toSet() else emptySet()
    /** Whether the buyer has what they came for. */
    val enough get() = wants.all { w -> sold.any { it.offer == w } }

    fun pick(i: Int) { val o = offers.getOrNull(i) ?: return; if (now == null && sold.none { it.offer == o }) now = o }
    fun agree(p: Int) { if (at == AtTable.PRICE && p in now!!.prices && p !in beyond) price = p }
    fun money(i: Int) {
        if (at == AtTable.PAY && i in purse.indices) down = if (i in down) down - i else down + i
        else if (at == AtTable.CHANGE && i in Money.PIECES && down.size < 12) down = down + i else if (at == AtTable.CHANGE && -i in down) down = down - -i
    }
    fun hand() {
        if (at == AtTable.PAY) { val out = down.map { purse[it] }; wrong = Money.check(out, price).takeIf { it != Paid.RIGHT }; if (wrong != null) return
            purse = purse.filterIndexed { i, _ -> i !in down }; paid = out; down = emptyList(); if (paid.sum() == price) close() }
        else if (at == AtTable.CHANGE) { val due = paid.sum() - price; wrong = if (laid < due) Paid.LITTLE else if (laid > due) Paid.MUCH else null; if (wrong != null) return
            purse = (purse + down).sortedDescending(); close() }
    }
    private fun close() { done += Sold(now!!, price); clear() }
    private fun clear() { now = null; price = 0; paid = emptyList(); down = emptyList(); wrong = null }
    /** They think better of it, before any money has changed hands. */
    fun leave() { if (paid.isEmpty()) clear() }

    companion object {
        const val WANTS = 2
        /** [moves] has "t2" for a thing, "p120" for the price, "m3" for money, "k" to hand it over and "x" to leave it. */
        fun replay(market: Market, seed: Int, time: Int, moves: String) = MarketTable(market, seed, time).also { t -> moves.split(' ').filter { it.isNotEmpty() }.forEach { m ->
            when (m[0]) { 't' -> t.pick(m.drop(1).toInt()); 'p' -> t.agree(m.drop(1).toInt()); 'm' -> t.money(m.drop(1).toInt()); 'k' -> t.hand(); 'x' -> t.leave() } } }
    }
}
