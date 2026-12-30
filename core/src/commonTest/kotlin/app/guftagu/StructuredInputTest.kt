package app.guftagu

import kotlin.test.*

class StructuredInputTest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun fiveSetsWithEightValidItemsAndDistinctArtKeys() {
        assertEquals(5, content.structuredInput.size)
        assertEquals(40, content.structuredInput.sumOf { it.items.size })
        val artKeys = content.art.pictures.keys
        content.structuredInput.forEach { set ->
            assertEquals(8, set.items.size, set.id)
            assertTrue(set.title.isNotBlank() && set.sub.isNotBlank(), set.id)
            assertEquals(0..4, set.register, set.id)
            assertTrue(set.phase in 1..2, set.id)
            set.items.forEach { item ->
                listOf(item.line.ur, item.line.hi, item.line.ro, item.line.en).forEach { col ->
                    assertTrue(col.isNotBlank(), "${set.id}: blank column in ${item.line}")
                    assertFalse('{' in col, "${set.id}: markup in ${item.line}")
                }
                assertEquals(3, item.distractors.size, "${set.id}: expected 3 distractors for ${item.target}")
                val allFour = listOf(item.target) + item.distractors
                assertEquals(4, allFour.toSet().size, "${set.id}: duplicate tiles in $allFour")
                allFour.forEach { key ->
                    assertTrue(key in artKeys, "${set.id}: missing art key '$key'")
                    assertTrue(content.art.pictures.getValue(key).shapes.isNotEmpty(), "${set.id}: empty art '$key'")
                }
            }
        }
    }

    @Test fun sessionBuildsEightFourChoiceRoundsWithValidAnswerIndex() {
        content.structuredInput.forEach { set ->
            val rounds = set.session(seed = 42)
            assertEquals(8, rounds.size, set.id)
            rounds.forEach { r ->
                assertEquals(4, r.choices.size, set.id)
                assertEquals(4, r.choices.toSet().size, set.id)
                assertEquals(r.targetTileId, r.choices[r.answerIndex], set.id)
                assertEquals(set.category, r.category, set.id)
            }
        }
    }

    @Test fun keepRecordsFinishedKey() {
        val set = content.structuredInput.first()
        val store = Store(null, { 25L }) {}
        set.keep(store, content.common, 500, listOf(set.items[0].line), listOf(set.items[1].line))
        assertEquals(25L, store.finished["si:${set.id}"])
    }

    @Test fun guideSchedulesStructuredInputStartingDayThree() {
        val day1 = Store(null, { 100L }) {}
        day1.update { it.withSpectrum(0).withPhase(1, pinned = true).copy(welcomed = true) }
        assertTrue(Guide.today(content, emptyList(), day1).items.none { it.kind == Act.SI }, "Day 1 has no SI")

        val day2 = Store(null, { 101L }) {}
        day2.update { it.withSpectrum(0).withPhase(1, pinned = true).copy(welcomed = true) }
        day2.days[100L] = DayLog(seconds = 900, done = setOf("book:hello"))
        assertTrue(Guide.today(content, emptyList(), day2).items.none { it.kind == Act.SI }, "Day 2 has no SI")

        val day3 = Store(null, { 102L }) {}
        day3.update { it.withSpectrum(0).withPhase(1, pinned = true).copy(welcomed = true) }
        day3.days[100L] = DayLog(seconds = 900, done = setOf("book:hello"))
        day3.days[101L] = DayLog(seconds = 900, done = setOf("phonemes:retro_dental"))
        // Ear training takes turns with the other ways of using things, so it comes within a few days.
        var day = 102L; val later = Store(day3.export(), { day }) {}
        val siItem = (0..3).firstNotNullOfOrNull { val a = Guide.today(content, emptyList(), later); later.offer(a); a.items.find { it.kind == Act.SI }.also { a.items.forEach { later.finish(it.key) }; later.addTime(600); day++ } }
        assertNotNull(siItem, "Phase 1 Day 3+ schedules Act.SI")
        val set = content.structuredInput.first { "si:${it.id}" == siItem.key }
        assertEquals(1, Curriculum.siPhase(set, content.metadata))
    }
}
