package app.guftagu

import kotlin.random.Random
import kotlin.test.*

class BooksTest {
    private val content = Content { testFiles.getValue(it) }
    private val words = Words(testFiles.getValue("urdu.txt"))

    @Test fun everyBookIsWhole() {
        assertTrue(content.books.size >= 11); assertEquals(content.books.size, content.books.map { it.id }.toSet().size)
        for (b in content.books) {
            assertTrue(b.licence.startsWith("CC BY ") && b.writer.isNotEmpty() && b.artist.isNotEmpty() && b.url.startsWith("https://"), b.id)
            assertTrue(b.leaves.size >= 5, b.id); b.leaves.zipWithNext().forEach { (x, y) -> assertTrue(x.start < x.end && x.end <= y.start, "${b.id} at ${y.start}") }
            b.leaves.forEach { l -> l.line.run { assertTrue(listOf(ur, hi, ro, en).none { it.isBlank() }, "${b.id}: $this"); assertEquals(ro, ro.filter { it.code < 128 || it in "“”’…" }, b.id) } }
            assertTrue(b.leaves.count { it.asked } >= 2, "${b.id} has something to ask")
            for (t in listOf(b.title, b.sub)) for (hi in listOf(true, false)) assertNotNull(words.find(t, hi), t)
        }
        assertTrue(content.books.sumOf { b -> b.clip.segments.count { it.beats.isNotEmpty() } } > 100, "words are timed")
    }

    @Test fun eachQuestionHasOneRightPicture() {
        for (b in content.books) repeat(20) { n -> val rounds = b.rounds(Random(n))
            assertTrue(rounds.size in 2..Book.ROUNDS, b.id); assertEquals(rounds.size, rounds.map { it.leaf }.toSet().size)
            rounds.forEach { r -> assertTrue(r.among.size in 3..4, "${b.id}: ${r.among.size}"); assertEquals(1, r.among.count { it.picture == r.leaf.picture }); assertEquals(r.among.size, r.among.map { it.picture }.toSet().size) } }
    }

    @Test fun finishingCounts() {
        val s = Store(null, { 5L }) {}; val b = content.books[0]
        b.keep(s, content.common, 300, listOf(b.leaves[1].line), listOf(b.leaves[2].line))
        assertEquals(5L, s.finished["book:${b.id}"]); assertTrue(s.words.isNotEmpty()); assertEquals(5L, Store(s.export(), { 5L }) {}.finished["book:${b.id}"])
    }

    /** Beginners in Phases 1–2 are given books in order; Phases 3+ are not. */
    @Test fun todayBringsThemToBeginners() {
        for (phase in 1..5) { var day = 100L; val s = Store(null, { day }) {}; s.update { it.withPhase(phase) }; val got = mutableListOf<String>()
            repeat(30) { val a = Guide.today(content, emptyList(), s); s.offer(a); a.items.forEach { i -> if (i.kind == Act.BOOK) { got += i.key; s.finish(i.key) } }; s.addTime(600); day++ }
            println("phase $phase: $got"); val new = got.distinct()
            if (phase == 1) assertTrue(new.size >= 5, "phase 1: $new")
            else if (phase == 2) assertTrue(new.size >= 3, "phase 2: $new")
            else assertEquals(emptyList(), got) }
    }

    @Test fun videosComeInOrder() {
        val all = content.watch; assertTrue(all.all { it.level in 1..3 && Regex("[\\w-]{11}").matches(it.video) }); assertEquals(all.size, all.map { it.video }.toSet().size)
        for (t in all) for (hi in listOf(true, false)) assertNotNull(words.find(t.title, hi), t.title)
        assertEquals(all[0], Watch.next(all, emptyMap(), 1)); assertEquals(all[1], Watch.next(all, mapOf("watch:${all[0].video}" to 3L), 1)); assertEquals(2, Watch.next(all, emptyMap(), 2).level)
        assertEquals(3, Watch.next(all, emptyMap(), level = 2, phase = 3).level)
        val done = all.mapIndexed { i, w -> "watch:${w.video}" to 100L - i }.toMap(); assertEquals(all.last(), Watch.next(all, done, 1))
        assertEquals(all[0], Watch.next(all, all.filter { it.level == 2 }.associate { "watch:${it.video}" to 1L }, 2))
    }
}
