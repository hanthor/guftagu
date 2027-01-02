package app.guftagu

import kotlin.random.Random
import kotlin.test.*

/** Verifies M1.1 multi-routine make.txt, M1.2 solo strips, and M1.3 spectrum-aware BookBox Urdu videos. */
class StripsAndMakeTest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun fourMakeRoutinesParseAndHonorListenOnly() {
        val ids = content.makes.map { it.id }
        assertEquals(listOf("chai", "nimbu", "pack", "morning", "roti", "table", "sabzi", "kitchen"), ids)
        content.makes.forEach { m ->
            assertTrue(m.steps.size >= 7, "${m.id} steps=${m.steps.size}")
            assertTrue(m.slips.size >= 5, "${m.id} slips=${m.slips.size}")
            listOf(false, true).forEach { fem ->
                m.steps.forEach { s ->
                    val resolved = s.doing.forSpeaker(fem)
                    assertFalse("{" in resolved.ur || "{" in resolved.hi || "{" in resolved.ro, "${m.id} unresolved brace")
                }
                val thanks = m.thanks.forSpeaker(fem)
                assertFalse("{" in thanks.ur || "{" in thanks.hi || "{" in thanks.ro, "${m.id} unresolved thanks brace")
            }
        }
        assertEquals("chai:do", content.make("chai").finishKey("do"))
        assertEquals("make:nimbu:do", content.make("nimbu").finishKey("do"))
        assertEquals("chai", content.make("chai").route())
        assertEquals("make:pack:say", content.make("pack").route("say"))

        var day = 500L
        val store = Store(null, { day }) {}
        store.update { it.withPhase(2).copy(listenOnly = true, welcomed = true) }
        repeat(20) {
            val agenda = Guide.today(content, emptyList(), store)
            store.offer(agenda)
            assertTrue(agenda.items.none { it.kind == Act.MAKE && !it.key.endsWith(":do") }, "listenOnly leaked $agenda")
            agenda.items.forEach { store.finish(it.key) }
            store.addTime(600)
            day++
        }
    }

    @Test fun soloStripsMatchTogetherAndScheduleInPhase2Only() {
        val togetherIds = Together.STRIPS.map { it.id }
        assertEquals(togetherIds, content.strips.map { it.id })
        content.strips.forEach { s ->
            assertEquals(4, s.panels.size, "${s.id} should have 4 panels")
            assertTrue(s.spoken.size >= 2, "${s.id} should have somebody speaking in two pictures or more")
            assertEquals((1..4).map { "strips/${s.id}-0$it.jpg" }, s.panels.map { it.image })
            val order = s.shuffledOrder(Random(42))
            assertEquals(listOf(0, 1, 2, 3), order.sorted())
            assertNotEquals(listOf(0, 1, 2, 3), order)
        }

        assertTrue(content.strips.size >= 57)
        val guest = content.strips.first()
        assertEquals(listOf(0, 1, 1, 1), guest.panels.map { it.says.size }, "a line belongs to the picture it is said in")
        val s = Store(null, { 100L }) {}
        guest.keep(s, content.common, 1000, guest.panels.take(2).map { it.cue }, guest.panels.drop(2).map { it.cue })
        assertEquals(100L, s.finished["strip:guest"])
        assertTrue(s.words.isNotEmpty())

        // Phase 1 Day 1 stays visual CI only (no Act.STRIP).
        val p1 = Store(null, { 100L }) {}.apply { update { it.withPhase(1).copy(welcomed = true) } }
        assertTrue(Guide.today(content, emptyList(), p1).items.none { it.kind == Act.STRIP })

        // Phase 2 offers Act.STRIP even when listenOnly is true.
        var day = 200L
        val p2 = Store(null, { day }) {}.apply { update { it.withPhase(2).copy(listenOnly = true, welcomed = true) } }
        val seen = mutableSetOf<Act>()
        repeat(10) {
            val a = Guide.today(content, emptyList(), p2)
            p2.offer(a)
            seen += a.items.map { it.kind }
            a.items.forEach { p2.finish(it.key) }
            p2.addTime(600)
            day++
        }
        assertTrue(Act.STRIP in seen, "expected Act.STRIP in Phase 2 agendas, saw $seen")
    }

    @Test fun watchListBalancesHindiAndUrduRegisters() {
        assertEquals(367, content.watch.size)
        val hiVideos = content.watch.filter { it.register == "hi" }
        val urVideos = content.watch.filter { it.register == "ur" }
        assertEquals(255, hiVideos.size)
        assertEquals(112, urVideos.size)
        assertEquals(0..2, Curriculum.watchRegister(hiVideos.first()))
        assertEquals(2..4, Curriculum.watchRegister(urVideos.first()))

        assertEquals("BookBox Urdu", Watch.next(content.watch, emptyMap(), level = 1, phase = 1, spectrum = 4).by)
        assertEquals("ur", Watch.next(content.watch, emptyMap(), level = 2, phase = 2, spectrum = 4).register)
        assertEquals("hi", Watch.next(content.watch, emptyMap(), level = 1, phase = 1, spectrum = 0).register)
        for (ph in 1..3) {
            val hiNext = Watch.next(content.watch, emptyMap(), level = ph, phase = ph, spectrum = 0)
            val urNext = Watch.next(content.watch, emptyMap(), level = ph, phase = ph, spectrum = 4)
            assertEquals(ph, Curriculum.watchPhase(hiNext), "hi phase $ph")
            assertEquals(ph, Curriculum.watchPhase(urNext), "ur phase $ph")
            assertEquals("hi", hiNext.register, "hi reg $ph")
            assertEquals("ur", urNext.register, "ur reg $ph")
        }

        val p1Urdu = Store(null, { 100L }) {}.apply { update { it.withSpectrum(4).withPhase(1).copy(welcomed = true) } }
        val watchItem = Guide.today(content, emptyList(), p1Urdu).items.find { it.kind == Act.WATCH }
        assertNotNull(watchItem, "spectrum 4 Phase 1 should now receive a BookBox Urdu video")
        val video = content.watch.first { "watch:${it.video}" == watchItem.key }
        assertEquals("ur", video.register)
    }
}
