package app.guftagu

/** What was written about a recording after its pack was published: a short [name] in each script, and what it's about. A [held] one touches on something a person has yet to check. */
data class Label(val name: Line, val tags: Set<String>, val held: Boolean = false)

/**
 * Short names and tags for the downloaded recordings, kept in a file of their own (library/titles.txt) because a published pack never changes.
 * One line each: `id | tags | English | Urdu | Devanagari`. A tag ending in "!" waits for a person's check. Lines that make no sense are passed over.
 */
class Labels(text: String = "") {
    val version = text.lineSequence().firstOrNull()?.removePrefix("# version ")?.trim()?.toIntOrNull() ?: 0
    val all: Map<String, Label> = text.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { l ->
        val p = l.split("|").map { it.trim() }
        if (p.size != 5 || p.any { it.isEmpty() }) return@mapNotNull null
        val tags = p[1].split(",").map { it.trim() }
        p[0] to Label(Line(p[3], p[4], Roman.of(p[4]), p[2]), tags.map { it.removeSuffix("!") }.toSet(), tags.any { it.endsWith("!") })
    }.toMap()
    fun on(c: Clip) = all[c.id]?.let { c.copy(name = it.name, tags = it.tags, held = it.held) } ?: c
    /** How many recordings a learner who likes [interest] could be offered, downloaded or not. */
    fun count(interest: String) = Course.INTERESTS[interest].orEmpty().let { want -> all.values.count { l -> !l.held && l.tags.any { it in want } } }

    companion object {
        /** Nobody should be handed these by a machine's judgement alone, so they start out held. */
        val SENSITIVE = setOf("faith", "politics", "caste", "law")
        /** What an unlabelled recording is about, going by the question its speaker was asked. */
        val TOPICS = mapOf("Cooking" to setOf("food"), "Ordering food" to setOf("food"), "Daily life" to setOf("home"), "Things people bought" to setOf("shopping"), "Work" to setOf("work"),
            "Books and learning" to setOf("study"), "Health" to setOf("health"), "Music and film" to setOf("music"), "Art and craft" to setOf("art"), "Travel" to setOf("travel"), "Booking a cab" to setOf("travel"),
            "My district" to setOf("city"), "Culture and history" to setOf("history"), "The Urdu language" to setOf("language"), "Nature and farming" to setOf("nature"), "Sport and games" to setOf("sport"),
            "Technology" to setOf("technology"), "General knowledge" to setOf("technology"))
    }
}

/** The place a learner may choose to hear most, which is a district or a city of several. */
object Places {
    /** Below this many recordings a place isn't worth choosing. */
    const val FEW = 20
    fun of(district: String) = if (district.endsWith("Delhi")) "Delhi" else district
    /** Few people know this district by its own name. */
    fun shown(place: String) = if (place == "Gautam Buddha Nagar") "Noida (Gautam Buddha Nagar)" else place
}

/** Finds recordings by a word, in whichever script it's typed. Reading all of [clips] takes a moment, so make one and keep it. */
class Search(private val clips: List<Clip>) {
    private class Entry(val clip: Clip, val name: String, val lines: List<Pair<Line, String>>)
    private val entries = clips.map { c -> Entry(c, bare(listOfNotNull(c.title, c.sub, c.name?.en, c.name?.ur, c.name?.hi, c.name?.ro)), c.segments.map { it.line to bare(listOf(it.line.ur, it.line.hi, it.line.ro)) }) }
    /** Those whose title or words hold [query] at the start of a word, titles first, each with the line it was found in, if it wasn't the title. */
    fun find(query: String): List<Pair<Clip, Line?>> {
        val want = bare(listOf(query)); if (want.isBlank()) return clips.map { it to null }
        val (named, rest) = entries.partition { want in it.name }
        return named.map { it.clip to null } + rest.mapNotNull { e -> e.lines.firstOrNull { want in it.second }?.let { e.clip to it.first } }
    }
    private companion object {
        val TWICE = Regex("([a-z])\\1+"); val GLIDE = Regex("ay(?![aeiou])"); val OTHER = Regex("[^\\p{L}\\p{M}\\p{Nd}]+")   // Not \p{N}: iPhones don't know it.
        /** Roman spelling varies from person to person (shaadi, shadi; chaay, chai), so only the bones of it are compared. */
        fun bare(all: List<String>) = all.joinToString("") { s -> " " + Content.words(s).joinToString(" ").ifEmpty { s.lowercase().replace("\u093C", "").replace('ँ', 'ं')
            .replace("w", "v").replace("q", "k").replace("ee", "i").replace("oo", "u").replace("ph", "f").replace(TWICE, "$1").replace(GLIDE, "ai").replace(OTHER, " ").trim() } }
    }
}
