package app.guftagu

import kotlin.random.Random

/** What can be asked about a journey, in the order in which the question words come in. [wire] is what questions.txt calls it. */
enum class Ask(val wire: String) { WHO("who"), WHERE("where"), WHAT("what"), MANY("many"), WHEN("when"), HOW("how"), WHOSE("whose"), WHY("why") }

/** The picture that answers a question. For whose something is, [small] is the thing itself, in a corner of its owner. */
data class AskTile(val ask: Ask, val picture: String, val small: String? = null)

/** Somebody going somewhere: a row of questions.txt for each question there is. */
data class Trip(private val rows: Map<Ask, List<String>>) {
    private val who = rows.getValue(Ask.WHO); private val what = rows.getValue(Ask.WHAT); private val owner = rows.getValue(Ask.WHOSE)
    fun picture(ask: Ask) = rows.getValue(ask)[0]
    /** The picture that answers [ask]. Among [shown] there may be no thing that is owned, and then a bag stands for it. */
    fun tile(ask: Ask, shown: List<Ask>) = AskTile(ask, picture(ask), if (ask != Ask.WHOSE) null else if (Ask.WHAT in shown) what[0] else "bag")

    private val goes = Questions.goes.getValue(who[1]); private val agrees = Questions.agrees.getValue(what[1])
    private val things = what.line(2)
    private fun fill(l: Line): Line {
        fun f(s: String, n: Int) = s.replace("{they}", goes[1 + n]).replace("{goes}", goes.getOrElse(5 + n) { "" }).replace("{things}", listOf(things.ur, things.hi, things.ro, things.en)[n]).replace("{many}", agrees.getOrElse(1 + n) { "" }).replace("{whose}", agrees.getOrElse(4 + n) { "" })
        return Line(f(l.ur, 0), f(l.hi, 1), f(l.ro, 2), f(l.en, 3))
    }
    /** What is asked by ear, about this journey. */
    fun question(ask: Ask) = fill(Questions.heard.getValue(ask))

    /** The words for [ask] as they stand inside a sentence. With [any] the things have no name, as in the game. */
    private fun part(ask: Ask, any: Boolean = false): Line = rows.getValue(ask).let { r -> when (ask) {
        Ask.WHO, Ask.WHAT, Ask.WHY -> r.line(2)
        Ask.WHOSE -> (if (any) Questions.agrees.getValue("f") else agrees).let { a -> Line("${r[6]} ${a[4]}", "${r[7]} ${a[5]}", "${r[8]} ${a[6]}", r[9]) }
        else -> r.line(1)
    } }
    /** The short answer people give: "By bus." */
    fun answer(ask: Ask, any: Boolean = false) = part(ask, any).let { Line("${it.ur}۔", "${it.hi}।", "${it.ro}.", "${it.en.replaceFirstChar(Char::uppercase)}.") }

    /** The journey told in whole sentences, as far as [shown] goes. */
    fun told(shown: List<Ask>): List<Line> = buildList {
        fun has(a: Ask) = if (a in shown) part(a) else null
        val who = part(Ask.WHO); val way = listOfNotNull(has(Ask.WHEN), has(Ask.HOW), has(Ask.WHERE)); val why = has(Ask.WHY)
        add(Line((listOf(who.ur) + way.map { it.ur } + "جا ${goes[5]}").joinToString(" ") + (why?.let { "، ${it.ur}" } ?: "") + "۔",
            (listOf(who.hi) + way.map { it.hi } + "जा ${goes[6]}").joinToString(" ") + (why?.let { ", ${it.hi}" } ?: "") + "।",
            (listOf(who.ro) + way.map { it.ro } + "jaa ${goes[7]}").joinToString(" ") + (why?.let { ", ${it.ro}" } ?: "") + ".",
            (listOf(who.en, "is going") + listOfNotNull(has(Ask.WHERE), has(Ask.HOW), has(Ask.WHEN)).map { it.en }).joinToString(" ").replaceFirstChar(Char::uppercase) + (why?.let { ", ${it.en}" } ?: "") + "."))
        if (Ask.WHAT !in shown) return@buildList
        val n = has(Ask.MANY)?.let { Line("${it.ur} ", "${it.hi} ", "${it.ro} ", "${it.en} ") } ?: Line("", "", "", "")
        add(Line("${goes[1]} ${n.ur}${things.ur} لے جا ${goes[5]}۔", "${goes[2]} ${n.hi}${things.hi} ले जा ${goes[6]}।", "${goes[3]} ${n.ro}${things.ro} le jaa ${goes[7]}.", "${goes[4].replaceFirstChar(Char::uppercase)} is taking ${n.en}${things.en}."))
        has(Ask.WHOSE)?.let { add(Line("${things.ur} ${it.ur} ہیں۔", "${things.hi} ${it.hi} हैं।", "${things.ro} ${it.ro} hain.", "The ${things.en} are ${it.en}.")) }
    }
}

/**
 * Question words by ear, and then asked by the learner (docs/spec/phase-1.md, P1-21). A journey is a row of pictures, each the answer to another question: the girl, the school, the bus, the morning.
 * So the question word alone says which picture is meant. The texts are in core/src/texts/questions.txt, and no native speaker has checked them yet.
 */
object Questions {
    const val TEXTS = "questions.txt"
    /** The listening part, and the game in which the learner asks. */
    const val KEY = "questions"; const val GAME = "youask"
    private val file by lazy { HeldTexts(TEXTS) }
    private fun lines(part: String) = file.of(part).associate { r -> Ask.entries.first { it.wire == r[0] } to r.line(1) }
    private fun rows(part: String) = file.of(part).associateBy { it[0] }

    /** Each question word by itself. */
    val words by lazy { lines("words") }
    /** What the learner hears, with gaps for [Trip] to fill, and what the learner asks. */
    internal val heard by lazy { lines("heard") }
    val asked by lazy { lines("asked") }
    internal val goes by lazy { rows("goes") }
    internal val agrees by lazy { rows("agrees") }
    /** What there is to choose from for each question. Something can belong to anybody who can travel. */
    val choices: Map<Ask, List<List<String>>> by lazy { Ask.entries.associateWith { file.of(if (it == Ask.WHOSE) "who" else it.wire) } }
    /** Every drawing it takes. */
    val drawn: Set<String> get() = choices.values.flatten().map { it[0] }.toSet() + "bag"

    /** Whether the parts of a journey go together: what is somebody else's, and a reason to go to that very place. */
    private fun fits(t: Map<Ask, List<String>>) = t.getValue(Ask.WHO) != t.getValue(Ask.WHOSE) && t.getValue(Ask.WHERE)[0] in t.getValue(Ask.WHY)[1].split(' ')

    /** A journey with nothing in it that was in the [last] one. */
    internal fun trip(luck: Random, last: Trip?): Trip {
        while (true) { val t = choices.mapValues { (a, c) -> c.filter { it[0] != last?.picture(a) }.random(luck) }; if (fits(t)) return Trip(t) }
    }
    /** Six journeys of which no one answer picks out a single one: for each of [asks], every picture is on two or three of them. */
    internal fun cards(asks: List<Ask>, luck: Random): List<Trip> {
        while (true) {
            val columns = Ask.entries.associateWith { a -> val each = if (luck.nextBoolean()) 2 else 3
                choices.getValue(a).shuffled(luck).take(AskGame.CARDS / each).flatMap { v -> List(each) { v } }.shuffled(luck) }
            val all = List(AskGame.CARDS) { n -> columns.mapValues { it.value[n] } }
            if (all.map { t -> asks.map { t.getValue(it)[0] } }.toSet().size == all.size && all.all { it.getValue(Ask.WHO) != it.getValue(Ask.WHOSE) }) return all.map(::Trip)
        }
    }

    /** How many packs of first words come before it, so that the pictures are known and only the question is new. */
    private const val PACKS = 8
    /** What the day suggests: first the listening, then the game, and either again after four days. */
    fun due(content: Content, store: Store, today: Long): String? {
        if (PointPack.done(content.pointing, store).size < PACKS) return null
        val heard = store.finished[KEY]; val asked = store.finished[GAME]
        return if (heard == null) KEY else if (asked == null) GAME.takeIf { today > heard } else (if (asked < heard) GAME else KEY).takeIf { today - maxOf(asked, heard) >= 4 }
    }
}

/** One thing to do: [ask] is asked about [trip], of which [shown] can be seen. While it is [showing], the answer comes with it. [fresh] when the journey is new. */
data class QuestionStep(val trip: Trip, val shown: List<Ask>, val ask: Ask, val showing: Boolean, val fresh: Boolean = false) {
    /** What is said: the journey if it is new, the question, and the answer where it is being shown. */
    val say: List<Line> get() = (if (fresh) trip.told(shown) else emptyList()) + trip.question(ask) + (if (showing) listOf(trip.answer(ask)) else emptyList())
    val tiles get() = shown.map { trip.tile(it, shown) }
}

/**
 * Question words by ear. Two to begin with, "who" and "where", and then one more with each new journey. A new one is shown with its answer first, and then asked, along with one from before.
 * Whoever misses one is shown it, and it comes back a little later. The same [seed] and answers always give the same round.
 */
class QuestionRun(seed: Int) {
    private val luck = Random(seed)
    private val queue = ArrayDeque<QuestionStep>()
    private val again = mutableSetOf<QuestionStep>()
    private val known = mutableListOf<QuestionStep>(); private val missed = mutableListOf<QuestionStep>()
    private var done = 0

    init {
        var last: Trip? = null; val order = Ask.entries; val old = ArrayDeque<Ask>()
        for (n in 1 until order.size) {
            val trip = Questions.trip(luck, last); last = trip
            val new = if (n == 1) order.take(2) else listOf(order[n])
            // The one that has waited longest comes back.
            val back = if (n == 1) emptyList() else listOf(old.removeFirst())
            // Who it is can always be seen, and so can the thing, where it's asked how many there are or whose they are.
            val must = (new + back + Ask.WHO + if ((new + back).any { it == Ask.MANY || it == Ask.WHOSE }) listOf(Ask.WHAT) else emptyList()).toSet()
            val shown = (must + (order.take(n + 1) - must).shuffled(luck).take((MOST - must.size).coerceAtLeast(0))).shuffled(luck)
            new.forEachIndexed { i, a -> queue += QuestionStep(trip, shown, a, showing = true, fresh = i == 0) }
            (new + back).shuffled(luck).forEach { queue += QuestionStep(trip, shown, it, showing = false) }
            old += new.shuffled(luck); old += back
        }
    }
    /** How many questions there are to understand. */
    val total = queue.count { !it.showing }
    /** What to do now, or null at the end. */
    val step get() = queue.firstOrNull()
    /** Whether the answer is being shown because the last one was wrong. */
    var telling = false; private set
    val right get() = known.size
    /** The question words that stopped the learner. */
    val hard get() = missed.map { it.ask }.distinct()
    val progress get() = if (step == null) 1f else done / (done + queue.size).toFloat()

    /** Takes in the picture that was tapped. While something is being shown, only that picture goes on. */
    fun tap(ask: Ask): Boolean {
        val s = step ?: return false; val ok = ask == s.ask
        if (s.showing) { if (ok) goOn(); return ok }
        if (s !in again) (if (ok) known else missed) += s
        if (ok) { queue.removeFirst(); done++ } else { queue[0] = s.copy(showing = true); telling = true; if (again.add(s)) queue.add(minOf(queue.size, 1 + LATER), s) }
        return ok
    }
    /** Goes on from what was shown. */
    fun goOn() { if (step?.showing == true) { queue.removeFirst(); done++; telling = false } }

    fun keep(store: Store, common: Map<String, Int>, words: Int) {
        known.forEach { Lexicon.followed(store, common, listOf(it.trip.question(it.ask)), 0.35f) }
        missed.forEach { Lexicon.stopped(store, common, listOf(it.trip.question(it.ask)), words, 0.35f) }
        store.finish(Questions.KEY)
    }

    companion object {
        /** The most pictures at once, and how many steps later a missed one comes back. */
        const val MOST = 6; private const val LATER = 2
        const val ON = '+'
        /** [moves] has the number of a question for each picture tapped, and + to go on. */
        fun replay(seed: Int, moves: String) = QuestionRun(seed).also { r -> moves.forEach { if (it == ON) r.goOn() else r.tap(Ask.entries[it.digitToInt()]) } }
    }
}

/**
 * The game in which the learner asks. Six journeys can be seen, and one of them is meant. Only questions find out which, and never one alone.
 * The app has chosen one and answers. When it is [guided], the person beside the learner has one in mind, answers aloud, and says whether it was found.
 */
class AskGame(seed: Int, val guided: Boolean = false) {
    private class Deal(val asks: List<Ask>, val cards: List<Trip>, val secret: Int)
    private val deals: List<Deal>
    init {
        val luck = Random(seed); val sets = mutableListOf(FIRST, Ask.entries - FIRST.toSet())
        while (sets.size < ROUNDS) Ask.entries.shuffled(luck).take(ASKS).sorted().let { if (it !in sets) sets += it }
        deals = sets.map { a -> Deal(a, Questions.cards(a, luck), luck.nextInt(CARDS)) }
    }
    /** Which round it is, from 0, up to [ROUNDS] at the end. */
    var round = 0; private set
    private val deal get() = deals[round.coerceAtMost(ROUNDS - 1)]
    val over get() = round == ROUNDS
    /** What can be asked in this round, and the journeys to choose from. */
    val asks get() = deal.asks
    val cards get() = deal.cards
    fun tiles(card: Int) = asks.map { cards[card].tile(it, asks) }
    /** What has been asked in this round, the last one last. */
    val asked = mutableListOf<Ask>()
    /** The journeys that were tried and are not the one. */
    val out = mutableSetOf<Int>()
    /** The one that was found, and with somebody beside them the one they have to say yes or no to. */
    var found: Int? = null; private set
    var pointed: Int? = null; private set
    /** How many questions it took in each round that is over, and every question asked so far. */
    val counts = mutableListOf<Int>()
    val used = mutableSetOf<Ask>()
    val progress get() = (round + if (found != null) 1 else 0) / ROUNDS.toFloat()
    /** Whether a journey can be tried: not before anything was asked. */
    val open get() = found == null && pointed == null && (guided || asked.isNotEmpty())

    fun question(ask: Ask) = Questions.asked.getValue(ask)
    fun answer(ask: Ask) = cards[deal.secret].answer(ask, any = Ask.WHAT !in asks)

    fun ask(ask: Ask) { if (ask in asks && found == null) { asked -= ask; asked += ask; used += ask } }
    /** Tries the journey [card]. Whether it's the one is known at once, unless somebody has to say. */
    fun point(card: Int) { if (!open || card in out || card !in cards.indices) return; if (guided) pointed = card else settle(card, card == deal.secret) }
    /** What the person beside them says about the one that was [pointed] at. */
    fun say(yes: Boolean) { pointed?.let { pointed = null; settle(it, yes) } }
    private fun settle(card: Int, yes: Boolean) { if (yes) { found = card; counts += asked.size } else { out += card; if (guided && out.size == CARDS) out.clear() } }
    fun goOn() { if (found != null) { found = null; asked.clear(); out.clear(); round++ } }

    fun keep(store: Store) = store.finish(Questions.GAME)

    companion object {
        const val ROUNDS = 4; const val CARDS = 6; const val ASKS = 4
        private val FIRST = listOf(Ask.WHO, Ask.WHERE, Ask.WHAT, Ask.HOW)
        /** [moves] has the number of a question asked, a letter from a for a journey tried, y and n for what the other one says, and + to go on. */
        fun replay(seed: Int, guided: Boolean, moves: String) = AskGame(seed, guided).also { g -> moves.forEach { when (it) { '+' -> g.goOn(); 'y' -> g.say(true); 'n' -> g.say(false); in '0'..'7' -> g.ask(Ask.entries[it.digitToInt()]); else -> g.point(it - 'a') } } }
    }
}
