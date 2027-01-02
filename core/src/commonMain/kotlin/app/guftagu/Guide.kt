package app.guftagu

import kotlin.math.roundToInt

enum class Skill { WORDS, LISTEN, SPEAK, READ }
/** The kinds of practice Today chooses from, by name in the backup. [skill] is what each trains most. */
enum class Act(val skill: Skill) {
    RECALL(Skill.WORDS), READ(Skill.READ), AGAIN(Skill.LISTEN), HEAR(Skill.LISTEN), VOICES(Skill.LISTEN),
    BOOK(Skill.LISTEN), STORY(Skill.READ), CONVERSE(Skill.SPEAK), SPEAK(Skill.SPEAK), RETELL(Skill.SPEAK),
    LIFE(Skill.SPEAK), ASK(Skill.SPEAK),
    WATCH(Skill.LISTEN), TOGETHER(Skill.LISTEN), MAKE(Skill.SPEAK), STRIP(Skill.LISTEN), UNSEEN(Skill.LISTEN), PLOT(Skill.LISTEN), PHONEMES(Skill.LISTEN), POINT(Skill.LISTEN), DO(Skill.LISTEN), PUT(Skill.LISTEN), WAY(Skill.LISTEN), WHEN(Skill.LISTEN), YESNO(Skill.LISTEN), QUESTIONS(Skill.LISTEN), REFRESH(Skill.LISTEN), SNAGS(Skill.LISTEN), SI(Skill.LISTEN), REAL(Skill.WORDS),
    TRACK(Skill.WORDS), TELL(Skill.SPEAK), SHOW(Skill.LISTEN), SHELF(Skill.LISTEN), LISTEN(Skill.LISTEN),
}
/** The three steps of a day, in order: bring back what's fading, take something new in, and use it. */
enum class Stage { REMEMBER, TAKE_IN, USE }
val Act.stage: Stage get() = when (this) {
    Act.RECALL -> Stage.REMEMBER
    Act.HEAR, Act.AGAIN, Act.WATCH, Act.BOOK, Act.POINT, Act.DO, Act.PUT, Act.WAY, Act.WHEN, Act.YESNO, Act.QUESTIONS, Act.REFRESH, Act.STRIP, Act.UNSEEN, Act.PLOT, Act.STORY, Act.SHOW, Act.SHELF, Act.LISTEN -> Stage.TAKE_IN
    else -> Stage.USE
}
/** Kinds that are one format, or one way of using it, and so take turns together. */
private fun turn(a: Act): String = when (a) {
    Act.HEAR, Act.AGAIN -> "voices"
    Act.READ -> "read"
    Act.PHONEMES, Act.SI, Act.SNAGS, Act.TRACK -> "hear"
    else -> if (a.stage == Stage.USE) "say" else a.name
}
/**
 * Why something is on today's list, by name in the backup: [KIND] what this kind is for; [DUE] cards nearly forgotten; [GAP] days without this skill; [THEME] the theme of the day's recording; [UNIT] the learner's unit;
 * [FAST] fast speech stops them; [HARD] it was too hard before; [NEW] a kind not tried yet; [WHILE] one not done for long; [LIKED] one they nearly always finish; [PICK] a recording, chosen as [Pick] says.
 */
enum class Cause { KIND, DUE, GAP, THEME, UNIT, FAST, ASKED, HARD, NEW, WHILE, LIKED, PICK }
/** One thing to do today. [key] opens it. [note] is the number or the words [cause] speaks of. */
data class Item(val kind: Act, val key: String, val cause: Cause = Cause.KIND, val note: String = "")
/** What Today offers on [day]. It stays the same all day, unless the learner's answers, written in [sign], change. */
data class Agenda(val day: Long, val sign: String, val items: List<Item>)
/** How often a kind was offered on days with some practice, how often it was done, and the [last] day it was offered. */
data class Taste(val offered: Int = 0, val done: Int = 0, val last: Long = 0) {
    /** How likely the learner is to do it, from 0 to 1; about two in three before anything is known. */
    val share get() = (done + 2f) / (offered + 3f)
}

/**
 * Puts the day together along the six-phase ALG/GPA ramp and five-stop Hindi–Urdu spectrum.
 * Honors Rule R1 by adding to the day a little at a time, except that someone who starts at level 3 or above
 * has all three steps from the first day, since they can already say something,
 * Rule R3 (understanding before speaking), Rule R4 (listenOnly suppresses production on Today only),
 * and Rule R7 (TELL rotates through varied prompts).
 */
object Guide {
    const val MOST = 6
    /** Days for which something turned down isn't offered again. Cards and reading lessons are back the next day, since each builds on the last. */
    const val COOL = 21
    /** Minutes, until there are days to go by. */
    const val USUAL = 15
    /** Minutes either side of a learner's usual time that are near enough. */
    private const val SLACK = 3
    /** Days unseen after which formats are all equally overdue. */
    private const val MOST_WAIT = 30L

    /** Today's list: the one already made, or else a new one, to be kept with [Store.offer]. What was done stays when the rest is chosen anew. */
    fun today(content: Content, library: List<Clip>, store: Store): Agenda {
        val sign = sign(library, store); val old = store.offer?.takeIf { it.day == store.day() }
        if (old != null && old.sign == sign && old.items.all { known(content, library, it) }) return old
        return compose(content, library, store, sign, old?.items.orEmpty().filter { done(content, store, it) && known(content, library, it) })
    }

    /** Today's list with something else in place of [item], which isn't offered again for a while. Shorter if nothing else suits. */
    fun swap(content: Content, library: List<Clip>, store: Store, item: Item): Agenda {
        val now = today(content, library, store); store.pass(item.key); val at = now.items.indexOf(item); val rest = now.items - item
        fun find(only: Act?, not: Act?) = compose(content, library, store, now.sign, rest, only, not, item.kind.stage).items.firstOrNull { x -> rest.none { it.key == x.key } }
        val new = if (item.kind == Act.HEAR) find(Act.HEAR, null) else find(null, item.kind) ?: find(item.kind, null)
        // "The same theme as what you took in" is no longer true once that has gone.
        val kept = if (item.kind.stage == Stage.TAKE_IN) rest.map { if (it.cause == Cause.THEME) it.copy(cause = Cause.KIND) else it } else rest
        return now.copy(items = if (new == null || at < 0) kept else kept.take(at) + new + kept.drop(at))
    }

    /** Today's list with one more thing at the end, once the rest is done. The same list if nothing else suits. */
    fun more(content: Content, library: List<Clip>, store: Store): Agenda {
        val now = today(content, library, store)
        val step = if (now.items.lastOrNull()?.kind?.stage == Stage.TAKE_IN) Stage.USE else Stage.TAKE_IN
        fun add(stage: Stage?) = compose(content, library, store, now.sign, now.items, stage = stage, extra = true).items.firstOrNull { it !in now.items }
        val new = add(step) ?: add(null) ?: return now
        return now.copy(items = now.items + new)
    }

    fun done(content: Content, store: Store, i: Item): Boolean {
        val today = store.day()
        return when (i.kind) {
            Act.RECALL -> queue(content, store).isEmpty()
            Act.RETELL -> store.told.values.any { it.day == today && it.first == i.key.substringAfter(':').toInt() }
            Act.LIFE -> store.told.values.any { it.day == today && it.round == i.key.substringAfter(':') }
            Act.TELL -> store.told.values.any { it.day == today && it.round == i.key.substringAfter(':') }
            Act.TOGETHER -> store.finished[TOGETHER] == today || store.finished.any { (k, d) -> d == today && k.startsWith("$TOGETHER:") }
            Act.ASK -> store.asked(today)
            // Any new recording will do, if they went and found their own.
            Act.HEAR -> store.finished[i.key] == today || store.finished.any { (k, d) -> d == today && k.startsWith("clip:") && store.offer?.items.orEmpty().none { it.key == k } }
            else -> store.finished[i.key] == today
        }
    }

    /** The minutes [i] is likely to take. */
    fun minutes(content: Content, library: List<Clip>, store: Store, i: Item): Int = when (i.kind) {
        Act.RECALL -> queue(content, store).let { q -> (q.count { !it.isNew } / 7f + q.count { it.isNew } / 3f).roundToInt().coerceIn(1, 8) }
        Act.READ -> 4; Act.CONVERSE -> 3; Act.SPEAK -> 7; Act.RETELL, Act.LIFE, Act.TELL -> 4; Act.VOICES -> 8; Act.ASK -> 10
        Act.WATCH -> content.watch.find { "watch:${it.video}" == i.key }?.minutes ?: 5; Act.TOGETHER -> 10; Act.MAKE -> 5; Act.STRIP -> 5; Act.UNSEEN -> 7; Act.PLOT -> 1; Act.PHONEMES -> 6; Act.SI -> 5; Act.YESNO -> 4; Act.QUESTIONS -> 6; Act.REFRESH -> 8; Act.SNAGS -> 4; Act.POINT, Act.DO, Act.PUT, Act.WHEN -> 6; Act.WAY -> 7; Act.REAL -> 5; Act.TRACK -> 4; Act.SHOW -> 6; Act.SHELF -> 5; Act.LISTEN -> Flow.GOAL
        Act.BOOK -> content.books.find { "book:${it.id}" == i.key }?.let { 2 + (it.clip.seconds * 2.5f / 60).roundToInt() } ?: 4
        Act.STORY -> content.allStories.find { "story:${it.id}" == i.key }?.let { (it.lines.size / 4f).roundToInt().coerceIn(3, 8) } ?: 4
        Act.HEAR -> clip(content, library, i)?.let { 2 + (it.seconds * 4 / 60).roundToInt() } ?: 3
        Act.AGAIN -> clip(content, library, i)?.let { 1 + (it.seconds * 3 / 60).roundToInt() } ?: 2
    }

    /** How long this learner usually practises, in minutes. */
    fun usual(store: Store): Int {
        val today = store.day()
        val l = store.days.filter { (d, l) -> d in today - 28 until today && l.active && l.seconds - l.listened > 60 }.values.map { (it.seconds - it.listened) / 60 }.sorted()
        return if (l.size < 3) USUAL else l[l.size / 2].coerceIn(10, 40)
    }

    /** How many reviews a day holds for someone with this much time. */
    fun reviews(store: Store) = (usual(store) * 2).coerceIn(15, Queue.MAX_REVIEWS)

    fun queue(content: Content, store: Store) = store.settings.let {
        Queue.build(
            content, store.memory, store.playedDialogues(), store.log().fresh, it.newPerDay, store.day(),
            unit = it.unit, level = it.level, kept = store.kept, scenes = store.scenes,
            phase = it.effectivePhase, speakPhase = it.effectiveSpeakPhase, listenOnly = it.listenOnly, spectrum = it.effectiveSpectrum, reviews = reviews(store), reviewed = store.log().let { l -> l.reviews - l.fresh },
        )
    }

    private fun sign(library: List<Clip>, store: Store) = store.settings.run {
        listOf(
            level, lean, interests.sorted().joinToString(","), noReading, readEarly, readsHi, readsUr, place,
            library.isNotEmpty(), place.isNotEmpty() && library.any { Places.of(it.sub) == place },
            phase, speakPhase, listenOnly, effectiveSpectrum, effectiveLearnHi, effectiveLearnUr, alone,
        ).joinToString("|")
    }

    private fun clip(content: Content, library: List<Clip>, i: Item) = i.key.substringAfter(':').let { id -> content.clips.find { it.id == id } ?: library.find { it.id == id } }

    private fun known(content: Content, library: List<Clip>, i: Item): Boolean = when (i.kind) {
        Act.HEAR, Act.AGAIN -> clip(content, library, i) != null
        Act.BOOK -> content.books.any { "book:${it.id}" == i.key }
        Act.WATCH -> content.watch.any { "watch:${it.video}" == i.key }
        Act.SHOW -> content.shows.any { "show:${it.id}" == i.key }
        Act.TELL -> Telling.PROMPTS.any { "tell-prompt:${it.id}" == i.key }
        Act.MAKE -> content.makes.any { m -> listOf("do", "say", "teach").any { p -> m.finishKey(p) == i.key } }
        Act.STRIP -> content.strips.any { "strip:${it.id}" == i.key }
        Act.PHONEMES -> content.phonemes.any { "phonemes:${it.id}" == i.key }
        Act.POINT -> content.pointing.any { it.key == i.key }
        Act.DO -> content.routines.any { it.key == i.key }
        Act.WHEN -> When.SETS.any { it.key == i.key }
        Act.UNSEEN -> Unseen.stories.any { it.first == i.key || it.key == i.key }
        Act.PLOT -> Plots.find(i.key.split(':')[1]) != null
        Act.PUT -> content.boards.any { it.key == i.key }
        Act.WAY -> content.maps.any { it.key == i.key }
        Act.SI -> content.structuredInput.any { "si:${it.id}" == i.key }
        Act.REAL -> i.key == "sayings" || content.real.forms.any { "form:${it.id}" == i.key } || content.real.talk.any { "keep:${it.id}" == i.key } || content.real.acts.any { "act:${it.id}" == i.key }
        Act.VOICES -> content.prompts.find { "round:${it.id}" == i.key }?.let { p -> library.count { c -> c.ask != null && Rounds.key(c.ask.ur) in p.asked } >= Rounds.FEWEST } == true
        else -> true
    }

    private fun makeSteps(content: Content, listenOnly: Boolean): List<String> =
        if (listenOnly) content.makes.map { it.finishKey("do") }
        else content.makes.flatMap { m -> listOf("do", "say", "teach").map { m.finishKey(it) } }

    private class Choice(val item: Item, val score: Float, val minutes: Int)

    /** A little chance, the same all day: from 0 to 1. */
    private fun luck(key: String, day: Long) = (((key.hashCode() * 31L + day) * 2654435761L ushr 13) and 1023) / 1023f

    private fun compose(content: Content, library: List<Clip>, store: Store, sign: String, have: List<Item>, only: Act? = null, not: Act? = null, stage: Stage? = null, extra: Boolean = false): Agenda {
        val today = store.day(); val set = store.settings; val past = store.past(); val aim = Ladder.aim(content, library, store); val unit = if (set.unit.isNotEmpty()) Course.now(content, library, store) else null
        val listenPhase = set.effectivePhase
        val speakPhase = set.effectiveSpeakPhase
        val spec = set.effectiveSpectrum
        val listenOnly = set.listenOnly
        val activeDays = store.days.count { it.key < today && it.value.active }
        val first = activeDays == 0
        val stretchDay = today % 8 == 7L
        val twins = Cuts.heard(content.clips + library, past)
        fun unheard(c: Clip) = "clip:${c.id}" !in past && c.id !in twins
        fun cool(key: String) = store.passed[key]?.let { today - it < if (key == "review" || key == Flow.ITEM || Script.entries.any { s -> key.startsWith(s.id + ":") }) 1 else COOL } == true

        /** Heard so lately that offering it again would only be repeating. */
        fun tooSoon(c: Clip) = past["clip:${c.id}"]?.let { today - it in 1 until Flow.REST } == true

        // Choose a real clip only in Phases 2–6; Phase 2 limits to Phase 2 short/easy clips.
        val hear: Item? = have.find { it.kind == Act.HEAR } ?: run {
            if (listenPhase < 2) null
            else if (listenPhase == 2) {
                val easyPool = (content.clips + library).filter { !it.held && it.seconds >= Content.SHORT && Curriculum.clipPhase(it, content.common, content.pace) == 2 && !cool("clip:${it.id}") }
                val fresh = easyPool.filter(::unheard)
                val chosen = fresh.minByOrNull { aim.miss(it) } ?: easyPool.minByOrNull { past["clip:${it.id}"] ?: twins[it.id] ?: 0L }
                chosen?.takeUnless(::tooSoon)?.let { Item(Act.HEAR, "clip:${it.id}", Cause.PICK, Why.LEVEL.name) }
            } else {
                val maxClipPhase = (listenPhase + if (stretchDay) 1 else 0).coerceAtMost(5)
                val libPool = library.filter { Curriculum.clipPhase(it, content.common, content.pace) <= maxClipPhase }.ifEmpty { library }
                val ownPool = content.clips.filter { Curriculum.clipPhase(it, content.common, content.pace) <= maxClipPhase }
                val phase5Fresh = if (listenPhase >= 5 && today % 2 == 0L) {
                    libPool.filter { !it.held && it.seconds >= Content.SHORT && Curriculum.clipPhase(it, content.common, content.pace) >= 5 && unheard(it) && !cool("clip:${it.id}") }
                } else emptyList()
                val filteredContent = if (phase5Fresh.isNotEmpty()) {
                    Pick(phase5Fresh.minBy { aim.miss(it) }, Why.LEVEL)
                } else if (ownPool.isNotEmpty() && ownPool.size != content.clips.size) {
                    val got = Course.pick(content, libPool, unit, past, today, store.heard, aim, set.interests, store.passed)
                    if (Curriculum.clipPhase(got.clip, content.common, content.pace) <= maxClipPhase) got
                    else (ownPool.filter { unheard(it) && !cool("clip:${it.id}") }.minByOrNull { aim.miss(it) }
                        ?: libPool.filter { unheard(it) && !cool("clip:${it.id}") }.minByOrNull { aim.miss(it) }
                        ?: got.clip).let { Pick(it, Why.LEVEL) }
                } else {
                    Course.choose(content, libPool, store, unit)
                }
                if (tooSoon(filteredContent.clip)) null
                else Item(Act.HEAR, "clip:${filteredContent.clip.id}", Cause.PICK, filteredContent.why.name + if (filteredContent.interest.isEmpty()) "" else ":" + filteredContent.interest)
            }
        }
        /** The theme of something taken in, so that what follows can use it. */
        fun themeOf(i: Item) = if (i.kind == Act.HEAR || i.kind == Act.AGAIN) clip(content, library, i)?.let { Course.theme(content, it) }?.takeIf { it != Course.OTHER }?.let { t -> content.course.find { it.id == t } }
            else content.course.find { i.key in it.steps }
        var theme: CourseUnit? = null

        // When each skill and each kind was last practised.
        fun kinds(d: Long, l: DayLog) = l.done.mapNotNull { k ->
            when (k.substringBefore(':')) {
                "clip" -> Act.HEAR; "round" -> Act.VOICES; "story" -> Act.STORY; "book" -> Act.BOOK
                "talk" -> Act.CONVERSE; "topic" -> Act.SPEAK
                "tell-prompt" -> Act.TELL; "life" -> Act.LIFE
                "watch" -> Act.WATCH; "together" -> Act.TOGETHER; "chai", "make" -> Act.MAKE; "strip" -> Act.STRIP; Unseen.KIND, Unseen.FIRST -> Act.UNSEEN; Plots.KIND -> Act.PLOT; "phonemes" -> Act.PHONEMES; "si" -> Act.SI; PointPack.KIND -> Act.POINT; Routine.KIND -> Act.DO; Board.KIND -> Act.PUT; TownMap.KIND -> Act.WAY; When.KIND -> Act.WHEN; YesNo.KEY -> Act.YESNO; Questions.KEY, Questions.GAME -> Act.QUESTIONS; Refresh.KEY -> Act.REFRESH; Snags.KEY -> Act.SNAGS
                "form", "keep", "act", "say", "sayings" -> Act.REAL; "track" -> Act.TRACK
                "show" -> Act.SHOW; "shelf" -> Act.SHELF; "flow", "listened" -> Act.LISTEN
                "deva", "script" -> Act.READ; else -> null
            }
        } + (if (l.reviews > 0) listOf(Act.RECALL) else emptyList()) +
            (if (store.asked(d)) listOf(Act.ASK) else emptyList()) +
            store.told.values.filter { it.day == d }.mapNotNull {
                when {
                    it.first > 0 || Retellings.asked(it.round) != null || GuideStories.holds(it.round) -> Act.RETELL
                    it.round.startsWith("tell-") -> Act.TELL
                    it.round.isNotEmpty() -> Act.LIFE
                    else -> null
                }
            }
        val last = HashMap<Act, Long>(); store.days.forEach { (d, l) -> if (d < today) kinds(d, l).forEach { k -> last[k] = maxOf(last[k] ?: d, d) } }
        val begun = store.days.filterValues { it.active }.keys.minOrNull() ?: today
        fun gap(s: Skill) = (today - (last.filterKeys { it.skill == s }.values.maxOrNull() ?: begun)).toInt()
        fun weigh(item: Item, own: Float, minutes: Int = minutes(content, library, store, item)): Choice {
            val k = item.kind; val gap = gap(k.skill); val since = last[k]?.let { (today - it).toInt() }; val taste = store.tastes[k] ?: Taste()
            val rest = if (taste.last == 0L) 4 else minOf(today - taste.last, 4).toInt()
            val score = (if (own > 2) own else own * (0.4f + 0.7f * taste.share)) + (minOf(gap, 4) / 4f + 1.2f * rest / 4) * (0.3f + 0.8f * taste.share) + 0.6f * taste.share + 0.6f * luck(k.name, today)
            val said = if (item.cause != Cause.KIND) item else if (first) item else if (gap >= 3 && k.skill != Skill.WORDS && !(listenOnly && k.skill == Skill.SPEAK) && last.keys.any { it.skill == k.skill }) item.copy(cause = Cause.GAP, note = "$gap")
            else if (since == null) item.copy(cause = Cause.NEW) else if (since >= 7) item.copy(cause = Cause.WHILE) else if (taste.offered >= 5 && taste.share > 0.8f && luck(k.name + "liked", today) < 0.3f) item.copy(cause = Cause.LIKED) else item
            return Choice(said, score, minutes)
        }
        fun best(kind: Act, keys: List<String>): Choice? = keys.filter { !cool(it) && past[it]?.let { d -> d < today && today - d >= 3 } != false }
            .let { open -> open.filter { it !in past }.ifEmpty { open } }.map { k ->
            val on = theme?.steps?.contains(k) == true; val mine = unit != null && k in unit.steps
            val local = kind in setOf(Act.CONVERSE, Act.STORY, Act.SHOW) && k !in past &&
                Curriculum.varietyMatch(k.substringBefore(':'), k.substringAfter(':'), set.place, content.metadata)
            val fid = k.substringAfter(':')
            val frameBoost = if (kind == Act.REAL && (k.startsWith("form:") || (store.finished["need-frame:$fid"] ?: -1L) > (past[k] ?: -1L))) 1.2f else 0f
            Triple(k, (if (k in past) minOf(today - past.getValue(k), 60) / 60f else 0.6f) + (if (on) 0.5f else 0f) + (if (mine) 0.4f else 0f) + (if (local) 1.0f else 0f) + frameBoost + 0.2f * luck(k, today), if (on && !first) Cause.THEME else if (mine && !first) Cause.UNIT else Cause.KIND)
        }.maxByOrNull { it.second }?.let { (k, s, c) -> weigh(Item(kind, k, c), s) }

        val ready = Plots.ready(store, ::cool)?.let { "story:$it" }?.takeIf { k -> content.allStories.any { "story:${it.id}" == k } }
        val out = have.toMutableList(); var time = have.sumOf { if (it.kind == Act.LISTEN) 0 else minutes(content, library, store, it) }
        fun candidates() = buildList {
            // ---- Recall (Phase 2+, or Phase 1 only if prior cards are already due)
            val cards = queue(content, store); val due = cards.count { !it.isNew }
            if (cards.isNotEmpty() && !listenOnly && (listenPhase >= 2 || due > 0)) {
                val own = if (due > 0) 9f else if (listenPhase == 2) 1.1f else if (first) 8.5f else 1.0f
                add(weigh(if (due > 0) Item(Act.RECALL, "review", Cause.DUE, "$due") else Item(Act.RECALL, "review"), own))
            }

            // ---- Reading (spectrum-selected single script, opt-in)
            Reading.today(content.lessons, store.finished, today, Course.scripts(content, store).takeUnless { store.settings.earFirst }.orEmpty())?.let { s ->
                val l = content.lessons.getValue(s); val again = Reading.due(l, store.memory, today).size
                val baseWeight = if (listenPhase == 1) 1.4f else if (last[Act.READ] == null) 2.2f else 0.8f
                add(weigh(Item(Act.READ, if (again >= 10) "${s.id}:-1" else (l.firstOrNull { it.id !in past } ?: l.minBy { past.getValue(it.id) }).id), baseWeight + minOf(again, 10) / 20f))
            }

            // ---- Phase 1–3 visual CI & story videos, Picture books, Everyday strips, Together helper
            if (listenPhase in 1..3 && content.watch.isNotEmpty() && (listenPhase <= 2 || !first)) {
                // While listening comes first, a video with no words on the screen is chosen before one with them.
                val videos = if (store.settings.earFirst) content.watch.sortedBy { it.showsText } else content.watch
                val matching = videos.filter {
                    Curriculum.watchPhase(it, content.metadata) == listenPhase &&
                        spec in Curriculum.watchRegister(it, content.metadata) &&
                        "watch:${it.video}" !in past &&
                        !cool("watch:${it.video}")
                }
                val fallback = videos.filter {
                    spec in Curriculum.watchRegister(it, content.metadata) &&
                        "watch:${it.video}" !in past &&
                        !cool("watch:${it.video}")
                }
                val pickWatch = matching.firstOrNull() ?: if (listenPhase == 1) fallback.firstOrNull() else null
                if (pickWatch != null) {
                    val weight = when {
                        listenPhase == 1 && spec <= 1 -> 9.0f
                        listenPhase == 1 -> 8.2f
                        listenPhase == 2 -> 2.2f
                        else -> 1.2f
                    }
                    add(weigh(Item(Act.WATCH, "watch:${pickWatch.video}"), weight))
                }
            }

            if (listenPhase in 1..2 && content.books.isNotEmpty()) {
                val phaseBooks = content.books.filter { Curriculum.bookPhase(it.id, content.metadata) == listenPhase }
                val nextNew = (phaseBooks.ifEmpty { content.books }).firstOrNull { "book:${it.id}" !in past && !cool("book:${it.id}") }
                    ?: content.books.firstOrNull { "book:${it.id}" !in past && !cool("book:${it.id}") }
                val chosenKey = nextNew?.let { "book:${it.id}" }
                    ?: content.books.filter { !cool("book:${it.id}") && (past["book:${it.id}"]?.let { d -> d < today && today - d >= 3 } != false) }
                        .minByOrNull { past["book:${it.id}"] ?: 0L }?.let { "book:${it.id}" }
                if (chosenKey != null) {
                    val weight = if (listenPhase == 1 && spec > 1) 9.0f else if (listenPhase == 1) 8.2f else 2.6f
                    add(weigh(Item(Act.BOOK, chosenKey), weight))
                }
            }

            if (listenPhase in 1..2 && activeDays >= 1 && content.phonemes.isNotEmpty()) {
                val eligible = content.phonemes.filter { spec in Curriculum.phonemeRegister(it, content.metadata) }
                val nextPack = eligible.firstOrNull { "phonemes:${it.id}" !in past && !cool("phonemes:${it.id}") }
                    ?: eligible.filter { !cool("phonemes:${it.id}") && (past["phonemes:${it.id}"]?.let { d -> d < today && today - d >= 3 } != false) }
                        .minWithOrNull(compareBy({ -Snags.weight(store, "phonemes:${it.id}") }, { past["phonemes:${it.id}"] ?: 0L }))
                nextPack?.let { add(weigh(Item(Act.PHONEMES, "phonemes:${it.id}"), if (listenPhase == 1) 3.2f else 1.4f)) }
            }

            // The first words of all. A learner at level 2 is offered only the packs they haven't done.
            if (listenPhase in 1..2 && (listenPhase == 1 || content.pointing.any { it.key !in past })) {
                PointPack.next(content.pointing, store, today, ::cool)?.let { add(weigh(Item(Act.POINT, it.key), if (listenPhase == 1) 4.2f else 1.6f)) }
            }

            // Commands to do alone, from the first day too. Again, a learner at level 2 is offered only those they haven't done.
            if (listenPhase in 1..2 && (listenPhase == 1 || content.routines.any { it.key !in past })) {
                Routine.next(content.routines, store, today, ::cool)?.let { add(weigh(Item(Act.DO, it.key), if (listenPhase == 1) 4.0f else 1.5f)) }
            }

            // Where things are, once a few of their names are known. At level 2, again, only the boards they haven't done.
            if (listenPhase in 1..2 && (if (listenPhase == 1) PointPack.done(content.pointing, store).size >= 2 else content.boards.any { it.key !in past })) {
                Board.next(content.boards, store, today, ::cool)?.let { add(weigh(Item(Act.PUT, it.key), if (listenPhase == 1) 3.8f else 1.5f)) }
            }

            // The way through a town, once they can put things where they belong. Again, at level 2, only the maps they haven't done.
            if (listenPhase in 1..2 && (if (listenPhase == 1) content.boards.all { it.key in past } else content.maps.any { it.key !in past })) {
                TownMap.next(content.maps, store, today, ::cool)?.let { add(weigh(Item(Act.WAY, it.key), if (listenPhase == 1) 3.8f else 1.5f)) }
            }

            // Days, the clock and the weather, once the first packs have gone well.
            if (content.numbers.isNotEmpty() && (listenPhase == 2 || listenPhase == 1 && PointPack.done(content.pointing, store).size >= 4)) When.next(store, today, ::cool)?.let { add(weigh(Item(Act.WHEN, it.key), if (listenPhase == 1) 3.5f else 1.7f)) }

            // A story heard before it's seen, and the rest of it on another day.
            if (listenPhase == 2) Unseen.next(store, today, ::cool)?.let { add(weigh(Item(Act.UNSEEN, it), 2.4f)) }

            // True or false, about pictures they've met.
            if (listenPhase == 1 && !cool(YesNo.KEY) && YesNo.due(content, store, today)) add(weigh(Item(Act.YESNO, YesNo.KEY), 3.6f))

            // Who, where, why: heard first, and then asked in a game.
            if (listenPhase in 1..2) Questions.due(content, store, today)?.takeIf { !cool(it) }?.let { add(weigh(Item(Act.QUESTIONS, it), if (listenPhase == 1) 3.7f else 1.8f)) }

            // Everything met so far, once a good part of it hasn't been heard for a week.
            if (listenPhase in 1..2 && !cool(Refresh.KEY) && Refresh.due(content, store, today)) add(weigh(Item(Act.REFRESH, Refresh.KEY), if (listenPhase == 1) 4.4f else 2f))

            // The sounds and forms missed most in these games, at any level, until they settle.
            if (!cool(Snags.KEY) && Snags.due(store) >= Snags.FEWEST) add(weigh(Item(Act.SNAGS, Snags.KEY), if (listenPhase == 1) 4.3f else if (listenPhase == 2) 2.8f else 1.5f))

            if (listenPhase in 1..2 && activeDays >= 2 && content.structuredInput.isNotEmpty()) {
                val regMatched = content.structuredInput.filter { spec in Curriculum.siRegister(it, content.metadata) }
                val phaseMatched = regMatched.filter { Curriculum.siPhase(it, content.metadata) <= listenPhase }
                val pool = phaseMatched.ifEmpty { regMatched }
                val nextSi = pool.firstOrNull { "si:${it.id}" !in past && !cool("si:${it.id}") }
                    ?: pool.filter { !cool("si:${it.id}") && (past["si:${it.id}"]?.let { d -> d < today && today - d >= 3 } != false) }
                        .minWithOrNull(compareBy({ -Snags.weight(store, "si:${it.id}") }, { past["si:${it.id}"] ?: 0L }))
                nextSi?.let { add(weigh(Item(Act.SI, "si:${it.id}"), if (listenPhase == 1) 3.8f else 1.9f)) }
            }

            if (listenPhase in 2..3 && content.strips.isNotEmpty()) {
                val nextStrip = if (listenPhase == 2) {
                    content.strips.firstOrNull { "strip:${it.id}" !in past && !cool("strip:${it.id}") }
                        ?: content.strips.filter { !cool("strip:${it.id}") && (past["strip:${it.id}"]?.let { d -> d < today && today - d >= 3 } != false) }
                            .minByOrNull { past["strip:${it.id}"] ?: 0L }
                } else {
                    content.strips.firstOrNull { "strip:${it.id}" !in past && !cool("strip:${it.id}") }
                }
                nextStrip?.let { add(weigh(Item(Act.STRIP, "strip:${it.id}"), if (listenPhase == 2) 2.0f else 0.7f)) }
            }

            if (!set.alone && listenPhase in 1..4 && !cool(TOGETHER) && (listenPhase == 1 && activeDays >= 2 || listenPhase == 2 && activeDays >= 1 || listenPhase in 3..4 && activeDays >= 2)) {
                add(weigh(Item(Act.TOGETHER, TOGETHER), when (listenPhase) { 1 -> 1.9f; 2 -> 1.5f; else -> 0.8f }))
            }

            // ---- Everyday procedural routines (Phase 2–3; "do" only when listenOnly)
            if (listenPhase in 2..3 && activeDays >= 3) {
                val steps = makeSteps(content, listenOnly)
                val nextMake = steps.firstOrNull { it !in past && !cool(it) }
                if (nextMake != null) add(weigh(Item(Act.MAKE, nextMake), if (listenPhase == 2) 1.5f else 0.7f))
            }

            // ---- Track: words that shrink away (Phase 2+, once ≥3 kept words)
            if (listenPhase >= 2 && store.kept.size >= Track.FEWEST && Track.words(store).isNotEmpty() && !cool("track") && activeDays >= 3) {
                add(weigh(Item(Act.TRACK, "track"), 1.0f))
            }

            // ---- Real voices (Phase 2+ only; never Phase 1)
            if (hear != null && listenPhase >= 2) {
                val weight = if (listenPhase == 2) (if (activeDays >= 2) 1.8f else 0.5f) else 8.0f
                add(weigh(hear, weight))
            }

            // ---- Stories and tales (Phase 2+)
            if (listenPhase >= 2 && (!first || listenPhase >= 3)) {
                val pool = content.allStories.filter { Curriculum.storyPhase(it, content.common, content.metadata) <= listenPhase && spec in Curriculum.storyRegister(it, content.metadata) }
                // Once its plot is known, a story is due. Until then it waits.
                if (ready != null) add(weigh(Item(Act.STORY, ready), 3f)) else best(Act.STORY, pool.filter { !Plots.holds(it.id, store) }.map { "story:${it.id}" })?.let(::add)
            }

            // ---- Dialogues (Phase 3+, speakPhase >= 3, not listenOnly)
            if (!listenOnly && speakPhase >= 3) {
                val pool = content.dialogues.filter { Curriculum.dialoguePhase(it.id, content.metadata) <= speakPhase && spec in Curriculum.dialogueRegister(it.id, content.metadata) }
                best(Act.CONVERSE, pool.map { "talk:${it.id}" })?.let(::add)
            }

            // ---- Again / Voices / Real / Tell / Retell / Speak / Life / Ask / Show / Shelf
            if (!first) {
                if (listenPhase >= 3) {
                    Rounds.today(Rounds.all(content, library, aim), store)?.takeIf { !cool(it.key) && it.key !in store.finished }?.let { r ->
                        add(weigh(Item(Act.VOICES, r.key), 0.9f, minutes = 3 + (r.clips.sumOf { c -> c.seconds.toDouble() } * 1.5 / 60).roundToInt()))
                    }
                }
                if (listenPhase >= 2) {
                    again(content, library, store, aim, ::cool)?.takeIf { it.key != hear?.key }?.let { add(weigh(it, if (it.cause == Cause.ASKED) 8.5f else 0.9f)) }
                }
                if (listenPhase >= 3) {
                    val byId = library.associateBy { it.id }
                    val realKeys = buildList {
                        // Only forms they've tried for and missed; the rest wait in the Library.
                        val reached = Reaches.of(store, content.real.forms.map { it.id }).map { it.form }
                        content.real.forms.filter { it.id in reached && Real.here(it, byId).size >= Real.FORM }.forEach { add("form:${it.id}") }
                        if (spec in Curriculum.realRegister("talk", content.metadata)) content.real.talk.filter { Real.here(it, byId).size >= Real.TALK }.forEach { add("keep:${it.id}") }
                        if (listenPhase >= 4 && spec in Curriculum.realRegister("act", content.metadata)) content.real.acts.filter { Real.here(it, byId).size >= Real.ACT }.forEach { add("act:${it.id}") }
                        if (listenPhase >= 4 && spec in Curriculum.realRegister("say", content.metadata)) add("sayings")
                    }
                    best(Act.REAL, realKeys)?.let(::add)
                }
                val retellItem = if (!listenOnly && speakPhase >= 3) Telling.again(store.told.values, today)?.takeIf { !cool("tell:${it.id}") } else null
                if (retellItem != null) {
                    add(weigh(Item(Act.RETELL, "tell:${retellItem.id}"), if (Telling.isShortLag(retellItem, today)) 5.2f else 4.2f).keep())
                } else if (!listenOnly && speakPhase >= 3 && activeDays >= 3 && maxOf(last[Act.TELL] ?: 0L, last[Act.RETELL] ?: 0L) <= today - 4) {
                    val prompt = Telling.nextPrompt(store.told.values, today)
                    val key = "tell-prompt:${prompt.id}"
                    if (!cool(key)) add(weigh(Item(Act.TELL, key), 0.9f))
                }
                if (!listenOnly && speakPhase >= 4) {
                    val topics = content.topics.indices.filter { Curriculum.topicPhase(it, content.metadata) <= speakPhase }.map { "topic:$it" }
                    best(Act.SPEAK, topics)?.let(::add)
                }
                if (!listenOnly && speakPhase >= 4) {
                    val dueLife = Life.due(store.told.values, today)?.takeIf { !cool("life:${it.id}") }
                    val firstLife = if (dueLife == null && activeDays >= 4 && (last[Act.LIFE] ?: 0L) <= today - 7) Life.STORIES.firstOrNull { Life.last(store.told.values, it) == null && !cool("life:${it.id}") } else null
                    (dueLife ?: firstLife)?.let { add(weigh(Item(Act.LIFE, "life:${it.id}"), if (dueLife != null) 8.5f else 1.9f).keep()) }
                }
                if (!listenOnly && speakPhase >= 4 && begun <= today - 7 && !cool("asking") && maxOf(last[Act.ASK] ?: 0, store.tastes[Act.ASK]?.last ?: 0) <= today - 7) {
                    add(weigh(Item(Act.ASK, "asking"), 1.6f))
                }
                if (listenPhase >= 4 && activeDays >= 3) {
                    val shows = content.shows.filter { Curriculum.showPhase(it.id, content.metadata) <= listenPhase && spec in Curriculum.showRegister(it.id, content.metadata) }.map { "show:${it.id}" }
                    val showBoost = if (listenPhase >= 5) 1.1f else 0.5f
                    best(Act.SHOW, shows)?.let { c -> add(Choice(c.item, c.score + showBoost, c.minutes)) }
                }
                if (listenPhase >= 3 && Shelf.all(content.clips + library, store).size >= Shelf.FEWEST && !cool("shelf")) {
                    add(weigh(Item(Act.SHELF, "shelf"), if (listenPhase >= 5) 1.4f else if (listenPhase == 4) 1.0f else 0.8f))
                }
            }
        }.filter { c -> out.none { it.kind == c.item.kind } && c.item.kind != not && (only == null || c.item.kind == only) && (stage == null || c.item.kind.stage == stage) && !cool(c.item.key) }
            .sortedByDescending { it.score }
        theme = out.firstOrNull { it.kind.stage == Stage.TAKE_IN }?.let(::themeOf)
        var all = candidates().toMutableList()

        // The first days grow by one thing at a time (Rule R1). Someone who already speaks has all three steps at once.
        val dayCap = when {
            activeDays == 0 && listenPhase >= 3 && speakPhase >= 3 && !listenOnly -> 3
            activeDays == 0 -> 2
            activeDays == 1 -> 3
            activeDays == 2 -> 4
            activeDays == 3 -> 5
            else -> MOST
        }
        val room = if (first) 20 else usual(store)
        fun cost(c: Choice) = when (c.item.kind) { Act.ASK -> 0; Act.RECALL -> minOf(c.minutes, room / 4); Act.SHOW, Act.SHELF -> minOf(c.minutes, 3); else -> c.minutes }
        fun take(c: Choice) { out += c.item; time += cost(c); all.remove(c) }

        /** How many days since this format, or this way of using things, was last offered or done. */
        fun since(k: Act) = Act.entries.filter { turn(it) == turn(k) }
            .maxOf { maxOf(last[it] ?: 0L, store.tastes[it]?.last ?: 0L) }
            .let { if (it == 0L) MOST_WAIT else minOf(today - it, MOST_WAIT) }
        /** How overdue a kind is by itself: what the learner usually does comes round sooner than what they leave. */
        fun due(k: Act) = maxOf(last[k] ?: 0L, store.tastes[k]?.last ?: 0L)
            .let { if (it == 0L) MOST_WAIT else minOf(today - it, MOST_WAIT) } * (0.3f + (store.tastes[k] ?: Taste()).share)
        // Least recently seen goes first. Saying, hearing and reading take turns as wholes, and then the kinds within them; in the Library each format is its own turn.
        fun next(of: List<Choice>): Choice? = of.filter { c -> out.none { turn(it.kind) == turn(c.item.kind) } }.ifEmpty { of }
            .maxWithOrNull(compareBy<Choice> { if (it.item.kind.stage == Stage.USE) since(it.item.kind).toFloat() else due(it.item.kind) }.thenBy { if (it.item.kind.stage == Stage.USE) luck(turn(it.item.kind), today) else 0f }.thenBy { due(it.item.kind) }.thenBy { it.score + 2 * luck(turn(it.item.kind) + it.item.kind, today) })
        /** What can't wait: a second listen asked for today, a story due again, or one whose plot is known by now. */
        fun urgent(c: Choice) = c.item.cause == Cause.ASKED || c.item.key == ready || c.item.kind == Act.RETELL || (c.item.kind == Act.LIFE && c.score > 8)
        fun pick(step: Stage): Choice? {
            val of = all.filter { it.item.kind.stage == step }
            of.filter(::urgent).maxByOrNull { it.score }?.let { return it }
            // Every other day, something on the theme of what was just taken in, where there is such a thing. The other days leave room for what has no theme.
            if (step == Stage.USE && today % 2 == 0L) theme?.let { th -> next(of.filter { it.item.key in th.steps })?.takeIf { since(it.item.kind) > 1 }?.let { return it } }
            // In the first levels, pictures come first: a recording or a story isn't forced on a beginner.
            if (step == Stage.TAKE_IN && listenPhase in 1..2 && first) {
                val lead = if (listenPhase == 1 && spec <= 1) listOf(Act.WATCH, Act.BOOK) else listOf(Act.BOOK, Act.WATCH)
                lead.firstNotNullOfOrNull { k -> of.find { it.item.kind == k } }?.let { return it }
            }
            return next(of)
        }

        if (only != null || not != null) {
            all.firstOrNull()?.takeIf { stage != Stage.REMEMBER }?.let(::take)
        } else if (extra) {
            (all.filter(::urgent).maxByOrNull { it.score } ?: next(all.filter { it.item.kind != Act.RECALL }))?.let(::take)
        } else {
            // Real speech first, and enough of it: recordings one after another, or videos where there aren't enough new ones.
            // A beginner's first days grow a video at a time; nobody who can already talk is given one on their very first.
            val videos = if (first && listenPhase >= 3) 0 else if (activeDays < 3) 1 else if (listenPhase == 1) Flow.VIDEOS else if (usual(store) >= 20) 2 else (today % 2).toInt()
            val listening = listening(content, library, store, listenPhase, spec, past, out, videos, ::cool)
            // It can be heard while walking or cooking, so it takes nothing from the time for the rest.
            listening.forEach { out += it }
            val own = out.filter { it.kind == Act.LISTEN || it.kind == Act.WATCH }.toSet()
            // A beginner's videos in the first days are among the day's few things; otherwise listening is beside them.
            val cap = dayCap + if (first || listenPhase <= 2 && activeDays < 3) own.count { it.kind == Act.LISTEN } else own.size
            // Past the first two levels, a video standing in for recordings is also the day's other format. Beginners still get a book beside it.
            val beside = if (listenPhase <= 2) own else own.filter { it.kind == Act.LISTEN }.toSet()
            if (out.any { it.kind == Act.LISTEN }) all.removeAll { it.item.kind == Act.SHELF }
            all.removeAll { c -> own.any { it.kind == c.item.kind } }
            // The three steps, one of each. A step with nothing for it is left out.
            if (out.none { it.kind.stage == Stage.REMEMBER }) all.find { it.item.kind == Act.RECALL }?.let(::take)
            val pictures = first && listenPhase in 1..2 // Understanding comes first: nothing to use on a beginner's first day.
            /** Takes something in, and lets what follows go with its theme. */
            fun takeIn(c: Choice?) {
                if (c == null) return
                take(c); if (theme != null) return
                // Choosing again costs as much as choosing did, so only where there is now a theme to follow.
                theme = themeOf(c.item); if (theme != null) all = candidates().filterNot { x -> own.any { it.kind == x.item.kind } || x.item.kind == Act.SHELF && own.any { it.kind == Act.LISTEN } }.toMutableList()
            }
            // What was asked for comes first, even on a day with little room.
            all.filter { urgent(it) && it.item.kind.stage == Stage.TAKE_IN }.maxByOrNull { it.score }?.let { if (out.size < cap) takeIn(it) }
            // Real people are on the list every day, from the level where they can be heard.
            if (!pictures && out.none { it.kind == Act.HEAR } && out.size - own.size < MOST) takeIn(all.find { it.item.kind == Act.HEAR })
            if (out.none { it.kind.stage == Stage.TAKE_IN && it !in beside } && out.size < cap) takeIn(pick(Stage.TAKE_IN))
            if (!pictures && out.none { it.kind.stage == Stage.USE } && out.size < cap) pick(Stage.USE)?.let(::take)
            // Beside the recording, another format has its turn: a story, a book, a video, a show.
            if (out.any { it.kind == Act.HEAR } && out.none { it.kind.stage == Stage.TAKE_IN && it.kind != Act.HEAR && it !in beside } && out.size < cap) takeIn(pick(Stage.TAKE_IN))
            all.filter(::urgent).forEach { if (out.size < cap) take(it) }
            // Then more of the last two steps, turn about, until it makes about the time this learner gives.
            // With listening on the list, the time that is left goes to using what was heard first.
            var step = if (own.isNotEmpty() && !pictures) Stage.USE else Stage.TAKE_IN
            var missed = 0
            while (out.size < cap && time < room - SLACK && missed < 2) {
                val c = pick(step)?.takeIf { time + cost(it) <= room + SLACK }
                if (c == null) missed++ else { take(c); missed = 0 }
                step = if (step == Stage.TAKE_IN && !pictures) Stage.USE else Stage.TAKE_IN
            }
            // A few lines of a story's plot take a minute and are no practice, so they take nobody's place.
            if (out.none { it.kind == Act.PLOT }) {
                val pool = Plots.stories(content).filter { Curriculum.storyPhase(it, content.common, content.metadata) <= listenPhase && spec in Curriculum.storyRegister(it, content.metadata) }
                Plots.next(pool, store, listenPhase == 3 && activeDays >= 3, ::cool)?.let { out += Item(Act.PLOT, it) }
            }
        }
        val said = if (theme != null) out else out.map { if (it.cause == Cause.THEME) it.copy(cause = Cause.KIND) else it }
        return Agenda(today, sign, if (extra || only != null || not != null) said else order(said))
    }

    private fun Choice.keep() = Choice(item.copy(cause = Cause.KIND, note = ""), score, minutes)

    /** Remember, then take in, then use. */
    private fun order(l: List<Item>): List<Item> = l.sortedBy { it.kind.stage }

    /**
     * What brings the day up to [Flow.GOAL] minutes of real speech, beside what [have] holds. From [Flow.LEVEL] that is [Flow], while there is enough not yet heard.
     * Otherwise it is videos not yet watched, the learner's own level and side of the spectrum first: slow talk about what can be seen is much the same in Hindi and Urdu.
     * With no videos left either, it is [Flow] again with what has been heard.
     */
    private fun listening(content: Content, library: List<Clip>, store: Store, phase: Int, spec: Int, past: Map<String, Long>, have: List<Item>, most: Int, cool: (String) -> Boolean): List<Item> {
        if (have.any { it.kind == Act.LISTEN }) return emptyList()
        val queue = if (cool(Flow.ITEM)) emptyList() else Flow.queue(content.clips + library, content, store, phase)
        fun enough(l: List<Clip>) = l.sumOf { it.seconds.toDouble() } >= Flow.GOAL * 60
        val flow = listOf(Item(Act.LISTEN, Flow.ITEM))
        if (enough(queue.filter { "clip:${it.id}" !in past && Flow.key(it) !in past })) return flow
        val left = Flow.GOAL - have.filter { it.kind == Act.WATCH }.sumOf { minutes(content, library, store, it) }
        // Videos on the learner's side of the spectrum come first, and the only ones while they can carry the phase's gate alone: an Urdu-first learner who has seen them all sees them again, not a Hindi-only one.
        // When there are too few of them for the gate to be reached on videos, the other side fills in after them, so leaving the phase stays possible without downloads.
        val mine = content.watch.filter { spec in Curriculum.watchRegister(it, content.metadata) }
        val need = when (phase) { 1 -> PhaseEngine.FIRST_VIDEOS; 2 -> PhaseEngine.SECOND_VIDEOS; else -> 0 }
        val carries = mine.count { Curriculum.watchPhase(it, content.metadata) == phase } >= need
        val side = if (mine.isNotEmpty() && carries) mine else content.watch
        val all = side.filter { Curriculum.watchPhase(it, content.metadata) <= phase + 1 && !cool("watch:${it.video}") && have.none { h -> h.key == "watch:${it.video}" } }
            .sortedWith(compareBy({ spec !in Curriculum.watchRegister(it, content.metadata) }, { Curriculum.watchPhase(it, content.metadata) > phase }, { store.settings.earFirst && it.showsText }, { phase - Curriculum.watchPhase(it, content.metadata) }))
        fun upTo(videos: List<Watch>): List<Item> {
            val out = mutableListOf<Item>(); var minutes = left
            for (v in videos) { if (minutes <= 0 || out.size >= most) break; out += Item(Act.WATCH, "watch:${v.video}"); minutes -= v.minutes }
            return out
        }
        val new = upTo(all.filter { "watch:${it.video}" !in past })
        if (new.isNotEmpty()) return new
        if (enough(queue)) return flow
        // Nothing new is left: the videos watched longest ago come round again.
        return upTo(all.filter { store.day() - (past["watch:${it.video}"] ?: 0L) >= Flow.REST }.sortedBy { past["watch:${it.video}"] })
    }

    /** A recording worth a second listen: a hard one that has rested a few days, or, for someone whom speed stops, a fast one they managed. */
    private fun again(content: Content, library: List<Clip>, store: Store, aim: Aim, cool: (String) -> Boolean): Item? {
        val today = store.day(); val fast = store.stops().firstOrNull()?.first == Stop.FAST
        return (content.clips + library).asSequence().filter { c -> "clip:${c.id}" in store.finished && !cool("clip:${c.id}") && store.heard[c.id]?.let { it.fault == null && it.sounded != Sounded.READ } == true }.mapNotNull { c ->
            val h = store.heard.getValue(c.id); val rest = today - store.finished.getValue("clip:${c.id}"); val stopped = (h.stops[Stop.FAST] ?: 0) > 0 || (content.pace[c.id]?.rate ?: 0f) >= Pace.FAST
            when { h.again != null && h.again > 0 && rest >= h.again -> Item(Act.AGAIN, "clip:${c.id}", Cause.ASKED) to -1000L + rest; h.again != null || rest !in 3..30 -> null; h.felt == Felt.HARD && aim.load(c) <= aim.words * 1.6f -> Item(Act.AGAIN, "clip:${c.id}", Cause.HARD) to rest; fast && stopped -> Item(Act.AGAIN, "clip:${c.id}", Cause.FAST) to rest; else -> null }
        }.minByOrNull { it.second }?.first
    }
}
