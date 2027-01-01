package app.guftagu

/** What a learner may or may not follow, the hardest first. Each is what somebody can do by the end of a [level], so whoever can't is helped by the activities of that one. */
enum class Follows(val level: Int, val ask: String) {
    AMONG(5, "People near you are talking to each other. Do you follow most of it?"),
    LIFE(4, "Someone tells you about their life or their work. Do you follow most of it?"),
    KNOWN(3, "Someone tells you about something you both know. Do you follow most of it?"),
    SIMPLE(2, "Someone tells you a simple story, slowly. Do you follow most of it?"),
    SEEN(1, "Someone talks about what's in front of you both. Do you follow most of it?");

    val wire = name.lowercase()
}

/** What a learner said on [day]: the hardest they mostly [follows], or null for none of it, and whether they [hears] plenty. */
data class Grown(val day: Long, val follows: Follows?, val hears: Boolean) {
    /** The level whose activities would help, or null for someone who follows people talking to each other. */
    val from: Int? get() = when (follows) { Follows.AMONG -> null; null -> 1; else -> follows.level + 1 }
    val growing get() = from == null && hears
}

/**
 * "Am I still growing?", as docs/spec/phase-6.md sets it out under P6-01. Whoever follows most of what they hear, and hears plenty, goes on growing by living.
 * So every three months those two things are asked, and when one of them isn't so, the page says what would help. It gives no level and no score, and changes neither.
 */
object Growing {
    /** The page, and its name among the things done. */
    const val PAGE = "growing"
    /** Three months, in days. */
    const val EVERY = 90L
    /** How many activities are shown of a level. */
    const val FEW = 4
    const val HEARS = "In an ordinary week, do you hear people speaking Hindi or Urdu for a good part of most days?"
    /** What an earlier version called its check, whose day still counts. */
    private const val OLD = "un6:checkin"

    fun due(store: Store): Boolean { val last = listOfNotNull(store.finished[PAGE], store.finished[OLD]).maxOrNull() ?: return true; return store.day() - last >= EVERY }
    /** Whether Today brings it up. Before the last level there are other checks. */
    fun waiting(store: Store) = store.settings.effectivePhase == 6 && due(store)
    /** Whether to ask now, or show what was said last. */
    fun asks(store: Store) = store.grown == null || due(store)
    fun answer(store: Store, follows: Follows?, hears: Boolean) { store.grow(Grown(store.day(), follows, hears)); store.finish(PAGE) }

    /** A few activities of level [from]: what they haven't tried, then what there is more of to do, then the rest. Listening comes before speaking, and whoever has no guide is shown what they can do alone. */
    fun help(from: Int, tally: Tally, web: Boolean = false, shown: (RoadMark) -> Boolean = { true }): List<RoadMark> =
        Road.of(from, tally, web).filter { shown(it) && !(tally.store.settings.alone && it.step.helper) }.distinctBy { it.step.start }
            .sortedWith(compareBy({ if (it.step.enough == 0 || it.enough) 2 else if (it.n > 0) 1 else 0 }, { it.step.speaks })).take(FEW)
    /** Where they could hear more: in their own week, and from shows. */
    fun more(tally: Tally): List<RoadMark> = listOf("P4-13", "P6-06", "P5-11", "P6-05").map { id -> Road.ALL.first { it.entry == id } }.map { RoadMark(it, it.count(tally)) }
}
