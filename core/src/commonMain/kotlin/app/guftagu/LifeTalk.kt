package app.guftagu

/** The way through one story from somebody's life, always in this order. A learner can stop after any of them and carry on another day. */
enum class LifeStep(val title: String) {
    RECORD("Ask, listen and record"),
    LISTEN("Listen to it on your own"),
    CLEAR("Clear it up together"),
    FIND("Find what to ask more about"),
    MORE("Record more about one thing"),
    AGAIN("Listen to it all again"),
    TELL("Tell them what you understood"),
    /** Nothing left to do, though something else can still be asked about. */
    DONE("Finished");

    companion object { val WAY = entries - DONE }
}

/**
 * A place in the recording, or something in the learner's own words where [at] is below 0. [n] tells it from the others in the same talk.
 * [done] is whether it has been cleared up, and [story] the recording that came from asking more about it.
 */
data class Moment(val n: Int, val at: Float = NOWHERE, val note: String = "", val done: Boolean = false, val story: String = "") {
    val placed get() = at >= 0
    companion object { const val NOWHERE = -1f }
}

/**
 * One story from somebody's life, being worked through. [ask] is the id of the question that opened it, and [story] the recording of the answer, by its id among the private ones, or [ELSEWHERE].
 * [far] is whether the person sends recordings from another phone. [unclear] and [more] are what to clear up and what to ask more about, and [pick] the [Moment.n] being asked about, or 0.
 * [sum] is what the learner understood, in their own words, and [talk] the [Talk] made of it when it was last finished, or 0.
 */
data class LifeTalk(val id: Int, val day: Long, val ask: String, val step: LifeStep = LifeStep.RECORD, val story: String = "", val far: Boolean = false,
                    val unclear: List<Moment> = emptyList(), val more: List<Moment> = emptyList(), val pick: Int = 0, val sum: String = "", val talk: Int = 0) {
    val done get() = step == LifeStep.DONE
    val picked get() = more.find { it.n == pick }
    /** What came from asking more, in the order it was asked. */
    val expansions get() = more.map { it.story }.filter { it.isNotEmpty() }
    /** Every recording in it that the app holds. */
    val recordings get() = (listOf(story) + expansions).filter { it.isNotEmpty() && it != ELSEWHERE }
    val leftUnclear get() = unclear.count { !it.done }
    /** What was mentioned and hasn't been asked about yet. */
    val leftToAsk get() = more.filter { it.story.isEmpty() }

    /** The step to show. Without its recording there is nothing to listen to, so a story whose recording was deleted, or that came in a backup without it, begins again there. */
    fun at(has: (String) -> Boolean): LifeStep = if (!done && !held(story, has)) LifeStep.RECORD else step
    private fun held(id: String, has: (String) -> Boolean) = id == ELSEWHERE || id.isNotEmpty() && has(id)

    /** Whether what [step] is for has been done, so that the next can begin. The steps that are only for listening and talking are left to the learner. */
    fun ready(has: (String) -> Boolean): Boolean = when (at(has)) {
        LifeStep.RECORD -> held(story, has)
        LifeStep.MORE -> picked?.let { held(it.story, has) } == true
        LifeStep.TELL -> sum.isNotBlank()
        else -> true
    }
    /** On to the next step. With nothing marked to ask about there is nothing more to record. */
    fun next(): LifeTalk = when (step) {
        LifeStep.FIND -> leftToAsk.let { left -> if (left.isEmpty()) copy(step = LifeStep.AGAIN, pick = 0) else copy(step = LifeStep.MORE, pick = left.find { it.n == pick }?.n ?: left.first().n) }
        LifeStep.DONE -> this
        else -> copy(step = LifeStep.entries[step.ordinal + 1])
    }
    /** Back to the step before, with everything kept. */
    fun back(): LifeTalk = when (step) {
        LifeStep.RECORD -> this
        LifeStep.AGAIN -> copy(step = LifeStep.FIND)
        else -> copy(step = LifeStep.entries[step.ordinal - 1])
    }
    /** One story opens others: from the end, on to something else they mentioned. */
    fun another(): LifeTalk = copy(step = LifeStep.FIND, pick = 0)

    private fun List<Moment>.with(at: Float, note: String) = if (at >= 0 && any { it.placed && it.at in at - NEAR..at + NEAR }) this
        else (this + Moment((maxOfOrNull { it.n } ?: 0) + 1, at, note)).sortedBy { if (it.placed) it.at else Float.MAX_VALUE }
    /** Marks a place. A second tap in the same breath marks nothing new. */
    fun markUnclear(at: Float = Moment.NOWHERE, note: String = "") = copy(unclear = unclear.with(at, note))
    fun markMore(at: Float = Moment.NOWHERE, note: String = "") = copy(more = more.with(at, note))
    fun changeUnclear(m: Moment) = copy(unclear = unclear.map { if (it.n == m.n) m else it })
    fun changeMore(m: Moment) = copy(more = more.map { if (it.n == m.n) m else it })
    fun dropUnclear(n: Int) = copy(unclear = unclear.filter { it.n != n })
    fun dropMore(n: Int) = copy(more = more.filter { it.n != n }, pick = if (pick == n) 0 else pick)
    /** Keeps [recording] as the answer for the step it was made in. A new answer to the opening question makes the places marked in the old one mean nothing. */
    fun recorded(recording: String): LifeTalk = when {
        step == LifeStep.MORE -> picked?.let { changeMore(it.copy(story = recording)) } ?: this
        recording == story -> this
        else -> copy(step = LifeStep.RECORD, story = recording, unclear = unclear.filter { !it.placed }, more = more.filter { !it.placed })
    }

    companion object {
        /** A recording kept outside the app: on the phone's own recorder, or on another device. */
        const val ELSEWHERE = "elsewhere"
        private const val NEAR = 1.5f
        /** How much is played before a marked place, and after it, so that it makes sense by itself. */
        const val BEFORE = 6f
        const val AFTER = 3f
        /** How far one tap goes back: about a phrase. */
        const val PHRASE = 5f
    }
}
