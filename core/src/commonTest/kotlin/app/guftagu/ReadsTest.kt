package app.guftagu

import kotlin.test.*

class ReadsTest {
    private val all = Reads.all
    private val content = Content { testFiles.getValue(it) }

    @Test fun thereAreFiftyThingsForAdultsInEveryStep() {
        assertTrue(all.size >= 50, "${all.size}"); assertEquals(all.size, all.map { it.id }.toSet().size); assertEquals(all.sortedBy { it.step }.map { it.id }, all.map { it.id }, "the file goes from easy to hard")
        ReadStep.entries.forEach { assertTrue(Reads.of(it).size >= 10, it.name) }; ReadKind.entries.forEach { k -> assertTrue(all.any { it.kind == k }, k.name) }
        assertEquals(setOf(null, "hi", "ur"), all.map { it.side }.toSet())
    }

    @Test fun everyLineIsWholeInBothScriptsRomanAndEnglish() {
        for (r in all) { assertTrue(r.lines.size >= 4, r.id)
            for (l in r.lines + r.title + listOfNotNull(r.from)) {
                assertTrue(listOf(l.ur, l.hi, l.ro, l.en).all { it.isNotBlank() }, "${r.id}: $l")
                assertTrue(l.ur.none { it in 'ऀ'..'ॿ' || it in 'a'..'z' } && l.hi.none { it in '؀'..'ۿ' || it in 'a'..'z' } && l.ro.all { it.code < 128 }, "${r.id}: $l")
                assertTrue(l.ur.none { it == 'ي' || it == 'ك' || it == 'ه' }, "Arabic letters in Urdu, ${r.id}: ${l.ur}")
                assertEquals(l.ur.count { it == '”' }, l.ur.count { it == '“' }, "${r.id}: ${l.ur}"); assertEquals(l.hi.count { it == '“' }, l.hi.count { it == '”' }, "${r.id}: ${l.hi}")
            }
        }
    }

    /** A tap lands on a word of one script, and the word page needs it in the others. */
    @Test fun anyWordCanBeTapped() {
        var words = 0; val lost = ArrayList<String>()
        // A line is matched once for all its words, as matching again for each tap took over a minute in Node. The first word goes the whole way a tap does.
        for (r in all) for (l in r.lines + r.title) { val spots = Follow.words(l.hi); val toUrdu = Follow.map(l.hi, l.ur); val urdu = Follow.words(l.ur); val toHindi = Follow.map(l.ur, l.hi)
            Follow.range(l.hi, l.ur, 0)?.let { Follow.cut(l, it) }.let { if (it == null || Content.words(it.ur).isEmpty() || it.hi.isBlank()) lost += "${r.id} first word" }
            for ((n, at) in spots.withIndex()) { val w = l.hi.substring(at); if (w.none { it in '\u0900'..'\u0963' }) continue
                words++; val part = Follow.pick(l.hi, toUrdu, at.first)
                if (part == null || Content.words(l.ur.substring(part)).isEmpty() || urdu.filter { it.first in part }.none { u -> Follow.pick(l.ur, toHindi, u.first)?.let { h -> l.hi.substring(h).any { it in '\u0900'..'\u0963' } } == true }) lost += "${r.id} $n $w" } }
        assertTrue(words > 5000, "$words"); assertEquals(emptyList(), lost)
    }

    /** In length, in how many rarer words there are to look up, and in how long the sentences are, each step asks for more than the one before. */
    @Test fun eachStepAsksMore() {
        fun List<Double>.mean() = sum() / size
        val long = ReadStep.entries.map { s -> Reads.of(s).map { it.words.toDouble() }.mean() }; assertEquals(long.sorted(), long, "$long")
        val rare = ReadStep.entries.map { s -> Reads.of(s).map { r -> r.lines.flatMap(content.common::scored).filter { it.second > 1500 }.toSet().size.toDouble() }.mean() }; assertEquals(rare.sorted(), rare, "$rare")
        val sentence = ReadStep.entries.map { s -> Reads.of(s).map { r -> r.words.toDouble() / r.lines.sumOf { l -> l.hi.count { it in "।?!" } }.coerceAtLeast(1) }.mean() }; assertEquals(sentence.sorted(), sentence, "$sentence")
    }

    @Test fun whatComesNextFollowsTheReader() {
        assertEquals(all.first(), Reads.next(emptySet())); val three = Reads.of(ReadStep.THREE)
        assertEquals(three[0], Reads.next(setOf(three[1].key))); assertEquals(Reads.of(ReadStep.FOUR)[0], Reads.next(three.map { it.key }.toSet())); assertNull(Reads.next(all.map { it.key }.toSet()))
        assertEquals(ReadStep.FOUR, Reads.next(all.filter { it.step != ReadStep.FOUR }.map { it.key }.toSet())?.step)
        assertEquals(listOf("Something easier", "More like this", "Something harder"), Reads.choices(three[2], emptySet()).map { it.first }); assertEquals(listOf(1, 2, 3), Reads.choices(three[2], emptySet()).map { it.second.step.ordinal })
        assertEquals(three[3], Reads.choices(three[2], emptySet())[1].second); assertEquals(three[4], Reads.choices(three[2], setOf(three[3].key))[1].second)
        assertEquals(listOf("More like this", "Something harder"), Reads.choices(all.first(), emptySet()).map { it.first }); assertEquals(listOf("Something easier", "More like this"), Reads.choices(all.last(), emptySet()).map { it.first })
    }

    @Test fun whatWasKeptIsListedInTheOrderOfTheText() {
        val r = Reads.find("chai")!!; fun word(l: Line, n: Int) = Follow.cut(l, Follow.words(l.ur)[n])
        val a = Kept(word(r.lines[2], 1), r.lines[2], 3); val b = Kept(word(r.lines[0], 0), r.lines[0], 5); val c = Kept(word(all[0].lines[0], 0), all[0].lines[0], 4)
        assertEquals(listOf(b, a), r.kept(listOf(a, c, b)))
    }

    @Test fun everyNameHasItsWords() { val w = Words(testFiles.getValue("urdu.txt"))
        (ReadStep.entries.flatMap { listOf(it.label, it.sub) } + ReadKind.entries.map { it.label } + listOf("Something easier", "More like this", "Something harder")).forEach { assertNotNull(w.find(it, devanagari = true), it) } }
}
