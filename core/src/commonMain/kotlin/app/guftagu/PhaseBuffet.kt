package app.guftagu

/**
 * Cumulative, compounding activity buffet for [phase] (1..6) and the learner's Hindi–Urdu spectrum stop.
 * Every list holds everything unlocked through [phase] (`<= phase`), while `new*` subsets expose
 * what just unlocked at [phase] (`== phase`).
 */
data class PhaseCatalog(
    val phase: Int,
    val watch: List<Watch>,
    val newWatch: List<Watch>,
    val books: List<Book>,
    val newBooks: List<Book>,
    val phonemes: List<PhonemePack>,
    val newPhonemes: List<PhonemePack>,
    val structuredInput: List<StructuredInputSet>,
    val newStructuredInput: List<StructuredInputSet>,
    val strips: List<SoloStrip>,
    val silentVideos: List<SilentVideo>,
    val makes: List<Make>,
    val stories: List<Story>,
    val newStories: List<Story>,
    val clips: List<Clip>,
    val newClips: List<Clip>,
    val dialogues: List<Dialogue>,
    val newDialogues: List<Dialogue>,
    val decks: List<Deck>,
    val newDecks: List<Deck>,
    val realForms: List<RealSet>,
    val newRealForms: List<RealSet>,
    val realTalk: List<RealSet>,
    val newRealTalk: List<RealSet>,
    val hasSayings: Boolean,
    val topics: List<Int>,
    val newTopics: List<Int>,
    val shows: List<Show>,
    val newShows: List<Show>,
    val hasTogether: Boolean,
    val hasBarrier: Boolean,
    val hasRounds: Boolean,
    val hasTell: Boolean,
    val hasLife: Boolean,
    val hasSketch: Boolean,
    val hasAsk: Boolean,
    val hasInterviews: Boolean,
    val hasShelf: Boolean,
    val hasTrack: Boolean,
    val hasVideos: Boolean,
    val hasSprints: Boolean,
    val hasReading: Boolean,
) {
    /** How many distinct activity categories are available in this phase buffet. */
    fun activityKindsCount(): Int = listOf(
        watch.isNotEmpty(),
        books.isNotEmpty(),
        phonemes.isNotEmpty(),
        structuredInput.isNotEmpty(),
        strips.isNotEmpty(),
        silentVideos.isNotEmpty(),
        makes.isNotEmpty(),
        stories.isNotEmpty(),
        clips.isNotEmpty(),
        dialogues.isNotEmpty(),
        decks.isNotEmpty(),
        realForms.isNotEmpty(),
        realTalk.isNotEmpty(),
        hasSayings,
        topics.isNotEmpty(),
        shows.isNotEmpty(),
        hasTogether,
        hasBarrier,
        hasRounds,
        hasTell,
        hasLife,
        hasSketch,
        hasAsk,
        hasInterviews,
        hasShelf,
        hasTrack,
        hasVideos,
        hasSprints,
        hasReading,
    ).count { it }

    fun isEmpty(): Boolean = activityKindsCount() == 0
}

/** Builds each phase's cumulative activity buffet directly from [Curriculum] and `metadata.txt`. */
object PhaseBuffet {
    internal fun deckPhase(content: Content, deck: Deck): Int {
        val meta = content.metadata
        return meta.of("deck", deck.id)?.phase?.takeIf { it in 1..6 }
            ?: deck.phrases.minOfOrNull { Curriculum.phrasePhase(it, content.common, meta) }
            ?: 3
    }

    fun forPhase(content: Content, library: List<Clip>, store: Store, phase: Int): PhaseCatalog {
        val p = phase.coerceIn(1, 6)
        val set = store.settings
        val spec = set.effectiveSpectrum
        val place = set.place
        val meta = content.metadata

        val watch = content.watch.filter {
            Curriculum.watchPhase(it, meta) <= p && spec in Curriculum.watchRegister(it, meta)
        }
        val books = content.books.filter {
            Curriculum.bookPhase(it.id, meta) <= p && spec in Curriculum.bookRegister(it.id, meta)
        }
        val phonemes = content.phonemes.filter {
            Curriculum.phonemePhase(it.id, meta) <= p && spec in Curriculum.phonemeRegister(it, meta)
        }
        val structuredInput = content.structuredInput.filter {
            Curriculum.siPhase(it, meta) <= p && spec in Curriculum.siRegister(it, meta)
        }
        val strips = if (p >= 2) content.strips.filter { Curriculum.stripPhase(it.id, meta) <= p } else emptyList()
        val silentVideos = content.silentVideos
        val makes = if (p >= 2) content.makes else emptyList()
        val stories = content.allStories
            .filter { Curriculum.storyPhase(it, content.common, meta) <= p && spec in Curriculum.storyRegister(it, meta) }
            .sortedBy { if (Curriculum.varietyMatch("story", it.id, place, meta)) 0 else 1 }
        val clips = if (p == 1) emptyList() else (content.clips + library).filter {
            !it.held && it.seconds >= Content.SHORT && Curriculum.clipPhase(it, content.common, content.pace) <= p
        }
        val dialogues = content.dialogues
            .filter { Curriculum.dialoguePhase(it.id, meta) <= p && spec in Curriculum.dialogueRegister(it.id, meta) }
            .sortedBy { if (Curriculum.varietyMatch("talk", it.id, place, meta)) 0 else 1 }
        val decks = content.decks.filter { d ->
            deckPhase(content, d) <= p && spec in Curriculum.phraseRegister(d.id, meta)
        }
        val realForms = content.real.forms.filter { Curriculum.realPhase("form", it.id, meta) <= p }
        val realTalk = content.real.talk.filter {
            Curriculum.realPhase("talk", it.id, meta) <= p && spec in Curriculum.realRegister("talk", meta)
        }
        val topics = content.topics.indices.filter { Curriculum.topicPhase(it, meta) <= p }
        val shows = content.shows
            .filter { Curriculum.showPhase(it.id, meta) <= p && spec in Curriculum.showRegister(it.id, meta) }
            .sortedBy { if (Curriculum.varietyMatch("show", it.id, place, meta)) 0 else 1 }

        return PhaseCatalog(
            phase = p,
            watch = watch,
            newWatch = watch.filter { Curriculum.watchPhase(it, meta) == p },
            books = books,
            newBooks = books.filter { Curriculum.bookPhase(it.id, meta) == p },
            phonemes = phonemes,
            newPhonemes = phonemes.filter { Curriculum.phonemePhase(it.id, meta) == p },
            structuredInput = structuredInput,
            newStructuredInput = structuredInput.filter { Curriculum.siPhase(it, meta) == p },
            strips = strips,
            silentVideos = silentVideos,
            makes = makes,
            stories = stories,
            newStories = stories.filter { Curriculum.storyPhase(it, content.common, meta) == p },
            clips = clips,
            newClips = if (p == 1) emptyList() else clips.filter {
                val cp = Curriculum.clipPhase(it, content.common, content.pace)
                if (p == 6) cp >= 5 else cp == p
            },
            dialogues = dialogues,
            newDialogues = dialogues.filter { Curriculum.dialoguePhase(it.id, meta) == p },
            decks = decks,
            newDecks = decks.filter { deckPhase(content, it) == p },
            realForms = realForms,
            newRealForms = realForms.filter { Curriculum.realPhase("form", it.id, meta) == p },
            realTalk = realTalk,
            newRealTalk = realTalk.filter { Curriculum.realPhase("talk", it.id, meta) == p },
            hasSayings = p >= 4 && spec in Curriculum.realRegister("say", meta),
            topics = topics,
            newTopics = topics.filter { Curriculum.topicPhase(it, meta) == p },
            shows = shows,
            newShows = shows.filter { Curriculum.showPhase(it.id, meta) == p },
            hasTogether = p >= 1,
            hasBarrier = p >= 1,
            hasRounds = p >= 3,
            hasTell = p >= 3,
            hasLife = p >= 4,
            hasSketch = p >= 2,
            hasAsk = p >= 4,
            hasInterviews = p >= 3,
            hasShelf = p >= 3,
            hasTrack = p >= 2 && store.kept.size >= Track.FEWEST,
            hasVideos = p >= 4,
            hasSprints = p >= 5,
            hasReading = !set.noReading && set.learning.isNotEmpty(),
        )
    }
}
