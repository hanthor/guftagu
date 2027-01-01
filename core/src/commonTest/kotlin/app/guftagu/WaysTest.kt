package app.guftagu

import kotlin.test.*

class WaysTest {
    private fun clip(id: String, roles: List<String> = listOf("A", "B"), ask: Line? = null, seconds: Float = 30f, private: Boolean = false) =
        Clip(id, 5, "Shopping", "Delhi", "Two people", seconds, roles, emptyList(), emptyList(), emptyList(), ask = ask, private = private)
    private val asked = Line("سوال؟", "सवाल?", "sawaal?", "A question?")
    /** One id of a setting, out of the texts. */
    private fun some(w: TalkSetting) = Ways.marked.first { Ways.of(clip(it)) == w }

    @Test fun everyThingIsSaidToFourPeopleInEachScript() {
        assertTrue(Ways.all.size >= 12); assertEquals(Ways.all.size, Ways.all.map { it.id }.toSet().size)
        for (m in Ways.all) {
            assertEquals(4, Hearer.entries.map { m.to(it).ur }.toSet().size, m.id)
            for (l in Hearer.entries.map { m.to(it) } + m.title + m.notice) {
                listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), m.id) }
                assertFalse(Regex("[A-Za-z\\u0900-\\u097F]").containsMatchIn(l.ur), l.en); assertFalse(Regex("[A-Za-z\\u0600-\\u06FF]").containsMatchIn(l.hi), l.en); assertTrue(l.ro.all { it.code < 128 }, l.en)
                assertTrue(l.ur.last() in "۔؟!" && l.hi.last() in "।?!" && l.ro.last() in ".?!" && l.en.last() in ".?!", l.en)
            }
        }
    }

    @Test fun eachLineShowsWhoIsListening() {
        for (m in Ways.all) {
            fun words(h: Hearer) = Regex("[a-z']+").findAll(m.to(h).ro.lowercase()).map { it.value }.toSet()
            assertTrue("beta" in words(Hearer.CHILD), m.id); assertTrue("yaar" in words(Hearer.FRIEND), m.id)
            assertTrue(words(Hearer.ELDER).any { it == "uncle" || it == "aunty" }, m.id); assertTrue("sir" in words(Hearer.OFFICIAL), m.id)
            for (h in listOf(Hearer.CHILD, Hearer.FRIEND)) assertTrue(words(h).none { it.startsWith("aap") || it == "sir" }, m.id)
            for (h in listOf(Hearer.ELDER, Hearer.OFFICIAL)) assertTrue(words(h).none { it.startsWith("tum") || it == "tu" || it == "yaar" }, m.id)
        }
        assertTrue(Ways.all.map { it.to(Hearer.ELDER) }.map { Hearer.ELDER.picture(it) }.toSet() == setOf("old_man", "old_woman"))
    }

    @Test fun noLineDependsOnWhoSpeaks() = Ways.all.flatMap { m -> Hearer.entries.map { m.to(it) } }.forEach { l -> assertEquals(l, l.forSpeaker(true), l.en); assertFalse(Regex("[{}]").containsMatchIn(l.ur + l.hi + l.ro), l.en) }

    @Test fun theOrderIsShuffledAndKept() {
        val m = Ways.all.first(); assertEquals(m.order(7), m.order(7)); assertEquals(Hearer.entries.toSet(), m.order(7).toSet()); assertTrue((1..20).map { m.order(it) }.toSet().size > 5)
    }

    @Test fun theNextOneGoesRound() {
        val all = Ways.all; assertEquals(all[0], Ways.next(emptySet())); assertEquals(all[1], Ways.next(setOf(all[0].key))); assertEquals(all[0], Ways.next(emptySet(), all.last().id)); assertNull(Ways.next(all.map { it.key }.toSet()))
    }

    @Test fun everySettingHasSomethingToListenFor() {
        for (w in TalkSetting.entries) { val n = Ways.notice(w); listOf(n.ur, n.hi, n.ro, n.en).forEach { assertTrue(it.length > 40, w.name) }; assertEquals(w, Ways.setting(w.id)); if (w != TalkSetting.ASKED) some(w) }
        assertTrue(Ways.marked.all { Regex("x[0-9a-f]{10}|[a-z]+").matches(it) }); assertTrue(Ways.marked.size > 400); assertNull(Ways.setting("moon"))
    }

    @Test fun whatDoesNotShowItsSettingStaysUnmarked() {
        assertNull(Ways.of(clip("nobody knows")))
        assertEquals(TalkSetting.ASKED, Ways.of(clip("one", emptyList(), asked))); assertNull(Ways.of(clip("one", emptyList())))
        assertEquals(TalkSetting.OFFICE, Ways.of(clip(some(TalkSetting.OFFICE))))
        assertNull(Ways.of(clip(some(TalkSetting.OFFICE), private = true)), "what a learner brought in")
    }

    @Test fun whatIsNewAndShortComesFirst() {
        val shop = Ways.marked.filter { Ways.of(clip(it)) == TalkSetting.SHOP }.take(3)
        val by = Ways.sorted(listOf(clip(shop[0], seconds = 50f), clip(shop[1], seconds = 20f), clip(shop[2], seconds = 10f), clip("unclear"), clip("one", emptyList(), asked)), setOf("clip:${shop[2]}"))
        assertEquals(listOf(TalkSetting.SHOP, TalkSetting.ASKED), by.keys.toList()); assertEquals(listOf(shop[1], shop[0], shop[2]), by.getValue(TalkSetting.SHOP).map { it.id })
    }
}
