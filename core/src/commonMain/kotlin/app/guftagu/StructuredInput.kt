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
    /** What [Store.snag] calls it. */
    val key: String = "",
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

    /** What [Store.snag] calls [item]. */
    fun key(item: SiItem) = "si:$id:${item.target}"

    fun round(item: SiItem, luck: Random): SiRound {
        val choices = (listOf(item.target) + item.distractors.take(3)).shuffled(luck)
        return SiRound(item.line, item.target, choices, choices.indexOf(item.target), category, key(item))
    }

    /** Builds a shuffled list of 4-choice rounds using [seed]. Those called [back] were missed in others of the sets in [all], and come back among these; see [Snags]. */
    fun session(seed: Int, back: List<String> = emptyList(), all: List<StructuredInputSet> = emptyList()): List<SiRound> {
        val luck = Random(seed); val rounds = items.shuffled(luck).map { round(it, luck) }.toMutableList()
        back.mapNotNull { k -> all.firstNotNullOfOrNull { s -> s.items.find { s.key(it) == k }?.let { s.round(it, luck) } } }.forEachIndexed { n, r -> rounds.add(minOf(APART * (n + 1), rounds.size), r) }
        return rounds
    }

    /** Records comprehension outcomes into the learner's lexicon and marks the set finished. */
    fun keep(store: Store, common: Map<String, Int>, words: Int, right: List<Line>, wrong: List<Line>) {
        right.forEach { Lexicon.followed(store, common, listOf(it), 0.35f) }
        wrong.forEach { Lexicon.stopped(store, common, listOf(it), words, 0.35f) }
        store.finish("si:$id")
    }

    companion object {
        /** How far apart sentences from other sets come. */
        private const val APART = 3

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
