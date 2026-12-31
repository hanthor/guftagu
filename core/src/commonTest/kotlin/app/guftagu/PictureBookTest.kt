package app.guftagu

import kotlin.test.*

class PictureBookTest {
    private val content = Content { testFiles.getValue(it) }
    private val packs = content.pointing
    private fun store(from: String? = null, day: Long = 25) = Store(from, { day }) {}
    private fun pictures(s: Store) = PictureBook.items(content, s).map { it.picture }

    @Test fun aPackLeftHalfwayJoinsWithWhatWasNamedAndNothingElse() {
        val s = store(); assertTrue(pictures(s).isEmpty()); val run = PointRun(packs[0].items, 3)
        // As the page does it: every step is told to the store, and the learner leaves after the third picture was named.
        while (run.open < 3) { val step = run.step!!; s.meet(PictureBook.of(step)); run.tap(step.item.picture) }
        s.meet(PictureBook.of(run.step!!))
        assertEquals(packs[0].items.take(3), PictureBook.items(content, s)); assertTrue(s.finished.isEmpty())
    }

    @Test fun wordsMetWithAHelperJoinInTheOrderInWhichTheyWereHeard() {
        val s = store(); var t = Together.plan(Together.choose(s, 7), 7, none = true); val heard = mutableListOf<String>()
        repeat(6) { t.step!!.named?.let { heard += it }; t = t.tap(it % 2 == 0); s.meet(t.met) }
        assertEquals(heard.distinct(), pictures(s)); assertEquals(4, pictures(s).size, "the other pictures on the board weren't named")
        // Whatever comes in a session is a picture the set knows, and a thing to do has none.
        while (t.step != null) t = t.tap(true)
        s.meet(t.met); assertEquals(t.met.distinct(), pictures(s))
        assertTrue(Together.THINGS.all { (id, line) -> packs.any { p -> p.items.any { it.picture == id && it.line == line } } })
    }

    @Test fun aNumberNeverChanges() {
        val s = store(); s.meet(listOf("moon", "cat")); s.meet("cow"); s.meet("cat"); s.meet(null)
        assertEquals(listOf("moon", "cat", "cow"), pictures(s))
        packs.first { it.id == "sky" }.keep(s, content.common, 500, emptyList(), emptyList())
        val again = store(s.export()); assertEquals(listOf("moon", "cat", "cow"), again.pictures); assertEquals(pictures(s), pictures(again))
    }

    @Test fun routinesAndBoardsJoinToo() {
        val s = store(); val body = content.routines[0]; val two = content.routines.flatMap { it.commands }.first { it.deeds.size > 1 }
        s.meet(PictureBook.of(CommandStep(body.commands[0], showing = true))); s.meet(PictureBook.of(CommandStep(body.commands[1], showing = false))); s.meet(PictureBook.of(CommandStep(two, showing = true)))
        val met = PictureBook.items(content, s).single(); assertEquals(body.commands[0].line, met.line); assertEquals("उठिए।", met.name().hi)
        // Each thing on a board has its picture here under its own name, whatever the board calls its drawing.
        content.boards.forEach { b -> val run = MoveRun(b, 1); val step = run.step!!; assertEquals(Moving.LOOK, step.part)
            s.meet(PictureBook.of(step, content)); assertEquals(step.thing.line.ur, PictureBook.items(content, s).last().line.ur) }
    }

    @Test fun whatWasFinishedBeforeComesFirstInTheOrderOfTheDays() {
        var day = 10L; val old = Store(null, { day }) {}
        old.finish(packs[2].key); day = 12; old.finish(packs[1].key); old.finish(packs[0].key); old.finish("script:3"); day = 13; old.finish(content.routines[0].key); old.finish(content.boards[0].key)
        val was = old.export(); assertFalse("\"pictures\"" in was)
        val s = store(was); val first = listOf(2, 0, 1).flatMap { packs[it].items }.map { it.picture }
        assertEquals(first, pictures(s).take(first.size)); assertTrue("do_stand" in pictures(s)); assertTrue("ball" in pictures(s))
        val before = pictures(s); val new = packs.last().items.last().picture
        s.meet(new); s.finish(packs[2].key); assertEquals(before + new, pictures(store(s.export())), "doing one again moves nothing")
    }
}
