package app.guftagu

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

/** A notification to set in advance, [at] a time on the learner's clock. A new plan gives the same nudge the same [id]. [card] is the one a phrase nudge asks. */
data class Notice(val id: String, val kind: Nudge, val at: LocalDateTime, val title: String, val body: String, val card: Card? = null)

/** Words the coming nudges, for a phone that has to be told in advance. What each says must still be true on its day if the learner doesn't practise until then. */
object Notices {
    /** The kinds that can be worded here. To add one, give it its [text]; a phrase card has its own. */
    val KINDS = setOf(Nudge.PRACTICE, Nudge.STREAK, Nudge.PHRASE, Nudge.WEEKLY)

    /** [n] tells apart those of a kind that comes more than once a day. */
    fun id(kind: Nudge, date: LocalDate, n: Int = 0) = "$kind/$date/$n"

    /**
     * Whether the notice with this [id], if the phone still shows it, is out of date [today]. Each day's has its own id, so a new one doesn't
     * replace the last. [practised] says whether they have practised today. Never true of an id that isn't from here.
     * A phrase card still to be answered is out of date once it no longer waits, which its id can't tell; for one already marked this holds.
     */
    fun outdated(id: String, today: LocalDate, practised: Boolean): Boolean {
        val (name, day) = id.split('/').takeIf { it.size == 3 } ?: return false
        val date = LocalDate.Formats.ISO.parseOrNull(day) ?: return false
        return when (KINDS.find { it.name == name }) {
            Nudge.PRACTICE, Nudge.STREAK -> date < today || practised && date == today
            Nudge.PHRASE -> date < today
            // A week's figures stay until the next week has ended.
            Nudge.WEEKLY -> date.toEpochDays() < today.toEpochDays() - 7
            else -> false
        }
    }

    /** The notices to come after [now], soonest first. An iPhone keeps at most 64 waiting. Only [kinds] are planned; others take none of the places. */
    fun ahead(content: Content, store: Store, t: Tongue, now: LocalDateTime, limit: Int = 64, kinds: Set<Nudge> = KINDS): List<Notice> {
        val today = now.date.toEpochDays()
        val lists = mutableMapOf<Long, List<Card>>()
        fun waiting(day: Long) = lists.getOrPut(day) { PhraseCards.waiting(content, store, day) }
        // Without practice, cards that wait on one day still wait on the next, so the first such day answers for all after it.
        // After tomorrow more can only turn up on a day when something falls due.
        val later by lazy {
            (listOf(today + 1) + store.memory.values.map { it.due }.filter { it > today + 1 }.distinct().sorted()).firstNotNullOfOrNull { day -> waiting(day).size.takeIf { it > 0 }?.let { day to it } }
        }
        fun ready(date: LocalDate): Int { val day = date.toEpochDays(); return if (day == today) waiting(day).size else later?.takeIf { day >= it.first }?.second ?: 0 }
        return Planner.ahead(store, now, ::ready, limit, kinds.intersect(KINDS)).mapNotNull { (kind, at) ->
            val day = at.date.toEpochDays()
            // Moves along through the day, as on Android.
            val card = if (kind == Nudge.PHRASE) waiting(day).let { it.getOrNull(at.hour % maxOf(it.size, 1)) } ?: return@mapNotNull null else null
            val (title, body) = if (card != null) PhraseNote.of(card, store.settings, t, false).let { it.title to it.expanded } else text(kind, store, t, day)
            // Counted among all the day's slots, so that a number doesn't change once an earlier one has passed.
            Notice(id(kind, at.date, Planner.slots(kind, store.settings.nudges, at.date).indexOf(at.hour * 60 + at.minute)), kind, at, title, body, card)
        }
    }

    /** The title and body for [day], worded as on Android but without the number of cards, which can't be known in advance. */
    private fun text(kind: Nudge, store: Store, t: Tongue, day: Long): Pair<String, String> = when (kind) {
        Nudge.PRACTICE -> {
            val away = store.days.filterValues { it.active }.keys.maxOrNull()?.let { day - it } ?: 0
            val streak = store.streak(day)
            (if (away >= 4) t.say("Good to see you. Shall we start gently?") else if (streak >= 2) t.say("%d days in a row. Ready for today?", streak) else t.say("Time for a little guftagu")) to
                t.say("Fifteen minutes today is plenty.")
        }
        Nudge.STREAK -> t.say("%d days in a row", store.streak(day)) to t.say("One phrase is enough to keep it going.")
        Nudge.WEEKLY -> {
            val week = (day - 6..day).map { store.log(it) }
            val reviews = week.sumOf { it.reviews }
            t.say("Your week of practice") to listOfNotNull(t.say("%d days, %d min", week.count { it.active }, week.sumOf { it.seconds } / 60), t.say("%d new phrases met", week.sumOf { it.fresh }),
                if (reviews > 0) t.say("Remembered at review") + ": ${week.sumOf { it.passed } * 100 / reviews}%" else null).joinToString("\n")
        }
        Nudge.PHRASE -> error("A phrase card has its own words, in PhraseNote")
        Nudge.MESSAGE -> error("$kind isn't among KINDS")
    }
}
