package app.guftagu

import kotlin.test.*

class NewWordsTest {
    private val croc = Together.story("croc").pages
    private val marks = listOf(WordMark(croc[2], 0.25f, 0.5f), WordMark(croc[0]), WordMark(croc[2], 1f, 0f))
    private fun story(n: Int, set: String = "s1", at: Long = 1L) = PrivateStory(NewWords.id(set, n), "$n", "Dadi", StorySource.NURTURER, "/tmp/$n.m4a", seconds = 4f, createdAt = at, segments = emptyList(), newWord = NewWord(set, n, marks[n - 1]))

    @Test fun eachWordIsNumberedAndKeepsItsPage() {
        val l = marks.fold(emptyList<WordMark>()) { t, m -> NewWords.add(t, m) }
        assertEquals(listOf(1, 3), NewWords.on(croc[2], l).map { it.first }); assertEquals(listOf(2), NewWords.on(croc[0], l).map { it.first })
        assertEquals(listOf(1, 2), NewWords.on(croc[2], NewWords.remove(l, 2)).map { it.first }, "the numbers close up again")
        assertFalse(l[1].spotted); assertTrue(l[2].spotted)
        assertEquals(NewWords.MOST, (1..30).fold(l) { t, _ -> NewWords.add(t, marks[0]) }.size)
    }

    @Test fun marksSurviveBeingWritten() {
        assertEquals(marks, NewWords.read(NewWords.write(marks))); assertEquals(emptyList(), NewWords.read(""))
        assertEquals(emptyList(), NewWords.read("a.jpg 5\n - -\na.jpg 2000 1\na.jpg x 1"), "nothing broken is read")
        assertEquals(marks[0], PrivateStory.decode(PrivateStory.encode(story(1))).newWord?.mark)
        assertNull(PrivateStory.decode(PrivateStory.encode(story(1).copy(newWord = null))).newWord)
    }

    @Test fun aRecordingFromAnotherPhoneIsKnownByItsStep() {
        marks.forEachIndexed { i, m -> assertEquals(NewWord("sess_1", i + 1, m), NewWords.sent("sess_1", NewWords.step(i + 1, m), m.page)) }
        for (other in listOf("recap", "see:croc:1", "word:0:-:-", "word:1", "word:99:1:1")) assertNull(NewWords.sent("s", other, croc[0]), other)
        val id = NewWords.id("sess_1767171600000_ab12cd", 12)
        assertTrue(Regex("^private_[A-Za-z0-9_-]{1,64}$").matches(id), id); assertTrue(NewWords.mine(id)); assertTrue(isPrivateClipId(id))
    }

    @Test fun bothPhonesHaveTheSameMarks() {
        val start = PairProtocol.ControlFrame.SessionStart("s", "nurturer", "story", "croc")
        val all = PairProtocol.ControlFrame.WordMarks("s", NewWords.write(marks + WordMark("other.jpg")))
        val sent = assertIs<PairProtocol.ControlFrame.WordMarks>(PairProtocol.decodeFrame(PairProtocol.encodeFrame(all)))
        var s = PairedSession.apply(PairedSession.start(start, "learner"), sent)
        assertEquals(marks, s.marks, "a page that isn't in the story is left out")
        assertEquals(marks, PairedSession.apply(s, sent.copy(sessionId = "else", marks = "")).marks)
        while (s.step?.part == Doing.SEE) s = PairedSession.apply(s, PairProtocol.ControlFrame.StepAdvance("s", s.stepIndex, true))
        assertEquals(marks, PairedSession.apply(s, sent.copy(marks = "")).marks, "the numbers no longer change")
    }

    @Test fun sessionsAreKeptApartNewestFirst() {
        val l = listOf(story(2), story(1), story(1, "s2", 9L), story(3).copy(id = "private_1", newWord = null))
        assertEquals(listOf("s2" to listOf(1), "s1" to listOf(1, 2)), NewWords.sets(l).map { t -> t[0].newWord!!.set to t.map { it.newWord!!.number } })
        assertEquals(listOf(1, 2), NewWords.of(l, "s1").map { it.newWord!!.number })
    }

    @Test fun everyStoryAndStripKnowsItsPages() {
        for ((id, _) in Together.TALES) Together.story(id).pages.forEach { assertEquals(Together.story(id).pages, NewWords.pages(it)) }
        assertEquals(4, NewWords.pages("strips/guest-03.jpg").size); assertEquals(listOf("gone.jpg"), NewWords.pages("gone.jpg"))
    }

    @Test fun thePageOfEachIsFoundByEar() {
        val words = marks.mapIndexed { i, m -> NewWord("s", i + 1, m) }
        for (seed in 0..20) assertNotEquals(words, generateSequence(WordHunt.of(words, seed)) { it.word?.let { w -> it.answer(it.right(w)) } }.mapNotNull { it.word }.toList(), "not in the order they came")
        var h = WordHunt.of(words, 1); assertEquals(croc, h.pages); assertTrue(h.byPage)
        val first = h.word!!; h = h.answer("wrong.jpg"); assertEquals(3, h.left, "it comes back at the end")
        while (h.left > 1) h = h.answer(h.right(h.word!!))
        assertEquals(first, h.word); h = h.answer("wrong.jpg"); assertNull(h.word, "but only once")
        assertEquals(setOf(first.number), h.missed); assertEquals(setOf(1, 2, 3) - first.number, h.found)
    }

    @Test fun onceWorkedThroughTheyAreOnTheShelf() {
        val store = Store(null, { 20000L }) {}; val l = listOf(story(1), story(2)); store.finish(NewWords.key(l[0].id))
        assertEquals(listOf(Shelved(l[0].toClip(), 20000L)), Shelf.all(l.map { it.toClip() }, store), "four seconds long, and only the one that was finished")
    }

    @Test fun oneDrawingIsAskedByNumber() {
        val page = Together.story("kachhua").pages.single(); val h = WordHunt.of(listOf(NewWord("s", 1, WordMark(page)), NewWord("s", 2, WordMark(page, 0f, 0f))), 3)
        assertFalse(h.byPage); assertEquals("2", h.word.let { h.right(it!!) }); assertEquals(setOf(2), h.answer("2").found)
    }
}
