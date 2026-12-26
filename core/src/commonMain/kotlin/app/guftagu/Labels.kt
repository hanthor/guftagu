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
            "Technology" to setOf("technology"), "General knowledge" to setOf("technology"),
            "Describing pictures" to emptySet())   // a picture can show anything
    }
}

/** The place a learner may choose to hear most, which is a district or a city of several. */
object Places {
    /** Below this many recordings a place isn't worth choosing. */
    const val FEW = 20
    /** Offered though nothing was recorded there: it has the phone speak and listen in Pakistani Urdu. */
    const val PAKISTAN = "Pakistan"
    fun of(district: String) = if (district.endsWith("Delhi")) "Delhi" else district
    /** Few people know this district by its own name. */
    fun shown(place: String) = if (place == "Gautam Buddha Nagar") "Noida (Gautam Buddha Nagar)" else place
}
