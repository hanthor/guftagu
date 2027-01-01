package app.guftagu

import kotlin.test.*

/** The Musts of P6-03 in docs/spec/phase-6.md. */
class WeeksTest {
    private val content = Content { testFiles.getValue(it) }
    private val store = Store(null, { 5L }) {}
    private fun plan(id: String) = store.weeks.getValue(id)

    @Test fun everySituationHasAllItNeedsInTheApp() {
        assertEquals(Weeks.picks.size, Weeks.picks.map { it.id }.toSet().size); assertTrue(Weeks.picks.size >= 8)
        for (p in Weeks.picks) {
            assertTrue(Sprints.DOMAINS.any { it.id == p.domain }, p.id); assertTrue(content.rolePlays.any { it.id == p.play }, p.id)
            assertTrue(content.interviews.single { it.id == p.event }.stepped, "${p.id} has an everyday event that is told step by step"); assertTrue(p.picture in content.art.pictures, p.picture)
            assertFalse(p.id.first() == 'w' && p.id.drop(1).all(Char::isDigit), "kept apart from the learner's own")
        }
    }

    @Test fun eachStepOpensAnActivityFromAnEarlierLevelAndIsDoneThere() {
        val p = Weeks.begin(Weeks.picks.first { it.id == "mechanic" }, 7, "old gap"); store.weeks(p); assertEquals("old gap", plan(p.id).note)
        fun open(step: WeeksStep) = Weeks.open(plan(p.id), step, store, "The garage", 9)
        fun next() = Weeks.next(plan(p.id), store)
        assertEquals(WeeksStep.WORDS, next()); val list = open(WeeksStep.WORDS).removePrefix("${LifeLists.ONE}:").toLong(); assertEquals("The garage", store.lifeLists.getValue(list).about); assertEquals("${LifeLists.ONE}:$list", open(WeeksStep.WORDS)); assertEquals(1, store.lifeLists.size)
        store.lifeList(listOf("a", "b", "c", "d").fold(store.lifeLists.getValue(list)) { l, t -> l.add(t, 0) }); assertEquals(WeeksStep.SAY, next())
        assertEquals("${Weeks.TELL}:mechanic", open(WeeksStep.SAY)); val ask = Weeks.asked(Weeks.round(p.id), store, content)!!; assertTrue(ask.line.en.startsWith(content.interviews.first { it.id == "car_repair" }.line.en)); store.told[1] = Telling(1, 5, 30f, round = ask.id); assertEquals(1, Weeks.last(store, p.id)?.id); assertEquals(WeeksStep.STEPS, next())
        assertEquals("${Events.STEP}:car_repair", open(WeeksStep.STEPS)); store.finish(Events.key("car_repair")); assertEquals(WeeksStep.PLAY, next())
        assertEquals("${Swaps.ONE}:gaadi", open(WeeksStep.PLAY)); store.finish(Swaps.key(content.rolePlays.first { it.id == "gaadi" })); assertEquals(WeeksStep.GO, next())
        val day = open(WeeksStep.GO).removePrefix("${Events.STEP}:"); val guide = Lists.guide(day, store, content)!!; assertTrue(Shared.day(guide)); assertEquals(content.interviews.first { it.id == "car_repair" }.line.en, guide.line.en)
        store.event(day) { it.copy(lived = true) }; assertEquals(WeeksStep.TALK, next()); assertEquals("${Events.STEP}:$day", open(WeeksStep.TALK)); assertEquals(1, store.ideas.size); store.finish(Events.key(day)); assertNull(next())
        // What was taken away meanwhile is put there again when it's needed.
        store.unlistLife(list); assertEquals(WeeksStep.WORDS, next()); open(WeeksStep.WORDS); assertEquals(1, store.lifeLists.size)
    }

    @Test fun aSituationOfOnesOwnHasCardsThatSuitIt() {
        assertNull(Weeks.begin("  ", 7, emptyList())); val p = Weeks.begin(" Selling my bike ", 7, emptyList())!!; store.weeks(p); val other = Weeks.begin("Moving house", 7, store.weeks.values)!!; assertNotEquals(p.id, other.id)
        assertEquals("${Events.STEP}:${p.event}", Weeks.open(p, WeeksStep.STEPS, store, p.text, 9)); assertEquals("Selling my bike", Lists.guide(p.event, store, content)!!.line.hi); val day = Weeks.open(p, WeeksStep.GO, store, p.text, 9).substringAfter(':'); assertNotEquals(p.event, day); assertTrue(Shared.day(Lists.guide(day, store, content)!!))
        val play = Weeks.play(p.id, store, content)!!; assertEquals("Selling my bike", play.title.en); assertEquals(2, play.parts.size); assertEquals(RolePlay.TIMES, play.parts[0].news.size); assertEquals("${Swaps.ONE}:${p.play}", Swaps.key(play))
        store.finish(Swaps.key(play)); assertTrue(Weeks.did(p, WeeksStep.PLAY, store)); assertNull(Weeks.play("w99", store, content)); assertNull(Weeks.asked("weeks-w99", store, content)); assertNull(Weeks.asked("tell-day", store, content))
    }

    @Test fun whatMattersMostIsOfferedFirst() {
        store.saveSprint(SprintState(activeDomain = "health")); assertEquals("health", Weeks.offers(store).first().domain); store.saveSprint(SprintState(ratings = mapOf("work" to DomainRating(5, 5, 1)))); assertEquals("meeting", Weeks.offers(store).first().id)
        store.weeks(Weeks.begin(Weeks.offers(store).first(), 7)); assertTrue(Weeks.offers(store).none { it.id == "meeting" }); assertEquals(listOf("meeting"), Weeks.order(store).map { it.id })
    }

    @Test fun aPlanIsInTheBackupAndJoinsAnother() {
        var saved = ""; val s = Store(null, { 5L }) { saved = it }; s.finish("clip:x"); assertFalse("\"weeks\"" in saved); val p = Weeks.begin("Selling my bike", 7, emptyList())!!.copy(list = 3, note = "prices"); s.weeks(p)
        val back = Store(null, { 5L }) {}; back.restore(saved); assertEquals(mapOf(p.id to p), back.weeks.toMap()); val there = Store(null, { 5L }) {}; there.weeks(p.copy(list = 0, note = "mine")); there.merge(saved); assertEquals(p.copy(note = "mine"), there.weeks[p.id])
        back.unweek(p.id); assertTrue(back.weeks.isEmpty())
        // Older versions had two stages to tick off.
        back.restore(saved.replaceFirst("{", "{\"sprint\":{\"ratings\":{},\"active\":\"work\",\"stageA\":[0],\"stageB\":[],\"gap\":\"g\",\"habit\":\"\"},")); assertEquals("work", back.sprint.activeDomain); assertEquals("g", back.sprint.gapNote)
    }
}
