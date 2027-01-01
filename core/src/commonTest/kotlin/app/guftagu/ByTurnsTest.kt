package app.guftagu

import kotlin.test.*

class ByTurnsTest {
    private val content = Content { testFiles.getValue(it) }
    private fun tale(about: String = "", text: String = "", at: Long = 1L) = Tales.new(TaleKind.TURNS, text, about, at, emptyList())!!
    private fun Tale.say(words: String = "") = copy(parts = listOf(ByTurns.said(part, words)))

    @Test fun eachStoryToBeginWithHasItsOwnFirstSentence() {
        val ids = Tales.ideas(TaleKind.TURNS).map { it.first }; assertTrue(ids.size >= 12); assertEquals(ids.size, ids.toSet().size)
        val first = ids.map { ByTurns.opening(tale(it))!! }; assertEquals(ids.size, first.map { it.en }.toSet().size)
        for (l in first) { assertTrue(l.ur.endsWith("۔"), l.en); assertTrue(l.hi.endsWith("।"), l.en) }
        assertNull(ByTurns.opening(tale(text = "A lost camel")))
    }

    @Test fun theTwoOfThemTakeTurns() {
        // The learner goes on from the app's sentence. Where there is none, the guide begins.
        assertEquals(listOf(true, false, true, false), (0..3).map { ByTurns.mine(tale("key"), it) })
        assertEquals(listOf(false, true, false, true), (0..3).map { ByTurns.mine(tale(text = "A lost camel"), it) })
        var t = tale("key"); assertTrue(ByTurns.mine(t)); t = t.say("box"); assertFalse(ByTurns.mine(t)); t = t.say(); assertTrue(ByTurns.mine(t))
        t = t.copy(parts = listOf(ByTurns.undo(t.part))); assertFalse(ByTurns.mine(t)); assertEquals(listOf("box"), t.part.turns)
    }

    @Test fun helpMovesWithTheStory() {
        assertEquals(listOf(Stretch.START, Stretch.MORE, Stretch.TWIST, Stretch.END, Stretch.END), listOf(0, 2, 5, 8, 30).map(ByTurns::stretch))
        assertTrue(ByTurns.LEAST > Stretch.TWIST.from, "something goes wrong before it can end")
        for (about in listOf("key", "")) { var t = tale(about, if (about.isEmpty()) "x" else ""); val ways = HashSet<String>()
            repeat(10) { n -> val (way, ask) = ByTurns.hint(t); ways += way.en; assertTrue(listOf(way.ur, way.hi, way.ro, ask.ur, ask.hi, ask.ro, ask.en).none { it.isBlank() }); assertNotEquals(way, ByTurns.hint(t, 1).first, "$n"); assertNotEquals(ask, ByTurns.hint(t, 1).second, "$n"); t = t.say() }
            assertTrue(ways.size >= 8) }
    }

    @Test fun itEndsOnlyOnceThereIsAStory() {
        var t = tale("key"); repeat(ByTurns.LEAST) { assertFalse(ByTurns.canEnd(t.part)); t = t.say() }; assertTrue(ByTurns.canEnd(t.part))
        repeat(ByTurns.MOST + 5) { t = t.say("x") }; assertEquals(ByTurns.MOST, t.part.turns.size)
    }

    @Test fun theGuideGoesByWhatWasPutDown() {
        val t = tale("key").say("box").say().say("  an old letter ")
        assertEquals(listOf("The key", "box", "an old letter"), ByTurns.cues(t.part, "The key")); assertEquals(listOf("box", "an old letter"), ByTurns.cues(t.part, ""))
        assertTrue(ByTurns.cues(tale("key").say().say().part, "The key").isEmpty())
    }

    @Test fun itIsKeptAndTheLongerCopyWins() {
        var saved = ""; val a = Store(null, { 1L }) { saved = it }; val t = tale("key").say("box").say(); a.tale(t)
        val b = Store(saved, { 1L }) {}; assertEquals(t, b.tales.getValue(t.id)); b.tale(b.tales.getValue(t.id).say("letter")); assertTrue(b.tales.getValue(t.id).reach > t.reach)
        assertTrue(t.copy(parts = listOf(t.part.copy(told = true))).reach > b.tales.getValue(t.id).reach, "a finished one counts for more")
        // One saved before there were turns.
        assertTrue(Store(saved.replace(Regex(",\"turns\":\\[[^\\]]*\\]"), ""), { 1L }) {}.tales.getValue(t.id).part.turns.isEmpty())
    }

    @Test fun itHasAPlaceOfItsOwnOnThePath() {
        val s = Store(null, { 1L }) {}; s.tale(tale("key").let { it.copy(parts = listOf(it.part.copy(told = true))) }); val tally = Tally(content, emptyList(), s)
        fun n(entry: String) = Road.ALL.single { it.entry == entry }.let { it.count(tally) }
        assertEquals(1, n("P3-08")); assertEquals(0, n("P3-16"))
    }
}
