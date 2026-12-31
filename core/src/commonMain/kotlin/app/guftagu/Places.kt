package app.guftagu

import kotlin.math.min
import kotlin.random.Random

/** Where the middle of something is on a board, the floor it stands on, and how high it is. */
data class Footing(val x: Float, val floor: Float, val high: Float) {
    /** The point to tap. */
    val y get() = floor - high / 2
}
/** A place on a board, such as under the table. [how] is how it lies to [by], which stands on the board. */
data class Site(val how: String, val by: String, val line: Line, val spot: Footing) { val id get() = "${how}_$by" }
/** Something to put in a place. [drawn] is what it looks like, in the words of drawings.txt. */
data class Movable(val drawn: String, val line: Line) { val id get() = drawn.substringAfterLast(' ') }

/** What to do now: see where a thing is, point at where it is said to be, or put it there. */
enum class Moving { LOOK, WHERE, PUT }
/** [places] and [things] are what is in play, and [at] says what stands where. Only while looking is the answer on the board. */
data class MoveStep(val part: Moving, val thing: Movable, val place: Site, val say: Line, val places: List<Site>, val things: List<Movable>, val at: Map<Site, Movable>) {
    /** How it is once the step is done, for a helper to compare with. */
    val after get() = at.filterValues { it != thing } + (place to thing)
}

/** A room, a market or a town to put things in. [putting] is the verb, and [stands] what is on the board already, each in its spot. The top of places.txt says how it is written. */
data class Board(val id: String, val title: String, val sub: String, val needs: String, val cover: String, private val putting: Line, private val scenery: List<String>, private val stands: List<Pair<String, Footing>>, val places: List<Site>, val things: List<Movable>) {
    val key get() = "$KIND:$id"

    /** "The ball is under the table." */
    fun isAt(t: Movable, p: Site) = Line("${t.line.ur} ${p.line.ur} ہے۔", "${t.line.hi} ${p.line.hi} है।", "${t.line.ro} ${p.line.ro} hai.", "${t.line.en.replaceFirstChar { it.uppercase() }} is ${p.line.en}.")
    /** "Put the ball under the table." */
    fun put(t: Movable, p: Site, now: Boolean = false) = Line("${if (now) "اب " else ""}${t.line.ur} ${p.line.ur} ${putting.ur}۔", "${if (now) "अब " else ""}${t.line.hi} ${p.line.hi} ${putting.hi}।", "${if (now) "ab " else ""}${t.line.ro} ${p.line.ro} ${putting.ro}.",
        if (now) "Now ${putting.en.lowercase()} ${t.line.en} ${p.line.en}." else "${putting.en} ${t.line.en} ${p.line.en}.")
    /** Every place once, each with a thing in it, to listen to again. */
    val lines get() = places.mapIndexed { n, p -> isAt(things[n % things.size], p) }

    /** The board with things [at] their places. What is behind something is drawn before it, and what is inside is drawn before its front. */
    fun picture(drawings: Drawings, at: Map<Site, Movable>): ArtPicture {
        val shapes = drawings.shapes(scenery).toMutableList()
        fun things(which: (Site) -> Boolean) = at.filterKeys(which).forEach { (p, t) -> shapes += drawings.standing(t.drawn, p.spot.x, p.spot.floor, p.spot.high, p.spot.high * WIDE) }
        stands.forEach { (name, s) ->
            things { it.by == name && it.how == "behind" }
            shapes += drawings.standing(name, s.x, s.floor, s.high, front = false)
            things { it.by == name && it.how == "in" }
            shapes += drawings.standing(name, s.x, s.floor, s.high, front = true)
            things { it.by == name && it.how != "behind" && it.how != "in" }
        }
        return ArtPicture(Drawings.colour("sky"), shapes)
    }
    /** Every drawing it takes. */
    val drawn get() = (stands.map { it.first } + things.map { it.id }).toSet()

    fun keep(store: Store, common: Map<String, Int>, words: Int, known: List<Line>, missed: List<Line>) {
        known.forEach { Lexicon.followed(store, common, listOf(it), 0.35f) }
        missed.forEach { Lexicon.stopped(store, common, listOf(it), words, 0.35f) }
        store.finish(key)
    }

    companion object {
        const val KIND = "put"
        /** How much wider than high a thing may be. */
        private const val WIDE = 1.7f
        private val HOW = setOf("on", "in", "under", "beside", "front", "behind")

        fun readAll(text: String): List<Board> = Content.blocks(text.lines().filter { !it.startsWith("//") }.joinToString("\n")).map { (h, body) ->
            fun of(mark: Char) = body.filter { it.startsWith(mark) }.map { Content.cells(it.drop(1)) }
            fun spot(s: String) = s.split(' ').map { it.toFloat() }.let { (x, floor, high) -> Footing(x, floor, high) }
            fun line(c: List<String>, from: Int) = Line(c[from], c[from + 1], c[from + 2], c[from + 3])
            val stands = of('+').map { it[0] to spot(it[1]) }
            Board(h[0], h[1], h[2], h[3], h[4], line(of('!').single(), 0), body.filter { it.startsWith('~') }.map { it.drop(1).trim() }, stands,
                of('-').map { c -> val (how, by) = c[0].split(' '); require(how in HOW && stands.any { it.first == by }) { "${h[0]}: can't tell where \"${c[0]}\" is" }; Site(how, by, line(c, 1), spot(c[5])) },
                of('=').map { Movable(it[0], line(it, 1)) })
        }

        /** What to do next: the first board not done yet, or else the one done longest ago, if that is three days or more. */
        fun next(all: List<Board>, store: Store, today: Long, skip: (String) -> Boolean = { false }): Board? = all.filter { !skip(it.key) }.let { l ->
            l.firstOrNull { it.key !in store.finished } ?: l.filter { today - store.finished.getValue(it.key) >= 3 }.minByOrNull { store.finished.getValue(it.key) }
        }
    }
}

/**
 * One session with a board, as docs/spec/phase-1.md sets out under P1-07. First the places: two to begin with, each shown with the first thing in it, and then pointed at by ear.
 * Another joins only once the newest has been found and nothing is left that was missed. Then the things: two to begin with, put where the voice says, and they stay there
 * until they're moved. The same [seed] and answers always give the same session, so a page can be closed and opened again.
 */
class MoveRun(val board: Board, seed: Int) {
    private val luck = Random(seed)
    /** How many places and things are in play. */
    var places = 0; private set
    var things = 1; private set
    private var putting = false
    private val at = mutableMapOf<Site, Movable>()
    private val found = mutableMapOf<Site, Int>()
    private val putIn = mutableSetOf<Site>()
    private val moved = mutableSetOf<Movable>()
    private val again = mutableListOf<Any>()
    private val everMissed = mutableSetOf<Any>()
    private var sinceJoined = 0
    private var asked = 0
    private var last: Any? = null

    /** Null once everything has been put everywhere. */
    var step: MoveStep? = join(); private set

    private val knownPlaces get() = board.places.filter { it !in everMissed && it in found }
    val known get() = knownPlaces.size
    val knownLines get() = knownPlaces.map { it.line } + moved.filter { it !in everMissed }.map { it.line }
    val missedLines get() = everMissed.map { if (it is Site) it.line else (it as Movable).line }
    /** The board as it stands. */
    val now: Map<Site, Movable> get() = at.toMap()
    /** From 0 to 1. */
    val progress get() = when { step == null -> 1f; !putting -> .6f * (places - 1) / board.places.size; else -> .6f + .4f * min(putIn.size / board.places.size.toFloat(), 1f) }

    /** A tap on [place], while looking or pointing. Says whether it was the right one. While looking, only the right one does anything. */
    fun tap(place: Site): Boolean {
        val s = step ?: return false; if (s.part == Moving.PUT || place !in s.places) return false
        return answer(place == s.place, if (place == s.place) emptyList() else listOf(s.place))
    }

    /** Puts [thing] in [place]. */
    fun put(thing: Movable, place: Site): Boolean {
        val s = step ?: return false; if (s.part != Moving.PUT || place !in s.places || thing !in s.things) return false
        val wrong = listOfNotNull(s.thing.takeIf { it != thing }, s.place.takeIf { it != place })
        return answer(wrong.isEmpty(), wrong)
    }

    /** What a helper saw: whether the learner did it with the real things. */
    fun did(right: Boolean): Boolean { val s = step ?: return false; return answer(right, if (right) emptyList() else if (s.part == Moving.PUT) listOf(s.thing, s.place) else listOf(s.place)) }

    private fun answer(right: Boolean, wrong: List<Any>): Boolean {
        val s = step ?: return false
        if (s.part == Moving.LOOK) {
            if (!right) return false
            if (putting) stand(s.thing, s.place)
            step = next(); return true
        }
        asked++; sinceJoined++
        if (!right) {
            everMissed.addAll(wrong); wrong.forEach { if (it !in again) again += it }
            // It is shown where it belongs, and then the asking goes on.
            step = look(s.thing, s.place); return false
        }
        again -= s.place
        if (s.part == Moving.WHERE) found[s.place] = (found[s.place] ?: 0) + 1
        else { again -= s.thing; stand(s.thing, s.place); putIn += s.place; moved += s.thing }
        step = next(); return true
    }

    /** Something new once the newest is known, or once it has been asked for so often that going on is kinder. */
    private fun next(): MoveStep? {
        if (places < 2) return join()
        val calm = again.isEmpty() && sinceJoined >= BETWEEN; val tired = sinceJoined >= MOST
        if (!putting) return when {
            !tired && !(calm && board.places[places - 1] in found) -> ask()
            places < board.places.size -> join()
            else -> { putting = true; again.clear(); asked = 0; meet() }
        }
        return when {
            things < board.things.size -> if (tired || calm && board.things.take(things).all { it in moved }) meet() else ask()
            calm && putIn.size == board.places.size || asked >= board.places.size * 2 -> null
            else -> ask()
        }
    }

    private fun stand(t: Movable, p: Site) { at.entries.filter { it.value == t }.map { it.key }.forEach { at -= it }; at[p] = t }

    /** Another place, with the first thing in it. */
    private fun join(): MoveStep { places++; sinceJoined = 0; return look(board.things[0], board.places[places - 1]) }
    /** Another thing, in a place that is known by now. */
    private fun meet(): MoveStep { things++; sinceJoined = 0; val t = board.things[things - 1]; return look(t, board.places.filter { it !in at }.random(luck)) }

    private fun look(t: Movable, p: Site) = MoveStep(Moving.LOOK, t, p, board.isAt(t, p), board.places.take(places), board.things.take(things), at.filterValues { it != t } + (p to t))

    private fun <T : Any> pick(from: List<T>, weight: (T) -> Int): T { var n = luck.nextInt(from.sumOf(weight)); return from.first { n -= weight(it); n < 0 } }

    private fun ask(): MoveStep {
        val inPlay = board.places.take(places)
        if (!putting) {
            val newest = inPlay.last()
            val p = if (newest !in found && sinceJoined >= 1 && last != newest) newest else pick(inPlay.filter { it != last }) { if (it in again || it == newest && it !in found) 4 else if ((found[it] ?: 0) < 2) 2 else 1 }
            last = p
            return MoveStep(Moving.WHERE, board.things[0], p, board.isAt(board.things[0], p), inPlay, board.things.take(1), emptyMap())
        }
        val tray = board.things.take(things); val free = inPlay.filter { it !in at }
        val t = pick(tray.filter { it != last }) { if (it in again || it !in moved) 4 else 1 }; last = t
        // Once everything is out, the places where nothing has been put yet come first.
        val fresh = free.filter { it !in putIn }
        val p = pick(if (things == board.things.size && again.none { it is Site }) fresh.ifEmpty { free } else free) { if (it in again) 6 else if (it !in putIn) 3 else 1 }
        return MoveStep(Moving.PUT, t, p, board.put(t, p, luck.nextBoolean()), inPlay, tray, at.toMap())
    }

    companion object {
        /** Questions before another place or thing may join. */
        private const val BETWEEN = 2
        /** Questions since the last one joined, after which the next does however it went. */
        private const val MOST = 5

        /** [answers] are ids of places tapped, "ball>under_table" for a thing put somewhere, and + or - from a helper, with spaces between. */
        fun replay(board: Board, seed: Int, answers: String) = MoveRun(board, seed).also { r -> answers.split(' ').filter { it.isNotEmpty() }.forEach { r.take(it) } }
    }

    /** Takes in one answer, written as [replay] says. */
    fun take(answer: String): Boolean {
        fun place(id: String) = board.places.find { it.id == id }
        return when {
            answer == "+" || answer == "-" -> did(answer == "+")
            '>' in answer -> { val t = board.things.find { it.id == answer.substringBefore('>') }; val p = place(answer.substringAfter('>')); t != null && p != null && put(t, p) }
            else -> place(answer)?.let(::tap) ?: false
        }
    }
}
