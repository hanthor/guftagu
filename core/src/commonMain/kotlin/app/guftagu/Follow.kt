package app.guftagu

import kotlin.math.abs

/** Finds the word being spoken in a line's other scripts, which divide words differently: आपका is آپ کا. */
object Follow {
    private val GROUPS = listOf("kqकخقکخকখ", "gगغگগঘ", "cचछچচছ", "jzजझجذزضظজঝয", "tटठतथتطٹটঠতথৎ", "dडढदधدڈڑডঢদধ", "nनणंँنںনণঙঞংঁ", "pfपफپفপফ", "bबभبবভ", "mमمম", "rरرরৰ", "lलلল", "sशषसسشصثশষস")
    private val CLASS = GROUPS.flatMapIndexed { i, g -> g.map { it to 'a' + i } }.toMap()
    /** A word's consonants, alike in every script. */
    private fun bones(w: String) = sounded(w.lowercase()).mapNotNull { CLASS[it] }.joinToString("")
    /** Bengali's dotted letters are not said as the letters under the dot: ড় and ঢ় are r, and য় is a glide, as y is, which counts for nothing. */
    private fun sounded(w: String) = if (w.none(Bengali::has)) w else Bengali.spell(w).replace("\u09A1\u09BC", "র").replace("\u09A2\u09BC", "র").replace("\u09AF\u09BC", "")
    /** Where the words of [s] are, between the spaces. */
    internal fun words(s: String): List<IntRange> { val out = ArrayList<IntRange>(); var from = -1
        for (i in 0..s.length) if (i == s.length || s[i] == ' ' || s[i] in '\t'..'\r') { if (from >= 0) out += from until i; from = -1 } else if (from < 0) from = i
        return out }

    private fun apart(a: String, b: String): Int {
        var row = IntArray(b.length + 1) { it }
        for (i in a.indices) { val next = IntArray(b.length + 1); next[0] = i + 1
            for (j in b.indices) next[j + 1] = minOf(next[j] + 1, row[j + 1] + 1, row[j] + if (a[i] == b[j]) 0 else 1)
            row = next }
        return row[b.length]
    }

    /** For each word of [a], the words of [b] that say the same thing. Up to three words may answer to one. */
    fun match(a: String, b: String): List<IntRange> {
        val x = words(a).map { bones(a.substring(it)) }; val y = words(b).map { bones(b.substring(it)) }
        if (x.isEmpty() || y.isEmpty()) return x.map { IntRange.EMPTY }
        val steps = listOf(1 to 1, 1 to 2, 2 to 1, 1 to 3, 3 to 1, 1 to 0, 0 to 1)
        val cost = Array(x.size + 1) { FloatArray(y.size + 1) { Float.MAX_VALUE } }
        val from = Array(x.size + 1) { IntArray(y.size + 1) }
        cost[0][0] = 0f
        // The two run side by side, so only words at about the same place are compared.
        val near = 10 + abs(x.size - y.size)
        for (i in 0..x.size) for (j in maxOf(0, i * y.size / x.size - near)..minOf(y.size, i * y.size / x.size + near)) steps.forEachIndexed { k, (p, q) ->
            if (i >= p && j >= q && cost[i - p][j - q] < Float.MAX_VALUE) {
                val c = cost[i - p][j - q] + apart(x.subList(i - p, i).joinToString(""), y.subList(j - q, j).joinToString("")) + if (p == 0 || q == 0) 2f else 0.4f * (p + q - 2)
                if (c < cost[i][j]) { cost[i][j] = c; from[i][j] = k }
            }
        }
        val out = MutableList(x.size) { IntRange.EMPTY }
        var i = x.size; var j = y.size
        while (i > 0 || j > 0) { val (p, q) = steps[from[i][j]]; for (n in i - p until i) out[n] = j - q until j; i -= p; j -= q }
        return out
    }

    /** The words of [line] at [part] of its Urdu, in every script it has, without the punctuation around them. */
    fun cut(line: Line, part: IntRange): Line {
        fun other(s: String): String {
            val ranges = words(line.ur).filter { it.first in part }.mapNotNull { if (s.isEmpty()) null else range(line.ur, s, it.first) }
            return if (ranges.isEmpty()) "" else s.substring(ranges.minOf { it.first }, ranges.maxOf { it.last } + 1)
        }
        fun bare(s: String) = s.trim { it in " ،۔؟!,।?.;:\"'“”‘’«»…" }
        return Line(bare(line.ur.substring(part)), bare(other(line.hi)), bare(other(line.ro)), "")
    }

    /** The part of [shown] to mark while the voice reading [spoken] is at character [at]. */
    fun range(spoken: String, shown: String, at: Int): IntRange? {
        return pick(spoken, map(spoken, shown), at)
    }

    /** For each word of [spoken], the part of [shown] that says it. Slow for long lines, so keep it while a line is being read. */
    fun map(spoken: String, shown: String): List<IntRange?> {
        val w = words(shown)
        return if (spoken == shown) w else match(spoken, shown).map { r -> if (r.isEmpty()) null else w[r.first].first..w[r.last].last }
    }
    fun pick(spoken: String, map: List<IntRange?>, at: Int): IntRange? = map.getOrNull(words(spoken).indexOfLast { it.first <= at })
}
