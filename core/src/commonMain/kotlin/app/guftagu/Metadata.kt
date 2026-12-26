package app.guftagu

/**
 * Structured metadata for a single content item loaded from `metadata.txt`.
 *
 * [phase] is 1..6, or 0 when dynamically computed from text/audio load.
 * [subphase] is one of [ContentMetadata.VALID_SUBPHASES], or empty when derived dynamically.
 */
data class ContentMeta(
    val key: String,
    val phase: Int,
    val subphase: String,
    val register: IntRange,
    val varieties: Set<String>,
    val archetype: String,
    val modes: Set<String>,
    val status: String,
    val preview: String = "",
) {
    /** True when [place] is blank, matches a variety tag directly, or the item is marked `Shared`. */
    fun matchesPlace(place: String): Boolean {
        if (place.isBlank()) return true
        return varieties.any { it.equals(place, ignoreCase = true) || it.equals("Shared", ignoreCase = true) }
    }

    /** True when [place] is non-blank and explicitly listed in [varieties] (excluding generic `Shared`). */
    fun specificTo(place: String): Boolean {
        if (place.isBlank()) return false
        return varieties.any { it.equals(place, ignoreCase = true) }
    }
}

/**
 * Unified content metadata manifest shared across [Curriculum], [Guide], UI, Web, and `ramp_audit.py`.
 * Parsed from `app/src/main/assets/languages/<lang>/metadata.txt`.
 */
class ContentMetadata(val byKey: Map<String, ContentMeta>) {
    val size: Int get() = byKey.size
    fun isEmpty(): Boolean = byKey.isEmpty()
    operator fun get(key: String): ContentMeta? = byKey[key]
    fun of(kind: String, id: String): ContentMeta? = byKey["$kind:$id"]

    companion object {
        val EMPTY = ContentMetadata(emptyMap())
        val VALID_SUBPHASES = setOf("1A", "1B", "2A", "2B", "2C", "3A", "3B", "3C", "4", "5", "6")
        val VALID_MODES = setOf("solo_input", "solo_active", "nurturer_1phone", "nurturer_2phone", "ai_rehearsal", "world_bridge")
        val VALID_STATUSES = setOf("reviewed", "native_checked", "draft", "external")

        fun parseRegister(raw: String): IntRange {
            val s = raw.trim()
            if (s.isEmpty()) return 0..4
            return if (".." in s) {
                val (a, b) = s.split("..", limit = 2)
                a.trim().toInt()..b.trim().toInt()
            } else {
                val n = s.toInt()
                n..n
            }
        }

        fun parse(text: String): ContentMetadata {
            if (text.isBlank()) return EMPTY
            val out = LinkedHashMap<String, ContentMeta>()
            text.lineSequence().forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEach
                val cols = line.split("|").map { it.trim() }
                if (cols.size < 8) return@forEach
                val key = cols[0]
                if (key.isEmpty()) return@forEach
                val phase = cols[1].toIntOrNull() ?: 0
                val subphase = cols[2]
                val register = parseRegister(cols[3])
                val varieties = cols[4].split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                val archetype = cols[5]
                val modes = cols[6].split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                val status = cols[7]
                val preview = cols.getOrElse(8) { "" }
                out[key] = ContentMeta(key, phase, subphase, register, varieties, archetype, modes, status, preview)
            }
            return ContentMetadata(out)
        }
    }
}
