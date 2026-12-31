package app.guftagu

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.atTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlin.test.*

/** The coming notifications, worded in advance for a phone that can't decide at the last moment. */
class NoticesTest {
    private val content = Content { testFiles.getValue(it) }
    private val words = Words(testFiles.getValue("urdu.txt"))
    private val monday = LocalDate(2026, 1, 5)
    private val today = monday.toEpochDays()
    private val morning = monday.atTime(8, 0)
    private val night = monday.atTime(21, 0)

    /** A learner on [monday], who practised on the days given as days [ago]. */
    private fun learner(vararg ago: Int, n: Nudges = Nudges.ON) = Store(null, { today }) {}.also { s ->
        s.update { it.copy(nudges = n) }; ago.forEach { s.days[today - it] = DayLog(reviews = 10, passed = 8, fresh = 3, seconds = 600) }
    }
    private fun ahead(s: Store, now: LocalDateTime = morning, limit: Int = 64) =
        Notices.ahead(content, s, s.settings.let { Tongue(words, it.urduOnly, it.appInHi) }, now, limit)
    private fun date(day: Int) = monday.plus(day, DateTimeUnit.DAY)
    /** The days from now, 0 for today, with a notice of [kind]. */
    private fun List<Notice>.daysOf(kind: Nudge) = filter { it.kind == kind }.map { (it.at.date.toEpochDays() - today).toInt() }
    private fun List<Notice>.on(day: Int, kind: Nudge) = single { it.kind == kind && it.at.date == date(day) }

    @Test fun practisingRemovesTodaysButKeepsTomorrows() {
        val s = learner(1, 2)
        val before = ahead(s)
        assertEquals(0, before.daysOf(Nudge.PRACTICE).first()); assertEquals(listOf(0), before.daysOf(Nudge.STREAK))
        PhraseCards.waiting(content, s).forEach { s.grade(it, Grade.GOOD) }
        val after = ahead(s)
        assertEquals(1, after.daysOf(Nudge.PRACTICE).first()); assertEquals(listOf(1), after.daysOf(Nudge.STREAK))
    }

    @Test fun daysOffAndQuietHoursHold() {
        val n = Nudges.ON.copy(practice = 16 * 60, days = setOf(1, 3, 4), from = 10, to = 19)
        val plan = ahead(learner(0, 4, 5, n = n), monday.atTime(0, 0))
        assertEquals(Notices.KINDS, plan.map { it.kind }.toSet())
        for (p in plan) {
            if (p.kind != Nudge.WEEKLY) assertTrue(p.at.date.dayOfWeek.isoDayNumber in n.days, "$p")
            assertTrue(p.at.hour in 10 until 19, "$p")
        }
    }

    @Test fun thinsOutForSomeoneWhoStaysAway() {
        val plan = ahead(learner(0), night)
        assertEquals(listOf(1, 2, 3, 6, 9, 12, 14, 21, 28), plan.daysOf(Nudge.PRACTICE).filter { it <= 30 })
        assertEquals(listOf(6), plan.daysOf(Nudge.WEEKLY))
        assertTrue(ahead(learner(0, n = Nudges()), night).isEmpty(), "nothing when all are off")
    }

    @Test fun onlyTheKindsAskedForAreSet() {
        val busy = learner(0, 1, n = Nudges.ON.copy(phrases = 6))
        val wanted = setOf(Nudge.PRACTICE, Nudge.STREAK, Nudge.WEEKLY)
        val plan = Notices.ahead(content, busy, busy.settings.let { Tongue(words, it.urduOnly, it.appInHi) }, morning, kinds = wanted)
        assertTrue(Nudge.PHRASE in ahead(busy).map { it.kind })
        assertEquals(wanted, plan.map { it.kind }.toSet())
        // What was left out takes none of the places.
        val others = ahead(busy).filter { it.kind in wanted }
        assertEquals(others.map { it.id }, plan.take(others.size).map { it.id })
    }

    @Test fun messagesTakeNoPlaces() {
        val busy = learner(0, 1, n = Nudges.ON.copy(phrases = 6))
        val plan = ahead(busy)
        assertTrue(plan.all { it.kind in Notices.KINDS }); assertFalse(Nudge.MESSAGE in Notices.KINDS); assertEquals(64, plan.size)
        assertEquals(ahead(learner(0, 1, n = Nudges.ON.copy(phrases = 6, message = false))), plan)
        assertEquals(plan.take(5), ahead(busy, limit = 5))
        assertEquals(64, Planner.ahead(busy, morning, { 5 }).size, "all kinds together would fill the places")
        assertTrue(Planner.ahead(busy, morning, { 5 }).last().at < plan.last().at)
    }

    /** Someone who takes no new phrases and has a listening and a speaking card due. */
    private fun bothSides(n: Nudges = Nudges.ON.copy(phrases = 4)) = learner(1, n = n).also { s ->
        s.update { it.copy(newPerDay = 0) }
        s.memory["t01:P"] = Memory(5.0, 5.0, today - 1, today); s.memory["t02:L"] = Memory(5.0, 5.0, today - 1, today)
    }
    private fun List<Notice>.phrases() = filter { it.kind == Nudge.PHRASE }

    @Test fun phraseCardsComeAtTheirTimesAndWaitOnTheirDay() {
        val n = Nudges.ON.copy(phrases = 4)
        for (s in listOf(learner(0, 1, n = n), bothSides(n))) {
            val plan = ahead(s).phrases()
            val away = if (s.log(today).active) 0 else 1
            // Every day until the learner has been away for four.
            val times = (0 until 4 - away).flatMap { d -> Planner.slots(Nudge.PHRASE, n, date(d)).map { date(d).atTime(it / 60, it % 60) } }
            assertEquals(times.filter { it > morning }, plan.map { it.at })
            for (p in plan) {
                val waiting = PhraseCards.waiting(content, s, p.at.date.toEpochDays())
                assertEquals(waiting[p.at.hour % waiting.size], p.card, "the card Android would show")
            }
        }
        assertEquals(setOf(Mode.LISTEN, Mode.SPEAK), ahead(bothSides()).phrases().map { it.card!!.mode }.toSet())
        assertTrue(ahead(learner(0, 1)).all { (it.card != null) == (it.kind == Nudge.PHRASE) })
    }

    @Test fun noPhraseCardWithoutAReason() {
        assertTrue(ahead(learner(0, 1, n = Nudges.ON.copy(phrases = 0))).phrases().isEmpty(), "phrases are off")
        assertEquals(listOf(1, 1, 2, 2), ahead(oneCard(1)).daysOf(Nudge.PHRASE), "none waits today")
        assertTrue(ahead(oneCard(10)).phrases().isEmpty(), "by then they have been away too long")
        assertTrue(ahead(oneCard(1).also { it.memory.clear() }).phrases().isEmpty(), "none ever waits")
        assertTrue(ahead(learner(4)).phrases().isEmpty(), "away for four days")
        assertEquals(listOf(0, 0), ahead(learner(3)).daysOf(Nudge.PHRASE))
    }

    @Test fun aPhraseCardSaysNothingOfItsAnswer() {
        for (set in listOf(Settings(), Settings(urduOnly = true, readsHi = true), Settings(urduOnly = true, readsUr = true))) {
            val s = bothSides(); s.update { set.copy(newPerDay = 0, nudges = it.nudges) }
            val plan = ahead(s).phrases()
            assertTrue(plan.any { it.card!!.mode == Mode.SPEAK })
            for (p in plan) {
                val note = PhraseNote.of(p.card!!, s.settings, Tongue(words, s.settings.urduOnly, s.settings.appInHi), false)
                assertEquals(note.title to note.expanded, p.title to p.body)
                if (p.card!!.mode == Mode.SPEAK) p.card!!.phrase.line.forSpeaker(false).run { for (script in listOf(ur, hi, ro)) assertFalse(script in p.title + p.body, "$p") }
            }
        }
    }

    @Test fun wordingIsTrueOnTheDayItAppears() {
        val plan = ahead(learner(0, 1, 2), night)
        plan.on(1, Nudge.PRACTICE).run { assertEquals("3 days in a row. Ready for today?", title); assertEquals("A little every day is enough.", body); assertEquals(date(1).atTime(18, 0), at) }
        assertEquals("Time for a little guftagu", plan.on(2, Nudge.PRACTICE).title, "the run is over by then")
        assertEquals("Time for a little guftagu", plan.on(3, Nudge.PRACTICE).title)
        assertEquals("Good to see you. Shall we start gently?", plan.on(6, Nudge.PRACTICE).title)
        plan.on(1, Nudge.STREAK).run { assertEquals("3 days in a row", title); assertEquals("One phrase is enough to keep it going.", body) }
        // Of the three days practised, only Monday is in the week that ends on Sunday.
        plan.on(6, Nudge.WEEKLY).run { assertEquals("Your week of practice", title); assertEquals("1 days, 10 min\n3 new phrases met\nRemembered at review: 80%", body) }
        assertEquals("Time for a little guftagu", ahead(learner(), night).on(6, Nudge.PRACTICE).title, "someone who never practised isn't welcomed back")
    }

    @Test fun aWeekWithoutReviewsHasNoShareRemembered() {
        val s = learner(); s.finish("talk:mehmaan")
        assertEquals("1 days, 0 min\n0 new phrases met", ahead(s).on(6, Nudge.WEEKLY).body)
    }

    /** Someone who takes no new phrases and has one card, seen on both sides, due in [days]. */
    private fun oneCard(days: Int) = learner(1).also { s ->
        s.update { it.copy(newPerDay = 0) }
        for (side in listOf("L", "P")) s.memory["t01:$side"] = Memory(5.0, 5.0, today - 1, today + days)
    }

    @Test fun remindsOnlyOnceCardsWait() {
        assertEquals(1, ahead(oneCard(1)).daysOf(Nudge.PRACTICE).first(), "none today, some tomorrow")
        assertEquals(0, ahead(oneCard(0)).daysOf(Nudge.PRACTICE).first())
        assertEquals(11, ahead(oneCard(10)).daysOf(Nudge.PRACTICE).first(), "12 days away")
        val none = oneCard(1); none.memory.clear()
        assertTrue(ahead(none).daysOf(Nudge.PRACTICE).isEmpty())
        val word = Kept(Line("لفظ", "लफ़्ज़", "lafz", "word"), Line("لفظ", "लफ़्ज़", "lafz", "word"), today - 3)
        none.keep(word); none.memory[word.card] = Memory(5.0, 5.0, today - 1, today)
        assertEquals(1, PhraseCards.all(content, none).size)
        assertTrue(ahead(none).daysOf(Nudge.PRACTICE).isEmpty(), "a kept word can't be answered in a notification")
    }

    @Test fun idsStayTheSameFromPlanToPlan() {
        val s = learner(1, 2)
        val first = ahead(s); val later = ahead(s, monday.atTime(19, 0))
        assertEquals(first.size, first.map { it.id }.toSet().size)
        assertEquals(first.filter { it.at > monday.atTime(19, 0) }, later)
        assertEquals(Notices.id(Nudge.PRACTICE, monday), first.on(0, Nudge.PRACTICE).id)
        assertEquals(Notices.id(Nudge.STREAK, monday), first.on(0, Nudge.STREAK).id)
        assertEquals(4, listOf(Notices.id(Nudge.PHRASE, monday), Notices.id(Nudge.PHRASE, monday, 1), Notices.id(Nudge.PHRASE, date(1)), Notices.id(Nudge.MESSAGE, monday)).toSet().size)
    }

    @Test fun shownNoticesGoOnceOutdated() {
        fun gone(kind: Nudge, day: Int, practised: Boolean) = Notices.outdated(Notices.id(kind, date(day)), monday, practised)
        for (kind in listOf(Nudge.PRACTICE, Nudge.STREAK)) {
            assertFalse(gone(kind, 0, false), "$kind is still true before practising"); assertTrue(gone(kind, 0, true))
            for (day in listOf(-1, -5, -400)) for (practised in listOf(false, true)) assertTrue(gone(kind, day, practised), "$kind of day $day")
        }
        for (practised in listOf(false, true)) {
            for (day in listOf(0, -1, -7)) assertFalse(gone(Nudge.WEEKLY, day, practised), "no newer week yet on day $day")
            assertTrue(gone(Nudge.WEEKLY, -8, practised), "another week has ended since")
            // Whether a card still to be answered is out of date depends on whether it waits; this is for one already marked.
            assertFalse(gone(Nudge.PHRASE, 0, practised)); assertTrue(gone(Nudge.PHRASE, -1, practised))
            for (id in listOf("", "pack", "PRACTICE", "PRACTICE/soon/0", "other/2026-01-01/0")) assertFalse(Notices.outdated(id, monday, practised), "not a notice of ours: $id")
        }
    }

    @Test fun noLatinLetterInUrduOnlyMode() {
        val latin = Regex("[A-Za-z]")
        for (script in listOf(Settings(urduOnly = true, readsHi = true), Settings(urduOnly = true, readsUr = true))) {
            val s = learner(0, 1, 2); s.update { script.copy(nudges = it.nudges) }
            val plan = ahead(s, night)
            assertEquals(Notices.KINDS, plan.map { it.kind }.toSet()); assertEquals(3, plan.filter { it.kind == Nudge.PRACTICE }.map { it.title }.toSet().size)
            plan.forEach { assertFalse(latin.containsMatchIn(it.title + it.body), "$it") }
            val letters = if (script.appInHi) '\u0900'..'\u097f' else '\u0621'..'\u06d3'
            plan.forEach { assertTrue(it.title.any { c -> c in letters } && it.body.any { c -> c in letters }, "$it") }
        }
    }
}
