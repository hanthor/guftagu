package app.guftagu

import kotlin.test.*

class PhaseEngineTest {
    private val content = Content { testFiles.getValue(it) }
    private val common = content.common.keys.toList()
    private fun lib(id: String, title: String = "Health", seconds: Float = 30f, rank: Int = 100, file: String? = null, roles: List<String> = emptyList()) =
        content.clips[0].let { c ->
            c.copy(
                id = id, title = title, sub = "Lucknow", seconds = seconds, file = file, roles = roles,
                segments = listOf(c.segments[0].copy(line = Line((common.drop(10).take(10) + common.drop(rank).take(10)).joinToString(" "), "", "", ""))),
            )
        }

    private val library = listOf(
        (0..15).map { lib("easy-$it", "Health", 12f, 50, "uttar-pradesh-hindi-easy-4/easy-$it.ogg") },
        (0..15).map { lib("mid-$it", "Cooking", 35f, 400, "delhi/mid-$it.ogg") },
        (0..19).map { lib("ph4-$it", "Travel", 55f, 1200, "lucknow/ph4-$it.ogg") },
        (0..14).map { lib("call-$it", "Phone call", 110f, 1500, "lucknow-calls-5/call-$it.ogg", listOf("A", "B")) },
    ).flatten()

    private fun Store.doItem(i: Item) {
        when (i.kind) {
            Act.RECALL -> Guide.queue(content, this).forEach { grade(it, Grade.GOOD) }
            Act.HEAR, Act.AGAIN -> { rate(i.key.substringAfter(':'), Felt.RIGHT, 2, 3); finish(i.key) }
            Act.RETELL -> { tell(Telling((told.keys.maxOrNull() ?: 0) + 1, day(), 30f, first = i.key.substringAfter(':').toInt())); finish("tell") }
            Act.TELL -> { tell(Telling((told.keys.maxOrNull() ?: 0) + 1, day(), 40f, round = i.key.substringAfter(':'))); finish("tell") }
            Act.LIFE -> { tell(Telling((told.keys.maxOrNull() ?: 0) + 1, day(), 60f, round = i.key.substringAfter(':'))); finish("tell") }
            Act.TOGETHER -> finish(TOGETHER)
            Act.WATCH -> watched(content.watch.first { it.video == i.key.substringAfter(':') })
            Act.ASK -> talked(Talk((talks.keys.maxOrNull() ?: 0) + 1, day(), "day"))
            else -> finish(i.key)
        }
    }

    private fun simulate(days: Int, initial: Settings): Pair<Store, List<Agenda>> {
        var day = 100L
        val s = Store(null, { day }) {}
        s.update { initial }
        val agendas = mutableListOf<Agenda>()
        repeat(days) {
            val a = Guide.today(content, library, s)
            s.offer(a)
            agendas += a
            a.items.forEach { s.doItem(it) }
            s.addTime(900)
            val st = PhaseEngine.status(content, library, s, record = true)
            st.readyFor?.let { PhaseEngine.moveUp(s, it.number) }
            day++
        }
        return s to agendas
    }

    @Test fun archetype1PureHindiListenOnlyPhase1() {
        val init = Settings().withSpectrum(0).withPhase(1).copy(listenOnly = true, noReading = true)
        // Long enough to hear the twenty hours that the second level asks for, at about ten minutes a day.
        val (s, days) = simulate(200, init)
        assertEquals(0, s.settings.effectiveSpectrum)
        assertEquals(listOf(Script.DEVANAGARI), s.settings.learning)
        assertTrue(Course.scripts(content, s).isEmpty())
        assertTrue(Settings().withSpectrum(0).copy(readsHi = true).learning.isEmpty())
        assertFalse(s.settings.showUr)
        // Zero speaking activities or :P cards throughout while listenOnly is on.
        val speakActs = setOf(Act.CONVERSE, Act.SPEAK, Act.TELL, Act.RETELL, Act.LIFE, Act.ASK)
        days.forEach { a ->
            assertTrue(a.items.none { it.kind in speakActs }, "listenOnly leaked speak act: $a")
            assertTrue(a.items.none { it.kind == Act.MAKE && !it.key.endsWith(":do") }, "listenOnly leaked non-do MAKE: $a")
            assertTrue(a.items.none { it.kind == Act.READ }, "noReading leaked READ: $a")
        }
        // Day 1 prefers WATCH for Pure Hindi and has no native clip or RECALL.
        assertEquals(Act.WATCH, days[0].items.first().kind)
        assertTrue(days[0].items.none { it.kind == Act.HEAR || it.kind == Act.RECALL })
        assertTrue(days[0].items.size <= 2)
        // Progresses out of Phase 1 via books + videos/together.
        assertTrue(s.settings.effectivePhase >= 2, "expected advancement out of Phase 1, got ${s.settings.effectivePhase}")
    }

    @Test fun archetype2DefaultPhase1OnboardingRamp() {
        val init = Settings().withSpectrum(2).withPhase(1).copy(listenOnly = false, noReading = false)
        val (_, days) = simulate(60, init)
        assertTrue(days[0].items.size <= 2, "Day 1 capped at 2 items: ${days[0]}")
        assertTrue(days[1].items.size <= 3, "Day 2 capped at 3 items: ${days[1]}")
        assertTrue(days[2].items.size <= 4, "Day 3 capped at 4 items: ${days[2]}")
        assertTrue(days[0].items.none { it.kind == Act.HEAR || it.kind == Act.SPEAK || it.kind == Act.CONVERSE })
        // Reading uses Devanagari only (one script at a time, Devanagari first).
        val readKeys = days.flatMap { it.items }.filter { it.kind == Act.READ }.map { it.key }
        assertTrue(readKeys.all { it.startsWith("deva:") }, "expected deva only, got $readKeys")
    }

    @Test fun archetype3HeritageListenerSplitsListenAndSpeak() {
        val init = Settings().withSpectrum(2).withPhase(4).copy(speakPhase = 2, listenOnly = false)
        val (_, days) = simulate(30, init)
        val allActs = days.flatMap { it.items }.map { it.kind }.toSet()
        // Gets Phase 4 listening input, holds back Phase 3–4 speaking.
        assertTrue(Act.HEAR in allActs && Act.STORY in allActs)
        assertTrue(allActs.none { it in setOf(Act.CONVERSE, Act.SPEAK, Act.TELL, Act.RETELL, Act.LIFE, Act.ASK) }, "got $allActs")
    }

    @Test fun archetype4UrduLeaningUsesNastaliqAndUrduShows() {
        val init = Settings().withSpectrum(4).withPhase(4).copy(listenOnly = false, noReading = false)
        val (_, days) = simulate(30, init)
        val readKeys = days.flatMap { it.items }.filter { it.kind == Act.READ }.map { it.key }
        assertTrue(readKeys.isNotEmpty() && readKeys.all { it.startsWith("script:") }, "expected Nastaliq only, got $readKeys")
        val showKeys = days.flatMap { it.items }.filter { it.kind == Act.SHOW }.map { it.key }
        assertTrue(showKeys.none { it == "show:duniya" || it == "show:vivechana" }, "Hindi-only shows should stay off Today at spectrum 4")
    }

    @Test fun archetype5Phase5CallerSchedulesCallsShowShelfRealTell() {
        val init = Settings().withSpectrum(2).withPhase(5).copy(listenOnly = false)
        val (s, days) = simulate(40, init)
        val allActs = days.flatMap { it.items }.map { it.kind }.toSet()
        assertTrue(Act.HEAR in allActs)
        assertTrue(Act.TELL in allActs || Act.RETELL in allActs, "expected TELL/RETELL in $allActs")
        assertTrue(Act.LIFE in allActs, "expected LIFE in $allActs")
        assertTrue(Act.SHOW in allActs, "expected SHOW in $allActs")
        assertTrue(s.finished.keys.any { it.startsWith("clip:call-") }, "expected Phase 5 calls to appear")
    }

    @Test fun hysteresisSnoozePinAndNoSilentDemotion() {
        var day = 200L
        val s = Store(null, { day }) {}
        s.update { Settings().withPhase(1) }
        // Complete enough Phase 1 books and videos on Day 1.
        content.books.take(4).forEach { s.finish("book:${it.id}") }
        repeat(PhaseEngine.FIRST_DAYS - 1) { day = 100L + it; s.finish("story:before") }; day = 200L
        content.watch.take(12).forEach { s.finish("watch:${it.video}") }
        s.addListening(PhaseEngine.FIRST_LISTENING)
        val firstCheck = PhaseEngine.status(content, library, s, record = true)
        assertTrue(firstCheck.readyNow)
        assertNull(firstCheck.readyFor, "needs 2 distinct active days before prompting")

        // Day 2: hysteresis satisfied -> offer appears.
        day++
        s.finish("watch:${content.watch[12].video}")
        val secondCheck = PhaseEngine.status(content, library, s, record = true)
        assertEquals(Phase.BUILDING_STORIES, secondCheck.readyFor)

        // Snooze hides it for 7 days.
        PhaseEngine.snooze(s, 2)
        assertNull(PhaseEngine.status(content, library, s, record = true).readyFor)
        day += 6
        assertNull(PhaseEngine.status(content, library, s, record = true).readyFor)
        day++
        assertEquals(Phase.BUILDING_STORIES, PhaseEngine.status(content, library, s, record = true).readyFor)

        // Pinning suppresses automatic prompt.
        s.update { it.copy(phasePinned = true) }
        assertNull(PhaseEngine.status(content, library, s, record = true).readyFor)

        // Move to Phase 3 and rate multiple clips HARD — never silently demotes phase.
        s.update { it.withPhase(3, pinned = false) }
        library.filter { it.id.startsWith("mid-") }.take(5).forEach {
            s.rate(it.id, Felt.HARD, 0, 3)
            s.finish("clip:${it.id}")
        }
        PhaseEngine.status(content, library, s, record = true)
        assertEquals(3, s.settings.effectivePhase, "never silently demotes phase")
        assertTrue(PhaseEngine.recentHardStreak(s))
    }

    @Test fun multiSignalAbilityRespondsToBooksAndStories() {
        val s = Store(null, { 100L }) {}
        s.update { Settings().withPhase(1) }
        val base = PhaseEngine.ability(content, library, s).words
        content.books.take(4).forEach { s.finish("book:${it.id}") }
        content.watch.take(3).forEach { s.finish("watch:${it.video}") }
        content.fables.take(2).forEach { s.finish("story:${it.id}") }
        val after = PhaseEngine.ability(content, library, s).words
        assertTrue(after > base, "expected ability to rise ($base -> $after)")
    }
}
