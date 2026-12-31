package app.guftagu

import kotlin.test.*

class SentencesTest {
    private val forms = Content { testFiles.getValue(it) }.real.forms.map { it.id }
    private val t = Telling(1, 100, 30f)
    private fun Telling.with(theirs: String, mine: String = "", to: Float = far + 5, voice: Float = 0f) = Sentences.put(this, Sentence(Sentences.number(this), Sentences.start(this), to, 100, mine, theirs, voice = voice))

    @Test fun aRecordingIsGoneThroughOnce() {
        assertEquals(0f, Sentences.start(t)); assertFalse(Sentences.over(t))
        var x = Sentences.heard(t, 6f); assertEquals(5.5f, Sentences.start(x), "the next may have begun when they stopped"); assertEquals(6f, Sentences.heard(x, 2f).far, "never back")
        x = x.with("woh ghar gaya", to = 12f); assertEquals(12f, x.far); assertFalse(Sentences.over(x)); assertTrue(Sentences.over(Sentences.heard(x, 29.8f)))
        assertEquals(x, x.with("  "), "a version is needed"); assertEquals(2, x.with("", voice = 2f).said.size, "and a voice alone is one")
    }

    @Test fun asManyForNextTimeAsCanBeKeptInMind() {
        var x = t.with("a").with("b").with("c"); assertEquals(listOf(true, true, false), x.said.map { it.next }); assertEquals(x, Sentences.choose(x, 3, true), "no room")
        x = Sentences.choose(Sentences.choose(x, 1, false), 3, true); assertEquals(listOf("b", "c"), Telling.toMend(listOf(x), x))
        assertEquals(listOf(true, false), t.copy(fixes = listOf("z")).with("a").with("b").said.map { it.next }, "what they wrote themselves counts too")
        x = Sentences.put(x, x.said[1].copy(theirs = " d ")); assertEquals(listOf("a", "d", "c"), x.said.map { it.theirs }, "changed in its place"); assertTrue(x.said[1].next)
        x = Sentences.drop(x, 2); assertEquals(4, Sentences.number(x)); assertEquals(1, Sentences.room(x))
    }

    @Test fun theNextTellingHasWhatWasMeant() {
        val s = Store(null, { 100L }) {}; s.tell(t.with("maine khaana khaaya")); val two = Telling(2, 101, 20f, first = 1); s.tell(two)
        assertEquals(1, Sentences.meant(s.told.values, two, before = true)?.id); assertEquals(listOf("maine khaana khaaya"), Telling.toMend(s.told.values, two)); assertFalse(Sentences.ready(two))
        s.tell(two.with("", voice = 3f)); assertEquals(2, Sentences.meant(s.told.values, two)?.id); assertEquals(1, Sentences.meant(s.told.values, two, before = true)?.id)
    }

    @Test fun itIsKeptAndItsRecordingsAreKnown() {
        var saved = ""; val s = Store(null, { 100L }) { saved = it }; s.tell(t); assertFalse("\"said\"" in saved)
        s.tell(t.with("ہم گئے", "ہم گیا", voice = 2.5f).with("b").copy(marks = listOf(Mark(1f, Slip.STUCK)))); s.tell(Sentences.heard(Telling(2, 100, 9f), 4f))
        val again = Store(saved, { 100L }) {}; assertEquals(s.told.toMap(), again.told.toMap()); assertEquals(setOf("day/1", "day/1-1", "day/2"), again.recordings())
    }

    @Test fun onlyWhatDiffersWasMissed() {
        assertEquals(setOf("ne"), Sentences.missed(Sentence(1, 0f, 1f, 1, "main khaana khaaya", "maine khaana khaaya"))); assertEquals(emptySet(), Sentences.missed(Sentence(1, 0f, 1f, 1, "maine roti khaaya", "maine roti khaayi")))
        assertEquals(setOf("ne"), Sentences.missed(Sentence(1, 0f, 1f, 1, "maine ghar gaya", "main ghar gaya")), "one that didn't belong"); assertEquals(emptySet(), Sentences.missed(Sentence(1, 0f, 1f, 1, "maine ghar gaya")))
        assertEquals(setOf("ne"), Sentences.missed(Sentence(1, 0f, 1f, 1, "", "मैंने खाना खाया")))
    }

    @Test fun whatComesUpOftenLeadsToItsForm() {
        var day = 100L; val s = Store(null, { day }) {}
        s.tell(t.with("maine khaana khaaya", "main khaana khaaya")); assertEquals(listOf("ne"), Reaches.of(s, forms).map { it.form }); assertEquals(emptyList(), Sentences.often(s, s.told.getValue(1), forms), "once isn't often")
        s.tell(s.told.getValue(1).with("maine use dekha", "main use dekha").copy(fixes = listOf("maine use dekha"))); assertEquals(listOf(Reach("ne", "maine khaana khaaya", 2, 100)), Reaches.of(s, forms).map { it.copy(said = "maine khaana khaaya") }, "written twice, it counts once")
        assertEquals(listOf("ne"), Sentences.often(s, s.told.getValue(1), forms).map { it.form }); assertEquals(emptyList(), Sentences.often(s, Telling(2, 100, 5f), forms), "only what was missed in that telling")
        s.finish("form:ne"); assertEquals(emptyList(), Reaches.of(s, forms), "settled by the real lines"); day = 103
        s.tell(Sentences.put(s.told.getValue(1), Sentence(9, 20f, 22f, day, "", "usne kaha"))); assertEquals(listOf(Reach("ne", "usne kaha", 1, 103)), Reaches.of(s, forms), "missed again in an old recording")
    }
}
