package app.guftagu

/** Words somebody said in a recording, with our own checked text for them: the archives give no roman or English, and slip in places. */
data class Spoken(val from: Float, val to: Float, val line: Line)
/** A line picked by hand from the recording [clip], which comes in [pack]. [before] is what was said to them just before, where it helps. [mark] is where the form stands in its Urdu. [who] says who is speaking and to whom, where that shapes how it is said. */
data class RealLine(val clip: String, val pack: String, val said: Spoken, val before: Spoken?, val mark: IntRange?, val who: String = "")
/** Real lines that belong together: ways to do one thing with words, or lines with one form. [notice] says what they share, and [task] is what the learner then answers or tells. */
data class RealSet(val id: String, val title: Line, val notice: Line, val task: Line, val lines: List<RealLine>)
/** A proverb and a moment it fits. */
data class Proverb(val id: String, val moment: Line, val line: Line, val meaning: Line)

/**
 * Hand-picked lines out of the library, from real.txt. There "# talk", "# act", "# form" or "# say" and an id begin a set, ">" is its title or moment, "*" what
 * to notice or what it means, and "?" the task. "=" is a line: the recording, when it starts and ends, the pack, and the text, with the form in
 * brackets in the Urdu, and in an act who says it to whom. "<" after it is what was said just before.
 */
class Real(text: String) {
    private val all = Content.blocks(text)
    /** Phrases that keep a phone call going. */
    val talk = sets("talk")
    /** Asking, agreeing, turning down, saying sorry and promising, each said by several people to somebody above, below or beside them. */
    val acts = sets("act")
    /** About ten lines each with one form. */
    val forms = sets("form")
    val proverbs = all.filter { it.first[0] == "say" }.map { (h, body) ->
        fun of(c: Char) = Content.line(Content.cells(body.single { it[0] == c }.drop(1)))
        Proverb(h[1], of('>'), of('='), of('*'))
    }
    /** Every set that is heard from the recordings. */
    val recorded = talk + acts + forms
    /** What to tell with each form, kept with the telling. */
    val prompts = forms.map { Prompt("form-${it.id}", it.task, emptySet()) }

    private fun sets(kind: String) = all.filter { it.first[0] == kind }.map { (h, body) ->
        fun of(c: Char) = Content.line(Content.cells(body.single { it[0] == c }.drop(1)))
        val lines = mutableListOf<RealLine>()
        body.forEach { l -> val c = Content.cells(l.drop(1)); when (l[0]) {
            '=' -> { val line = Content.line(c.subList(4, 8)); val a = line.ur.indexOf('['); val b = line.ur.indexOf(']')
                lines += RealLine(c[0], c[3], Spoken(c[1].toFloat(), c[2].toFloat(), line.copy(ur = line.ur.replace("[", "").replace("]", ""))), null, if (a >= 0) a..b - 2 else null, c.getOrElse(8) { "" }) }
            '<' -> lines += lines.removeAt(lines.lastIndex).copy(before = Spoken(c[0].toFloat(), c[1].toFloat(), Content.line(c.drop(2))))
        } }
        RealSet(h[1], of('>'), of('*'), of('?'), lines)
    }

    companion object {
        /** The fewest lines worth starting with. */
        const val TALK = 2
        const val ACT = 3
        const val FORM = 5

        /** The lines of [set] that can be played now, each with its recording. */
        fun here(set: RealSet, library: Map<String, Clip>): List<Pair<RealLine, Clip>> = set.lines.mapNotNull { l -> library[l.clip]?.takeIf { l.said.to <= it.seconds + 0.5f }?.let { l to it } }

        /** Packs to fetch so that each of [sets] has [least] lines, [have] being here already: each time the one that brings most for its size. [sizes] are the packs on offer. */
        fun fetch(sets: List<RealSet>, have: Set<String>, least: Int, sizes: Map<String, Long>): List<String> {
            val got = mutableListOf<String>()
            fun lacks(s: RealSet, more: List<String>) = (least - s.lines.count { it.clip in have || it.pack in more }).coerceAtLeast(0)
            while (true) {
                val now = sets.sumOf { lacks(it, got) }; if (now == 0) return got
                got += (sizes.keys - got.toSet()).filter { p -> sets.sumOf { lacks(it, got + p) } < now }.maxByOrNull { p -> (now - sets.sumOf { lacks(it, got + p) }).toDouble() / sizes.getValue(p).coerceAtLeast(1) } ?: return got
            }
        }

        /** [s] as a part of [clip], with the time of each word where the library knows it and the words are the same in number. */
        fun segment(s: Spoken, clip: Clip): Segment {
            val at = clip.segments.find { s.from >= it.start - 0.1f && s.to <= it.end + 0.1f }
            val whole = at != null && s.from - at.start < 0.02f && at.end - s.to < 0.02f && words(at.line.hi) == words(s.line.hi)
            return Segment(s.from, s.to, at?.speaker ?: 0, s.line, if (whole) at.beats else "")
        }
        private fun words(hi: String) = Regex("\\S+").findAll(hi).count()
    }
}
