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

    private fun learner(phase: Int) = Store(null, { 20000L }) {}.apply { update { it.withPhase(phase) } }
    private fun call(id: String, seconds: Float = 60f) = content.clips.first { it.id == "mol" }.copy(id = id, seconds = seconds, questions = emptyList())

    @Test fun everyLevelButTheLastEndsWithItsOwnSign() {
        assertEquals(listOf(Sign.PICTURES), LevelCheck.signs(1)); assertEquals(listOf(Sign.PICTURES), LevelCheck.signs(2))
        assertEquals(listOf(Sign.STORY, Sign.RETELL), LevelCheck.signs(3))
        assertEquals(listOf(Sign.SPEAKERS), LevelCheck.signs(4)); assertEquals(listOf(Sign.SPEAKERS), LevelCheck.signs(5))
        for (level in 1..5) assertTrue(LevelCheck.possible(content, emptyList(), learner(level), level), "level $level")
        assertFalse(LevelCheck.possible(content, emptyList(), learner(6), 6))
        // Going over it is for the levels where they still need a little help.
        assertEquals(listOf(3, 4), (1..5).filter(LevelCheck::clarifies))
    }

    @Test fun nobodyWhoOnlyListensIsAskedToTell() {
        assertTrue(LevelCheck.tells(Settings().withPhase(3)))
        assertFalse(LevelCheck.tells(Settings().withPhase(3).copy(listenOnly = true)))
        assertFalse(LevelCheck.tells(Settings().withPhase(4).copy(speakPhase = 2)))
        assertEquals(listOf(Sign.STORY), LevelCheck.signs(3, tell = false))
    }

    @Test fun aStoryHasOneTellerAndTheOthersTwoSpeakers() {
        val story = LevelCheck.clip(content, listOf(call("call")), learner(3), 3)!!
        assertTrue(story.roles.size < 2 && story.questions.size > 1 && story.segments.size > 2)
        assertEquals(LevelCheck.STORIES.toSet(), content.clips.map { it.id }.filter { it in LevelCheck.STORIES }.toSet())
        for (level in 4..5) assertEquals(2, LevelCheck.clip(content, emptyList(), learner(level), level)!!.roles.size)
    }

    @Test fun theNextCheckHasAnotherRecording() {
        val s = learner(3)
        val first = LevelCheck.clip(content, emptyList(), s, 3)!!; LevelCheck.used(s, first)
        assertTrue(LevelCheck.clip(content, emptyList(), s, 3)!!.id != first.id)
        val calls = listOf(call("heard"), call("new"), call("long", 400f), call("held").copy(held = true))
        s.rate("heard", Felt.RIGHT, 1, 1); LevelCheck.used(s, content.clips.first { it.id == "mol" })
        assertEquals("new", LevelCheck.clip(content, calls, s, 5)!!.id)
        assertTrue(s.finished.isEmpty(), "a check marks nothing as done")
    }

    @Test fun aLittleClarifyingAndMostOfTheStory() {
        assertTrue(LevelCheck.little(3, 6)); assertFalse(LevelCheck.little(4, 6))
        assertTrue(LevelCheck.toldBack(4, 6)); assertFalse(LevelCheck.toldBack(3, 6)); assertFalse(LevelCheck.toldBack(0, 0))
        assertTrue(LevelCheck.passed(2, 2)); assertFalse(LevelCheck.passed(1, 2)); assertFalse(LevelCheck.passed(2, 3))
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
