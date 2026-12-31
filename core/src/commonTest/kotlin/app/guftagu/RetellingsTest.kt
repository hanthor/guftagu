package app.guftagu

import kotlin.test.*

class RetellingsTest {
    private val croc = Together.story("croc").pages
    private fun story(way: Way, set: String = "s1", at: Long = 1L, turns: List<Float> = emptyList()) =
        PrivateStory(Retellings.id(set, way), way.name, "Dadi", StorySource.NURTURER, "/tmp/$way.m4a", seconds = 40f, createdAt = at, segments = emptyList(), retold = Retold(set, croc[0], way, turns))

    @Test fun thePicturesFollowTheVoice() {
        val r = Retold("s", croc[0], Way.FLOW, listOf(5f, 9.5f))
        assertEquals(listOf(0, 0, 1, 1, 2, 2), listOf(0f, 4.9f, 5f, 9f, 9.5f, 60f).map(r::pageAt))
        assertEquals(listOf(0f, 5f, 9.5f, null), (0..3).map(r::start), "a picture they never came to has no start")
    }

    @Test fun aTellingSurvivesBeingWritten() {
        val s = story(Way.DETAIL, turns = listOf(4.2f, 11f)); assertEquals(s, PrivateStory.decode(PrivateStory.encode(s)))
        assertNull(PrivateStory.decode(PrivateStory.encode(s.copy(retold = null))).retold)
        assertEquals(listOf(1f, 3f), Retellings.read("10,x,5,30"), "time doesn't run back"); assertEquals(emptyList(), Retellings.read(""))
    }

    @Test fun aTellingFromAnotherPhoneIsKnownByItsStep() {
        for (w in Way.entries) assertEquals(Retold("sess_1", croc[0], w, listOf(4f, 8.5f)), Retellings.sent("sess_1", Retellings.step(w, listOf(4f, 8.5f)), croc[0]))
        for (other in listOf("recap", "word:1:-:-", "see:croc:1", "past:x:", "past:flow")) assertNull(Retellings.sent("s", other, croc[0]), other)
        assertNull(Retellings.sent("s", "past:flow:", ""))
        assertEquals(croc.size - 1, Retellings.sent("s", Retellings.step(Way.FLOW, List(50) { it + 1f }), croc[0])!!.turns.size, "no more turns than pictures")
        val ids = Way.entries.map { Retellings.id("sess_1767171600000_ab12cd", it) }
        assertEquals(3, ids.toSet().size)
        ids.forEach { assertTrue(Regex("^private_[A-Za-z0-9_-]{1,64}$").matches(it), it); assertTrue(Retellings.mine(it)); assertFalse(NewWords.mine(it)) }
    }

    @Test fun theyComeInOrderAndTheNewestStoryFirst() {
        val l = listOf(story(Way.MEMORY), story(Way.DETAIL), story(Way.FLOW), story(Way.FLOW, "s2", 9L), story(Way.FLOW).copy(id = "private_1", retold = null))
        assertEquals(Way.entries.toList(), Retellings.of(l, "s1").map { it.retold!!.way })
        assertEquals(listOf("s2", "s1"), Retellings.sets(l).map { it[0].retold!!.set })
    }

    @Test fun onceHeardTheyAreOnTheShelf() {
        val store = Store(null, { 20000L }) {}; val l = Way.entries.map { story(it) }; l.take(2).forEach { store.finish("clip:${it.id}") }
        assertEquals(l.take(2).map { it.id }, Shelf.all(l.map { it.toClip() }, store).map { it.id })
    }

    @Test fun theLearnersTellingIsTiedToTheStorysPictures() {
        val p = Retellings.prompt(croc[2]); assertEquals(Retellings.prompt(croc[0]), p, "whichever page it is asked from")
        assertEquals(p, Retellings.asked(p.id)); assertEquals(croc, Retellings.pages(p.id))
        for (other in listOf(null, "", "tell-day", "life-child")) { assertNull(Retellings.asked(other)); assertEquals(emptyList(), Retellings.pages(other)) }
        val told = listOf(Telling(1, 5L, 60f, round = p.id), Telling(2, 6L, 60f), Telling(3, 7L, 70f, first = 1, round = p.id))
        assertEquals(3, Retellings.last(told, croc[1])?.id); assertNull(Retellings.last(told, Together.story("read").pages[0]))
        assertEquals(told[0], Telling.again(told.take(1), 6L), "it can come back another day")
        val words = Words(testFiles.getValue("urdu.txt")); Retellings.HELPERS.forEach { assertNotNull(words.find(it, devanagari = true), it) }
    }
}
