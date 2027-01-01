package app.guftagu

import kotlin.test.*

/** Becoming someone's guide: lending a hand to a newer learner, and asking speakers to record. */
class NewerTest {
    private val content = Content { testFiles.getValue(it) }
    private val store = Store(null, { 50 }) {}
    private val words = Words(testFiles.getValue("urdu.txt"))

    @Test fun everyIdeaIsWholeAndUnlikeTheOthers() {
        val every = Newer.LEVELS.flatMap { Newer.ideas(it) }.distinct()
        assertEquals(every.size, every.map { it.id }.toSet().size, "one that was tried is known by its id alone")
        for (part in listOf<(NewerIdea) -> String>({ it.todo.en }, { it.todo.hi }, { it.todo.ur }, { it.say.en }, { it.say.hi }, { it.say.ur })) assertEquals(every.size, every.map(part).toSet().size)
        for (i in every) assertFalse('{' in i.todo.hi, "only what is said depends on who says it")
        for (l in every.flatMap { listOf(it.todo, it.say) } + NewerFor.entries.flatMap { w -> Newer.subjects(w).flatMap { Newer.message(w, it) } }) {
            assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi), l.en); assertTrue(l.ur.last() in "۔؟!" && l.hi.last() in "।?!" && l.ro.last() in ".?!" && l.en.last() in ".?!", l.en)
            for (woman in listOf(false, true)) l.forSpeaker(woman).let { assertFalse(Regex("[{}]").containsMatchIn(it.ur + it.hi + it.ro), l.en) }
            assertEquals('{' in l.hi, '{' in l.ur, l.en); assertEquals('{' in l.hi, '{' in l.ro, l.en)
        }
    }

    @Test fun everyLevelHasItsOwnHelpFirstAndWhatWasTriedLast() {
        for (n in Newer.LEVELS) { val all = Newer.ideas(n).map { it.id }; assertTrue(all.size >= 2 * Meeting.AT_ONCE); assertEquals(all.size, all.toSet().size); (Newer.LEVELS - n).forEach { assertNotEquals(all[0], Newer.ideas(it)[0].id) } }
        val all = Newer.ideas(1).map { it.id }; Newer.attempt(all[0], store); assertTrue(Newer.tried(all[0], store)); assertEquals(all.drop(1) + all[0], Newer.ideas(1, store).map { it.id })
        Newer.attempt(all[0], store); assertEquals(1, Newer.count(store)); val road = Road.of(6, Tally(content, emptyList(), store)).single { it.step.entry == "P6-07" }; assertEquals(1, road.n); assertFalse(road.step.needed, "nobody is held up by it")
    }

    @Test fun whatHelpedTheLearnerLeadsAndGoesOutAsLinks() {
        store.update { it.copy(listenOnly = true) }; content.boards.take(2).forEach { store.finish(it.key) }
        for (n in Newer.LEVELS) { val l = Newer.helped(n, Tally(content, emptyList(), store)).map { it.step }; assertTrue(l.size > Newer.MOST, "$n"); assertTrue(l.all { it.phase == n && it.link.startsWith("/") && !it.link.endsWith("/") }); assertEquals(l.size, l.map { it.link }.toSet().size) }
        val first = Newer.helped(1, Tally(content, emptyList(), store)); assertEquals("Put it there", first[0].step.title); assertTrue(first.any { it.step.speaks }, "the one it's for may speak")
        assertEquals("These helped me when I was where you are. Try one at a time, and keep the ones you like.\n\nHear it and do it\nhttps://guftagu.org/do\n\nPut it there\nhttps://guftagu.org/put", Newer.start(1, setOf("/put", "/do", "/room")) { it })
        assertEquals("/si/pronoun_actions", first.single { it.step.title == "Who is doing it?" }.step.link, "a set that is there for everyone")
    }

    @Test fun aSpeakerIsAskedForSomethingThatSuitsWhoItIsFor() {
        assertTrue(Newer.subjects(NewerFor.OTHER).first().easy); assertFalse(Newer.subjects(NewerFor.ME).first().easy); assertEquals(Newer.subjects(NewerFor.ME).toSet(), Newer.subjects(NewerFor.OTHER).toSet())
        for (s in Newer.subjects(NewerFor.ME)) { assertNotNull(words.find(s.label, devanagari = true), s.label); assertTrue(s.pic in content.art.pictures.keys, s.pic) }
        val s = Newer.subjects(NewerFor.ME).first { it.id == "childhood" }; val mine = Newer.message(NewerFor.ME, s)
        assertTrue("रही हूँ" in Newer.text(mine, "hi", true) && "रहा हूँ" in Newer.text(mine, "hi", false)); assertTrue("بچپن" in Newer.text(mine, "ur", true)); assertTrue("bachpan" in Newer.text(mine, "ro", false))
        for (w in NewerFor.entries) Newer.message(w, s).let { m -> assertEquals(3, m.size); assertTrue("delete it whenever you say" in m.last().en && "rather not" in m.last().en, "what becomes of it, and that they may say no") }
        assertTrue("Only I will hear it" in mine.last().en); assertTrue("Only the two of us" in Newer.message(NewerFor.OTHER, s).last().en)
    }
}
