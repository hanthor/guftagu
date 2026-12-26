package app.guftagu

/** One timestamped pause-cue prompt on a wordless animated short. */
data class SilentCue(val atSeconds: Int, val label: Line)

/** A CC-BY wordless animated short for Phase 3A live narration and smooth retelling. */
data class SilentVideo(
    val id: String,
    val video: String,
    val title: String,
    val length: String,
    val credit: String,
    val sub: String,
    val cues: List<SilentCue>,
    val connectors: List<Line>,
)

object SilentVideos {
    fun read(text: String): List<SilentVideo> = Content.blocks(text).map { (h, body) ->
        val cues = body.filter { it.startsWith("@") }.map { row ->
            val p = Content.cells(row.drop(1))
            SilentCue(p[0].toIntOrNull() ?: 0, Content.line(p.drop(1)))
        }
        val connectors = body.filter { it.startsWith("*") }.map { row ->
            Content.line(Content.cells(row.drop(1)))
        }
        SilentVideo(
            id = h[0],
            video = h[1],
            title = h[2],
            length = h[3],
            credit = h[4],
            sub = h[5],
            cues = cues,
            connectors = connectors,
        )
    }
}
