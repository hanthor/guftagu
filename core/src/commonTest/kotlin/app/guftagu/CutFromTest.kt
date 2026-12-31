package app.guftagu

import kotlin.test.*

/** A long recording and the stretches cut from it hold the same sound, so hearing one makes the other old. */
class CutFromTest {
    private val content = Content { testFiles.getValue(it) }
    private fun lib(id: String, seconds: Float, from: String? = null) = content.clips.first { it.id == "khana" }.copy(id = id, seconds = seconds, cutFrom = from)
    private val long = lib("long", 30f); private val one = lib("one", 40f, "long"); private val two = lib("two", 50f, "long"); private val other = lib("other", 60f)
    private val all = listOf(long, one, two, other)
    private val aim = Aim(30f)
    /** The app's own have been heard, too lately to come back. */
    private val own get() = content.clips.associate { "clip:${it.id}" to 95L }
    private fun pick(library: List<Clip>, done: Map<String, Long>) = Course.pick(content, library, null, own + done, 100, aim = aim).clip.id
    private fun store(done: Map<String, Long>) = Store(null, { 100L }) {}.also { it.finished.putAll(done) }

    @Test fun theSourceIsRead() {
        val text = "# s | 1 | Food | Delhi | Woman | 9.0\n< long\n= 0 | 9 | کیا | क्या | | \n"
        assertEquals("long", Content.clips(text).single().cutFrom)
        assertNull(Content.clips(text.replace("< long\n", "")).single().cutFrom)
    }

    @Test fun stretchesOfAHeardRecordingAreNotNew() {
        for (key in listOf("clip:long", "on:long")) {
            val done = mapOf(key to 95L)
            assertEquals("other", pick(listOf(one, two, other), done), key)
            assertEquals("other", Ladder.next(emptyList(), listOf(one, other), done, 100, aim = aim).id, key)
            assertEquals(listOf("other"), Course.set(listOf(one, two, other), aim, done, 100).map { it.id }, key)
        }
    }

    @Test fun aRecordingWithAHeardStretchIsNotNewButItsOtherStretchesAre() {
        for (key in listOf("clip:one", "on:one")) {
            val done = mapOf(key to 95L)
            assertNotEquals("long", pick(all, done), key)
            assertNotEquals("long", Ladder.next(emptyList(), listOf(long, one, other), done, 100, aim = aim).id, key)
            val set = Course.set(all, aim, done, 100).map { it.id }
            assertTrue("two" in set && "long" !in set, "$key: $set")
        }
        assertEquals("two", pick(all, mapOf("clip:one" to 95L)))
    }

    @Test fun aHiddenRecordingThatWasHeardStillCounts() {
        val s = store(mapOf("clip:long" to 95L)).also { it.heard["long"] = Heard(fault = Fault.SOUND) }
        assertTrue("long" in s.away)
        assertEquals("other", pick(listOf(one, two, other), s.past()))
    }

    @Test fun aHiddenStretchThatWasHeardStillCounts() {
        val here = Cuts.link(all)
        // Hidden by this learner, or by enough other listeners.
        val mine = store(mapOf("clip:one" to 95L)).also { it.heard["one"] = Heard(fault = Fault.SOUND) }
        val others = store(mapOf("on:one" to 95L)).also { it.crowd = Crowd(hidden = setOf("one")) }
        for (s in listOf(mine, others)) {
            val shown = here.filter { it.id !in s.away }
            assertEquals(3, shown.size)
            assertNotEquals("long", pick(shown, s.past()))
            assertNotEquals("long", Ladder.next(emptyList(), shown, s.past(), 100, aim = aim).id)
            assertFalse("long" in Course.set(shown, aim, s.past(), 100).map { it.id })
            s.finished["on:other"] = 50L
            assertNotEquals("long", Flow.queue(shown, content, s, 5).first().id)
        }
    }

    @Test fun oneListDoesNotOfferBoth() {
        val got = Course.set(all, aim, emptyMap(), 100).map { it.id }
        assertFalse("long" in got && ("one" in got || "two" in got), got.toString())
        val next = Course.ahead(long, all, aim, store(emptyMap())).map { it.id }
        assertEquals(listOf("long", "other"), next)
    }

    @Test fun inKeepListeningTheSameSoundCountsAsHeardAtOnce() {
        fun queue(done: Map<String, Long>, clips: List<Clip> = all) = Flow.queue(clips, content, store(done), 5).map { it.id }
        assertEquals("other", queue(mapOf("on:long" to 90L, "on:other" to 50L)).first())
        assertEquals("two", queue(mapOf("on:one" to 90L, "on:other" to 50L)).first())
        // With nothing heard, the stretches of a recording in the queue come after it.
        val fresh = queue(emptyMap())
        assertEquals(listOf("one", "two"), fresh.takeLast(2).sorted(), fresh.toString())
    }

    /** Today's recording on the list, for a learner at [phase] who heard [done] of the library [clips], and the app's own on day 95. */
    private fun today(phase: Int, done: Map<String, Long>, clips: List<Clip>, day: Long = 100, also: Map<String, Long> = emptyMap()): String? {
        var now = day - 3
        val s = Store(null, { now }) {}; s.update { Settings().withPhase(phase) }
        // A few days of practice first: on the first ones a level 2 list may have no recording.
        while (now < day) { s.finish("tell"); now++ }
        s.finished.putAll(own + done + also)
        return Guide.today(content, clips, s).items.find { it.kind == Act.HEAR }?.key?.removePrefix("clip:")
    }
    /** Common words only, so that how long it is decides its level. */
    private fun three(seconds: Float): List<Clip> {
        val easy = content.clips.first().segments.first().copy(line = Line(content.common.keys.take(5).joinToString(" "), "", "", ""))
        return Cuts.link(listOf(lib("long", seconds), lib("one", seconds, "long"), lib("other", seconds)).map { it.copy(segments = listOf(easy)) })
    }
    private val heardOne = mapOf("clip:one" to 95L)

    @Test fun todayAtLevelTwoDoesNotPickTheSameSound() {
        assertEquals("other", today(2, heardOne, three(10f)))
        // With nothing new left, the one heard longest ago, under either id.
        val allHeard = own.keys.associateWith { 99L }
        assertEquals("other", today(2, mapOf("clip:one" to 99L, "clip:other" to 90L), three(10f), also = allHeard))
    }

    @Test fun todaysNewLongRecordingIsNotTheSameSound() = assertEquals("other", today(5, heardOne, three(120f)))

    @Test fun whatTodayFallsBackOnIsNotTheSameSound() {
        // One of the app's own that is above the learner's level, heard today, is passed over for something new at their level.
        val hard = content.clips.first { Curriculum.clipPhase(it, content.common, content.pace) > 3 }
        assertEquals("other", today(3, heardOne, three(30f), 101, mapOf("clip:${hard.id}" to 101L)))
    }

    @Test fun theNextOnesOfALanguageWithNoCourseDoNotRepeatASound() {
        assertEquals(listOf("other"), Course.unheard(Cuts.link(all), aim, store(heardOne + ("clip:two" to 95L))).map { it.id })
        val got = Course.unheard(Cuts.link(all), aim, store(emptyMap())).map { it.id }
        assertFalse("long" in got && ("one" in got || "two" in got), got.toString())
    }

    @Test fun withoutSourcesNothingChanges() {
        val plain = all.map { it.copy(cutFrom = null) }
        assertEquals(emptyMap(), Cuts.heard(plain, mapOf("clip:long" to 95L, "on:one" to 95L)))
        assertEquals("one", pick(plain - plain[0], mapOf("clip:long" to 95L)))
    }
}
