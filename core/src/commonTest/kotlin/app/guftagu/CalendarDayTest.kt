package app.guftagu

import kotlinx.datetime.*
import kotlin.test.*

class CalendarDayTest {
    @Test fun itAgreesWithTheLibraryThePhonesUse() {
        for (e in (-40_000L..80_000L step 7) + (19_700L..21_200L)) {
            val d = LocalDate.fromEpochDays(e); val c = CalendarDay.of(e)
            assertEquals(CalendarDay(d.year, d.month.number, d.day), c); assertEquals(e, c.epoch); assertEquals(d.dayOfWeek.isoDayNumber, isoWeekday(e))
            assertEquals(LocalDate(d.year, d.month, 1).let { it.daysUntil(it.plus(1, DateTimeUnit.MONTH)) }, c.monthLength)
        }
    }

    @Test fun theDeviceKnowsTheDayAndTheTime() { assertTrue(deviceDay() in 20_000L..100_000L); assertTrue(deviceMinute() in 0..1439) }
}
