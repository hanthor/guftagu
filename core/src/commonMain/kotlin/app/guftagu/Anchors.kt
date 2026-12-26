package app.guftagu

/**
 * Extracts 1-3 high-information multi-word anchor phrases (zero English) for Stage 2 / Stage 5 listening support.
 * Bundles adjacent postpositions/clitics and negation+verb+light-vector spans before cutting through [Follow.cut]
 * so Devanagari and Nastaliq align by consonant bones rather than brittle whitespace indices.
 */
object Anchors {
    private val SIMPLE_POSTPOSITIONS = setOf("کا", "کی", "کے", "کو", "سے", "میں", "پر", "تک", "بھی", "ہی", "تو", "والا", "والی", "والے")
    private val COMPOUND_SECOND = setOf("باہر", "بعد", "پاس", "لیے", "لئے", "ساتھ", "اندر", "نیچے", "اوپر", "طرف", "پہلے", "بارے", "بغیر", "بیچ")
    private val NEGATIONS = setOf("نہیں", "نہ", "مت")
    private val LIGHT_VECTORS = setOf(
        "دیا", "دینا", "دیجیے", "دی", "دے", "دوں", "دیں",
        "لیا", "لینا", "لیجیے", "لی", "لے", "لوں", "لیں",
        "گیا", "گئی", "گئے", "جانا", "آیا", "آئی", "آئے",
        "پڑا", "پڑے", "پڑتا", "پڑتی", "پڑتے",
        "پاتا", "پاتی", "پاتے", "پائے", "پایا", "پائی",
        "سکتا", "سکتی", "سکتے", "رہا", "رہی", "رہے",
        "ہوتا", "ہوتی", "ہوتے", "ہوا", "ہوئی", "ہوئے",
    )
    private val SKIP_ONLY = SIMPLE_POSTPOSITIONS + NEGATIONS + LIGHT_VECTORS + setOf("اور", "کہ", "یہ", "وہ", "ہے", "ہیں", "تھا", "تھی", "تھے", "کیوں", "کیا", "جی", "ہاں", "اچھا", "تو", "اب", "پھر")

    private fun cleanToken(s: String): String =
        Content.words(s).joinToString("")

    fun of(lines: List<Line>, common: Map<String, Int>, maxWords: Int = 3): List<Line> {
        data class Candidate(val score: Int, val line: Line, val span: IntRange)
        val candidates = ArrayList<Candidate>()
        for (line in lines) {
            val urWords = Follow.words(line.ur)
            if (urWords.isEmpty()) continue
            val toks = urWords.map { cleanToken(line.ur.substring(it)) }
            var i = 0
            while (i < toks.size) {
                val t = toks[i]
                if (t.length <= 2 || t in SKIP_ONLY) { i++; continue }
                val baseRank = common[t] ?: common.size
                if (baseRank < 60 && i + 1 < toks.size && toks[i + 1] !in NEGATIONS && toks[i + 1] !in LIGHT_VECTORS) {
                    i++; continue
                }
                var endIdx = i
                // Bundle negation + following verb (e.g. "سمجھ نہیں آیا")
                if (i + 2 < toks.size && toks[i + 1] in NEGATIONS && toks[i + 2].length >= 2) {
                    endIdx = i + 2
                } else if (i + 1 < toks.size && toks[i + 1] in LIGHT_VECTORS) {
                    // Bundle main verb + light vector / auxiliary (e.g. "لکھ دیا")
                    endIdx = i + 1
                } else if (i + 2 < toks.size && toks[i + 1] in setOf("کے", "کی") && toks[i + 2] in COMPOUND_SECOND) {
                    // Bundle compound postposition (e.g. "گھر کے باہر")
                    endIdx = i + 2
                } else if (i + 1 < toks.size && toks[i + 1] in SIMPLE_POSTPOSITIONS) {
                    // Bundle content noun + simple postposition/clitic (e.g. "بازار میں")
                    endIdx = i + 1
                }
                val span = urWords[i].first..urWords[endIdx].last
                val maxRank = (i..endIdx).maxOf { k ->
                    val w = toks[k]
                    if (w in SKIP_ONLY) 0 else (common[w] ?: common.size)
                }
                if (maxRank >= 60) {
                    candidates += Candidate(maxRank, line, span)
                }
                i = endIdx + 1
            }
        }
        val seen = HashSet<String>()
        return candidates.sortedByDescending { it.score }
            .mapNotNull { c ->
                val cut = Follow.cut(c.line, c.span).copy(en = "")
                if (cut.ur.isBlank() || !seen.add(cut.ur)) null else cut
            }
            .take(maxWords)
    }
}
