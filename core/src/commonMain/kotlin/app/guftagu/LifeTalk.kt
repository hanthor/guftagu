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

/** What is done with each thing they mentioned, in this order. */
enum class AskStep(val title: String) {
    RECORDED("Recorded"), CLEARED("Cleared up"), WORDS("New words"), LOOKED("Looked over for more"), HEARD("Heard again");
    companion object { val AFTER = entries - RECORDED }
}

/**
 * A place in the recording, or something in the learner's own words where [at] is below 0. [n] tells it from the others in the same talk.
 * [done] is whether it has been cleared up, and [story] the recording that came from asking more about it. [from] is the recording it was marked in, blank for the one the talk began with,
 * and [did] what has been done with [story] since.
 */
data class Moment(val n: Int, val at: Float = NOWHERE, val note: String = "", val done: Boolean = false, val story: String = "", val from: String = "", val did: Set<AskStep> = emptySet()) {
    val placed get() = at >= 0
    /** What marks made in its recording have as [from]. Several can be kept outside the app, so those go by their line. */
    val place get() = if (story == LifeTalk.ELSEWHERE) "$story:$n" else story
    /** What to do with it next, or null when all of it is done. One whose recording isn't here is asked about again. */
    fun next(has: (String) -> Boolean): AskStep? = when { did.containsAll(AskStep.AFTER) -> null; !recorded(has) -> AskStep.RECORDED; else -> AskStep.AFTER.first { it !in did } }
    fun recorded(has: (String) -> Boolean) = story == LifeTalk.ELSEWHERE || story.isNotEmpty() && has(story)
    fun state(f: AskStep, has: (String) -> Boolean) = if (f == AskStep.RECORDED) next(has) == null || recorded(has) else f in did && (next(has) == null || recorded(has))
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
    val leftUnclear get() = unclear("").count { !it.done }
    /** What was marked in the recording [from], or in the first one if that is blank. */
    fun unclear(from: String) = unclear.filter { it.from == from }
    fun more(from: String) = more.filter { it.from == from }
    /** How a place marked in [recording] says where it is from: the first one is blank, so that it can be recorded again. */
    fun from(recording: String) = if (recording == story) "" else recording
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

    private fun List<Moment>.with(at: Float, note: String, from: String) = if (at >= 0 && any { it.from == from && it.placed && it.at in at - NEAR..at + NEAR }) this
        else (this + Moment((maxOfOrNull { it.n } ?: 0) + 1, at, note, from = from)).sortedBy { if (it.placed) it.at else Float.MAX_VALUE }
    /** Marks a place in the first recording, or in [from]. A second tap in the same breath marks nothing new. */
    fun markUnclear(at: Float = Moment.NOWHERE, note: String = "", from: String = "") = copy(unclear = unclear.with(at, note, from))
    fun markMore(at: Float = Moment.NOWHERE, note: String = "", from: String = "") = copy(more = more.with(at, note, from))
    fun changeUnclear(m: Moment) = copy(unclear = unclear.map { if (it.n == m.n) m else it })
    fun changeMore(m: Moment) = copy(more = more.map { if (it.n == m.n) m else it })
    fun dropUnclear(n: Int) = copy(unclear = unclear.filter { it.n != n })
    /** Takes a line off, with what was marked as unclear in its recording. The lines that recording opened stay. */
    fun dropMore(n: Int) = copy(unclear = more.find { it.n == n && it.place.isNotEmpty() }?.let { m -> unclear.filter { it.from != m.place } } ?: unclear, more = more.filter { it.n != n }, pick = if (pick == n) 0 else pick)
    /** Keeps [recording] as what they told about line [n]. Places marked in an earlier answer mean nothing in a new one, but what was already recorded about them stays. */
    fun answered(n: Int, recording: String): LifeTalk { 
        val line = more.find { it.n == n } ?: return this
        if (line.story == recording) return this
        val new = line.copy(story = recording, did = emptySet())
        fun moved(l: List<Moment>) = l.map { if (it.from == line.place) it.copy(from = new.place) else it }
        return (if (line.story.isEmpty()) this else unplaced(line.place).let { it.copy(unclear = moved(it.unclear), more = moved(it.more)) }).changeMore(new)
    }
    private fun unplaced(from: String) = copy(unclear = unclear.filter { it.from != from || !it.placed },
        more = more.filter { it.from != from || !it.placed || it.story.isNotEmpty() }.map { if (it.from == from) it.copy(at = Moment.NOWHERE) else it })
    /** Keeps [recording] as the answer for the step it was made in. A new answer to the opening question makes the places marked in the old one mean nothing. */
    fun recorded(recording: String): LifeTalk = when {
        step == LifeStep.MORE -> answered(pick, recording)
        recording == story -> this
        else -> unplaced("").copy(step = LifeStep.RECORD, story = recording)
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

/** One line of the list to ask more about: something [talk] brought up, and how far the learner has got with it. */
data class AskLine(val talk: LifeTalk, val moment: Moment, val next: AskStep?) {
    val key get() = "${talk.id}:${moment.n}"
    /** The recording it was mentioned in. */
    val from get() = moment.from.ifEmpty { talk.story }
    /** The line that recording was the answer to, if it isn't the one the story began with. */
    val parent get() = if (moment.from.isEmpty()) null else talk.more.find { it.place == moment.from }
}

/** The list that grows out of the recordings, across every story. It is what to do in the weeks ahead. */
object AskMore {
    const val PAGE = "askmore"
    const val ONE = "askline"

    /** What to go on with first: recordings that are waiting to be worked through, then what hasn't been asked about, each in the order it came up, and at the end what is finished. */
    fun all(lives: Collection<LifeTalk>, has: (String) -> Boolean): List<AskLine> =
        lives.sortedBy { it.id }.flatMap { t -> t.more.sortedBy { it.n }.map { AskLine(t, it, it.next(has)) } }.sortedBy { when (it.next) { null -> 2; AskStep.RECORDED -> 1; else -> 0 } }
    fun find(key: String, lives: Map<Int, LifeTalk>, has: (String) -> Boolean): AskLine? {
        val t = lives[key.substringBefore(':').toIntOrNull()] ?: return null
        return t.more.find { it.n == key.substringAfter(':', "").toIntOrNull() }?.let { AskLine(t, it, it.next(has)) }
    }
    /** The line that [recording] came from, if it came from one. */
    fun origin(recording: String, lives: Collection<LifeTalk>, has: (String) -> Boolean): AskLine? =
        lives.firstNotNullOfOrNull { t -> t.more.find { it.story == recording }?.let { AskLine(t, it, it.next(has)) } }
}
