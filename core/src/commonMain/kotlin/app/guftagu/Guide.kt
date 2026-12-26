package app.guftagu

import kotlin.math.roundToInt

enum class Skill { WORDS, LISTEN, SPEAK, READ }
/** The kinds of practice Today chooses from, by name in the backup. [skill] is what each trains most. */
enum class Act(val skill: Skill) {
    RECALL(Skill.WORDS), READ(Skill.READ), AGAIN(Skill.LISTEN), HEAR(Skill.LISTEN), VOICES(Skill.LISTEN),
    BOOK(Skill.LISTEN), STORY(Skill.READ), CONVERSE(Skill.SPEAK), SPEAK(Skill.SPEAK), RETELL(Skill.SPEAK),
    LIFE(Skill.SPEAK), ASK(Skill.SPEAK),
    WATCH(Skill.LISTEN), TOGETHER(Skill.LISTEN), MAKE(Skill.SPEAK), STRIP(Skill.LISTEN), PHONEMES(Skill.LISTEN), SI(Skill.LISTEN), REAL(Skill.WORDS),
    TRACK(Skill.WORDS), TELL(Skill.SPEAK), SHOW(Skill.LISTEN), SHELF(Skill.LISTEN),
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
 * Honors Rule R1 (Days 1–7 onboarding adds at most one new activity kind per day),
 * Rule R3 (understanding before speaking), Rule R4 (listenOnly suppresses production on Today only),
 * and Rule R7 (TELL rotates through varied prompts).
 */
object Guide {
    const val MOST = 6
    /** Days for which something turned down isn't offered again. Cards and reading lessons are back the next day, since each builds on the last. */
    const val COOL = 21
    /** Minutes, until there are days to go by. */
    const val USUAL = 18
    /** A day with three things already takes more only if they are worth this much. */
    private const val WORTH = 2f

    /** Today's list: the one already made, or else a new one, to be kept with [Store.offer]. What was done stays when the rest is chosen anew. */
    fun today(content: Content, library: List<Clip>, store: Store): Agenda {
        val sign = sign(library, store); val old = store.offer?.takeIf { it.day == store.day() }
        if (old != null && old.sign == sign && old.items.all { known(content, library, it) }) return old
        return compose(content, library, store, sign, old?.items.orEmpty().filter { done(content, store, it) && known(content, library, it) })
    }

    /** Today's list with something else in place of [item], which isn't offered again for a while. Shorter if nothing else suits. */
    fun swap(content: Content, library: List<Clip>, store: Store, item: Item): Agenda {
        val now = today(content, library, store); store.pass(item.key); val at = now.items.indexOf(item); val rest = now.items - item
        fun find(only: Act?, not: Act?) = compose(content, library, store, now.sign, rest, only, not).items.firstOrNull { it !in rest }
        val new = if (item.kind == Act.HEAR) find(Act.HEAR, null) else find(null, item.kind) ?: find(item.kind, null)
        return now.copy(items = if (new == null || at < 0) rest else rest.take(at) + new + rest.drop(at))
    }

    fun done(content: Content, store: Store, i: Item): Boolean {
        val today = store.day()
        return when (i.kind) {
            Act.RECALL -> queue(content, store).isEmpty()
            Act.RETELL -> store.told.values.any { it.day == today && it.first == i.key.substringAfter(':').toInt() }
            Act.LIFE -> store.told.values.any { it.day == today && it.round == i.key.substringAfter(':') }
            Act.TELL -> store.told.values.any { it.day == today && it.round == i.key.substringAfter(':') }
            Act.TOGETHER -> store.finished[TOGETHER] == today || store.finished.any { (k, d) -> d == today && k.startsWith("$TOGETHER:") }
            Act.ASK -> store.talks.values.any { it.day == today }
            // Any new recording will do, if they went and found their own.
            Act.HEAR -> store.finished[i.key] == today || store.finished.any { (k, d) -> d == today && k.startsWith("clip:") && store.offer?.items.orEmpty().none { it.key == k } }
            else -> store.finished[i.key] == today
        }
    }

    /** The minutes [i] is likely to take. */
    fun minutes(content: Content, library: List<Clip>, store: Store, i: Item): Int = when (i.kind) {
        Act.RECALL -> queue(content, store).let { q -> (q.count { !it.isNew } / 7f + q.count { it.isNew } / 3f).roundToInt().coerceIn(1, 8) }
        Act.READ -> 4; Act.CONVERSE -> 3; Act.SPEAK -> 7; Act.RETELL, Act.LIFE, Act.TELL -> 4; Act.VOICES -> 8; Act.ASK -> 10
        Act.WATCH -> 5; Act.TOGETHER -> 10; Act.MAKE -> 5; Act.STRIP -> 5; Act.PHONEMES -> 6; Act.SI -> 5; Act.REAL -> 5; Act.TRACK -> 4; Act.SHOW -> 6; Act.SHELF -> 5
        Act.BOOK -> content.books.find { "book:${it.id}" == i.key }?.let { 2 + (it.clip.seconds * 2.5f / 60).roundToInt() } ?: 4
        Act.STORY -> content.allStories.find { "story:${it.id}" == i.key }?.let { (it.lines.size / 4f).roundToInt().coerceIn(3, 8) } ?: 4
        Act.HEAR -> clip(content, library, i)?.let { 2 + (it.seconds * 4 / 60).roundToInt() } ?: 3
        Act.AGAIN -> clip(content, library, i)?.let { 1 + (it.seconds * 3 / 60).roundToInt() } ?: 2
    }

    /** How long this learner usually practises, in minutes. */
    fun usual(store: Store): Int {
        val today = store.day()
        val l = store.days.filter { (d, l) -> d in today - 28 until today && l.active && l.seconds > 60 }.values.map { it.seconds / 60 }.sorted()
        return if (l.size < 3) USUAL else l[l.size / 2].coerceIn(10, 40)
    }

    fun queue(content: Content, store: Store) = store.settings.let {
        Queue.build(
            content, store.memory, store.playedDialogues(), store.log().fresh, it.newPerDay, store.day(),
            unit = it.unit, level = it.level, kept = store.kept, scenes = store.scenes,
            phase = it.effectivePhase, speakPhase = it.effectiveSpeakPhase, listenOnly = it.listenOnly, spectrum = it.effectiveSpectrum,
        )
    }

    private fun sign(library: List<Clip>, store: Store) = store.settings.run {
        listOf(
            level, lean, interests.sorted().joinToString(","), noReading, readsHi, readsUr, place,
            library.isNotEmpty(), place.isNotEmpty() && library.any { Places.of(it.sub) == place },
            phase, speakPhase, listenOnly, effectiveSpectrum, effectiveLearnHi, effectiveLearnUr,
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
        Act.SI -> content.structuredInput.any { "si:${it.id}" == i.key }
        Act.REAL -> i.key == "sayings" || content.real.forms.any { "form:${it.id}" == i.key } || content.real.talk.any { "keep:${it.id}" == i.key }
        Act.VOICES -> content.prompts.find { "round:${it.id}" == i.key }?.let { p -> library.count { c -> c.ask != null && Rounds.key(c.ask.ur) in p.asked } >= Rounds.FEWEST } == true
        else -> true
    }

    private fun makeSteps(content: Content, listenOnly: Boolean): List<String> =
        if (listenOnly) content.makes.map { it.finishKey("do") }
        else content.makes.flatMap { m -> listOf("do", "say", "teach").map { m.finishKey(it) } }

    private class Choice(val item: Item, val score: Float, val minutes: Int)

    /** A little chance, the same all day: from 0 to 1. */
    private fun luck(key: String, day: Long) = (((key.hashCode() * 31L + day) * 2654435761L ushr 13) and 1023) / 1023f

    private fun compose(content: Content, library: List<Clip>, store: Store, sign: String, have: List<Item>, only: Act? = null, not: Act? = null): Agenda {
        val today = store.day(); val set = store.settings; val past = store.past(); val aim = Ladder.aim(content, library, store); val unit = if (set.unit.isNotEmpty()) Course.now(content, library, store) else null
        val listenPhase = set.effectivePhase
        val speakPhase = set.effectiveSpeakPhase
        val spec = set.effectiveSpectrum
        val listenOnly = set.listenOnly
        val activeDays = store.days.count { it.key < today && it.value.active }
        val first = activeDays == 0
        val stretchDay = today % 8 == 7L
        fun cool(key: String) = store.passed[key]?.let { today - it < if (key == "review" || Script.entries.any { s -> key.startsWith(s.id + ":") }) 1 else COOL } == true

        // Choose a real clip only in Phases 2–6; Phase 2 limits to Phase 2 short/easy clips.
        val hear: Item? = have.find { it.kind == Act.HEAR } ?: run {
            if (listenPhase < 2) null
            else if (listenPhase == 2) {
                val easyPool = (content.clips + library).filter { !it.held && it.seconds >= Content.SHORT && Curriculum.clipPhase(it, content.common, content.pace) == 2 && !cool("clip:${it.id}") }
                val fresh = easyPool.filter { "clip:${it.id}" !in past }
                val chosen = fresh.minByOrNull { aim.miss(it) } ?: easyPool.minByOrNull { past["clip:${it.id}"] ?: 0L }
                chosen?.let { Item(Act.HEAR, "clip:${it.id}", Cause.PICK, Why.LEVEL.name) }
            } else {
                val maxClipPhase = (listenPhase + if (stretchDay) 1 else 0).coerceAtMost(5)
                val libPool = library.filter { Curriculum.clipPhase(it, content.common, content.pace) <= maxClipPhase }.ifEmpty { library }
                val ownPool = content.clips.filter { Curriculum.clipPhase(it, content.common, content.pace) <= maxClipPhase }
                val phase5Fresh = if (listenPhase >= 5 && today % 2 == 0L) {
                    libPool.filter { !it.held && it.seconds >= Content.SHORT && Curriculum.clipPhase(it, content.common, content.pace) >= 5 && "clip:${it.id}" !in past && !cool("clip:${it.id}") }
                } else emptyList()
                val filteredContent = if (phase5Fresh.isNotEmpty()) {
                    Pick(phase5Fresh.minBy { aim.miss(it) }, Why.LEVEL)
                } else if (ownPool.isNotEmpty() && ownPool.size != content.clips.size) {
                    val got = Course.pick(content, libPool, unit, past, today, store.heard, aim, set.interests, store.passed)
                    if (Curriculum.clipPhase(got.clip, content.common, content.pace) <= maxClipPhase) got
                    else (ownPool.filter { "clip:${it.id}" !in past && !cool("clip:${it.id}") }.minByOrNull { aim.miss(it) }
                        ?: libPool.filter { "clip:${it.id}" !in past && !cool("clip:${it.id}") }.minByOrNull { aim.miss(it) }
                        ?: got.clip).let { Pick(it, Why.LEVEL) }
                } else {
                    Course.choose(content, libPool, store, unit)
                }
                Item(Act.HEAR, "clip:${filteredContent.clip.id}", Cause.PICK, filteredContent.why.name + if (filteredContent.interest.isEmpty()) "" else ":" + filteredContent.interest)
            }
        }
        val theme = hear?.let { clip(content, library, it) }?.let { Course.theme(content, it) }?.takeIf { it != Course.OTHER }?.let { t -> content.course.find { it.id == t } }

        // When each skill and each kind was last practised.
        fun kinds(d: Long, l: DayLog) = l.done.mapNotNull { k ->
            when (k.substringBefore(':')) {
                "clip" -> Act.HEAR; "round" -> Act.VOICES; "story" -> Act.STORY; "book" -> Act.BOOK
                "talk" -> Act.CONVERSE; "topic" -> Act.SPEAK
                "tell-prompt" -> Act.TELL; "life" -> Act.LIFE
                "watch" -> Act.WATCH; "together" -> Act.TOGETHER; "chai", "make" -> Act.MAKE; "strip" -> Act.STRIP; "phonemes" -> Act.PHONEMES; "si" -> Act.SI
                "form", "keep", "say", "sayings" -> Act.REAL; "track" -> Act.TRACK
                "show" -> Act.SHOW; "shelf" -> Act.SHELF
                "deva", "script" -> Act.READ; else -> null
            }
        } + (if (l.reviews > 0) listOf(Act.RECALL) else emptyList()) +
            (if (store.talks.values.any { it.day == d }) listOf(Act.ASK) else emptyList()) +
            store.told.values.filter { it.day == d }.mapNotNull {
                when {
                    it.first > 0 -> Act.RETELL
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
            val said = if (item.cause != Cause.KIND) item else if (first) item else if (gap >= 3 && k.skill != Skill.WORDS) item.copy(cause = Cause.GAP, note = "$gap")
            else if (since == null) item.copy(cause = Cause.NEW) else if (since >= 7) item.copy(cause = Cause.WHILE) else if (taste.offered >= 5 && taste.share > 0.8f && luck(k.name + "liked", today) < 0.3f) item.copy(cause = Cause.LIKED) else item
            return Choice(said, score, minutes)
        }
        fun best(kind: Act, keys: List<String>): Choice? = keys.filter { !cool(it) && past[it]?.let { d -> d < today && today - d >= 3 } != false }.map { k ->
            val on = theme != null && k in theme.steps; val mine = unit != null && k in unit.steps
            val local = kind in setOf(Act.CONVERSE, Act.STORY, Act.SHOW) && k !in past &&
                Curriculum.varietyMatch(k.substringBefore(':'), k.substringAfter(':'), set.place, content.metadata)
            val fid = k.substringAfter(':')
            val frameBoost = if (kind == Act.REAL && (store.finished["need-frame:$fid"] ?: -1L) > (past[k] ?: -1L)) 1.2f else 0f
            Triple(k, (if (k in past) minOf(today - past.getValue(k), 60) / 150f else 0.6f) + (if (on) 0.5f else 0f) + (if (mine) 0.4f else 0f) + (if (local) 1.0f else 0f) + frameBoost + 0.2f * luck(k, today), if (on && !first) Cause.THEME else if (mine && !first) Cause.UNIT else Cause.KIND)
        }.maxByOrNull { it.second }?.let { (k, s, c) -> weigh(Item(kind, k, c), s) }

        val out = have.toMutableList(); var time = have.sumOf { minutes(content, library, store, it) }
        val all = buildList {
            // ---- Recall (Phase 2+, or Phase 1 only if prior cards are already due)
            val cards = queue(content, store); val due = cards.count { !it.isNew }
            if (cards.isNotEmpty() && (listenPhase >= 2 || due > 0)) {
                val own = if (due > 0) 9f else if (listenPhase == 2) 1.1f else if (first) 8.5f else 1.0f
                add(weigh(if (due > 0) Item(Act.RECALL, "review", Cause.DUE, "$due") else Item(Act.RECALL, "review"), own))
            }

            // ---- Reading (spectrum-selected single script, opt-in)
            Reading.today(content.lessons, store.finished, today, Course.scripts(content, store))?.let { s ->
                val l = content.lessons.getValue(s); val again = Reading.due(l, store.memory, today).size
                val baseWeight = if (listenPhase == 1) 1.4f else if (last[Act.READ] == null) 2.2f else 0.8f
                add(weigh(Item(Act.READ, if (again >= 10) "${s.id}:-1" else (l.firstOrNull { it.id !in past } ?: l.minBy { past.getValue(it.id) }).id), baseWeight + minOf(again, 10) / 20f))
            }

            // ---- Phase 1–3 visual CI & story videos, Picture books, Everyday strips, Together helper
            if (listenPhase in 1..3 && content.watch.isNotEmpty() && (listenPhase <= 2 || !first)) {
                val matching = content.watch.filter {
                    Curriculum.watchPhase(it, content.metadata) == listenPhase &&
                        spec in Curriculum.watchRegister(it, content.metadata) &&
                        "watch:${it.video}" !in past &&
                        !cool("watch:${it.video}")
                }
                val fallback = content.watch.filter {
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
                        .minByOrNull { past["phonemes:${it.id}"] ?: 0L }
                nextPack?.let { add(weigh(Item(Act.PHONEMES, "phonemes:${it.id}"), if (listenPhase == 1) 3.2f else 1.4f)) }
            }

            if (listenPhase in 1..2 && activeDays >= 2 && content.structuredInput.isNotEmpty()) {
                val regMatched = content.structuredInput.filter { spec in Curriculum.siRegister(it, content.metadata) }
                val phaseMatched = regMatched.filter { Curriculum.siPhase(it, content.metadata) <= listenPhase }
                val pool = phaseMatched.ifEmpty { regMatched }
                val nextSi = pool.firstOrNull { "si:${it.id}" !in past && !cool("si:${it.id}") }
                    ?: pool.filter { !cool("si:${it.id}") && (past["si:${it.id}"]?.let { d -> d < today && today - d >= 3 } != false) }
                        .minByOrNull { past["si:${it.id}"] ?: 0L }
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

            if (listenPhase in 1..4 && !cool(TOGETHER) && (listenPhase == 1 && activeDays >= 2 || listenPhase == 2 && activeDays >= 1 || listenPhase in 3..4 && activeDays >= 2)) {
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
                best(Act.STORY, pool.map { "story:${it.id}" })?.let(::add)
            }

            // ---- Dialogues (Phase 3+, speakPhase >= 3, not listenOnly)
            if (!listenOnly && speakPhase >= 3 && activeDays >= 2) {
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
                        content.real.forms.filter { Real.here(it, byId).size >= Real.FORM }.forEach { add("form:${it.id}") }
                        if (spec in Curriculum.realRegister("talk", content.metadata)) content.real.talk.filter { Real.here(it, byId).size >= Real.TALK }.forEach { add("keep:${it.id}") }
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
        }.filter { c -> out.none { it.kind == c.item.kind } && c.item.kind != not && (only == null || c.item.kind == only) && !cool(c.item.key) }
            .sortedByDescending { it.score }.toMutableList()

        // Days 1–7 onboarding ramp (Rule R1): add at most one new activity kind per active day.
        val dayCap = when {
            activeDays == 0 -> 2
            activeDays == 1 -> 3
            activeDays == 2 -> 4
            activeDays == 3 -> 5
            else -> MOST
        }
        val room = if (first) 20 else usual(store)
        fun cost(c: Choice) = when (c.item.kind) { Act.ASK -> 0; Act.RECALL -> minOf(c.minutes, room / 4); Act.SHOW, Act.SHELF -> minOf(c.minutes, 3); else -> c.minutes }
        fun take(c: Choice) { out += c.item; time += cost(c); all.remove(c) }

        if (only != null || not != null) {
            all.firstOrNull { it.item.kind != Act.RECALL }?.let(::take)
        } else {
            if (listenPhase in 1..2) {
                // Lead with visual/story input; never force HEAR or SPEAK in Phases 1–2.
                val primaryInput = if (listenPhase == 1 && spec <= 1) listOf(Act.WATCH, Act.BOOK) else listOf(Act.BOOK, Act.WATCH)
                primaryInput.firstNotNullOfOrNull { kind -> all.find { it.item.kind == kind } }?.let(::take)
                all.filter { it.item.cause == Cause.ASKED || (it.item.kind == Act.RECALL && it.score > 8) }.forEach {
                    if (out.size < dayCap) take(it)
                }
            } else {
                val voices = all.find { it.item.kind == Act.VOICES }?.takeIf { luck("voices", today) < 0.5f }
                all.filter {
                    (it.item.kind == Act.HEAR && voices == null) || it == voices ||
                        (it.item.kind == Act.RECALL && it.score > 8) || (it.item.kind == Act.LIFE && it.score > 8) || it.item.cause == Cause.ASKED
                }.forEach { if (out.size < dayCap) take(it) }
                if (voices != null) all.removeAll { it.item.kind == Act.HEAR }
                // Guarantee speaking only when not listenOnly, speakPhase >= 3, and past Day 1.
                if (!listenOnly && speakPhase >= 3 && activeDays >= 1 && out.size < dayCap && out.none { it.kind.skill == Skill.SPEAK && it.kind != Act.ASK }) {
                    all.firstOrNull { it.item.kind.skill == Skill.SPEAK && it.item.kind != Act.ASK }?.let(::take)
                }
            }
            while (out.size < dayCap) {
                val c = all.maxByOrNull { c -> c.score - out.count { it.kind.skill == c.item.kind.skill } * 0.6f } ?: break
                val adjusted = c.score - out.count { it.kind.skill == c.item.kind.skill } * 0.6f
                if (out.size >= minOf(3, dayCap) && (time + cost(c) > room + 2 || adjusted < WORTH)) { all.remove(c); continue }
                take(c)
            }
        }
        val said = if (out.any { it.kind == Act.HEAR }) out else out.map { if (it.cause == Cause.THEME) it.copy(cause = Cause.KIND) else it }
        return Agenda(today, sign, order(said))
    }

    private fun Choice.keep() = Choice(item.copy(cause = Cause.KIND, note = ""), score, minutes)

    /** Session curve: warm-up → peak new input → active output → cool-down / world bridge. */
    private fun order(l: List<Item>): List<Item> {
        val rank = listOf(
            // 1. Warm-up
            Act.RECALL, Act.TRACK, Act.AGAIN, Act.PHONEMES, Act.READ,
            // 2. Peak new input
            Act.WATCH, Act.BOOK, Act.SI, Act.STRIP, Act.HEAR, Act.VOICES, Act.STORY, Act.REAL,
            // 3. Active use / output
            Act.MAKE, Act.CONVERSE, Act.TELL, Act.RETELL, Act.SPEAK, Act.LIFE,
            // 4. Cool-down / world bridge
            Act.SHELF, Act.SHOW, Act.TOGETHER, Act.ASK,
        )
        return l.sortedBy { rank.indexOf(it.kind).let { i -> if (i < 0) rank.size else i } }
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
