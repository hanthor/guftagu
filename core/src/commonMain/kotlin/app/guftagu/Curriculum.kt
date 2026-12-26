package app.guftagu

import kotlin.math.exp

/**
 * Deterministic placement of every item into a phase (1..6) and spectrum register range (0..4).
 * Items outside a learner's phase or register are held off Today, never hidden from the Library (Rule R4).
 */
object Curriculum {
    /** Two-speaker unscripted phone calls demand turn-tracking, speaker switching, and overlap handling. */
    const val CALL_FACTOR = 1.45f

    /** Difficulty in common-word equivalents, smoothed for short clips and weighted for multi-speaker calls. */
    fun smoothedLoad(
        clip: Clip,
        common: Map<String, Int>,
        pace: Map<String, Pace>,
        fast: Float = 1f,
        shift: FloatArray? = null,
        found: Map<String, Float> = emptyMap(),
    ): Int = (
        clip.need(common, shift) *
            (pace[clip.id]?.strain(fast) ?: 1f) *
            exp((found[clip.id] ?: 0f) / 2) *
            (if (clip.roles.size >= 2) CALL_FACTOR else 1f)
        ).toInt()

    /**
     * Phase 2–5 placement for real native recordings.
     * Evaluated top-down so hard, long, or multi-speaker clips never drop into Phase 2.
     * Phase 1 holds visual-carried input only, never unscripted native clips.
     */
    fun clipPhase(clip: Clip, common: Map<String, Int>, pace: Map<String, Pace> = emptyMap()): Int {
        val load = smoothedLoad(clip, common, pace)
        val p = pace[clip.id]
        return when {
            clip.roles.size >= 2 || clip.seconds > 90f || load > 3500 ||
                (clip.file?.contains("-formal") == true && load > 2500) -> 5
            clip.seconds > 45f || load > 2200 ||
                (p != null && (p.rate >= Pace.FAST || p.clear < Pace.DIM)) -> 4
            clip.seconds > 20f || load > 1200 -> 3
            else -> 2
        }
    }

    /** Spectrum register estimate (0 = formal Hindi .. 4 = polished Urdu) for a recording. */
    fun clipRegister(clip: Clip): Int {
        val f = clip.file.orEmpty()
        val low = f.lowercase()
        return when {
            "-hindi-formal" in low -> 0
            "-hindi" in low || clip.fromHindi -> 1
            "-urdu-formal" in low -> 4
            clip.file != null && ("lucknow" in low || "urdu" in low) -> 3
            clip.file == null && clip.id in SHARED_VOICES -> 2
            clip.file == null -> 3
            else -> 2
        }
    }

    private val SHARED_VOICES = setOf("order", "khana", "machhli", "chulha", "pani", "pahaad", "sehat")

    /** Max word rank in common.txt for the masculine form of a phrase. */
    fun phraseMaxRank(phrase: Phrase, common: Map<String, Int>): Int =
        Content.words(phrase.line.forSpeaker(false).ur).maxOfOrNull { common[it] ?: common.size } ?: 0

    /** Phase 2–5 placement for phrases (Phase 1 has no phrase decks on Today). */
    fun phrasePhase(phrase: Phrase, common: Map<String, Int>): Int {
        val maxRank = phraseMaxRank(phrase, common)
        return when (phrase.deck) {
            "register", "poetry", "hindi_register", "dohe" -> 5
            "survival" -> 2
            "tehzeeb", "shishtachar", "opinion" -> if (maxRank < 1500) 3 else 4
            "idioms" -> 4
            "shehar", "connect", "grammar", "feelings" -> if (maxRank < 1000) 2 else 3
            in DIALOGUE_IDS -> dialoguePhase(phrase.deck)
            else -> 3
        }
    }

    fun phraseRegister(deck: String): IntRange = when (deck) {
        "poetry", "register" -> 3..4
        "dohe", "hindi_register" -> 0..1
        "tehzeeb" -> 2..4
        "shishtachar" -> 0..2
        "idioms" -> 0..4
        else -> 0..4
    }

    fun storyPhase(story: Story, common: Map<String, Int>): Int = when {
        story.credit?.old == true -> 2
        story.credit == null -> 3
        story.load(common) <= 650 -> 3
        else -> 4
    }

    fun storyRegister(story: Story): IntRange = when (story.id) {
        "nawab", "bhool", "khat" -> 2..4
        "banaras", "patr", "birbal" -> 0..2
        else -> 0..4
    }

    fun bookPhase(bookId: String): Int = when (bookId) {
        "read", "count", "fire", "tall", "croc" -> 1
        else -> 2
    }

    fun bookRegister(@Suppress("UNUSED_PARAMETER") bookId: String): IntRange = 0..4

    fun watchPhase(watch: Watch): Int = watch.level.coerceIn(1, 3)

    fun watchRegister(watch: Watch): IntRange = when (watch.register.lowercase()) {
        "ur" -> 2..4
        "both" -> 0..4
        else -> 0..2
    }

    private val DIALOGUE_IDS = setOf(
        "makaan", "bazaar", "train", "doctor", "mehmaan", "dost", "rukhsat",
        "chai_shop", "parichay", "tyohar", "upi_shop", "cab_delivery", "office_flat",
        "karachi_chai", "lahore_riksha",
    )

    fun dialoguePhase(id: String): Int = when (id) {
        "chai_shop", "parichay", "upi_shop", "karachi_chai" -> 2
        "makaan", "bazaar", "train", "doctor", "cab_delivery", "office_flat", "lahore_riksha" -> 3
        "mehmaan", "dost", "rukhsat", "tyohar" -> 4
        else -> 3
    }

    fun dialogueRegister(id: String): IntRange = when (id) {
        "mehmaan", "rukhsat", "karachi_chai", "lahore_riksha" -> 2..4
        "parichay", "tyohar" -> 0..2
        else -> 0..4
    }

    fun topicPhase(index: Int): Int = when (index) {
        0, 2, 6, 10, 11 -> 3
        else -> 4
    }

    fun topicRegister(@Suppress("UNUSED_PARAMETER") index: Int): IntRange = 0..4

    fun showPhase(id: String): Int = when (id) {
        "storyjam", "qissa", "taxi", "hyderabadi", "qalai", "neelesh", "veena", "sitaar" -> 4
        "karachi", "jyoti", "nawab", "urdunama", "duniya", "dinbhar", "puliyabaazi", "malhar", "khayal" -> 5
        "humtv", "vivechana", "urdubagh", "teacher", "lyricist", "shabana", "kahanisuno" -> 6
        else -> 5
    }

    fun showRegister(id: String): IntRange = when (id) {
        "duniya", "vivechana", "dinbhar", "puliyabaazi", "neelesh", "kahanisuno", "veena", "malhar" -> 0..2
        "urdunama", "urdubagh", "nawab" -> 3..4
        "qissa", "hyderabadi", "karachi", "sitaar", "khayal" -> 2..4
        else -> 0..4
    }

    fun realPhase(kind: String, id: String): Int = when (kind) {
        "form" -> if (id == "mereko") 4 else 3
        "talk" -> if (id in setOf("greet", "on", "again", "you")) 3 else 4
        "say" -> 4
        else -> 4
    }

    fun realRegister(@Suppress("UNUSED_PARAMETER") kind: String): IntRange = 0..4

    fun makePhase(@Suppress("UNUSED_PARAMETER") id: String): Int = 2

    fun unitEntryPhase(id: String): Int = when (id) {
        "food", "city", "home" -> 2
        "bazaar", "health", "tale", "nature", "welcome" -> 3
        "friends", "opinion", "language", "farewell" -> 4
        "calls" -> 5
        else -> 3
    }

    fun unitRegister(@Suppress("UNUSED_PARAMETER") id: String): IntRange = 0..4
}
