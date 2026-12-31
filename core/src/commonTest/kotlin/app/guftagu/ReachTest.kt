package app.guftagu

import kotlin.test.*

/** The forms offered are the ones this learner tries for and misses. */
class ReachTest {
    private val content = Content { testFiles.getValue(it) }
    private val forms = content.real.forms.map { it.id }
    private var day = 100L
    private fun learner() = Store(null, { day }) {}.also { s -> s.update { it.withPhase(4, pinned = true).copy(welcomed = true) } }
    private fun Store.miss(id: Int, vararg fixes: String, round: String = "") = tell(Telling(id, day, 60f, fixes = fixes.toList(), round = round))
    private fun Store.reached() = Reaches.of(this, forms).map { it.form }

    /** Every real line is found by its form's pattern in each script, so that the learner's own lines will be. */
    @Test fun findsEveryRealLineInEachScript() {
        assertEquals(setOf("hum"), forms.toSet() - Reaches.found, "every form but this one can be found"); assertEquals(emptySet(), Reaches.found - forms.toSet())
        val lost = content.real.forms.filter { it.id in Reaches.found }.flatMap { f -> f.lines.filter { !(f.id == "mereko" && "(the standard" in it.said.line.en) }.flatMap { l ->
            listOf(l.said.line.ur, l.said.line.hi, l.said.line.ro).filter { f.id !in Reaches.uses(it) }.map { "${f.id}: $it" } } }
        assertEquals("", lost.joinToString("\n"))
    }

    @Test fun findsNothingThatIsNotThere() {
        for (t in listOf("", "?", "mera ghar yahaan hai", "मेरा घर यहाँ है।", "میرا گھر یہاں ہے۔", "उनके घर के पास दुकान है", "ان کے گھر کے پاس دکان ہے", "unke ghar ke paas dukaan hai", "मुझे दवा और हवा याद है", "main kal bazaar gaya", "मैं बीमार हूँ")) assertEquals(emptySet(), Reaches.uses(t), t)
        assertEquals(setOf("ne"), Reaches.uses("Maine kitaab padhi")); assertEquals(setOf("ne"), Reaches.uses("मैंने किताब पढ़ी")); assertEquals(setOf("need"), Reaches.uses("mujhe jaana padega"))
        assertEquals(setOf("need"), Reaches.uses("मुझे जाना पड़ेगा")); assertEquals(setOf("karke"), Reaches.uses("ghar jaakar soya")); assertEquals(setOf("karke"), Reaches.uses("घर जाकर सोया"))
    }

    @Test fun offersWhatWasTriedAndMissed() {
        val s = learner(); assertEquals(emptyList(), s.reached())
        s.miss(1); assertEquals(emptyList(), s.reached(), "a telling alone misses nothing")
        s.miss(2, "maine khaana khaaya"); day++; s.miss(3, "घर जाकर सोया", "mujhe jaana padega"); day++; s.miss(4, "agar baarish hogi, mujhe rukna padega")
        assertEquals("need", s.reached().first(), "missed twice"); assertEquals(setOf("need", "ne", "karke", "if"), s.reached().toSet())
        assertEquals(Reach("need", "agar baarish hogi, mujhe rukna padega", 2, 102), Reaches.of(s, forms).first())
        assertEquals(listOf("ne"), Reaches.of(s, listOf("ne")).map { it.form })
        // The real lines settle it, until it's missed again.
        s.finish("form:need"); assertFalse("need" in s.reached()); s.miss(5, "mujhe padhna padega", round = "form-need"); assertTrue("need" in s.reached(), "still missed in the telling that needs it")
        day++; s.finish("form:need"); assertFalse("need" in s.reached()); day++; s.miss(6, "ab sona chaahiye"); assertTrue("need" in s.reached())
    }

    @Test fun whatStoppedThemListeningComesAfter() {
        val s = learner(); s.finish("need-frame:hum"); s.finish("need-frame:ne"); day++; s.miss(1, "agar time ho")
        assertEquals(listOf("if", "hum", "ne"), s.reached()); assertEquals("", Reaches.of(s, forms)[1].said)
        s.finish("form:hum"); assertEquals(listOf("if", "ne"), s.reached())
    }

    /** Today never hands out a form the learner hasn't reached for, and does hand out one they have. */
    @Test fun todayOffersOnlyThose() {
        val clips = content.real.forms.flatMap { it.lines }.map { it.clip }.distinct().map { Clip(it, 1, "", "", "", 300f, emptyList(), emptyList(), emptyList(), emptyList()) }
        fun offered(s: Store) = buildSet { repeat(40) { day++; s.finish("day"); addAll(Guide.today(content, clips, s).items.map { it.key }.filter { k -> k.startsWith("form:") }) } }
        assertEquals(emptySet(), offered(learner()))
        val s = learner(); s.miss(1, "घर जाकर सोया"); assertEquals(setOf("form:karke"), offered(s))
    }
}
