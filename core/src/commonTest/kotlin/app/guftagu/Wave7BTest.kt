package app.guftagu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Wave7BTest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun interviewsAssetHasGuidesOfAllKinds() {
        assertEquals(64, content.interviews.size)
        val kinds = content.interviews.map { it.kind }.toSet()
        assertEquals(InterviewKind.entries.toSet(), kinds)
        content.interviews.forEach { g ->
            assertTrue(g.id.isNotBlank())
            assertTrue(g.phase in 3..4, "expected phase 3 or 4 for ${g.id}")
            assertTrue(g.line.ur.isNotBlank() && g.line.hi.isNotBlank() && g.line.ro.isNotBlank() && g.line.en.isNotBlank())
            assertTrue(g.questions.size >= 4, "expected >=4 questions for ${g.id}")
            // An everyday event has questions of its own for what lies between; see Events.BETWEEN.
            assertTrue(g.after.size >= 2, "expected >=2 probes for ${g.id}")
        }
    }

    @Test fun aDayInSomeonesWorkIsAskedAboutFromTheWholeToItsParts() {
        val work = content.interviews.filter { it.kind == InterviewKind.WORK }
        assertTrue(work.size >= 13, "twelve walks of life, and a guide for any other")
        work.forEach { g ->
            assertEquals(WorkAsk.entries.toList(), g.byAsk.map { it.first }, "every sort of question for ${g.id}, in order")
            assertEquals(WorkAsk.WIDE, g.asks.first())
            assertEquals(g.questions.size, g.byAsk.sumOf { it.second.size })
            assertTrue(g.byAsk.first { it.first == WorkAsk.PART }.second.size >= 3, "small parts for ${g.id}")
            assertTrue(g.before.isNotEmpty())
            assertTrue(g.after.containsAll(Interviews.SMALLER))
        }
        assertEquals(work.size, work.map { it.byAsk.first().second.first().en }.toSet().size, "each asks about the day in its own words")
        assertTrue(content.interviews.filter { it.kind != InterviewKind.WORK }.all { it.asks.isEmpty() && it.before.isEmpty() })
    }

    @Test fun sprintsRankingActiveDomainAndCheckinDueWork() {
        val base = SprintState()
        assertTrue(base.isEmpty)
        assertEquals(Sprints.DOMAINS.first().id, Sprints.activeDomain(base).id)
        assertEquals(Sprints.DOMAINS.size, Sprints.ranked(base).size)

        val rated = SprintState(
            ratings = mapOf(
                "health" to DomainRating(freq = 5, imp = 5, skill = 1), // 9
                "news" to DomainRating(freq = 4, imp = 4, skill = 2),   // 6
                "work" to DomainRating(freq = 2, imp = 3, skill = 4),   // 1
            ),
        )
        val order = Sprints.ranked(rated).map { it.first.id }
        assertEquals("health", order.first())
        assertEquals("news", order[1])
        assertEquals("work", order.last())
        assertEquals("health", Sprints.activeDomain(rated).id)
        assertEquals("humor", Sprints.activeDomain(rated.copy(activeDomain = "humor")).id)

        assertTrue(Sprints.checkinDue(emptyMap(), 100L))
        assertFalse(Sprints.checkinDue(mapOf("un6:checkin" to 100L), 100L))
        assertFalse(Sprints.checkinDue(mapOf("un6:checkin" to 100L), 189L))
        assertTrue(Sprints.checkinDue(mapOf("un6:checkin" to 100L), 190L))
    }

    @Test fun storeOmitsEmptySprintRoundTripsAndMerges() {
        var saved = ""
        val emptyStore = Store(null, { 100L }) { saved = it }
        emptyStore.finish("clip:test")
        assertFalse(saved.contains("\"sprint\""), "empty sprint must not be emitted in backup JSON")

        emptyStore.saveSprint(
            SprintState(
                ratings = mapOf("health" to DomainRating(freq = 5, imp = 4, skill = 2)),
                activeDomain = "health",
                stageA = setOf(0, 2),
                stageB = setOf(1),
                gapNote = "need clinic words",
                habit = "listen at breakfast",
            ),
        )
        assertTrue(saved.contains("\"sprint\""))

        val restored = Store(null, { 100L }) {}
        restored.restore(saved)
        assertEquals(emptyStore.sprint, restored.sprint)

        val target = Store(null, { 100L }) {}
        target.saveSprint(SprintState(ratings = mapOf("work" to DomainRating(4, 4, 2)), stageA = setOf(1)))
        target.merge(saved)
        assertTrue("work" in target.sprint.ratings)
        assertTrue("health" in target.sprint.ratings)
        assertEquals(setOf(0, 1, 2), target.sprint.stageA)
        assertEquals(setOf(1), target.sprint.stageB)
        assertEquals("health", target.sprint.activeDomain)
        assertEquals("need clinic words", target.sprint.gapNote)
        assertEquals("listen at breakfast", target.sprint.habit)
    }
}
