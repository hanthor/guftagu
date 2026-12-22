package app.guftagu

import app.guftagu.Reading.plain
import kotlin.random.Random
import kotlin.test.*

class ReadingTest {
    private val content = Content { testFiles.getValue(it) }
    private val phrases = content.phrases.values
    private fun each(f: (Script, List<ScriptLesson>) -> Unit) = content.lessons.forEach { (s, l) -> f(s, l) }

    @Test fun lettersAreTaughtBeforeTheyAreRead() = each { script, lessons ->
        val known = mutableSetOf(' ')
        lessons.forEach { lesson ->
            lesson.letters.forEach { known += it.glyph.toSet() }
            lesson.words.forEach { w -> assertTrue(known.containsAll(w.written(script).toSet()), "${w.written(script)} in ${lesson.title}") }
            assertEquals(12, lesson.words.map { it.written(script) }.toSet().size, lesson.title)
            lesson.words.forEach { w -> assertTrue(w.ro.all { it in 'a'..'z' || it in " -" } && w.ro.isNotEmpty(), w.ro) }
            lesson.letters.forEach { assertTrue(it.sound.isNotBlank() && it.other.isNotBlank(), it.glyph) }
        }
    }

    @Test fun everyLetterHasAWordToHearItIn() = each { script, lessons ->
        assertEquals(emptyList(), lessons.flatMap { l -> l.letters.filter { x -> l.words.none { x.glyph in it.written(script) } }.map { it.glyph } })
    }

    /** A word is spelt the same wherever it turns up. */
    @Test fun wordsAgreeWithEachOther() {
        val all = content.lessons.values.flatten().flatMap { it.words }
        assertEquals(emptyList(), all.groupBy { it.hi }.values.filter { g -> g.map { it.ro }.toSet().size > 1 }.map { it[0].hi })
    }

    @Test fun theRightAnswerIsThereOnce() = each { script, lessons ->
        val words = lessons.flatMap { it.words }; val letters = lessons.flatMap { it.letters }
        repeat(20) { seed ->
            val r = Random(seed)
            words.forEach { w -> val o = Reading.lookAlikes(w, script, words, r); assertEquals(4, o.size)
                listOf({ x: ScriptWord -> x.ro }, { x -> x.hi }, { x -> x.ur }).forEach { f -> assertEquals(4, o.map(f).toSet().size, w.ro) }; assertTrue(w in o) }
            letters.forEach { l -> val o = Reading.sounds(l, letters, r); assertTrue(l in o)
                listOf(true, false).forEach { roman -> assertEquals(4, o.map { it.plain(roman) }.toSet().size, l.glyph) } }
        }
    }

    @Test fun linesUseOnlyLettersAlreadyMet() = each { script, lessons ->
        val counts = (0..lessons.size).map { n -> Reading.readable(phrases, script, Reading.met(lessons, lessons.take(n).associate { it.id to 1L })).size }
        assertEquals(counts.sorted(), counts); assertEquals(0, counts[0])
        assertTrue(counts.last() > phrases.size * 0.9, "$script $counts of ${phrases.size}")
        println("$script: readable lines after each lesson $counts")
        for (n in 0..lessons.size) assertEquals(Reading.LINES, Reading.lines(phrases, script, Reading.met(lessons, lessons.take(n).associate { it.id to 1L }), Random(n)).toSet().size)
    }

    @Test fun missedWordsComeFirst() = each { script, lessons ->
        val hard = lessons[5].words[3]
        val mix = Reading.mixed(lessons, mapOf(lessons[0].id to 1L), mapOf(hard.written(script) to 2))
        assertEquals(hard, mix.first()); assertEquals(12, mix.size); assertTrue(mix.drop(1).all { it in lessons[0].words })
        assertTrue(Reading.mixed(lessons, emptyMap(), emptyMap()).isEmpty())
    }

    @Test fun whatYouReadDecidesWhatYouLearn() {
        val hi = Settings(readsHi = true); val ur = Settings(readsUr = true); val both = Settings(readsHi = true, readsUr = true)
        assertEquals(Script.entries.toList(), Settings().learning); assertEquals(listOf(Script.NASTALIQ), hi.learning); assertTrue(both.learning.isEmpty())
        assertTrue(Settings().romanFor(Script.NASTALIQ)); assertFalse(hi.romanFor(Script.NASTALIQ)); assertTrue(hi.romanFor(Script.DEVANAGARI)); assertFalse(Settings(urduOnly = true).romanFor(Script.NASTALIQ))
        assertFalse(ur.appInHi); assertTrue(hi.appInHi && both.appInHi && Settings().appInHi); assertFalse(hi.copy(showHi = false).appInHi)
        val done = mapOf("deva:0" to 1L)
        for (day in 0L..3L) { assertEquals(Script.NASTALIQ, Reading.today(content.lessons, done, day, hi.learning)); assertNull(Reading.today(content.lessons, done, day, both.learning)) }
        val s = Store(null, { 1L }) {}; s.update { ur }; assertEquals(ur, Store(s.export(), { 1L }) {}.settings)
    }

    @Test fun suggestsTheScriptYouHaveStarted() {
        assertEquals(Script.entries.toSet(), (0L..3L).map { Reading.today(content.lessons, emptyMap(), it) }.toSet())
        for (day in 0L..3L) { assertEquals(Script.NASTALIQ, Reading.today(content.lessons, mapOf("script:3" to 1L), day)); assertEquals(Script.DEVANAGARI, Reading.today(content.lessons, mapOf("deva:0" to 1L), day)) }
    }
}
