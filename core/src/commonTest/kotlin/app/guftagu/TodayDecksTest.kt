package app.guftagu

import kotlin.test.*

class TodayDecksTest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun todayHasNoDefaultUnitCauseAndRecallInterleavesDecksByPhase() {
        val s = Store(null, { 100L }) {}
        s.update { it.withPhase(3).withSpectrum(2) }
        s.days[99L] = DayLog(reviews = 1, seconds = 600)
        val agenda = Guide.today(content, emptyList(), s)
        assertTrue(agenda.items.none { it.cause == Cause.UNIT }, "Today without explicit unit must not emit Cause.UNIT: $agenda")

        val phrases = Queue.newPhrases(content, emptyMap(), emptySet(), unit = "", phase = 3, spectrum = 2)
        assertTrue(phrases.isNotEmpty())
        assertTrue(phrases.take(10).map { it.deck }.toSet().size >= 4, "Expected cross-deck interleaving: ${phrases.take(10).map { it.deck }}")
    }
}
