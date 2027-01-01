package app.guftagu

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.*
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class PlannerTest {
    private val monday = LocalDate(2026, 1, 5)
    private val usual = Nudges.ON
    private val store = Store(null) {}
    private fun set(n: Nudges) = store.update { it.copy(nudges = n) }
    private fun practised(vararg ago: Int) = ago.forEach { store.days[store.day() - it] = DayLog(reviews = 10, passed = 8, fresh = 3, seconds = 600) }
    private fun LocalDate.plusDays(n: Long) = plus(n, DateTimeUnit.DAY)
    private fun LocalDateTime.plusMinutes(n: Int) = (toInstant(TimeZone.UTC) + n.minutes).toLocalDateTime(TimeZone.UTC)
    private fun LocalDateTime.plusHours(n: Int) = plusMinutes(n * 60)

    @Test fun theUsualSetLeavesWhatThePhoneDoesNotSend() {
        val restored = Nudges(phrases = 4, message = true, days = setOf(2), from = 10, to = 19)
        assertEquals(restored.copy(practice = 18 * 60, streak = true, phrases = 2, weekly = true, offered = true), restored.withUsual(Nudge.ON_IPHONE))
        assertEquals(Nudges.ON.copy(days = setOf(2), from = 10, to = 19), restored.withUsual(Nudge.entries.toSet()))
    }

    @Test fun slotsKeepToTheChosenHoursAndDays() {
        for (n in listOf(usual, usual.copy(phrases = 6, from = 7, to = 11), usual.copy(practice = 23 * 60 + 30))) for (k in Nudge.entries - Nudge.PRACTICE) for (d in 0L..6L)
            Planner.slots(k, n, monday.plusDays(d)).forEach { assertTrue(it in n.from * 60 until n.to * 60, "$k at $it") }
        assertEquals(listOf(12 * 60, 18 * 60), Planner.slots(Nudge.PHRASE, usual, monday))
        assertTrue(Planner.slots(Nudge.STREAK, usual.copy(practice = 20 * 60), monday).isEmpty(), "no evening word right after the reminder")
        val weekdays = usual.copy(days = (1..5).toSet())
        assertEquals(monday.plusDays(7).atTime(18, 0), Planner.next(Nudge.PRACTICE, weekdays, monday.plusDays(4).atTime(18, 0)))
        assertEquals(monday.plusDays(6).atTime(20, 0), Planner.next(Nudge.WEEKLY, weekdays, monday.atTime(0, 0)))
        Nudge.entries.forEach { assertNull(Planner.next(it, Nudges(), monday.atTime(0, 0))) }
        assertEquals(0, Planner.mostADay(Nudges())); assertEquals(5, Planner.mostADay(usual))
    }

    @Test fun lateOnesAreDropped() {
        val slot = monday.atTime(18, 0)
        assertTrue(Planner.timely(Nudge.PHRASE, usual, slot, slot.plusMinutes(40)))
        assertTrue(Planner.timely(Nudge.PRACTICE, usual, monday.atTime(12, 0), monday.atTime(20, 0)), "picked up in the evening")
        assertFalse(Planner.timely(Nudge.PRACTICE, usual, slot, slot.plusHours(5))); assertFalse(Planner.timely(Nudge.PRACTICE, usual, slot, slot.plusHours(18)))
        assertFalse(Planner.timely(Nudge.STREAK, usual, monday.atTime(20, 30), monday.atTime(21, 5)), "never in the quiet hours")
    }

    @Test fun remindsLessOftenWhenAway() {
        fun sent(ago: Int): Boolean { store.days.clear(); practised(ago); return Planner.wanted(Nudge.PRACTICE, store, 5) }
        assertEquals(listOf(1, 2, 3, 6, 9, 12, 14, 21, 28), (1..30).filter(::sent))
        practised(5); store.days.remove(store.day() - 30); store.days.keys.filter { it > store.day() - 5 }.forEach { store.days.remove(it) }
        assertFalse(Planner.wanted(Nudge.PHRASE, store, 5)); assertFalse(Planner.wanted(Nudge.MESSAGE, store, 5))
        store.days.clear(); practised(0, 1)
        listOf(Nudge.PRACTICE, Nudge.STREAK).forEach { assertFalse(Planner.wanted(it, store, 5), "$it after practising") }
        store.days.clear(); practised(1, 2); assertTrue(Planner.wanted(Nudge.STREAK, store, 5))
    }

    /** The days from now, 0 for today, on which [kind] is planned. */
    private fun List<Planner.Planned>.daysOf(kind: Nudge, from: LocalDate = monday) = filter { it.kind == kind }.map { (it.at.date.toEpochDays() - from.toEpochDays()).toInt() }.distinct()
    /** A learner on [monday], who practised on the days given as days [ago]. */
    private fun learner(n: Nudges, vararg ago: Int) = Store(null, { monday.toEpochDays() }) {}.also { s ->
        s.update { it.copy(nudges = n) }; ago.forEach { s.days[s.day() - it] = DayLog(reviews = 10) }
    }

    @Test fun aheadIsInOrderAndWithinTheLimit() {
        val busy = usual.copy(phrases = 6)
        val s = learner(busy, 0, 1)
        val now = monday.atTime(12, 0)
        val all = Planner.ahead(s, now, { 5 }, limit = 1000)
        val plan = Planner.ahead(s, now, { 5 })
        assertEquals(64, plan.size); assertEquals(all.take(64), plan, "the soonest are kept")
        assertEquals(plan.sortedBy { it.at }, plan); assertTrue(plan.all { it.at > now })
        assertEquals(all.take(3), Planner.ahead(s, now, { 5 }, limit = 3))
        assertTrue(Planner.ahead(learner(Nudges(), 0), now, { 5 }).isEmpty(), "nothing when all are off")
    }

    @Test fun aheadLeavesOutTodayOncePractised() {
        val morning = monday.atTime(8, 0)
        val before = Planner.ahead(learner(usual, 1, 2), morning, { 5 })
        assertEquals(0, before.daysOf(Nudge.PRACTICE).first()); assertEquals(listOf(0), before.daysOf(Nudge.STREAK), "the run is over by tomorrow")
        // Nothing is left to practise today, but tomorrow there is.
        val after = Planner.ahead(learner(usual, 0, 1, 2), morning, { if (it == monday) 0 else 5 })
        assertEquals(1, after.daysOf(Nudge.PRACTICE).first()); assertEquals(listOf(1), after.daysOf(Nudge.STREAK))
    }

    @Test fun aheadKeepsToDaysAndQuietHours() {
        val n = usual.copy(practice = 16 * 60, days = setOf(1, 3, 4), from = 10, to = 19)
        val plan = Planner.ahead(learner(n, 0, 4, 5), monday.atTime(0, 0), { 5 })
        assertEquals(Nudge.entries.toSet(), plan.map { it.kind }.toSet())
        for ((kind, at) in plan) {
            if (kind != Nudge.WEEKLY) assertTrue(at.date.dayOfWeek.isoDayNumber in n.days, "$kind on $at")
            if (kind != Nudge.PRACTICE) assertTrue(at.hour in 10 until 19, "$kind at $at")
        }
        assertEquals(listOf(2), plan.daysOf(Nudge.STREAK), "a day off keeps the run")
    }

    @Test fun aheadThinsOutForSomeoneWhoStaysAway() {
        val plan = Planner.ahead(learner(usual, 0), monday.atTime(21, 0), { 5 })
        assertEquals(listOf(1, 2, 3, 6, 9, 12, 14, 21, 28), plan.daysOf(Nudge.PRACTICE).filter { it <= 30 })
        assertEquals(listOf(1, 2, 3), plan.daysOf(Nudge.PHRASE)); assertEquals(listOf(1, 2, 3), plan.daysOf(Nudge.MESSAGE))
        assertEquals(listOf(6), plan.daysOf(Nudge.WEEKLY), "no look back on a week without practice")
        val never = Planner.ahead(learner(usual), monday.atTime(21, 0), { 5 })
        assertEquals(listOf(1, 2, 3, 6, 9), never.daysOf(Nudge.PRACTICE).take(5), "counted from today for someone who never practised")
        assertTrue(Planner.ahead(learner(usual, 0), monday.atTime(21, 0), { 0 }).none { it.kind == Nudge.PRACTICE || it.kind == Nudge.PHRASE }, "no cards, no reminder")
    }

    @Test fun daysOffKeepTheRun() {
        var today = monday.toEpochDays()
        val s = Store(null, { today }) {}
        s.update { it.copy(nudges = usual.copy(days = (1..5).toSet())) }
        listOf(3L, 4L, 5L).forEach { s.days[monday.toEpochDays() - it] = DayLog(reviews = 5) }   // Friday, Thursday, Wednesday
        assertEquals(3, s.streak()); today += 1; assertEquals(0, s.streak(), "Monday was missed")
    }

    @Test fun settingsSurviveBackupsOldAndNew() {
        val n = usual.copy(practice = 7 * 60 + 30, days = setOf(1, 3), phrases = 4, from = 8, to = 20)
        set(n); val copy = Store(null) {}; copy.restore(store.export()); assertEquals(n, copy.settings.nudges)
        val o = Json.parseToJsonElement(store.export()).jsonObject
        val old = JsonObject(o + ("settings" to JsonObject(o.getValue("settings").jsonObject - "nudges" + ("hour" to JsonPrimitive(21))))).toString()
        copy.restore(old); assertEquals(Nudges(practice = 21 * 60), copy.settings.nudges)
    }

    @Test fun whatWasTooLongIsRemembered() {
        fun clip(seconds: Float) = Clip("c", 0, "", "", "", seconds, emptyList(), emptyList(), emptyList(), emptyList())
        val none = Float.MAX_VALUE
        assertEquals(none, Ladder.limit(none, Felt.RIGHT, clip(40f), true)); assertEquals(none, Ladder.limit(none, Felt.HARD, clip(40f), false), "its words may have been the trouble")
        val top = Ladder.limit(none, Felt.HARD, clip(60f), true); assertEquals(54f, top, 0.01f)
        assertEquals(top, Ladder.limit(top, Felt.HARD, clip(90f), true)); assertEquals(top, Ladder.limit(top, null, clip(30f), true))
        assertTrue(Ladder.limit(top, Felt.RIGHT, clip(20f), true) in top + 0.1f..top + 2f); assertTrue(Ladder.limit(top, Felt.RIGHT, clip(80f), true) > 80f)
        assertEquals(20f, Ladder.limit(none, Felt.HARD, clip(9f), true))
        assertFalse(Aim(50f, most = 51f).suits(clip(60f))); assertTrue(Aim(50f).suits(clip(60f)))
    }
}
