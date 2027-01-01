package app.guftagu

import kotlin.test.*

class ActingTest {
    private val content = Content { testFiles[it].orEmpty() }
    private fun card(picture: String) = Acting.cards.first { it.picture == picture }

    @Test fun theCardsHoldFeelingsTastesAndSmallActions() {
        val all = Acting.cards; assertEquals(all.size, all.map { it.picture }.toSet().size)
        assertTrue(all.count { it.kind == ActKind.FEELING } >= 12); assertTrue(all.count { it.kind == ActKind.TASTE } >= 6); assertTrue(all.count { it.kind == ActKind.SMALL } >= 12); assertTrue(all.map { it.picture }.containsAll(listOf("cough", "hug")))
        // Every card's words can be learned by ear first, in a pack that the game names.
        val taught = Acting.PACKS.map { id -> content.pointing.first { it.id == id } }.flatMap { p -> p.items.map { it.picture } } + content.pointing.first { it.id == "eating" }.items.map { it.picture }
        assertEquals(emptySet(), all.map { it.picture }.toSet() - taught.toSet())
        all.forEach { c -> for (f in listOf(false, true)) for (l in listOf(c.you(f), c.me(f))) for (t in listOf(l.ur, l.hi, l.ro, l.en)) assertTrue(t.isNotBlank() && t.none { it in "@{}/" } && "  " !in t, t) }
    }

    @Test fun whatIsSaidFitsWhoActs() {
        assertEquals("aap khaans rahe hain.", card("cough").you(false).ro); assertEquals("aap khaans rahi hain.", card("cough").you(true).ro)
        assertEquals("main khaans raha hoon.", card("cough").me(false).ro); assertEquals("main khaans rahi hoon.", card("cough").me(true).ro)
        assertEquals("aapko bhook lagi hai.", card("feel_hungry").you(false).ro); assertEquals("mujhe bhook lagi hai.", card("feel_hungry").me(true).ro)
        assertEquals("aap thak gayi hain.", card("feel_tired").you(true).ro); assertEquals("main khush hoon.", card("feel_happy").me(false).ro)
        assertEquals("You're brushing your teeth.", card("brush").you(false).en); assertEquals("I'm brushing my teeth.", card("brush").me(false).en)
    }

    @Test fun bothGetAFeelingATasteAndASmallAction() {
        for (seed in 0..60) { val g = ActGame(seed, emptySet()); assertEquals(2 * ActGame.EACH, g.cards.toSet().size)
            for (side in 0..1) assertTrue(g.cards.filterIndexed { n, _ -> n % 2 == side }.map { it.kind }.containsAll(listOf(ActKind.FEELING, ActKind.TASTE, ActKind.SMALL))) }
    }

    @Test fun theLearnerSaysWhatTheyKnowAndActsWhatIsNew() {
        val met = content.pointing.filter { it.id in listOf("moving", "doing") }.flatMap { p -> p.items.map { it.picture } } + listOf("feel_sad", "taste_sour", "cough")
        for (seed in 0..40) { val g = ActGame(seed, met.toSet())
            g.cards.forEachIndexed { n, c -> assertEquals(n % 2 == 0, c.picture in met, "${c.picture} at $n") } }
    }

    @Test fun aCardGoesFromOneToTheOther() {
        val g = ActGame(3, emptySet()); assertFalse(g.learnerActs); g.settle(Guess.PLAIN); assertEquals(0, g.guesses.size, "nobody has acted yet")
        g.goOn(); assertEquals(ActStep.CARD, g.step); g.goOn(); g.goOn(); assertEquals(ActStep.ACT, g.step, "it waits for the answer"); g.again(); assertEquals(ActStep.CARD, g.step); g.goOn()
        val first = g.card; g.settle(Guess.PROP); assertEquals(ActStep.AFTER, g.step); assertEquals(first, g.card); assertEquals(1, g.points); assertFalse(g.learnerActs)
        g.goOn(); assertTrue(g.learnerActs); assertNotEquals(first, g.card)
        val end = ActGame.replay(3, emptySet(), "++c+1+" + "++0+" + "++2+".repeat(8)); assertTrue(end.over); assertNull(end.card); assertEquals(17, end.points); assertEquals(20, end.most); assertEquals(listOf(end.cards[1] to true), end.missed); assertEquals(1f, end.progress)
    }

    @Test fun aGameCountsOnceItIsOver() {
        val store = Store(null, { 100L }) {}; ActGame.replay(3, emptySet(), "++2+".repeat(10)).keep(store, content.common, 0, false); assertEquals(100L, store.finished[Acting.KEY])
    }
}
