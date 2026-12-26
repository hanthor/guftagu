package app.guftagu

/**
 * Six plain-language phases grounded in GPA and ALG.
 * Vocabulary bands are rough receptive guides for placement and auditing, never fluency promises or hour targets (Rule P1).
 */
enum class Phase(
    val number: Int,
    val title: String,
    val canDo: String,
    val summary: String,
    val seedWords: Float,
    val startSeconds: Float,
) {
    HERE_AND_NOW(
        1,
        "Here and now",
        "I'm new, or I only recognize a few greetings and words.",
        "Visual videos, picture books, and pointing with a helper.",
        350f,
        10f,
    ),
    BUILDING_STORIES(
        2,
        "Building stories",
        "I catch slow, clear talk about what I can see, and simple stories.",
        "Longer picture books, fables, routines, and ultra-clear short clips.",
        750f,
        15f,
    ),
    SHARED_STORIES(
        3,
        "Shared stories & everyday talk",
        "I handle simple everyday conversations and short stories on familiar topics.",
        "Short stories, everyday dialogues, clear real clips, and core phrases.",
        1400f,
        22f,
    ),
    DEEP_LIFE(
        4,
        "Deep life sharing",
        "I talk about my life, past events, and everyday work, though fast talk loses me.",
        "Medium real recordings, longer stories, nuanced talk, and life stories.",
        2400f,
        35f,
    ),
    NATIVE_TO_NATIVE(
        5,
        "Native to native",
        "I follow most everyday talk between native speakers, including calls, with some gaps.",
        "Unscripted phone calls, long monologues, formal speech, and podcasts.",
        3800f,
        60f,
    ),
    OUT_IN_THE_WORLD(
        6,
        "Out in the world",
        "I follow fast speech, jokes, podcasts, and shows, and want to keep growing.",
        "Full native shows, your own video clips, and real-world conversations.",
        5200f,
        90f,
    );

    companion object {
        fun of(number: Int): Phase = entries.find { it.number == number } ?: SHARED_STORIES

        /** Maps legacy 1..4 [Settings.level] onto the six-phase roadmap. */
        fun fromLegacyLevel(level: Int): Phase = when (level) {
            1 -> HERE_AND_NOW
            2 -> SHARED_STORIES
            3 -> DEEP_LIFE
            4 -> NATIVE_TO_NATIVE
            else -> DEEP_LIFE
        }

        /** Writes the matching legacy [Settings.level] (1..4) alongside [phase] for older builds and backups. */
        fun toLegacyLevel(phase: Int): Int = when (phase) {
            1, 2 -> 1
            3 -> 2
            4 -> 3
            else -> 4
        }
    }
}

/**
 * Five labeled discrete stops along the Hindi–Urdu spectrum.
 * Stop 2 (Everyday Hindustani) is the neutral spoken middle, Devanagari first.
 */
enum class Spectrum(
    val stop: Int,
    val label: String,
    val sub: String,
    val lean: String,
) {
    PURE_HINDI(0, "Pure Hindi", "Devanagari only, Hindi words and instructor", "hi"),
    MOSTLY_HINDI(1, "Mostly Hindi", "Devanagari first, everyday Hindi", "hi"),
    EVERYDAY_HINDUSTANI(2, "Everyday Hindustani", "Shared spoken middle, Devanagari first", ""),
    MOSTLY_URDU(3, "Mostly Urdu", "Nastaliq first, everyday Urdu", "ur"),
    PURE_URDU(4, "Pure Urdu", "Nastaliq only, polished Urdu and Lucknow style", "ur");

    companion object {
        fun of(stop: Int): Spectrum = entries.find { it.stop == stop } ?: EVERYDAY_HINDUSTANI

        fun fromLean(lean: String): Spectrum = when (lean) {
            "hi" -> MOSTLY_HINDI
            "ur" -> MOSTLY_URDU
            else -> EVERYDAY_HINDUSTANI
        }

        fun registerKey(stop: Int): String = when {
            stop <= 1 -> "hi"
            stop == 2 -> "both"
            else -> "ur"
        }
    }
}

/**
 * Regional variety focus orthogonal to [Spectrum] (register/script).
 * Maps cleanly onto [Settings.place] so learners can focus on Lucknowi, Pakistani Urdu,
 * Delhi, Mumbai, Hyderabad, or shared Hindustani without hiding the Library (Rule R4).
 */
enum class Variety(val place: String, val label: String, val greeting: String, val pakistanFirst: Boolean = false) {
    ANYWHERE("", "Anywhere", "Namaste!"),
    LUCKNOW("Lucknow", "Lucknow", "Aadaab!"),
    PAKISTAN("Pakistan", "Pakistan", "Assalaam-o-Alaikum!", pakistanFirst = true),
    DELHI("Delhi", "Delhi", "Namaste!"),
    MUMBAI("Mumbai", "Mumbai", "Namaste!"),
    HYDERABAD("Hyderabad", "Hyderabad", "Aadaab!");

    companion object {
        fun ofPlace(place: String): Variety = entries.find { it.place.equals(place, ignoreCase = true) } ?: ANYWHERE
    }
}
