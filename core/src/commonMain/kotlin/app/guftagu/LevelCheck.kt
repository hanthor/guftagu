package app.guftagu

import kotlin.random.Random

/** What a learner shows they can do before moving up: point at what they hear, follow a story, tell it back, follow two people talking to each other. */
enum class Sign { PICTURES, STORY, RETELL, SPEAKERS }

/** A short check before moving up from a level, on what someone can do by its end. [PlacementCheck] places newcomers by the same ones. */
object LevelCheck {
    const val ROUNDS = 10
    const val PASS = 8
    /** The last level with a check for leaving it. */
    const val LAST = 5

    /** What is asked on leaving [level]. Someone who only listens for now, or speaks well below what they understand, isn't asked to [tell] anything. */
    fun signs(level: Int, tell: Boolean = true): List<Sign> = when (level) {
        1, 2 -> listOf(Sign.PICTURES)
        3 -> listOfNotNull(Sign.STORY, Sign.RETELL.takeIf { tell })
        4, 5 -> listOf(Sign.SPEAKERS)
        else -> emptyList()
    }

    /** Whether they may go over the recording a line at a time before the questions. On leaving level 5 they follow it at once, as they would two people beside them. */
    fun clarifies(level: Int) = level in 3..4

    /** Whether to ask for the story back. */
    fun tells(s: Settings) = !s.listenOnly && (s.speakPhase == 0 || s.speakPhase >= 3)

    /** [word] is for the phone's voice to say; without one, the stretch of [clip] from [from] to [to] is played. */
    data class Round(val pictures: List<String>, val answer: String, val word: Line? = null, val clip: Clip? = null, val from: Float = 0f, val to: Float = 0f)

    /**
     * Leaving level 1: everyday words, said by the phone where it [speaks]. Leaving level 2, or with no phone voice: pages of the level's picture books, read by a person.
     * Fewer than [ROUNDS] only where the books have fewer pages to ask about.
     */
    fun rounds(content: Content, level: Int, speaks: Boolean, luck: Random): List<Round> {
        if (level == 1 && speaks) {
            val ids = Together.THINGS.map { it.first }
            return Together.THINGS.shuffled(luck).take(ROUNDS).map { (id, w) -> Round((ids.filter { it != id }.shuffled(luck).take(3) + id).shuffled(luck), id, word = w) }
        }
        return content.books.filter { Curriculum.bookPhase(it.id, content.metadata) == level }
            .flatMap { b -> b.rounds(luck).map { r -> Round(r.among.map { b.picture(it) }, b.picture(r.leaf), clip = b.clip, from = r.leaf.start, to = r.leaf.end) } }
            .shuffled(luck).take(ROUNDS)
    }

    /** Recordings in which one person tells something that happened or used to happen, with a start and an end. */
    val STORIES = listOf("chulha", "chadhna")
    /** How long the recordings are, in seconds: enough to lose the thread in, and short enough to hear twice. */
    private val LONG = 30f..180f

    /**
     * The recording to follow on leaving [level], or null if there is none. One not used in a check before comes first, then one they haven't heard,
     * then one with questions of its own. A story is always one of ours; two speakers may be from the [library].
     */
    fun clip(content: Content, library: List<Clip>, store: Store, level: Int): Clip? {
        val all = when (level) {
            3 -> content.clips.filter { it.id in STORIES }.ifEmpty { content.clips.filter { it.roles.size < 2 && it.questions.size > 1 && it.seconds in LONG } }
            4, 5 -> (content.clips + library).distinctBy { it.id }.filter { it.roles.size > 1 && it.seconds in LONG && !it.held && !it.private && it.segments.size > 3 && store.heard[it.id]?.fault == null }
            else -> emptyList()
        }
        return all.shuffled(Random(store.day())).minWithOrNull(compareBy({ store.passed[key(it)] ?: 0L }, { it.id in store.heard || "clip:${it.id}" in store.finished }, { it.questions.isEmpty() }))
    }

    private fun key(clip: Clip) = "checked:${clip.id}"
    /** Remembers that [clip] was used, so that the next check has another one if there is any. */
    fun used(store: Store, clip: Clip) = store.pass(key(clip))

    /** Whether there is a check on leaving [level], and something to do it with. */
    fun possible(content: Content, library: List<Clip>, store: Store, level: Int) = when (level) {
        1, 2 -> true
        in 3..LAST -> clip(content, library, store, level) != null
        else -> false
    }

    /** Whether [right] answers out of [asked] are enough. */
    fun passed(right: Int, asked: Int) = asked > 0 && right * ROUNDS >= asked * PASS
    /** A little clarifying is needing the words for no more than half the lines. */
    fun little(opened: Int, lines: Int) = opened * 2 <= lines
    /** Telling most of a story back is telling two parts in three. */
    fun toldBack(told: Int, parts: Int) = parts > 0 && told * 3 >= parts * 2
}
