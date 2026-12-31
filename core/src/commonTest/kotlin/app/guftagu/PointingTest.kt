package app.guftagu

import kotlin.random.Random
import kotlin.test.*

class PointingTest {
    private val content = Content { testFiles.getValue(it) }
    private val packs = content.pointing
    private val table = packs.first { it.id == "table" }

    /** Goes through a session, answering as [answer] says, and hands each step to [see]. */
    private fun play(order: List<PointItem>, seed: Int, answer: (PointStep) -> String = { it.item.picture }, see: (PointRun, PointStep) -> Unit = { _, _ -> }): PointRun {
        val run = PointRun(order, seed); var n = 0
        while (true) { val s = run.step ?: break; see(run, s); run.tap(if (s.naming) s.item.picture else answer(s)); assertTrue(++n < 500, "never ends") }
        return run
    }
    private fun wrong(s: PointStep) = s.board.first { it != s.item }.picture

    @Test fun packsAreWholeAndEachPictureComesOnce() {
        val all = packs.flatMap { it.items }
        assertTrue(packs.size >= 12); assertTrue(all.size >= 360, "${all.size}")
        assertEquals(all.size, all.map { it.picture }.toSet().size)
        assertEquals(all.size, all.map { it.line.hi }.toSet().size, "two pictures with one name")
        packs.forEach { p -> assertTrue(p.items.size in 6..30, p.id) }
        all.forEach { i ->
            assertTrue(content.art.pictures.getValue(i.picture).shapes.isNotEmpty(), i.picture)
            listOf(i.line.ur, i.line.hi, i.line.ro, i.line.en).forEach { assertTrue(it.isNotBlank(), i.picture) }
        }
        // The same picture has the same name with a helper.
        val things = Together.THINGS.toMap()
        all.forEach { i -> things[i.picture]?.let { assertEquals(it, i.line, i.picture) } }
    }

    @Test fun itStartsWithTwoAndAddsOneAtATime() = repeat(40) { seed ->
        val order = table.items; var open = 0; var named = 0
        play(order, seed) { run, s ->
            assertTrue(run.open - open <= 1, "more than one joined at once")
            if (run.open > open) { assertTrue(s.naming && s.item == order[run.open - 1], "a new picture is named first"); named++ }
            open = run.open
            assertTrue(s.board.all { it in order.take(run.open) }); assertTrue(s.item in s.board)
            assertEquals(s.board.size, s.board.toSet().size); assertTrue(s.board.size <= PointRun.WIDEST)
            // Nothing is asked for before there is a choice.
            if (!s.naming) assertTrue(s.board.size >= 2)
        }
        assertEquals(order.size, open); assertEquals(order.size, named)
    }

    @Test fun anotherJoinsOnlyOnceTheNewestIsFound() = repeat(40) { seed ->
        val order = packs[0].items; var open = 2; var found = false
        play(order, seed) { run, s ->
            if (run.open > open) { if (open > 1) assertTrue(found, "the next joined before the newest was found"); open = run.open; found = false }
            if (!s.naming && s.item == order[run.open - 1]) found = true
        }
    }

    @Test fun someoneWhoKnowsThemAllIsSoonDone() = repeat(40) { seed ->
        var asked = 0
        val run = play(table.items, seed) { _, s -> if (!s.naming) asked++ }
        assertEquals(table.items, run.known); assertTrue(run.missed.isEmpty()); assertEquals(1f, run.progress)
        assertTrue(asked in 16..45, "$asked questions")
    }

    @Test fun theOrderCantBeGuessed() {
        val asked = (0 until 200).map { seed -> buildList { play(packs[0].items, seed) { run, s -> if (!s.naming && run.open == 2) add(s.item.picture) } } }
        assertTrue(asked.map { it.take(3) }.toSet().size >= 5, "the first questions hardly vary")
        assertTrue(asked.any { it.size > 1 && it[0] == it[1] }, "with two pictures, the answer always changes over")
    }

    @Test fun aMissNamesTheRightOneAndBringsItBack() {
        val order = packs[0].items; var missed: PointItem? = null; var back = false
        val run = PointRun(order, 5); while (run.step!!.naming) run.tap(run.step!!.item.picture)
        val s = run.step!!; assertFalse(run.tap(wrong(s))); missed = s.item
        assertTrue(run.step!!.naming); assertEquals(s.item, run.step!!.item); assertEquals(s.board, run.step!!.board)
        // Another picture does nothing while one is being named.
        assertFalse(run.tap(wrong(s))); assertTrue(run.step!!.naming)
        run.tap(s.item.picture)
        while (run.open == 2) { val now = run.step!!; if (!now.naming && now.item == missed) back = true; run.tap(now.item.picture) }
        assertTrue(back, "what was missed isn't asked for again before another joins"); assertTrue(missed in run.missed)
    }

    @Test fun twoMissesInARowLeaveTwoPictures() = repeat(20) { seed ->
        val order = table.items; val run = PointRun(order, seed)
        while (run.open < 5 || run.step!!.naming) run.tap(run.step!!.item.picture)
        assertTrue(run.step!!.board.size > 2)
        repeat(2) { run.tap(wrong(run.step!!)); run.tap(run.step!!.item.picture) }
        assertFalse(run.step!!.naming); assertEquals(2, run.step!!.board.size)
    }

    @Test fun itEndsEvenIfEverythingIsMissed() {
        val run = play(packs[0].items, 3, ::wrong)
        assertTrue(run.known.isEmpty()); assertTrue(run.missed.isNotEmpty())
        val luck = Random(8); play(table.items, 9, { it.board.random(luck).picture })
    }

    @Test fun theSameTapsGiveTheSameSession() {
        val taps = mutableListOf<String>()
        play(packs[2].items, 11) { run, s -> assertEquals(s, PointRun.replay(packs[2].items, 11, taps).step); taps += s.item.picture }
    }

    @Test fun earlierPicturesComeBackInALaterPack() {
        assertEquals(packs[0].items, packs[0].order(listOf(packs[0]), 1))
        val order = packs[2].order(packs.take(2), 1)
        assertEquals(packs[2].items.size + 2, order.size); assertEquals(packs[2].items.take(3), order.take(3))
        assertEquals(2, order.count { it in packs[0].items + packs[1].items })
    }

    @Test fun sentencesAgreeWithTheNoun() {
        val all = packs.flatMap { it.items }; fun of(id: String) = all.first { it.picture == id }
        assertEquals(Line("یہ بلی ہے۔", "यह बिल्ली है।", "yeh billi hai.", "This is a cat."), of("cat").name(0))
        assertEquals("ये दोस्त हैं।", of("friends").name(0).hi); assertEquals("These are friends.", of("friends").name(0).en)
        assertEquals("This is rice.", of("rice").name(0).en); assertEquals("चावल कहाँ हैं?", of("rice").ask(0).hi)
        assertEquals("यह चश्मा है।", of("glasses").name(0).hi); assertEquals("Where are the glasses?", of("glasses").ask(0).en)
        assertEquals("These are people.", of("people").name(0).en); assertEquals("This is grass.", of("grass").name(0).en); assertEquals("ये माँ हैं।", of("mother").name(0).hi); assertEquals("This is a mother.", of("mother").name(0).en)
        assertEquals("Where is the sun?", of("sun").ask(0).en)
        all.forEach { i -> (0 until PointItem.WAYS).forEach { t -> i.ask(t).let { l -> assertTrue(listOf(l.ur, l.hi, l.ro, l.en).none { '@' in it || '#' in it }, "$l") } } }
    }

    @Test fun peopleComeFirstAndPlacesLast() {
        // The subjects of meetings 1 to 15, in the order in which they come up.
        val order = listOf("people", "animals", "kitchen", "room", "house", "market", "body", "family", "food", "clothes", "doing", "places").map { id -> packs.indexOfFirst { it.id == id } }
        assertTrue(order.none { it < 0 }); assertEquals(order.sorted(), order)
    }

    @Test fun whatSomeoneIsDoingIsSaidInAWholeSentence() {
        val run = packs.flatMap { it.items }.first { it.picture == "run" }
        assertEquals(Line("لڑکا دوڑ رہا ہے۔", "लड़का दौड़ रहा है।", "larka daur raha hai.", "The boy is running."), run.name(0))
        assertEquals("Look, the boy is running.", run.name(1).en); assertEquals("वह तस्वीर दिखाइए जिसमें लड़का दौड़ रहा है।", run.ask(1).hi)
        assertEquals("The boy is running. Which picture is it?", run.ask(2).en); assertEquals(PointItem.WAYS, (0 until PointItem.WAYS).map { run.ask(it) }.toSet().size)
    }

    @Test fun whatWasFoundIsKeptAndJoinsThePictureWords() {
        val store = Store(null, { 25L }) {}; assertTrue(PointPack.met(packs, store).isEmpty())
        packs[0].keep(store, content.common, 500, packs[0].items.drop(1), packs[0].items.take(1))
        assertEquals(25L, store.finished["point:${packs[0].id}"]); assertEquals(packs[0].items, PointPack.met(packs, store))
        assertEquals(packs[1], PointPack.next(packs, store, 25L))
        packs.drop(1).forEach { store.finish(it.key) }
        assertNull(PointPack.next(packs, store, 26L)); assertEquals(packs[0], PointPack.next(packs, store, 28L))
    }

    @Test fun aBeginnerIsOfferedThemInTheFirstDays() {
        var day = 100L; val store = Store(null, { day }) {}
        store.update { it.withSpectrum(2).withPhase(1, pinned = true).copy(welcomed = true) }
        val key = (0..2).firstNotNullOfOrNull { val a = Guide.today(content, emptyList(), store); store.offer(a); val k = a.items.find { it.kind == Act.POINT }?.key; a.items.forEach { store.finish(it.key) }; store.addTime(600); day++; k }
        assertEquals(packs[0].key, key)
    }
}
