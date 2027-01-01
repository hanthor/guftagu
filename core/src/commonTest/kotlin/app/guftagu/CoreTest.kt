package app.guftagu

import kotlin.test.*

class CoreTest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun contentIsComplete() {
        assertEquals(26, content.decks.size)
        assertEquals(610, content.decks.sumOf { it.phrases.size })
        val ids = content.decks.flatMap { it.phrases }.map { it.id } + content.talkPhrases.values.flatten().map { it.id }
        assertEquals(ids.size, ids.toSet().size, "ids are unique")
        content.dialogues.forEach { d ->
            assertTrue(d.turns.size >= 3, d.id)
            d.turns.forEach { t ->
                assertEquals(listOf('+', '~', '-'), t.replies.map { it.quality }, "${d.id}: ${t.goal}")
                assertTrue(t.replies.all { it.line.note.isNotBlank() })
            }
        }
        assertEquals(9, content.stories.size); assertTrue(content.stories.all { it.credit == null })
        assertEquals(22, content.longer.size); assertEquals(8, content.fables.size); assertEquals(30, content.tales.size); assertEquals(content.allStories.size, content.allStories.map { it.id }.toSet().size)
        content.fables.forEach { s -> s.credit!!.run { assertTrue(hindi.isEmpty() && cover == "E. Boyd Smith" && url.startsWith("https://archive.org/details/"), s.id) } }
        content.longer.forEach { s -> s.credit!!.run { assertTrue(author.isNotBlank() && url.startsWith("https://storyweaver.org.in/stories/"), s.id) } }
        content.tales.map { it.load(content.common) }.let { assertEquals(it.sorted(), it, "the easiest first") }
        content.allStories.forEach { s ->
            assertEquals(6, s.questions.flatMap { it.options }.toSet().size, s.id)
            assertTrue(s.questions.size == 2 && s.questions.all { it.options.size == 3 } && s.vocab.size == 3 && s.lines.size >= 6)
        }
        content.decks.filter { it.id in setOf("poetry", "dohe") }.flatMap { it.phrases }.forEach { p -> listOf(p.line.ur, p.line.hi, p.line.ro).forEach { assertEquals(2, it.lines().size, p.id) } }
        assertEquals(12, content.topics.size)
        assertEquals(listOf(15, 12), Script.entries.map { content.lessons.getValue(it).size })
    }

    @Test fun everyLineHasEachScriptAndResolvesGender() {
        val lines = content.phrases.values.map { it.line } + content.allStories.flatMap { s -> s.lines + s.vocab + s.questions.map { it.line } } +
            content.topics.map { it.line } + content.clips.flatMap { c -> c.segments.map { it.line } + c.vocab + c.questions.map { it.line } } + content.dialogues.flatMap { d -> d.turns.flatMap { t -> t.replies.map { it.line } + t.partner } }
        lines.forEach { l ->
            for (f in listOf(true, false)) l.forSpeaker(f).run {
                listOf(ur, hi, ro, en).forEach { assertTrue(it.isNotBlank() && '{' !in it && '}' !in it, l.en) }
            }
        }
        assertEquals("rahi", Line("", "", "{raha/rahi}", "").forSpeaker(true).ro)
    }

    @Test fun followsTheVoiceAcrossScripts() {
        fun at(a: String, b: String, word: String) = Follow.range(a, b, a.indexOf(word))?.let(b::substring)
        val hi = "आपका इस्म-ए-शरीफ़?"; val ur = "آپ کا اسمِ شریف؟"
        assertEquals("آپ کا", at(hi, ur, "आपका")); assertEquals("اسمِ شریف؟", at(hi, ur, "इस्म")); assertEquals("आपका", at(ur, hi, "کا"))
        val lines = (content.phrases.values.map { it.line } + content.allStories.flatMap { it.lines } + content.dialogues.flatMap { d -> d.turns.flatMap { t -> t.replies.map { it.line } + t.partner } }).map { it.forSpeaker(false) }
        var missed = 0; var all = 0
        lines.forEach { l -> for (b in listOf(l.ur, l.ro)) { val m = Follow.match(l.hi, b); all += m.size; missed += m.count { it.isEmpty() }
            assertTrue(m.filterNot { it.isEmpty() }.zipWithNext().all { (x, y) -> x.first <= y.first && x.last <= y.last }, l.en) } }
        assertTrue(missed * 50 < all, "$missed of $all words unmatched")
        // Where the scripts divide words alike, each word should answer to its own twin.
        val alike = lines.filter { l -> l.hi.split(Regex("\\s+")).size == l.ur.split(Regex("\\s+")).size }
        val off = alike.sumOf { l -> Follow.match(l.hi, l.ur).withIndex().count { (i, r) -> i !in r } }
        println("FOLLOW missed $missed of $all, off $off of ${alike.sumOf { it.hi.split(" ").size }}")
        assertTrue(off * 25 < alike.sumOf { it.hi.split(" ").size }, "$off off")
    }

    @Test fun recordingsClimbAndTimingsFit() {
        assertEquals(14, content.clips.size)
        assertEquals(content.clips.map { it.seconds }.sorted(), content.clips.map { it.seconds }, "each is at least as long as the last")
        content.clips.forEach { c ->
            assertTrue(c.questions.isNotEmpty() && c.questions.all { it.options.toSet().size == 3 } && c.vocab.isNotEmpty(), c.id)
            assertTrue(c.segments.zipWithNext().all { (a, b) -> a.start < a.end && a.end <= b.start + 0.25f && a.start < b.start }, c.id)
            assertTrue(c.segments.first().start >= 0 && c.segments.last().end <= c.seconds, c.id)
            c.segments.forEach { assertTrue(it.speaker < maxOf(c.roles.size, 1) && ": " !in it.line.ro.take(3), c.id) }
        }
        assertEquals(setOf(0, 1), content.clips.last().segments.map { it.speaker }.toSet())
    }

    @Test fun buildUpGrowsToTheWhole() {
        for (n in 1..60) {
            val passes = buildUp(n)
            passes.forEach { p -> assertEquals((0 until n).toList(), p.flatten(), "every segment once, in order") }
            assertEquals(1, passes.last().size)
            assertTrue(passes.first().size <= 8 && passes.size <= 4)
            assertTrue(passes.map { it.size }.zipWithNext().all { (a, b) -> b < a })
        }
        assertEquals(listOf(6, 3, 1), buildUp(6).map { it.size })
    }

    @Test fun fsrsBehaves() {
        val iv = Grade.entries.map { Fsrs.review(null, it, 0).due }
        assertEquals(listOf(1L, 1L, 2L, 8L), iv)
        var m = Fsrs.review(null, Grade.GOOD, 0)
        val gaps = (1..6).map { val t = m.due; m = Fsrs.review(m, Grade.GOOD, t); m.due - t }
        assertEquals(gaps.sorted(), gaps, "intervals grow")
        assertTrue(gaps.last() > 60, "$gaps")
        assertEquals(Fsrs.recall(Memory(10.0, 5.0, 0, 10), 10), 1e-6, 0.9)
        val lapsed = Fsrs.review(m, Grade.AGAIN, m.due)
        assertTrue(lapsed.stability < m.stability && lapsed.difficulty > m.difficulty && lapsed.lapses == 1)
    }

    @Test fun threeMonthsOfPractice() {
        var today = 1000L
        val store = Store(null, { today }) {}
        var worst = 0
        repeat(90) { d ->
            val q = Queue.build(content, store.memory, store.playedDialogues(), store.log().fresh, 8, today)
            worst = maxOf(worst, q.size)
            assertEquals(q.size, q.map { it.phrase.id }.toSet().size, "no phrase twice in a day")
            q.filter { it.mode == Mode.SPEAK && !it.isNew }.forEach { assertTrue("${it.phrase.id}:L" in store.memory) }
            q.forEachIndexed { i, c -> store.grade(c, if (i % 10 == 9) Grade.AGAIN else Grade.GOOD) }
            assertTrue(Queue.build(content, store.memory, store.playedDialogues(), store.log().fresh, 8, today)
                .none { it.isNew }, "queue is empty after finishing it")
            if (q.isEmpty()) store.finish("story:nawab")
            if (d % 6 == 0) content.dialogues.getOrNull(d / 6)?.let { store.finish("talk:${it.id}") }
            assertEquals(d + 1, store.streak())
            today++
        }
        val met = store.memory.keys.count { it.endsWith(":L") }; assertTrue(met > content.phrases.size / 2, "most phrases met, new ones waiting while reviews pile up: $met of ${content.phrases.size}")
        assertTrue(worst <= Queue.MAX_REVIEWS + 8, "daily load stays sane: $worst")
        println("90 days simulated, heaviest day $worst cards")
    }

    @Test fun finishedQueueStaysFinished() {
        val store = Store(null, { 50L }) {}
        fun q() = Queue.build(content, store.memory, emptySet(), store.log().fresh, 8, 50)
        assertEquals(8, q().size)
        assertTrue(q().map { it.phrase.id }.all { it in content.course[0].phrases }, "course order")
        q().forEach { store.grade(it, Grade.AGAIN) }
        assertEquals(0, q().size)
    }

    @Test fun aMarkFromANotificationCountsOnce() {
        var today = 50L
        val store = Store(null, { today }) {}
        val (first, second) = PhraseCards.waiting(content, store)
        assertEquals(first, PhraseCards.mark(content, store, first.key, Grade.GOOD))
        assertEquals(1, store.log().reviews); assertTrue(first.key in store.memory)
        fun refused(key: String) {
            val before = store.export()
            assertNull(PhraseCards.find(content, store, key))
            assertNull(PhraseCards.mark(content, store, key, Grade.AGAIN))
            assertEquals(before, store.export(), "nothing is counted")
        }
        refused(first.key)
        store.grade(second, Grade.GOOD)   // answered in the app while its notification waits
        refused(second.key)
        refused("nonsense:L")
        today = store.memory.getValue(first.key).due
        assertNotNull(PhraseCards.mark(content, store, first.key, Grade.HARD), "due again, so it counts again")
        refused(first.key)
    }

    @Test fun backupRoundTripsAndBadBackupIsHarmless() {
        val a = Store(null, { 5L }) {}
        a.grade(Card(content.phrases.getValue("t01"), Mode.LISTEN, true), Grade.GOOD)
        a.finish("talk:mehmaan"); a.addTime(90); a.scriptAnswer("آپ", false); a.update { it.copy(feminine = true, newPerDay = 5) }
        val b = Store(a.export(), { 5L }) {}
        assertEquals(a.memory.toMap(), b.memory.toMap()); assertEquals(a.days.toMap(), b.days.toMap())
        assertEquals(a.settings, b.settings); assertEquals(a.finished.toMap(), b.finished.toMap()); assertEquals(2, b.scriptMisses["آپ"])
        assertFails { b.restore("{\"memory\":{}}") }
        assertEquals(a.memory.toMap(), b.memory.toMap())
        assertTrue(Store("garbage", { 5L }) {}.memory.isEmpty())
    }

    @Test fun matchingIsForgivingButNotBlind() {
        val l = content.phrases.getValue("t18").line
        assertEquals(1f, Match.compare(l.ur, l).score); assertEquals(1f, Match.compare(l.hi, l).score)
        assertEquals(1f, Match.compare("घर में सब खैरियत से हैं", l).score, "nuqta dropped by recogniser")
        assertTrue(Match.compare("घर में सब ठीक है", l).score in 0.4f..0.8f)
        assertTrue(Match.compare("मुझे चाय चाहिए", l).score < 0.35f)
        assertEquals(0f, Match.compare("", l).score)
    }

    @Test fun queueIgnoresReadingMemoryEntries() {
        val store = Store(null, { 50L }) {}
        store.memory["آپ:R"] = Memory(0.212, 6.4, 49L, 50L, 1, 0)
        val q = Queue.build(content, store.memory, emptySet(), 0, 8, 50L)
        assertEquals(8, q.size)
        assertTrue(q.none { it.key.endsWith(":R") })
    }
}
