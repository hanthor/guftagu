package app.guftagu

import kotlin.test.*

class PhonemesTest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun sixPacksWithEightValidMinimalPairsEach() {
        assertEquals(6, content.phonemes.size)
        val total = content.phonemes.sumOf { it.pairs.size }
        assertEquals(48, total)
        content.phonemes.forEach { pack ->
            assertEquals(8, pack.pairs.size, pack.id)
            assertTrue(pack.title.isNotBlank(), pack.id)
            assertTrue(pack.cue.isNotBlank(), pack.id)
            assertTrue(pack.sideA.ur.isNotBlank() && pack.sideA.hi.isNotBlank() && pack.sideA.ro.isNotBlank(), pack.id)
            assertTrue(pack.sideB.ur.isNotBlank() && pack.sideB.hi.isNotBlank() && pack.sideB.ro.isNotBlank(), pack.id)
            if (pack.id == "urdu_sounds") {
                assertEquals(2..4, pack.register)
            } else {
                assertEquals(0..4, pack.register, pack.id)
            }
            pack.pairs.forEach { pair ->
                listOf(pair.a, pair.b).forEach { line ->
                    assertTrue(line.ur.isNotBlank() && line.hi.isNotBlank() && line.ro.isNotBlank() && line.en.isNotBlank(), "${pack.id}: $line")
                    assertFalse('{' in line.ur || '{' in line.hi || '{' in line.ro || '{' in line.en, "${pack.id}: markup in $line")
                }
                assertNotEquals(pair.a.ur, pair.b.ur, "${pack.id}: ur identical")
                assertNotEquals(pair.a.hi, pair.b.hi, "${pack.id}: hi identical")
            }
        }
    }

    @Test fun sessionBuildsBalancedTwelveStepsAndEarOnlyMode() {
        val pack = content.phonemes.first()
        val std = pack.session(seed = 42, earOnly = false)
        assertEquals(12, std.size)
        val sd = std.filter { it.kind == PhonemeKind.SAME_DIFF }
        val sort = std.filter { it.kind == PhonemeKind.SORT }
        val pick = std.filter { it.kind == PhonemeKind.PICK }
        assertEquals(4, sd.size)
        assertEquals(4, sort.size)
        assertEquals(4, pick.size)
        assertEquals(2, sd.count { it.answerIndex == 0 })
        assertEquals(2, sd.count { it.answerIndex == 1 })
        assertEquals(2, sort.count { it.answerIndex == 0 })
        assertEquals(2, sort.count { it.answerIndex == 1 })
        assertEquals(2, pick.count { it.answerIndex == 0 })
        assertEquals(2, pick.count { it.answerIndex == 1 })
        sd.forEach { assertNotNull(it.second) }
        (sort + pick).forEach { assertNull(it.second) }

        val ear = pack.session(seed = 42, earOnly = true)
        assertEquals(12, ear.size)
        assertEquals(4, ear.count { it.kind == PhonemeKind.SAME_DIFF })
        assertEquals(8, ear.count { it.kind == PhonemeKind.SORT })
        assertEquals(0, ear.count { it.kind == PhonemeKind.PICK })
    }

    @Test fun keepRecordsFinishedKey() {
        val pack = content.phonemes.first()
        val store = Store(null, { 10L }) {}
        pack.keep(store, content.common, 500, listOf(pack.pairs[0].a), listOf(pack.pairs[0].b))
        assertEquals(10L, store.finished["phonemes:${pack.id}"])
    }

    @Test fun guideGatesPhonemesToDayTwoPlusAndRespectsSpectrum() {
        val day1 = Store(null, { 100L }) {}
        day1.update { it.withSpectrum(0).withPhase(1, pinned = true).copy(welcomed = true) }
        val day1Agenda = Guide.today(content, emptyList(), day1)
        assertTrue(day1Agenda.items.none { it.kind == Act.PHONEMES }, "Day 1 stays watch/book only")

        val day2Hindi = Store(null, { 101L }) {}
        day2Hindi.update { it.withSpectrum(0).withPhase(1, pinned = true).copy(welcomed = true) }
        day2Hindi.days[100L] = DayLog(seconds = 900, done = setOf("book:hello"))
        val day2Agenda = Guide.today(content, emptyList(), day2Hindi)
        val firstPack = day2Agenda.items.find { it.kind == Act.PHONEMES }
        assertNotNull(firstPack, "Phase 1 Day 2+ schedules phonemes")
        assertNotEquals("phonemes:urdu_sounds", firstPack.key)

        // Even after finishing all 0..4 packs, Pure Hindi (spectrum = 0) skips urdu_sounds (2..4).
        val day3Hindi = Store(null, { 105L }) {}
        day3Hindi.update { it.withSpectrum(0).withPhase(1, pinned = true).copy(welcomed = true) }
        content.phonemes.filter { it.id != "urdu_sounds" }.forEach { day3Hindi.finished["phonemes:${it.id}"] = 95L }
        day3Hindi.days[95L] = DayLog(seconds = 900, done = setOf("book:hello"))
        // Ear training takes turns with the other ways of using things, so it comes within a few days.
        var day = 105L; val later = Store(day3Hindi.export(), { day }) {}
        val repeatPack = (0..11).firstNotNullOfOrNull { val a = Guide.today(content, emptyList(), later); later.offer(a); a.items.find { it.kind == Act.PHONEMES }.also { a.items.forEach { later.finish(it.key) }; later.addTime(600); day++ } }
        assertNotNull(repeatPack, "Pure Hindi should repeat a 0..4 pack rather than dropping PHONEMES")
        assertNotEquals("phonemes:urdu_sounds", repeatPack.key)
    }
}
