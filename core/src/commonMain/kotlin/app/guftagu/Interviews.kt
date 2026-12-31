package app.guftagu

/** Phase 3A–4 structured interview, reminiscing, tour, and field-observation guide kinds. */
enum class InterviewKind(val wire: String, val label: String) {
    ROUTINE("routine", "Firsthand routines"),
    REMINISCE("reminisce", "Shared memories"),
    GRAND_TOUR("grand_tour", "Grand tour"),
    MINI_TOUR("mini_tour", "Mini tour"),
    LISTS("lists", "Lists of life"),
    OBSERVE("observe", "Observation & gaps");

    companion object {
        fun fromWire(w: String): InterviewKind = entries.find { it.wire == w } ?: GRAND_TOUR
    }
}

/** One structured Phase 3A–4 interview or walk-of-life tour parsed from interviews.txt. */
data class InterviewGuide(
    val id: String,
    val kind: InterviewKind,
    val phase: Int,
    val title: String,
    val line: Line,
    val questions: List<Line>,
    val probes: List<Line>,
    /** Where an everyday event happens. Only a [InterviewKind.ROUTINE] has one. */
    val area: EventArea? = null,
    /** The list it is on, if the pair put it there themselves; see [Lists]. */
    val list: ListKind? = null,
)

object Interviews {
    fun read(text: String): List<InterviewGuide> = Content.blocks(text).mapNotNull { (h, body) ->
        if (h.size < 7) return@mapNotNull null
        val questions = body.filter { it.startsWith("@") }.map { row ->
            Content.line(Content.cells(row.drop(1)))
        }
        val probes = body.filter { it.startsWith("*") }.map { row ->
            Content.line(Content.cells(row.drop(1)))
        }
        InterviewGuide(
            id = h[0],
            kind = InterviewKind.fromWire(h[1]),
            phase = (h[2].toIntOrNull() ?: 4).coerceIn(3, 4),
            title = h[3],
            line = Line(h[4], h[5], h[6], h[3]),
            questions = questions,
            probes = probes,
            area = if (h[1] == InterviewKind.ROUTINE.wire) EventArea.entries.find { it.wire == h.getOrNull(7) } ?: EventArea.HOME else null,
        )
    }
}
