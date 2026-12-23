package app.guftagu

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
    /** What a learner can say they like to talk about, with the recordings that are about it. */
    val INTERESTS = linkedMapOf("Food" to listOf("Cooking", "Ordering food"), "Home and shopping" to listOf("Daily life", "Things people bought"), "Work and study" to listOf("Work", "Books and learning"),
        "Health" to listOf("Health"), "Music, film and art" to listOf("Music and film", "Art and craft"), "Travel and places" to listOf("Travel", "Booking a cab", "My district"),
        "History and language" to listOf("Culture and history", "The Urdu language"), "Nature and farming" to listOf("Nature and farming"), "Sport and games" to listOf("Sport and games"), "Technology" to listOf("Technology", "General knowledge"))

    /** The scripts Today teaches. Someone new to both starts with the one they lean to. */
    fun scripts(content: Content, store: Store): List<Script> {
        val s = store.settings
        if (s.noReading) return emptyList()
        val first = when (s.lean) { "ur" -> Script.NASTALIQ; "hi" -> Script.DEVANAGARI; else -> null }
        return if (first in s.learning && content.lessons.getValue(first!!).any { it.id !in store.finished }) listOf(first) else s.learning
    }
    /**
     * The unit being worked on: the learner's choice while it's unfinished, or else the first unfinished one. Null once all are done.
     * Recordings come when they suit the learner, so they don't hold a unit up, unless it has nothing else and one is [ready]; nor does speaking at length for someone at [level] 1.
     */
    fun current(units: List<CourseUnit>, chosen: String, memory: Map<String, Memory>, finished: Map<String, Long>, level: Int = 0, ready: (String) -> Boolean = { true }): CourseUnit? {
        val open = units.filter { u -> u.met(memory) < u.phrases.size || u.steps.any { it !in finished && (if (it.startsWith("clip:")) u.phrases.size + u.steps.size == u.clips.size && ready(it) else !(level == 1 && it.startsWith("topic:"))) } }
        return open.find { it.id == chosen } ?: open.firstOrNull()
    }

    /** The unit [store]'s learner is on now. */
    fun now(content: Content, library: List<Clip>, store: Store): CourseUnit? {
        val aim = Ladder.aim(content, library, store)
        return current(content.course, store.settings.unit, store.memory, store.past(), store.settings.level) { id -> content.clips.any { "clip:${it.id}" == id && aim.suits(it) } }
    }

    fun plan(content: Content, library: List<Clip>, store: Store): DayPlan {
        val done = store.past(); val today = store.day()
        val unit = now(content, library, store)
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
        // Two minutes of talk alone is no place for a beginner, nor for anyone's first day; those getting by have it now and then.
        val level = store.settings.level; val start = done.values.none { it < today }
        val turn = if (level == 1) listOf(talks to of("talk")) else if (today % 2 == 1L || start || level == 2 && today % 4 != 0L) listOf(talks to of("talk"), topics to of("topic")) else listOf(topics to of("topic"), talks to of("talk"))
        val work = (talks + topics).firstOrNull { done[it] == today } ?: turn.firstNotNullOfOrNull { pick(it.first, it.second) } ?: again(turn[0].first)
        return DayPlan(unit, clip(content, library, unit, done, today, store.heard, Ladder.aim(content, library, store), store.settings.interests), work, pick(stories, of("story")) ?: again(stories))
    }

    /**
     * The app's own recordings for this unit and then those before it, once they suit the learner; then library ones on the unit's topics, then any.
     * Every other day takes one of the learner's interests instead. Lengths climb throughout.
     * On every third day, one that was too hard comes back once it has rested for [REST] days.
     */
    fun clip(content: Content, library: List<Clip>, unit: CourseUnit?, finished: Map<String, Long>, today: Long, heard: Map<String, Heard> = emptyMap(),
             aim: Aim = Aim(Ladder.goal(library, finished, heard)), interests: Set<String> = emptySet()): Clip {
        fun fresh(c: Clip) = "clip:${c.id}" !in finished
        (content.clips + library).firstOrNull { finished["clip:${it.id}"] == today }?.let { return it }
        if (today % 3 == 0L) (content.clips + library).filter { c -> heard[c.id]?.let { it.felt == Felt.HARD && it.fault == null && it.sounded != Sounded.READ } == true && aim.suits(c) && finished["clip:${c.id}"]?.let { today - it >= REST } == true }
            .minByOrNull { finished.getValue("clip:${it.id}") }?.let { return it }
        val met = content.course.filter { unit == null || it.index <= unit.index }.flatMap { it.clips }
        content.clips.filter { it.id in met && fresh(it) && aim.suits(it) }.minByOrNull { it.seconds + if (it.id in unit?.clips.orEmpty()) 0 else 1000 }?.let { return it }
        val liked = interests.flatMap { INTERESTS[it].orEmpty() }
        if (today % 2 == 1L) next(library.filter { fresh(it) && it.title in liked && aim.suits(it) }, aim).firstOrNull()?.let { return it }
        if (unit != null) next(unit.recordings(library).filter { fresh(it) && aim.suits(it) }, aim).firstOrNull()?.let { return it }
        next(library.filter { fresh(it) && aim.suits(it) }, aim).firstOrNull()?.let { return it }
        // Better one that suits them again, after a rest, than a new one that doesn't.
        (content.clips + library).filter { aim.suits(it) && finished["clip:${it.id}"]?.let { d -> today - d >= REST } == true }.minWithOrNull(compareBy({ heard[it.id]?.sounded == Sounded.READ }, { finished.getValue("clip:${it.id}") }))?.let { return it }
        next(library.filter(::fresh), aim).firstOrNull()?.let { return it }
        return Ladder.next(content.clips, library, finished, today, heard, aim)
    }

    /** [from] ordered by how well each suits the learner now. */
    fun next(from: List<Clip>, aim: Aim): List<Clip> = from.sortedBy(aim::miss)
}
