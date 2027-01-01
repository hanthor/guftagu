package app.guftagu

import kotlin.test.*

class RoadTest {
    private val content = Content { testFiles.getValue(it) }
    private var day = 200L
    private fun store(level: Int, listenOnly: Boolean = false) = Store(null, { day }) {}.also { s -> s.update { it.withPhase(level).copy(listenOnly = listenOnly) } }
    private fun Store.road(level: Int, library: List<Clip> = others) = Road.of(level, Tally(content, library, this))
    private fun step(title: String, phase: Int) = Road.ALL.single { it.title == title && it.phase == phase }
    /** Enough recordings of the fourth and fifth levels, as a learner has once they download some. */
    private val others = content.clips[0].let { c -> val common = content.common.keys.toList()
        fun many(name: String, seconds: Float, rank: Int, roles: List<String>, file: String) = (0..9).map { i -> c.copy(id = "$name-$i", title = "Travel", seconds = seconds, file = "$file/$name-$i.ogg", roles = roles, segments = listOf(c.segments[0].copy(line = Line((common.drop(10).take(10) + common.drop(rank).take(10)).joinToString(" "), "", "", "")))) }
        many("easy", 12f, 50, emptyList(), "uttar-pradesh-hindi-easy-4") + many("long", 55f, 1200, emptyList(), "lucknow") + many("call", 110f, 1500, listOf("A", "B"), "lucknow-calls-5") }

    /** Does everything of [level] that one person can do alone. */
    private fun Store.doAll(level: Int) {
        val c = content; val m = c.metadata
        (c.pointing.map { it.key } + c.routines.map { it.key } + c.boards.map { it.key } + When.SETS.map { it.key } + Ways.all.map { it.key } + Reads.all.map { it.key } + Unseen.stories.map { it.key } + c.maps.map { it.key } + c.structuredInput.map { "si:${it.id}" } + c.watch.map { "watch:${it.video}" } + c.books.map { "book:${it.id}" } + c.phonemes.map { "phonemes:${it.id}" } +
            c.strips.map { "strip:${it.id}" } + c.allStories.map { "story:${it.id}" } + c.dialogues.map { "talk:${it.id}" } + c.silentVideos.map { "silent:${it.id}" } + c.topics.indices.map { "topic:$it" } + c.shows.map { "show:${it.id}" } +
            (c.clips + others).map { "clip:${it.id}" } + listOf("make:ghar:1", "make:ghar:2", "chai:1", "chai:2", "sprint:work", Growing.PAGE, TenSteps.key("a")) + TradeKind.entries.map { "${Market.KEY}:${it.id}" } + (0..5).flatMap { listOf("form:$it", "act:$it", "keep:$it", "say:$it") }).forEach(::finish)
        repeat(3) { day++; listOf(YesNo.KEY, Refresh.KEY, Questions.KEY, Questions.GAME, Sayable.PAGE, "tell").forEach(::finish) }
        (Life.STORIES.map { it.id } + "").forEachIndexed { i, r -> tell(Telling(i + 1, day, 60f, round = r)) }
    }

    @Test fun everyLevelHasItsActivitiesInTheOrderOfTheSpecification() {
        for (p in 1..6) assertTrue(Road.ALL.any { it.phase == p && it.needed }, "$p")
        assertEquals(Road.ALL.map { it.entry }.sorted(), Road.ALL.map { it.entry }); assertTrue(Road.ALL.none { it.entry in Road.ASIDE })
        assertEquals(Road.ALL.size, Road.ALL.map { it.phase to it.title }.distinct().size)
    }

    @Test fun everyStepHasItsWordsAndItsPicture() {
        val words = Words(testFiles.getValue("urdu.txt"))
        Road.ALL.forEach { assertNotNull(words.find(it.title, devanagari = true), it.title); assertNotNull(words.find(it.sub, devanagari = true), it.sub); assertTrue(it.picture in content.art.pictures.keys, it.picture) }
    }

    @Test fun whatIsDoneIsTickedAndWhatIsNewComesNext() {
        val s = store(1); assertEquals("First words, one at a time", Road.next(s.road(1))!!.step.title); assertTrue(s.road(1).none { it.enough })
        content.pointing.take(3).forEach { s.finish(it.key) }; val first = s.road(1).first(); assertEquals(3, first.n); assertFalse(first.enough)
        assertEquals("Hear it and do it", Road.next(s.road(1))!!.step.title, "something new comes before more of the same")
        content.pointing.take(12).forEach { s.finish(it.key) }; assertTrue(s.road(1).first().enough)
    }

    @Test fun listenAndPointOpensTheNextSetThatSuits() {
        val s = store(1); val step = step("Who is doing it?", 1); assertEquals("si:pronoun_actions", step.page(Tally(content, emptyList(), s)))
        s.finish("si:pronoun_actions"); assertEquals("/si/who_speaks", step.web(Tally(content, emptyList(), s)))
        val polite = step("How are you? Three ways to ask", 1)
        s.update { it.withSpectrum(0) }; assertEquals("si:hello_namaste", polite.page(Tally(content, emptyList(), s))); s.update { it.withSpectrum(4) }; assertEquals("si:hello_salaam", polite.page(Tally(content, emptyList(), s)))
        val ids = content.structuredInput.map { it.id }; Road.ALL.map { it.page(Tally(content, emptyList(), s)) }.filter { it.startsWith("si:") }.forEach { assertTrue(it.substringAfter(':') in ids, it) }
    }

    @Test fun someoneAloneCanFinishEveryLevelAndIsThenOfferedTheCheck() {
        for (level in 1..6) for (quiet in listOf(false, true)) {
            val s = store(level, quiet); assertFalse(Road.finished(s.road(level)), "$level"); assertNull(PhaseEngine.status(content, others, s).readyFor, "$level")
            s.doAll(level); assertNull(Road.next(s.road(level))?.step?.title, "level $level"); assertTrue(Road.finished(s.road(level)))
            assertTrue(s.road(level).any { it.step.helper && !it.enough } || level > 4, "what needs a helper holds nobody up")
            val offer = PhaseEngine.status(content, others, s).readyFor
            if (level == 6) assertNull(offer) else assertEquals(level + 1, offer?.number, "$level")
        }
    }

    @Test fun aPlaceBothKnowIsNoDay() {
        val s = store(3); val g = Familiar.all(content).first(); val e = Events.all(content).first { it.spot == null }
        s.tell(Telling(1, day, 60f, round = Events.round(g.id))); assertEquals(listOf(0, 1), listOf("P3-02", "P3-06").map { id -> s.road(3).single { it.step.entry == id }.n })
        s.tell(Telling(2, day, 60f, round = Events.round(e.id))); assertEquals(listOf(1, 1), listOf("P3-02", "P3-06").map { id -> s.road(3).single { it.step.entry == id }.n })
        assertTrue(Familiar.all(content).all { it.id.substringBefore('_') in listOf("place", "way", "thing") })
    }

    @Test fun aFilmCountsByItsScenes() {
        val s = store(5); val film = Films.all.first(); s.finish(film.key(0)); s.finish(film.key(1)); s.finish("${Films.PAGE}:${film.id}")
        assertEquals(2, s.road(5).single { it.step.entry == "P5-04" }.n)
    }

    @Test fun aLongerTalkCountsAtLevelFiveOnly() {
        val s = store(5); s.tale(Tales.new(TaleKind.VIEW, "", "zoos", 1L, emptyList())!!.copy(parts = listOf(TalePart(told = true))))
        assertEquals(1, s.road(5).single { it.step.entry == "P5-08" }.n); assertEquals(0, s.road(3).single { it.step.entry == "P3-16" }.n)
    }

    @Test fun theOfferForcesNothing() {
        val s = store(1); s.doAll(1); assertEquals(2, PhaseEngine.status(content, others, s, record = true).readyFor?.number); assertEquals(1, s.settings.effectivePhase)
        PhaseEngine.snooze(s, 2); assertNull(PhaseEngine.status(content, others, s).readyFor); day += PhaseEngine.SNOOZE_DAYS; assertNotNull(PhaseEngine.status(content, others, s).readyFor)
        s.update { it.copy(phasePinned = true) }; assertNull(PhaseEngine.status(content, others, s).readyFor)
    }

    @Test fun anEarlierLevelStaysOpenWithItsTicks() {
        val s = store(1); content.pointing.take(12).forEach { s.finish(it.key) }; PhaseEngine.moveUp(s, 3)
        assertTrue(s.road(1).first().enough); assertEquals(Road.ALL.count { it.phase == 1 }, s.road(1).size)
    }

    @Test fun whoOnlyListensIsNotAskedToSpeakAndTheWebShowsOnlyWhatItHas() {
        val s = store(3, listenOnly = true); assertTrue(s.road(3).none { it.step.speaks }); assertTrue(store(3).road(3).any { it.step.speaks })
        assertTrue(Road.of(5, Tally(content, emptyList(), s), web = true).all { it.step.onWeb }); assertTrue(s.road(5).any { !it.step.onWeb })
    }
}
