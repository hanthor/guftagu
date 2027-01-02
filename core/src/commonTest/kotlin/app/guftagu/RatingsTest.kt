package app.guftagu

import kotlinx.serialization.json.*
import kotlin.test.*

class RatingsTest {
    private val content = testContent
    private var day = 200L
    private val store = Store(null, { day }) {}
    private val tally get() = Tally(content, emptyList(), store)
    private val a = "P1-10:yesno"; private val b = "P1-24:market"

    @Test fun everyActivityHasANameTheServiceTakes() {
        val takes = Regex("P[1-6]-\\d{2}:[A-Za-z0-9_-]{1,40}(:[A-Za-z0-9_-]{1,40})?")
        Road.ALL.forEach { assertTrue(takes.matches(it.id), it.id) }
        // Two steps with one name are one page and would be asked about twice.
        assertEquals(listOf(b), Road.ALL.groupBy { it.id }.filter { it.value.size > 1 }.keys.toList())
    }

    @Test fun theButtonsHaveTheirWords() {
        val words = Words(testFiles.getValue("urdu.txt"))
        (Verdict.entries.map { it.label } + Flaw.entries.map { it.label }).forEach { assertNotNull(words.find(it, devanagari = true), it) }
    }

    @Test fun aPageKnowsItsActivity() {
        assertEquals(a, Road.at("yesno")?.id); assertEquals("P1-06:do", Road.at("do:kitchen")?.id); assertEquals("P1-06:do", Road.at("/do/kitchen", web = true)?.id)
        assertEquals("P1-25:si", Road.at("si:can_cannot")?.id); assertEquals("P1-11:si", Road.at("/si/hello_namaste", web = true)?.id); assertNull(Road.at("si:"))
        assertEquals("P3-07:forms", Road.at("form:3")?.id); assertEquals("P1-19:strips", Road.at("strip:chai")?.id)
        assertEquals("P3-15:${ToFriend.PAGE}", Road.at(ToFriend.PAGE)?.id); assertEquals("P4-05:${LifeLists.PAGE}", Road.at("/lifelists", web = true)?.id)
        assertEquals("P4-06:${Noticing.PAGE}", Road.at("${Noticing.PAGE}:1")?.id); assertEquals("P4-10:${Writing.PAGE}", Road.at("/writing", web = true)?.id)
        assertEquals("P3-13:things", Road.at("topic:2")?.id); assertEquals("P3-13:things", Road.at("subject:cooking")?.id)
        assertNull(Road.at("together"), "it serves several"); assertNull(Road.at("clip:dar")); assertNull(Road.at(""))
    }

    @Test fun oneVoteForEachWhichCanChangeOrBeTakenBack() {
        var saves = 0; val r = Ratings { saves++ }
        r.vote(a, Verdict.DROP, 12, day); r.why(a, Flaw.DULL, 12); r.why(a, Flaw.LONG, 12); r.why(a, Flaw.DULL, 12)
        assertEquals(Rating(Verdict.DROP, setOf(Flaw.LONG)), r.given[a]); assertEquals("""[{"id":"$a","vote":"drop","why":["too_long"],"done":9}]""", r.batch().toString())
        r.vote(a, Verdict.IMPROVE, 1, day); assertEquals(setOf(Flaw.LONG), r.given[a]!!.why, "the reasons go along")
        r.vote(a, Verdict.KEEP, 1, day); r.why(a, Flaw.DULL, 1); assertEquals(Rating(Verdict.KEEP), r.given[a])
        r.vote(a, Verdict.KEEP, 1, day); assertTrue(r.given.isEmpty()); assertEquals("""[{"id":"$a"}]""", r.batch().toString()); assertEquals(7, saves)
    }

    @Test fun whatChangesOnTheWayIsSentAgain() {
        val r = Ratings {}; r.vote(a, Verdict.KEEP, 2, day); r.vote(b, Verdict.KEEP, 2, day); val first = r.batch()!!
        r.vote(a, Verdict.DROP, 2, day); r.sent(first); assertEquals(1, r.left); assertEquals("""[{"id":"$a","vote":"drop","done":2}]""", r.batch().toString())
        val again = Ratings(r.save().toString()) {}; assertEquals(r.given, again.given); assertEquals(r.batch(), again.batch())
        again.sent(again.batch()!!); assertNull(again.batch()); assertEquals(2, again.given.size)
    }

    @Test fun itAsksAboutWhatWasDoneAndNotTooOften() {
        val r = Ratings {}; assertNull(r.ask(tally, day)); store.finish(YesNo.KEY); assertNull(r.ask(tally, day), "once is too little to say")
        day++; store.finish(YesNo.KEY); content.pointing.take(2).forEach { store.finish(it.key) }
        val first = r.ask(tally, day)!!; assertEquals("P1-02:point", first.id); r.pass(first.id, day); assertNull(r.ask(tally, day)); assertNull(r.ask(tally, day + Ratings.REST - 1))
        day += Ratings.REST; assertEquals(a, r.ask(tally, day)?.id); r.vote(a, Verdict.KEEP, 2, day); day += Ratings.REST; assertNull(r.ask(tally, day))
        assertNull(Ratings(r.save().toString()) {}.ask(tally, day), "kept from one day to the next")
    }

    @Test fun votesOnActivitiesGoWithoutTurningTheOthersOn() {
        var saved: String? = null; val v = Votes(null) { saved = it }; assertNull(v.next(0)); v.ratings.vote(a, Verdict.IMPROVE, 3, day)
        val w = Votes(saved) { saved = it }; assertFalse(w.on); val e = w.next(1000)!!; assertEquals("activities", e.path); assertTrue(w.sent)
        assertTrue(Regex("[0-9a-f]{32}").matches(Json.parseToJsonElement(e.body!!).jsonObject.getValue("phone").jsonPrimitive.content))
        w.answered(e, 0, "", 1000); assertNull(w.next(2000), "it rests after a failure"); val late = 1000 + 3_600_000L; w.answered(w.next(late)!!, 200, "{}", late); assertNull(w.next(late)); assertEquals(1, w.ratings.given.size)
        w.forget(); assertTrue(w.ratings.given.isEmpty()); assertEquals("delete", w.next(late)?.path)
    }
}
