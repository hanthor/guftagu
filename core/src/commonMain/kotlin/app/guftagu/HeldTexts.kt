package app.guftagu

/** One of the files in core/src/texts. The phone apps carry them inside. The web version fetches each once a page needs it, so reading one before that is a mistake. */
internal expect fun heldText(name: String): String

/** Such a file: parts that begin with "# " and a name, each with a line for every thing in it and its pieces between bars. Lines that begin with "//" are notes for whoever edits it. */
internal class HeldTexts(name: String) {
    private val parts = LinkedHashMap<String, MutableList<List<String>>>().apply {
        heldText(name).lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("//") }.forEach { l ->
            if (l.startsWith("# ")) check(put(l.drop(2), ArrayList()) == null) { "$l comes twice" } else values.last().add(l.split("|").map { it.trim() })
        }
    }
    fun of(part: String): List<List<String>> = parts.getValue(part)
    /** The parts called [kind] and an id, by that id, in the order of the file. */
    fun all(kind: String): List<Pair<String, List<List<String>>>> = parts.filterKeys { it.startsWith("$kind ") }.map { (name, lines) -> name.substringAfter(' ') to lines }
}
/** The line whose Urdu is the piece at [at], with the other scripts and the English after it. */
internal fun List<String>.line(at: Int) = Line(this[at], this[at + 1], this[at + 2], this[at + 3])

/** Whether that file is here. On a phone it always is. */
internal expect fun holdsText(name: String): Boolean

/** What a learner and a helper do together. */
internal val SITTINGS by lazy { HeldTexts("sittings.txt") }
/** Subjects to argue, explain and give talks about. */
internal val STRETCH by lazy { HeldTexts("stretch.txt") }
/** Stories to make up by turns. */
internal val TURNS by lazy { HeldTexts("turns.txt") }
