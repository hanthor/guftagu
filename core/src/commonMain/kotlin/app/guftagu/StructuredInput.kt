package app.guftagu

import kotlin.random.Random

/** Focus category for a Phase 1B-2A structured input set. */
enum class SiCategory(val wire: String) {
    PRONOUN("pronoun"),
    OBJECT("object"),
    RECEIVER("receiver"),
    OWNER("owner"),
    DROPPED("dropped"),
    NEGATION("negation"),
    SPATIAL("spatial"),
    QUESTION("question"),
    IFTHEN("ifthen"),
    WANT("want"),
    CAN("can"),
    MUST("must"),
    BECAUSE("because"),
    ORDER("order"),
    RELATIVE("relative"),
    POLITE("polite");

    companion object {
        fun of(raw: String): SiCategory =
            entries.find { it.wire.equals(raw.trim(), ignoreCase = true) } ?: PRONOUN
    }
}

/** One comprehension-first prompt paired with a target vector scene and three distractors. */
data class SiItem(val line: Line, val target: String, val distractors: List<String>)

/** One shuffled 4-tile round generated from a [StructuredInputSet]. */
data class SiRound(
    val promptLine: Line,
    val targetTileId: String,
    val choices: List<String>,
    val answerIndex: Int,
    val category: SiCategory,
)

/** A Phase 1B-2A structured input set ("Listen and point") with solo and 1-phone helper modes. */
data class StructuredInputSet(
    val id: String,
    val title: String,
    val sub: String,
    val category: SiCategory,
    val register: IntRange,
    val phase: Int,
    val items: List<SiItem>,
) {
    val cover: String get() = items.first().target

    /** Builds a shuffled list of 4-choice rounds using [seed]. */
    fun session(seed: Int): List<SiRound> {
        val luck = Random(seed)
        return items.shuffled(luck).map { item ->
            val choices = (listOf(item.target) + item.distractors.take(3)).shuffled(luck)
            SiRound(item.line, item.target, choices, choices.indexOf(item.target), category)
        }
    }

    /** Records comprehension outcomes into the learner's lexicon and marks the set finished. */
    fun keep(store: Store, common: Map<String, Int>, words: Int, right: List<Line>, wrong: List<Line>) {
        right.forEach { Lexicon.followed(store, common, listOf(it), 0.35f) }
        wrong.forEach { Lexicon.stopped(store, common, listOf(it), words, 0.35f) }
        store.finish("si:$id")
    }

    companion object {
        fun readAll(text: String): List<StructuredInputSet> = Content.blocks(text).map { (h, body) ->
            val items = body.filter { it.startsWith('=') }.map { raw ->
                val p = Content.cells(raw.drop(1))
                val distractors = p[5].split(',').map { it.trim() }.filter { it.isNotEmpty() }
                SiItem(Line(p[0], p[1], p[2], p[3]), p[4], distractors)
            }
            StructuredInputSet(
                id = h[0],
                title = h[1],
                sub = h[2],
                category = SiCategory.of(h[3]),
                register = ContentMetadata.parseRegister(h[4]),
                phase = h[5].toIntOrNull() ?: 1,
                items = items,
            )
        }
    }
}
