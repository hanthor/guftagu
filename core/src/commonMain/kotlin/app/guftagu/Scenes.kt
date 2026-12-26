package app.guftagu

/** One scene illustration or speaker photo anchored to start at line index [from] of an item. */
data class SceneBeat(val from: Int, val file: String) {
    /** True when [file] is a streamable remote HTTPS image rather than a bundled asset. */
    val isRemote: Boolean get() = file.startsWith("https://")
}

/** Registry of optional scene illustrations and Real voices photos loaded from `scenes.txt`. */
class SceneArt(val byKey: Map<String, List<SceneBeat>>) {
    fun forItem(kind: String, id: String): List<SceneBeat> = byKey["$kind:$id"].orEmpty()

    /** Looks up a clip-specific photo first, then falls back to any `topic:<tag>` photo for downloaded packs. */
    fun forClip(clip: Clip): SceneBeat? =
        forItem("clip", clip.id).firstOrNull()
            ?: clip.about.firstNotNullOfOrNull { tag -> forItem("topic", tag).firstOrNull() }

    /** Index into [forItem] of the latest beat starting at or before [lineIndex], or 0. */
    fun beatIndexAt(kind: String, id: String, lineIndex: Int): Int {
        val beats = forItem(kind, id)
        if (beats.isEmpty()) return 0
        val idx = beats.indexOfLast { it.from <= lineIndex }
        return if (idx < 0) 0 else idx
    }

    /** Beat whose image starts exactly at [lineIndex], if any. */
    fun startingAt(kind: String, id: String, lineIndex: Int): SceneBeat? =
        forItem(kind, id).firstOrNull { it.from == lineIndex }

    companion object {
        val EMPTY = SceneArt(emptyMap())

        private val ALLOWED_PREFIXES = listOf(
            "https://guftagu-web.trogdor30001.workers.dev/",
            "https://raw.githubusercontent.com/hanthor/guftagu/",
        )

        /** Only allow streamed scene/speaker photos from Guftagu's own static hosts over HTTPS. */
        fun isAllowedUrl(url: String): Boolean =
            ALLOWED_PREFIXES.any { url.startsWith(it) } && ".." !in url && '\n' !in url && '\r' !in url

        fun read(text: String): SceneArt {
            if (text.isBlank()) return EMPTY
            val grouped = LinkedHashMap<String, MutableList<SceneBeat>>()
            for (raw in text.lineSequence()) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) continue
                val parts = line.split("|").map { it.trim() }
                if (parts.size < 3) continue
                val key = parts[0]
                val from = parts[1].toIntOrNull() ?: continue
                val file = parts[2]
                if (key.isEmpty() || file.isEmpty()) continue
                if (file.startsWith("http://") || (file.startsWith("https://") && !isAllowedUrl(file))) continue
                grouped.getOrPut(key) { mutableListOf() }.add(SceneBeat(from, file))
            }
            return SceneArt(grouped.mapValues { (_, list) -> list.sortedBy { it.from } })
        }
    }
}
