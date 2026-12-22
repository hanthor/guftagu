package app.guftagu

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CoreTest {
    private val content = Content { File("src/main/assets/$it").readText() }

    @Test fun contentIsComplete() {
        assertEquals(9, content.decks.size)
        assertEquals(156, content.decks.sumOf { it.phrases.size })
        val ids = content.decks.flatMap { it.phrases }.map { it.id } + content.talkPhrases.values.flatten().map { it.id }
        assertEquals("ids are unique", ids.size, ids.toSet().size)
        content.dialogues.forEach { d ->
            assertTrue(d.id, d.turns.size >= 3)
            d.turns.forEach { t ->
                assertEquals("${d.id}: ${t.goal}", listOf('+', '~', '-'), t.replies.map { it.quality })
                assertTrue(t.replies.all { it.line.note.isNotBlank() })
            }
        }
        content.stories.forEach { s ->
            assertTrue(s.questions.size == 2 && s.questions.all { it.options.size == 3 } && s.vocab.size == 3 && s.lines.size >= 6)
        }
        content.decks.last().phrases.forEach { p -> listOf(p.line.ur, p.line.hi, p.line.ro).forEach { assertEquals(p.id, 2, it.lines().size) } }
        assertEquals(12, content.topics.size)
        assertEquals(11, content.script.size)
    }

    @Test fun everyLineHasEachScriptAndResolvesGender() {
        val lines = content.phrases.values.map { it.line } + content.stories.flatMap { s -> s.lines + s.vocab + s.questions.map { it.line } } +
            content.topics.map { it.line } + content.clips.flatMap { c -> c.segments.map { it.line } + c.vocab + c.questions.map { it.line } } + content.dialogues.flatMap { d -> d.turns.flatMap { t -> t.replies.map { it.line } + t.partner } }
        lines.forEach { l ->
            for (f in listOf(true, false)) l.forSpeaker(f).run {
                listOf(ur, hi, ro, en).forEach { assertTrue(l.en, it.isNotBlank() && '{' !in it && '}' !in it) }
            }
        }
        assertEquals("rahi", Line("", "", "{raha/rahi}", "").forSpeaker(true).ro)
    }

    /** Urdu-only mode has a text for everything the app can show. */
    @Test fun everyEnglishTextHasItsUrdu() {
        val words = Words(File("src/main/assets/urdu.txt").readText())
        val need = LinkedHashSet<String>()
        content.decks.forEach { need += listOf(it.title, it.sub) }
        content.dialogues.forEach { d -> need += listOf(d.title, d.sub); need += d.turns.map { it.goal } }
        content.stories.forEach { s -> need += listOf(s.title, s.sub); need += s.vocab.map { it.en }; s.questions.forEach { need += it.options } }
        content.clips.forEach { c -> need += listOf(c.title, c.sub) + c.roles + c.who.split(", ").filter { it.any(Char::isLetter) } + c.vocab.map { it.en }; c.questions.forEach { need += it.options } }
        content.script.forEach { l -> need += l.title; need += l.letters.map { it.desc } }
        content.topics.forEach { need += it.helpers }
        need += content.phrases.keys
        need += listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") + Grade.entries.map { it.label } + Nudge.entries.map { it.title }
        // Fixed texts in the code itself.
        val call = Regex("""(?:\btr|Quiet|Primary|Page|Step|Fact|Entry|PlayBar)\((?:if \([^"]*\) )?"((?:[^"\\$]|\\.)+)"(?:,|\)| else "((?:[^"\\$]|\\.)+)")""")
        File("src/main/java").walk().filter { it.extension == "kt" }.forEach { f -> call.findAll(f.readText()).forEach { m -> need += m.groupValues.drop(1).filter { it.isNotEmpty() }.map { it.replace("\\'", "'") } } }
        // Shown only while English is on.
        val englishOnly = setOf("Source", "Licence", "Guftagu", "Roman", "Say this aloud in Urdu", "Show English", "Tap a sentence for its English.", "Tap a line to hear it again and see its English.", "%d:%02d")
        assertEquals("missing from urdu.txt", emptyList<String>(), need.filter { it !in words && it !in englishOnly })
        // And none of it holds Latin letters or stray markup.
        File("src/main/assets/urdu.txt").readLines().filter { '|' in it }.forEach { l ->
            val (key, ur, hi) = l.split("|").map { it.trim() }
            val bare = { t: String -> t.replace(Regex("%[ds]"), "") }
            assertFalse(l, Regex("[A-Za-z]").containsMatchIn(bare(ur) + bare(hi)))
            assertEquals(l, ur.count { it == '{' }, hi.count { it == '{' })
            assertTrue(l, ur.any { it in '\u0621'..'\u06d3' }); assertTrue(l, key == "Urdu" || hi.any { it in '\u0900'..'\u097f' })
            listOf(ur, hi).forEach { t -> assertEquals(l, Regex("%[ds]").findAll(key).map { it.value }.toList(), Regex("%[ds]").findAll(t).map { it.value }.toList()) }
        }
    }

    @Test fun recordingsClimbAndTimingsFit() {
        assertEquals(14, content.clips.size)
        assertEquals("each is at least as long as the last", content.clips.map { it.seconds }.sorted(), content.clips.map { it.seconds })
        content.clips.forEach { c ->
            assertTrue(c.id, File("src/main/assets/voices/${c.id}.ogg").length() > 10_000)
            assertTrue(c.id, c.questions.isNotEmpty() && c.questions.all { it.options.toSet().size == 3 } && c.vocab.isNotEmpty())
            assertTrue(c.id, c.segments.zipWithNext().all { (a, b) -> a.start < a.end && a.end <= b.start + 0.25f && a.start < b.start })
            assertTrue(c.id, c.segments.first().start >= 0 && c.segments.last().end <= c.seconds)
            c.segments.forEach { assertTrue(c.id, it.speaker < maxOf(c.roles.size, 1) && ": " !in it.line.ro.take(3)) }
        }
        assertEquals(setOf(0, 1), content.clips.last().segments.map { it.speaker }.toSet())
    }

    @Test fun buildUpGrowsToTheWhole() {
        for (n in 1..60) {
            val passes = buildUp(n)
            passes.forEach { p -> assertEquals("every segment once, in order", (0 until n).toList(), p.flatten()) }
            assertEquals(1, passes.last().size)
            assertTrue(passes.first().size <= 8 && passes.size <= 4)
            assertTrue(passes.map { it.size }.zipWithNext().all { (a, b) -> b < a })
        }
        assertEquals(listOf(6, 3, 1), buildUp(6).map { it.size })
    }

    @Test fun lettersAreTaughtBeforeTheyAreRead() {
        val known = mutableSetOf(' ')
        content.script.forEach { lesson ->
            lesson.letters.forEach { known += it.glyph.toSet() }
            lesson.words.forEach { w -> assertTrue("${w.ur} in ${lesson.title}", known.containsAll(w.ur.toSet())) }
            assertEquals(lesson.title, 12, lesson.words.map { it.ur }.toSet().size)
        }
    }

    @Test fun fsrsBehaves() {
        val iv = Grade.entries.map { Fsrs.review(null, it, 0).due }
        assertEquals(listOf(1L, 1L, 2L, 8L), iv)
        var m = Fsrs.review(null, Grade.GOOD, 0)
        val gaps = (1..6).map { val t = m.due; m = Fsrs.review(m, Grade.GOOD, t); m.due - t }
        assertEquals("intervals grow", gaps.sorted(), gaps)
        assertTrue("$gaps", gaps.last() > 60)
        assertEquals(0.9, Fsrs.recall(Memory(10.0, 5.0, 0, 10), 10), 1e-6)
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
            assertEquals("no phrase twice in a day", q.size, q.map { it.phrase.id }.toSet().size)
            q.filter { it.mode == Mode.SPEAK && !it.isNew }.forEach { assertTrue("${it.phrase.id}:L" in store.memory) }
            q.forEachIndexed { i, c -> store.grade(c, if (i % 10 == 9) Grade.AGAIN else Grade.GOOD) }
            assertTrue("queue is empty after finishing it", Queue.build(content, store.memory, store.playedDialogues(), store.log().fresh, 8, today)
                .none { it.isNew } )
            if (d % 7 == 0) content.dialogues.getOrNull(d / 7)?.let { store.finish("talk:${it.id}") }
            assertEquals(d + 1, store.streak())
            today++
        }
        assertEquals("every phrase met", content.phrases.size, store.memory.keys.count { it.endsWith(":L") })
        assertTrue("daily load stays sane: $worst", worst <= Queue.MAX_REVIEWS + 8)
        println("90 days simulated, heaviest day $worst cards")
    }

    @Test fun finishedQueueStaysFinished() {
        val store = Store(null, { 50L }) {}
        fun q() = Queue.build(content, store.memory, emptySet(), store.log().fresh, 8, 50)
        assertEquals(8, q().size)
        assertEquals("interleaved", 8, q().map { it.phrase.deck }.toSet().size)
        q().forEach { store.grade(it, Grade.AGAIN) }
        assertEquals(0, q().size)
    }

    @Test fun backupRoundTripsAndBadBackupIsHarmless() {
        val a = Store(null, { 5L }) {}
        a.grade(Card(content.phrases.getValue("t01"), Mode.LISTEN, true), Grade.GOOD)
        a.finish("talk:mehmaan"); a.addTime(90); a.scriptAnswer("آپ", false); a.update { it.copy(feminine = true, newPerDay = 5) }
        val b = Store(a.export(), { 5L }) {}
        assertEquals(a.memory.toMap(), b.memory.toMap()); assertEquals(a.days.toMap(), b.days.toMap())
        assertEquals(a.settings, b.settings); assertEquals(a.finished.toMap(), b.finished.toMap()); assertEquals(2, b.scriptMisses["آپ"])
        assertThrows(Exception::class.java) { b.restore("{\"memory\":{}}") }
        assertEquals(a.memory.toMap(), b.memory.toMap())
        assertTrue(Store("garbage", { 5L }) {}.memory.isEmpty())
    }

    @Test fun matchingIsForgivingButNotBlind() {
        val l = content.phrases.getValue("t18").line
        assertEquals(1f, Match.compare(l.ur, l).score); assertEquals(1f, Match.compare(l.hi, l).score)
        assertEquals("nuqta dropped by recogniser", 1f, Match.compare("घर में सब खैरियत से हैं", l).score)
        assertTrue(Match.compare("घर में सब ठीक है", l).score in 0.4f..0.8f)
        assertTrue(Match.compare("मुझे चाय चाहिए", l).score < 0.35f)
        assertEquals(0f, Match.compare("", l).score)
    }
}
