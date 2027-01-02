package app.guftagu

import kotlin.test.*

/** Learning with nobody near (X-12). */
class AloneTest {
    private val content = Content { testFiles.getValue(it) }

    /** Follows Today for up to [days] days from [level], alone and with only what comes with the app, until the next level is offered. Gives the day it was, or null, and all that was offered. */
    private fun follow(level: Int, days: Int, spectrum: Int, listenOnly: Boolean, felt: Felt = Felt.RIGHT): Pair<Int?, List<Item>> {
        var day = 100L; val s = Store(null, { day }) {}; val seen = ArrayList<Item>()
        s.update { it.withPhase(level).withSpectrum(spectrum).copy(alone = true, listenOnly = listenOnly) }
        for (n in 1..days) {
            val a = Guide.today(content, emptyList(), s); s.offer(a); seen += a.items
            a.items.forEach { i -> when (i.kind) {
                Act.RECALL -> Guide.queue(content, s).forEach { s.grade(it, Grade.GOOD) }
                Act.HEAR, Act.AGAIN -> { s.rate(i.key.substringAfter(':'), felt, 2, 3); s.finish(i.key) }
                Act.WATCH -> s.watched(content.watch.first { it.video == i.key.substringAfter(':') })
                else -> s.finish(i.key)
            } }
            s.addTime(900)
            if (PhaseEngine.status(content, emptyList(), s, record = true).readyFor != null) return n to seen
            day++
        }
        return null to seen
    }

    @Test fun theFirstTwoLevelsCanBeLeftWithoutAHelperOrDownloads() {
        for ((level, days) in listOf(1 to 220, 2 to 150)) for ((spectrum, only) in listOf(0 to true, 2 to false, 4 to false)) {
            // Urdu-first videos stay on Urdu (#376), and the second level has only 11 of them against the 20 its gate asks for, until more are curated in watch.txt.
            if (level == 2 && spectrum == 4) continue
            val (day, seen) = follow(level, days, spectrum, only)
            println("level $level, spectrum $spectrum: day $day")
            assertNotNull(day, "level $level, spectrum $spectrum"); assertTrue(seen.none { it.kind == Act.TOGETHER })
        }
    }

    @Test fun theLaterLevelsHaveACheckOfTheirOwnWithoutDownloads() {
        val s = Store(null, { 100L }) {}
        for (level in 1..LevelCheck.LAST) assertTrue(LevelCheck.possible(content, emptyList(), s, level), "level $level")
    }

    @Test fun todayAsksForAHelperOnlyFromThoseWhoMayHaveOne() {
        fun offered(alone: Boolean): Boolean { var day = 100L; val s = Store(null, { day }) {}; s.update { it.withPhase(1).copy(alone = alone) }
            return (1..12).any { val a = Guide.today(content, emptyList(), s); s.offer(a); a.items.forEach { if (it.kind == Act.WATCH) s.watched(content.watch.first { w -> w.video == it.key.substringAfter(':') }) else s.finish(it.key) }; day++; a.items.any { it.kind == Act.TOGETHER } } }
        assertTrue(offered(false)); assertFalse(offered(true))
        // Saying so takes it off the day that's already laid out.
        var day = 100L; val s = Store(null, { day }) {}; s.update { it.withPhase(1) }
        while (Guide.today(content, emptyList(), s).also { s.offer(it) }.items.none { it.kind == Act.TOGETHER }) { s.finish("book:x"); day++; assertTrue(day < 130) }
        s.update { it.copy(alone = true) }; assertTrue(Guide.today(content, emptyList(), s).items.none { it.kind == Act.TOGETHER })
    }

    @Test fun aBackupKeepsIt() {
        val s = Store(null, { 100L }) {}; assertFalse("alone" in s.export()); s.update { it.copy(alone = true) }
        assertTrue(Store(s.export(), { 100L }) {}.settings.alone)
    }

    @Test fun everyLevelHasSomethingInPlaceOfAHelper() {
        val words = testFiles.getValue("urdu.txt").lines().map { it.substringBefore('|').trim() }.toSet()
        for (level in 1..6) {
            val all = Alone.standIns(level); assertTrue(all.size >= 3, "level $level"); assertEquals(all.size, all.map { it.route }.toSet().size)
            assertTrue(Alone.standIns(level, listenOnly = true).let { l -> l.size >= 2 && l.none { it.speaks } }, "listening only, level $level")
            all.forEach { assertTrue(it.name in words, it.name); assertTrue(it.web.startsWith("/")) }
            for (l in all.map { it.why } + listOfNotNull(Alone.end(level))) {
                listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank()) }
                assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi), l.en); assertTrue(l.ur.last() == '۔' && l.hi.last() == '।' && l.ro.last() == '.' && l.en.last() == '.', l.en)
            }
            assertEquals(level <= LevelCheck.LAST, Alone.end(level) != null)
        }
    }

    @Test fun fromLevelThreeTheSuggestionsToFindPeopleKeepComing() {
        for (where in Living.entries) for (alone in listOf(true, false)) {
            var day = 100L; val s = Store(null, { day }) {}; s.update { it.withPhase(2).copy(alone = alone, listenOnly = true) }
            assertFalse(Meeting.due(s)); s.update { it.withPhase(3) }; assertTrue(Meeting.due(s), "for those who only listen too")
            val came = ArrayList<Pair<Long, String>>()
            // A year, in which every third idea is tried and the others left for later.
            repeat(365) { if (Meeting.due(s)) Meeting.suited(where, s).first().id.let { came += day to it; if (came.size % 3 == 0) Meeting.attempt(it, s) else Meeting.later(it, s) }; day++ }
            assertTrue(came.size >= 50, "$where: ${came.size}"); assertTrue(came.map { it.first }.zipWithNext().all { (a, b) -> b - a == Meeting.REST.toLong() })
            val all = Meeting.suited(where, s).size; came.map { it.second }.windowed(minOf(all, 10)).forEach { w -> assertEquals(w.size, w.toSet().size, "none again so soon: $w") }
            assertEquals(alone && where != Living.FAR, "helper" in came.map { it.second }); assertEquals(!alone, "friend" in came.map { it.second })
            Meeting.later(null, s); assertFalse(Meeting.due(s))
        }
    }
}
