package app.guftagu

/** How far a story made up by turns has come, by how many sentences it has. Each stretch has words to begin with and questions of its own in core/src/texts/turns.txt. */
enum class Stretch(val wire: String, val from: Int) { START("start", 0), MORE("more", 2), TWIST("twist", 5), END("end", 8) }

/**
 * Making up a story together, a sentence each ([TaleKind.TURNS]). Nobody writes the sentences out: the phone keeps whose turn it is and a few words for each, if they like,
 * so that the guide can tell the whole of it from those at the end, and be recorded.
 */
object ByTurns {
    /** How many sentences there are before it can end, and the most there is room for. */
    const val LEAST = 6
    const val MOST = 40

    /** The first sentence, for a story that the app begins. */
    fun opening(t: Tale): Line? = if (holdsText("turns.txt")) TURNS.all(TaleKind.TURNS.wire).find { it.first == t.about }?.second?.get(1)?.line(0) else null
    /** Whether sentence [n], from 0, is the learner's. They go on from a first sentence of the app's; where there is none, the guide begins. */
    fun mine(t: Tale, n: Int = t.part.turns.size) = (n % 2 == 0) == t.about.isNotEmpty()
    fun stretch(n: Int) = Stretch.entries.last { n >= it.from }
    /** A way to begin the next sentence, and a question that helps. [more] is how often they asked for another. */
    fun hint(t: Tale, more: Int = 0): Pair<Line, Line> {
        // Another story of the same length begins elsewhere, and so does the next sentence.
        val s = stretch(t.part.turns.size); val at = (t.at % 12).toInt() + t.part.turns.size + more
        fun of(what: String) = TURNS.of(TaleKind.TURNS.wire).filter { it[0] == "${s.wire} $what" }.let { it[at % it.size].line(1) }
        return of("way") to of("ask")
    }

    /** One more sentence has been said. [words] are to remember it by, and may be "". */
    fun said(p: TalePart, words: String) = if (p.turns.size >= MOST) p else p.copy(turns = p.turns + words.trim().take(Tales.LETTERS))
    fun undo(p: TalePart) = p.copy(turns = p.turns.dropLast(1))
    fun canEnd(p: TalePart) = p.turns.size >= LEAST
    /** What the guide goes by while telling all of it: what was put down, after the [first] sentence. Nothing if nobody put anything down. */
    fun cues(p: TalePart, first: String): List<String> = p.turns.filter { it.isNotEmpty() }.let { if (it.isEmpty() || first.isEmpty()) it else listOf(first) + it }
}
