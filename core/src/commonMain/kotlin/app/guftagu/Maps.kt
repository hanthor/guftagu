package app.guftagu

import kotlin.random.Random

/** Which way something faces on a map, with north at the top. */
enum class Heading(val dx: Int, val dy: Int) {
    NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);
    val right get() = entries[(ordinal + 1) % 4]; val left get() = entries[(ordinal + 3) % 4]; val back get() = entries[(ordinal + 2) % 4]
}
/** Somewhere on a road where the car can stop. */
data class Halt(val id: String, val x: Float, val y: Float)
/** A place on a map, with the stop in front of it. [line] is its name as it is before "tak" and "ke saamne". */
data class Landmark(val drawn: String, val at: Halt, val spot: Footing, val line: Line)
/** Where the car is, and which way it is heading. */
data class Parked(val at: Halt, val facing: Heading)
/** What can be said to someone driving, as maps.txt has it. */
enum class Bearing { TO, PAST, STOP, RIGHT, LEFT, STRAIGHT, CROSS, BRIDGE; val placed get() = this == TO || this == PAST || this == STOP }
data class Order(val way: Bearing, val place: Landmark? = null)
/** Somewhere the car may end up, and the stops where it turned or passed from one order to the next. */
data class Reached(val to: Parked, val via: List<Halt> = emptyList())

/**
 * What to do now. While [showing], the car has gone where it was told, and the learner taps it there. Otherwise it stands at [from], and they tap where it goes.
 * There can be several right answers, the nearest first: "past the bank" is anywhere on the road after the bank.
 */
data class WayStep(val showing: Boolean, val orders: List<Order>, val say: Line, val from: Parked, val goals: List<Reached>) {
    /** Where the car is drawn. */
    val car get() = if (showing) goals[0].to else from
    /** The way it went there. */
    val trail get() = listOf(from.at) + goals[0].via + goals[0].to.at
}

/** A map with roads and places. The top of maps.txt says how it is written. */
class TownMap(val id: String, val title: String, val sub: String, val needs: String, val cover: String, private val scenery: List<String>, val halts: List<Halt>, private val roads: List<List<Halt>>,
              private val bridge: Set<Halt>, val places: List<Landmark>, val start: Parked, val ways: List<Bearing>, private val said: Map<Bearing, Line>) {
    val key get() = "$KIND:$id"

    /** The next stop on the road from [h], going [way]. */
    fun next(h: Halt, way: Heading): Halt? = roads.firstNotNullOfOrNull { r ->
        val n = r.indexOf(h); if (n < 0) null else listOfNotNull(r.getOrNull(n - 1), r.getOrNull(n + 1)).find { heading(h, it) == way }
    }
    private fun ahead(p: Parked): List<Halt> = generateSequence(next(p.at, p.facing)) { next(it, p.facing) }.toList()
    /** Whether four roads meet there. */
    fun crossroads(h: Halt) = Heading.entries.all { next(h, it) != null }

    /** Where the car may be once it has followed [o], the nearest first, or nothing if it can't be followed from there. A turn is taken at the first road there is. Only a place [anywhere] on the map may take several turns to reach. */
    fun follow(p: Parked, o: Order, anywhere: Boolean = true): List<Reached> {
        val road = ahead(p); fun on(l: List<Halt>, via: List<Halt> = emptyList()) = l.map { Reached(Parked(it, p.facing), via) }
        return when (o.way) {
            Bearing.STRAIGHT -> on(road)
            Bearing.TO, Bearing.STOP -> { val to = o.place!!.at; if (to == p.at) emptyList() else if (to in road) on(listOf(to)) else if (anywhere) listOf(route(p, to)) else emptyList() }
            Bearing.PAST -> { val n = road.indexOf(o.place!!.at); if (n < 0) emptyList() else on(road.drop(n + 1)) }
            Bearing.RIGHT, Bearing.LEFT -> { val way = if (o.way == Bearing.RIGHT) p.facing.right else p.facing.left
                (listOf(p.at) + road).firstNotNullOfOrNull { c -> ahead(Parked(c, way)).ifEmpty { null }?.map { Reached(Parked(it, way), if (c == p.at) emptyList() else listOf(c)) } }.orEmpty() }
            // Someone standing on the crossroads couldn't tell which one is meant.
            Bearing.CROSS -> if (crossroads(p.at)) emptyList() else on(road.drop(road.indexOfFirst(::crossroads).let { if (it < 0) road.size else it + 1 }))
            Bearing.BRIDGE -> { val all = listOf(p.at) + road; on(road.drop((0 until all.size - 1).firstOrNull { all[it] in bridge && all[it + 1] in bridge } ?: road.size)) }
        }
    }

    /** The same for several orders, one after another. Each begins at the first place where it can. */
    fun follow(p: Parked, orders: List<Order>): List<Reached> = if (orders.size == 1) follow(p, orders[0]) else orders.fold(listOf(Reached(p))) { l, o ->
        l.firstNotNullOfOrNull { r -> follow(r.to, o, anywhere = false).ifEmpty { null }?.map { Reached(it.to, r.via + (if (r.to == p) emptyList() else listOf(r.to.at)) + it.via) } }.orEmpty()
    }

    /** The shortest way there. */
    private fun route(p: Parked, to: Halt): Reached {
        val seen = mutableSetOf(p.at); var edge = listOf(Reached(p))
        while (edge.isNotEmpty()) {
            edge = edge.flatMap { r -> val f = r.to.facing; listOf(f, f.right, f.left, f.back).mapNotNull { way -> next(r.to.at, way)?.takeIf(seen::add)?.let { Reached(Parked(it, way), if (r.to.at == p.at) r.via else r.via + r.to.at) } } }
            edge.find { it.to.at == to }?.let { return it }
        }
        error("$id: no road goes to ${to.id}")
    }

    /** "Go as far as the bank, then turn right." */
    fun say(orders: List<Order>): Line {
        val l = orders.map { o -> val w = said.getValue(o.way); val p = o.place?.line; if (p == null) w else Line(w.ur.replace("@", p.ur), w.hi.replace("@", p.hi), w.ro.replace("@", p.ro), w.en.replace("@", p.en)) }
        return Line(l.joinToString("، پھر ") { it.ur } + "۔", l.joinToString(", फिर ") { it.hi } + "।", l.joinToString(", phir ") { it.ro } + ".",
            l.withIndex().joinToString(", then ") { (n, x) -> if (n == 0) x.en else x.en.replaceFirstChar { it.lowercase() } } + ".")
    }
    /** Everything that is said on the map, each once with a place it fits, to listen to again. */
    val lines get() = places.map { say(listOf(Order(Bearing.TO, it))) } + ways.filter { it != Bearing.TO }.mapIndexed { n, w -> say(listOf(Order(w, places[n % places.size].takeIf { w.placed }))) }

    /** The map with the car on it, and the [trail] it left. */
    fun picture(drawings: Drawings, car: Parked, trail: List<Halt> = emptyList()): ArtPicture {
        fun line(l: List<Halt>) = l.joinToString("L", "M") { "${ArtPath.n(it.x)},${ArtPath.n(it.y)}" }
        val shapes = drawings.shapes(scenery).toMutableList()
        if (bridge.isNotEmpty()) shapes += ArtShape(Drawings.colour("wood"), 15f, line(bridge.toList()))
        roads.forEach { shapes += ArtShape(ROAD, WIDE, line(it)) }
        roads.forEach { r -> shapes += ArtShape(Drawings.colour("cream"), .8f, dashes(r.first(), r.last())) }
        places.forEach { shapes += drawings.standing(it.drawn, it.spot.x, it.spot.floor, it.spot.high, ROOM) }
        if (trail.size > 1) shapes += ArtShape(Drawings.colour("gold"), 2.6f, line(trail))
        shapes += car(car)
        return ArtPicture(GRASS, shapes)
    }
    private fun dashes(a: Halt, b: Halt): String {
        val way = heading(a, b); val long = maxOf(kotlin.math.abs(b.x - a.x), kotlin.math.abs(b.y - a.y))
        return (0 until (long / 6).toInt()).joinToString("") { k -> val d = 1.5f + k * 6; "M${ArtPath.n(a.x + way.dx * d)},${ArtPath.n(a.y + way.dy * d)}L${ArtPath.n(a.x + way.dx * (d + 3))},${ArtPath.n(a.y + way.dy * (d + 3))}" }
    }
    /** The car from above, with its lights in front. */
    private fun car(p: Parked): List<ArtShape> {
        // x is how far forward, and y how far to the right.
        fun shape(colour: String, vararg at: Pair<Float, Float>) = ArtShape(Drawings.colour(colour), 0f, at.joinToString("L", "M", "Z") { (f, r) -> "${ArtPath.n(p.at.x + p.facing.dx * f - p.facing.dy * r)},${ArtPath.n(p.at.y + p.facing.dy * f + p.facing.dx * r)}" })
        fun box(colour: String, from: Float, to: Float, left: Float, right: Float) = shape(colour, from to left, to to left, to to right, from to right)
        return listOf(box("dark", -5f, -2.5f, -4.4f, 4.4f), box("dark", 2f, 4.5f, -4.4f, 4.4f), shape("red", -7f to -3.7f, 5.5f to -3.7f, 7.5f to -2.4f, 7.5f to 2.4f, 5.5f to 3.7f, -7f to 3.7f),
            shape("sky", 1f to -2.8f, 3.6f to -3f, 3.6f to 3f, 1f to 2.8f), box("sky", -5.6f, -4f, -2.7f, 2.7f), box("yellow", 6.3f, 7.7f, -2.9f, -1.3f), box("yellow", 6.3f, 7.7f, 1.3f, 2.9f))
    }
    /** Every drawing it takes. */
    val drawn get() = places.map { it.drawn }.toSet()

    fun keep(store: Store, common: Map<String, Int>, words: Int, known: List<Line>, missed: List<Line>) {
        known.forEach { Lexicon.followed(store, common, listOf(it), 0.35f) }
        missed.forEach { Lexicon.stopped(store, common, listOf(it), words, 0.35f) }
        store.finish(key)
    }

    companion object {
        const val KIND = "way"
        private const val GRASS = 0xFFB5D0A0; private const val ROAD = 0xFF5B6B75
        private const val WIDE = 10f; private const val ROOM = 32f
        private fun heading(a: Halt, b: Halt) = Heading.entries.first { it.dx == compareValues(b.x, a.x) && it.dy == compareValues(b.y, a.y) }

        fun readAll(text: String): List<TownMap> {
            val lines = text.lines().filter { !it.startsWith("//") }
            fun line(c: List<String>, from: Int) = Line(c[from], c[from + 1], c[from + 2], c[from + 3])
            fun way(s: String) = Bearing.valueOf(s.uppercase())
            val said = lines.filter { it.startsWith("!") }.associate { val c = Content.cells(it.drop(1)); way(c[0]) to line(c, 1) }
            return Content.blocks(lines.filter { !it.startsWith("!") }.joinToString("\n").trim()).map { (h, body) ->
                fun of(mark: Char) = body.filter { it.startsWith(mark) }.map { it.drop(1).trim() }
                val halts = of('.').map { val (n, x, y) = it.split(' '); Halt(n, x.toFloat(), y.toFloat()) }
                fun halt(n: String) = halts.find { it.id == n } ?: error("${h[0]}: there is no stop called \"$n\"")
                val (at, facing) = of('>').single().split(' ')
                TownMap(h[0], h[1], h[2], h[3], h[4], of('~'), halts, of('-').map { r -> r.split(' ').map(::halt) }, of('^').flatMap { b -> b.split(' ').map(::halt) }.toSet(),
                    of('=').map { p -> val c = Content.cells(p); val (x, floor, high) = c[2].split(' ').map { it.toFloat() }; Landmark(c[0], halt(c[1]), Footing(x, floor, high), line(c, 3)) },
                    Parked(halt(at), Heading.valueOf(facing.uppercase())), of('*').single().split(' ').map(::way), said)
            }
        }

        /** What to do next: the first map not done yet, or else the one done longest ago, if that is three days or more. */
        fun next(all: List<TownMap>, store: Store, today: Long, skip: (String) -> Boolean = { false }): TownMap? = all.filter { !skip(it.key) }.let { l ->
            l.firstOrNull { it.key !in store.finished } ?: l.filter { today - store.finished.getValue(it.key) >= 3 }.minByOrNull { store.finished.getValue(it.key) }
        }
    }
}

/**
 * One session on a map, as docs/spec/phase-1.md sets out under P1-23. Each thing that can be said is shown first, by where the car goes, and then asked for. Another joins only once the newest
 * has been followed and nothing is left that was missed. When all are known, they come two and three at a time. The car goes on from wherever it has got to.
 * The same [seed] and answers always give the same session, so a page can be closed and opened again.
 */
class WayRun(val map: TownMap, seed: Int) {
    private val luck = Random(seed)
    private var here = map.start
    /** How many of [TownMap.ways] are in play. */
    var open = 0; private set
    private val found = mutableMapOf<Bearing, Int>()
    private val again = mutableSetOf<Bearing>()
    private val everMissed = mutableSetOf<Bearing>()
    private val heard = LinkedHashMap<Bearing, Line>()
    private var sinceJoined = 0
    private var last: Order? = null
    private var routes = 0
    private var threes = 0
    /** What the car is being sent somewhere for. */
    private var wanted: Bearing? = null

    /** Null once a few longer ways have been found. */
    var step: WayStep? = next(); private set

    /** Where the car is now. */
    val car get() = step?.car ?: here
    val known get() = map.ways.count { it in found && it !in everMissed }
    val knownLines get() = heard.filterKeys { it in found && it !in everMissed }.values.toList()
    val missedLines get() = heard.filterKeys { it in everMissed }.values.toList()
    /** From 0 to 1. */
    val progress get() = if (step == null) 1f else .7f * (open - 1).coerceAtLeast(0) / map.ways.size + (.3f * routes / ROUTES).coerceAtMost(.3f)

    /** A tap on [halt]. Says whether the car goes there. While it is being shown, only where it is does anything. */
    fun tap(halt: Halt): Boolean {
        val s = step ?: return false
        if (s.showing) { if (halt != s.goals[0].to.at) return false; here = s.goals[0].to; step = next(); return true }
        return answer(s.goals.find { it.to.at == halt }?.to)
    }
    /** What a guide saw: whether the learner drove the toy car the right way. */
    fun did(right: Boolean): Boolean { val s = step ?: return false; return if (s.showing) right && tap(s.goals[0].to.at) else answer(s.goals[0].to.takeIf { right }) }

    private fun answer(to: Parked?): Boolean {
        val s = step ?: return false; val ways = s.orders.map { it.way }
        sinceJoined++; if (s.orders.size > 1) routes++; if (s.orders.size > 2) threes++
        if (to == null) {
            // In a longer way nobody can say which part was missed.
            if (ways.size == 1) { again += ways; everMissed += ways }
            step = s.copy(showing = true); return false
        }
        ways.forEach { found[it] = (found[it] ?: 0) + 1 }; again -= ways.toSet()
        here = to; step = next(); return true
    }

    private fun next(): WayStep? {
        if (open >= 2) {
            val calm = map.ways.take(open).all { it in found } && again.isEmpty() && sinceJoined >= BETWEEN
            val last = open == map.ways.size
            if (!calm && routes == 0 && sinceJoined < if (last) MOST * 3 else MOST) return ask()
            if (last) return if (routes >= ROUTES && threes > 0 || routes >= ROUTES + 3) null else longer(if (routes < ROUTES / 2) 2 else 3)
        }
        // If it can't be said where the car is, the car is sent somewhere from which it can.
        val way = map.ways[open]; val o = option(way) ?: return towards(way)
        open++; sinceJoined = 0
        return step(listOf(o), true)
    }

    private fun option(way: Bearing): Order? = (if (way.placed) map.places.map { Order(way, it) } else listOf(Order(way))).filter { (it != last || !way.placed) && map.follow(here, it).isNotEmpty() }.randomOrNull(luck)
    private fun towards(way: Bearing): WayStep {
        val all = map.places.map { Order(Bearing.TO, it) }.filter { map.follow(here, it).isNotEmpty() }
        fun leads(o: Order) = map.follow(here, o)[0].to.let { p -> if (way.placed) map.places.any { map.follow(p, Order(way, it)).isNotEmpty() } else map.follow(p, Order(way)).isNotEmpty() }
        wanted = way
        return step(listOf(all.filter(::leads).ifEmpty { all }.random(luck)), false)
    }
    private fun ask(): WayStep {
        // Whatever hasn't been followed yet is all that is asked for once the rest has had its turn.
        val inPlay = map.ways.take(open).let { l -> l.filter { it in again || it !in found }.takeIf { it.isNotEmpty() && sinceJoined >= MOST } ?: l }
        val weigh = inPlay.map { it to if (it in again || it !in found) 4 else if ((found[it] ?: 0) < 2) 2 else 1 }.filter { (w, n) -> n == 4 || w != last?.way }
        var n = luck.nextInt(weigh.sumOf { it.second }); val way = wanted ?: weigh.first { n -= it.second; n < 0 }.first; wanted = null
        return option(way)?.let { step(listOf(it), false) } ?: towards(way)
    }
    /** A way in [parts], with few enough right answers that it can't be guessed. */
    private fun longer(parts: Int): WayStep {
        repeat(if (parts > 2) 200 else 60) {
            // Each part is something that can be done once those before it are, and is unlike them.
            val orders = (0 until parts).fold(emptyList<Order>()) { l, n ->
                val fits = map.ways.filter { w -> (w != Bearing.STOP || n == parts - 1) && (w != Bearing.STRAIGHT || n == 0) && l.none { it.way == w } }
                    .flatMap { w -> if (w.placed) map.places.filter { p -> l.none { it.place == p } }.map { Order(w, it) } else listOf(Order(w)) }.filter { map.follow(here, l + it).isNotEmpty() }
                val way = fits.map { it.way }.distinct().randomOrNull(luck) ?: return@repeat
                l + fits.filter { it.way == way }.random(luck)
            }
            val goals = map.follow(here, orders); if (goals.isNotEmpty() && goals.size <= parts && goals.none { it.to.at == here.at }) return step(orders, false)
        }
        return if (parts > 2) longer(parts - 1) else towards(Bearing.CROSS).also { routes++ }
    }
    private fun step(orders: List<Order>, showing: Boolean): WayStep {
        last = orders.last(); if (orders.size == 1) heard[orders[0].way] = map.say(orders)
        return WayStep(showing, orders, map.say(orders), here, map.follow(here, orders))
    }

    /** Takes in one answer: the id of a stop, or + or - from a guide. */
    fun take(answer: String): Boolean = if (answer == "+" || answer == "-") did(answer == "+") else map.halts.find { it.id == answer }?.let(::tap) ?: false

    companion object {
        /** Questions before something else may join. */
        private const val BETWEEN = 2
        /** Questions since the last one joined, after which the next does however it went. */
        private const val MOST = 7
        /** Ways of two and three parts at the end. */
        const val ROUTES = 6

        fun replay(map: TownMap, seed: Int, answers: String) = WayRun(map, seed).also { r -> answers.split(' ').filter { it.isNotEmpty() }.forEach { r.take(it) } }
    }
}
