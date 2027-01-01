package app.guftagu

import kotlin.test.*

class PassOnTest {
    private var day = 100L
    private var saved = ""
    private val store = Store(null, { day }) {}.apply { update { it.copy(welcomed = true, level = 4) } }
    private val passed = PassedOn { saved = it }
    private val stories = mutableListOf<PrivateStory>()
    private fun story(id: String, who: String = "Amina Khan") = PrivateStory(id, "$who's wedding", who, StorySource.IMPORT, "/tmp/a.m4a", seconds = 30f, segments = emptyList()).also { stories += it }
    private fun tale(text: String, kind: TaleKind = TaleKind.LIFE, told: Long? = null) = Tales.new(kind, text, "", 1L, store.tales.values)!!.copy(parts = listOf(TalePart(told != null, day = told ?: 0))).also(store::tale)
    private val all get() = PassOn.all(store, stories, passed)
    private val due get() = PassOn.due(all, day).map { it.key }
    private fun of(key: String) = all.single { it.key == key }

    @Test fun whoHeardItAndWhenAndThenAgain() {
        val key = PassOn.key(tale("The bus", told = 100)); assertEquals(1, of(key).people, "the guide"); assertTrue(due.isEmpty(), "it rests first")
        day = 103; assertEquals(listOf(key), due); assertFalse(PassOn.told(key, "  ", day, passed, store)); assertTrue(PassOn.told(key, " Salim ", day, passed, store))
        assertEquals(listOf(HeardIt(103, "Salim")), of(key).going.told); assertTrue(due.isEmpty())
        for (who in listOf("salim", "Nida", "the tailor")) { day += 3; assertEquals(listOf(key), due, who); PassOn.told(key, who, day, passed, store) }
        assertEquals(4, of(key).people, "the same person counts once"); day += 3; PassOn.told(key, "Ravi", day, passed, store); day += 30; assertEquals(PassOn.PEOPLE, of(key).people); assertTrue(due.isEmpty(), "five have heard it")
        passed.untold(key, 4); assertEquals(listOf(key), due); assertEquals(passed.all, PassedOn(saved).all)
        assertFalse("Salim" in store.export() || "tailor" in store.export(), "in no backup"); passed.forget(key); assertEquals(Going(), PassedOn(saved).of(key))
    }

    @Test fun whatWasToldLongestAgoComesFirst() {
        val a = tale("a", told = 90); val b = tale("b", told = 80); tale("never told"); assertEquals(listOf(PassOn.key(b), PassOn.key(a)), due)
    }

    @Test fun neverWithoutLeave() {
        val key = PassOn.key(story("private_1").id); day = 500; assertTrue(of(key).undecided); assertTrue(due.isEmpty())
        for (bad in listOf("", " ", "Amina's wedding", "the KHAN wedding", "amina")) assertFalse(passed.allow(key, bad, "Amina Khan"), bad)
        assertTrue(due.isEmpty()); assertFalse(of(key).open)
        assertTrue(passed.allow(key, "A wedding in the rain", "Amina Khan")); assertEquals(listOf(key), due); assertEquals("A wedding in the rain", of(key).going.name)
        PassOn.told(key, "Nida", day, passed, store); passed.close(key); day += 50; assertTrue(due.isEmpty()); assertFalse("rain" in saved, "what it was called goes"); assertTrue(of(key).private)
        passed.reopen(key); assertTrue(due.isEmpty(), "it is asked about afresh"); assertTrue(of(key).undecided)
        assertEquals(MayTell.PRIVATE, PassedOn("""{"k":{"may":"someday","name":"x","told":[]}}""").of("k").may)
    }

    @Test fun aStoryBothHaveHeardMayBeSomebodyElses() {
        val t = tale("What Amina went through", TaleKind.BACK, told = 1); assertTrue(of(PassOn.key(t)).undecided); assertTrue(due.isEmpty())
        val own = tale("Mine", told = 1); assertEquals(listOf(PassOn.key(own)), due); passed.close(PassOn.key(own)); assertTrue(due.isEmpty(), "one's own can be private too")
        val app = Tales.new(TaleKind.BACK, "", "story:x", 1L, store.tales.values)!!; assertFalse(Tellable("x", app, null, Going()).theirs)
    }

    @Test fun namesAreFoundInEitherScript() {
        assertTrue(PassOn.names("अमीना की शादी", "अमीना जी")); assertTrue(PassOn.names("امینہ کی شادی", "امینہ")); assertFalse(PassOn.names("एक शादी की बात", "अमीना की माँ")); assertFalse(PassOn.names("My guide's story", "Guide")); assertFalse(PassOn.names("A wedding", ""))
    }

    @Test fun recordingsMadeForSomethingElseAreNoStoriesToTell() {
        story("private_1"); story("private_2"); stories += story("private_3").copy(id = "private_4", discussion = Discussion("private_3"))
        store.tale(tale("x").let { it.copy(parts = listOf(TalePart(true, story = "private_2"))) }); assertEquals(listOf("private_1", "private_3"), all.mapNotNull { it.story?.id }.sorted())
    }

    @Test fun peopleWhoHaventHeardItAndNotWhoeverToldIt() {
        val people = People(); listOf("Amina", "Nida", "Ravi").forEach { people.keep(Met(0, 1, it)) }; val key = PassOn.key(story("private_1").id); val own = PassOn.key(tale("mine"))
        passed.told(own, "The tailor", 5); passed.told(key, "nida", 6); assertEquals(setOf("Ravi", "The tailor"), PassOn.others(of(key), people, passed).toSet())
    }

    @Test fun todaySuggestsOneAndThenIsQuiet() {
        val key = PassOn.key(tale("a", told = 1)); val b = PassOn.key(tale("b", told = 2)); assertEquals(key, PassOn.today(all, store)!!.key)
        store.pass(PassOn.PAGE); assertNull(PassOn.today(all, store)); day += PassOn.QUIET; PassOn.told(key, "Nida", day, passed, store); assertNull(PassOn.today(all, store)); day += PassOn.QUIET; assertEquals(b, PassOn.today(all, store)!!.key)
        store.update { it.copy(listenOnly = true) }; assertNull(PassOn.today(all, store)); store.update { it.copy(listenOnly = false, level = 1) }; assertNull(PassOn.today(all, store))
    }
}
