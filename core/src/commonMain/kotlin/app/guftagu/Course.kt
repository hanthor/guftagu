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

/** Why a recording was chosen for today: its place, an interest, the unit, or only its level; [AGAIN] was too hard before, [WORDS] has words they are learning, [REST] suits but has been heard, and [NEAREST] is the best of what's left. */
enum class Why { WORDS, PLACE, INTEREST, UNIT, LEVEL, STRETCH, AGAIN, REST, NEAREST }
data class Pick(val clip: Clip, val why: Why, /** The interest it was chosen for, or the words, as they are written in Urdu. */ val interest: String = "")

object Course {
    const val REST = 10
    /** What a learner can say they like to talk about, with the tags of the recordings about it. One with nothing to offer yet isn't shown. */
    val INTERESTS = linkedMapOf("Food" to setOf("food"), "Home and shopping" to setOf("home", "shopping"), "Family" to setOf("family"), "Love and marriage" to setOf("love"), "Work and study" to setOf("work", "study"),
        "Health" to setOf("health"), "Music, film and art" to setOf("music", "film", "art"), "Travel and places" to setOf("travel", "city"),
        "History and language" to setOf("history", "language"), "Nature and farming" to setOf("nature", "farming", "animals"), "Sport and games" to setOf("sport"), "Technology" to setOf("technology"), "Faith and festivals" to setOf("faith"))
    /** With fewer recordings than this, an interest runs dry within weeks, and the learner is told so. */
    const val THIN = 40

    /** The scripts Today teaches: one unfamiliar script at a time, in spectrum priority order (Rule R1). */
    fun scripts(content: Content, store: Store): List<Script> {
        val s = store.settings
        if (s.noReading || s.learning.isEmpty()) return emptyList()
        val next = s.learning.firstOrNull { sc -> content.lessons[sc].orEmpty().any { it.id !in store.finished } }
        return listOf(next ?: s.learning.first())
    }
    /**
     * The unit being worked on: the learner's choice while it's unfinished, or else the first unfinished one. Null once all are done.
     * Recordings come when they suit the learner, so they don't hold a unit up, unless it has nothing else and one is [ready]; nor does speaking at length for someone at [level] 1.
     */
    fun current(units: List<CourseUnit>, chosen: String, memory: Map<String, Memory>, finished: Map<String, Long>, level: Int = 0, ready: (String) -> Boolean = { true }): CourseUnit? {
        val open = units.filter { u -> u.met(memory) < u.phrases.size || u.steps.any { it !in finished && (if (it.startsWith("clip:")) u.phrases.size + u.steps.size == u.clips.size && ready(it) else !(level == 1 && it.startsWith("topic:"))) } }
        return open.find { it.id == chosen } ?: open.firstOrNull()
    }

    /** The unit [store]'s learner is on now. Phases 1–2 lead with the visual/story ramp rather than a thematic unit unless one was explicitly chosen. */
    fun now(content: Content, library: List<Clip>, store: Store): CourseUnit? {
        val s = store.settings
        if (s.phase in 1..2 && s.unit.isEmpty()) return null
        val aim = Ladder.aim(content, library, store)
        val ready: (String) -> Boolean = { id -> content.clips.any { "clip:${it.id}" == id && aim.suits(it) } }
        if (s.phase in 3..6 && s.unit.isEmpty()) {
            val spec = s.effectiveSpectrum
            val matching = content.course.filter { Curriculum.unitEntryPhase(it.id, content.metadata) <= s.phase && spec in Curriculum.unitRegister(it.id, content.metadata) }
            current(matching, "", store.memory, store.past(), s.level, ready)?.let { return it }
        }
        return current(content.course, s.unit, store.memory, store.past(), s.level, ready)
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

    /** Today's recording for [store]'s learner, and why it was chosen: the one on today's list, if there is a list. */
    fun recording(content: Content, library: List<Clip>, store: Store, unit: CourseUnit?): Pick {
        store.offer?.takeIf { it.day == store.day() }?.items?.find { it.kind == Act.HEAR }?.let { i -> (content.clips + library).find { "clip:${it.id}" == i.key }?.let { c -> Why.entries.find { it.name == i.note.substringBefore(':') }?.let { return Pick(c, it, i.note.substringAfter(':', "")) } } }
        return choose(content, library, store, unit)
    }
    /** The recording that suits today best. Without a [unit] the app's own come in order of length. */
    fun choose(content: Content, library: List<Clip>, store: Store, unit: CourseUnit?): Pick {
        val aim = Ladder.aim(content, library, store)
        val got = pick(content, library, unit, store.past(), store.day(), store.heard, aim, store.settings.interests, store.passed)
        // On a day that reaches further, say so rather than call it their level.
        val hard = !Ladder.aim(content, library, store, reach = false).suits(got.clip)
        return if (hard && aim.suits(got.clip) && got.why in listOf(Why.UNIT, Why.LEVEL)) got.copy(why = Why.STRETCH) else got
    }

    /** Up to three to go on with, new to the learner: [first], today's, and then the best of [all]. */
    fun ahead(first: Clip, all: List<Clip>, aim: Aim, store: Store): List<Clip> {
        val done = store.past(); val twins = Cuts.heard(all, done)
        return (listOf(first) + set(all, aim, done, store.day(), 3)).filter { "clip:${it.id}" !in store.finished && it.id !in twins && (it.id == first.id || !Cuts.same(it, first)) }.distinctBy { it.id }.take(3)
    }

    /** Up to three of [all] new to the learner, for a language with no course. */
    fun unheard(all: List<Clip>, aim: Aim, store: Store): List<Clip> {
        val twins = Cuts.heard(all, store.past())
        val out = mutableListOf<Clip>()
        for (c in next(all.filter { !it.held && it.seconds >= Content.SHORT && "clip:${it.id}" !in store.finished && it.id !in twins }, aim)) if (out.size < 3 && out.none { Cuts.same(it, c) }) out += c
        return out
    }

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
     * The new recording that suits the learner best now. What would suit them by itself, [Aim.miss], is moved by what they have heard lately: up to half of it from the place they chose, half on what they like,
     * and half on the unit's topics, each pulling harder the less there has been of it; towards words they are learning now, so that they meet them again in other mouths; and away from the last themes and speakers, and from the like of what they turned down.
     * The app's own recordings come early, and are the first of all. On every third day, one that was too hard comes back once it has rested for [REST] days. Recordings waiting for a person's check are never picked.
     */
    fun pick(content: Content, library: List<Clip>, unit: CourseUnit?, finished: Map<String, Long>, today: Long, heard: Map<String, Heard> = emptyMap(),
             aim: Aim = Aim(Ladder.goal(library, finished, heard)), interests: Set<String> = emptySet(), passed: Map<String, Long> = emptyMap()): Pick {
        fun cool(c: Clip) = passed["clip:${c.id}"]?.let { today - it < Guide.COOL } == true
        val twins = Cuts.heard(content.clips + library, finished)
        fun fresh(c: Clip) = "clip:${c.id}" !in finished && c.id !in twins && !cool(c)
        (content.clips + library).firstOrNull { finished["clip:${it.id}"] == today }?.let { return Pick(it, Why.LEVEL) }
        val open = library.filter { !it.held && it.seconds >= Content.SHORT }
        if (today % 3 == 0L) (content.clips + open).filter { c -> !cool(c) && heard[c.id]?.let { it.felt == Felt.HARD && it.fault == null && it.sounded != Sounded.READ } == true && aim.suits(c) && finished["clip:${c.id}"]?.let { today - it >= REST } == true }
            .minByOrNull { finished.getValue("clip:${it.id}") }?.let { return Pick(it, Why.AGAIN) }
        val by = (content.clips + library).associateBy { it.id }
        val lately = finished.entries.filter { it.key.startsWith("clip:") && it.value < today }.sortedWith(compareBy({ -it.value }, { it.key })).take(8).mapNotNull { by[it.key.substringAfter(':')] }
        val turned = passed.keys.mapNotNull { by[it.substringAfter(':')] }.flatMap { it.about }.groupingBy { it }.eachCount()
        val liked = interests.flatMap { INTERESTS[it].orEmpty() }.toSet()
        fun likes(c: Clip) = c.about.any { it in liked }
        fun onUnit(c: Clip) = unit != null && (c.id in unit.clips || c.title in unit.topics)
        /** From 1, when none of the latest were such, to 0, when half or more were. */
        fun want(such: (Clip) -> Boolean) = if (lately.isEmpty()) 1f else maxOf(0f, 1 - 2f * lately.count(such) / lately.size)
        val near = want(aim::near); val like = want(::likes); val course = want(::onUnit); val themes = lately.take(3).map { theme(content, it) }
        val met = content.course.filter { unit == null || it.index <= unit.index }.flatMap { it.clips }.toSet()
        val own = content.clips.toSet()
        val mine = content.clips.filter { it.id in met && fresh(it) && aim.suits(it) }
        // Their first recording is one of the app's own.
        val from = if (lately.isEmpty() && mine.isNotEmpty()) mine else mine + open.filter { fresh(it) && aim.suits(it) }
        fun pulls(c: Clip) = listOf(Pick(c, Why.WORDS) to 16f * minOf(3, aim.meets(c).size), Pick(c, Why.PLACE) to (if (aim.near(c)) 60 * near else 0f), Pick(c, Why.UNIT) to (if (onUnit(c)) 45 * course else 0f), Pick(c, Why.INTEREST) to (if (likes(c)) 55 * like else 0f))
        fun cost(c: Clip) = aim.miss(c) - pulls(c).sumOf { it.second.toDouble() }.toFloat() + (if (aim.near(c) && near == 0f) 60 else 0) + 12 * themes.count { it != OTHER && it == theme(content, c) } +
            (if (lately.firstOrNull()?.let { it.sub == c.sub && it.who == c.who } == true) 8 else 0) + 6 * minOf(3, c.about.maxOfOrNull { turned[it] ?: 0 } ?: 0) - (if (c in own) (if (aim.near(c) || near < 1f) 70 else 40) else 0) + ((c.id.hashCode() + today * 7919) and 7)
        from.minByOrNull(::cost)?.let { c ->
            val (p, pull) = pulls(c).maxBy { it.second }
            return if (pull <= 0f) Pick(c, Why.LEVEL) else if (p.why == Why.WORDS) p.copy(interest = aim.meets(c).take(2).joinToString(" ") { aim.common.entries.elementAt(it).key }) else if (p.why == Why.INTEREST) p.copy(interest = interests.first { i -> INTERESTS[i].orEmpty().any { it in c.about } }) else p
        }
        // Better one that suits them again, after a rest, than a new one that doesn't.
        (content.clips + open).filter { !cool(it) && aim.suits(it) && finished["clip:${it.id}"]?.let { d -> today - d >= REST } == true }.minWithOrNull(compareBy({ heard[it.id]?.sounded == Sounded.READ }, { finished.getValue("clip:${it.id}") }))?.let { return Pick(it, Why.REST) }
        next(open.filter(::fresh), aim).firstOrNull()?.let { return Pick(it, Why.NEAREST) }
        return Ladder.next(content.clips, open, finished, today, heard, aim, twins).let { Pick(it, if (fresh(it)) Why.NEAREST else Why.REST) }
    }
    fun clip(content: Content, library: List<Clip>, unit: CourseUnit?, finished: Map<String, Long>, today: Long, heard: Map<String, Heard> = emptyMap(),
             aim: Aim = Aim(Ladder.goal(library, finished, heard)), interests: Set<String> = emptySet()) = pick(content, library, unit, finished, today, heard, aim, interests).clip

    /**
     * A few of [from] to begin a theme with, the easiest first: new ones that suit the learner best, no two with one title, and no more than two answers to one question while there are others.
     * Up to half come from the place they chose. Those heard [today] stay, so that a sitting can be seen through.
     */
    fun set(from: List<Clip>, aim: Aim, finished: Map<String, Long>, today: Long, size: Int = 10): List<Clip> {
        val now = from.filter { finished["clip:${it.id}"] == today }.take(size)
        val twins = Cuts.heard(from, finished)
        val open = from.filter { !it.held && it.seconds >= Content.SHORT && "clip:${it.id}" !in finished && it.id !in twins }.sortedBy { aim.miss(it) }
        val out = now.toMutableList()
        fun add(l: List<Clip>, most: Int, same: Int = 2) { for (c in l) { if (out.size >= most) return
            if (c !in out && out.none { Cuts.same(it, c) } && out.none { it.name != null && it.name.en == c.name?.en } && (c.ask == null || out.count { it.ask == c.ask } < same)) out += c } }
        add(open.filter { aim.near(it) && aim.suits(it) }, maxOf(size / 2, now.size)); add(open, size); add(open, size, size)
        return out.sortedBy { aim.load(it).toFloat() / aim.words + it.seconds / aim.seconds }
    }

    /** [from] ordered by how well each suits the learner now. */
    fun next(from: List<Clip>, aim: Aim): List<Clip> = from.sortedBy(aim::miss)
}
