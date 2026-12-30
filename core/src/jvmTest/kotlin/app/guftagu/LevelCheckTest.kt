package app.guftagu

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LevelCheckTest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun bothChecksHaveTenRoundsWithTheAnswerAmongFour() {
        for ((level, speaks) in listOf(1 to true, 1 to false, 2 to true)) {
            val rounds = LevelCheck.rounds(content, level, speaks, Random(1))
            assertEquals(LevelCheck.ROUNDS, rounds.size, "level $level")
            rounds.forEach { assertTrue(it.answer in it.pictures); assertEquals(it.pictures.size, it.pictures.toSet().size); assertTrue(it.word != null || it.clip != null && it.to > it.from) }
        }
        // A phone with no voice is asked with pages read by a person.
        assertTrue(LevelCheck.rounds(content, 1, false, Random(1)).all { it.clip != null })
        assertTrue(LevelCheck.passed(8, 10)); assertFalse(LevelCheck.passed(7, 10))
    }

    @Test fun theSecondLevelWaitsForTwentyHoursOfListening() {
        var day = 20000L
        val store = Store(null, { day }) {}
        store.update { it.withPhase(1, pinned = false) }
        content.books.forEach { store.finish("book:${it.id}") }
        repeat(PhaseEngine.FIRST_DAYS) { content.watch.filter { Curriculum.watchPhase(it, content.metadata) == 1 }.take(1).forEach { store.watched(it) }; day++ }
        content.watch.take(12).forEach { store.finish("watch:${it.video}") }
        assertFalse(PhaseEngine.readyForNext(content, emptyList(), store))
        store.addListening(PhaseEngine.FIRST_LISTENING)
        assertTrue(PhaseEngine.readyForNext(content, emptyList(), store))
    }

    @Test fun watchingAgainOnAnotherDayIsListeningToo() {
        var day = 20000L
        val store = Store(null, { day }) {}
        val video = content.watch.first()
        store.watched(video); store.watched(video)
        assertEquals(video.minutes * 60, PhaseEngine.listening(content, store))
        day++
        store.watched(video)
        assertEquals(2 * video.minutes * 60, PhaseEngine.listening(content, store))
    }
}
