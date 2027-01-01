package app.guftagu

import kotlin.test.*

/** P3-18: from the third level on a session keeps a few minutes for small talk, and then something to do is offered. */
class AfterChatTest {
    private val content = Content { testFiles.getValue(it) }
    private fun store(level: Int, quiet: Boolean = false) = Store(null, { 100L }) {}.apply { update { it.copy(phase = level, listenOnly = quiet) } }
    private fun offers(s: Store, web: Boolean = false) = AfterChat.offers(Lists.all(content, s, emptyList()), Tally(content, emptyList(), s), web)

    @Test fun itBeginsAtTheThirdLevel() { for (n in 1..6) assertEquals(n >= 3, AfterChat.due(store(n)), "$n"); assertTrue(AfterChat.CHAT in 180..600, "a few minutes") }

    @Test fun thereIsAlwaysSomethingForTwoToDo() {
        for (n in 3..6) for (quiet in listOf(false, true)) for (web in listOf(false, true)) {
            val all = offers(store(n, quiet), web); val road = Road.ALL.groupBy { it.start }
            assertTrue(all.size >= AfterChat.FEW, "level $n: ${all.map { it.id }}"); assertEquals(all.size, all.map { it.page }.distinct().size)
            for (o in all) { assertTrue(road.getValue(o.id).any { it.helper && it.phase in 3..n && !(quiet && it.speaks) }, o.id); if (web) assertTrue(o.web.startsWith("/")) }
        }
        assertEquals(5, Road.ALL.first { it.start == offers(store(5)).first().id }.phase, "their own level leads")
    }

    @Test fun whatIsNewComesBeforeWhatIsDone() {
        val s = store(3); val first = offers(s).first(); assertEquals(Events.PAGE, first.id)
        s.tell(Telling(1, 100, 60f, round = "event-bread")); assertNotEquals(Events.PAGE, offers(s).first().id); assertTrue(offers(s).any { it.id == Events.PAGE }, "but it stays among them")
    }

    @Test fun whatNeedsARecordingWaitsForOne() {
        val s = store(4); val waits = setOf(AskMore.PAGE, Sentences.PAGE, PassOn.PAGE); assertTrue(offers(s).none { it.id in waits }); s.tell(Telling(1, 100, 60f)); assertEquals(listOf(Sentences.PAGE), offers(s).map { it.id }.filter { it in waits })
    }

    @Test fun whatTheyPutOnTheirListsLeads() {
        val s = store(4); val a = Lists.idea(ListKind.THINGS, "my kettle", 1, emptyList())!!; val b = Lists.idea(ListKind.PLACES, "the corner shop", 2, listOf(a))!!; s.list(a); s.list(b)
        s.choose(b.id); val o = offers(s).first(); assertEquals(b.id, o.id); assertEquals("the corner shop", o.line?.en); assertEquals("/events?n=${b.id}", o.web); assertEquals("${Events.STEP}:${b.id}:${EventStep.LIST.ordinal}", o.page)
        assertTrue(offers(s).none { it.id == Lists.PAGE || it.id == a.id }, "one thing from the lists is enough"); s.unlist(a.id); s.unlist(b.id); assertTrue(offers(s).any { it.id == Lists.PAGE }, "without anything on them, the lists themselves")
    }

    @Test fun otherIdeasGoRound() {
        val all = offers(store(5)); val seen = (0..all.size).flatMap { AfterChat.few(all, it).also { f -> assertEquals(3, f.distinctBy { o -> o.id }.size) } }
        assertEquals(all.map { it.id }.toSet(), seen.map { it.id }.toSet()); assertEquals(all.take(2), AfterChat.few(all.take(2), 7))
    }

    @Test fun theGuideIsToldInTheirLanguage() {
        for (two in listOf(false, true)) AfterChat.guide(two).let { l -> assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi)); assertTrue(l.ur.endsWith("۔") && l.hi.endsWith("।")) }
        // The other phone waits with the pair, and goes on with the first step.
        val start = PairedSession.start(PairProtocol.ControlFrame.SessionStart("s", "learner", "point"), "nurturer")
        val waits = PairedSession.apply(start, PairProtocol.ControlFrame.SmallAsk("s", AfterChat.ASK)); assertEquals(AfterChat.ASK, waits.small?.ask); assertNull(PairedSession.apply(waits, PairProtocol.ControlFrame.SmallAsk("s", "")).small)
    }
}
