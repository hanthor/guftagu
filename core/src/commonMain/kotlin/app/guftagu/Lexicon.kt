package app.guftagu

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

/** What has shown whether the learner knows one word: [sure] adds up the signs, for if above 0 and against if below; [met] counts how often they came across it, and [last] is the day they last did. */
data class Known(val sure: Float = 0f, val met: Int = 0, val last: Long = 0)

/**
 * How well the learner knows each word. A word begins with a guess from how common it is and how many words they seem to know, [Aim.words]. Everything they do then speaks for or against it:
 * understanding a line without its text, being stopped by a new word, looking one up, keeping it, recalling it, using it. Signs fade slowly, since words are forgotten and learnt elsewhere.
 * It knows the words of common.txt as they are written there, so each form of a word stands for itself.
 */
object Lexicon {
    /** Days until a sign counts half. */
    const val HALF = 90f
    private const val MOST = 4f
    /** Below this chance a word counts as new. */
    const val NEW = 0.5f
    /** Days for which a word met and not yet known counts as being learnt. */
    const val FRESH = 45

    /** What still speaks for or against a word today. */
    fun sure(k: Known, today: Long) = signs(k, today)
    private fun signs(k: Known, today: Long) = k.sure * 0.5f.pow((today - k.last).coerceAtLeast(0) / HALF)
    /** How likely someone who knows about [words] words is to know the one at [rank], with [k] to go by. */
    fun chance(rank: Int, words: Int, k: Known?, today: Long): Float = 1 / (1 + exp(-(2 * ln((words + 1f) / (rank + 1)) + (k?.let { signs(it, today) } ?: 0f))))

    /** How much rarer or commoner than its rank each word is to this learner, by its rank: 1 for as usual. Null if nothing is known yet. */
    fun shift(common: Map<String, Int>, store: Store): FloatArray? { if (store.words.isEmpty()) return null
        val out = FloatArray(common.size + 1) { 1f }; store.words.forEach { (w, k) -> common[w]?.let { out[it] = exp(-signs(k, store.day()) / 2) } }; return out }

    private fun said(lines: List<Line>, common: Map<String, Int>) = lines.flatMap { Content.words(it.ur) }.filter { it in common }.toSet()
    private fun Store.move(w: String, by: Float, met: Boolean) { val k = words[w] ?: Known(); val now = signs(k, day()); words[w] = Known((now + by).coerceIn(-MOST, MOST), k.met + if (met) 1 else 0, day()) }

    /** They understood [lines], [weight] being how clearly that showed. A word met for the first time gains less: they may have understood around it. */
    fun followed(store: Store, common: Map<String, Int>, lines: List<Line>, weight: Float = 0.4f) { said(lines, common).forEach { w -> store.move(w, if (store.words[w] == null) weight / 2 else weight, true) }; store.learnt() }
    /**
     * A word in [lines] stopped them, but not which. Bayes' rule shares out the blame: the surer it is that all the other words are known, the more this one must be new,
     * and where several may well be new, it says little about any. [SLIP] is how often a line stops someone who knows every word of it.
     */
    fun stopped(store: Store, common: Map<String, Int>, lines: List<Line>, words: Int, weight: Float = 1f) {
        val new = said(lines, common).associateWith { 1 - chance(common.getValue(it), words, store.words[it], store.day()) }; if (new.isEmpty()) return
        val all = new.values.sumOf { ln(1.0 - it.coerceAtMost(0.999f)) }
        new.forEach { (w, n) -> val others = 1 - exp(all - ln(1.0 - n.coerceAtMost(0.999f))).toFloat(); store.move(w, weight * ln((SLIP + (1 - SLIP) * others).coerceAtMost(1f)), true) }; store.learnt()
    }
    private const val SLIP = 0.1f
    /** A sign about one word or phrase itself, such as a look-up. */
    fun shown(store: Store, common: Map<String, Int>, word: Line, by: Float) { val l = said(listOf(word), common); if (l.isNotEmpty()) { l.forEach { store.move(it, by / l.size.toFloat().pow(0.5f), true) }; store.learnt() } }
    /** A card about [word], or about a whole phrase, was graded [g]. */
    fun recalled(store: Store, common: Map<String, Int>, word: Line, g: Grade, words: Int) =
        if (g == Grade.AGAIN) stopped(store, common, listOf(word), words, 1f) else shown(store, common, word, when (g) { Grade.EASY -> 1.5f; Grade.GOOD -> 1f; else -> 0.3f })

    /** About how many of the words in [common] they know. */
    fun size(store: Store, common: Map<String, Int>, words: Int): Int { var n = 0f; common.forEach { (w, r) -> n += chance(r, words, store.words[w], store.day()) }; return n.toInt() }
    /** Words they have met lately and seem not to know yet, the most useful first. The commonest [PLAIN] are left out: nobody is learning those one by one. */
    fun learning(store: Store, common: Map<String, Int>, words: Int): List<String> { val today = store.day()
        return store.words.filter { (w, k) -> today - k.last <= FRESH && (common[w] ?: 0) >= PLAIN && k.sure < 0 && chance(common.getValue(w), words, k, today) < NEW }.keys.sortedBy { common.getValue(it) } }
    private const val PLAIN = 100
}
