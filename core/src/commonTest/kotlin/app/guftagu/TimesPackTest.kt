package app.guftagu

import kotlin.math.abs
import kotlin.test.*

class TimesPackTest {
    @Test fun roundTripsEmptyShortLongAndClamped() {
        assertEquals("", Times.pack(emptyList()))
        assertEquals(emptyList(), Times.read(""))

        val short = listOf(0f, 0.12f, 0.34f, 0.80f)
        val backShort = Times.read(Times.pack(short))
        assertEquals(short.size, backShort.size)
        short.zip(backShort).forEach { (want, got) ->
            assertTrue(abs(want - got) <= 0.011f, "want=$want got=$got")
        }

        // Gap > 2.5s forces '~' overflow chunks.
        val longGap = listOf(0.04f, 3.62f, 7.90f, 7.94f)
        val packedLong = Times.pack(longGap)
        assertTrue('~' in packedLong, "expected '~' overflow marker in $packedLong")
        val backLong = Times.read(packedLong)
        assertEquals(longGap.size, backLong.size)
        longGap.zip(backLong).forEach { (want, got) ->
            assertTrue(abs(want - got) <= 0.011f, "want=$want got=$got")
        }

        // Negative or non-monotonic times clamp safely to monotonic non-negative steps.
        val messy = listOf(-0.2f, 0.50f, 0.30f, 0.80f)
        val backMessy = Times.read(Times.pack(messy))
        assertEquals(listOf(0f, 0.50f, 0.50f, 0.80f).size, backMessy.size)
        assertTrue(backMessy[0] == 0f)
        assertTrue(backMessy[2] >= backMessy[1])
        assertTrue(abs(backMessy[3] - 0.80f) <= 0.011f)
    }
}
