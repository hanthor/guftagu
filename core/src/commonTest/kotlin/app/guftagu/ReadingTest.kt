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

    @Test fun wordsComeApartAndGoBackTogether() = each { script, lessons ->
        lessons.forEach { l -> l.words.forEach { w ->
            val p = Reading.pieces(w.written(script)); assertEquals(w.written(script), p.joinToString("")); assertTrue(p.none { it.isBlank() })
            repeat(5) { val t = Reading.tiles(w, lessons, l.index, Random(it)); assertEquals(p.size + 2, t.size); assertEquals(p.sorted(), t.sorted().toMutableList().also { x -> t.filter { it !in p }.forEach { o -> x.remove(o) } }) }
        } }
        val untaught = lessons.flatMap { it.words }.flatMap { Reading.soundOut(it, lessons) }.filter { it.second == null }.map { it.first }.toSet()
        println("$script: pieces without a sound of their own $untaught")
    }

    @Test fun aLessonWritesReadsHearsAndSpells() = each { script, lessons ->
        val old = lessons[0].words.take(4); val l = lessons[2]
        val t = Reading.tasks(l.letters, l.words, old, Random(1)).groupBy { it.kind }
        assertEquals(l.letters, t.getValue(ReadTask.Kind.WRITE).map { it.letter }); assertEquals(16, t.getValue(ReadTask.Kind.READ).size)
        assertEquals(4, t.getValue(ReadTask.Kind.HEAR).size); assertEquals(4, t.getValue(ReadTask.Kind.SPELL).size)
        assertTrue(t.getValue(ReadTask.Kind.HEAR).none { h -> t.getValue(ReadTask.Kind.SPELL).any { it.word == h.word } })
    }

    @Test fun readWordsComeBackFurtherAndFurtherApart() = each { script, lessons ->
        var day = 100L; val s = Store(null, { day }) {}; val w = lessons[0].words[0]; val text = w.written(script)
        s.scriptAnswer(text, true); assertTrue(Reading.due(lessons, s.memory, day).isEmpty())
        val first = s.memory.getValue(Reading.key(w, script)); s.scriptAnswer(text, false); assertEquals(first, s.memory[Reading.key(w, script)], "only the first try of a day counts")
        val gaps = (1..4).map { val due = s.memory.getValue(Reading.key(w, script)).due; val gap = due - day; day = due; assertEquals(listOf(w), Reading.due(lessons, s.memory, day)); s.scriptAnswer(text, true); gap }
        assertEquals(gaps.sorted(), gaps); assertTrue(gaps.last() > gaps.first() * 3, "$gaps")
        s.scriptAnswer(text, true); assertEquals(w, Reading.mixed(lessons, emptyMap(), emptyMap(), listOf(w)).first())
        // Phrase practice takes no notice of them.
        assertTrue(Queue.build(content, s.memory, emptySet(), 0, 0, day + 99).isEmpty()); assertEquals(0, s.memory.keys.count { it.endsWith(":L") })
    }

    @Test fun missedWordsComeFirst() = each { script, lessons ->
        val hard = lessons[5].words[3]
        val mix = Reading.mixed(lessons, mapOf(lessons[0].id to 1L), mapOf(hard.written(script) to 2))
        assertEquals(hard, mix.first()); assertEquals(12, mix.size); assertTrue(mix.drop(1).all { it in lessons[0].words })
        assertTrue(Reading.mixed(lessons, emptyMap(), emptyMap()).isEmpty())
    }

    /** Finished lessons are saved by number, so new ones only go at the end. */
    @Test fun spokenSoundsAndSignsFollowTheStreet() {
        val l = content.lessons.getValue(Script.DEVANAGARI)
        assertEquals(listOf("deva:11" to "Reading the street", "deva:12" to "The silent a inside a word", "deva:13" to "Ah that sounds like eh", "deva:14" to "Signs across India"), l.drop(11).map { it.id to it.title })
        fun said(i: Int) = l[i].words.associate { it.hi to it.ro }
        assertEquals("samajhna" to "samjha", said(12)["समझना"] to said(12)["समझा"])
        assertEquals("kehna" to "behen", said(13)["कहना"] to said(13)["बहन"])
        assertTrue(said(14).keys.containsAll(listOf("मेट्रो स्टेशन", "बाहर जाने का रास्ता", "पीने का पानी", "राजीव चौक", "दवा की दुकान", "किराया")))
    }

    @Test fun whatYouReadDecidesWhatYouLearn() {
        val pureHi = Settings(spectrum = 0, readsHi = true)
        val urduLearnerReadingHi = Settings(spectrum = 3, readsHi = true)
        val both = Settings(readsHi = true, readsUr = true)
        val ur = Settings(spectrum = 4, readsUr = true)
        assertEquals(listOf(Script.DEVANAGARI), Settings().learning)
        assertTrue(pureHi.learning.isEmpty(), "pure Hindi never forces Nastaliq")
        assertEquals(listOf(Script.NASTALIQ), urduLearnerReadingHi.learning)
        assertTrue(both.learning.isEmpty())
        assertTrue(Settings().romanFor(Script.NASTALIQ)); assertFalse(urduLearnerReadingHi.romanFor(Script.NASTALIQ)); assertTrue(urduLearnerReadingHi.romanFor(Script.DEVANAGARI)); assertFalse(Settings(urduOnly = true).romanFor(Script.NASTALIQ))
        assertFalse(ur.appInHi); assertTrue(urduLearnerReadingHi.appInHi && both.appInHi && Settings().appInHi); assertFalse(urduLearnerReadingHi.copy(showHi = false).appInHi)
        val done = mapOf("deva:0" to 1L)
        for (day in 0L..3L) { assertEquals(Script.NASTALIQ, Reading.today(content.lessons, done, day, urduLearnerReadingHi.learning)); assertNull(Reading.today(content.lessons, done, day, both.learning)) }
        val s = Store(null, { 1L }) {}; s.update { ur }; assertEquals(ur, Store(s.export(), { 1L }) {}.settings)
    }

    @Test fun suggestsTheScriptYouHaveStarted() {
        assertEquals(Script.entries.toSet(), (0L..3L).map { Reading.today(content.lessons, emptyMap(), it) }.toSet())
        for (day in 0L..3L) { assertEquals(Script.NASTALIQ, Reading.today(content.lessons, mapOf("script:3" to 1L), day)); assertEquals(Script.DEVANAGARI, Reading.today(content.lessons, mapOf("deva:0" to 1L), day)) }
    }
}
