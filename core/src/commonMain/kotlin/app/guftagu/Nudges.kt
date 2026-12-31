package app.guftagu

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus

/** What may turn up in the notification shade. */
enum class Nudge {
    PRACTICE, STREAK, PHRASE, MESSAGE, WEEKLY;

    companion object {
        /** What the iPhone app sends. Phrase cards and lines to answer come with their handling (A3.2, A3.3), and a restored backup may have them on. */
        val ON_IPHONE = setOf(PRACTICE, STREAK, WEEKLY)
    }
}

/**
 * Which nudges the learner wants. Times are minutes after midnight, days run from 1 (Monday) to 7.
 * [from] and [to] are the hours between which anything but the practice reminder may arrive.
 */
data class Nudges(val practice: Int = -1, val days: Set<Int> = (1..7).toSet(), val streak: Boolean = false, val phrases: Int = 0,
                  val message: Boolean = false, val weekly: Boolean = false, val from: Int = 9, val to: Int = 21, val offered: Boolean = false) {
    /** Whether any kind is on. */
    val any get() = practice >= 0 || streak || phrases > 0 || message || weekly
    /** These settings as they work on a phone that sends only [kinds]: the others are off. */
    fun only(kinds: Set<Nudge>) = copy(practice = if (Nudge.PRACTICE in kinds) practice else -1, streak = streak && Nudge.STREAK in kinds,
        phrases = if (Nudge.PHRASE in kinds) phrases else 0, message = message && Nudge.MESSAGE in kinds, weekly = weekly && Nudge.WEEKLY in kinds)
    /** The usual set on a phone that sends only [kinds]. Days and hours stay, and so do the other kinds, which a backup may carry to a phone that does send them. */
    fun withUsual(kinds: Set<Nudge>) = copy(practice = if (Nudge.PRACTICE in kinds) ON.practice else practice, streak = if (Nudge.STREAK in kinds) ON.streak else streak,
        phrases = if (Nudge.PHRASE in kinds) ON.phrases else phrases, message = if (Nudge.MESSAGE in kinds) ON.message else message,
        weekly = if (Nudge.WEEKLY in kinds) ON.weekly else weekly, offered = true)
    companion object { val ON = Nudges(18 * 60, streak = true, phrases = 2, message = true, weekly = true, offered = true) }
}

/** What the phone says about notifications from the app. */
enum class Allowed { UNASKED, GRANTED, REFUSED }

/** What to do about the phone's permission for notifications. An iPhone shows its question only once, so it has to come at a good moment. */
enum class NotifyAsk {
    /** Show the phone's question. */
    NOW,
    /** Too early: the learner hasn't practised yet, or hasn't chosen any reminders. */
    WAIT,
    /** Notifications are allowed. */
    NOTHING,
    /** The phone won't ask again, so show how to turn notifications on in its settings. */
    TURN_ON_LATER;

    companion object {
        /** Call it when a practice ends and when reminders are changed. Only reminders of the [kinds] the phone sends count. */
        fun of(store: Store, allowed: Allowed, kinds: Set<Nudge> = Nudge.entries.toSet()) = when (allowed) {
            Allowed.GRANTED -> NOTHING
            Allowed.REFUSED -> TURN_ON_LATER
            // A day can also be logged for time spent looking around, which isn't practice.
            Allowed.UNASKED -> if (store.settings.nudges.only(kinds).any && store.days.values.any { it.active }) NOW else WAIT
        }
    }
}

/** Recall cards practised in a notification, which may still be showing after the card was answered elsewhere. */
object PhraseCards {
    /** Everything waiting in Recall on [day], just as the app would show it. A day to come assumes no practice until then. */
    fun all(content: Content, store: Store, day: Long = store.day()) = store.settings.let { set ->
        Queue.build(content, store.memory, store.playedDialogues(), store.log(day).fresh, set.newPerDay, day, unit = set.unit, level = set.level, kept = store.kept, scenes = store.scenes) }

    /** The phrases waiting for an answer on [day]. Not the words and clips they kept: those need their line heard, which a notification can't do. */
    fun waiting(content: Content, store: Store, day: Long = store.day()) = all(content, store, day).filter { it.mode != Mode.WORD && it.mode != Mode.SCENE }

    /** A card still waiting for an answer today; null once it was answered, here or in the app. */
    fun find(content: Content, store: Store, key: String): Card? = waiting(content, store).find { it.key == key }

    /** Counts a mark, but only while the card still waits for one. Null, with nothing changed, if it doesn't. */
    fun mark(content: Content, store: Store, key: String, g: Grade): Card? = find(content, store, key)?.also { store.grade(it, g) }
}

/**
 * What a phrase card says in a notification, before and after its answer is revealed. Both phones show this; each draws it its own way.
 * [text] is one short line. [expanded] is for a notification opened up without a picture.
 * [urdu] is the line to draw in Nastaliq, null when there should be no picture.
 */
data class PhraseNote(val key: String, val title: String, val text: String, val expanded: String, val urdu: String?, val buttons: List<Button>) {
    /** Goes with the picture: the scripts it doesn't show. */
    val caption get() = text.takeIf { urdu != null }

    /** A button gives the card a [grade], for [PhraseCards.mark], or reveals the answer if that is null. */
    data class Button(val label: String, val grade: Grade?)

    companion object {
        fun of(card: Card, set: Settings, t: Tongue, revealed: Boolean): PhraseNote {
            val line = card.phrase.line.forSpeaker(set.feminine)
            val plain = if (set.urduOnly) t.words.plain(card.phrase.id)?.forSpeaker(set.feminine) else null
            val meaning = plain?.let(set::one) ?: if (set.urduOnly) set.one(line) else line.en
            val listen = card.mode == Mode.LISTEN
            // A speaking card asks for the line, so nothing of it may show until then.
            val shown = revealed || listen
            return PhraseNote(card.key,
                title = if (revealed) meaning else t.say(if (listen) "What does this mean?" else if (set.urduOnly) "Say this more beautifully" else "Say this aloud"),
                text = if (shown) set.small(line) else meaning,
                expanded = if (shown) set.face(line) else meaning,
                urdu = line.ur.takeIf { shown && set.showUr },
                buttons = buttons(card.mode, t, revealed))
        }

        /** The buttons depend on nothing else, because an iPhone has to know them before there is a card. */
        fun buttons(mode: Mode, t: Tongue, revealed: Boolean) = if (revealed) listOf(Grade.AGAIN, Grade.HARD, Grade.GOOD).map { Button(t.say(it.label), it) }
            else listOf(Button(t.say(if (mode == Mode.LISTEN) "Show meaning" else "Show the answer"), null))
    }
}

/** What a notification says once its card is marked. [next] is the label of the button for another card, null when none are left. */
data class MarkedNote(val title: String, val text: String, val next: String?) {
    companion object {
        /** For the card [key], just counted by [PhraseCards.mark]. */
        fun of(content: Content, store: Store, key: String, t: Tongue) =
            of(store.memory.getValue(key).due - store.day(), PhraseCards.waiting(content, store).size, t)

        /** The card comes back in [days], and [left] more are waiting today. */
        fun of(days: Long, left: Int, t: Tongue) = MarkedNote(
            if (days <= 1) t.say("It comes back tomorrow") else t.say("It comes back in %d days", days),
            if (left == 0) t.say("That's all for now") else t.say("%d more ready", left),
            if (left > 0) next(t) else null)

        /** The label of the button for another card. */
        fun next(t: Tongue) = t.say("Next")
    }
}

/** Decides when each nudge is due and whether it is still worth sending. Knows nothing about the phone. */
object Planner {
    /** The times of day, in minutes, at which [kind] may be sent on [date]. */
    fun slots(kind: Nudge, n: Nudges, date: LocalDate): List<Int> {
        if (kind == Nudge.WEEKLY) return if (n.weekly && date.dayOfWeek.isoDayNumber == 7) listOf(n.to * 60 - 60) else emptyList()
        if (date.dayOfWeek.isoDayNumber !in n.days) return emptyList()
        val open = n.from * 60
        val span = n.to * 60 - open
        val evening = n.to * 60 - 30
        return when (kind) {
            Nudge.PRACTICE -> if (n.practice >= 0) listOf(n.practice) else emptyList()
            // Pointless right after the practice reminder.
            Nudge.STREAK -> if (n.streak && n.practice <= evening - 60) listOf(evening) else emptyList()
            Nudge.PHRASE -> (0 until n.phrases).map { open + span * (2 * it + 1) / (2 * n.phrases) }
            else -> if (n.message) listOf(open + span * 2 / 5) else emptyList()
        }
    }

    fun next(kind: Nudge, n: Nudges, after: LocalDateTime): LocalDateTime? = (0..7).firstNotNullOfOrNull { d ->
        val date = after.date.plus(d, DateTimeUnit.DAY)
        slots(kind, n, date).map { date.atTime(LocalTime(it / 60, it % 60)) }.filter { it > after }.minOrNull()
    }

    /** Phones deliver alarms late when asleep or switched off. A nudge that missed its moment is dropped; the daily reminder holds until the evening. */
    fun timely(kind: Nudge, n: Nudges, slot: LocalDateTime, now: LocalDateTime) =
        ((now.date.toEpochDays() - slot.date.toEpochDays()) * 86_400 + now.time.toSecondOfDay() - slot.time.toSecondOfDay()).div(60).let { late -> (now.hour in n.from until n.to).let { open ->
            if (kind == Nudge.PRACTICE) late in -1..120 || late > 0 && open && now.date == slot.date else late in -1..120 && open } }

    /**
     * Whether there is a reason to send it on [day], given how practice is going. [ready] is the number of cards waiting that day.
     * For a day to come this assumes no practice until then; someone who never practised is away from today.
     */
    fun wanted(kind: Nudge, store: Store, ready: Int, day: Long = store.day()): Boolean {
        val log = store.log(day)
        val away = day - (store.days.filterValues { it.active }.keys.maxOrNull() ?: store.day())
        return when (kind) {
            // After a few days away it asks less and less often instead of nagging.
            Nudge.PRACTICE -> log.done.isEmpty() && log.reviews < 5 && ready > 0 && (away < 4 || away % (if (away < 14) 3 else 7) == 0L)
            Nudge.STREAK -> !log.active && store.streak(day) >= 2
            Nudge.PHRASE -> ready > 0 && away < 4
            Nudge.MESSAGE -> away < 4
            Nudge.WEEKLY -> (day - 6..day).any { store.log(it).active }
        }
    }

    /** A nudge to be sent [at] a time on the learner's clock. */
    data class Planned(val kind: Nudge, val at: LocalDateTime)

    /**
     * The nudges to come after [now], soonest first, for a phone that has to be told in advance. An iPhone keeps at most 64 waiting.
     * It assumes no practice from now on, so make a new plan to replace this one whenever the learner practises, changes settings or opens the app.
     * [ready] is the number of cards that will be waiting on a date: none may be left today and some tomorrow.
     * Only [kinds] are planned; others take none of the places.
     */
    fun ahead(store: Store, now: LocalDateTime, ready: (LocalDate) -> Int, limit: Int = 64, kinds: Set<Nudge> = Nudge.entries.toSet()): List<Planned> {
        val n = store.settings.nudges
        return (0..365).asSequence().map { now.date.plus(it, DateTimeUnit.DAY) }.flatMap { date ->
            val cards by lazy { ready(date) }
            kinds.flatMap { kind -> slots(kind, n, date).map { Planned(kind, date.atTime(it / 60, it % 60)) } }
                .filter { it.at > now && wanted(it.kind, store, cards, date.toEpochDays()) }.sortedBy { it.at }
        }.take(limit).toList()
    }

    /** The most that can arrive on one ordinary day. */
    fun mostADay(n: Nudges) = (Nudge.entries - Nudge.WEEKLY).sumOf { k -> n.copy(days = (1..7).toSet()).let { slots(k, it, LocalDate(2026, 1, 5)).size } }
}

/** One line of a conversation, sent as a notification and answered in it. Both phones judge the reply here. */
data class AskedLine(val dialogue: Dialogue, val index: Int) {
    val turn get() = dialogue.turns[index]

    /**
     * What to say to the reply [said], or null if nothing was typed. Only a wording close to one of the three known replies
     * can be judged; any other gets a good answer to compare with. What was typed isn't in the result, stored or sent.
     */
    fun judge(said: String, set: Settings): Judged? {
        if (said.isBlank()) return null
        val (near, score) = turn.replies.map { it to Match.compare(said.trim(), it.line.forSpeaker(set.feminine)).score }.maxBy { it.second }
        val verdict = if (score < 0.6f) null else when (near.quality) { '+' -> "Lucknow style"; '~' -> "Natural"; else -> "Misses the mark" }
        return Judged(verdict, turn.best.line.forSpeaker(set.feminine))
    }

    companion object {
        /** The line for [day]. */
        fun on(day: Long, content: Content): AskedLine {
            val all = content.dialogues.flatMap { d -> d.turns.indices.map { AskedLine(d, it) } }
            return all[(day * 37 % all.size).toInt()]
        }
        /** The line a notification was about; null if the app no longer has it. */
        fun find(content: Content, id: String, index: Int) = content.dialogues.find { it.id == id }?.takeIf { index in it.turns.indices }?.let { AskedLine(it, index) }
    }
}

/** What the learner sees after replying. [verdict] is in English, for [Tongue], and null when the wording isn't known. */
data class Judged(val verdict: String?, val best: Line) {
    fun text(t: Tongue, set: Settings) = listOfNotNull(verdict?.let { t.say(it) }, set.face(best), best.note.takeIf { it.isNotEmpty() && !set.urduOnly }).joinToString("\n")
}

/** The line in every script the learner reads, one per row. */
fun Settings.face(l: Line) = listOfNotNull(l.ur.takeIf { showUr }, l.hi.takeIf { showHi }, l.ro.takeIf { roman && it.isNotEmpty() }).ifEmpty { listOf(l.hi) }.joinToString("\n")

/** The line in one script, on one row. */
fun Settings.one(l: Line) = (if (showHi) l.hi else if (showUr || l.ro.isEmpty()) l.ur else l.ro).replace("\n", " ")

/** Beside the Nastaliq picture: the scripts the picture doesn't show. */
fun Settings.small(l: Line) = listOfNotNull(l.hi.takeIf { showHi }, l.ro.takeIf { roman && it.isNotEmpty() }).ifEmpty { listOf(one(l)) }.joinToString(" · ").replace("\n", " ")
