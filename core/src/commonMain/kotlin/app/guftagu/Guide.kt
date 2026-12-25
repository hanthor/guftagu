package app.guftagu

import kotlin.math.roundToInt

enum class Skill { WORDS, LISTEN, SPEAK, READ }
/** The kinds of practice Today chooses from, by name in the backup. [skill] is what each trains most. */
enum class Act(val skill: Skill) { RECALL(Skill.WORDS), READ(Skill.READ), AGAIN(Skill.LISTEN), HEAR(Skill.LISTEN), VOICES(Skill.LISTEN), BOOK(Skill.LISTEN), STORY(Skill.READ), CONVERSE(Skill.SPEAK), SPEAK(Skill.SPEAK), RETELL(Skill.SPEAK), LIFE(Skill.SPEAK), ASK(Skill.SPEAK) }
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
 * Puts the day together. Every kind of practice, and everything there is of that kind, is weighed by what this learner needs now: what is nearly forgotten, which skill has been left alone, what stopped them
 * in recordings, what they tend to finish, and what goes with the day's recording. The best that fit into their usual time make the day.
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
        // Another recording for a recording; for the rest something of another kind, or else more of the same.
        val new = if (item.kind == Act.HEAR) find(Act.HEAR, null) else find(null, item.kind) ?: find(item.kind, null)
        return now.copy(items = if (new == null || at < 0) rest else rest.take(at) + new + rest.drop(at))
    }

    fun done(content: Content, store: Store, i: Item): Boolean { val today = store.day()
        return when (i.kind) {
            Act.RECALL -> queue(content, store).isEmpty()
            Act.RETELL -> store.told.values.any { it.day == today && it.first == i.key.substringAfter(':').toInt() }
            Act.LIFE -> store.told.values.any { it.day == today && it.round == i.key.substringAfter(':') }
            Act.ASK -> store.talks.values.any { it.day == today }
            // Any new recording will do, if they went and found their own.
            Act.HEAR -> store.finished[i.key] == today || store.finished.any { (k, d) -> d == today && k.startsWith("clip:") && store.offer?.items.orEmpty().none { it.key == k } }
            else -> store.finished[i.key] == today
        }
    }

    /** The minutes [i] is likely to take. */
    fun minutes(content: Content, library: List<Clip>, store: Store, i: Item): Int = when (i.kind) {
        Act.RECALL -> queue(content, store).let { q -> (q.count { !it.isNew } / 7f + q.count { it.isNew } / 3f).roundToInt().coerceIn(1, 8) }
        Act.READ -> 4; Act.CONVERSE -> 3; Act.SPEAK -> 7; Act.RETELL, Act.LIFE -> 4; Act.VOICES -> 8; Act.ASK -> 10
        Act.BOOK -> content.books.find { "book:${it.id}" == i.key }?.let { 2 + (it.clip.seconds * 2.5f / 60).roundToInt() } ?: 4
        Act.STORY -> content.allStories.find { "story:${it.id}" == i.key }?.let { (it.lines.size / 4f).roundToInt().coerceIn(3, 8) } ?: 4
        Act.HEAR -> clip(content, library, i)?.let { 2 + (it.seconds * 4 / 60).roundToInt() } ?: 3
        Act.AGAIN -> clip(content, library, i)?.let { 1 + (it.seconds * 3 / 60).roundToInt() } ?: 2
    }

    /** How long this learner usually practises, in minutes. */
    fun usual(store: Store): Int { val today = store.day()
        val l = store.days.filter { (d, l) -> d in today - 28 until today && l.active && l.seconds > 60 }.values.map { it.seconds / 60 }.sorted()
        return if (l.size < 3) USUAL else l[l.size / 2].coerceIn(10, 40)
    }

    fun queue(content: Content, store: Store) = store.settings.let { Queue.build(content, store.memory, store.playedDialogues(), store.log().fresh, it.newPerDay, store.day(), unit = it.unit, level = it.level, kept = store.kept, scenes = store.scenes) }

    private fun sign(library: List<Clip>, store: Store) = store.settings.run { listOf(level, lean, interests.sorted().joinToString(","), noReading, readsHi, readsUr, place, library.isNotEmpty(), place.isNotEmpty() && library.any { Places.of(it.sub) == place }).joinToString("|") }
    private fun clip(content: Content, library: List<Clip>, i: Item) = i.key.substringAfter(':').let { id -> content.clips.find { it.id == id } ?: library.find { it.id == id } }
    private fun known(content: Content, library: List<Clip>, i: Item) = if (i.kind == Act.HEAR || i.kind == Act.AGAIN) clip(content, library, i) != null else if (i.kind == Act.BOOK) content.books.any { "book:${it.id}" == i.key } else i.kind != Act.VOICES || content.prompts.find { "round:${it.id}" == i.key }?.let { p -> library.count { c -> c.ask != null && Rounds.key(c.ask.ur) in p.asked } >= Rounds.FEWEST } == true

    private class Choice(val item: Item, val score: Float, val minutes: Int)

    /** A little chance, the same all day: from 0 to 1. */
    private fun luck(key: String, day: Long) = (((key.hashCode() * 31L + day) * 2654435761L ushr 13) and 1023) / 1023f

    private fun compose(content: Content, library: List<Clip>, store: Store, sign: String, have: List<Item>, only: Act? = null, not: Act? = null): Agenda {
        val today = store.day(); val set = store.settings; val past = store.past(); val aim = Ladder.aim(content, library, store); val unit = Course.now(content, library, store)
        val first = store.days.none { it.key < today && it.value.active }
        fun cool(key: String) = store.passed[key]?.let { today - it < if (key == "review" || Script.entries.any { s -> key.startsWith(s.id + ":") }) 1 else COOL } == true
        val hear = have.find { it.kind == Act.HEAR } ?: Course.choose(content, library, store, unit).let { Item(Act.HEAR, "clip:${it.clip.id}", Cause.PICK, it.why.name + if (it.interest.isEmpty()) "" else ":" + it.interest) }
        val theme = clip(content, library, hear)?.let { Course.theme(content, it) }?.takeIf { it != Course.OTHER }?.let { t -> content.course.find { it.id == t } }

        // When each skill and each kind was last practised.
        fun kinds(d: Long, l: DayLog) = l.done.mapNotNull { k -> when (k.substringBefore(':')) { "clip" -> Act.HEAR; "round" -> Act.VOICES; "story" -> Act.STORY; "book" -> Act.BOOK; "talk" -> Act.CONVERSE; "topic" -> Act.SPEAK; "tell" -> Act.RETELL; "deva", "script" -> Act.READ; else -> null } } +
            (if (l.reviews > 0) listOf(Act.RECALL) else emptyList()) + if (store.talks.values.any { it.day == d }) listOf(Act.ASK) else emptyList()
        val last = HashMap<Act, Long>(); store.days.forEach { (d, l) -> if (d < today) kinds(d, l).forEach { k -> last[k] = maxOf(last[k] ?: d, d) } }
        val begun = store.days.filterValues { it.active }.keys.minOrNull() ?: today
        fun gap(s: Skill) = (today - (last.filterKeys { it.skill == s }.values.maxOrNull() ?: begun)).toInt()
        fun weigh(item: Item, own: Float, minutes: Int = minutes(content, library, store, item)): Choice {
            val k = item.kind; val gap = gap(k.skill); val since = last[k]?.let { (today - it).toInt() }; val taste = store.tastes[k] ?: Taste()
            // What was offered yesterday waits a little, done or not; and what they never do is offered less, however long it has been.
            val rest = if (taste.last == 0L) 4 else minOf(today - taste.last, 4).toInt()
            val score = (if (own > 2) own else own * (0.4f + 0.7f * taste.share)) + (minOf(gap, 4) / 4f + 1.2f * rest / 4) * (0.3f + 0.8f * taste.share) + 0.6f * taste.share + 0.6f * luck(k.name, today)
            // The most telling reason that is true, unless there's one already.
            val said = if (item.cause != Cause.KIND) item else if (first) item else if (gap >= 3 && k.skill != Skill.WORDS) item.copy(cause = Cause.GAP, note = "$gap")
                else if (since == null) item.copy(cause = Cause.NEW) else if (since >= 7) item.copy(cause = Cause.WHILE) else if (taste.offered >= 5 && taste.share > 0.8f && luck(k.name + "liked", today) < 0.3f) item.copy(cause = Cause.LIKED) else item
            return Choice(said, score, minutes)
        }
        /** The best of [keys]: not yet done, on the day's theme, in the unit; or one done long enough ago. */
        fun best(kind: Act, keys: List<String>): Choice? = keys.filter { !cool(it) && past[it]?.let { d -> d < today && today - d >= 3 } != false }.map { k ->
            val on = theme != null && k in theme.steps; val mine = unit != null && k in unit.steps
            Triple(k, (if (k in past) minOf(today - past.getValue(k), 60) / 150f else 0.6f) + (if (on) 0.5f else 0f) + (if (mine) 0.4f else 0f) + 0.2f * luck(k, today), if (on && !first) Cause.THEME else if (mine && !first) Cause.UNIT else Cause.KIND)
        }.maxByOrNull { it.second }?.let { (k, s, c) -> weigh(Item(kind, k, c), s) }

        val out = have.toMutableList(); var time = have.sumOf { minutes(content, library, store, it) }
        val all = buildList {
            val cards = queue(content, store); val due = cards.count { !it.isNew }
            if (cards.isNotEmpty()) add(weigh(if (due > 0) Item(Act.RECALL, "review", Cause.DUE, "$due") else Item(Act.RECALL, "review"), if (first || due > 0) 9f else 0.9f))
            add(weigh(hear, 8f))
            Reading.today(content.lessons, store.finished, today, Course.scripts(content, store))?.let { s -> val l = content.lessons.getValue(s); val again = Reading.due(l, store.memory, today).size
                // Enough old words to read again come before anything new.
                add(weigh(Item(Act.READ, if (again >= 10) "${s.id}:-1" else (l.firstOrNull { it.id !in past } ?: l.minBy { past.getValue(it.id) }).id), (if (last[Act.READ] == null) 2.5f else 0.7f) + minOf(again, 10) / 20f)) }
            best(Act.CONVERSE, content.dialogues.map { "talk:${it.id}" })?.let(::add)
            // Two minutes of talk alone is no place for a beginner, nor for anyone's first day; beginners stay with the app's own short stories, too.
            if (set.level != 1 && !first) best(Act.SPEAK, content.topics.indices.map { "topic:$it" })?.let(::add)
            // Early on, most of the language comes from what can be understood without any English: pictures, and someone telling what is in them. The books get harder, so only the first new one is offered.
            val book = if (set.level in 1..2) content.books.firstOrNull { "book:${it.id}" !in past }?.let { "book:${it.id}" }?.takeIf { !cool(it) } else null
            if (book != null) add(weigh(Item(Act.BOOK, book), if (set.level == 1) 2.4f else 1.4f)) else if (set.level == 1) best(Act.BOOK, past.keys.filter { k -> content.books.any { "book:${it.id}" == k } })?.let(::add)
            // On the first day the picture book is the story.
            if (!first || book == null) best(Act.STORY, (if (set.level == 1) content.stories else content.allStories).map { "story:${it.id}" })?.let(::add)
            if (!first) {
                Rounds.today(Rounds.all(content, library, aim), store)?.takeIf { !cool(it.key) && it.key !in store.finished }?.let { r -> add(weigh(Item(Act.VOICES, r.key), 0.6f, minutes = 3 + (r.clips.sumOf { c -> c.seconds.toDouble() } * 1.5 / 60).roundToInt())) }
                // Told again within the week, a story comes out better; so it nearly always wins.
                Telling.again(store.told.values, today)?.takeIf { !cool("tell:${it.id}") }?.let { add(weigh(Item(Act.RETELL, "tell:${it.id}"), 2.5f).keep()) }
                Life.due(store.told.values, today)?.takeIf { !cool("life:${it.id}") }?.let { add(weigh(Item(Act.LIFE, "life:${it.id}"), 2.5f).keep()) }
                if (set.level != 1 && begun <= today - 7 && !cool("asking") && maxOf(last[Act.ASK] ?: 0, store.tastes[Act.ASK]?.last ?: 0) <= today - 7) add(weigh(Item(Act.ASK, "asking"), 1.6f))
                again(content, library, store, aim, ::cool)?.takeIf { it.key != hear.key }?.let { add(weigh(it, if (it.cause == Cause.ASKED) 8.5f else 0.8f)) }
            }
        }.filter { c -> out.none { it.kind == c.item.kind } && c.item.kind != not && (only == null || c.item.kind == only) && !cool(c.item.key) }.sortedByDescending { it.score }.toMutableList()

        // On a first day something of each; later as much as they usually do, with a second of one skill only when it's much needed.
        val room = if (first) 22 else usual(store)
        // Cards could fill the whole day by themselves, so they count for a quarter of it at most.
        fun cost(c: Choice) = when (c.item.kind) { Act.ASK -> 0; Act.RECALL -> minOf(c.minutes, room / 4); else -> c.minutes }
        fun take(c: Choice) { out += c.item; time += cost(c); all.remove(c) }
        if (only != null || not != null) all.firstOrNull { it.item.kind != Act.RECALL }?.let(::take) else {
            // What is due comes back when it was promised. Several voices on one question are listening enough for a day, now and then.
            val voices = all.find { it.item.kind == Act.VOICES }?.takeIf { luck("voices", today) < 0.5f }
            all.filter { it.item.kind == Act.HEAR && voices == null || it == voices || it.item.kind == Act.RECALL && it.score > 8 || it.item.cause == Cause.ASKED }.forEach(::take)
            if (voices != null) all.removeAll { it.item.kind == Act.HEAR }
            // Every day has something to say aloud.
            if (out.none { it.kind.skill == Skill.SPEAK && it.kind != Act.ASK }) all.firstOrNull { it.item.kind.skill == Skill.SPEAK && it.item.kind != Act.ASK }?.let(::take)
            while (out.size < MOST) {
                val c = all.maxByOrNull { c -> c.score - out.count { it.kind.skill == c.item.kind.skill } * 0.6f } ?: break
                if (out.size >= 3 && (time + cost(c) > room + 2 || c.score - out.count { it.kind.skill == c.item.kind.skill } * 0.6f < WORTH)) { all.remove(c); continue }
                take(c)
            }
        }
        val said = if (out.any { it.kind == Act.HEAR }) out else out.map { if (it.cause == Cause.THEME) it.copy(cause = Cause.KIND) else it }
        return Agenda(today, sign, order(said, first, today))
    }
    private fun Choice.keep() = Choice(item.copy(cause = Cause.KIND, note = ""), score, minutes)

    /** Hearing comes before speaking on the same theme, and what is asked of another person last. On some days the recording opens, on others the cards. */
    private fun order(l: List<Item>, first: Boolean, day: Long): List<Item> {
        val open = if (first || luck("open", day) < 0.5f) listOf(Act.RECALL, Act.READ, Act.BOOK, Act.AGAIN, Act.HEAR) else listOf(Act.BOOK, Act.AGAIN, Act.HEAR, Act.RECALL, Act.READ)
        val rest = if (first || luck("rest", day) < 0.5f) listOf(Act.VOICES, Act.CONVERSE, Act.SPEAK, Act.RETELL, Act.LIFE, Act.STORY, Act.ASK) else listOf(Act.STORY, Act.VOICES, Act.RETELL, Act.LIFE, Act.CONVERSE, Act.SPEAK, Act.ASK)
        return l.sortedBy { (open + rest).indexOf(it.kind) }
    }

    /** A recording worth a second listen: a hard one that has rested a few days, or, for someone whom speed stops, a fast one they managed. */
    private fun again(content: Content, library: List<Clip>, store: Store, aim: Aim, cool: (String) -> Boolean): Item? {
        val today = store.day(); val fast = store.stops().firstOrNull()?.first == Stop.FAST
        return (content.clips + library).asSequence().filter { c -> "clip:${c.id}" in store.finished && !cool("clip:${c.id}") && store.heard[c.id]?.let { it.fault == null && it.sounded != Sounded.READ } == true }.mapNotNull { c ->
            val h = store.heard.getValue(c.id); val rest = today - store.finished.getValue("clip:${c.id}"); val stopped = (h.stops[Stop.FAST] ?: 0) > 0 || (content.pace[c.id]?.rate ?: 0f) >= Pace.FAST
            // What they asked to hear again comes on its day, and what they are done with stays away.
            when { h.again != null && h.again > 0 && rest >= h.again -> Item(Act.AGAIN, "clip:${c.id}", Cause.ASKED) to -1000L + rest; h.again != null || rest !in 3..30 -> null; h.felt == Felt.HARD && aim.load(c) <= aim.words * 1.6f -> Item(Act.AGAIN, "clip:${c.id}", Cause.HARD) to rest; fast && stopped -> Item(Act.AGAIN, "clip:${c.id}", Cause.FAST) to rest; else -> null }
        }.minByOrNull { it.second }?.first
    }
}
