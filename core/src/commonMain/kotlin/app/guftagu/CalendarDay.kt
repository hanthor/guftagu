package app.guftagu

/** Days since 1 January 1970, where the learner is. */
expect fun deviceDay(): Long
/** Minutes since midnight, where the learner is. */
expect fun deviceMinute(): Int

/** The weekday of [day], in days since 1970: 1 is Monday and 7 is Sunday. */
fun isoWeekday(day: Long): Int = (day + 3).mod(7) + 1

/**
 * A date, for what the web version uses too: kotlinx-datetime brings a second date library along there, which is 66 KB more for everyone to fetch.
 * What only the phones do, such as planning notifications, goes on using kotlinx-datetime.
 */
data class CalendarDay(val year: Int, val month: Int, val day: Int) {
    /** In days since 1970. Counted in years from March on, so that a leap day is a year's last. */
    val epoch: Long get() {
        val y = if (month > 2) year else year - 1; val era = y.floorDiv(400); val of = y - era * 400
        return era * 146_097L + of * 365 + of / 4 - of / 100 + (153 * ((month + 9) % 12) + 2) / 5 + day - 1 - 719_468
    }
    val monthLength get() = when (month) { 2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28; 4, 6, 9, 11 -> 30; else -> 31 }

    companion object {
        fun of(epoch: Long): CalendarDay {
            val z = epoch + 719_468; val era = z.floorDiv(146_097L); val at = (z - era * 146_097).toInt()
            val of = (at - at / 1460 + at / 36_524 - at / 146_096) / 365; val n = at - (365 * of + of / 4 - of / 100); val m = (5 * n + 2) / 153; val month = (m + 2) % 12 + 1
            return CalendarDay((of + era * 400).toInt() + if (month <= 2) 1 else 0, month, n - (153 * m + 2) / 5 + 1)
        }
    }
}
