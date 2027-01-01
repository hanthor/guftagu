package app.guftagu

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import platform.Foundation.*
import platform.UserNotifications.*
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** Handing the plan to an iPhone. Tests have no app around them, so a stand-in takes the place of the phone's notification centre. */
class RemindersIosTest {
    private class Pretend : NoticeCentre {
        val waiting = linkedMapOf<String, UNNotificationRequest>()
        val delivered = mutableSetOf<String>()
        /** What the phrase cards among [delivered] show. */
        val cards = mutableMapOf<String, UNNotificationContent>()
        /** Every set of buttons there has been, the newest last. */
        val buttons = mutableListOf<List<UNNotificationCategory>>()
        private var ready = false
        override fun register(categories: List<UNNotificationCategory>) { buttons += categories; ready = true }
        override fun clearWaiting() = waiting.clear()
        override fun add(request: UNNotificationRequest) { assertTrue(ready, "buttons come first"); waiting[request.identifier] = request }
        override fun clearDelivered(outdated: (id: String, category: String?, card: String?) -> Boolean) {
            ready = false
            delivered.removeAll { id -> val (category, card) = cards[id]?.let(PhraseNotice::read) ?: (null to null); outdated(id, category, card) }
        }
        fun show(id: String, content: UNNotificationContent) { delivered += id; cards[id] = content }
    }

    private val content = Content { testFiles.getValue(it) }
    private val words = Words(testFiles.getValue("urdu.txt"))
    private val monday = LocalDate(2026, 1, 5)
    private val morning = monday.atTime(8, 0)
    private var today = monday.toEpochDays()
    private val store = Store(null, { today }) {}.also { s ->
        s.update { it.copy(nudges = Nudges.ON) }; for (ago in 1..2) s.days[s.day() - ago] = DayLog(reviews = 10)
    }
    private val centre = Pretend()
    private val reminders = Reminders(content, store, words, { calendar(NSCalendarIdentifierGregorian) }) { centre }
    private fun calendar(id: String?) = NSCalendar.calendarWithIdentifier(id!!)!!
    private fun plan() = Notices.ahead(content, store, Tongue(words, false, true), morning)
    private val practice = Notices.id(Nudge.PRACTICE, monday)
    private val streak = Notices.id(Nudge.STREAK, monday)

    @Test fun thePlanIsAddedAndAskingAgainChangesNothing() {
        repeat(2) {
            reminders.replan(morning)
            assertEquals(plan().map { listOf(it.id, it.title, it.body) }, centre.waiting.values.map { listOf(it.identifier, it.content.title, it.content.body) })
        }
        assertTrue(practice in centre.waiting && streak in centre.waiting)
    }

    @Test fun onlyTheKindsTheAppHandlesAreSet() {
        store.update { it.copy(nudges = Nudges.ON.copy(phrases = 4)) }
        val handled = setOf(Nudge.PRACTICE, Nudge.STREAK, Nudge.WEEKLY)
        val some = Reminders(content, store, words, { calendar(NSCalendarIdentifierGregorian) }, kinds = handled) { centre }
        some.replan(morning)
        assertTrue(centre.waiting.isNotEmpty() && centre.waiting.keys.none { it.startsWith("PHRASE/") }, "a restored backup with phrase cards on")
        reminders.replan(morning)
        assertTrue(centre.waiting.keys.any { it.startsWith("PHRASE/") }, "the default still has them")
    }

    @Test fun turningRemindersOffClearsEverything() {
        reminders.replan(morning)
        assertTrue(centre.waiting.isNotEmpty())
        store.update { it.copy(nudges = Nudges()) }
        reminders.replan(morning)
        assertTrue(centre.waiting.isEmpty())
    }

    @Test fun aNewPlanAfterPractisingLeavesNothingOfTheOld() {
        reminders.replan(morning)
        val weekly = Notices.id(Nudge.WEEKLY, monday)
        centre.delivered += listOf(practice, streak, weekly)
        reminders.replan(morning); assertEquals(setOf(practice, streak, weekly), centre.delivered, "still true before practising")
        PhraseCards.waiting(content, store).forEach { store.grade(it, Grade.GOOD) }
        reminders.replan(morning)
        assertEquals(plan().map { it.id }, centre.waiting.keys.toList())
        assertFalse(practice in centre.waiting || streak in centre.waiting)
        assertEquals(setOf(weekly), centre.delivered)
    }

    private val t get() = store.settings.let { Tongue(words, it.urduOnly, it.appInHi) }
    private val phrase = Notices.id(Nudge.PHRASE, monday)
    private val yesterday = Notices.id(Nudge.PHRASE, monday.minus(1, DateTimeUnit.DAY))
    private fun waiting() = PhraseCards.waiting(content, store)
    private fun content(c: Card, revealed: Boolean = false) = PhraseNotice.card(c, store.settings, t, revealed)
    /** Marks a card in its notification, which then says what comes next. */
    private fun mark(id: String): UNMutableNotificationContent? =
        PhraseNotice.next(centre.cards.getValue(id).userInfo, PhraseNotice.action(Grade.GOOD), content, store, t)?.also { centre.show(id, it) }

    @Test fun aPlannedCardHasItsButtonsKeyAndPicture() {
        store.update { it.copy(newPerDay = 0, nudges = Nudges.ON.copy(phrases = 4)) }
        store.memory["t01:P"] = Memory(5.0, 5.0, today - 1, today); store.memory["t02:L"] = Memory(5.0, 5.0, today - 1, today)
        val drawn = mutableListOf<String>()
        Reminders(content, store, words, { calendar(NSCalendarIdentifierGregorian) }, { drawn += it; null }) { centre }.replan(morning)
        val cards = plan().mapNotNull { it.card }
        assertEquals(setOf(Mode.LISTEN, Mode.SPEAK), cards.map { it.mode }.toSet())
        for (n in plan()) assertEquals(n.card?.let { (if (it.mode == Mode.LISTEN) PhraseNotice.LISTEN else PhraseNotice.SPEAK) to it.key },
            PhraseNotice.read(centre.waiting.getValue(n.id).content).takeIf { (category, card) -> !category.isNullOrEmpty() || card != null }?.let { (category, card) -> category to card }, n.id)
        assertEquals(cards.filter { it.mode == Mode.LISTEN }.map { it.phrase.line.forSpeaker(false).ur }, drawn, "a speaking card's line may not show")
    }

    @Test fun theButtonsAreSetEveryTimeInTheAppsLanguage() {
        fun List<UNNotificationCategory>.labels() = associate { c -> c.identifier to c.actions.map { (it as UNNotificationAction).title } }
        reminders.replan(morning); reminders.replan(morning)
        store.update { it.copy(urduOnly = true, readsUr = true) }; reminders.replan(morning)
        store.update { it.copy(nudges = Nudges()) }; reminders.replan(morning)
        val (first, second, urdu, off) = centre.buttons.map { it.labels() }
        assertEquals(setOf(PhraseNotice.LISTEN, PhraseNotice.SPEAK, PhraseNotice.REVEALED, PhraseNotice.MARKED, LineNotice.CATEGORY), first.keys)
        assertEquals(first, second); assertNotEquals(first, urdu); assertEquals(urdu, off, "also with no reminders on")
        assertEquals((PhraseNotice.categories(t) + LineNotice.category(t)).labels(), urdu)
        assertEquals(4, centre.buttons.size)
    }

    @Test fun aCardAnsweredInTheAppIsTakenAway() {
        val (answered, other) = waiting()
        for (revealed in listOf(false, true)) {
            centre.show(phrase, content(answered, revealed)); centre.show(yesterday, content(other, revealed))
            reminders.replan(morning)
            if (!revealed) { assertEquals(setOf(phrase, yesterday), centre.delivered, "both still wait"); store.grade(answered, Grade.GOOD); reminders.replan(morning) }
            assertEquals(setOf(yesterday), centre.delivered)
        }
    }

    @Test fun aCardJustMarkedStaysForTheDay() {
        val (first, second) = waiting()
        centre.show(phrase, content(first, true)); centre.show(yesterday, content(second, true))
        assertNotNull(mark(phrase)); assertNotNull(mark(yesterday)); reminders.replan(morning)
        assertEquals(setOf(phrase, yesterday), centre.delivered, "the learner is still reading when it comes back")
        today++; reminders.replan(monday.plus(1, DateTimeUnit.DAY).atTime(8, 0))
        assertTrue(centre.delivered.isEmpty())
    }

    @Test fun theLastCardMarkedStaysThoughItHasNoButtons() {
        store.update { it.copy(newPerDay = 1) }
        centre.show(phrase, content(waiting().single(), true)); val marked = assertNotNull(mark(phrase))
        assertNotEquals(PhraseNotice.MARKED, PhraseNotice.read(marked).first)
        reminders.replan(morning); assertEquals(setOf(phrase), centre.delivered)
    }

    @Test fun aMarkCountsOnceAndTheCardIsNotSentAgainToday() {
        fun todays() = plan().filter { it.at.date == monday }.mapNotNull { it.card?.key }
        val key = todays().first()
        centre.show(phrase, content(waiting().first { it.key == key }, true))
        assertNotNull(mark(phrase)); val memory = store.memory[key]
        assertNull(mark(phrase)); assertEquals(1, store.log().reviews); assertEquals(memory, store.memory[key])
        reminders.replan(morning)
        val sent = centre.waiting.filterKeys { it.startsWith("PHRASE/$monday/") }.values.map { PhraseNotice.read(it.content).second }
        assertEquals(2, sent.size); assertFalse(key in sent)
    }

    @Test fun noticesOfEarlierDaysAreTakenAway() {
        val old = listOf(Nudge.PRACTICE, Nudge.STREAK).flatMap { kind -> listOf(1, 2, 14).map { Notices.id(kind, monday.minus(it, DateTimeUnit.DAY)) } }
        val sunday = Notices.id(Nudge.WEEKLY, monday.minus(1, DateTimeUnit.DAY))
        centre.delivered += old + Notices.id(Nudge.WEEKLY, monday.minus(8, DateTimeUnit.DAY)) + sunday + practice + "another"
        reminders.replan(morning)
        assertEquals(setOf(sunday, practice, "another"), centre.delivered, "today isn't practised yet")
        centre.delivered += old; store.finish("talk:mehmaan"); reminders.replan(morning)
        assertEquals(setOf(sunday, "another"), centre.delivered)
    }

    @Test fun turningRemindersOffLeavesNoneWaiting() {
        reminders.replan(morning); store.update { it.copy(nudges = Nudges()) }
        reminders.replan(morning); assertTrue(centre.waiting.isEmpty())
    }

    @Test fun theTriggerFollowsTheLearnersClock() {
        reminders.replan(morning)
        for (n in plan()) {
            val trigger = centre.waiting.getValue(n.id).trigger as UNCalendarNotificationTrigger
            assertFalse(trigger.repeats)
            trigger.dateComponents.run {
                assertEquals(listOf(n.at.year, n.at.date.month.number, n.at.date.day, n.at.hour, n.at.minute).map { it.toLong() }, listOf(year, month, day, hour, minute))
                assertEquals(NSDateComponentUndefined, second); assertNull(timeZone); assertNull(calendar)
            }
        }
    }

    @Test fun theDateIsCountedInThePhonesCalendar() {
        val dates = mapOf(NSCalendarIdentifierBuddhist to listOf(2569, 1, 5), NSCalendarIdentifierIslamicCivil to listOf(1447, 7, 16),
            NSCalendarIdentifierRepublicOfChina to listOf(115, 1, 5), NSCalendarIdentifierJapanese to listOf(8, 1, 5))
        for ((id, date) in dates) {
            Reminders(content, store, words, { calendar(id) }) { centre }.replan(morning)
            (centre.waiting.getValue(practice).trigger as UNCalendarNotificationTrigger).dateComponents.run {
                assertEquals((date + listOf(18, 0)).map { it.toLong() }, listOf(year, month, day, hour, minute), id)
                assertNull(timeZone); assertNull(calendar)
            }
        }
    }

    /** Read back in the same calendar, the parts give the planned time on the clock of wherever the learner is. */
    @OptIn(ExperimentalTime::class)
    @Test fun thePartsGiveThePlannedTimeWhereverTheLearnerIs() {
        val ids = listOf(NSCalendarIdentifierGregorian, NSCalendarIdentifierBuddhist, NSCalendarIdentifierIslamicCivil, NSCalendarIdentifierIslamicUmmAlQura,
            NSCalendarIdentifierRepublicOfChina, NSCalendarIdentifierJapanese, NSCalendarIdentifierPersian, NSCalendarIdentifierHebrew)
        for (id in ids) for (zone in listOf("Asia/Karachi", "America/New_York")) {
            val there = calendar(id).also { it.timeZone = NSTimeZone.timeZoneWithName(zone)!! }
            for (days in 0..400 step 5) {
                val at = monday.plus(days, DateTimeUnit.DAY).atTime(18, 30)
                assertEquals(at.toInstant(TimeZone.of(zone)).epochSeconds.toDouble(), there.dateFromComponents(there.parts(at))?.timeIntervalSince1970, "$id $zone $at")
            }
        }
    }

    /** What iOS itself makes of the triggers, in the calendar and time zone this phone is set to. */
    @OptIn(ExperimentalTime::class)
    @Test fun thisPhoneWouldShowThemAtThePlannedTimes() {
        val here = TimeZone.currentSystemDefault()
        val now = Clock.System.now().toLocalDateTime(here)
        val store = Store(null, { now.date.toEpochDays() }) {}.also { s -> s.update { it.copy(nudges = Nudges.ON) }; s.days[s.day()] = DayLog(reviews = 10) }
        Reminders(content, store, words) { centre }.replan(now)
        val plan = Notices.ahead(content, store, Tongue(words, false, true), now).filter { it.at.date > now.date }
        assertTrue(plan.isNotEmpty())
        for (n in plan) assertEquals(n.at.toInstant(here).epochSeconds.toDouble(), (centre.waiting.getValue(n.id).trigger as UNCalendarNotificationTrigger).nextTriggerDate()?.timeIntervalSince1970, n.id)
    }

    @Test fun thePhonesOwnCentreIsNotAskedForUntilAPlanIsMade() {
        var asked = 0
        val r = Reminders(content, store, words, centre = { asked++; centre })
        assertEquals(0, asked); repeat(2) { r.replan(morning) }; assertEquals(1, asked)
    }
}
