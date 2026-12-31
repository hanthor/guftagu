package app.guftagu

import kotlin.random.Random

/** One panel of a 4-panel wordless everyday situation strip, with its narration [line], re-worded sequencing [cue], and what the people in it say, if they say anything. */
data class StripPanel(val index: Int, val image: String, val line: Line, val cue: Line, val says: List<Line> = emptyList())

/** A four-panel everyday situation strip used for solo listening, sequencing, and reading, then for saying what each person says and telling it as a story. */
data class SoloStrip(val id: String, val title: String, val panels: List<StripPanel>) {
    val cover get() = panels.first().image
    /** The pictures in which somebody speaks. */
    val spoken get() = panels.filter { it.says.isNotEmpty() }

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
            val panels = mutableListOf<StripPanel>()
            var line: Line? = null
            body.forEach { row ->
                val read = { Content.line(Content.cells(row.drop(1))) }
                when (row.first()) {
                    '=' -> line = read()
                    '~' -> line?.let { panels += StripPanel(panels.size, "strips/$id-0${panels.size + 1}.jpg", it, read()); line = null }
                    '+' -> panels.lastOrNull()?.let { panels[panels.size - 1] = it.copy(says = it.says + read()) }
                }
            }
            SoloStrip(id, title, panels)
        }
    }
}
