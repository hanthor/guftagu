package app.guftagu

import kotlin.test.*

class ShelfTest {
    private var day = 20000L
    private val store = Store(null, { day }) {}
    private fun clip(id: String, seconds: Float = 60f, held: Boolean = false) = Clip(id, 1, "Cooking", "Lucknow", "Man", seconds, emptyList(), listOf(Segment(0f, seconds, -1, Line("چائے", "चाय", "", ""))), emptyList(), emptyList(), held = held)

    @Test fun onlyWhatTheyHaveManaged() {
        val l = listOf(clip("done"), clip("new"), clip("hard"), clip("held", held = true), clip("easy"))
        for (c in l) if (c.id != "new") store.finish("clip:${c.id}")
        store.rate("hard", Felt.HARD, 1, 3); store.rate("easy", Felt.EASY, 3, 3)
        assertEquals(listOf("done", "easy"), Shelf.all(l + l, store).map { it.id })
    }

    private fun List<Clip>.on() = Shelf.all(this, store)

    @Test fun recentOnesOftenAndOldOnesNowAndThen() {
        val l = (1..60).map { clip("c$it") }
        l.take(40).forEach { store.finish("clip:${it.id}") }; day += 60; l.drop(40).forEach { store.finish("clip:${it.id}") }
        var recent = 0; var old = 0; val met = mutableSetOf<String>()
        repeat(60) { t -> val m = Shelf.mix(l.on(), store, 10, t); assertEquals(10, m.size); assertEquals(10, m.toSet().size); m.forEach { if (it.id.drop(1).toInt() > 40) recent++ else { old++; met += it.id } } }
        assertTrue(recent > old * 2, "$recent recent, $old old"); assertTrue(old > 60, "at least one or so in each mix: $old"); assertTrue(met.size > 30, "and not always the same: ${met.size}")
        assertEquals(Shelf.mix(l.on(), store, 10), Shelf.mix(l.reversed().on(), store, 10), "settled for the day"); assertNotEquals(Shelf.mix(l.on(), store, 10), Shelf.mix(l.on(), store, 10, 1))
        val m = Shelf.mix(l.on(), store, 10); day++; assertNotEquals(m, Shelf.mix(l.on(), store, 10))
    }

    @Test fun neverLongerThanAskedUnlessOneIsAllThereIs() {
        val l = listOf(clip("a", 500f), clip("b", 400f), clip("c", 30f)); l.forEach { store.finish("clip:${it.id}") }
        repeat(9) { t -> assertTrue(Shelf.mix(l.on(), store, 10, t).sumOf { it.clip.seconds.toInt() } <= 600) }
        assertEquals(1, Shelf.mix(listOf(clip("a", 900f)).on(), store, 10).size); assertTrue(Shelf.mix(emptyList(), store, 10).isEmpty())
    }

    private val content by lazy { Content { testFiles.getValue(it) } }

    @Test fun whateverWasFinishedInAnyPhaseIsOnIt() {
        val c = content; val ids = { heard: Boolean -> Shelf.all(emptyList(), store, c, heard = heard).map { it.id } }
        assertEquals(emptyList(), ids(true))
        val pack = c.pointing.first(); val strip = c.strips.first(); val set = c.structuredInput.first(); val story = c.stories.first(); val bridge = c.bridge.first(); val talk = c.dialogues.first(); val book = c.books.first(); val make = c.makes.last()
        val keys = listOf(pack.key, "strip:${strip.id}", "si:${set.id}", make.finishKey("do"), "story:${story.id}", "story:${bridge.id}", "talk:${talk.id}")
        (keys + "book:${book.id}").forEach { store.finish(it) }
        assertEquals((keys + book.clip.id).toSet(), ids(true).toSet()); assertEquals(listOf(book.clip.id), ids(false), "without a voice, only what a person recorded")

        val all = Shelf.all(emptyList(), store, c, heard = true).associate { it.id to it.clip }
        assertEquals(pack.items.map { it.name() }, all.getValue(pack.key).segments.map { it.line })
        assertEquals(strip.panels.map { it.line.ur }, all.getValue("strip:${strip.id}").segments.map { it.line.ur })
        assertEquals(talk.turns.size * 2, all.getValue("talk:${talk.id}").segments.size); assertFalse(book.clip.spoken)
        val words = Words(testFiles.getValue("urdu.txt"))
        for (x in all.values.filter { it.spoken }) {
            assertTrue(x.seconds in 5f..600f, "${x.id} ${x.seconds}"); assertEquals(x.seconds, x.segments.last().end)
            for (t in listOf(x.title, x.sub, x.who)) assertTrue(t in words, "no Urdu for $t")
            for (g in x.segments) for (t in listOf(g.line.ur, g.line.hi)) { assertTrue(t.isNotBlank(), x.id); assertFalse('{' in t, "${x.id} still has both forms: $t") }
        }
    }

    @Test fun whatIsReadIsMixedByWhenItWasFinished() {
        val c = content; c.pointing.take(3).forEach { store.finish(it.key) }; day += 5; store.finish("clip:a")
        val all = Shelf.all(listOf(clip("a")), store, c, heard = true); assertEquals(4, all.size); assertEquals(listOf(20005L, 20000L), all.map { it.day }.distinct())
        assertEquals(all.toSet(), Shelf.mix(all, store, 10).toSet())
        assertEquals(1, store.finished.count { it.key.startsWith("clip:") }, "a pack doesn't count as a recording heard")
    }

    @Test fun aHelpersRecordingsAndTheWordsExplainedInThem() {
        val made = 20003 * 86_400_000L
        fun word(at: Long, w: String) = WordClarification("wsw_${at}_a1b2c3", w, audioFile = "/$w.m4a", seconds = 3f)
        fun story(id: String, vararg words: WordClarification) = PrivateStory(id, "Eid", "Ammi", StorySource.NURTURER, "/$id.m4a", seconds = 4f, segments = emptyList(), clarifications = words.toList())
        val stories = listOf(story("private_1", word(made, "مہمان"), word(0, "گھر")), story("private_2", word(made, "نیا"))); val clips = stories.map { it.toClip() }
        fun all() = Shelf.all(clips, store, stories = stories)
        assertEquals(emptyList(), all(), "not before they have been worked through")
        store.finish("clip:private_1"); assertEquals(listOf("Eid", "مہمان", "گھر"), all().map { it.clip.title }, "however short")
        assertEquals(listOf(20000L, 20000L, 20000L), all().map { it.day }, "never later than today")
        day = 20010; assertEquals(listOf(20000L, 20003L, 20000L), all().map { it.day }, "a word is as recent as its recording")
        assertEquals("/مہمان.m4a", all()[1].clip.file); assertTrue(all()[1].clip.private)
        store.rate("private_1", Felt.HARD, 1, 3); assertEquals(listOf("مہمان", "گھر"), all().map { it.clip.title }, "a hard story leaves its words")
    }

    /** A player whose time passes when told. */
    private class Tape : Playing {
        override var playing = false; override var position = 0f; override var failed = false; override var onFail: () -> Unit = {}
        var what = ""; var to = 0f; var end: () -> Unit = {}; val bad = mutableSetOf<String>()
        override fun on(clip: Clip) = clip.id == what
        override fun on(clip: Clip, from: Float) = on(clip)
        override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) { failed = clip.id in bad; playing = !failed; what = clip.id; position = from; this.to = to; end = onEnd }
        override fun stop() { playing = false }
        fun pass(seconds: Float) { var left = seconds; while (playing && left > 0) { val n = minOf(left, to - position); position += n; left -= n; if (position >= to) { playing = false; end() } } }
    }

    /** A voice that says a line when told. */
    private class Reader : Speaking {
        override val voice = Voice.HINDI; override val playing = -1; override val at = null; override val silent = false; override var available = true; override val audible get() = available
        override var reading = false; var allowed = true; var lines = emptyList<Line>(); var at0 = 0; var step: (Int) -> Unit = {}; var over: (Boolean) -> Unit = {}
        override fun connect() {}
        override fun choose() {}
        override fun say(line: Line, slow: Boolean, after: Boolean) {}
        override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) {}
        override fun teach(line: Line, then: (() -> Unit)?) {}
        override fun stop() { reading = false }
        override fun read(lines: List<Line>, step: (Int) -> Unit, over: (Boolean) -> Unit): Boolean {
            if (!allowed) return false
            this.lines = lines; this.step = step; this.over = over; at0 = 0; reading = true; step(0); return true
        }
        fun say() { if (++at0 < lines.size) step(at0) else { reading = false; over(true) } }
        fun giveOut() { reading = false; over(false) }
    }
    private fun read(id: String, vararg words: String) = Shelf.spoken(id, "On the table", "Stories", words.map { Line(it, it, "", "") })

    @Test fun recordingsAndTheVoiceTakeTurns() {
        val t = Tape(); val v = Reader(); var heard = 0; val r = ShelfRun(Voiced(t, v)) { heard += it }
        val pack = read("p", "ek do teen", "chaar paanch", "chhe"); listOf(0f, 1.8f, 3.2f).zip(pack.segments) { want, x -> assertEquals(want, x.start, .01f) }; assertEquals(4.2f, pack.seconds, .01f)
        r.start(listOf(clip("a", 10f), pack, clip("b", 10f)))
        assertTrue(t.playing); assertFalse(v.reading); t.pass(10f)
        assertEquals("p", r.clip!!.id); assertTrue(v.reading); assertFalse(t.playing); assertTrue(r.sounding); assertEquals(0f, r.position)
        v.say(); assertEquals(1.8f, r.position, .01f); v.say(); assertEquals(3.2f, r.position, .01f)
        // Paused, it carries on from a line just before, not from the beginning.
        r.pause(); assertFalse(v.reading); assertFalse(r.sounding); r.play(); assertEquals(listOf("ek do teen", "chaar paanch", "chhe"), v.lines.map { it.ur }); v.say(); v.say()
        r.back(); assertEquals("a", t.what); assertFalse(v.reading); r.next(); assertTrue(v.reading); repeat(3) { v.say() }
        assertEquals("b", r.clip!!.id); assertTrue(t.playing); assertFalse(v.reading); t.pass(10f); assertTrue(r.over); assertTrue(heard in 24..34, "$heard")
        r.play(); assertEquals("a", r.clip!!.id); r.stop(); assertFalse(t.playing)
    }

    @Test fun aVoiceThatFailsIsPassedOverAndOneThatMayNotSoundWaits() {
        val t = Tape(); val v = Reader(); val r = ShelfRun(Voiced(t, v)) {}
        val l = listOf(read("p", "ek", "do"), clip("a"), read("q", "teen"))
        r.start(l); v.say(); v.giveOut(); assertEquals("a", r.clip!!.id); assertTrue(t.playing)
        v.available = false; t.pass(60f); assertTrue(r.over); assertFalse(r.on)
        v.available = true; v.allowed = false; r.start(l); assertEquals("p", r.clip!!.id); assertFalse(r.on); assertFalse(r.over)
        v.allowed = true; r.play(); assertTrue(r.on); assertTrue(v.reading)
        // Stopped from outside, the screen sees it and pauses.
        v.stop(); assertTrue(r.on); assertFalse(r.sounding); r.pause(); assertFalse(r.on)
    }

    @Test fun keepListeningPlaysWhatIsNewAtTheLevelFirst() {
        val content = Content { testFiles.getValue(it) }
        val l = listOf(clip("short", 10f), clip("mid", 30f), clip("long", 60f), clip("held", 30f, held = true), clip("hard", 30f), clip("old", 30f))
        store.rate("hard", Felt.HARD, 1, 3); store.finish("clip:old"); day += 1
        fun ids(level: Int) = Flow.queue(l + l, content, store, level).map { it.id }
        assertEquals(emptyList(), ids(1))
        assertEquals(listOf("short", "mid", "old"), ids(2), "a step above, once the level's own are through")
        assertEquals(listOf("mid", "short", "long", "old"), ids(3))
        store.played(l[1]); assertEquals(listOf("short", "long", "old", "mid"), ids(3))
        assertEquals(listOf("old"), Shelf.all(l, store).map { it.id }, "only listening doesn't put it on the shelf")
        store.addListening(Flow.GOAL * 60); assertTrue(Flow.ITEM in store.log().done)
        val other = Store(null, { day }) {}; other.merge(store.export())
        assertEquals(Flow.GOAL * 60, other.listened); assertEquals(Flow.GOAL * 60, other.log().listened)
    }

    @Test fun itPlaysThroughByItself() {
        val t = Tape(); var heard = 0; val r = ShelfRun(t) { heard += it }; var told = 0; r.changed = { told++ }
        val l = listOf(clip("a", 10.4f), clip("b", 20.4f), clip("c", 30.4f))
        r.start(l); assertTrue(r.on); t.pass(15f); assertEquals("b", r.clip!!.id); assertEquals(4.6f, r.position, .01f)
        r.pause(); assertFalse(t.playing); assertFalse(r.on); assertEquals(15, heard); assertEquals(2.6f, r.position, .01f)
        r.toggle(); t.pass(100f); assertTrue(r.over); assertFalse(r.on); assertEquals(63, heard, "61 seconds, and two of them twice"); assertTrue(told >= 5)
        r.play(); assertEquals("a", r.clip!!.id); assertFalse(r.over); r.stop(); assertNull(r.clip); assertFalse(t.playing)
    }

    @Test fun onAndBack() {
        val t = Tape(); val r = ShelfRun(t) {}; r.start(listOf(clip("a"), clip("b"), clip("c")), 1); assertEquals("b", t.what)
        t.pass(10f); r.back(); assertEquals("b" to 0f, t.what to t.position); r.back(); assertEquals("a", t.what); r.back(); assertEquals("a", t.what)
        r.next(); r.pause(); r.next(); assertEquals("c", t.what); assertTrue(r.on); r.next(); assertTrue(r.over); assertFalse(t.playing)
    }

    @Test fun whatWontPlayIsPassedOver() {
        val t = Tape().apply { bad += listOf("a", "c") }; val r = ShelfRun(t) {}
        r.start(listOf(clip("a"), clip("b"), clip("c"))); assertEquals("b", r.clip!!.id); t.pass(60f); assertTrue(r.over); assertFalse(r.on)
        r.start(listOf(clip("b"), clip("d"))); t.pass(5f); t.playing = false; t.failed = true; t.onFail(); assertEquals("d", t.what, "one that gives out halfway"); assertTrue(r.on)
        t.bad += "b"; r.start(listOf(clip("a"), clip("b"))); assertTrue(r.over); assertFalse(r.on)
    }
}
