package app.guftagu

import kotlin.math.abs
import kotlin.test.*

class DrawingsTest {
    private val content = Content { testFiles.getValue(it) }
    private val all = content.art.drawings
    private fun boxes(p: ArtPicture) = p.shapes.map { ArtPath(it.path).box }
    /** How often a shape in the colour [name] comes up, not counting edges. */
    private fun count(p: ArtPicture, name: String) = p.shapes.count { it.color == Drawings.colour(name) && it.width == 0f }

    @Test fun everyDrawingReadsAndIsDifferentFromTheRest() {
        assertTrue(all.pictures.size >= 140, "${all.pictures.size}")
        val same = all.pictures.entries.groupBy({ it.value.shapes }, { it.key }).values.filter { it.size > 1 }
        assertEquals(emptyList(), same, "drawn alike")
        // Every path is one that can be measured, so any of them can be put together.
        all.pictures.forEach { (name, p) -> assertTrue(p.shapes.isNotEmpty(), name); boxes(p) }
    }

    @Test fun nothingInAPictureIsCutOff() = testFiles.getValue("drawings.txt").lines().filter { it.startsWith("=") }.forEach { l ->
        Numbers.each(l.drop(1).substringBefore('|').trim()).forEach { name -> boxes(all.pictures.getValue(name)).forEach { b -> assertTrue(b.left >= -.1f && b.top >= -.1f && b.right <= 120.1f && b.bottom <= 80.1f, "$name: $b") } }
    }

    @Test fun aNumberFitsWhereItIsWritten() {
        for (words in listOf("big card:7", "big card:100", "big red note:500", "big tag:1000")) {
            val plain = all.picture(words.substringBefore(':')); val p = all.picture(words); val digits = p.shapes.drop(plain.shapes.size)
            assertEquals(words.substringAfter(':').length, digits.size, words); assertEquals(plain.shapes, p.shapes.take(plain.shapes.size))
            val paper = boxes(plain).reduce { a, b -> a.and(b) }; val b = boxes(ArtPicture(0, digits))
            b.forEach { assertTrue(it.left > paper.left + 3 && it.right < paper.right - 3 && it.top > paper.top + 3 && it.bottom < paper.bottom - 3, "$words: $it in $paper") }
            b.zipWithNext { x, y -> assertTrue(x.right < y.left, "$words: digits run together") }
        }
        assertFails { all.picture("cat:4") }; assertFails { all.picture("card:x") }
    }

    @Test fun thereAreAsManyAsWereAskedFor() = (1..Drawings.MOST).forEach { n ->
        val p = all.picture("$n red ball"); assertEquals(n, count(p, "red"))
        // They stand apart, or they couldn't be counted.
        val balls = p.shapes.filter { it.color == Drawings.colour("red") }.map { ArtPath(it.path).box }
        for (a in balls) for (b in balls) if (a !== b) assertTrue(a.right <= b.left || b.right <= a.left || a.bottom <= b.top || b.bottom <= a.top, "$n: $a and $b")
    }

    @Test fun onlyTheColourChanges() {
        val red = all.picture("red shirt"); val blue = all.picture("blue shirt")
        assertEquals(red.back, blue.back); assertEquals(red.shapes.map { it.path }, blue.shapes.map { it.path })
        assertTrue(count(red, "red") > 0 && count(red, "blue") == 0 && count(blue, "blue") > 0)
    }

    @Test fun coloursCanBeToldApart() {
        fun far(a: Long, b: Long) = listOf(16, 8, 0).sumOf { abs((a shr it and 0xFF) - (b shr it and 0xFF)).toInt() }
        val c = Drawings.TINTS.entries.toList()
        for (i in c.indices) for (j in 0 until i) assertTrue(far(c[i].value, c[j].value) >= 90, "${c[i].key} and ${c[j].key}")
    }

    @Test fun bigIsBiggerThanSmall() {
        fun high(words: String) = boxes(all.picture(words))[0].height
        assertTrue(high("big ball") > high("ball") * 1.2f); assertTrue(high("ball") > high("small ball") * 1.6f)
        val both = boxes(all.picture("big red ball + small red ball")); assertTrue(both.maxOf { it.height } > both.minOf { it.height } * 2)
    }

    @Test fun thingsAreWhereTheWordsSay() {
        fun ball(words: String, of: String = "blue box") = ArtPath(all.picture("red ball $words $of").shapes.first { it.color == Drawings.colour("red") }.path).box
        fun box(words: String) = boxes(ArtPicture(0, all.picture("red ball $words blue box").shapes.filter { it.color == Drawings.colour("blue") })).reduce { a, b -> a.and(b) }
        val table = boxes(ArtPicture(0, all.picture("red ball on blue table").shapes.filter { it.color == Drawings.colour("blue") })).reduce { a, b -> a.and(b) }
        assertEquals(table.top, ball("on", "table").bottom, 2f); assertTrue(ball("under", "table").top > table.top + 6)
        assertTrue(ball("beside").left > box("beside").right); assertTrue(ball("left of").right < box("left of").left); assertEquals(ball("beside"), ball("right of"))
        ball("between").let { assertTrue(it.left > 30 && it.right < 90) }
        // Whatever is behind is drawn first and shows above; whatever is in front is drawn last and stands lower.
        assertTrue(ball("behind").top < box("behind").top - 6); assertTrue(ball("in front of").bottom > box("in front of").bottom)
        fun order(words: String) = all.picture("red ball $words blue box").shapes.filter { it.width == 0f }.map { it.color }
        order("behind").let { assertTrue(it.indexOf(Drawings.colour("red")) < it.indexOf(Drawings.colour("blue"))) }
        order("in front of").let { assertTrue(it.indexOf(Drawings.colour("red")) > it.lastIndexOf(Drawings.colour("blue"))) }
        // What is inside is behind the front of the box, and stands out over it.
        order("in").let { assertTrue(it.indexOf(Drawings.colour("red")) in it.indexOf(Drawings.colour("blue")) + 1 until it.lastIndexOf(Drawings.colour("blue"))) }
        assertTrue(ball("in").top < box("in").top)
        assertEquals(3, count(all.picture("3 red ball on table"), "red"))
    }

    @Test fun aSceneTakesManyThingsInTheirPlaces() {
        val p = all.picture("tree at 20 70 50 + red ball at 60 74 10 + cat on table"); assertEquals(1, count(p, "red"))
        ArtPath(p.shapes.first { it.color == Drawings.colour("red") }.path).box.let { assertEquals(74f, it.bottom, .1f); assertEquals(10f, it.height, .2f); assertEquals(60f, it.middle, .1f) }
    }

    @Test fun drawingsMadeByTheProgramCanBeUsedToo() {
        val some = Drawings("# dog | FFFFFF\nC8553D* 0 M10,10h20v20h-20Z\nEBD9B4 0 M0,66h120v14h-120Z", "= dogs_2 | 2 blue dog")
        // The ground isn't part of the dog.
        assertEquals(2, count(some.pictures.getValue("dogs_2"), "blue")); assertEquals(0, count(some.pictures.getValue("dogs_2"), "sand"))
        assertEquals(2, some.pictures.getValue("dog").shapes.size)
    }

    @Test fun aMistakeSaysWhereItIs() {
        fun wrong(vararg parts: String, text: String) = assertFailsWith<IllegalArgumentException> { Drawings(text).pictures }.message.orEmpty().let { m -> parts.forEach { assertTrue(it in m, m) } }
        val cup = "# cup | sky\nwhite 0 circle 60 40 10\n"
        wrong("two", "saucer", text = "$cup= two | 2 saucer"); wrong("x", "colour", text = "$cup= x | red cup"); wrong("x", "20", text = "$cup= x | 21 cup")
        wrong("x", "\"in\"", text = "$cup= x | cup in cup"); wrong("cup", "marked ^", text = "# cup | sky | in 40 60 50\nwhite 0 circle 60 40 10"); wrong("x", "near", text = "$cup= x | cup near cup"); wrong("cup", "name of its own", text = "$cup= cup | 2 cup")
        wrong("hat", "purpel", text = "# hat | sky\npurpel 0 circle 60 40 10"); wrong("hat", "short", text = "# hat | sky\nred 0 circle 60 40")
        listOf("M1,2 & 3", "10,10h5", "M1,2h", "M1,2q3,4 5", "M1,2b3").forEach { p -> assertFailsWith<IllegalArgumentException>(p) { ArtPath(p) } }
    }

    @Test fun pathsAreMeasuredAndMoved() {
        fun box(path: String) = ArtPath(path).box
        assertEquals(ArtBox(10f, 20f, 40f, 60f), box("M10,20h30v40h-30Z")); assertEquals(ArtBox(10f, 20f, 40f, 60f), box("M10,20L40,60"))
        fun near(a: ArtBox, b: ArtBox) = listOf(a.left - b.left, a.top - b.top, a.right - b.right, a.bottom - b.bottom).forEach { assertTrue(abs(it) < .3f, "$a and $b") }
        near(ArtBox(34f, 14f, 86f, 66f), box("M34,40a26,26 0 1,1 52,0a26,26 0 1,1 -52,0Z"))
        near(ArtBox(0f, 0f, 20f, 10f), box("M0,10A10,10 0 0,1 20,10")); near(ArtBox(0f, 10f, 20f, 20f), box("M0,10A10,10 0 0,0 20,10"))
        near(ArtBox(0f, 5f, 20f, 15f), box("M0,10Q5,0 10,10T20,10"))
        for ((name, p) in all.pictures) for (s in p.shapes) { val a = box(s.path); val b = box(ArtPath(s.path).moved(.5f, 7f, -3f)); listOf(a.left / 2 + 7 - b.left, a.top / 2 - 3 - b.top, a.right / 2 + 7 - b.right, a.bottom / 2 - 3 - b.bottom).forEach { assertTrue(abs(it) < .6f, "$name: ${s.path}") } }
    }
}
