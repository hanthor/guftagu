package app.guftagu

/**
 * When each word of a recording is said. The archives time only whole lines; a speech model worked these out, and where it wasn't sure
 * a line has none. A file has "#" and the recording's id, then one row for each of its lines, empty if not known. In a row each word of
 * the Devanagari has one character: the time since the word before, or since the start of the line, in steps of 0.02 seconds counted from
 * "0". "~" adds [LONG] steps to the word after it.
 */
object Times {
    private const val STEP = 0.02f
    private const val LONG = '~' - '0'

    /** Seconds from the start of the line to each word. */
    fun read(row: String): List<Float> {
        var at = 0
        return buildList { row.forEach { c -> at += c - '0'; if (c != '~') add(at * STEP) } }
    }

    /** Packs word start times (in seconds from segment start) into the compact format read by [read]. */
    fun pack(starts: List<Float>): String = buildString {
        var prevSteps = 0
        starts.forEach { t ->
            val steps = kotlin.math.round(t.coerceAtLeast(0f) / STEP).toInt()
            var delta = (steps - prevSteps).coerceAtLeast(0)
            prevSteps += delta
            while (delta > LONG) { append('~'); delta -= LONG }
            append(('0'.code + delta).toChar())
        }
    }

    fun parse(text: String): Map<String, List<String>> = buildMap {
        var rows = mutableListOf<String>()
        text.trimEnd('\n').lines().forEach { l -> if (l.startsWith("#")) { rows = mutableListOf(); put(l.drop(1), rows) } else rows += l }
    }

    /** [clips] with their words timed. A line that has more or fewer words now than when it was timed goes without. */
    fun add(clips: List<Clip>, text: String?): List<Clip> {
        if (text == null) return clips
        val all = parse(text)
        return clips.map { c ->
            val rows = all[c.id]?.let { it + List(maxOf(0, c.segments.size - it.size)) { "" } }?.takeIf { it.size == c.segments.size } ?: return@map c
            c.copy(segments = c.segments.zip(rows) { s, row -> if (row.isNotEmpty() && row.all { it in '0'..'~' } && row.count { it != '~' } == WORD.findAll(s.line.hi).count()) s.copy(beats = row) else s })
        }
    }
    private val WORD = Regex("\\S+")
}
