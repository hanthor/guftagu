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
    fun clipRegister(clip: Clip, meta: ContentMetadata = ContentMetadata.EMPTY): Int {
        if (clip.file == null) meta.of("voice", clip.id)?.let { return it.register.first }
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

    /** True when [place] is explicitly listed in the item's `metadata.txt` varieties (excluding generic `Shared`). */
    fun varietyMatch(kind: String, id: String, place: String, meta: ContentMetadata = ContentMetadata.EMPTY): Boolean {
        if (place.isBlank()) return false
        val entry = if (kind == "story") meta.of("story", id) ?: meta.of("tale", id) else meta.of(kind, id)
        return entry?.specificTo(place) == true
    }

    /** Max word rank in common.txt for the masculine form of a phrase. */
    fun phraseMaxRank(phrase: Phrase, common: Map<String, Int>): Int = phrase.maxRank(common)

    /** Phase 2–5 placement for phrases (Phase 1 has no phrase decks on Today). */
    fun phrasePhase(phrase: Phrase, common: Map<String, Int>, meta: ContentMetadata = ContentMetadata.EMPTY): Int {
        if (phrase.deck in DIALOGUE_IDS) return dialoguePhase(phrase.deck, meta)
        meta.of("deck", phrase.deck)?.let { if (it.phase in 1..6) return it.phase }
        return when (phrase.deck) {
            "register", "poetry", "hindi_register", "dohe" -> 5
            "survival", "daily", "kitchen", "shopping", "travel", "health_care" -> 2
            "work_tech", "storytelling", "verbs_flow", "fillers", "family_life", "pak_daily", "hindi_daily" -> 3
            "society" -> 4
            "tehzeeb", "shishtachar", "opinion" -> if (phraseMaxRank(phrase, common) < 1500) 3 else 4
            "idioms" -> 4
            "shehar", "connect", "grammar", "feelings" -> if (phraseMaxRank(phrase, common) < 1000) 2 else 3
            else -> 3
        }
    }

    fun phraseRegister(deck: String, meta: ContentMetadata = ContentMetadata.EMPTY): IntRange {
        meta.of("deck", deck)?.let { return it.register }
        return when (deck) {
            "poetry", "register" -> 3..4
            "dohe", "hindi_register" -> 0..1
            "tehzeeb", "pak_daily" -> 2..4
            "shishtachar", "hindi_daily" -> 0..2
            "idioms" -> 0..4
            else -> 0..4
        }
    }

    fun storyPhase(story: Story, common: Map<String, Int>, meta: ContentMetadata = ContentMetadata.EMPTY): Int {
        (meta.of("story", story.id) ?: meta.of("tale", story.id))?.let { if (it.phase in 1..6) return it.phase }
        return when {
            story.credit?.old == true -> 2
            story.credit == null -> 3
            story.load(common) <= 650 -> 3
            else -> 4
        }
    }

    fun storyRegister(story: Story, meta: ContentMetadata = ContentMetadata.EMPTY): IntRange {
        (meta.of("story", story.id) ?: meta.of("tale", story.id))?.let { return it.register }
        return when (story.id) {
            "nawab", "bhool", "khat" -> 2..4
            "banaras", "patr", "birbal" -> 0..2
            else -> 0..4
        }
    }

    fun bookPhase(bookId: String, meta: ContentMetadata = ContentMetadata.EMPTY): Int {
        meta.of("book", bookId)?.let { if (it.phase in 1..6) return it.phase }
        return when (bookId) {
            "read", "count", "fire", "tall", "croc" -> 1
            else -> 2
        }
    }

    fun bookRegister(bookId: String, meta: ContentMetadata = ContentMetadata.EMPTY): IntRange =
        meta.of("book", bookId)?.register ?: 0..4

    fun stripPhase(stripId: String, meta: ContentMetadata = ContentMetadata.EMPTY): Int =
        meta.of("strip", stripId)?.takeIf { it.phase in 1..6 }?.phase ?: 2

    fun phonemePhase(id: String, meta: ContentMetadata = ContentMetadata.EMPTY): Int =
        meta.of("phoneme", id)?.takeIf { it.phase in 1..6 }?.phase ?: 1

    fun phonemeRegister(pack: PhonemePack, meta: ContentMetadata = ContentMetadata.EMPTY): IntRange =
        meta.of("phoneme", pack.id)?.register ?: pack.register

    fun siPhase(set: StructuredInputSet, meta: ContentMetadata = ContentMetadata.EMPTY): Int =
        meta.of("si", set.id)?.takeIf { it.phase in 1..6 }?.phase ?: set.phase

    fun siRegister(set: StructuredInputSet, meta: ContentMetadata = ContentMetadata.EMPTY): IntRange =
        meta.of("si", set.id)?.register ?: set.register

    fun watchPhase(watch: Watch, meta: ContentMetadata = ContentMetadata.EMPTY): Int {
        meta.of("watch", watch.video)?.let { if (it.phase in 1..6) return it.phase }
        return watch.level.coerceIn(1, 3)
    }

    fun watchRegister(watch: Watch, meta: ContentMetadata = ContentMetadata.EMPTY): IntRange {
        meta.of("watch", watch.video)?.let { return it.register }
        return when (watch.register.lowercase()) {
            "ur" -> 2..4
            "both" -> 0..4
            else -> 0..2
        }
    }

    private val DIALOGUE_IDS = setOf(
        "makaan", "bazaar", "train", "doctor", "mehmaan", "dost", "rukhsat",
        "chai_shop", "parichay", "tyohar", "upi_shop", "cab_delivery", "office_flat",
        "karachi_chai", "lahore_riksha", "mausam", "ikhtilaf", "darkhwast",
    )

    fun dialoguePhase(id: String, meta: ContentMetadata = ContentMetadata.EMPTY): Int {
        meta.of("talk", id)?.let { if (it.phase in 1..6) return it.phase }
        return when (id) {
            "chai_shop", "parichay", "upi_shop", "karachi_chai" -> 2
            "makaan", "bazaar", "train", "doctor", "cab_delivery", "office_flat", "lahore_riksha", "mausam", "ikhtilaf" -> 3
            "mehmaan", "dost", "rukhsat", "tyohar", "darkhwast" -> 4
            else -> 3
        }
    }

    fun dialogueRegister(id: String, meta: ContentMetadata = ContentMetadata.EMPTY): IntRange {
        meta.of("talk", id)?.let { return it.register }
        return when (id) {
            "mehmaan", "rukhsat", "karachi_chai", "lahore_riksha" -> 2..4
            "parichay", "tyohar" -> 0..2
            else -> 0..4
        }
    }

    fun topicPhase(index: Int, meta: ContentMetadata = ContentMetadata.EMPTY): Int {
        meta.of("topic", "$index")?.let { if (it.phase in 1..6) return it.phase }
        return when (index) {
            0, 2, 6, 10, 11 -> 3
            else -> 4
        }
    }

    fun topicRegister(index: Int, meta: ContentMetadata = ContentMetadata.EMPTY): IntRange =
        meta.of("topic", "$index")?.register ?: 0..4

    fun showPhase(id: String, meta: ContentMetadata = ContentMetadata.EMPTY): Int {
        meta.of("show", id)?.let { if (it.phase in 1..6) return it.phase }
        return when (id) {
            "qissa", "taxi", "hyderabadi", "qalai", "neelesh", "veena", "sitaar" -> 4
            "sarangi", "ibtedai" -> 3
            "storyjam", "karachi", "jyoti", "nawab", "urdunama", "duniya", "dinbhar", "puliyabaazi", "malhar", "khayal", "lallantop", "bbcurdu" -> 5
            "humtv", "vivechana", "urdubagh", "teacher", "lyricist", "shabana", "kahanisuno", "abhivyakti", "rekhtaroom" -> 6
            else -> 5
        }
    }

    fun showRegister(id: String, meta: ContentMetadata = ContentMetadata.EMPTY): IntRange {
        meta.of("show", id)?.let { return it.register }
        return when (id) {
            "duniya", "vivechana", "dinbhar", "puliyabaazi", "neelesh", "kahanisuno", "veena", "malhar", "sarangi", "lallantop", "abhivyakti", "jyoti" -> 0..2
            "urdunama", "urdubagh", "nawab", "rekhtaroom" -> 3..4
            "qissa", "hyderabadi", "karachi", "sitaar", "khayal", "ibtedai", "bbcurdu" -> 2..4
            else -> 0..4
        }
    }

    fun realPhase(kind: String, id: String, meta: ContentMetadata = ContentMetadata.EMPTY): Int {
        meta.of("real", "$kind:$id")?.let { if (it.phase in 1..6) return it.phase }
        return when (kind) {
            "form" -> if (id == "mereko") 4 else 3
            "talk" -> if (id in setOf("greet", "on", "again", "you")) 3 else 4
            "say" -> 4
            else -> 4
        }
    }

    fun realRegister(@Suppress("UNUSED_PARAMETER") kind: String, meta: ContentMetadata = ContentMetadata.EMPTY): IntRange {
        if (!meta.isEmpty()) {
            val matching = meta.byKey.values.filter { it.key.startsWith("real:$kind:") }
            if (matching.isNotEmpty()) return matching.minOf { it.register.first }..matching.maxOf { it.register.last }
        }
        return 0..4
    }

    fun makePhase(id: String, meta: ContentMetadata = ContentMetadata.EMPTY): Int =
        meta.of("make", id)?.takeIf { it.phase in 1..6 }?.phase ?: 2

    fun unitEntryPhase(id: String, meta: ContentMetadata = ContentMetadata.EMPTY): Int {
        meta.of("unit", id)?.let { if (it.phase in 1..6) return it.phase }
        return when (id) {
            "food", "city", "home" -> 2
            "bazaar", "health", "tale", "nature", "welcome" -> 3
            "friends", "opinion", "language", "farewell" -> 4
            "calls" -> 5
            else -> 3
        }
    }

    fun unitRegister(id: String, meta: ContentMetadata = ContentMetadata.EMPTY): IntRange =
        meta.of("unit", id)?.register ?: 0..4
}
