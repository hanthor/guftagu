package app.guftagu

import kotlin.test.*

class SessionsTest {
    private val content = Content { testFiles.getValue(it) }
    private var day = 300L
    private fun store(listenOnly: Boolean = false) = Store(null, { day }) {}.also { s -> s.update { it.copy(listenOnly = listenOnly) } }
    private val packs = content.pointing.flatMap { it.items }.associateBy { it.picture }

    /** Goes through a part of a session as a pair would, and keeps it. */
    private fun Store.play(n: Int, p: SessionPart, seed: Int = 7): Together? {
        Sessions.open(n, p.id, this)
        if (p.page != null) { finish(p.page!!.replace("partner:", "barrier:") + if (p.page!!.startsWith("partner:")) "" else ":x"); Sessions.returned(n, content, this); return null }
        if (p.slot == Slot.HELLO && !Sessions.greets(n)) { Sessions.did(n, p.id, content, this); return null }
        var run = Sessions.run(n, p.id, Sessions.script(n, p.id, content, this, seed), content, seed, settings.listenOnly)
        assertNotNull(run.step, "$n ${p.id}"); var left = 400
        while (run.step != null) { assertTrue(left-- > 0); asked += Triple(n, p.id, run.step!!.part); run = if (run.trying) run.tried(Rung.entries.last()) else if (run.step!!.part == Doing.NAME) run.said() else run.tap(true) }
        Sessions.keep(n, p.id, run, content, this, 50); return run
    }
    private val asked = mutableListOf<Triple<Int, String, Doing>>()
    private fun Store.hold(n: Int) = Sessions.parts(n, content, this).forEach { play(n, it) }

    @Test fun thereAreFortyEachWithSomethingNewSomethingFromLastTimeSoundsAndAStrip() {
        assertEquals((1..40).toList(), Sessions.ALL.map { it.n }); val s = store()
        for (n in 1..40) { val p = Sessions.parts(n, content, s); val plan = Sessions.ALL[n - 1]
            assertEquals(plan.new.size, p.count { it.slot == Slot.NEW }, "$n: ${plan.new}"); assertTrue(plan.new.size in 1..Sessions.MOST)
            listOf(Slot.HELLO, Slot.BACK, Slot.SOUND, Slot.STRIP).forEach { slot -> assertEquals(1, p.count { it.slot == slot }, "$n $slot") }; assertEquals(p.size, p.map { it.id }.distinct().size) }
        assertEquals(40, Sessions.ALL.map { it.strip }.distinct().size); assertEquals(Sessions.COUNT, Sessions.ALL.size)
        // What is new is new once. Only games that go over old ground come again.
        val twice = Sessions.ALL.flatMap { it.new }.groupingBy { it }.eachCount().filter { it.value > 1 }.keys; assertEquals(setOf(YesNo.KEY, Refresh.KEY), twice)
    }

    @Test fun everythingAPairCanDoAtTheFirstLevelHasASession() {
        val all = Sessions.ALL.flatMap { it.new }.toSet(); fun has(k: List<String>) = assertEquals(emptyList(), k.filter { it !in all })
        has(content.pointing.map { it.key }); has(content.routines.map { it.key }); has(content.boards.map { it.key }); has(When.SETS.map { it.key }); has(content.maps.map { it.key }); has(listOf(Questions.KEY, Questions.GAME, Market.KEY, "${Market.KEY}:${Market.TWO}", Acting.KEY))
        assertEquals(content.phonemes.map { it.id }.toSet(), Sessions.ALL.flatMap { it.sound.split('/') }.toSet())
    }

    @Test fun everyPartHasItsWordsAndItsPicture() {
        val words = Words(testFiles.getValue("urdu.txt")); val s = store()
        for (slot in Slot.entries) assertNotNull(words.find(slot.title, devanagari = true), slot.title)
        for (n in 1..40) Sessions.parts(n, content, s).forEach { p -> listOf(p.title, p.sub).filter { it.isNotEmpty() }.forEach { assertNotNull(words.find(it, devanagari = true), it) }
            assertTrue('/' in p.picture || p.picture in content.art.pictures.keys, p.picture); if (p.tip.isNotEmpty()) assertTrue(Sessions.guide(p.tip).ur.isNotEmpty()); assertEquals(p.page == null, p.web.isEmpty()) }
    }

    @Test fun whatComesBackIsWhatThePairDid() {
        val s = store(); s.hold(1); day += 3; val first = content.pointing.first { it.id == "people" }.items.map { it.picture }.toSet()
        val p = Sessions.parts(2, content, s); assertEquals(Slot.BACK, p[1].slot); val script = Sessions.script(2, "back", content, s, 3)
        assertTrue(script.filter { it.startsWith("ask") }.all { it.split(' ')[1] in first }, "$script"); assertTrue(script.any { it.startsWith("do body") }); assertTrue(script.any { it.startsWith("which hello") }); assertTrue(script.none { it.startsWith("say") })
        // Later the words known from another day are asked for aloud, except from somebody who only listens.
        for (n in 2..15) { s.hold(n); day++ }
        assertTrue(Sessions.script(16, "back", content, s, 3).any { it.startsWith("say") }); s.update { it.copy(listenOnly = true) }; assertTrue(Sessions.script(16, "back", content, s, 3).none { it.startsWith("say") })
    }

    @Test fun aSessionGoesFromStartToEnd() {
        val s = store(); for (n in 1..40) { assertEquals(n, Sessions.next(s)); s.hold(n); assertTrue(s.sessions.getValue(n).over, "$n: ${Sessions.parts(n, content, s).map { it.id } - s.sessions.getValue(n).did}"); assertEquals(n, Sessions.today(s)); day++ }
        assertNull(Sessions.next(s)); assertTrue(content.pointing.all { it.key in s.finished }); assertTrue(content.routines.all { it.key in s.finished })
    }

    @Test fun aMissedSessionDoesNoHarm() {
        val s = store(); s.hold(1); day += 30; assertEquals(2, Sessions.next(s), "a month away changes nothing")
        // They go straight to the ninth. What comes back is from the first, and nothing of the sessions between is counted on.
        val met = s.pictures.toSet(); assertTrue(Sessions.script(9, "back", content, s, 1).filter { it.startsWith("ask") }.all { it.split(' ')[1] in met }); s.hold(9); day++
        assertEquals(10, Sessions.next(s)); for (n in 10..40) Sessions.end(n, s); assertEquals(2, Sessions.next(s), "what was passed over comes at the end")
        // Each can be the very first that a pair holds.
        for (n in 1..40) { val new = store(); new.hold(n); assertTrue(new.sessions.getValue(n).over); assertEquals(Slot.BACK, Sessions.parts(n, content, new).last().slot) }
    }

    @Test fun aRepeatedSessionDoesNoHarm() {
        val s = store(); for (n in 1..4) { s.hold(n); day++ }
        val p = Sessions.parts(2, content, s).first { it.id == "point:table" }; val first = Sessions.script(2, p.id, content, store(), 5); val again = Sessions.script(2, p.id, content, s, 6)
        Sessions.again(2, s); assertEquals(5, Sessions.next(s)); assertTrue(s.sessions.getValue(2).did.isEmpty()); assertTrue("session:2" in s.finished)
        assertTrue(first.any { it.startsWith("meet") }); assertTrue(again.none { it.startsWith("meet") }, "what was met is asked for, and not shown again"); s.hold(2); assertEquals(5, Sessions.next(s)); assertTrue(s.sessions.getValue(2).over)
        // The next session brings back what was held last, which is the second once more.
        val table = content.pointing.first { it.id == "table" }.items.map { it.picture } + content.pointing.first { it.id == "eating" }.items.map { it.picture }
        assertTrue(Sessions.script(5, "back", content, s, 1).filter { it.startsWith("ask") }.take(4).all { it.split(' ')[1] in table })
    }

    @Test fun aSessionLeftHalfwayIsGoneOnWithOrLeft() {
        val s = store(); val p = Sessions.parts(3, content, s); s.play(3, p[0]); s.play(3, p[1]); day++; assertEquals(3, Sessions.next(s)); assertEquals(setOf(p[0].id, p[1].id), s.sessions.getValue(3).did)
        assertEquals(p.map { it.id }, Sessions.parts(3, content, s).map { it.id }, "what they met in it doesn't turn its order round"); Sessions.end(3, s); assertEquals(4, Sessions.next(s))
    }

    @Test fun fromThirtySixOnThePairChooses() {
        val s = store(); val mine = listOf("point:animals", "busy:park", "phonemes:voiced_asp", "strip:rain")
        Sessions.choose(35, mine, s); assertTrue(s.sessions.isEmpty()); assertEquals("strip:ticket", Sessions.parts(35, content, s).first { it.slot == Slot.STRIP }.id)
        Sessions.choose(36, mine, s); val p = Sessions.parts(36, content, s); assertTrue(p.map { it.id }.containsAll(mine)); assertEquals(6, p.size); assertEquals(1, Sessions.next(store()))
        assertEquals(mine.toSet(), Sessions.chosen(36, content, s).toSet()); s.hold(36); assertTrue(s.sessions.getValue(36).over); Sessions.again(36, s); assertEquals(mine, s.sessions.getValue(36).chosen)
        // With nothing new chosen the plan's stays, and there is always sound work and a situation.
        Sessions.choose(37, listOf("strip:rain"), s); assertEquals(Sessions.ALL[36].new.size, Sessions.parts(37, content, s).count { it.slot == Slot.NEW }); assertEquals(1, Sessions.parts(37, content, s).count { it.slot == Slot.SOUND })
        val pool = Sessions.choices(Slot.NEW, content, s).map { it.id }; assertEquals(pool.size, pool.distinct().size); assertTrue(pool.indexOf("point:animals") > pool.indexOf("point:people")); assertEquals(57, Sessions.choices(Slot.STRIP, content, s).size)
    }

    @Test fun choosingDoesNotBeginASession() { val s = store(); Sessions.choose(38, listOf("point:sky"), s); assertEquals(1, Sessions.next(s)); assertNull(Sessions.today(s)) }

    @Test fun somebodyWhoOnlyListensIsNeverAskedToSpeak() {
        val s = store(listenOnly = true); for (n in 1..40) { for (p in Sessions.parts(n, content, s)) s.play(n, p); assertTrue(s.sessions.getValue(n).over); day++ }
        assertEquals(emptyList(), asked.filter { it.third == Doing.NAME || it.third == Doing.TELL || it.third == Doing.RECALL })
    }

    @Test fun aPackIsMetOneByOneAndAskedFor() {
        for (p in content.pointing) { val l = Sessions.script(1, p.key, content, store(), 11); val met = mutableSetOf<String>()
            for (w in l.map { it.split(' ') }) if (w[0] == "meet") met += w[1] else { assertEquals("ask", w[0]); assertTrue(w[1] in met, "${p.id}: ${w[1]}"); val board = w[2].split(','); assertTrue(w[1] in board && board.size in 2..4, "${p.id}: $w"); assertEquals(board.size, board.distinct().size); board.filter { it != w[1] }.forEach { assertFalse(packs.getValue(it).clashes(packs.getValue(w[1])), "$w") } }
            assertEquals(p.items.size, met.size); assertTrue(p.items.all { i -> l.count { it.startsWith("ask ${i.picture} ") } >= 1 }) }
    }

    @Test fun commandsComeInAnOrderThatMakesSense() {
        for (r in content.routines) { val l = Sessions.script(1, r.key, content, store(), 5); var state = mapOf<String, String>(); assertTrue(l.size < 60, "${r.id} ${l.size}")
            for (c in l.map { r.commands[it.split(' ')[2].toInt()] }) { assertTrue(c.fits(state), "${r.id}: ${c.line.en}"); state = state + c.makes }
            assertTrue(r.commands.indices.all { "do ${r.id} $it" in l }, r.id) }
    }

    @Test fun whatAPairDidIsKeptAndMerged() {
        val s = store(); s.hold(1); Sessions.choose(36, listOf("point:sky", "strip:rain"), s); Sessions.open(2, "hello", s)
        val back = store(); back.merge(s.export()); assertEquals(s.sessions.toMap(), back.sessions.toMap())
    }
}
