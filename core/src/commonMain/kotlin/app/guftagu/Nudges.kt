package app.guftagu

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus

/** What may turn up in the notification shade. */
enum class Nudge { PRACTICE, STREAK, PHRASE, MESSAGE, WEEKLY }

/**
 * Which nudges the learner wants. Times are minutes after midnight, days run from 1 (Monday) to 7.
 * [from] and [to] are the hours between which anything but the practice reminder may arrive.
 */
data class Nudges(val practice: Int = -1, val days: Set<Int> = (1..7).toSet(), val streak: Boolean = false, val phrases: Int = 0,
                  val message: Boolean = false, val weekly: Boolean = false, val from: Int = 9, val to: Int = 21, val offered: Boolean = false) {
    /** Whether any kind is on. */
    val any get() = practice >= 0 || streak || phrases > 0 || message || weekly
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
        /** Call it when a practice ends and when reminders are changed. */
        fun of(store: Store, allowed: Allowed) = when (allowed) {
            Allowed.GRANTED -> NOTHING
            Allowed.REFUSED -> TURN_ON_LATER
            // A day can also be logged for time spent looking around, which isn't practice.
            Allowed.UNASKED -> if (store.settings.nudges.any && store.days.values.any { it.active }) NOW else WAIT
        }
    }
}

/** Recall cards practised in a notification, which may still be showing after the card was answered elsewhere. */
object PhraseCards {
    /** The cards waiting for an answer today. */
    fun waiting(content: Content, store: Store) = store.settings.let { set ->
        Queue.build(content, store.memory, store.playedDialogues(), store.log().fresh, set.newPerDay, store.day(), unit = set.unit) }

    /** A card still waiting for an answer today; null once it was answered, here or in the app. */
    fun find(content: Content, store: Store, key: String): Card? = waiting(content, store).find { it.key == key }

    /** Counts a mark, but only while the card still waits for one. Null, with nothing changed, if it doesn't. */
    fun mark(content: Content, store: Store, key: String, g: Grade): Card? = find(content, store, key)?.also { store.grade(it, g) }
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

    /** Whether there is a reason to send it, given how practice is going. [ready] is the number of cards waiting. */
    fun wanted(kind: Nudge, store: Store, ready: Int): Boolean {
        val log = store.log()
        val away = store.days.filterValues { it.active }.keys.maxOrNull()?.let { store.day() - it } ?: 0
        return when (kind) {
            // After a few days away it asks less and less often instead of nagging.
            Nudge.PRACTICE -> log.done.isEmpty() && log.reviews < 5 && ready > 0 && (away < 4 || away % (if (away < 14) 3 else 7) == 0L)
            Nudge.STREAK -> !log.active && store.streak() >= 2
            Nudge.PHRASE -> ready > 0 && away < 4
            Nudge.MESSAGE -> away < 4
            Nudge.WEEKLY -> (store.day() - 6..store.day()).any { store.log(it).active }
        }
    }

    /** The most that can arrive on one ordinary day. */
    fun mostADay(n: Nudges) = (Nudge.entries - Nudge.WEEKLY).sumOf { k -> n.copy(days = (1..7).toSet()).let { slots(k, it, LocalDate(2026, 1, 5)).size } }
}
