package app.guftagu

import kotlin.random.Random

/** One page of a picture book, read aloud from [start] to [end] seconds. [picture] is its number in the book. A page is [asked] about only if no other picture would fit what it says, and [beside] may stand among the wrong answers. [hiLine] is an optional everyday Hindustani/Hindi variant for learners at spectrum 0..2 outside Lucknow/Pakistan. */
data class Leaf(val start: Float, val end: Float, val picture: String, val asked: Boolean, val beside: Boolean, val line: Line, val hiLine: Line? = null) {
    /** Returns the register-appropriate line, preserving the Urdu/Lucknowi original at spectrum 3..4 or Lucknow/Pakistan focus. */
    fun lineFor(spectrum: Int, place: String = ""): Line =
        if (spectrum <= 2 && place !in URDU_PLACES && hiLine != null) hiLine else line

    companion object {
        val URDU_PLACES = setOf("Lucknow", "Pakistan")
    }
}

/** A picture book read by a person, to look at and listen to before knowing much. [leaves] begins with its title. */
data class Book(val id: String, val title: String, val ur: String, val sub: String, val writer: String, val artist: String, val licence: String, val url: String, val leaves: List<Leaf>) {
    /** The whole reading as one recording, a line to a page. */
    var clip = Clip("book-$id", 1, title, sub, "Woman, reading aloud", leaves.last().end, emptyList(), leaves.map { Segment(it.start, it.end, -1, it.line) }, emptyList(), emptyList()); internal set
    val cover get() = picture(leaves[0])
    /** Where [leaf]'s picture is among the assets. */
    fun picture(leaf: Leaf) = "books/$id-${leaf.picture}.jpg"
    /** True when the book has everyday Hindustani/Hindi variant lines active for [spectrum] and [place]. */
    fun hasHindiVariant(spectrum: Int, place: String = ""): Boolean =
        spectrum <= 2 && place !in Leaf.URDU_PLACES && leaves.any { it.hiLine != null }
    /** Recording id to check for optional Hindi-voiced narration, falling back to [clip.id]. */
    fun audioId(spectrum: Int, place: String = ""): String =
        if (hasHindiVariant(spectrum, place)) "book-$id-hi" else clip.id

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
        fun read(text: String, times: String) = Content.blocks(text).map { (h, body) ->
                val by = Content.cells(body.first { it[0] == '@' }.drop(1))
                val leaves = mutableListOf<Leaf>()
                for (l in body) {
                    if (l[0] == '=') {
                        val p = Content.cells(l.drop(1)); val mark = p[2].drop(2)
                        leaves += Leaf(p[0].toFloat(), p[1].toFloat(), p[2].take(2), mark == "+", mark.isNotEmpty(), Content.line(p.drop(3)))
                    } else if (l[0] == '~' && leaves.isNotEmpty()) {
                        leaves[leaves.lastIndex] = leaves.last().copy(hiLine = Content.line(Content.cells(l.drop(1))))
                    }
                }
                Book(h[0], h[2], h[3], h[4], by[0], by[1], by[2], by[3], leaves)
            }
            .let { all -> val clips = Times.add(all.map { it.clip }, times); all.onEachIndexed { i, b -> b.clip = clips[i] } }
    }
}

/** A video on YouTube made for beginners, by somebody else: slow, about what can be seen, with hardly any English. Known only from what its maker calls it. [level] is 1, 2 or 3, matching Phases 1–3. */
data class Watch(val level: Int, val video: String, val length: String, val title: String, val by: String, val register: String = "hi") {
    /** Whether the words are written on the picture: BookBox subtitles its stories, and Books That Speak shows the book's own pages. */
    val showsText get() = by.startsWith("BookBox") || by == "Books That Speak"
    /** How long it runs, to the whole minute above. */
    val minutes get() = length.split(":").fold(0) { t, p -> t * 60 + (p.toIntOrNull() ?: 0) }.let { maxOf(1, (it + 59) / 60) }
    companion object {
        fun read(text: String) = text.lines().filter { it.isNotBlank() }.map { l ->
            Content.cells(l).let { Watch(it[0].toInt(), it[1], it[2], it[3], it[4], it.getOrNull(5)?.ifBlank { "hi" } ?: "hi") }
        }
        /** The one to go on with at [phase] (or legacy [level]) and [spectrum]: the first matching not yet watched, else fallback. */
        fun next(all: List<Watch>, finished: Map<String, Long>, level: Int, phase: Int = 0, spectrum: Int = 2, meta: ContentMetadata = ContentMetadata.EMPTY): Watch {
            val target = when {
                phase in 1..3 -> phase
                phase >= 4 -> 3
                level <= 1 -> 1
                level == 2 -> 2
                else -> 3
            }
            val byPhase = all.filter { Curriculum.watchPhase(it, meta) == target }
            val byBoth = byPhase.filter { spectrum in Curriculum.watchRegister(it, meta) }
            val byReg = all.filter { spectrum in Curriculum.watchRegister(it, meta) }
            // On the learner's side of the spectrum, it stays there: the ones seen longest ago come round again before any from the other side.
            if (byReg.isNotEmpty()) return byBoth.firstOrNull { "watch:${it.video}" !in finished }
                ?: byReg.firstOrNull { "watch:${it.video}" !in finished }
                ?: byReg.minBy { finished.getValue("watch:${it.video}") }
            return byPhase.firstOrNull { "watch:${it.video}" !in finished }
                ?: all.firstOrNull { "watch:${it.video}" !in finished }
                ?: all.minBy { finished.getValue("watch:${it.video}") }
        }
    }
}
