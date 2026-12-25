package app.guftagu

import kotlin.test.*

class CourseTest {
    private val content = Content { testFiles.getValue(it) }
    private val units = content.course
    private fun store(day: Long, done: Map<String, Long> = emptyMap(), memory: List<String> = emptyList()) = Store(null, { day }) {}.also { s ->
        done.forEach { (k, v) -> s.finished[k] = v }; memory.forEach { s.memory["$it:L"] = Memory(3.0, 5.0, day - 1, day + 5, 1, 0) }
    }
    private fun lib(id: String, title: String, seconds: Float) = content.clips.first { it.id == "khana" }.copy(id = id, title = title, seconds = seconds)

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

    /** The web version knows a question only in Urdu until the recording's text is here. It is one question all the same. */
    @Test fun aQuestionIsTheSameBeforeItsTextIsHere() {
        val bare = Line("سوال", "", "", ""); val full = bare.copy(hi = "सवाल", ro = "sawaal")
        val answers = listOf(bare, bare, full, full).mapIndexed { i, q -> lib("q$i", "Cooking", 20f + i).copy(ask = q) }
        val aim = Aim(1000f); val other = lib("other", "Cooking", 3000f).copy(ask = Line("دوسرا", "", "", ""))
        assertTrue(answers.all { aim.miss(it) < aim.miss(other) }, "the other question is the last choice")
        val got = Course.set(answers + other, aim, emptyMap(), 10, size = 3)
        assertEquals(2, got.count { it.ask?.ur == bare.ur }, got.map { it.id }.toString())
    }

    /** With a unit's own story done, the longer ones come, the easiest first, but not for beginners. */
    @Test fun longerStoriesFollow() {
        val first = units.first(); val own = first.steps.filter { it.startsWith("story:") }.associateWith { 1L }
        for (level in 0..3) { val s = store(10, own); s.update { it.copy(level = level) }
            val got = Course.plan(content, emptyList(), s).story
            if (level == 1) assertTrue(content.stories.any { "story:${it.id}" == got }, got) else assertEquals("story:${content.tales[0].id}", got)
            s.finish(got); assertEquals(got, Course.plan(content, emptyList(), s).story, "the same all day") }
        val all = store(10, content.allStories.associate { "story:${it.id}" to 1L }); assertTrue(Course.plan(content, emptyList(), all).story in all.finished)
    }

    /** Practising each day's plan must reach the end, with the plan steady through the day. */
    @Test fun aLearnerGetsThroughIt() {
        val library = units.flatMap { it.topics }.flatMapIndexed { i, t -> (1..3).map { lib("x$i-$it", t, 20f * it + i) } }
        var day = 1L; val s = Store(null, { day }) {}; val seen = mutableListOf<String>(); val heard = mutableListOf<String>()
        while (day < 200) {
            val p = Course.plan(content, library, s); val u = p.unit ?: break
            if (seen.lastOrNull() != u.id) seen += u.id
            assertTrue(s.finished["clip:${p.clip.id}"]?.let { day - it >= Course.REST } ?: true, "nothing again without a rest, on day $day"); heard += p.clip.id
            Queue.newPhrases(content, s.memory, emptySet(), s.settings.unit).take(8).forEach { s.memory["${it.id}:L"] = Memory(3.0, 5.0, day, day + 5, 1, 0) }
            for (k in listOf("clip:${p.clip.id}", p.work, p.story)) { s.finished[k] = day; val now = Course.plan(content, library, s); assertTrue(k in listOf("clip:${now.clip.id}", now.work, now.story), "$k stays ticked on day $day") }
            day++
        }
        assertEquals(units.map { it.id }.sorted(), seen.sorted()); assertEquals(units.map { it.id } - "calls", seen - "calls"); assertTrue(day in 15..60, "took $day days")
        assertTrue(heard.any { it.startsWith("x") }, "library recordings come up too")
        val c = content.clips.associateBy { it.id }; assertTrue(heard.mapNotNull { c[it] }.toSet().size >= 7, "and the app's own that suit")
    }

    @Test fun libraryRecordingsJoinByTopic() {
        val food = units.first { it.id == "food" }; val l = listOf(lib("a", "Cooking", 55f), lib("b", "Health", 30f), lib("c", "Ordering food", 32f))
        assertEquals(listOf("c", "a"), food.recordings(l).map { it.id })
        val done = content.clips.associate { "clip:${it.id}" to 1L }
        assertEquals("c", Course.clip(content, l, food, done, 9).id)
        assertEquals("b", Course.clip(content, l, food, done + ("clip:c" to 2L), 9).id, "another theme after two on food")
        assertEquals("a", Course.clip(content, l, food, done + mapOf("clip:c" to 2L, "clip:b" to 3L), 9).id)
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
        val after = Ladder.goal(l, done, listOf("r0", "r1", "r2").associateWith { Heard(Felt.HARD, 0, 3) }); assertTrue(after in 25f..45f, "gently: $after")
    }

    /** Someone who says they're just starting isn't given what someone very comfortable is, and use corrects a wrong guess. */
    @Test fun theLevelDecidesAndUseCorrectsIt() {
        val common = content.common.keys.toList()
        // Recordings of twenty words, half of them among the commonest and half from further and further down the list.
        fun clip(rank: Int, seconds: Float, n: Int) = content.clips[0].let { c -> c.copy(id = "w$rank-$n", title = "Health", seconds = seconds, segments = listOf(c.segments[0].copy(line = Line((common.drop(10).take(10) + common.drop(rank).take(10)).joinToString(" "), "", "", "")))) }
        val library = listOf(300, 700, 1200, 2000, 3500, 5500).flatMap { r -> listOf(8f, 15f, 30f, 60f, 120f).flatMap { s -> (0..3).map { clip(r, s + it, (s * 10).toInt() + it) } } }
        fun live(level: Int, days: Int, felt: (Clip) -> Felt): List<Clip> { var day = 1L; val s = Store(null, { day }) {}; s.update { it.copy(level = level) }
            return List(days) { val c = Course.plan(content, library, s).clip; s.rate(c.id, felt(c), 3, 3); s.finish("clip:${c.id}"); day++; c } }
        val new = live(1, 7) { Felt.RIGHT }; assertTrue(new.all { it.need(common.withIndex().associate { (i, w) -> w to i }) < 1300 && it.seconds < 40 }, new.map { it.id }.toString())
        assertTrue(live(4, 7) { Felt.RIGHT }.last().seconds > 50)
        // They said comfortable, but only the easiest go well.
        val last = live(3, 20) { if (it.need(content.common) > 900) Felt.HARD else Felt.RIGHT }.takeLast(6); assertTrue(last.count { it.need(content.common) > 900 } <= 2, last.map { it.id }.toString())
    }

    /** One finished and another reported before its end: these once had dates of two kinds and couldn't be put in order. */
    @Test fun oneFinishedAndAnotherReported() {
        val s = Store(null, { 20446L }) {}; val (a, b) = content.clips
        s.finish("clip:${a.id}"); s.heard[a.id] = Heard(Felt.RIGHT); s.heard[b.id] = Heard(fault = Fault.SOUND)
        assertTrue(Ladder.aim(content, emptyList(), s).seconds > 0); Course.plan(content, emptyList(), s)
    }

    /** On the first day nothing has been downloaded, and the app has only its own fourteen. */
    @Test fun aFirstDayWithoutDownloads() {
        for (level in 0..4) { var day = 1L; val s = Store(null, { day }) {}; s.update { it.copy(level = level) }
            val first = List(3) { Course.plan(content, emptyList(), s).also { p -> s.finish("clip:${p.clip.id}"); day++ } }
            assertTrue(first[0].clip.seconds < 20 && first[0].work.startsWith("talk:"), "level $level: ${first[0]}"); assertTrue(first.all { it.clip.seconds < 40 }, "level $level: ${first.map { it.clip.id }}"); println("level $level: ${first.map { it.clip.id + " " + it.clip.seconds }}") }
    }

    @Test fun interestsAndLeanShowUp() {
        val lib = listOf("Cooking", "Health", "Technology").flatMap { t -> (0..9).map { lib("${t.take(2)}$it", t, 30f + it) } } + (0..9).map { lib("h$it", "Health", 30f + it).copy(file = "/packs/lucknow-hindi/h$it.ogg") }
        var day = 1L; val s = Store(null, { day }) {}; s.update { it.copy(level = 4, interests = setOf("Food"), lean = "hi") }; content.clips.forEach { s.finished["clip:${it.id}"] = 0L }
        val picks = List(8) { Course.plan(content, lib, s).clip.also { s.finish("clip:${it.id}"); day++ } }
        assertTrue(picks.count { it.title == "Cooking" } >= 3, picks.map { it.id }.toString()); assertTrue(picks.any { it.id.startsWith("h") })
        assertEquals(listOf(Script.DEVANAGARI), Course.scripts(content, s)); s.update { it.copy(noReading = true) }; assertTrue(Course.scripts(content, s).isEmpty())
        assertEquals(s.settings, Store(s.export(), { day }) {}.settings, "answers are backed up")
    }

    /** A beginner is never offered speaking at length, so it can't hold up their course. */
    @Test fun beginnersGetThroughToo() {
        var day = 1L; val s = Store(null, { day }) {}; s.update { it.copy(level = 1) }; val seen = mutableSetOf<String>()
        while (day < 200) { val p = Course.plan(content, emptyList(), s); seen += (p.unit ?: break).id; assertTrue(p.work.startsWith("talk:")); p.unit!!.phrases.filter { "$it:L" !in s.memory }.take(4).forEach { s.memory["$it:L"] = Memory(3.0, 5.0, day, day + 5, 1, 0) }
            listOf("clip:${p.clip.id}", p.work, p.story).forEach(s::finish); day++ }
        assertTrue(seen.size >= units.size - 1, "all but the long phone calls: $seen"); assertTrue(day < 199, "took $day days")
    }

    @Test fun findsAWordInRealTalk() {
        val c = content.clips; val word = "کبھی کبھی"
        val found = Examples.find(word, c, content.common, 3000); assertEquals(found.map { it.clip.id }.toSet().size, found.size, "one line from each recording")
        c.forEach { x -> x.segments.forEach { seg -> val key = Examples.key(seg.line, c, content.common) ?: return@forEach
            val hits = Examples.find(key, c, content.common, 3000); assertTrue(hits.isNotEmpty(), key)
            hits.forEach { h -> val at = Examples.spot(h.segment.line.ur, key)!!; assertEquals(Content.words(key), Content.words(h.segment.line.ur.substring(at)), "whole words only") }
            val cut = Follow.cut(seg.line, Examples.spot(seg.line.ur, key)!!); assertTrue(cut.hi.isNotEmpty() && cut.ro.isNotEmpty(), "$key in ${seg.line}") } }
        assertNull(Examples.spot("یہ کام اچھا ہے", "کا"), "not inside another word")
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
