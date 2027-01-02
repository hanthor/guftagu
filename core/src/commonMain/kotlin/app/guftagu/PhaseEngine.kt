package app.guftagu

/**
 * Qualitative snapshot of a learner's phase status for Today and the Roadmap screen (Rule P6).
 * Never exposes hour counts or fluency scores (Rule P1).
 */
data class PhaseStatus(
    val current: Phase,
    val speakPhase: Phase,
    val readyFor: Phase?,
    val progressLines: List<String>,
    val readyNow: Boolean,
    val booksDone: Int = 0,
    val watchDone: Int = 0,
    val storiesDone: Int = 0,
    val talksDone: Int = 0,
    val clipsDone: Int = 0,
    val longestSeconds: Float? = null,
)

/**
 * Multi-signal ability estimation and humane phase progression with 2-day hysteresis,
 * 7-day snooze, and zero silent demotions.
 */
object PhaseEngine {
    const val SNOOZE_DAYS = 7L
    /** Days of practice before a beginner is offered the second level: understanding takes longer than a few books. */
    const val FIRST_DAYS = 14
    /** Seconds of listening before the second level is offered. Not shown to the learner (Rule P1). */
    const val FIRST_LISTENING = 20 * 3600

    /** Videos of the first level that, with four books, leave it. */
    const val FIRST_VIDEOS = 12

    /** Videos of the second level that show as much as easy recordings do before the third is offered. */
    const val SECOND_VIDEOS = 20

    /** Seconds of videos and Keep listening heard. Videos watched before they were counted count once each. */
    fun listening(content: Content, store: Store): Int =
        store.listened + maxOf(store.watched, content.watch.filter { "watch:${it.video}" in store.finished }.sumOf { it.minutes * 60 })

    /**
     * Computes receptive [Ability] from all meaningful comprehension signals:
     * picture books, beginner videos, helper sessions, stories/tales, and real voice ratings.
     */
    fun ability(
        content: Content,
        library: List<Clip>,
        store: Store,
        clipsById: Map<String, Clip>? = null,
        fastOverride: Float? = null,
        shift: FloatArray? = Lexicon.shift(content.common, store),
    ): Ability {
        val s = store.settings
        val startPhase = Phase.of(s.effectivePhase)
        var able = Ability(Ability.of(startPhase.seedWords))
        val clips = clipsById ?: (content.clips + library).associateBy { it.id }
        val fast = fastOverride ?: run {
            val stops = store.stops().toMap()
            if (stops.isEmpty()) 1f else 0.7f + 1.5f * (stops[Stop.FAST] ?: 0) / stops.values.sum()
        }
        fun load(c: Clip) = Curriculum.smoothedLoad(c, content.common, content.pace, fast, shift, store.crowd.hard)

        // Collect all finished events chronologically so early books/videos gently precede later clips.
        val events = mutableListOf<Triple<Long, String, () -> Unit>>()
        content.books.forEach { b ->
            store.finished["book:${b.id}"]?.let { d ->
                val target = if (Curriculum.bookPhase(b.id, content.metadata) == 1) 700 else 1100
                events += Triple(d, "book:${b.id}") { able = able.after(target, Heard(Felt.RIGHT, 1, 1), trust = 0.25f) }
            }
        }
        content.watch.forEach { w ->
            store.finished["watch:${w.video}"]?.let { d ->
                val target = when (Curriculum.watchPhase(w, content.metadata)) {
                    1 -> 600
                    2 -> 1000
                    else -> 1500
                }
                events += Triple(d, "watch:${w.video}") { able = able.after(target, Heard(Felt.RIGHT, 1, 1), trust = 0.1f) }
            }
        }
        store.finished.entries.filter { it.key == TOGETHER || it.key.startsWith("$TOGETHER:") }.forEach { (k, d) ->
            events += Triple(d, k) { able = able.after(900, Heard(Felt.RIGHT, 1, 1), trust = 0.3f) }
        }
        content.allStories.forEach { st ->
            store.finished["story:${st.id}"]?.let { d ->
                val target = when (Curriculum.storyPhase(st, content.common, content.metadata)) {
                    2 -> 1200
                    3 -> 1800
                    else -> 2800
                }
                events += Triple(d, "story:${st.id}") { able = able.after(target, Heard(Felt.RIGHT, 1, 1), trust = 0.35f) }
            }
        }
        store.heard.forEach { (id, h) ->
            clips[id]?.let { c ->
                val d = store.finished["clip:$id"] ?: 0L
                events += Triple(d, "clip:$id") {
                    able = able.after(load(c), h, if (h.felt == Felt.HARD && c.seconds > 45) 0.3f else 1f)
                }
            }
        }
        events.sortedWith(compareBy({ it.first }, { it.second })).forEach { it.third() }
        return able
    }

    /** True if the learner's last three rated recordings contain at least two HARD ratings. */
    fun recentHardStreak(store: Store): Boolean {
        val recent = store.heard.entries
            .filter { it.value.felt != null && it.value.fault == null }
            .sortedWith(compareBy({ -(store.finished["clip:${it.key}"] ?: 0L) }, { it.key }))
            .take(3)
        return recent.size >= 2 && recent.count { it.value.felt == Felt.HARD } >= 2
    }

    /** Checks whether sustained evidence supports moving from current phase to the next. */
    fun readyForNext(content: Content, library: List<Clip>, store: Store, able: Ability = ability(content, library, store)): Boolean {
        val current = store.settings.effectivePhase
        if (current >= 6 || recentHardStreak(store)) return false
        val clips = (content.clips + library).associateBy { it.id }
        val listenOnly = store.settings.listenOnly

        fun comfClips(minPhase: Int, minSec: Float = 0f): Int = store.heard.count { (id, h) ->
            if (h.fault != null || h.felt !in listOf(Felt.EASY, Felt.RIGHT)) return@count false
            val c = clips[id] ?: return@count false
            Curriculum.clipPhase(c, content.common, content.pace) >= minPhase && c.seconds >= minSec
        }

        val ph1Books = content.books.count { Curriculum.bookPhase(it.id, content.metadata) == 1 && "book:${it.id}" in store.finished }
        val ph2Books = content.books.count { Curriculum.bookPhase(it.id, content.metadata) == 2 && "book:${it.id}" in store.finished }
        val watchL1 = content.watch.count { Curriculum.watchPhase(it, content.metadata) == 1 && "watch:${it.video}" in store.finished }
        val watchL2 = content.watch.count { Curriculum.watchPhase(it, content.metadata) == 2 && "watch:${it.video}" in store.finished }
        val togetherCount = store.finished.keys.count { it == TOGETHER || it.startsWith("$TOGETHER:") }
        val fablesDone = content.fables.count { "story:${it.id}" in store.finished }
        val ph3Stories = content.allStories.count { Curriculum.storyPhase(it, content.common, content.metadata) == 3 && "story:${it.id}" in store.finished }
        val dialoguesDone = content.dialogues.count { "talk:${it.id}" in store.finished }
        val retellsDone = store.told.values.count { it.first > 0 }
        val roundsDone = store.finished.keys.count { it.startsWith("round:") }
        val realSetsDone = store.finished.keys.count { it.startsWith("form:") || it.startsWith("keep:") || it.startsWith("act:") || it.startsWith("say:") || it == "sayings" }
        val showsDone = content.shows.count { "show:${it.id}" in store.finished }

        return when (current) {
            1 -> store.days.values.count { it.active } >= FIRST_DAYS && listening(content, store) >= FIRST_LISTENING && ((ph1Books >= 4 && (watchL1 >= FIRST_VIDEOS || togetherCount >= 3)) || comfClips(2) >= 5)
            // Only one easy recording comes with the app, so without downloads the videos of this level say as much. The check before moving up has the last word.
            2 -> (ph2Books >= 3 || fablesDone >= 3) && (comfClips(2) >= 5 && able.words >= 1100f || watchL2 >= SECOND_VIDEOS)
            3 -> comfClips(3, 20f) >= 10 && ph3Stories >= 3 && able.words >= 2100f &&
                (listenOnly || dialoguesDone >= 2 || retellsDone >= 1)
            4 -> comfClips(4, 45f) >= 15 && able.words >= 3400f && (roundsDone >= 2 || realSetsDone >= 3)
            5 -> comfClips(5, 90f) >= 10 && able.words >= 4800f && showsDone >= 2
            else -> false
        }
    }

    /**
     * Records when readiness first held (in [Store.passed] as `ready:N`) and returns [PhaseStatus]
     * with 2-day hysteresis, 7-day snooze (`snooze-phase:N`), and `phasePinned` respected.
     */
    fun status(content: Content, library: List<Clip>, store: Store, record: Boolean = false): PhaseStatus {
        val current = Phase.of(store.settings.effectivePhase)
        val speak = Phase.of(store.settings.effectiveSpeakPhase)
        val able = ability(content, library, store)
        val readyNow = readyForNext(content, library, store, able)
        val nextNum = (current.number + 1).coerceAtMost(6)
        val readyKey = "ready:$nextNum"
        val today = store.day()

        if (record && readyNow && current.number < 6 && readyKey !in store.passed) {
            store.pass(readyKey)
        }
        val firstReadyDay = store.passed[readyKey]
        val snoozed = snoozed(store, nextNum)
        val activeDays = store.days.values.count { it.active }
        // Sustained practice says so, or everything on the way through this level has been done.
        val showOffer = current.number < 6 && !store.settings.phasePinned && !snoozed &&
            (readyNow && firstReadyDay != null && today > firstReadyDay && activeDays >= 2 || Road.finished(Road.of(current.number, Tally(content, library, store))))

        val clips = (content.clips + library).associateBy { it.id }
        val booksDone = content.books.count { "book:${it.id}" in store.finished }
        val watchDone = content.watch.count { "watch:${it.video}" in store.finished }
        val storiesDone = content.allStories.count { "story:${it.id}" in store.finished }
        val talksDone = content.dialogues.count { "talk:${it.id}" in store.finished }
        val clipsDone = store.finished.keys.count { it.startsWith("clip:") }
        val longest = store.finished.keys
            .filter { it.startsWith("clip:") }
            .mapNotNull { clips[it.removePrefix("clip:")]?.seconds }
            .maxOrNull()

        val lines = buildList {
            if (booksDone > 0) add("Picture books heard: $booksDone")
            if (watchDone > 0) add("Beginner videos watched: $watchDone")
            if (storiesDone > 0) add("Stories finished: $storiesDone")
            if (talksDone > 0) add("Conversations practised: $talksDone")
            if (clipsDone > 0) add("Real recordings finished: $clipsDone")
            if (longest != null) add("Longest real clip: ${clock(longest)}")
        }
        return PhaseStatus(current, speak, if (showOffer) Phase.of(nextNum) else null, lines, readyNow, booksDone, watchDone, storiesDone, talksDone, clipsDone, longest)
    }

    /** Whether they put off [nextPhase], or missed its check, in the last [SNOOZE_DAYS] days. */
    fun snoozed(store: Store, nextPhase: Int) = store.passed["snooze-phase:$nextPhase"]?.let { store.day() - it < SNOOZE_DAYS } == true

    /** Snoozes the phase-up suggestion for [SNOOZE_DAYS] days. */
    fun snooze(store: Store, nextPhase: Int) {
        store.pass("snooze-phase:$nextPhase")
    }

    /** Accepts the move up to [nextPhase], keeping automatic progression unpinned. */
    fun moveUp(store: Store, nextPhase: Int) {
        store.update { it.withPhase(nextPhase, pinned = false) }
    }
}
