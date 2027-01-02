package app.guftagu

/**
 * A subject the learner may know well (P3-13): [clips] are recordings of real people explaining it, by id, and [questions] are what a guide can ask about it.
 * [topic] is the place in [Content.topics] of a speaking prompt on the same subject, or null when none is on it.
 */
data class Subject(val id: String, val title: Line, val topic: Int?, val clips: List<String>, val questions: List<Line>)

object Subjects {
    /** Reads topics_clips.txt: `# id | ur | hi | ro | en | topic`, then `= clip id` and `? ur | hi | ro | en` for each recording and question. */
    fun read(text: String): List<Subject> = Content.blocks(text).map { (h, body) ->
        fun of(c: Char) = body.filter { it[0] == c }.map { Content.cells(it.drop(1)) }
        Subject(h[0], Content.line(h.subList(1, 5)), h.getOrNull(5)?.toIntOrNull(), of('=').map { it[0] }, of('?').map { Content.line(it) })
    }
}
