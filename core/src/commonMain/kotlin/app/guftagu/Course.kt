package app.guftagu

import kotlin.math.abs

/** One theme of the course, with everything written for it. [topics] are the kinds of library recordings that belong to it, so new packs join by themselves. */
data class CourseUnit(val index: Int, val id: String, val title: String, val goal: String, val phrases: List<String>, val clips: List<String>,
                      val talks: List<String>, val stories: List<String>, val speaking: List<Int>, val topics: List<String>, val shows: List<String> = emptyList()) {
    /** What has to be done once, as keys of the learner's record. Library recordings and shows are extra. */
    val steps get() = clips.map { "clip:$it" } + talks.map { "talk:$it" } + stories.map { "story:$it" } + speaking.map { "topic:$it" }
    fun recordings(library: List<Clip>) = library.filter { it.title in topics }.sortedBy { it.seconds }
    fun met(memory: Map<String, Memory>) = phrases.count { "$it:L" in memory }
    fun size() = phrases.size + steps.size
    fun done(memory: Map<String, Memory>, finished: Map<String, Long>) = met(memory) + steps.count { it in finished }
}

/** What Today offers. [work] is a conversation or a speaking topic. */
data class DayPlan(val unit: CourseUnit?, val clip: Clip, val work: String, val story: String)

object Course {
    const val REST = 10
    /** The unit being worked on: the learner's choice while it's unfinished, or else the first unfinished one. Null once all are done. */
    fun current(units: List<CourseUnit>, chosen: String, memory: Map<String, Memory>, finished: Map<String, Long>): CourseUnit? {
        val open = units.filter { it.done(memory, finished) < it.size() }
        return open.find { it.id == chosen } ?: open.firstOrNull()
    }

    fun plan(content: Content, library: List<Clip>, store: Store): DayPlan {
        val done = store.past(); val today = store.day()
        val unit = current(content.course, store.settings.unit, store.memory, done)
        /** Today's own if already done; or else what the unit still needs. */
        fun pick(all: List<String>, inUnit: List<String>) = all.firstOrNull { done[it] == today } ?: inUnit.firstOrNull { it !in done }
        val ahead = content.course.flatMap { it.steps }.filter { it !in done }
        /** With nothing left in the unit: the oldest one again after a few days' rest, or else a look ahead. */
        fun again(all: List<String>): String {
            val oldest = all.filter { it in done }.minByOrNull { done.getValue(it) }
            return oldest?.takeIf { today - done.getValue(it) >= 3 } ?: ahead.firstOrNull { it in all } ?: oldest!!
        }
        val talks = content.dialogues.map { "talk:${it.id}" }; val topics = content.topics.indices.map { "topic:$it" }; val stories = content.stories.map { "story:${it.id}" }
        fun of(kind: String) = unit?.steps.orEmpty().filter { it.startsWith("$kind:") }
        val turn = if (today % 2 == 1L) listOf(talks to of("talk"), topics to of("topic")) else listOf(topics to of("topic"), talks to of("talk"))
        val work = (talks + topics).firstOrNull { done[it] == today } ?: turn.firstNotNullOfOrNull { pick(it.first, it.second) } ?: again(turn[0].first)
        return DayPlan(unit, clip(content, library, unit, done, today, store.heard), work, pick(stories, of("story")) ?: again(stories))
    }

    /**
     * The unit's own recordings from short to long, then library ones on its topics, then the ladder. Lengths climb throughout.
     * On every third day, one that was too hard comes back once it has rested for [REST] days.
     */
    fun clip(content: Content, library: List<Clip>, unit: CourseUnit?, finished: Map<String, Long>, today: Long, heard: Map<String, Heard> = emptyMap()): Clip {
        fun fresh(c: Clip) = "clip:${c.id}" !in finished
        (content.clips + library).firstOrNull { finished["clip:${it.id}"] == today }?.let { return it }
        if (today % 3 == 0L) (content.clips + library).filter { c -> heard[c.id]?.let { it.felt == Felt.HARD && it.fault == null } == true && finished["clip:${c.id}"]?.let { today - it >= REST } == true }
            .minByOrNull { finished.getValue("clip:${it.id}") }?.let { return it }
        if (unit != null) {
            content.clips.filter { it.id in unit.clips && fresh(it) }.minByOrNull { it.seconds }?.let { return it }
            next(unit.recordings(library).filter(::fresh), library, finished, heard).firstOrNull()?.let { return it }
            next(library.filter(::fresh), library, finished, heard).firstOrNull()?.let { return it }
        }
        return Ladder.next(content.clips, library, finished, today, heard)
    }

    /** [from] ordered by how well the length suits the learner now. */
    fun next(from: List<Clip>, library: List<Clip>, finished: Map<String, Long>, heard: Map<String, Heard> = emptyMap()): List<Clip> {
        val goal = Ladder.goal(library, finished, heard)
        return from.sortedBy { abs(it.seconds - goal) }
    }
}
