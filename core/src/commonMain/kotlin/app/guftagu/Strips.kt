package app.guftagu

import kotlin.random.Random

/** One panel of a 4-panel wordless everyday situation strip, with its narration [line] and re-worded sequencing [cue]. */
data class StripPanel(val index: Int, val image: String, val line: Line, val cue: Line)

/** A four-panel everyday situation strip used for solo listening, sequencing, and reading. */
data class SoloStrip(val id: String, val title: String, val panels: List<StripPanel>) {
    val cover get() = panels.first().image

    /** Deterministic non-identity permutation of panel indices for the sequencing round. */
    fun shuffledOrder(luck: Random): List<Int> {
        val base = panels.indices.toList()
        if (base.size <= 1) return base
        var out = base.shuffled(luck)
        repeat(8) {
            if (out != base) return out
            out = base.shuffled(luck)
        }
        return base.drop(1) + base.first()
    }

    /** Records comprehension outcomes into the learner's lexicon and marks the strip finished. */
    fun keep(store: Store, common: Map<String, Int>, words: Int, right: List<Line>, wrong: List<Line>) {
        right.forEach { Lexicon.followed(store, common, listOf(it), 0.5f) }
        wrong.forEach { Lexicon.stopped(store, common, listOf(it), words, 0.5f) }
        store.finish("strip:$id")
    }

    companion object {
        fun readAll(text: String): List<SoloStrip> = Content.blocks(text).map { (h, body) ->
            val id = h[0]
            val title = h.getOrElse(1) { id }
            val lines = body.filter { it.startsWith('=') }.map { Content.line(Content.cells(it.drop(1))) }
            val cues = body.filter { it.startsWith('~') }.map { Content.line(Content.cells(it.drop(1))) }
            val panels = lines.zip(cues).mapIndexed { i, (line, cue) ->
                StripPanel(i, "strips/$id-0${i + 1}.jpg", line, cue)
            }
            SoloStrip(id, title, panels)
        }
    }
}
