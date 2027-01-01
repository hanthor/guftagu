package app.guftagu

import kotlin.test.*

/** P6-04: somebody who comes back is asked what they can still follow, starts from there, and has six sessions to get going again. */
class ComebackTest {
    private val content = Content { testFiles.getValue(it) }
    private var day = 1000L
    private fun store(level: Int = 3, quiet: Boolean = false, alone: Boolean = false) = Store(null, { day }) {}.also { s -> s.update { it.withPhase(level).copy(listenOnly = quiet, alone = alone) } }
    private fun Store.practise(vararg days: Long) { val now = day; days.forEach { day = it; finish("yesno") }; day = now }
    private fun Store.tally() = Tally(content, emptyList(), this)
    private fun Store.parts(web: Boolean = false) = Comeback.parts(restart!!, tally(), web)

    @Test fun onlyALongBreakAfterSomePracticeIsAskedAbout() {
        assertFalse(Comeback.due(store()), "a newcomer"); val few = store(); few.practise(900, 901, 902, 903); assertFalse(Comeback.due(few), "hardly begun")
        val s = store(); s.practise(900, 901, 902, 903, 971); assertFalse(Comeback.due(s), "29 days are no long break"); val t = store(); t.practise(900, 901, 902, 903, 970); assertTrue(Comeback.due(t))
        // Somebody who just went on is asked for two weeks, and then left alone.
        t.practise(1000); assertTrue(Comeback.due(t)); day = 1013; t.practise(1012, 1013); assertTrue(Comeback.due(t)); day = 1014; assertFalse(Comeback.due(t))
    }

    @Test fun anAnswerLastsUntilTheNextLongBreak() {
        val s = store(); s.practise(1, 2, 3, 4, 5); Comeback.later(s); assertFalse(Comeback.due(s)); day = 1005; s.practise(1005); assertFalse(Comeback.due(s)); day = 1040; assertTrue(Comeback.due(s))
        Comeback.start(s, 2); assertFalse(Comeback.due(s)); day = 1050; assertFalse(Comeback.due(s)); s.practise(1050); day = 1090; assertTrue(Comeback.due(s), "even in the middle of the sessions")
    }

    @Test fun theChecksSettleWhatTheyCanStillFollow() {
        fun place(says: Int, able: Int): Int { val c = Comeback.checks(says); while (true) { val n = c.current ?: break; c.record(n <= able) }; return c.placedPhase() }
        // However far off their own guess is, they start from the level whose check they pass.
        for (says in 1..6) for (able in 1..6) assertEquals(able, place(says, able), "$says, $able"); assertEquals(0f, Comeback.checks(3).far)
    }

    @Test fun theyStartFromTheirLevelAndLoseNothing() {
        val s = store(5); s.finish("story:khat"); val before = s.finished.toMap(); Comeback.start(s, 2)
        assertEquals(2, s.settings.effectivePhase); assertTrue(s.settings.placed); assertFalse(s.settings.phasePinned); assertEquals(before, s.finished.toMap()); assertEquals(Restart(1000, 2), s.restart); assertTrue(PhaseEngine.snoozed(s, 3))
    }

    @Test fun everySessionHasThreeThingsForEverybody() {
        val known = Road.ALL.map { "${it.entry}:${it.start}" }.toSet() + "shelf"
        for (level in 1..5) for (n in 1..Comeback.COUNT) Comeback.plan(level, n).let { p -> assertEquals(3, p.size, "$level $n"); p.flatten().forEach { id -> assertTrue(id in known, id); assertTrue(id == "shelf" || id[1].digitToInt() <= level + 1, "$id at $level") } }
        for (level in 1..6) for (quiet in listOf(false, true)) for (alone in listOf(false, true)) for (web in listOf(false, true)) for (had in listOf(false, true)) {
            val s = store(level, quiet, alone); if (had) { s.meet(content.pointing.first().items.map { it.picture }); listOf("clip:a", "clip:b", "clip:c").forEach(s::finish); s.snag("si:x:y", false) }
            Comeback.start(s, level); val road = Road.ALL.asReversed().associateBy { "${it.entry}:${it.start}" }; val all = (1..Comeback.COUNT).map { n -> s.parts(web).also { p ->
                assertEquals(listOf(Stage.REMEMBER, Stage.TAKE_IN, Stage.USE), p.map { it.stage }, "$level $n"); assertEquals(3, p.map { it.page }.distinct().size, "$level $n: ${p.map { it.page }}")
                p.forEach { x -> road[x.id]?.let { assertFalse(alone && it.helper || quiet && it.speaks, x.id) }; assertTrue(x.page.isNotEmpty()); if (web) assertTrue(x.web.startsWith("/"), x.id) }; Comeback.end(s) } }
            assertTrue(s.restart!!.over); assertTrue(s.parts(web).isEmpty()); assertTrue(all.flatten().map { it.page }.distinct().size >= 7, "$level: not the same every time")
        }
    }

    @Test fun whatIsOpenedAndFinishedCounts() {
        val s = store(1); Comeback.start(s, 1); assertEquals(listOf("point", "watching", TOGETHER), s.parts().map { it.page })
        s.finish("point:people"); Comeback.returned(s.tally()); assertTrue(s.restart!!.did.isEmpty(), "it wasn't opened from here"); Comeback.open("P1-13:watching", s); Comeback.returned(s.tally()); assertTrue(s.restart!!.did.isEmpty(), "nothing was watched")
        s.finish("watch:abc"); Comeback.returned(s.tally()); assertEquals(setOf("P1-13:watching"), s.restart!!.did)
        // What is done stays, whatever they have met since.
        s.meet(content.pointing.first().items.map { it.picture }); assertEquals("refresh", s.parts()[0].page); Comeback.did("P1-14:refresh", s.tally()); Comeback.did("P1-12:together", s.tally()); assertEquals(Restart(1000, 1, 2), s.restart); assertEquals(1000, s.finished[Comeback.PAGE])
        s.snag("si:x:y", false); repeat(2) { Comeback.end(s) }; assertEquals("snags", s.parts()[0].page); Comeback.did("P2-11:snags", s.tally()); s.snags.clear(); assertEquals("snags", s.parts()[0].page)
        repeat(9) { Comeback.end(s) }; assertEquals(7, s.restart!!.at); assertTrue(s.restart!!.over)
    }

    @Test fun everyKindOfThingIsSeenToBeFinished() {
        val s = store(5); val names = (1..5).flatMap { l -> (1..Comeback.COUNT).flatMap { Comeback.plan(l, it).flatten() } }.toSet()
        // What leaves no such mark is ticked by hand.
        val byHand = setOf("P3-03:remember", "P3-16:tales", "P5-08:stretch")
        val done = listOf("point:a", "refresh", "watch:a", "do:a", "book:a", "say", "yesno", "put:a", "strip:a", "market:ask", "questions", TOGETHER, "when:a", "way:a", "snags", "unseen:a", "shelf", "make:a:do", "tell", "story:a", "role:a", "keep:a", "form:a", "interview:a", "talk:a", "silent:a", "topic:1", "swap:a", "clip:a", "act:a", ASKED, "fourways:a", "reads:a", "sayings", "cinema:a:1", "show:a")
        done.forEach(s::finish); (names - byHand).forEach { id -> s.restart(Restart(day, 5, opened = id)); Comeback.returned(s.tally()); assertTrue(id in s.restart!!.did, id) }
    }

    @Test fun itIsKeptAndMerged() {
        val s = store(2); Comeback.start(s, 2); Comeback.end(s); Comeback.did("P2-07:part:books", s.tally()); Comeback.open("P2-09:routines", s); val t = store(); t.restore(s.export()); assertEquals(s.restart, t.restart); assertEquals(2, t.restart!!.at)
        val u = store(); Comeback.start(u, 4); u.merge(s.export()); assertEquals(s.restart, u.restart, "the one that got further"); u.restart(Restart(1001, 4)); u.merge(s.export()); assertEquals(4, u.restart!!.level, "the one begun last"); assertNull(store().also { it.restore(store().export()) }.restart)
    }
}
