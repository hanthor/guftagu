package app.guftagu

import kotlin.math.min
import kotlin.random.Random

/** Two pictures of one board. When things are to be put in their places, [mine] is how it should be and [theirs] is bare. When the two differ, each side sees its own. */
data class HalfScene(val board: Board, val mine: Map<Site, Movable>, val theirs: Map<Site, Movable>) {
    /** The picture that [role] has. */
    fun of(role: BarrierRole) = if (role == BarrierRole.HELPER || role == BarrierRole.PEER_A) mine else theirs
    /** The picture that the partner of [role] has. */
    fun across(role: BarrierRole) = if (of(role) === mine) theirs else mine
    /** What there is at [site] in the picture [at]. */
    fun line(at: Map<Site, Movable>, site: Site): Line = at[site]?.let { board.isAt(it, site) } ?: site.line.let { p ->
        Line("${p.ur} کچھ نہیں ہے۔", "${p.hi} कुछ नहीं है।", "${p.ro} kuchh nahin hai.", "There's nothing ${p.en}.")
    }
}

/** A place on a sheet to draw on: its middle, its floor, and the room there is. */
data class Corner(val line: Line, val x: Float, val floor: Float, val wide: Float, val high: Float)
/** Something on a drawing: [count] of a thing, [drawn] as in drawings.txt, at a [size] from 0 to 1. */
data class SheetPart(val drawn: String, val name: Line, val at: Corner, val count: Int, val size: Float, val line: Line) {
    fun shapes(drawings: Drawings): List<ArtShape> { val each = at.wide / count
        return (0 until count).flatMap { drawings.standing(drawn, at.x + (it - (count - 1) / 2f) * each, at.floor, at.high * size, each * .92f) } }
}

/** What halves.txt says, for three of the games in [Barrier]. [boards] are those of places.txt. */
class Halves(text: String, private val boards: List<Board>) {
    private class Thing(val board: String, val drawn: String, val feminine: Boolean, val colours: List<String>, val name: Line)
    private class Drawable(val drawn: String, val feminine: Boolean, val one: Line, val many: Line?)

    private val rows = text.lines().filter { it.isNotBlank() && !it.startsWith("//") }.groupBy({ it[0] }, { Content.cells(it.drop(1)) })
    private fun of(mark: Char) = rows[mark].orEmpty()
    private fun line(c: List<String>, from: Int) = Line(c[from], c[from + 1], c[from + 2], c[from + 3])
    /** What each game asks of the one who tells, and of the one who asks. */
    val cues = of('?').associate { c -> c[0] to (line(c, 1) to line(c, 5)) }
    /** Each colour as it is said of a masculine and of a feminine thing. */
    private val colours = of('*').associate { c -> c[0] to (Line(c[1], c[2], c[3], c[0]) to Line(c[4], c[5], c[6], c[0])) }
    private val things = of('+').map { c -> Thing(c[0], c[1], gender(c[2]), c[3].split(' ').onEach { require(it in colours) { "no colour called $it" } }, line(c, 4)) }
    val corners = of('@').map { c -> val (x, floor, wide, high) = c[5].split(' ').map { it.toFloat() }; Corner(line(c, 1), x, floor, wide, high) }
    private val drawables = of('=').map { c -> Drawable(c[0], gender(c[1]), line(c, 2), if (c.size > 6) line(c, 6) else null) }
    /** Whether the games can be played. A language without boards doesn't have them. */
    val ready = boards.isNotEmpty() && things.isNotEmpty() && drawables.isNotEmpty()
    /** Every drawing it takes, besides those of the boards. */
    val drawn get() = (things.map { it.drawn } + drawables.map { it.drawn }).toSet()

    private fun gender(s: String): Boolean { require(s == "m" || s == "f") { "\"$s\" should be m or f" }; return s == "f" }
    private fun board(seed: Int) = boards[seed % boards.size]

    /** A board with four things, each in a place of its own. */
    fun arranged(seed: Int, luck: Random): HalfScene = board(seed).let { b -> HalfScene(b, b.places.shuffled(luck).zip(b.things.shuffled(luck)).toMap(), emptyMap()) }

    private fun coloured(t: Thing, colour: String): Movable { val c = colours.getValue(colour).let { if (t.feminine) it.second else it.first }; val n = t.name
        return Movable("$colour ${t.drawn}", Line("${c.ur} ${n.ur}", "${c.hi} ${n.hi}", "${c.ro} ${n.ro}", "the ${c.en} ${n.en}")) }

    /** Two pictures of one board. In one place the colour differs, in one the thing does, and in one there is nothing on one side. No thing is twice on a picture in the same colour. */
    fun differing(seed: Int, luck: Random): HalfScene {
        val b = board(seed); val all = things.filter { it.board == b.id }.flatMap { t -> t.colours.map { c -> Triple(t.drawn, c, coloured(t, c)) } }
        while (true) {
            val deck = all.shuffled(luck); val places = b.places.shuffled(luck).take(min(b.places.size - 1, MOST)); val a = places.zip(deck).toMap(); val left = deck.drop(places.size)
            val hue = left.firstOrNull { it.first == a.getValue(places[0]).first } ?: continue
            val other = left.firstOrNull { it !== hue && it.first != a.getValue(places[1]).first && it.second == a.getValue(places[1]).second } ?: continue
            val one = a.mapValues { it.value.third }; val two = one + (places[0] to hue.third) + (places[1] to other.third)
            // In the order the places are met, so that the order gives nothing away.
            fun sorted(m: Map<Site, Movable>) = b.places.filter { it in m }.associateWith { m.getValue(it) }
            return if (luck.nextBoolean()) HalfScene(b, sorted(one - places[2]), sorted(two)) else HalfScene(b, sorted(one), sorted(two - places[2]))
        }
    }

    /** A drawing of four things, each in a corner of its own or in the middle: one, two or three of them, or a big or a small one. */
    fun sheet(luck: Random): List<SheetPart> = corners.shuffled(luck).take(PARTS).zip(drawables.shuffled(luck)).map { (at, d) ->
        val w = at.line; val f = d.feminine
        fun part(count: Int, size: Float, say: Line) = SheetPart(d.drawn, d.one, at, count, size,
            (if (count == 1) Triple("ہے", "है", "hai") else Triple("ہیں", "हैं", "hain")).let { (u, h, r) -> Line("${w.ur} ${say.ur} $u۔", "${w.hi} ${say.hi} $h।", "${w.ro} ${say.ro} $r.", "${w.en.replaceFirstChar { it.uppercase() }} there ${if (count == 1) "is" else "are"} ${say.en}.") })
        val one = d.one; val many = d.many ?: return@map part(1, NORMAL, one)
        // Three of them would be too small to see in the middle.
        when (val n = luck.nextInt(if (at.wide < 32) 4 else 5)) {
            0 -> part(1, 1f, if (f) Line("ایک بڑی ${one.ur}", "एक बड़ी ${one.hi}", "ek bari ${one.ro}", "a big ${one.en}") else Line("ایک بڑا ${one.ur}", "एक बड़ा ${one.hi}", "ek bara ${one.ro}", "a big ${one.en}"))
            1 -> part(1, SMALL, if (f) Line("ایک چھوٹی ${one.ur}", "एक छोटी ${one.hi}", "ek chhoti ${one.ro}", "a small ${one.en}") else Line("ایک چھوٹا ${one.ur}", "एक छोटा ${one.hi}", "ek chhota ${one.ro}", "a small ${one.en}"))
            2 -> part(1, NORMAL, Line("ایک ${one.ur}", "एक ${one.hi}", "ek ${one.ro}", "${if (one.en[0] in "aeiou") "an" else "a"} ${one.en}"))
            3 -> part(n - 1, NORMAL, Line("دو ${many.ur}", "दो ${many.hi}", "do ${many.ro}", "two ${many.en}"))
            else -> part(n - 1, NORMAL, Line("تین ${many.ur}", "तीन ${many.hi}", "teen ${many.ro}", "three ${many.en}"))
        }
    }

    companion object {
        /** The most things on one of the pictures that differ, how many things are on a drawing, and how many places differ. */
        private const val MOST = 6; const val PARTS = 4; const val DIFFERENT = 3
        private const val NORMAL = .75f; private const val SMALL = .42f
        val NONE = Halves("", emptyList())
    }
}
