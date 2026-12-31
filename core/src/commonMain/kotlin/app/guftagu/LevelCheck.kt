package app.guftagu

import kotlin.random.Random

/** A short check by ear before moving up from one of the first two levels: hear something, tap its picture. */
object LevelCheck {
    const val ROUNDS = 10
    const val PASS = 8

    fun needed(level: Int) = level == 1 || level == 2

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

    /** Whether [right] answers out of [asked] are enough. */
    fun passed(right: Int, asked: Int) = asked > 0 && right * ROUNDS >= asked * PASS
}
