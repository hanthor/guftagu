package app.guftagu

import kotlin.math.*

/** Where something stands in a drawing, or the room it takes up. */
data class ArtBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left; val height get() = bottom - top; val middle get() = (left + right) / 2
    fun and(o: ArtBox) = ArtBox(min(left, o.left), min(top, o.top), max(right, o.right), max(bottom, o.bottom))
}

/** An SVG path, to be measured, or moved and made larger or smaller. It begins with M, and the two flags of an arc stand apart from each other. */
class ArtPath(path: String) {
    private class Op(val letter: Char, val at: List<Float>)
    private val ops: List<Op> = buildList {
        val parts = TOKEN.findAll(path).map { it.value }.toList(); var i = 0
        require(parts.isNotEmpty() && parts[0] == "M" && REST.replace(TOKEN.replace(path, ""), "").isEmpty()) { "not a path: $path" }
        while (i < parts.size) {
            var letter = parts[i++][0]; val each = requireNotNull(TAKES[letter.uppercaseChar()]) { "not a path: $path" }
            val from = i; while (i < parts.size && !parts[i][0].isLetter()) i++
            val nums = parts.subList(from, i).map { it.toFloat() }
            require(if (each == 0) nums.isEmpty() else nums.isNotEmpty() && nums.size % each == 0) { "$letter has ${nums.size} numbers: $path" }
            if (each == 0) add(Op(letter, nums)) else nums.chunked(each).forEach { add(Op(letter, it)); if (letter == 'M') letter = 'L' else if (letter == 'm') letter = 'l' }
        }
    }

    /** The same path [by] times the size, then moved by [dx] and [dy]. */
    fun moved(by: Float, dx: Float, dy: Float) = ops.joinToString("") { op ->
        val still = op.letter.isLowerCase()
        fun x(v: Float) = n(v * by + if (still) 0f else dx)
        fun y(v: Float) = n(v * by + if (still) 0f else dy)
        val a = op.at
        op.letter + when (op.letter.uppercaseChar()) {
            'Z' -> ""; 'H' -> x(a[0]); 'V' -> y(a[0])
            'A' -> "${n(a[0] * by)},${n(a[1] * by)} ${n(a[2])} ${n(a[3])},${n(a[4])} ${x(a[5])},${y(a[6])}"
            else -> a.chunked(2).joinToString(" ") { "${x(it[0])},${y(it[1])}" }
        }
    }

    /** The room it takes up. Curves are followed in short steps, so it can be a hair too small. */
    val box: ArtBox by lazy {
        var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
        var x = 0f; var y = 0f; var startX = 0f; var startY = 0f; var bendX = 0f; var bendY = 0f; var before = ' '
        fun see(px: Float, py: Float) { l = min(l, px); r = max(r, px); t = min(t, py); b = max(b, py) }
        for (op in ops) {
            val up = op.letter.uppercaseChar(); val a = op.at; val ox = if (op.letter.isLowerCase()) x else 0f; val oy = if (op.letter.isLowerCase()) y else 0f
            // A smooth curve begins by going on the way the last one ended.
            val smooth = if (up == 'S') before in "CS" else before in "QT"
            val goX = if (smooth) 2 * x - bendX else x; val goY = if (smooth) 2 * y - bendY else y
            fun curve(p: List<Float>) {
                for (k in 1..STEPS) { val u = k.toFloat() / STEPS; var q = listOf(x, y) + p; while (q.size > 2) q = (0 until q.size - 2).map { q[it] + (q[it + 2] - q[it]) * u }; see(q[0], q[1]) }
                bendX = p[p.size - 4]; bendY = p[p.size - 3]; x = p[p.size - 2]; y = p[p.size - 1]
            }
            fun there() = a.mapIndexed { i, v -> v + if (i % 2 == 0) ox else oy }
            when (up) {
                'M' -> { x = a[0] + ox; y = a[1] + oy; startX = x; startY = y; see(x, y) }
                'L' -> { x = a[0] + ox; y = a[1] + oy; see(x, y) }
                'H' -> { x = a[0] + ox; see(x, y) }
                'V' -> { y = a[0] + oy; see(x, y) }
                'C', 'Q' -> curve(there())
                'S', 'T' -> curve(listOf(goX, goY) + there())
                'A' -> { arc(x, y, a, a[5] + ox, a[6] + oy, ::see); x = a[5] + ox; y = a[6] + oy }
                'Z' -> { x = startX; y = startY }
            }
            before = up
        }
        ArtBox(l, t, r, b)
    }

    companion object {
        private val TOKEN = Regex("[A-Za-z]|-?(?:\\d+\\.?\\d*|\\.\\d+)"); private val REST = Regex("[\\s,]")
        private val TAKES = mapOf('M' to 2, 'L' to 2, 'H' to 1, 'V' to 1, 'C' to 6, 'S' to 4, 'Q' to 4, 'T' to 2, 'A' to 7, 'Z' to 0)
        private const val STEPS = 12

        /** A number as short as it can be, the same on every kind of device. */
        fun n(v: Float): String {
            val h = (v * 100).roundToInt(); val whole = abs(h) / 100; val rest = abs(h) % 100
            return (if (h < 0) "-" else "") + whole + if (rest == 0) "" else "." + rest.toString().padStart(2, '0').trimEnd('0')
        }

        /** Points along an arc, found the way the SVG standard sets out. */
        private fun arc(x: Float, y: Float, a: List<Float>, toX: Float, toY: Float, see: (Float, Float) -> Unit) {
            see(toX, toY)
            var rx = abs(a[0]); var ry = abs(a[1]); if (rx == 0f || ry == 0f || x == toX && y == toY) return
            val turn = a[2] * PI.toFloat() / 180; val c = cos(turn); val s = sin(turn)
            val hx = (x - toX) / 2; val hy = (y - toY) / 2; val px = c * hx + s * hy; val py = -s * hx + c * hy
            val over = px * px / (rx * rx) + py * py / (ry * ry); if (over > 1) { rx *= sqrt(over); ry *= sqrt(over) }
            val under = rx * rx * py * py + ry * ry * px * px
            val f = sqrt(max(0f, (rx * rx * ry * ry - under) / under)) * if ((a[3] != 0f) == (a[4] != 0f)) -1 else 1
            val qx = f * rx * py / ry; val qy = -f * ry * px / rx
            val cx = c * qx - s * qy + (x + toX) / 2; val cy = s * qx + c * qy + (y + toY) / 2
            val from = atan2((py - qy) / ry, (px - qx) / rx); var by = atan2((-py - qy) / ry, (-px - qx) / rx) - from
            val full = 2 * PI.toFloat(); if (a[4] != 0f && by < 0) by += full else if (a[4] == 0f && by > 0) by -= full
            for (k in 1 until 2 * STEPS) { val w = from + by * k / (2 * STEPS); see(cx + rx * cos(w) * c - ry * sin(w) * s, cy + rx * cos(w) * s + ry * sin(w) * c) }
        }
    }
}

/**
 * One line of a drawing. [paint] when it takes the colour that is asked for, [shade] when it takes a darker one.
 * [alone] is left out once the thing is put with others, and [front] hides what is inside the thing.
 */
class ThingShape(val shape: ArtShape, val paint: Boolean, val shade: Boolean, private val scenery: Boolean, val front: Boolean) {
    val path by lazy { ArtPath(shape.path) }
    /** The ground is as wide as the picture, so it needs no mark. */
    val alone by lazy { scenery || path.box.width >= Art.WIDTH - 2 }
}

/** Something that can be coloured, counted and put with other things. [places] says where others can go: "on", "in" and "under", as left, right and floor, with the ceiling too for "under". "label" is the room for a number, as left, top, right and bottom. */
class Thing(val name: String, val back: Long, val shapes: List<ThingShape>, val places: Map<String, List<Float>>) {
    val box: ArtBox by lazy { shapes.filter { !it.alone }.ifEmpty { error("$name is nothing but scenery") }.map { s -> val w = s.shape.width / 2; s.path.box.let { ArtBox(it.left - w, it.top - w, it.right + w, it.bottom + w) } }.reduce { a, b -> a.and(b) } }
}

/**
 * Drawings written as text: those of drawings.txt, whose first lines say how, and of art.txt, which a program writes in the same way.
 * "# apple | sky" begins a thing, with a shape on each line after it. "= apples_red_3 | 3 red apple" makes a picture out of things, in words.
 */
class Drawings(vararg texts: String) {
    val things = LinkedHashMap<String, Thing>()
    private val made = LinkedHashMap<String, ArtPicture>()
    /** Every drawing by name: each thing by itself, and each picture made of them. */
    val pictures: Map<String, ArtPicture> get() = things.mapValues { (_, t) -> ArtPicture(t.back, t.shapes.map { it.shape }) } + made

    init {
        val arranged = mutableListOf<List<String>>(); var head: List<String>? = null; val body = mutableListOf<String>()
        fun close() { head?.let { h -> about(h[0]) { require(NAME.matches(h[0]) && h[0] !in things) { "needs a name of its own, in small letters, digits and _" }; things[h[0]] = thing(h, body) } }; body.clear() }
        texts.flatMap { it.lines() }.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("//") }.forEach { l ->
            when { l[0] == '#' -> { close(); head = Content.cells(l.drop(1)) }; l[0] == '=' -> arranged += Content.cells(l.drop(1)); else -> body += l }
        }
        close()
        arranged.flatMap { a -> Numbers.each(a[0]).map { name -> listOf(name) + a.drop(1).mapIndexed { i, c -> if (i == 0) c.replace("@", Numbers.of(name)?.toString() ?: "@") else c } } }.forEach { a -> about(a[0]) {
            require(NAME.matches(a[0]) && a[0] !in things && a[0] !in made) { "needs a name of its own, in small letters, digits and _" }
            made[a[0]] = picture(a[1], a.getOrNull(2)?.let(::colour))
        } }
    }

    private fun thing(h: List<String>, body: List<String>): Thing {
        require(body.isNotEmpty()) { "has no shapes" }
        val places = h.drop(2).associate { p -> val w = p.split(' '); require(w[0] != "in" || body.any { "^ " in it }) { "needs a shape marked ^ to be in front of what is inside" }; require(w[0] in PLACES && w.size == PLACES.getValue(w[0]) + 1) { "can't tell what \"$p\" means" }; w[0] to w.drop(1).map { it.toFloat() } }
        return Thing(h[0], colour(h[1]), body.map(::shape), places)
    }

    private fun shape(line: String): ThingShape {
        val (paint, width, what) = line.split(' ', limit = 3).also { require(it.size == 3) { "\"$line\" should be a colour, a width and a shape" } }
        val name = paint.trimEnd(*MARKS); val marks = paint.drop(name.length)
        return ThingShape(ArtShape(colour(name), width.toFloat(), outline(what)), '*' in marks, '+' in marks, '~' in marks, '^' in marks)
    }

    /** A picture from words such as "2 small red cup on table". See the top of drawings.txt. */
    fun picture(words: String, back: Long? = null): ArtPicture {
        val parts = words.split(" + ").map(::part); val placed = parts.filter { it.at != null }; val free = parts - placed.toSet()
        val shapes = mutableListOf<ArtShape>()
        val related = free.firstOrNull { it.how != null }
        if (related != null) {
            require(free.size == 1) { "only one thing can be on, in or beside another; give the rest a place with \"at\"" }
            shapes += ArtShape(colour("sand"), 0f, "M0,64h120v16h-120Z")
        }
        placed.forEach { p -> val (x, floor, height) = p.at!!; draw(p.what, x, floor, height / p.what.thing.box.height, shapes) }
        if (related != null) relate(related, shapes)
        else free.forEachIndexed { i, p -> val w = (Art.WIDTH - 2 * EDGE) / free.size; spread(p, ArtBox(EDGE + w * i, EDGE, EDGE + w * (i + 1), Art.HEIGHT - EDGE), shapes) }
        return ArtPicture(back ?: colour("sky"), shapes)
    }

    /** Shapes that belong to no thing, such as a wall and a floor. */
    fun shapes(lines: List<String>): List<ArtShape> = lines.map { shape(it).shape }

    /** One thing, such as "red ball", with its middle at [x], standing on [floor], at most [high] high and [wide] wide. [front] is only what hides the things inside it, or only the rest. */
    fun standing(words: String, x: Float, floor: Float, high: Float, wide: Float = Art.WIDTH, front: Boolean? = null): List<ArtShape> {
        val p = part(words); require(p.count == 1 && p.how == null && p.at == null) { "\"$words\" should be one thing" }
        return buildList { draw(p.what, x, floor, fit(p.what.thing, wide, high), this, front) }
    }

    /** A thing with its size and colour. */
    private class What(val thing: Thing, val size: Float, val colour: Long?)
    private class Part(val count: Int, val what: What, val how: String?, val other: What?, val at: List<Float>?)

    private fun part(words: String): Part {
        val w = JOINED.entries.fold(" $words ") { s, (long, short) -> s.replace(" $long ", " $short ") }.trim().split(' ').toMutableList()
        fun what(): What {
            val size = w.firstOrNull()?.let { SIZES[it] }?.also { w.removeAt(0) } ?: NORMAL
            val colour = w.firstOrNull()?.let { TINTS[it] }?.also { w.removeAt(0) }
            val name = w.removeFirstOrNull() ?: error("\"$words\" names nothing")
            val bare = name.substringBefore(':'); val plain = things[bare] ?: error("there is no thing called \"$bare\"")
            val t = if (':' in name) numbered(plain, name.substringAfter(':')) else plain
            require(colour == null || t.shapes.any { it.paint }) { "$name has no shape marked * to take a colour" }
            return What(t, size, colour)
        }
        val count = w.first().toIntOrNull()?.also { w.removeAt(0); require(it in 1..MOST) { "can only count from 1 to $MOST" } } ?: 1
        val what = what(); val how = w.removeFirstOrNull() ?: return Part(count, what, null, null, null)
        if (how == "at") {
            require(count == 1 && what.size == NORMAL && w.size == 3) { "\"at\" takes the middle, the floor and the height of one thing" }
            return Part(1, what, null, null, w.map { it.toFloat() })
        }
        require(how in RELATIONS) { "can't tell what \"$how\" means" }
        val other = what(); require(w.isEmpty()) { "can't tell what \"${w.joinToString(" ")}\" means" }
        return Part(count, what, how, other, null)
    }

    /** [t] with a number on it, as large as there is room for. */
    private fun numbered(t: Thing, number: String): Thing {
        val room = t.places["label"]?.let { ArtBox(it[0], it[1], it[2], it[3]) } ?: error("${t.name} doesn't say where its \"label\" goes")
        require(number.isNotEmpty() && number.all { it.isDigit() }) { "\"$number\" is not a number" }
        val digits = number.map { things.getValue("digit_$it") }; val gap = 7f
        val by = min(room.height / digits.maxOf { it.box.height }, room.width / (digits.sumOf { it.box.width.toDouble() }.toFloat() + gap * (digits.size - 1)))
        var x = room.middle - (digits.sumOf { it.box.width.toDouble() }.toFloat() + gap * (digits.size - 1)) * by / 2; val middle = (room.top + room.bottom) / 2
        val shapes = digits.flatMap { d ->
            val dx = x - d.box.left * by; val dy = middle - (d.box.top + d.box.bottom) / 2 * by; x += (d.box.width + gap) * by
            d.shapes.map { ThingShape(ArtShape(it.shape.color, it.shape.width * by, it.path.moved(by, dx, dy)), paint = false, shade = false, scenery = false, front = false) }
        }
        return Thing("${t.name}:$number", t.back, t.shapes + shapes, t.places)
    }

    /** Draws one thing [by] times its size, standing on [floor] with its middle at [x]. [front] is only what hides the things inside it, or only the rest. */
    private fun draw(w: What, x: Float, floor: Float, by: Float, into: MutableList<ArtShape>, front: Boolean? = null) {
        val dx = x - w.thing.box.middle * by; val dy = floor - w.thing.box.bottom * by
        w.thing.shapes.filter { !it.alone && (front == null || it.front == front) }.forEach { s ->
            val path = s.path.moved(by, dx, dy); val width = s.shape.width * by; val dark = w.colour?.let(::darker)
            into += ArtShape(if (w.colour != null && s.paint) w.colour else if (dark != null && s.shade) dark else s.shape.color, width, path)
            // An edge, so that a white cup can be seen on a pale ground.
            if (dark != null && s.paint && width == 0f) into += ArtShape(dark, OUTLINE, path)
        }
    }

    private fun fit(t: Thing, width: Float, height: Float) = min(width / t.box.width, height / t.box.height)

    /** As many as are asked for, in rows, as large as the room allows. */
    private fun spread(p: Part, room: ArtBox, into: MutableList<ArtShape>) {
        val gap = if (p.count == 1) 0f else GAP
        // Rows of about the same length are the easiest to count.
        val rows = (1..p.count).maxBy { r -> val across = (p.count + r - 1) / r; fit(p.what.thing, room.width / across - gap, room.height / r - gap) }
        val across = (p.count + rows - 1) / rows; val w = room.width / across; val h = room.height / rows; val by = fit(p.what.thing, w - gap, h - gap) * p.what.size
        // The rows and columns stand close together, however wide the picture is.
        val stepX = min(w, p.what.thing.box.width * by * 1.35f + gap); val stepY = min(h, p.what.thing.box.height * by * 1.2f + gap)
        val middleY = (room.top + room.bottom) / 2
        for (r in 0 until rows) {
            val here = min(across, p.count - r * across)
            for (k in 0 until here) draw(p.what, room.middle + (k - (here - 1) / 2f) * stepX, middleY + (r - (rows - 1) / 2f) * stepY + p.what.thing.box.height * by / 2, by, into)
        }
    }

    /** One thing on, in, under, beside, between, behind or in front of another. */
    private fun relate(p: Part, into: MutableList<ArtShape>) {
        val t = p.what.thing; val o = p.other!!; val ot = o.thing
        /** A row of them from [left] to [right], standing on [floor] and at most [height] high. */
        fun row(left: Float, right: Float, floor: Float, height: Float) {
            val each = (right - left) / p.count; val by = fit(t, each * .94f, height) * p.what.size; val step = min(each, t.box.width * by * 1.15f)
            for (k in 0 until p.count) draw(p.what, (left + right) / 2 + (k - (p.count - 1) / 2f) * step, floor, by, into)
        }
        fun place(name: String) = ot.places[name] ?: error("${ot.name} doesn't say where \"$name\" is")
        when (p.how) {
            "on", "in", "under" -> {
                val by = fit(ot, if (p.how == "under") 104f else 84f, if (p.how == "under") 58f else 42f) * (if (o.size == NORMAL) 1f else o.size)
                val at = place(p.how); fun x(v: Float) = Art.WIDTH / 2 + (v - ot.box.middle) * by
                fun y(v: Float) = FLOOR + (v - ot.box.bottom) * by
                if (p.how == "in") {
                    draw(o, Art.WIDTH / 2, FLOOR, by, into, front = false)
                    // Most of it stands out over the edge, or nobody could see it.
                    val edge = y(ot.shapes.filter { it.front }.minOf { it.path.box.top }); val each = (x(at[1]) - x(at[0])) / p.count
                    val size = fit(t, each * .94f, (edge - EDGE) * 1.6f) * p.what.size
                    for (k in 0 until p.count) draw(p.what, x(at[0]) + each * (k + .5f), min(y(at[2]), edge + t.box.height * size * .38f), size, into)
                    draw(o, Art.WIDTH / 2, FLOOR, by, into, front = true)
                } else {
                    draw(o, Art.WIDTH / 2, FLOOR, by, into)
                    if (p.how == "on") row(x(at[0]), x(at[1]), y(at[2]) + 1, y(at[2]) - EDGE) else row(x(at[0]), x(at[1]), y(at[3]) + 1, (at[3] - at[2]) * by)
                }
            }
            "beside", "right", "left" -> {
                val mirror = p.how == "left"; val by = fit(ot, 54f, 58f) * (if (o.size == NORMAL) 1f else o.size)
                draw(o, if (mirror) 86f else 34f, FLOOR, by, into); if (mirror) row(6f, 54f, FLOOR, 40f) else row(66f, 114f, FLOOR, 40f)
            }
            "between" -> {
                val by = fit(ot, 34f, 54f) * (if (o.size == NORMAL) 1f else o.size)
                draw(o, 21f, FLOOR, by, into); draw(o, 99f, FLOOR, by, into); row(40f, 80f, FLOOR, 38f)
            }
            "front" -> { draw(o, Art.WIDTH / 2, 66f, fit(ot, 90f, 56f), into); row(30f, 90f, 77f, 34f) }
            "behind" -> {
                val by = fit(ot, 76f, 34f); val top = FLOOR - ot.box.height * by; val each = 100f / p.count; val size = fit(t, each, 54f) * if (p.what.size == NORMAL) .9f else p.what.size
                // The top of it looks over whatever is in front.
                val floor = min(FLOOR - 8, top + t.box.height * size * .4f)
                for (k in 0 until p.count) draw(p.what, Art.WIDTH / 2 + (k - (p.count - 1) / 2f) * min(each, t.box.width * size * 1.1f), floor, size, into)
                draw(o, Art.WIDTH / 2, FLOOR, by, into)
            }
        }
    }

    companion object {
        private val NAME = Regex("[a-z][a-z0-9_]*"); private val MARKS = charArrayOf('*', '+', '~', '^')
        /** How many numbers each place takes. */
        private val PLACES = mapOf("on" to 3, "in" to 3, "under" to 4, "label" to 4)
        private val JOINED = mapOf("in front of" to "front", "left of" to "left", "right of" to "right")
        private val RELATIONS = setOf("on", "in", "under", "beside", "left", "right", "between", "behind", "front")
        private const val NORMAL = .8f
        private val SIZES = mapOf("big" to 1f, "small" to .4f)
        const val MOST = 20
        private const val EDGE = 6f; private const val GAP = 3f; private const val FLOOR = 74f; private const val OUTLINE = 1.4f

        /** Only the things called [names], cut out of [texts], for a page that has no use for the rest. */
        fun only(names: Set<String>, vararg texts: String): String = buildList {
            var on = false
            texts.flatMap { it.lines() }.filter { it.isNotBlank() && !it.startsWith("//") }.forEach { l ->
                if (l[0] == '#') on = Content.cells(l.drop(1))[0] in names else if (l[0] == '=') on = false
                if (on) add(l)
            }
        }.joinToString("\n")

        /** The colours a thing can be asked for in. They are the plain ones, far enough apart to be told from each other. */
        val TINTS = mapOf("red" to 0xFFD0342C, "orange" to 0xFFF0862B, "yellow" to 0xFFF7D63E, "green" to 0xFF3E9B4F, "blue" to 0xFF2F66C4, "purple" to 0xFF7D4FA8,
            "pink" to 0xFFF29BBB, "brown" to 0xFF7A4A2B, "black" to 0xFF22262B, "white" to 0xFFFFFFFF, "grey" to 0xFF8A9197)
        /** The colours the app's own drawings are made in, as in tools/art/draw.py. */
        private val INKS = mapOf("navy" to 0xFF1F3A4D, "teal" to 0xFF2F6B5E, "gold" to 0xFFE9B44C, "clay" to 0xFFC8553D, "cream" to 0xFFFBF1DD, "rose" to 0xFFE3A18F, "mint" to 0xFFBFD8CF,
            "sky" to 0xFFC9DDE6, "sand" to 0xFFEBD9B4, "dark" to 0xFF14293A, "wood" to 0xFF8A5A3C, "tan" to 0xFFB27B54)

        fun colour(name: String): Long = INKS[name] ?: TINTS[name] ?: if (Regex("[0-9A-F]{6}").matches(name)) 0xFF000000 or name.toLong(16) else error("there is no colour called \"$name\"")
        private fun darker(c: Long): Long {
            fun part(by: Int) = ((c shr by and 0xFF) * 62 / 100) shl by
            return 0xFF000000 or part(16) or part(8) or part(0)
        }

        /** "circle 60 40 12", "oval 60 40 20 12", "box 20 30 80 10" with a fifth number to round its corners, "poly 0,0 10,0 5,8", or a path. */
        private fun outline(what: String): String {
            val w = what.split(' ', ','); fun f(i: Int) = w.getOrNull(i)?.toFloatOrNull() ?: error("\"$what\" is short of a number")
            val n = ArtPath::n
            fun oval(x: Float, y: Float, rx: Float, ry: Float) = "M${n(x - rx)},${n(y)}a${n(rx)},${n(ry)} 0 1,1 ${n(2 * rx)},0a${n(rx)},${n(ry)} 0 1,1 ${n(-2 * rx)},0Z"
            return when (w[0]) {
                "circle" -> oval(f(1), f(2), f(3), f(3))
                "oval" -> oval(f(1), f(2), f(3), f(4))
                "box" -> { val (x, y, wide) = listOf(f(1), f(2), f(3)); val high = f(4); val r = if (w.size > 5) f(5) else 0f
                    if (r == 0f) "M${n(x)},${n(y)}h${n(wide)}v${n(high)}h${n(-wide)}Z" else { fun turn(a: Float, b: Float) = "a${n(r)},${n(r)} 0 0,1 ${n(a)},${n(b)}"
                        "M${n(x + r)},${n(y)}h${n(wide - 2 * r)}${turn(r, r)}v${n(high - 2 * r)}${turn(-r, r)}h${n(2 * r - wide)}${turn(-r, -r)}v${n(2 * r - high)}${turn(r, -r)}Z" } }
                "poly" -> { require(w.size >= 7 && w.size % 2 == 1) { "\"$what\" needs three corners or more" }; (1 until w.size step 2).joinToString("L", "M", "Z") { "${n(f(it))},${n(f(it + 1))}" } }
                else -> what
            }
        }
        private inline fun <T> about(name: String, make: () -> T): T = try { make() } catch (e: Exception) { throw IllegalArgumentException("The drawing $name: ${e.message}", e) }
    }
}
