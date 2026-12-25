package app.guftagu

import kotlin.random.Random

/** One page of a picture book, read aloud from [start] to [end] seconds. [picture] is its number in the book. A page is [asked] about only if no other picture would fit what it says, and [beside] may stand among the wrong answers. */
data class Leaf(val start: Float, val end: Float, val picture: String, val asked: Boolean, val beside: Boolean, val line: Line)

/** A picture book read by a person, to look at and listen to before knowing much. [leaves] begins with its title. */
data class Book(val id: String, val title: String, val ur: String, val sub: String, val writer: String, val artist: String, val licence: String, val url: String, val leaves: List<Leaf>) {
    /** The whole reading as one recording, a line to a page. */
    var clip = Clip("book-$id", 1, title, sub, "Woman, reading aloud", leaves.last().end, emptyList(), leaves.map { Segment(it.start, it.end, -1, it.line) }, emptyList(), emptyList()); internal set
    val cover get() = picture(leaves[0])
    /** Where [leaf]'s picture is among the assets. */
    fun picture(leaf: Leaf) = "books/$id-${leaf.picture}.jpg"

    /** Pages to know again by ear, each among pictures of the same book, so that the words and not the style give it away. */
    fun rounds(luck: Random): List<Round> = leaves.filter { it.asked }.shuffled(luck).take(ROUNDS).map { l ->
        Round(l, (leaves.filter { it.beside && it.picture != l.picture }.distinctBy { it.picture }.shuffled(luck).take(3) + l).shuffled(luck)) }
    /** Which of [among] does [leaf] speak of? */
    data class Round(val leaf: Leaf, val among: List<Leaf>)

    /** Tells [store] what the answers showed: [right] were known by ear at the first try, and [wrong] not. */
    fun keep(store: Store, common: Map<String, Int>, words: Int, right: List<Line>, wrong: List<Line>) {
        right.forEach { Lexicon.followed(store, common, listOf(it), 0.5f) }; wrong.forEach { Lexicon.stopped(store, common, listOf(it), words, 0.5f) }; store.finish("book:$id") }

    companion object {
        const val ROUNDS = 5
        /** [times] say when each word is said. */
        fun read(text: String, times: String) = Content.blocks(text).map { (h, body) -> val by = Content.cells(body.first { it[0] == '@' }.drop(1))
                Book(h[0], h[2], h[3], h[4], by[0], by[1], by[2], by[3], body.filter { it[0] == '=' }.map { l -> val p = Content.cells(l.drop(1)); val mark = p[2].drop(2)
                    Leaf(p[0].toFloat(), p[1].toFloat(), p[2].take(2), mark == "+", mark.isNotEmpty(), Content.line(p.drop(3))) }) }
            .let { all -> val clips = Times.add(all.map { it.clip }, times); all.onEachIndexed { i, b -> b.clip = clips[i] } }
    }
}

/** A video on YouTube made for beginners, by somebody else: slow, about what can be seen, with hardly any English. Known only from what its maker calls it. [level] is 1 or 2. */
data class Watch(val level: Int, val video: String, val length: String, val title: String, val by: String) {
    companion object {
        fun read(text: String) = text.lines().filter { it.isNotBlank() }.map { l -> Content.cells(l).let { Watch(it[0].toInt(), it[1], it[2], it[3], it[4]) } }
        /** The one to go on with at [level]: the first not yet watched, or else the one watched longest ago. */
        fun next(all: List<Watch>, finished: Map<String, Long>, level: Int): Watch {
            val mine = all.filter { level < 2 || it.level == 2 }
            return mine.firstOrNull { "watch:${it.video}" !in finished } ?: all.firstOrNull { "watch:${it.video}" !in finished } ?: all.minBy { finished.getValue("watch:${it.video}") } }
    }
}
