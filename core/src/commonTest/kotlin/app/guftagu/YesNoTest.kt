package app.guftagu

import kotlin.test.*

class YesNoTest {
    private val content = Content { testFiles.getValue(it) }
    private val packs = content.pointing
    private val all = packs.flatMap { it.items }
    private val rules = YesNo(packs)
    private fun item(picture: String) = all.first { it.picture == picture }
    private fun wrong(a: String, b: String) = rules.wrong(item(a), item(b))

    @Test fun falseSentencesDifferInOneThing() {
        // Who does it, or what they do, but not both.
        assertTrue(wrong("si_boy_eat", "si_girl_eat")); assertTrue(wrong("si_boy_eat", "si_boy_drink")); assertFalse(wrong("si_boy_eat", "si_girl_drink")); assertFalse(wrong("run", "dance"))
        // The colour or the thing, the size or the colour, how many or of what, however the words agree.
        assertTrue(wrong("cup_blue", "cup_red")); assertTrue(wrong("cup_blue", "shirt_blue")); assertFalse(wrong("cup_blue", "shirt_red"))
        assertTrue(wrong("ball_big_red", "ball_small_red")); assertTrue(wrong("ball_big_red", "ball_big_blue")); assertFalse(wrong("ball_big_red", "ball_small_blue"))
        assertTrue(wrong("eggs_2", "eggs_5")); assertTrue(wrong("eggs_2", "birds_2")); assertFalse(wrong("eggs_2", "books_3"))
        assertTrue(wrong("chai_10", "chai_20")); assertTrue(wrong("chai_20", "cup_20")); assertFalse(wrong("chai_10", "cup_20"))
        // One animal for another, but not for a fruit.
        assertTrue(wrong("cat", "cow")); assertFalse(wrong("cat", "mango"))
    }

    @Test fun falseSentencesAreFalse() {
        for ((a, b) in listOf("people" to "boy", "old_man" to "man", "bee" to "fly", "mango" to "fruit", "si_both_eat" to "si_boy_eat", "wave" to "stand", "run" to "si_no_eat", "si_no_eat" to "si_no_drink", "nose" to "face"))
            assertFalse(wrong(a, b), "$b can be said of $a")
        assertTrue(wrong("si_boy_eat", "si_no_eat")); assertTrue(wrong("si_no_eat", "si_boy_eat"))
        assertEquals(emptySet(), YesNo.NAMED - all.map { it.picture }.toSet(), "pictures that are gone")
    }

    @Test fun nearlyEveryPictureHasBothSides() {
        // Nothing in the first pack is false of a crowd. Each job has its own person and its own work, so another's sentence would be wrong in two ways.
        val jobs = packs.first { it.id == "at_work" }; val none = all - rules.usable(all).toSet()
        assertEquals(listOf(item("people")), none - jobs.items.toSet())
        // From the first pack on.
        (packs - jobs).forEach { p -> assertTrue(YesNoRun(rules, p.items, 1).total >= YesNo.FEWEST, p.id) }
        assertEquals(0, YesNoRun(rules, emptyList(), 1).total); assertNull(YesNoRun(rules, emptyList(), 1).step)
    }

    @Test fun roundsAreAboutKnownPicturesAndCantBeGuessed() {
        val known = packs.take(4).flatMap { it.items }; val trues = mutableSetOf<Int>(); val first = mutableSetOf<Boolean>()
        repeat(100) { seed ->
            val run = YesNoRun(rules, known, seed); val claims = mutableListOf<Claim>()
            while (true) { val c = run.step ?: break; claims += c; assertTrue(run.answer(c.holds)) }
            assertEquals(YesNoRun.MANY, claims.size); assertEquals(claims.size, run.right); assertEquals(1f, run.progress)
            claims.forEach { assertTrue(it.item in known && it.about in known); assertTrue(it.holds || rules.wrong(it.item, it.about)) }
            assertEquals(claims.size, claims.map { it.item }.toSet().size, "a picture twice")
            assertTrue(claims.windowed(4).none { w -> w.all { it.holds } || w.none { it.holds } })
            trues += claims.count { it.holds }; first += claims[0].holds
        }
        assertEquals(setOf(4, 5, 6), trues); assertEquals(2, first.size)
    }

    @Test fun halfAreWholeSentencesOnceThereAreSome() = repeat(20) { seed -> assertTrue(YesNoRun(rules, all, seed).items.count(rules::rich) >= 5) }

    @Test fun aWrongAnswerIsPutRightAndThePictureComesBackOnce() {
        val run = YesNoRun(rules, packs[1].items + packs[2].items, 4); val c = run.step!!
        assertFalse(run.answer(!c.holds)); assertTrue(run.telling); assertEquals(c, run.step)
        assertFalse(run.answer(c.holds), "nothing to answer while the truth is told"); run.goOn(); assertFalse(run.telling); assertNotEquals(c.item, run.step!!.item)
        var back = 0; while (true) { val s = run.step ?: break; if (s.item == c.item) { back++; assertNotEquals(c.say, s.say); run.answer(!s.holds); run.goOn() } else run.answer(s.holds) }
        assertEquals(1, back); assertEquals(run.total - 1, run.right)
        val no = YesNoRun(rules, all, 9); var n = 0; while (no.step != null) { no.answer(!no.step!!.holds); no.goOn(); assertTrue(++n < 100) }; assertEquals(0, no.right)
    }

    @Test fun theSameAnswersGiveTheSameRound() {
        val a = YesNoRun.replay(rules, all, 5, "yn+y+n"); val b = YesNoRun.replay(rules, all, 5, "yn+y+n"); assertEquals(a.step, b.step); assertEquals(a.telling, b.telling)
    }

    @Test fun theSentences() {
        assertEquals("क्या यह बिल्ली है?", item("cat").claim(1).hi); assertEquals("Is this a cat?", item("cat").claim(1).en); assertEquals("کیا یہ چاول ہیں؟", item("rice").claim(1).ur)
        assertEquals("Is the boy eating?", item("si_boy_eat").claim(1).en); assertEquals("Are they both eating?", item("si_both_eat").claim(1).en)
        assertEquals(item("si_no_eat").name(), item("si_no_eat").claim(1))
        assertEquals("No, this is a cat.", Claim(item("cat"), item("cow"), item("cow").name()).truth.en); assertEquals("हाँ, यह बिल्ली है।", Claim(item("cat"), item("cat"), item("cat").name()).truth.hi)
        all.forEach { i -> repeat(3) { t -> val l = i.claim(t); listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue('@' !in it && '#' !in it, it) } } }
    }

    @Test fun picturesMetAnywhereCount() {
        val store = Store(null, { 100L }) {}; assertEquals(emptyList(), YesNo.known(content, store))
        store.meet(packs[0].items.map { it.picture } + "cat" + "do_stand"); assertEquals(packs[0].items + item("cat"), YesNo.known(content, store))
    }

    @Test fun itJoinsTheDayOnceEnoughPicturesAreKnown() {
        var day = 100L; val store = Store(null, { day }) {}
        store.update { it.withSpectrum(2).withPhase(1, pinned = true).copy(welcomed = true) }
        store.meet(all.take(19).map { it.picture }); assertFalse(YesNo.due(content, store, day)); store.meet(all[19].picture); assertTrue(YesNo.due(content, store, day)); day++
        val met = (0..6).any { val a = Guide.today(content, emptyList(), store); store.offer(a); val k = a.items.any { it.kind == Act.YESNO }; a.items.forEach { store.finish(it.key) }; store.addTime(600); day++; k }
        assertTrue(met); val run = YesNoRun(rules, all, 1); run.keep(store, content.common, 100); assertFalse(YesNo.due(content, store, day)); assertTrue(YesNo.due(content, store, day + 3))
    }
}
