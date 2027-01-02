package app.guftagu

import kotlin.test.*

/** An Urdu-first learner's listening stays with Urdu and shared voices for as long as there are any (#376). */
class UrduFirstListeningTest {
    private val content = Content { testFiles.getValue(it) }

    private fun store(spectrum: Int, phase: Int, day: () -> Long): Store {
        val s = Store(null, day) {}
        s.update { Settings().withSpectrum(spectrum).withPhase(phase) }
        return s
    }

    @Test fun urduFirstReachesTheFirstListeningGateOnUrduVideosAlone() {
        for (spectrum in 3..4) {
            var day = 100L
            val s = store(spectrum, 1) { day }
            val seen = mutableListOf<Watch>()
            while (PhaseEngine.listening(content, s) < PhaseEngine.FIRST_LISTENING && day < 100L + 600) {
                val a = Guide.today(content, emptyList(), s)
                s.offer(a)
                for (i in a.items) if (i.kind == Act.WATCH) content.watch.first { it.video == i.key.substringAfter(':') }.let { seen += it; s.watched(it) } else s.finish(i.key)
                s.addTime(900); day++
            }
            assertTrue(seen.isNotEmpty(), "spectrum $spectrum was offered no video")
            assertEquals(emptyList(), seen.filter { it.register == "hi" }.map { it.video }, "spectrum $spectrum was offered Hindi-only videos")
            assertTrue(PhaseEngine.listening(content, s) >= PhaseEngine.FIRST_LISTENING, "spectrum $spectrum stopped at ${PhaseEngine.listening(content, s) / 3600f} h after ${day - 100} days")
        }
    }

    @Test fun nextVideoStaysUrduOnceAllOfThemAreFinished() {
        for (spectrum in 3..4) for (phase in 1..3) {
            val done = content.watch.filter { it.register == "ur" }.mapIndexed { i, w -> "watch:${w.video}" to 1000L + i }.toMap()
            val next = Watch.next(content.watch, done, 1, phase, spectrum, content.metadata)
            assertEquals("ur", next.register, "spectrum $spectrum, phase $phase")
            assertEquals(content.watch.first { it.register == "ur" }.video, next.video, "the one seen longest ago")
        }
        assertEquals("hi", Watch.next(content.watch, emptyMap(), 1, 1, 1, content.metadata).register, "Hindi-first learners still start on Hindi")
    }

    @Test fun keepListeningPutsUrduAndSharedBeforeHindiOnly() {
        var day = 20000L
        val s = store(4, 3) { day }
        fun clip(id: String, file: String) = Clip(id, 1, "Cooking", "Lucknow", "Man", 60f, emptyList(), listOf(Segment(0f, 60f, -1, Line("چائے", "चाय", "", ""))), emptyList(), emptyList(), file = file)
        val l = listOf(clip("h1", "uttar-pradesh-hindi-easy-4/h1.ogg"), clip("f1", "delhi-hindi-formal/f1.ogg"), clip("u1", "lucknow/u1.ogg"), clip("s1", "delhi/s1.ogg"), clip("u2", "lahore-urdu/u2.ogg"))
        // The Hindi ones have been heard least recently, so they would lead were it not for the side of the spectrum.
        listOf("u1", "s1", "u2").forEach { s.finish("clip:$it") }; day += 5
        val ids = Flow.queue(l, content, s, 3).map { it.id }
        assertEquals(setOf("u1", "s1", "u2"), ids.take(3).toSet(), "got $ids")
        assertEquals(setOf("h1", "f1"), ids.drop(3).toSet(), "got $ids")
        s.update { it.withSpectrum(2) }
        assertEquals(setOf("h1", "f1"), Flow.queue(l, content, s, 3).take(2).map { it.id }.toSet(), "spectrum 2 keeps the unheard first")
    }
}
