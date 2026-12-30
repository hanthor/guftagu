package app.guftagu

import kotlin.test.*

class GuideTest {
    private val content = Content { testFiles.getValue(it) }
    private val common = content.common.keys.toList()
    private fun lib(id: String, title: String = "Health", seconds: Float = 30f, rank: Int = 100, place: String = "Lucknow") = content.clips[0].let { c ->
        c.copy(id = id, title = title, sub = place, seconds = seconds, segments = listOf(c.segments[0].copy(line = Line((common.drop(10).take(10) + common.drop(rank).take(10)).joinToString(" "), "", "", "")))) }
    private val done = content.clips.associate { "clip:${it.id}" to 1L }
    private val library = listOf("Cooking", "Health", "Travel", "Technology", "Festivals", "Family").flatMapIndexed { n, t -> (0..19).map { lib("g$n-$it", t, 10f + it * 2, 100 + it * 30, listOf("Lucknow", "Patna", "Jaipur", "Mumbai", "Delhi")[it % 5]).copy(ask = if (it < 6) content.prompts[n].asked.first().let { q -> Line(q, "", "", "") } else null) } }
    /** Lives [days] days, doing on each what [does] says, and tells what each brought. */
    private fun live(days: Int, set: Settings = Settings(level = 3), store: (() -> Long) -> Store = { d -> Store(null, d) {} }, does: Store.(Item) -> Boolean): Pair<Store, List<Agenda>> {
        var day = 100L; val s = store { day }; s.update { set }
        return s to List(days) { val a = Guide.today(content, library, s); s.offer(a); a.items.forEach { if (s.does(it)) s.act(it) }; s.addTime(900); day++; a }
    }
    private fun Store.act(i: Item) { when (i.kind) {
        Act.RECALL -> Guide.queue(content, this).forEach { grade(it, Grade.GOOD) }
        Act.HEAR, Act.AGAIN -> { rate(i.key.substringAfter(':'), Felt.RIGHT, 2, 3); finish(i.key) }
        Act.RETELL -> { tell(Telling((told.keys.maxOrNull() ?: 0) + 1, day(), 30f, first = i.key.substringAfter(':').toInt())); finish("tell") }
        Act.TELL, Act.LIFE -> { tell(Telling((told.keys.maxOrNull() ?: 0) + 1, day(), 40f, round = i.key.substringAfter(':'))); finish("tell") }
        Act.TOGETHER -> finish(TOGETHER)
        Act.ASK -> talked(Talk((talks.keys.maxOrNull() ?: 0) + 1, day(), "day"))
        else -> finish(i.key) } }

    @Test fun aDayIsVariedAndNoTwoWeeksAreAlike() {
        val (s, days) = live(30) { true }
        days.drop(4).forEach { a -> assertTrue(a.items.size in 3..Guide.MOST, "$a"); assertEquals(a.items.size, a.items.map { it.kind }.toSet().size); assertTrue(a.items.any { it.kind.stage == Stage.TAKE_IN } && a.items.any { it.kind.stage == Stage.USE }, "$a"); assertEquals(a.items.filter { it.kind == Act.RECALL }, a.items.take(a.items.count { it.kind == Act.RECALL }), "$a") }
        days.drop(4).windowed(3).forEach { w -> assertTrue(w.any { a -> a.items.any { it.kind.stage == Stage.USE && it.kind != Act.READ } }, "speaking has its turn: $w") }
        println(days.joinToString("\n") { a -> a.items.joinToString(" ") { it.kind.name + if (it.cause == Cause.KIND) "" else "(" + it.cause.name + it.note + ")" } })
        val shapes = days.drop(4).map { a -> a.items.map { it.kind } }; assertTrue(shapes.toSet().size >= 10, "${shapes.toSet().size} shapes"); assertTrue(shapes.zipWithNext().count { (a, b) -> a == b } <= 4)
        val new = days.mapNotNull { a -> a.items.find { it.kind == Act.HEAR }?.key }; assertEquals(new.size, new.toSet().size, "never one twice"); assertTrue(new.size >= 6, "$new")
        val kinds = days.flatMap { it.items }.map { it.kind }.toSet(); assertTrue(kinds.containsAll(setOf(Act.RECALL, Act.HEAR, Act.STORY, Act.CONVERSE, Act.SPEAK, Act.ASK)), "$kinds"); assertTrue(s.tastes.getValue(Act.HEAR).share > 0.8f)
    }

    @Test fun aDayIsRememberThenTakeInThenUse() {
        for (level in listOf(1, 2, 3, 4)) {
            val (_, days) = live(8, Settings(level = level)) { true }
            days.forEach { a -> assertEquals(a.items.map { it.kind.stage }.sorted(), a.items.map { it.kind.stage }, "in order: $a") }
            days.drop(3).forEach { a -> assertTrue(a.items.any { it.kind.stage == Stage.TAKE_IN } && a.items.any { it.kind.stage == Stage.USE }, "level $level: $a") }
        }
        // No Library format is favoured: each one open at this level turns up, and none two days running as the first thing taken in.
        val (_, days) = live(16) { true }
        val first = days.drop(5).map { a -> a.items.first { it.kind.stage == Stage.TAKE_IN && it.kind !in setOf(Act.HEAR, Act.LISTEN) }.kind }   // beside Real voices, which is there every day
        assertTrue(first.toSet().size >= 2, "$first"); assertTrue(first.zipWithNext().count { (a, b) -> a == b } <= 2, "$first")
    }

    @Test fun realVoicesAreThereEveryDayFromLevelTwoWithAnotherFormatBesideThem() {
        for (level in 2..6) {
            val (_, days) = live(12, Settings().withPhase(level)) { true }
            days.drop(3).forEach { a -> assertTrue(a.items.any { it.kind == Act.HEAR }, "level $level: $a"); assertTrue(a.items.any { it.kind.stage == Stage.TAKE_IN && it.kind != Act.HEAR }, "level $level, another format: $a") }
        }
        val (_, first) = live(12, Settings().withPhase(1)) { true }
        assertTrue(first.all { a -> a.items.none { it.kind == Act.HEAR } }, "not at level 1")
    }

    @Test fun movingUpPartWayThroughTheFirstDayStillBringsRealVoices() {
        val s = Store(null, { 100L }) {}; s.update { Settings().withPhase(1) }
        val a = Guide.today(content, library, s); s.offer(a); a.items.forEach { s.act(it) }
        s.update { it.withPhase(4) }
        assertTrue(Guide.today(content, library, s).items.any { it.kind == Act.HEAR })
    }

    @Test fun fromLevelThreeTheFirstDayHasAllThreeSteps() {
        for (level in 1..6) {
            val (_, days) = live(1, Settings().withPhase(level)) { true }
            val stages = days[0].items.map { it.kind.stage }.toSet()
            if (level >= 3) assertEquals(Stage.entries.toSet(), stages, "level $level: ${days[0]}") else assertFalse(Stage.USE in stages, "level $level: ${days[0]}")
        }
    }

    @Test fun nothingDueMeansNoRememberStepRatherThanATickedOne() {
        for (level in 0..4) { val s = Store(null, { 100L }) {}; s.update { it.withPhase(level.coerceAtLeast(1)) }
            val a = Guide.today(content, library, s); a.items.forEach { assertFalse(Guide.done(content, s, it), "$it") }
            if (Guide.queue(content, s).isEmpty()) assertTrue(a.items.none { it.kind == Act.RECALL }) }
    }

    @Test fun thereIsAlwaysOneMore() {
        var day = 100L; val s = Store(null, { day }) {}; s.update { Settings(level = 3) }
        repeat(8) { val x = Guide.today(content, library, s); s.offer(x); x.items.forEach { s.act(it) }; s.addTime(900); day++ }
        val a = Guide.today(content, library, s); s.offer(a); a.items.forEach { s.act(it) }
        var now = a
        repeat(2) { val b = Guide.more(content, library, s); assertEquals(now.items.size + 1, b.items.size, "$b"); assertEquals(now.items, b.items.dropLast(1), "added at the end"); s.offer(b); s.act(b.items.last()); assertEquals(b, Guide.today(content, library, s)); now = b }
        var last = now; repeat(60) { val b = Guide.more(content, library, s); s.offer(b); last = b }
        assertEquals(last, Guide.more(content, library, s), "and it stops when nothing else suits")
    }

    @Test fun theListStaysAllDayAndDoneIsDone() {
        var day = 100L; val s = Store(null, { day }) {}; s.update { it.copy(level = 3) }; val a = Guide.today(content, library, s); s.offer(a)
        a.items.forEach { i -> assertFalse(Guide.done(content, s, i), "$i"); s.act(i); assertTrue(Guide.done(content, s, i), "$i"); assertEquals(a, Guide.today(content, library, s)) }
        day++; assertNotEquals(a.items, Guide.today(content, library, s).items)
    }

    @Test fun somethingElseIsReallySomethingElse() {
        var day = 100L; val s = Store(null, { day }) {}; s.update { Settings(level = 3) }
        while (day < 105) { val x = Guide.today(content, library, s); s.offer(x); x.items.forEach { s.act(it) }; s.addTime(900); day++ }
        val a = Guide.today(content, library, s); s.offer(a); val i = a.items.last { it.kind != Act.RECALL && it.kind != Act.HEAR }
        val b = Guide.swap(content, library, s, i); assertTrue(b.items.none { it.key == i.key }); assertEquals(a.items - i, b.items.filter { it in a.items }); assertTrue(b.items.none { it.kind == i.kind })
        val h = a.items.first { it.kind == Act.HEAR }; s.offer(b); val c = Guide.swap(content, library, s, h); val n = c.items.first { it.kind == Act.HEAR }; assertNotEquals(h.key, n.key); s.offer(c)
        assertEquals("clip:" + Course.plan(content, library, s).clip.id, n.key, "the day's recording is the swapped one")
        assertEquals(c, Guide.today(content, library, s)); assertEquals(c, Guide.today(content, library, Store(s.export(), { s.day() }) {}), "also after the app was closed")
        // Cards are only put off until tomorrow, and turning things down doesn't empty the day.
        var t = 200L; val r = Store(null, { t }) {}; r.update { it.copy(level = 3) }; val f = Guide.today(content, library, r); r.offer(f); r.offer(Guide.swap(content, library, r, f.items.first { it.kind == Act.RECALL }))
        assertTrue(r.offer!!.items.none { it.kind == Act.RECALL }); repeat(12) { r.offer(Guide.swap(content, library, r, r.offer!!.items.last())) }; assertTrue(r.offer!!.items.size >= f.items.size - 1, "${r.offer}"); t++; assertTrue(Guide.today(content, library, r).items.any { it.kind == Act.RECALL })
        // Until there is nothing left to give.
        var d = c; repeat(400) { val x = d.items.firstOrNull() ?: return@repeat; d = Guide.swap(content, library, s, x); s.offer(d) }; assertTrue(d.items.size <= Guide.MOST)
    }

    @Test fun whatIsNeverDoneComesLessOften() {
        fun stories(does: Boolean) = live(40) { it.kind != Act.STORY || does }.second.drop(10).count { a -> a.items.any { it.kind == Act.STORY } }
        val liked = stories(true); val left = stories(false); println("stories in 30 days: $liked if done, $left if left"); assertTrue(left < liked); assertTrue(left > 0, "but it's still tried now and then")
        val (s, days) = live(40) { it.kind != Act.SPEAK }; assertTrue((s.tastes[Act.SPEAK]?.share ?: 0f) <= 0.4f, "${s.tastes}"); assertTrue(days.takeLast(14).count { a -> a.items.any { it.kind == Act.SPEAK } } <= 6)
    }

    @Test fun everyCauseIsTrue() {
        val seen = mutableSetOf<Cause>(); var day = 100L; val s = Store(null, { day }) {}; s.update { it.copy(level = 3) }
        repeat(50) { d -> val a = Guide.today(content, library, s); val clip = (content.clips + library).find { c -> a.items.any { it.key == "clip:${c.id}" && it.kind == Act.HEAR } }; s.offer(a)
            a.items.forEach { i -> seen += i.cause; val n = i.note.toIntOrNull() ?: 0
                when (i.cause) {
                    Cause.THEME -> assertTrue(a.items.filter { it.kind.stage == Stage.TAKE_IN }.any { t -> if (t.kind == Act.HEAR || t.kind == Act.AGAIN) i.key in content.course.first { u -> u.id == Course.theme(content, (content.clips + library).first { "clip:${it.id}" == t.key }) }.steps else content.course.any { u -> t.key in u.steps && i.key in u.steps } }, "$a"); Cause.UNIT -> assertTrue(i.key in Course.now(content, library, s)!!.steps)
                    Cause.DUE -> assertEquals(n, Guide.queue(content, s).count { !it.isNew }); Cause.NEW -> assertTrue(s.days.values.none { l -> l.done.any { it.substringBefore(':') == i.key.substringBefore(':') && it != "clip:" } } || i.kind == Act.AGAIN, "$i")
                    Cause.HARD -> assertEquals(Felt.HARD, s.heard.getValue(i.key.substringAfter(':')).felt); Cause.GAP -> assertTrue(n >= 3); else -> {} } }
            if (d % 9 < 5) a.items.forEach { s.act(it) }
            a.items.find { it.kind == Act.HEAR }?.let { if (d % 4 == 0 && it.key in s.finished) s.rate(it.key.substringAfter(':'), Felt.HARD, 0, 3) }; day++ }
        println(seen); assertTrue(seen.containsAll(listOf(Cause.DUE, Cause.PICK, Cause.GAP)), "$seen")
    }

    @Test fun aBeginnersFirstDay() {
        for (level in listOf(0, 2, 3, 4)) {
            val s = Store(null, { 100L }) {}; s.update { it.copy(level = level) }; val a = Guide.today(content, emptyList(), s)
            assertEquals(Act.RECALL, a.items[0].kind); assertTrue(a.items.count { it.kind != Act.LISTEN } in 1..if (s.settings.effectivePhase >= 3) 3 else 2, "level $level: $a"); assertTrue(a.items.none { it.kind == Act.SPEAK || it.kind == Act.ASK })
        }
        val b = Store(null, { 100L }) {}; b.update { it.copy(level = 1) }; val bDay1 = Guide.today(content, emptyList(), b)
        assertTrue(bDay1.items.size in 1..2)
        assertTrue(bDay1.items.all { it.kind == Act.WATCH || it.kind == Act.BOOK }, "Phase 1 Day 1 is visual CI only: ${bDay1.items}")
        val (_, days) = live(40, Settings(level = 1)) { true }
        assertTrue(days.all { a -> a.items.none { it.kind == Act.SPEAK || it.kind == Act.ASK || it.kind == Act.CONVERSE || it.kind == Act.HEAR } })
    }

    /** Fast, unclear talk is harder than the same words spoken slowly and clearly, and more so for someone whom speed stops. */
    @Test fun speedAndClearnessCount() {
        val c = library[10]; fun aim(p: Pace?, fast: Float = 1f) = Aim(30f, 900, content.common, pace = if (p == null) emptyMap() else mapOf(c.id to p), fast = fast)
        val plain = aim(null).load(c); assertTrue(aim(Pace(4.2f, 60)).load(c) > plain * 1.4f); assertTrue(aim(Pace(2.2f, 95)).load(c) < plain); assertTrue(aim(Pace(4.2f, 80), 2f).load(c) > aim(Pace(4.2f, 80)).load(c)); assertEquals(aim(null).fit(c), aim(null).fit(c.copy(seconds = 200f)), "length alone isn't hard")
        assertTrue(content.pace.size > 2000); assertTrue(content.clips.all { it.id in content.pace }, "${content.clips.map { it.id } - content.pace.keys}")
    }

    @Test fun olderBackupsStillOpen() { val s = Store(null, { 5L }) {}; assertFalse("\"offer\"" in s.export()); s.offer(Guide.today(content, library, s)); s.pass("talk:x"); val t = Store(s.export(), { 5L }) {}; assertEquals(s.offer, t.offer); assertEquals(s.passed.toMap(), t.passed.toMap())
        assertEquals(1, Store(s.export().replace("\"RECALL\"", "\"DANCE\""), { 5L }) {}.let { s.offer!!.items.size - it.offer!!.items.size }, "a kind from a later version is left out") }

    @Test fun whatTheyAskedToHearAgainComesOnItsDay() {
        var day = 100L; val s = Store(null, { day }) {}; s.update { Settings(level = 3) }
        fun heard(id: String, again: Int?, felt: Felt = Felt.RIGHT) { s.finish("clip:$id"); s.rate(id, felt, 2, 3, again = again) }
        heard("g1-3", 2); heard("g2-3", 0, Felt.HARD); heard("g3-3", 7)
        fun again() = Guide.today(content, library, s).also { s.offer(it) }.items.filter { it.kind == Act.AGAIN }
        day++; assertTrue(again().isEmpty(), "not before"); day++; val due = again(); assertEquals(listOf(Item(Act.AGAIN, "clip:g1-3", Cause.ASKED)), due)
        heard("g1-3", null); assertTrue(Guide.done(content, s, due[0]))
        repeat(30) { day++; again().forEach { assertNotEquals("clip:g2-3", it.key, "done with"); if (it.key == "clip:g3-3") { assertTrue(day >= 107); heard("g3-3", 0) } } }; assertEquals(0, s.heard["g3-3"]!!.again)
        val t = Store(null, { day }) {}; t.restore(s.export()); assertEquals(s.heard.toMap(), t.heard.toMap())
    }
}
