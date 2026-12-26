package app.guftagu

import kotlin.test.*

/** Titles, tags, the opening set, the search and the place someone wants to hear. */
class LibraryTest {
    private val content = Content { testFiles.getValue(it) }
    private val common = content.common.keys.toList()
    private fun line(ur: String, hi: String = "", ro: String = "") = Line(ur, hi, ro, "")
    /** A recording of twenty words, half of them from [rank] on in the list of common ones. */
    private fun lib(id: String, title: String = "Health", seconds: Float = 30f, rank: Int = 100, place: String = "Lucknow") = content.clips[0].let { c ->
        c.copy(id = id, title = title, sub = place, seconds = seconds, segments = listOf(c.segments[0].copy(line = line((common.drop(10).take(10) + common.drop(rank).take(10)).joinToString(" "))))) }
    private val done = content.clips.associate { "clip:${it.id}" to 1L }

    @Test fun labelsAreRead() {
        val l = Labels("# version 7\n# a note\na | food, faith! | Eid at home | عید گھر پر | ईद घर पर\nb | food | no Urdu | | x\nc|law|A rule|اصول|नियम\n")
        assertEquals(7, l.version); assertEquals(setOf("a", "c"), l.all.keys)
        val a = l.on(lib("a")); assertEquals("Eid at home", a.name!!.en); assertEquals("ईद घर पर", a.name!!.hi); assertEquals(setOf("food", "faith"), a.about); assertTrue(a.held); assertFalse(l.on(lib("c")).held)
        assertEquals(setOf("health"), l.on(lib("z")).about, "an unlabelled one goes by its topic"); assertNull(l.on(lib("z")).name)
        assertEquals(0, l.count("Food"), "held ones aren't promised"); assertEquals(0, Labels().version); assertEquals(0, Labels("nonsense").version)
        assertEquals("Eid at home", Tongue(Words(""), false, false).name(a)); assertEquals("عید گھر پر", Tongue(Words(""), true, false).name(a)); assertEquals("ईद घर पर", Tongue(Words(""), true, true).name(a))
        assertTrue(Labels.TOPICS.keys.containsAll(content.course.flatMap { it.topics }.filter { it != "Phone call" }), "every topic but phone calls has tags: ${content.course.flatMap { it.topics } - Labels.TOPICS.keys}")
        val tags = Labels.TOPICS.values.flatten() + Course.INTERESTS.values.flatten(); assertTrue("faith" in tags && "people" !in Labels.SENSITIVE)
    }

    /** Whatever the learner likes or wherever they want to hear, these are never handed to them. */
    @Test fun heldAndShortOnesAreNeverPicked() {
        val l = (0..9).map { lib("held$it").copy(held = true, tags = setOf("faith", "health")) } + (0..9).map { lib("short$it", seconds = 4f) } + (0..19).map { lib("ok$it", seconds = 20f + it) }
        val s = Store(null, { 0L }) {}
        var day = 2L; val t = Store(null, { day }) {}; t.update { it.copy(level = 3, interests = setOf("Faith and festivals", "Health"), place = "Lucknow") }; done.forEach { (k, v) -> t.finished[k] = v }
        repeat(40) { val c = Course.plan(content, l, t).clip; assertFalse(c.id.startsWith("held") || c.id.startsWith("short"), "day $day: ${c.id}"); t.finish("clip:${c.id}"); day++ }
        assertTrue(Course.set(l, Ladder.aim(content, l, s), emptyMap(), 5).all { it.id.startsWith("ok") })
    }

    @Test fun moreFromAPlaceButNeverOnly() {
        val l = (0..39).map { lib("a$it", if (it % 2 == 0) "Cooking" else "Health", 20f + it / 4, place = "Ayodhya") } + (0..79).map { lib("l$it", if (it % 2 == 0) "Cooking" else "Travel", 20f + it / 8) }
        fun live(place: String): List<DayPlan> { var day = 2L; val s = Store(null, { day }) {}; s.update { it.copy(level = 3, place = place) }; done.forEach { (k, v) -> s.finished[k] = v }
            return List(24) { Course.plan(content, l, s).also { s.finish("clip:${it.clip.id}"); day++ } } }
        val with = live("Ayodhya"); val n = with.count { it.clip.sub == "Ayodhya" }
        assertTrue(n in 12..19, "$n of 24"); assertTrue(with.windowed(4).all { w -> w.any { it.clip.sub != "Ayodhya" } }, "never only")
        assertTrue(with.filter { it.why.why == Why.PLACE }.let { it.size >= 11 && it.all { p -> p.clip.sub == "Ayodhya" } }); assertTrue(live("").none { it.why.why == Why.PLACE })
        assertTrue(live("Bareilly").none { it.why.why == Why.PLACE }, "a place with nothing to offer changes nothing")
        // A recording beyond them isn't picked for its place alone.
        val hard = (0..9).map { lib("h$it", rank = 5000, place = "Mau") } + l
        var day = 4L; val s = Store(null, { day }) {}; s.update { it.copy(level = 1, place = "Mau") }; done.forEach { (k, v) -> s.finished[k] = v }
        repeat(12) { val c = Course.plan(content, hard, s).clip; assertNotEquals("Mau", c.sub); s.finish("clip:${c.id}"); day++ }
        assertEquals("Delhi", Places.of("Central Delhi")); assertEquals("Delhi", Places.of("New Delhi")); assertEquals("Hardoi", Places.of("Hardoi"))
    }

    @Test fun aThemeOpensWithAFew() {
        val l = (0..29).map { lib("n$it", seconds = 10f + it * 4, rank = 100 + it * 150) }.mapIndexed { i, c -> c.copy(ask = line("q${i % 9}")) } + (0..3).map { lib("same$it", seconds = 20f).copy(name = Line("ا", "अ", "a", "One title")) }
        val s = Store(null, { 5L }) {}; s.update { it.copy(level = 2) }; val aim = Ladder.aim(content, l, s)
        val set = Course.set(l, aim, emptyMap(), 5); assertEquals(10, set.size); assertEquals(1, set.count { it.id.startsWith("same") })
        assertTrue(set.groupBy { it.ask }.all { (q, c) -> q == null || c.size <= 2 }); assertTrue(aim.suits(set.first())); assertTrue(set.first().seconds < set.last().seconds)
        // Finishing one keeps it in its place for the day, and tomorrow a new one takes it.
        val first = "clip:${set[0].id}"; assertTrue(set[0] in Course.set(l, aim, mapOf(first to 5L), 5)); assertFalse(set[0] in Course.set(l, aim, mapOf(first to 5L), 6))
        assertTrue(Course.set(l, aim, l.associate { "clip:${it.id}" to 1L }, 5).isEmpty())
        val mixed = l + (0..9).map { lib("ay$it", seconds = 18f + it, place = "Ayodhya") }; val there = Course.set(mixed, aim.copy(place = "Ayodhya"), emptyMap(), 5).count { it.sub == "Ayodhya" }
        assertTrue(there in 5..9, "$there of ten from there")
    }

    @Test fun aRowSaysHowHardAndWhatsNew() {
        val aim = Aim(20f, 1500, content.common)
        assertEquals(Fit.EASY, aim.fit(lib("a", seconds = 10f, rank = 50))); assertEquals(Fit.RIGHT, aim.fit(lib("b", seconds = 20f, rank = 1300)))
        assertEquals(Fit.STRETCH, aim.fit(lib("c", seconds = 20f, rank = 2000))); assertEquals(Fit.HARD, aim.fit(lib("d", seconds = 20f, rank = 5000))); assertEquals(Fit.EASY, aim.fit(lib("e", seconds = 200f, rank = 50)), "length alone isn't hard"); assertFalse(aim.suits(lib("e", seconds = 200f, rank = 50)), "but too long for today")
        val new = aim.news(lib("d", rank = 5000)); assertEquals(2, new.size); assertTrue(new.all { content.common.getValue(Content.words(it.ur)[0]) >= 1350 }); assertTrue(aim.news(lib("a", rank = 50)).isEmpty())
        content.clips.forEach { c -> Aim(20f, 800, content.common).news(c).forEach { assertTrue(it.hi.isNotBlank() && it.ro.isNotBlank(), "$it in ${c.id}") } }
    }

    @Test fun aWordIsFoundInAnyScript() {
        val a = lib("a").let { c -> c.copy(segments = listOf(c.segments[0].copy(line = line("ہمارے گھر میں شادی ہے", "हमारे घर में शादी है", "hamaare ghar meN shaadii hai")))) }
        val b = lib("b").copy(name = Line("پرانی دلی کی سیر", "पुरानी दिल्ली की सैर", "puraanii dillii kii sair", "A walk in Old Delhi")); val s = Search.clips(listOf(a, b))
        for (q in listOf("شادی", "शादी", "shaadi", "Shadi", "shaad", "ghar men")) assertEquals(listOf("a"), s.find(q).map { it.clip.id }, q)
        assertEquals("ہمارے گھر میں شادی ہے", s.find("shadi")[0].line!!.ur, "and the line is shown")
        for (q in listOf("old delhi", "دلی", "दिल्ली")) assertEquals(listOf("b" to null), s.find(q).map { it.clip.id to it.line }, q)
        val c = lib("c").copy(name = Line("میری بریانی", "मेरी बिरयानी", Roman.of("मेरी बिरयानी"), "How I make biryani")); val t = Search.clips(listOf(c))
        for (q in listOf("बिरयानी", "मेरी", "بریانی", "biryani", "biryaani")) assertEquals(1, t.find(q).size, q)
        val tea = lib("tea").let { x -> x.copy(segments = listOf(x.segments[0].copy(line = line("چائے پیجیے", "चाय पीजिए", Roman.of("चाय पीजिए"))))) }
        for (q in listOf("chai", "chaay", "चाय")) assertEquals(1, Search.clips(listOf(tea)).find(q).size, q)
        assertEquals(2, s.find("  ").size); assertTrue(s.find("zzz").isEmpty()); assertTrue(s.find("aadi").isEmpty(), "from the start of a word")
    }

    @Test fun thePlaceIsBackedUp() {
        val s = Store(null, { 1L }) {}; s.update { it.copy(place = "Ayodhya", level = 2) }; assertEquals("Ayodhya", Store(s.export(), { 1L }) {}.settings.place)
        val old = Store(s.export().replace("\"place\"", "\"unheard\""), { 1L }) {}; assertEquals("", old.settings.place); assertEquals(2, old.settings.level, "older backups still open")
    }

    /** The sentence about today's recording must be true. */
    @Test fun everyReasonIsTrue() {
        val l = (0..59).map { lib("x$it", listOf("Cooking", "Health", "Travel")[it % 3], 15f + it, 100 + it * 20) }; var day = 1L; val s = Store(null, { day }) {}; s.update { it.copy(level = 2, interests = setOf("Food"), unit = content.course.first { u -> "Travel" in u.topics }.id) }; val seen = mutableSetOf<Why>()
        repeat(50) { val p = Course.plan(content, l, s); val c = p.clip; seen += p.why.why; assertEquals(c, p.why.clip)
            when (p.why.why) { Why.INTEREST -> { assertEquals("Food", p.why.interest); assertTrue("food" in c.about) }
                Why.UNIT -> assertTrue(c.id in p.unit!!.clips || c.title in p.unit!!.topics); Why.LEVEL, Why.PLACE -> assertTrue(Ladder.aim(content, l, s).suits(c)); Why.AGAIN, Why.REST -> assertTrue("clip:${c.id}" in s.finished)
                Why.WORDS -> assertTrue(p.why.interest.isNotEmpty()); Why.STRETCH -> assertFalse(Ladder.aim(content, l, s, reach = false).suits(c)); Why.NEAREST -> {} }
            s.rate(c.id, if (it % 7 == 3) Felt.HARD else Felt.RIGHT, 1, 1); s.finish("clip:${c.id}"); day++ }
        assertTrue(Why.INTEREST in seen && Why.UNIT in seen, seen.toString())
    }

    @Test fun clipNeedCacheStaysConsistentAcrossCallsAndMaps() {
        val c = lib("cache-test", seconds = 20f, rank = 2500)
        val base1 = c.need(content.common)
        val base2 = c.need(content.common)
        assertEquals(base1, base2)

        val shift = FloatArray(content.common.size + 1) { 1f }
        val knownWord = Content.words(c.segments[0].line.ur).last()
        content.common[knownWord]?.let { shift[it] = 0.25f }
        val shifted1 = c.need(content.common, shift)
        val shifted2 = c.need(content.common, shift)
        assertEquals(shifted1, shifted2)
        assertTrue(shifted1 <= base1)

        // Switching to a different common map invalidates the cached ranks cleanly.
        val reversed = content.common.keys.reversed().mapIndexed { i, w -> w to i }.toMap()
        val other = c.need(reversed)
        assertNotEquals(base1, other)
        assertEquals(other, c.need(reversed))
        assertEquals(base1, c.need(content.common))

        // Aim.load memoization and lazy prefix check match expected results.
        val aim = Aim(20f, 1500, content.common)
        assertEquals(aim.load(c), aim.load(c))
        assertEquals(2, aim.news(lib("news-test", rank = 5000)).size)
    }
}
