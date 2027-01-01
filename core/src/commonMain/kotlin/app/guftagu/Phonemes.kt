package app.guftagu

import kotlin.random.Random

/** Which ear-training exercise a step asks: same/different pair, sort into contrast columns, or pick the written pair. */
enum class PhonemeKind { SAME_DIFF, SORT, PICK }

/** One minimal-pair contrast between [a] (Side A) and [b] (Side B). */
data class PhonemePair(val a: Line, val b: Line)

/**
 * One step inside a [PhonemePack] session.
 * - For [PhonemeKind.SAME_DIFF]: [second] is non-null; [answerIndex] `0` = Same, `1` = Different.
 * - For [PhonemeKind.SORT]: [second] is null; [answerIndex] `0` = Side A, `1` = Side B.
 * - For [PhonemeKind.PICK]: [second] is null; [answerIndex] `0` = [pair].a, `1` = [pair].b.
 */
data class PhonemeStep(
    val kind: PhonemeKind,
    val first: Line,
    val second: Line?,
    val pair: PhonemePair,
    val answerIndex: Int,
    /** What [Store.snag] calls its pair. */
    val key: String = "",
)

/** A minimal-pair contrast pack for the Phase 1B daily phonemic acuity suite. */
data class PhonemePack(
    val id: String,
    val title: String,
    val sideA: Line,
    val sideB: Line,
    val register: IntRange,
    val cue: String,
    val pairs: List<PhonemePair>,
) {
    /** What [Store.snag] calls [pair]. */
    fun key(pair: PhonemePair) = "phonemes:$id:${pair.a.hi}"

    /** One question about [pair], for a game that mixes it with others. */
    fun step(pair: PhonemePair, luck: Random, earOnly: Boolean): PhonemeStep {
        val b = luck.nextBoolean(); val line = if (b) pair.b else pair.a
        if (luck.nextBoolean()) { val same = luck.nextBoolean(); return PhonemeStep(PhonemeKind.SAME_DIFF, line, if (same) line else if (b) pair.a else pair.b, pair, if (same) 0 else 1, key(pair)) }
        return PhonemeStep(if (earOnly) PhonemeKind.SORT else PhonemeKind.PICK, line, null, pair, if (b) 1 else 0, key(pair))
    }

    /** Builds a deterministic 12-step session: 4 SAME_DIFF, 4 SORT, and 4 PICK (or 4 extra SORT when [earOnly]). The pairs called [first] come up in each of the three before any others; see [Snags]. */
    fun session(seed: Int, earOnly: Boolean = false, first: List<String> = emptyList()): List<PhonemeStep> {
        val luck = Random(seed)
        fun pickPairs(n: Int): List<PhonemePair> {
            val shuffled = pairs.shuffled(luck).sortedBy { p -> first.indexOf(key(p)).let { if (it < 0) first.size else it } }
            return List(n) { shuffled[it % shuffled.size] }
        }

        val sameDiffFlags = listOf(true, true, false, false).shuffled(luck)
        val sameDiff = pickPairs(4).zip(sameDiffFlags).map { (p, isSame) ->
            val flip = luck.nextBoolean()
            val first = if (flip) p.b else p.a
            val second = if (isSame) first else if (flip) p.a else p.b
            PhonemeStep(PhonemeKind.SAME_DIFF, first, second, p, if (isSame) 0 else 1, key(p))
        }

        fun sortRound(count: Int, kind: PhonemeKind): List<PhonemeStep> {
            val sides = List(count) { it % 2 }.shuffled(luck)
            return pickPairs(count).zip(sides).map { (p, side) ->
                val spoken = if (side == 0) p.a else p.b
                PhonemeStep(kind, spoken, null, p, side, key(p))
            }
        }

        val sort = sortRound(4, PhonemeKind.SORT)
        val third = if (earOnly) sortRound(4, PhonemeKind.SORT) else sortRound(4, PhonemeKind.PICK)
        return sameDiff + sort + third
    }

    /** Records comprehension outcomes into the learner's lexicon and marks the pack finished. */
    fun keep(store: Store, common: Map<String, Int>, words: Int, right: List<Line>, wrong: List<Line>) {
        right.forEach { Lexicon.followed(store, common, listOf(it), 0.25f) }
        wrong.forEach { Lexicon.stopped(store, common, listOf(it), words, 0.25f) }
        store.finish("phonemes:$id")
    }

    companion object {
        fun readAll(text: String): List<PhonemePack> = Content.blocks(text).map { (h, body) ->
            val sideA = Line(h[2], h[3], h[4], "")
            val sideB = Line(h[5], h[6], h[7], "")
            val register = ContentMetadata.parseRegister(h[8])
            val cue = h.getOrElse(9) { "" }
            val pairs = body.filter { it.startsWith('=') }.map { raw ->
                val p = Content.cells(raw.drop(1))
                PhonemePair(Line(p[0], p[1], p[2], p[3]), Line(p[4], p[5], p[6], p[7]))
            }
            PhonemePack(h[0], h[1], sideA, sideB, register, cue, pairs)
        }
    }
}
