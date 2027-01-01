package app.guftagu

import kotlin.test.*

class LifeListsTest {
    private var day = 100L
    private fun store(saved: String? = null) = Store(saved, { day }) {}
    private fun new(about: String = "After supper", tie: String = "kind") = LifeLists.begin(about, tie, 5L, emptyList())!!
    private val LifeList.texts get() = items.map { it.text }

    @Test fun begunFromSomethingHeard() {
        val s = store(); assertEquals(ListSource("private_1_a", 12.3f, ""), LifeLists.source(LifeLists.heard("private_1_a", 12.34f), s.lives))
        s.askMore("private_1_a", 40f); val t = s.lives.values.single(); s.live(t.changeMore(t.more[0].copy(note = " what he does at night "))); val line = LifeLists.source(LifeLists.line("${t.id}:1"), s.lives)
        assertEquals(ListSource("private_1_a", 40f, "what he does at night"), line)
        val l = LifeLists.begin(line!!.about, "kind", 5, emptyList(), line)!!; assertEquals("private_1_a" to 40f, l.story to l.at); assertEquals(34f to 42f, LifeLists.span(l, 42f)); assertEquals(0f, LifeLists.span(l.copy(at = 2f), 42f).first)
        s.live(s.lives.getValue(t.id).markMore(note = "a river")); assertEquals(ListSource("", 0f, "a river"), LifeLists.source(LifeLists.line("${t.id}:2"), s.lives), "noted in words only, so there is nothing to play")
        for (bad in listOf("", "x", "x@", "x@-4", "x@y", "line:", "line:9:9")) assertNull(LifeLists.source(bad, s.lives), bad)
        assertNull(LifeLists.begin("  ", "kind", 5, emptyList())); assertEquals(6, LifeLists.begin("x", "kind", 5, listOf(l))!!.id, "two in one moment don't share an id")
    }

    @Test fun severalPeopleAddToItAndThenNameIt() {
        var l = new(); assertEquals(ListStep.MORE, l.next); l = l.add(" reading ", 0).add("Radio", 0).add("radio", 0).add("", 0); assertEquals(listOf("reading", "Radio"), l.texts)
        l = l.ask("a neighbour").ask(" ").add("cards", 1).add("a walk", 1); assertEquals(2, l.people); assertEquals(ListStep.OTHERS, l.next); assertEquals(1, l.items.last().by)
        l = l.ask("a neighbour"); assertEquals(3, l.people, "two neighbours are two people"); assertEquals(ListStep.NAME, l.next)
        assertNull(l.copy(nameless = true).next, "having no word for it is an answer too"); l = l.copy(nameless = true).name("timepass").name("Timepass").name("fursat"); assertFalse(l.nameless); assertNull(l.next)
        assertEquals("timepass", l.title); l = l.choose("fursat"); assertEquals("fursat", l.title); assertEquals(l, l.choose("x")); assertEquals("After supper", l.unname("fursat").unname("timepass").title)
    }

    @Test fun somebodyWhoWasntAsked() {
        val l = new().add("a", 0).ask("one").add("b", 1).ask("two").add("c", 2); assertEquals(listOf(0, 1, 2), l.items.map { it.by }); val m = l.unask(1); assertEquals(listOf("two"), m.asked); assertEquals(listOf(0, 0, 1), m.items.map { it.by }); assertEquals(l, l.unask(0)); assertEquals(l, l.unask(3))
    }

    @Test fun stepsGoInOrder() {
        val l = new(tie = "step").add("b", 0).add("c", 0).add("a", 0); assertTrue(LifeLists.ordered(l)); assertEquals(listOf("a", "b", "c"), l.earlier(2).earlier(1).texts); assertEquals(l, l.earlier(0)); assertEquals(l, l.earlier(3)); assertEquals(listOf("b", "a"), l.drop(1).texts); assertFalse(LifeLists.ordered(new()))
    }

    @Test fun everyWayOfBelongingHasItsWordsAndItsQuestions() {
        val words = Words(testFiles.getValue("urdu.txt")); assertEquals(listOf("kind", "part", "step", "reason", "use", "cause", "place"), LifeLists.ties.map { it.id })
        LifeLists.ties.flatMap { listOf(it.label, it.example) }.plus(ListStep.entries.map { it.title }).forEach { assertNotNull(words.find(it, devanagari = true), it); assertNotNull(words.find(it, devanagari = false), it) }
        val asked = LifeLists.ties.map { t -> LifeLists.more(new(tie = t.id), 0) }; assertEquals(asked.size, asked.distinct().size)
        for (l in asked.flatten() + LifeLists.more(new(), 1) + LifeLists.name + LifeLists.differ) { assertTrue(listOf(l.ur, l.hi, l.ro, l.en).none { it.isBlank() }); assertTrue(l.ur.last() in "؟۔" && l.hi.last() in "?।", l.en) }
        assertNotEquals(LifeLists.more(new(), 0)[0], LifeLists.more(new(), 1)[0], "someone new hasn't heard the list"); assertEquals("kind", LifeLists.tie("gone").id)
    }

    @Test fun keptInTheBackupAndMerged() {
        val s = store(); val l = new().add("a", 0).ask("one").add("b|\"", 1).name("n").copy(story = "private_1", at = 3.5f); s.lifeList(l); assertEquals(mapOf(5L to l), store(s.export()).lifeLists.toMap()); assertTrue(s.asked(100), "it counts as having asked somebody")
        day++; s.lifeList(l.drop(0)); assertFalse(s.asked(101), "taking something off doesn't")
        val o = store(); o.lifeList(l); val other = new("x").copy(id = 9); o.lifeList(other); s.merge(o.export()); assertEquals(setOf(l, other), s.lifeLists.values.toSet(), "the copy that got further"); s.unlistLife(5); assertEquals(setOf(9L), store(s.export()).lifeLists.keys.toSet())
        assertEquals(listOf(9L, 5L), LifeLists.order(listOf(l, other)).map { it.id }); assertEquals(listOf(5L, 9L), LifeLists.order(listOf(l, other.copy(asked = listOf("a", "b"), nameless = true, items = List(4) { LifeItem("$it") }))).map { it.id }, "what is done comes last")
    }
}
