package app.guftagu

import kotlin.test.*

class QualityTest {
    private val content = Content { testFiles.getValue(it) }
    private fun lib(id: String, seconds: Float = 30f) = content.clips.first { it.id == "khana" }.copy(id = id, title = "Health", seconds = seconds)
    /** Someone very comfortable, who has heard the app's own recordings and practised for [since] days. */
    private fun learner(day: () -> Long, since: Long = 100) = Store(null, day) {}.also { s -> s.update { it.copy(level = 4) }; content.clips.forEach { s.finished["clip:${it.id}"] = 0L }; s.days[day() - since] = DayLog(reviews = 1) }

    @Test fun oldFaultsStillLoad() {
        val old = """{"version":1,"memory":{},"days":{},"finished":{},"misses":{},"heard":{"a":{"felt":"HARD","right":1,"asked":3,"fault":"SOUND"},"b":{"felt":"","right":0,"asked":0,"fault":"WORDS"},"c":{"felt":"","right":0,"asked":0,"fault":"UNSUITABLE"}},""" + Store(null, { 1 }) {}.export().substringAfter("\"heard\":{},")
        val s = Store(old, { 1 }) {}
        assertEquals(mapOf("a" to Heard(Felt.HARD, 1, 3, Fault.SOUND), "b" to Heard(fault = Fault.WORDS), "c" to Heard(fault = Fault.UNSUITABLE)), s.heard.toMap())
        Fault.entries.forEach { s.flag("x${it.name}", it) }; s.rate("a", Felt.EASY, 2, 3, 2); s.rate("a", Sounded.STIFF)
        val t = Store(s.export(), { 1 }) {}; assertEquals(s.heard.toMap(), t.heard.toMap()); assertEquals(Heard(Felt.EASY, 2, 3, Fault.SOUND, Sounded.STIFF, 2), t.heard["a"])
        assertTrue("a easy 2/3 sound stiff" in t.report())
    }

    @Test fun askedNowAndThenAndNeverTwice() {
        var day = 1L; val s = Store(null, { day }) {}
        val asked = (0 until 40).filter { n -> Quality.ask(s, "r$n", emptySet()).also { s.finish("clip:r$n"); assertEquals(it, Quality.ask(s, "r$n", emptySet()), "the same once it's finished") } }
        assertEquals((2 until 40 step 4).toList(), asked)
        s.rate("r38", Sounded.TALKING); assertFalse(Quality.ask(s, "r38", emptySet()))
        val t = Store(null, { day }) {}; val doubts = (0 until 40).map { "r$it" }.toSet()
        assertEquals((2 until 40 step 2).toList(), (0 until 40).filter { n -> Quality.ask(t, "r$n", doubts).also { t.finish("clip:r$n") } })
    }

    @Test fun readAloudOnesSinkAndDoubtsAreNeverHidden() {
        val s = learner({ 100 }); val sink = Quality.sink(s, setOf("doubt"))
        assertEquals(20f, sink("doubt")); assertEquals(0f, sink("other"))
        s.rate("doubt", Sounded.TALKING); assertEquals(0f, sink("doubt"), "the learner's own ear counts for more"); s.rate("other", Sounded.READ); assertEquals(60f, sink("other"))
        assertTrue(s.away.isEmpty())
        // Heard long ago, too hard, and read aloud: it isn't the one to come back.
        val l = listOf(lib("a"), lib("b")); for (i in listOf("a", "b")) { s.finished["clip:$i"] = if (i == "a") 10 else 20; s.rate(i, Felt.HARD, 0, 3) }
        fun pick(day: Long) = Course.clip(content, l, null, s.past(), day, s.heard, Aim(30f)).id
        assertEquals("a", pick(99)); s.rate("a", Sounded.READ); assertEquals("b", pick(99))
        s.rate("b", Sounded.READ); assertTrue(pick(99) in setOf("a", "b") + content.clips.map { it.id }, "still there if nothing else is")
        // A doubtful one gives way to one like it, and is still given when it's the only one.
        val real = content.doubts.first(); val t = learner({ 100 })
        fun offer(vararg c: Clip) = Course.plan(content, c.toList(), t).clip.id
        assertEquals("z", offer(lib(real, 60f), lib("z", 65f))); assertEquals(real, offer(lib(real, 60f)))
    }

    @Test fun wellReviewedFirstAndOneInFiveUnheardOf() {
        val good = (0 until 300).associate { "g$it" to Said(talking = 3) }; val poor = (0 until 300).associate { "p$it" to Said(read = 2, stiff = 1) }
        val library = (0 until 300).flatMap { listOf(lib("g$it"), lib("p$it"), lib("n$it")) }
        fun live(since: Long, crowd: Crowd): List<String> { var day = 1000L; val s = learner({ day }, since); s.crowd = crowd
            return List(100) { Course.plan(content, library, s).clip.id.also { s.finished["clip:$it"] = day; day++ } }.filter { it[0] in "gpn" } }
        val seasoned = live(100, Crowd(true, good + poor)); assertEquals(100, seasoned.size)
        assertEquals(20, seasoned.count { it.startsWith("n") }, "one in five nobody has judged"); assertEquals(80, seasoned.count { it.startsWith("g") }); assertEquals(0, seasoned.count { it.startsWith("p") })
        assertTrue(live(0, Crowd(true, good + poor)).take(14).all { it.startsWith("g") }, "only good ones in the first two weeks")
        // Two answers aren't enough to go by, and without taking part nothing changes.
        assertEquals(live(100, Crowd()), live(100, Crowd(false, good.mapValues { Said(talking = 2) })))
    }

    /** One recording finished and another reported before the end used to stop Today and the Library from opening. */
    @Test fun reportingOneThatWasNeverFinished() {
        val s = Store(null, { 5 }) {}; s.finish("clip:dar"); s.rate("dar", Felt.RIGHT, 1, 2); s.flag("pahaad", Fault.CUT)
        assertTrue(Course.plan(content, emptyList(), s).clip.id != "pahaad")
    }

    @Test fun setAsideByOthersIsNotOffered() {
        val s = learner({ 100 }); s.crowd = Crowd(true, hidden = setOf("dar", "x")); assertEquals(setOf("dar", "x"), s.away); assertTrue(s.hidden.isEmpty(), "the learner hid nothing")
        assertEquals(Long.MAX_VALUE, s.past()["clip:x"]); assertFalse("x" in s.finished); assertFalse("x" in s.export())
    }

    /** The service, as far as the phone knows it. */
    private class Service(var code: Int = 200) { val got = mutableListOf<Errand>(); var summary = """{"format":1,"hidden":["bad"],"said":{"a":[3,0,1,2,1,0]}}"""
        fun run(v: Votes, now: Long) { while (true) { val e = v.next(now) ?: break; got += e; v.answered(e, code, if (e.path == "summary") summary else "{}", now) } } }

    @Test fun nothingLeavesUntilYes() {
        var saved = ""; val v = Votes(null) { saved = it }; val s = Store(null, { 1 }) {}; s.answered = { v.add(s, it) }; val net = Service()
        s.rate("a", Felt.HARD, 1, 3); net.run(v, 0); assertTrue(net.got.isEmpty() && v.left == 0 && saved.isEmpty(), "not even noted down")
        v.yes(); net.run(v, 1); assertEquals(listOf(Errand("summary", null)), net.got, "nothing from before"); assertEquals(Crowd(true, mapOf("a" to Said(3, 0, 1)), setOf("bad")), v.crowd)
        s.update { it.copy(level = 3) }; s.finish("clip:b"); s.rate("b", Felt.EASY, 2, 3, 2); s.rate("b", Sounded.TALKING); net.got.clear(); assertEquals(1, v.left, "one vote for each recording")
        net.run(v, 2); val phone = Regex("\"phone\":\"([0-9a-f]{32})\"").find(net.got.single().body!!)!!.groupValues[1]
        assertEquals("""{"phone":"$phone","votes":[{"id":"b","felt":"easy","sounded":"talking","right":2,"asked":3,"done":true,"plays":2,"level":3}]}""", net.got.single().body, "exactly what the consent says"); assertTrue(v.sent)
        s.flag("b", Fault.CUT); s.flag("q", Fault.READ); s.flag("q", null); net.got.clear(); net.run(v, 3)
        assertTrue("\"fault\":\"cut\"" in net.got.single().body!!); assertTrue("{\"id\":\"q\"}" in net.got.single().body!!, "taken back")
        // The number lives here alone, and survives a restart.
        assertFalse(phone in s.export() || phone in s.report()); val again = Votes(saved) {}; assertTrue(again.on && again.sent); assertEquals(v.crowd, again.crowd)
        net.got.clear(); net.run(again, 3); assertTrue(net.got.isEmpty()); net.run(again, 25 * 3_600_000L); assertEquals(listOf("summary"), net.got.map { it.path }, "once a day")
    }

    @Test fun offlineItWaitsAndDeletingWins() {
        var saved = ""; val v = Votes(null) { saved = it }; val s = Store(null, { 1 }) {}; s.answered = { v.add(s, it) }; val net = Service(0); val hour = 3_600_000L
        v.yes(); repeat(120) { s.rate("r$it", Felt.RIGHT, 1, 1) }; net.run(v, 0); assertEquals(1, net.got.size, "one try, then a rest"); net.run(v, hour / 2); assertEquals(1, net.got.size); assertEquals(120, v.left)
        net.code = 503; net.run(v, hour); assertEquals(120, v.left); net.code = 200; net.got.clear(); net.run(v, 2 * hour + 1); assertEquals(listOf("votes", "votes", "votes", "summary"), net.got.map { it.path }); assertEquals(0, v.left)
        // A broken or absurd summary changes nothing, and the last good one stays.
        val good = v.crowd; for (bad in listOf("", "<html>", """{"format":2,"hidden":[],"said":{}}""", """{"format":1,"hidden":[],"said":{"a":[1]}}""")) { net.summary = bad; net.run(v, 200 * hour); assertEquals(good, v.crowd); v.yes(); net.summary = """{"format":1,"hidden":["bad"],"said":{"a":[3,0,1,2,1,0]}}"""; net.run(v, 200 * hour) }
        net.summary = """{"format":1,"hidden":[${(0..100).joinToString { "\"h$it\"" }}],"said":{}}"""; net.run(v, 300 * hour); assertTrue(v.crowd.on && v.crowd.hidden.isEmpty(), "too many to believe")
        // An answer changed while the first is on its way is sent again.
        s.rate("r1", Felt.HARD, 0, 1); val e = v.next(301 * hour)!!; s.rate("r1", Felt.EASY, 1, 1); v.answered(e, 200, "{}", 301 * hour); assertEquals(1, v.left)
        // Deleting works with no connection, outlives a restart, and turning on again starts with another number.
        val phone = Regex("[0-9a-f]{32}").find(e.body!!)!!.value; v.forget(); assertFalse(v.on || v.sent); assertTrue(v.erasing); assertEquals(0, v.left); assertEquals(Crowd(), v.crowd)
        val w = Votes(saved) {}; assertTrue(w.erasing && !w.on); w.yes(); net.got.clear(); net.run(w, 0); assertEquals("""{"phone":"$phone"}""", net.got.first { it.path == "delete" }.body); assertFalse(w.erasing)
        w.add(s, "r2"); net.run(w, 0); assertFalse(phone in net.got.last().body!!)
        // A refusal isn't repeated for ever.
        net.code = 400; w.add(s, "r3"); net.run(w, 0); assertEquals(0, w.left)
    }

    /** The random number of one phone must not travel to another, or into a file the learner hands on. */
    @Test fun stoppingSendsNothingMore() {
        val v = Votes(null) {}; val s = Store(null, { 1 }) {}; val net = Service(); v.yes(); v.add(s, "a"); v.no(); net.run(v, 0); assertTrue(net.got.isEmpty()); assertFalse(v.sent)
        v.forget(); assertFalse(v.erasing, "nothing was sent, so there is nothing to delete")
    }
}
