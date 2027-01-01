package app.guftagu

import kotlin.test.*

class UnseenTest {
    private val stories = Unseen.stories
    private var day = 100L
    private val store = Store(null, { day }) {}

    @Test fun everyPictureIsToldTwiceAsItHappensAndInThePast() {
        assertEquals(12, stories.size); assertEquals(stories.size, stories.map { it.id }.toSet().size)
        val pictures = Wordless.STORIES.associate { it.id to it.pages.size }; val words = Words(testFiles.getValue("urdu.txt"))
        for (s in stories) {
            assertEquals(pictures[s.id], s.now.size, s.id); assertEquals(s.now.size, s.then.size, s.id); assertNotNull(words.find(s.title, devanagari = true), s.title)
            assertEquals(Together.story(s.id).pages, s.pages, "the learner's own telling finds its pictures by these"); assertEquals(s.pages, NewWords.pages(s.pages[0]))
            for (l in s.now + s.then) {
                assertTrue(l.ur.last() in "۔؟!" && l.hi.last() in "।?!" && l.ro.last() in ".?!", "$l"); assertTrue(l.ur.none { it in 'ऀ'..'ॿ' } && l.hi.none { it in '؀'..'ۿ' } && l.ro.all { it.code < 128 }, "$l")
            }
            assertEquals(s.now.size * 2, (s.now + s.then).map { it.ro }.toSet().size)
            // Told as it happens, every part has an "is" or an "are". Once it's over, no sentence ends in one.
            fun present(l: Line) = l.ro.split('.', '!', '?', ' ').any { it in setOf("hai", "hain", "raha", "rahi", "rahe") }
            assertTrue(s.now.all(::present), s.id); assertTrue(s.then.none { l -> l.ro.split('.', '!', '?').any { it.trim().endsWith(" hai") || it.trim().endsWith(" hain") } }, s.id)
        }
        for (g in Unseen.Stage.entries.filter { it.guide != null }) assertTrue(Unseen.guide(g)!!.ur.isNotBlank())
    }

    @Test fun itIsHeardThenSeenThenToldWholeInThePast() = repeat(40) { seed ->
        val s = stories[seed % stories.size]; val r = UnseenRun(s, seed); val n = s.pages.size; var before = -1f
        fun grew() { assertTrue(r.progress > before); before = r.progress }
        for (i in 0 until n) { grew(); assertEquals(Unseen.Stage.NOW, r.stage); assertFalse(r.finding); assertEquals(listOf(s.now[i]), r.say); r.tap(0); r.goOn() }
        assertNotEquals(r.board, r.board.sorted(), "the order gives nothing away"); val first = r.board
        for (i in 0 until n) { grew(); assertEquals(Unseen.Stage.FIND, r.stage); assertEquals(listOf(s.now[i]), r.say); r.goOn(); r.tap(r.part!!) }
        grew(); assertEquals(Unseen.Stage.SEEN, r.stage); assertEquals(n to n, r.right to r.total); assertEquals(r.board.sorted(), r.board)
        r.keep(store, emptyMap(), 100); assertTrue(s.first in store.finished); assertFalse(s.key in store.finished && seed < stories.size)
        r.goOn(); grew(); assertEquals(s.then, r.say); r.goOn(); assertNotEquals(first, r.board)
        val parts = List(n) { grew(); assertEquals(listOf(s.then[r.part!!]), r.say); r.part!!.also(r::tap) }
        assertEquals((0 until n).toSet(), parts.toSet()); assertNotEquals(parts.sorted(), parts, "the past has to be understood, not counted off")
        grew(); assertEquals(Unseen.Stage.END, r.stage); assertEquals(1f, r.progress); assertEquals(n, r.right); r.keep(store, emptyMap(), 100); assertTrue(s.key in store.finished)
    }

    @Test fun aMissIsSaidAgainAndCountsOnce() {
        val r = UnseenRun(stories[0], 7); repeat(6) { r.goOn() }; r.tap(3); r.tap(3); r.tap(5); assertEquals(setOf(3, 5), r.out); assertEquals(0, r.part); assertNull(r.hit)
        r.tap(0); assertEquals(0, r.hit); assertTrue(r.out.isEmpty()); assertEquals(0 to 1, r.right to r.total); for (i in 1..5) r.tap(i); assertEquals(5 to 6, r.right to r.total)
        r.goOn(); assertEquals(0, r.total, "the second half is counted by itself")
        val again = UnseenRun.replay(stories[0], 7, guided = false, whole = false, moves = "++++++3350"); assertEquals(1, again.n); assertEquals(0, again.hit)
    }

    @Test fun aGuideLooksFirstTellsInAnyOrderAndSaysWhetherItIsRight() {
        val r = UnseenRun(stories[1], 3, guided = true); assertEquals(Unseen.Stage.LOOK, r.stage); assertTrue(r.say.isEmpty()); repeat(7) { r.goOn() }
        assertEquals(Unseen.Stage.FIND, r.stage); assertNull(r.part); r.tap(4); r.tap(2); assertEquals(4, r.pointed); r.say(false); assertEquals(setOf(4), r.out); r.tap(4); assertNull(r.pointed)
        r.tap(2); r.say(true); assertEquals(setOf(2), r.told); r.tap(2); assertNull(r.pointed, "it has been told"); for (i in listOf(5, 0, 1, 3, 4)) { r.tap(i); r.say(true) }
        assertEquals(Unseen.Stage.SEEN, r.stage); assertEquals(5 to 6, r.right to r.total); r.keep(store, emptyMap(), 100); assertTrue(store.words.isEmpty(), "what the guide said isn't known")
        assertEquals(Unseen.Stage.WHOLE, UnseenRun(stories[1], 3, guided = true, whole = true).stage)
    }

    @Test fun theRestOfAStoryWaitsForAnotherDay() {
        val a = stories[0]; assertEquals(a.first, Unseen.next(store, day)); store.finish(a.first); assertNull(Unseen.next(store, day)); assertEquals(a.id, Unseen.order(store).first().id)
        day++; assertEquals(a.key, Unseen.next(store, day)); assertNull(Unseen.next(store, day) { it == a.key }); store.finish(a.key); assertNull(Unseen.next(store, day)); assertEquals(a.id, Unseen.order(store).last().id)
        day += 3; store.finish("$TOGETHER:${stories[1].id}"); assertEquals(stories[2].first, Unseen.next(store, day), "one whose pictures they know can wait")
        stories.forEach { store.finish(it.key) }; assertNull(Unseen.next(store, day + 30))
    }
}
