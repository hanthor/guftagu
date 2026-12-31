package app.guftagu

import kotlin.test.*

/** The Musts of P2-10 in docs/spec/phase-2.md. */
class RolePlaysTest {
    private val content = Content { testFiles.getValue(it) }
    private val all = content.rolePlays

    @Test fun atLeastTenSituationsInTwoParts() {
        assertTrue(all.size >= 10, "${all.size}")
        assertEquals(all.size, all.map { it.id }.toSet().size)
        all.forEach { r ->
            assertEquals(2, r.parts.size, r.id); assertNotEquals(r.parts[0].who, r.parts[1].who, r.id)
            assertTrue(r.picture in content.art.pictures, "${r.id} has no drawing ${r.picture}")
        }
    }

    /** A card says what someone wants. A question, a greeting or a quoted line would be something to read out. */
    @Test fun cardsNeverGiveTheWordsToSay() = all.forEach { r ->
        (r.parts.flatMap { listOf(it.wants) + it.news } + r.scene).forEach { l ->
            for (text in listOf(l.ur, l.hi, l.ro, l.en)) {
                assertTrue(text.isNotBlank() && text.last() in ".।۔", "${r.id}: $text")
                assertTrue(text.none { it in "?؟!\"“”‘:" }, "${r.id}: $text")
            }
            // To anyone, man or woman.
            assertFalse(Regex("\\{|चाहत[ेी]|सकत[ेी]|चुक[ेी] हैं आप").containsMatchIn(l.hi), "${r.id}: ${l.hi}")
            assertTrue(l.ur.none { it in '\u0900'..'\u097f' } && l.hi.none { it in '\u0600'..'\u06ff' }, "${r.id}: ${l.ur} / ${l.hi}")
        }
    }

    /** Both of them play both parts, and the second time neither card is one that somebody has already seen. */
    @Test fun thePartsSwap() = all.forEach { r ->
        for (first in 0..1) {
            var run = RoleRun().choose(first); val seen = mutableListOf<List<Line>>()
            repeat(RolePlay.TIMES) { time ->
                assertEquals(RoleStep.LEARNER, run.step); assertEquals(time, run.time)
                assertEquals(r.parts[(first + time) % 2], run.part(r, true)); assertEquals(r.parts[(first + time + 1) % 2], run.part(r, false))
                seen += run.card(r, true); seen += run.card(r, false)
                for (step in listOf(RoleStep.PASS, RoleStep.HELPER, RoleStep.TALK, RoleStep.AFTER)) { run = run.next(); assertEquals(step, run.step) }
                assertEquals(time == 1, run.over)
                if (time == 0) run = run.next()
            }
            assertEquals(run, run.next())
            assertEquals(4, seen.map { it.last() }.toSet().size, r.id)
        }
    }

    @Test fun aSittingCanBeLeftAndTakenUpAgain() {
        val run = RoleRun(RoleStep.TALK, 1, 1)
        assertEquals(run, RoleRun.of(run.text()))
        for (bad in listOf("", "TALK", "NOWHERE 0 0", "TALK x y")) assertEquals(RoleRun(), RoleRun.of(bad))
    }

    @Test fun aSituationNeedsTwoWholeParts() {
        val whole = testFiles.getValue("role_plays.txt").lines().filterNot { it.startsWith("//") || it.isBlank() }.take(10)
        assertEquals(1, RolePlay.readAll(whole.joinToString("\n")).size)
        assertFails { RolePlay.readAll(whole.dropLast(1).joinToString("\n")) }
    }
}
