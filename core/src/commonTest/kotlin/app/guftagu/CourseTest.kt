package app.guftagu

import kotlin.test.*

class CourseTest {
    private val content = Content { testFiles.getValue(it) }
    private val units = content.course
    private fun store(day: Long, done: Map<String, Long> = emptyMap(), memory: List<String> = emptyList()) = Store(null, { day }) {}.also { s ->
        done.forEach { (k, v) -> s.finished[k] = v }; memory.forEach { s.memory["$it:L"] = Memory(3.0, 5.0, day - 1, day + 5, 1, 0) }
    }
    private fun lib(id: String, title: String, seconds: Float) = content.clips[0].copy(id = id, title = title, seconds = seconds)

    /** Anything new must be given a place, and nothing may be in two. */
    @Test fun everythingHasOnePlace() {
        assertEquals(content.decks.flatMap { it.phrases }.map { it.id }.sorted(), units.flatMap { it.phrases }.sorted())
        val all = content.clips.map { "clip:${it.id}" } + content.dialogues.map { "talk:${it.id}" } + content.stories.map { "story:${it.id}" } + content.topics.indices.map { "topic:$it" }
        assertEquals(all.sorted(), units.flatMap { it.steps }.sorted())
        units.flatMap { it.topics }.let { assertEquals(it.toSet().size, it.size) }
        assertEquals(units.size, units.map { it.id }.toSet().size)
        assertEquals(content.shows.map { it.id }.sorted(), units.flatMap { it.shows }.sorted())
        content.shows.forEach { w -> assertTrue(w.url.startsWith("https://")); for (d in 0L..5L) assertEquals(4, w.questions(d).toSet().size); assertNotEquals(w.questions(1), w.questions(2)) }
    }

    @Test fun unitsFollowInOrderUnlessChosen() {
        val first = units[0]; val done = first.steps.associateWith { 1L }
        assertEquals(first, Course.current(units, "", emptyMap(), emptyMap()))
        val s = store(10, done, first.phrases)
        assertEquals(units[1], Course.current(units, "", s.memory, s.finished))
        assertEquals("food", Course.current(units, "food", s.memory, s.finished)!!.id)
        assertEquals(units[1], Course.current(units, "welcome", s.memory, s.finished), "a finished choice gives way")
        val all = store(10, units.flatMap { it.steps }.associateWith { 1L }, units.flatMap { it.phrases })
        assertNull(Course.plan(content, emptyList(), all).unit); assertNull(Course.current(units, "food", all.memory, all.finished))
    }

    @Test fun newPhrasesFollowTheChosenUnit() {
        val q = Queue.build(content, emptyMap(), emptySet(), 0, 8, 5, unit = "food")
        assertTrue(q.all { it.phrase.id in units.first { u -> u.id == "food" }.phrases }); assertTrue(q.map { it.phrase.deck }.toSet().size >= 4)
        assertEquals(156, Queue.newPhrases(content, emptyMap(), emptySet(), "food").size)
    }

    /** Practising each day's plan must reach the end, with the plan steady through the day. */
    @Test fun aLearnerGetsThroughIt() {
        val library = units.flatMap { it.topics }.flatMapIndexed { i, t -> (1..3).map { lib("x$i-$it", t, 20f * it + i) } }
        var day = 1L; val s = Store(null, { day }) {}; val seen = mutableListOf<String>(); val heard = mutableListOf<String>()
        while (day < 200) {
            val p = Course.plan(content, library, s); val u = p.unit ?: break
            if (seen.lastOrNull() != u.id) seen += u.id
            assertNull(s.finished["clip:${p.clip.id}"], "a new recording on day $day"); heard += p.clip.id
            Queue.newPhrases(content, s.memory, emptySet(), s.settings.unit).take(8).forEach { s.memory["${it.id}:L"] = Memory(3.0, 5.0, day, day + 5, 1, 0) }
            for (k in listOf("clip:${p.clip.id}", p.work, p.story)) { s.finished[k] = day; val now = Course.plan(content, library, s); assertTrue(k in listOf("clip:${now.clip.id}", now.work, now.story), "$k stays ticked on day $day") }
            day++
        }
        assertEquals(units.map { it.id }, seen); assertTrue(day in 15..60, "took $day days")
        assertTrue(heard.any { it.startsWith("x") }, "library recordings come up too")
        assertTrue(content.clips.all { it.id in heard })
    }

    @Test fun libraryRecordingsJoinByTopic() {
        val food = units.first { it.id == "food" }; val l = listOf(lib("a", "Cooking", 90f), lib("b", "Health", 30f), lib("c", "Ordering food", 32f))
        assertEquals(listOf("c", "a"), food.recordings(l).map { it.id })
        val done = food.clips.associate { "clip:$it" to 1L }
        assertEquals("c", Course.clip(content, l, food, done, 9).id)
        assertEquals("a", Course.clip(content, l, food, done + ("clip:c" to 2L), 9).id)
        assertEquals("b", Course.clip(content, l, food, done + mapOf("clip:c" to 2L, "clip:a" to 3L), 9).id, "another theme rather than a repeat")
    }

    @Test fun choiceIsBackedUp() { val s = store(1); s.update { it.copy(unit = "food") }; assertEquals("food", Store(s.export(), { 1L }) {}.settings.unit) }

    @Test fun ratingsChangeTheLength() {
        val l = (0 until 400).map { lib("r$it", "Health", 10f + it) }
        val built = content.clips.associate { "clip:${it.id}" to 0L }
        fun after(felt: Felt?, right: Int): Float {
            val done = HashMap(built); val heard = HashMap<String, Heard>()
            for (day in 100L until 110L) { val c = Course.clip(content, l, null, done, day, heard); assertTrue(c.id.startsWith("r")); done["clip:${c.id}"] = day; heard[c.id] = Heard(felt, right, 3) }
            return Ladder.goal(l, done, heard)
        }
        assertEquals(80f, after(null, 3), "as before without a rating"); assertEquals(80f, after(Felt.RIGHT, 3))
        assertEquals(230f, after(Felt.EASY, 3)); assertEquals(130f, after(Felt.EASY, 0), "answers disagree")
        assertEquals(15f, after(Felt.HARD, 3)); assertEquals(15f, after(Felt.HARD, 0), "never shorter than this")
        // Three hard ones early on only set the climb back; it goes on from there.
        val done = (0 until 12).associate { "clip:r$it" to it.toLong() }
        assertEquals(60f, Ladder.goal(l, done, listOf("r0", "r1", "r2").associateWith { Heard(Felt.HARD, 0, 3) }))
    }

    @Test fun hardOnesReturnAndFaultyOnesDont() {
        val l = listOf(lib("a", "Health", 30f), lib("b", "Health", 40f), lib("c", "Health", 50f)); val s = store(30)
        content.clips.forEach { s.finished["clip:${it.id}"] = 1L }
        s.finished["clip:a"] = 15L; s.rate("a", Felt.HARD, 0, 3)
        fun pick(day: Long) = Course.clip(content, l, null, s.past(), day, s.heard).id
        assertEquals("a", pick(30)); assertTrue(pick(31) != "a", "not every day"); assertTrue(pick(24) != "a", "rests first")
        s.rate("a", null, 3, 3); assertTrue(pick(30) != "a", "only until it's heard again")
        s.rate("a", Felt.HARD, 0, 3); s.flag("a", Fault.SOUND); assertTrue(pick(30) != "a")
        // A hidden recording neither returns nor holds up its unit, even one of the app's own.
        val u = units.first { it.clips.isNotEmpty() }; val own = u.clips.first(); val s2 = store(9)
        u.steps.forEach { s2.finished[it] = 1L }; u.phrases.forEach { s2.memory["$it:L"] = Fsrs.review(null, Grade.GOOD, 1) }; s2.finished.remove("clip:$own")
        assertEquals(u.size() - 1, u.done(s2.memory, s2.past())); s2.flag(own, Fault.WORDS); assertEquals(u.size(), u.done(s2.memory, s2.past()))
        content.clips.forEach { c -> if (c.id != own) s2.finished["clip:${c.id}"] = 2L }
        assertTrue(Course.clip(content, emptyList(), null, s2.past(), 9, s2.heard).id != own)
    }

    @Test fun ratingsAreBackedUpAndShared() {
        val s = store(1); s.rate("x", Felt.HARD, 1, 3); s.flag("y", Fault.SOUND)
        val t = Store(s.export(), { 1L }) {}; assertEquals(s.heard.toMap(), t.heard.toMap()); assertEquals(setOf("y"), t.hidden)
        assertEquals("guftagu-recordings 1\ny - 0/0 sound\nx hard 1/3 -", t.report())
        assertEquals("guftagu-recordings 1\ny - 0/0 sound", t.report(1), "a short report keeps the faults")
        t.flag("y", null); assertEquals(setOf("x"), t.heard.keys.toSet())
        val old = Store(s.export().replace("\"heard\"", "\"unknown\""), { 1L }) {}; assertTrue(old.heard.isEmpty()); assertTrue(old.settings.showUr, "older backups still open")
    }
}
