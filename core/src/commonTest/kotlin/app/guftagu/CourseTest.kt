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
}
