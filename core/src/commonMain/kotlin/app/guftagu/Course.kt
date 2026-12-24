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
data class DayPlan(val unit: CourseUnit?, val clip: Clip, val work: String, val story: String, val why: Pick = Pick(clip, Why.LEVEL))

/** Why a recording was chosen for today: its place, an interest, the unit, or only its level; [AGAIN] was too hard before, [REST] suits but has been heard, and [NEAREST] is the best of what's left. */
enum class Why { PLACE, INTEREST, UNIT, LEVEL, STRETCH, AGAIN, REST, NEAREST }
data class Pick(val clip: Clip, val why: Why, /** The interest it was chosen for. */ val interest: String = "")

object Course {
    const val REST = 10
    /** What a learner can say they like to talk about, with the tags of the recordings about it. One with nothing to offer yet isn't shown. */
    val INTERESTS = linkedMapOf("Food" to setOf("food"), "Home and shopping" to setOf("home", "shopping"), "Family" to setOf("family"), "Love and marriage" to setOf("love"), "Work and study" to setOf("work", "study"),
        "Health" to setOf("health"), "Music, film and art" to setOf("music", "film", "art"), "Travel and places" to setOf("travel", "city"),
        "History and language" to setOf("history", "language"), "Nature and farming" to setOf("nature", "farming", "animals"), "Sport and games" to setOf("sport"), "Technology" to setOf("technology"), "Faith and festivals" to setOf("faith"))
    /** With fewer recordings than this, an interest runs dry within weeks, and the learner is told so. */
    const val THIN = 40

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
        // Beginners stay with the app's own short ones.
        val tales = if (store.settings.level == 1) emptyList() else content.tales.map { "story:${it.id}" }
        fun of(kind: String) = unit?.steps.orEmpty().filter { it.startsWith("$kind:") }
        // Two minutes of talk alone is no place for a beginner, nor for anyone's first day; those getting by have it now and then.
        val level = store.settings.level; val start = done.values.none { it < today }
        val turn = if (level == 1) listOf(talks to of("talk")) else if (today % 2 == 1L || start || level == 2 && today % 4 != 0L) listOf(talks to of("talk"), topics to of("topic")) else listOf(topics to of("topic"), talks to of("talk"))
        val work = (talks + topics).firstOrNull { done[it] == today } ?: turn.firstNotNullOfOrNull { pick(it.first, it.second) } ?: again(turn[0].first)
        val got = recording(content, library, store, unit)
        return DayPlan(unit, got.clip, work, pick(stories + tales, of("story") + tales) ?: again(stories + tales), got)
    }

    /** Today's recording for [store]'s learner, and why it was chosen. Without a [unit] the app's own come in order of length. */
    fun recording(content: Content, library: List<Clip>, store: Store, unit: CourseUnit?): Pick {
        val aim = Ladder.aim(content, library, store)
        val got = pick(content, library, unit, store.past(), store.day(), store.heard, aim, store.settings.interests)
        // On a day that reaches further, say so rather than call it their level.
        val hard = !Ladder.aim(content, library, store, reach = false).suits(got.clip)
        return if (hard && aim.suits(got.clip) && got.why in listOf(Why.UNIT, Why.LEVEL)) got.copy(why = Why.STRETCH) else got
    }

    /** Up to three to go on with, new to the learner: [first], today's, and then the best of [all]. */
    fun ahead(first: Clip, all: List<Clip>, aim: Aim, store: Store): List<Clip> =
        (listOf(first) + set(all, aim, store.past(), store.day(), 3)).filter { "clip:${it.id}" !in store.finished }.distinctBy { it.id }.take(3)

    /** The theme for recordings that no unit covers. */
    const val OTHER = "other"
    /** The theme [clip] is listed under. */
    fun theme(content: Content, clip: Clip) = content.course.find { clip.id in it.clips || clip.title in it.topics }?.id ?: OTHER
    /** A theme's recordings, or all of them if [theme] is blank: the app's own, [built], and the downloaded ones together. */
    fun about(content: Content, built: List<Clip>, library: List<Clip>, theme: String): List<Clip> {
        val unit = content.course.find { it.id == theme }
        return when {
            theme.isEmpty() -> built + library
            unit != null -> built.filter { it.id in unit.clips } + unit.recordings(library)
            else -> { val known = content.course.flatMap { it.topics }.toSet(); library.filter { it.title !in known } }
        }.sortedBy { it.seconds }
    }

    /**
     * The app's own recordings for this unit and then those before it, once they suit the learner; then library ones on the unit's topics, then any.
     * Every other day takes one of the learner's interests instead, and two days in four one from the place they chose, so never only from there. Lengths climb throughout.
     * On every third day, one that was too hard comes back once it has rested for [REST] days. Recordings waiting for a person's check are never picked.
     */
    fun pick(content: Content, library: List<Clip>, unit: CourseUnit?, finished: Map<String, Long>, today: Long, heard: Map<String, Heard> = emptyMap(),
             aim: Aim = Aim(Ladder.goal(library, finished, heard)), interests: Set<String> = emptySet()): Pick {
        fun fresh(c: Clip) = "clip:${c.id}" !in finished
        (content.clips + library).firstOrNull { finished["clip:${it.id}"] == today }?.let { return Pick(it, Why.LEVEL) }
        val open = library.filter { !it.held && it.seconds >= Content.SHORT }
        if (today % 3 == 0L) (content.clips + open).filter { c -> heard[c.id]?.let { it.felt == Felt.HARD && it.fault == null && it.sounded != Sounded.READ } == true && aim.suits(c) && finished["clip:${c.id}"]?.let { today - it >= REST } == true }
            .minByOrNull { finished.getValue("clip:${it.id}") }?.let { return Pick(it, Why.AGAIN) }
        val liked = interests.flatMap { INTERESTS[it].orEmpty() }.toSet()
        fun likes(c: Clip) = c.about.any { it in liked }
        val near = today % 4 < 2
        // The other two days go elsewhere, while there is anywhere else.
        val good = open.filter { fresh(it) && aim.suits(it) }.let { l -> if (near) l else l.filterNot(aim::near).ifEmpty { l } }
        // Not before their first recording, which is one of the app's own.
        if (near && finished.keys.any { it.startsWith("clip:") }) good.filter(aim::near).let { l -> next(l.filter { if (today % 2 == 1L) likes(it) else it.title in unit?.topics.orEmpty() }.ifEmpty { l }, aim).firstOrNull()?.let { return Pick(it, Why.PLACE) } }
        val met = content.course.filter { unit == null || it.index <= unit.index }.flatMap { it.clips }
        content.clips.filter { it.id in met && fresh(it) && aim.suits(it) }.minByOrNull { it.seconds + if (it.id in unit?.clips.orEmpty()) 0 else 1000 }?.let { return Pick(it, if (it.id in unit?.clips.orEmpty()) Why.UNIT else Why.LEVEL) }
        if (today % 2 == 1L) next(good.filter(::likes), aim).firstOrNull()?.let { c -> return Pick(c, Why.INTEREST, interests.first { i -> INTERESTS[i].orEmpty().any { it in c.about } }) }
        if (unit != null) next(good.filter { it.title in unit.topics }, aim).firstOrNull()?.let { return Pick(it, Why.UNIT) }
        next(good, aim).firstOrNull()?.let { return Pick(it, Why.LEVEL) }
        // Better one that suits them again, after a rest, than a new one that doesn't.
        (content.clips + open).filter { aim.suits(it) && finished["clip:${it.id}"]?.let { d -> today - d >= REST } == true }.minWithOrNull(compareBy({ heard[it.id]?.sounded == Sounded.READ }, { finished.getValue("clip:${it.id}") }))?.let { return Pick(it, Why.REST) }
        next(open.filter(::fresh), aim).firstOrNull()?.let { return Pick(it, Why.NEAREST) }
        return Ladder.next(content.clips, open, finished, today, heard, aim).let { Pick(it, if (fresh(it)) Why.NEAREST else Why.REST) }
    }
    fun clip(content: Content, library: List<Clip>, unit: CourseUnit?, finished: Map<String, Long>, today: Long, heard: Map<String, Heard> = emptyMap(),
             aim: Aim = Aim(Ladder.goal(library, finished, heard)), interests: Set<String> = emptySet()) = pick(content, library, unit, finished, today, heard, aim, interests).clip

    /**
     * A few of [from] to begin a theme with, the easiest first: new ones that suit the learner best, no two with one title, and no more than two answers to one question while there are others.
     * Up to half come from the place they chose. Those heard [today] stay, so that a sitting can be seen through.
     */
    fun set(from: List<Clip>, aim: Aim, finished: Map<String, Long>, today: Long, size: Int = 10): List<Clip> {
        val now = from.filter { finished["clip:${it.id}"] == today }.take(size)
        val open = from.filter { !it.held && it.seconds >= Content.SHORT && "clip:${it.id}" !in finished }.sortedBy { aim.miss(it) }
        val out = now.toMutableList()
        fun add(l: List<Clip>, most: Int, same: Int = 2) { for (c in l) { if (out.size >= most) return
            if (c !in out && out.none { it.name != null && it.name.en == c.name?.en } && (c.ask == null || out.count { it.ask == c.ask } < same)) out += c } }
        add(open.filter { aim.near(it) && aim.suits(it) }, maxOf(size / 2, now.size)); add(open, size); add(open, size, size)
        return out.sortedBy { it.need(aim.common).toFloat() / aim.words + it.seconds / aim.seconds }
    }

    /** [from] ordered by how well each suits the learner now. */
    fun next(from: List<Clip>, aim: Aim): List<Clip> = from.sortedBy(aim::miss)
}
