package app.guftagu

import kotlin.math.abs

/** Etymological origin of a word along the Hindi–Urdu spectrum. */
enum class Origin(val code: String) {
    SA("sa"), IA("ia"), PA("pa"), EN("en"), MIX("mix");

    companion object {
        fun of(code: String): Origin = entries.firstOrNull { it.code == code } ?: MIX
    }
}

/** One cross-register synonym twin. [stop] is 0 (pure Hindi) .. 4 (literary Urdu); [head] is null for extra Wiktionary words not in words.tsv. */
data class Twin(val line: Line, val stop: Int, val head: Headword? = null, val english: Boolean = false) {
    /** Plain register band label matching keys in urdu.txt / hindi.txt. */
    val band: String
        get() = when {
            english -> "English word"
            stop <= 1 -> "More Hindi"
            stop == 2 -> "Everyday"
            else -> "More Urdu"
        }
}

/** Register stop, origin, and curated/mined twins for one dictionary headword. */
data class TwinEntry(val stop: Int, val origin: Origin, val twins: List<Twin>)

/**
 * Five-stop Hindi–Urdu spectrum twin index loaded from `dictionary/twins.tsv` (CC BY-SA 4.0).
 * Safe and empty for non-Hindi/Urdu languages when [read] receives a blank file.
 */
class Twins private constructor(private val byKey: Map<String, TwinEntry>) {
    val size: Int get() = byKey.size
    val withTwins: Int get() = byKey.values.count { it.twins.isNotEmpty() }

    fun entry(h: Headword): TwinEntry? = keyOf(h)?.let(byKey::get)

    fun register(h: Headword): Int? = entry(h)?.stop

    /**
     * Returns up to [limit] twins ordered toward the learner's [spectrum] (`0..4`).
     * When [h] is already at [spectrum], cross-register counterparts come first.
     * An English loan among them is never cut, so the Hindi, shared and English sides all show.
     */
    fun of(h: Headword, spectrum: Int = 2, limit: Int = 6): List<Twin> {
        val e = entry(h) ?: return emptyList()
        if (e.twins.isEmpty()) return emptyList()
        val target = spectrum.coerceIn(0, 4)
        val selfStop = e.stop
        val selfKey = keyOf(h) ?: ""
        val comparator = if (selfStop != target) {
            compareBy<Twin>(
                { abs(it.stop - target) },
                { if (it.stop != selfStop) 0 else 1 },
                { it.head?.rank ?: Int.MAX_VALUE },
                { it.line.hi },
            )
        } else {
            compareBy<Twin>(
                { if (it.stop != selfStop) 0 else 1 },
                { abs(it.stop - target) },
                { it.head?.rank ?: Int.MAX_VALUE },
                { it.line.hi },
            )
        }
        val seen = HashSet<String>()
        val ordered = e.twins
            .asSequence()
            .filter { t ->
                val tk = Dictionary.hiKey(t.line.hi).ifEmpty { Dictionary.urKey(t.line.ur) }
                tk.isNotEmpty() && tk != selfKey && t.head != h && seen.add(tk)
            }
            .sortedWith(comparator)
            .toList()
        val kept = ordered.take(limit)
        val english = ordered.firstOrNull { it.english }
        return if (english == null || kept.isEmpty() || kept.any { it.english }) kept else kept.dropLast(1) + english
    }

    companion object {
        val EMPTY = Twins(emptyMap())

        private fun keyOf(h: Headword): String? =
            Dictionary.hiKey(h.line.hi).takeIf { it.isNotEmpty() }

        fun read(file: String, heads: List<Headword>, named: Map<String, Int>): Twins {
            if (file.isBlank()) return EMPTY
            val byHiKey = HashMap<String, Headword>(heads.size)
            for (h in heads) {
                val k = Dictionary.hiKey(h.line.hi)
                if (k.isNotEmpty() && k !in byHiKey) byHiKey[k] = h
            }
            val map = HashMap<String, TwinEntry>()
            // A twin with its own row says there whether it's an English loan; one without says so itself.
            val loans = file.lineSequence().map { it.split('\t') }
                .filter { it.size >= 4 && Origin.of(it[2]) == Origin.EN }.map { it[0] }.toHashSet()
            file.lineSequence().forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith('#')) return@forEach
                val cols = line.split('\t')
                if (cols.size < 4) return@forEach
                val k = cols[0]
                val stop = cols[1].toIntOrNull()?.coerceIn(0, 4) ?: return@forEach
                val origin = Origin.of(cols[2])
                val twinsRaw = cols[3]
                val twins = if (twinsRaw.isEmpty()) emptyList() else twinsRaw.split(',').mapNotNull { tok ->
                    val parts = tok.split(':')
                    if (parts.size != 2 && parts.size != 4 && parts.size != 5) return@mapNotNull null
                    val hi = parts[0].trim()
                    if (hi.isEmpty()) return@mapNotNull null
                    val tStop = parts[1].toIntOrNull()?.coerceIn(0, 4) ?: return@mapNotNull null
                    val head = named[hi]?.let(heads::getOrNull) ?: byHiKey[Dictionary.hiKey(hi)]
                    val english = parts.getOrNull(4) == Origin.EN.code || Dictionary.hiKey(hi) in loans
                    when {
                        head != null -> Twin(head.line, tStop, head, english)
                        parts.size >= 4 -> Twin(Line(parts[2].trim(), hi, parts[3].trim(), ""), tStop, null, english)
                        else -> null
                    }
                }
                map[k] = TwinEntry(stop, origin, twins)
            }
            return Twins(map)
        }
    }
}
