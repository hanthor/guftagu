package app.guftagu

import kotlin.random.Random
import kotlin.test.*

class TogetherTest {
    private val content = Content { testFiles.getValue(it) }
    private val drawings = content.art.pictures.keys
    /** As if these were known from an earlier session. */
    private val SAY = listOf("chai", "friends", "rice")
    private fun store() = Store(null, { 100L }) {}
    private fun plan(s: Store, seed: Int, none: Boolean = false) = Together.plan(Together.choose(s, seed), seed, none, say = SAY)
    /** A session's steps, as they come if all goes well. */
    private fun steps(t: Together): List<TogetherStep> = generateSequence(t) { it.tap(true) }.takeWhile { it.step != null }.map { it.step!! }.toList()

    @Test fun everyStepHasBothSides() {
        assertEquals(48, Together.THINGS.size)
        assertEquals(32, Together.COMMANDS.size)
        assertEquals(16, Together.RESCUE.size)
        val all = (0..220).flatMap { steps(plan(store(), it)) + steps(plan(store(), it, none = true)) } +
            Together.TALES.flatMap { steps(Together.story(it.first)) } +
            Together.STRIPS.flatMap { steps(Together.situation(it.id)) + steps(Together.situation(it.id, listenOnly = true)) }
        assertEquals(Together.THINGS.size, all.filter { it.part == Doing.POINT }.map { it.id }.toSet().size); assertEquals(Together.COMMANDS.size, all.filter { it.part == Doing.DO }.map { it.id }.toSet().size)
        for (s in all) {
            (s.among + listOfNotNull(s.picture)).forEach { assertTrue(it in drawings, it) }
            if (s.part == Doing.POINT) { assertEquals(4, s.among.toSet().size); assertTrue(s.picture in s.among) }
            for (l in listOf(s.helper, s.learner, s.word)) {
                // The helper needs no English: each line is there in both scripts.
                assertTrue(l.ur.any { it in '\u0621'..'\u06d3' } && l.ur.none { it in 'A'..'z' || it in '\u0900'..'\u097f' }, l.ur)
                assertTrue(l.hi.any { it in '\u0900'..'\u097f' } && l.hi.none { it in 'A'..'z' || it in '\u0621'..'\u06d3' }, l.hi)
                assertTrue(l.en.isNotBlank() && l.ro.isNotBlank(), s.id)
            }
            // The learner isn't told the word they are to listen for.
            if (s.part.checked) assertFalse(s.word.en.substringAfterLast(' ') in s.learner.en.lowercase().split(' '), s.learner.en)
        }
    }

    @Test fun pointingComesBeforeSpeaking() {
        val l = steps(plan(store(), 5)); assertEquals(l.map { it.part }.sorted(), l.map { it.part }); assertEquals(setOf(Doing.POINT, Doing.DO, Doing.NAME, Doing.TALK), l.map { it.part }.toSet())
        assertEquals(SAY, l.filter { it.part == Doing.NAME }.map { it.picture }); assertNotEquals(l, steps(plan(store(), 6)))
    }

    @Test fun someoneWhoKnowsNothingMeetsEachWordFirst() {
        for (seed in 0..30) { val l = steps(plan(store(), seed, none = true)); assertEquals(listOf(Doing.MEET, Doing.POINT, Doing.DO, Doing.NAME, Doing.TALK), l.map { it.part }.distinct()); val met = l.filter { it.part == Doing.MEET }.map { it.picture!! }.toSet(); assertEquals(4, met.size)
            l.filter { it.part == Doing.POINT }.forEach { assertTrue(it.picture in met); assertTrue(met.containsAll(it.among)) } }
        val t = plan(store(), 1, none = true).tap(true); assertEquals(emptyList(), t.knew, "hearing a word once isn't knowing it")
    }

    @Test fun theHelpersTapsMoveThroughTheSessionAndWhatWasMissedComesBackOnce() {
        val (a, b, c) = steps(plan(store(), 1))
        var s = Together(listOf(a, b, c)).tap(false).tap(true).tap(true)
        assertEquals(a.again, s.step); assertEquals(a.id, s.step!!.id); s = s.tap(false); assertNull(s.step); assertSame(s, s.tap(true))
        assertEquals(listOf(b.word, c.word), s.knew); assertEquals(listOf(a.word), s.notYet)
    }

    /** What the helper is to say, with nothing filled in wrong: each word comes inside a sentence. */
    @Test fun eachWordComesInAWholeSentence() {
        for (seed in 0..60) for (none in listOf(true, false)) for (first in steps(plan(store(), seed, none)).filter { it.part != Doing.TALK }) for (s in listOfNotNull(first, first.again)) {
            val l = s.said
            assertTrue(l.ur.last() in "۔؟" && l.hi.last() in "।?" && l.ro.last() in ".?" && l.en.last() in ".?", "$l")
            assertTrue(listOf(l.ur, l.hi, l.ro, l.en).none { '@' in it || '#' in it || ' ' !in it && s.part != Doing.DO }, "$l")
            assertTrue(l.ur in s.helper.ur && l.hi in s.helper.hi && l.ro in s.helper.ro && l.en in s.helper.en, s.helper.en)
            if (s.part != Doing.DO) assertTrue(s.word.ur in l.ur && s.word.hi in l.hi, "$l")
        }
    }

    @Test fun theWordsAroundItChange() {
        val ids = Together.THINGS.map { it.first }; val does = Together.COMMANDS.map { it.first }
        for (seed in 0..60) for (none in listOf(true, false)) {
            val chosen = ids.shuffled(Random(seed)).take(5) + does.shuffled(Random(seed)).take(4)
            val now = steps(Together.plan(chosen, seed, none)).associateBy { it.id }; val next = steps(Together.plan(chosen, seed + 1, none)).associateBy { it.id }
            // From one session to the next, whether or not it came back in between, and from the first try to the second.
            for ((id, s) in now) { if (s.part == Doing.TALK) continue
                if (s.part.checked) assertNotEquals(s.helper, s.again!!.helper)
                val n = next[id] ?: continue
                for (a in listOfNotNull(s, s.again)) for (b in listOfNotNull(n, n.again)) assertNotEquals(a.helper, b.helper, id) }
            // Nor is one thing after another asked for in the same way.
            fun frame(s: TogetherStep) = s.said.hi.replace(s.word.hi, "@").replace("हैं", "है")
            now.values.filter { it.part == Doing.POINT }.zipWithNext { a, b -> assertNotEquals(frame(a), frame(b)) }
        }
    }

    @Test fun theSentencesAgreeWithTheThing() {
        // The same things are plural here as in the picture packs.
        val packs = content.pointing.flatMap { it.items }.associateBy { it.picture }
        val seen = (0..220).flatMap { steps(plan(store(), it, none = true)) }.filter { it.part != Doing.DO && it.part != Doing.TALK }.flatMap { listOfNotNull(it, it.again) }
        for (s in seen) { val i = packs[s.picture!!] ?: continue
            assertTrue(s.said in (0 until PointItem.WAYS).flatMap { listOf(i.name(it), i.ask(it)) }, "${s.said}") }
        assertEquals(setOf("friends", "rice"), Together.THINGS.map { it.first }.filter { packs[it]?.many == true }.toSet())
        val friends = seen.filter { it.picture == "friends" && it.part == Doing.NAME }.map { it.helper.hi }
        assertTrue(friends.isNotEmpty() && friends.all { "ये कौन हैं?" in it && "ये दोस्त हैं।" in it }, "$friends")
        fun what(i: PointItem) = (0 until PointItem.WAYS).map { i.what(it) }
        assertEquals("ये क्या हैं?", what(packs.getValue("rice"))[0].hi); assertEquals("What are these?", what(packs.getValue("glasses"))[0].en); assertEquals("Look, what is this?", what(packs.getValue("cat"))[1].en)
        assertEquals("یہ کیا ہے؟", what(packs.getValue("cat"))[0].ur)
    }

    /** The count that turns the wording is kept, and goes with a backup. */
    @Test fun sessionsAreCounted() {
        val s = store(); assertEquals(0, s.helped); s.sitDown(); s.sitDown()
        assertEquals(2, Store(s.export(), { 100L }) {}.helped); val o = store(); assertEquals(0, o.helped)
    }

    @Test fun aWordKnownOnTheSecondTryIsStillNotYetKnown() {
        val s = Together(steps(plan(store(), 1)).take(1)).tap(false).tap(true); assertNull(s.step); assertEquals(emptyList(), s.knew); assertEquals(1, s.notYet.size)
    }

    @Test fun aStoryIsBuiltThenToldThenToldWithoutThePictures() {
        for ((id, pages) in Together.TALES.filter { t -> t.second.isNotEmpty() && Wordless.STORIES.none { it.id == t.first } }) {
            val book = content.books.single { it.id == id }; val l = steps(Together.story(id)); assertTrue(pages.size in 4..8, id)
            assertTrue(book.leaves.map { book.picture(it) }.containsAll(l.first { it.part == Doing.TELL }.pages), id)
            assertEquals(List(pages.size) { Doing.SEE } + Doing.TELL + Doing.RECALL, l.map { it.part }); assertEquals(l.last().pages, l.filter { it.part == Doing.SEE }.flatMap { it.pages })
        }
    }

    /** Phase 2A: twenty stories of six pictures or more, with a question of its own to ask about each picture. */
    @Test fun ourOwnStoriesHaveAQuestionForEachPicture() {
        val own = Wordless.STORIES; assertTrue(own.size >= 20)
        assertEquals(Together.TALES.size, Together.TALES.map { it.first }.toSet().size, "no two stories share a name")
        for (w in own) {
            assertTrue(w.asks.size >= 6, w.id); assertTrue(content.books.none { it.id == w.id } && content.tales.none { it.id == w.id }, w.id)
            val l = steps(Together.story(w.id)); val pages = w.asks.indices.map { "wordless/${w.id}-0${it + 1}.jpg" }
            assertEquals(List(w.asks.size) { Doing.SEE } + Doing.TELL + Doing.RECALL, l.map { it.part })
            assertEquals(pages.map { listOf(it) } + listOf(pages, pages), l.map { it.pages })
            for ((s, ask) in l.zip(w.asks)) { assertEquals(ask, s.word); assertTrue(ask.ur in s.helper.ur && ask.hi in s.helper.hi && ask.ro in s.helper.ro && ask.en in s.helper.en) }
        }
        for (ask in own.flatMap { it.asks }) assertTrue(ask.ur.endsWith("؟") && listOf(ask.hi, ask.ro, ask.en).all { it.endsWith("?") }, "a question, not a script: ${ask.en}")
        assertEquals(own.sumOf { it.asks.size }, own.flatMap { it.asks }.toSet().size, "each picture has its own")
    }

    /** An old tale has one drawing: they say what happens in it, what came before and what comes next. */
    @Test fun aStoryCanGrowOutOfOneDrawing() {
        val drawn = Together.TALES.filter { it.second.isEmpty() }.map { it.first }; assertEquals(content.fables.map { it.id }.toSet(), drawn.toSet()); assertTrue(Together.TALES[0].second.isNotEmpty(), "a story with all its pictures comes first")
        for (id in drawn) { val l = steps(Together.story(id)); assertEquals(List(3) { Doing.SEE } + Doing.TELL + Doing.RECALL, l.map { it.part }); assertEquals(setOf(listOf("covers/$id.jpg")), l.map { it.pages }.toSet()); assertEquals(3, l.take(3).map { it.word.ur }.toSet().size) }
    }

    @Test fun storiesTakeTurnsAndSayNothingOfWords() {
        val s = store(); val told = List(Together.TALES.size) { Together.nextTale(s.finished).also { id -> var t = Together.story(id); while (t.step != null) t = t.tap(true); t.keep(s, content.common) } }
        assertEquals(Together.TALES.map { it.first }, told); assertTrue(Together.nextTale(s.finished) in told); assertTrue(s.words.isEmpty()); assertTrue(TOGETHER in s.finished)
    }

    @Test fun everydaySituationsFollowFourPanelsAndRotate() {
        assertEquals(57, Together.STRIPS.size)
        for (strip in Together.STRIPS) {
            val full = steps(Together.situation(strip.id))
            assertEquals(List(4) { Doing.SEE } + Doing.TELL + Doing.RECALL, full.map { it.part })
            assertEquals((1..4).map { "strips/${strip.id}-0$it.jpg" }, full.first { it.part == Doing.TELL }.pages)
            val listen = steps(Together.situation(strip.id, listenOnly = true))
            assertEquals(List(4) { Doing.SEE }, listen.map { it.part })
        }
        val s = store()
        val seen = List(Together.STRIPS.size) {
            Together.nextStrip(s.finished).also { id ->
                var t = Together.situation(id)
                while (t.step != null) t = t.tap(true)
                t.keep(s, content.common)
            }
        }
        assertEquals(Together.STRIPS.map { it.id }, seen)
        assertTrue(Together.nextStrip(s.finished) in seen)
        // The first few to choose from: the one that is on, then those not done yet.
        val some = Together.someStrips(mapOf("$TOGETHER:strip:guest" to 3L), "rain").map { it.id }
        assertEquals(8, some.size); assertEquals("rain", some.first()); assertFalse("guest" in some)
        assertTrue(s.words.isEmpty())
    }

    @Test fun whatTheHelperSawTeachesTheAppAndChoosesTheNextSession() {
        val s = store(); var t = plan(s, 3); val missed = t.step!!.word; t = t.tap(false); while (t.step != null) t = t.tap(true); t.keep(s, content.common)
        assertEquals(100L, s.finished[TOGETHER]); assertTrue(s.words.getValue(Content.words(missed.ur).single()).sure < 0); assertTrue(s.words.values.any { it.sure > 0 })
        assertEquals(missed, plan(s, 9).step!!.word, "what wasn't known opens the next one")
    }
}
