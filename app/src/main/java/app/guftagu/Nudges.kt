package app.guftagu

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** What may turn up in the notification shade. */
enum class Nudge { PRACTICE, STREAK, PHRASE, MESSAGE, WEEKLY }

/**
 * Which nudges the learner wants. Times are minutes after midnight, days run from 1 (Monday) to 7.
 * [from] and [to] are the hours between which anything but the practice reminder may arrive.
 */
data class Nudges(val practice: Int = -1, val days: Set<Int> = (1..7).toSet(), val streak: Boolean = false, val phrases: Int = 0,
                  val message: Boolean = false, val weekly: Boolean = false, val from: Int = 9, val to: Int = 21, val offered: Boolean = false) {
    companion object { val ON = Nudges(18 * 60, streak = true, phrases = 2, message = true, weekly = true, offered = true) }
}

/** Decides when each nudge is due and whether it is still worth sending. Knows nothing about Android. */
object Planner {
    /** The times of day, in minutes, at which [kind] may be sent on [date]. */
    fun slots(kind: Nudge, n: Nudges, date: LocalDate): List<Int> {
        if (kind == Nudge.WEEKLY) return if (n.weekly && date.dayOfWeek.value == 7) listOf(n.to * 60 - 60) else emptyList()
        if (date.dayOfWeek.value !in n.days) return emptyList()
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

    fun next(kind: Nudge, n: Nudges, after: LocalDateTime): LocalDateTime? = (0L..7L).firstNotNullOfOrNull { d ->
        val date = after.toLocalDate().plusDays(d)
        slots(kind, n, date).map { date.atStartOfDay().plusMinutes(it.toLong()) }.filter { it > after }.minOrNull()
    }

    /** Phones deliver alarms late when asleep or switched off. A nudge that missed its moment is dropped; the daily reminder holds until the evening. */
    fun timely(kind: Nudge, n: Nudges, slot: LocalDateTime, now: LocalDateTime) =
        Duration.between(slot, now).toMinutes().let { late -> (now.hour in n.from until n.to).let { open ->
            if (kind == Nudge.PRACTICE) late in -1..120 || late > 0 && open && now.toLocalDate() == slot.toLocalDate() else late in -1..120 && open } }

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
    fun mostADay(n: Nudges) = (Nudge.entries - Nudge.WEEKLY).sumOf { k -> n.copy(days = (1..7).toSet()).let { slots(k, it, LocalDate.of(2026, 1, 5)).size } }
}
