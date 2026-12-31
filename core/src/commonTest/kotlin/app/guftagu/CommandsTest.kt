package app.guftagu

import kotlin.test.*

class CommandsTest {
    private val content = Content { testFiles.getValue(it) }
    private val all = content.routines
    private fun routine(id: String) = all.first { it.id == id }

    /** Goes through a session, answering as [did] says, and hands each step to [see]. */
    private fun play(order: List<Command>, seed: Int, first: List<Command> = emptyList(), did: (CommandStep) -> Boolean = { true }, see: (CommandRun, CommandStep) -> Unit = { _, _ -> }): CommandRun {
        val run = CommandRun(first, order, seed); var n = 0
        while (true) { val s = run.step ?: break; see(run, s); run.answer(did(s)); assertTrue(++n < 300, "never ends") }
        return run
    }

    @Test fun routinesAreWholeAndDrawn() {
        assertTrue(all.size >= 4); assertEquals(all.size, all.map { it.id }.toSet().size)
        val lines = all.flatMap { it.commands }.map { it.line }; assertEquals(lines.size, lines.map { it.hi }.toSet().size, "two commands with the same words")
        // A command that a helper gives too is said in the same words.
        val helped = Together.COMMANDS.associate { it.second.second.let { l -> l.en to l } }
        lines.forEach { l -> listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), "$l") }; helped[l.en]?.let { assertEquals(it, l) } }
        all.forEach { r ->
            assertTrue(r.commands.size >= 6, r.id)
            r.commands.forEach { c -> assertTrue(c.deeds.any { !it.not }, "${c.line}"); assertTrue(c.seconds in 4..20, "${c.line}"); c.deeds.forEach { assertTrue(content.art.pictures.getValue(it.picture).shapes.isNotEmpty(), it.picture) } }
            // Whatever a command waits for, another in the same routine brings about.
            r.commands.forEach { c -> c.needs.forEach { (k, v) -> assertTrue(r.commands.any { it.makes[k] == v } || r.commands.none { k in it.makes }, "${r.id}: nothing makes $k $v") } }
        }
    }

    @Test fun aRoutineStartsWithTwoAndAddsOneAtATime() = all.forEach { r -> repeat(40) { seed ->
        var open = 0; var askedYet = false
        play(r.commands, seed) { run, s ->
            assertTrue(run.open - open <= 1, "more than one joined at once")
            if (run.open > open) { assertTrue(s.showing && s.command == r.commands[run.open - 1], "a new command is shown first"); if (open >= 2) assertTrue(askedYet) }
            else assertFalse(s.showing, "someone who knows them is shown each only once")
            open = run.open; if (!s.showing) { askedYet = true; assertTrue(run.open >= 2, "asked before there were two") }
            assertTrue(s.command in r.commands.take(run.open))
        }
        assertEquals(r.commands.size, open)
    } }

    @Test fun anotherJoinsOnlyOnceTheNewestIsDone() = all.forEach { r -> repeat(40) { seed ->
        var open = 2; var done = false
        play(r.commands, seed) { run, s ->
            if (run.open > open) { val (newest, new) = r.commands[open - 1] to s.command
                assertTrue(done || newest.makes.any { (k, v) -> new.makes[k].let { it != null && it != v } }, "${r.id}: ${new.line.en} joined before ${newest.line.en} was done"); open = run.open; done = false }
            if (!s.showing && s.command == r.commands[run.open - 1]) done = true
        }
    } }

    @Test fun nobodyIsToldToDoWhatIsAlreadyDone() = all.forEach { r -> repeat(60) { seed ->
        val state = mutableMapOf<String, String>(); var last: Command? = null; var n = 0
        play(r.commands, seed) { _, s ->
            assertTrue(s.command.fits(state), "${r.id}: ${s.command.line.en} when $state"); assertNotEquals(last, s.command, "the same twice running")
            state += s.command.makes; last = s.command; n++
        }
        assertTrue(n in 20..75, "${r.id}: $n steps")
    } }

    @Test fun someoneWhoKnowsThemAllDoesEachTwice() = all.forEach { r -> repeat(20) { seed ->
        val times = mutableMapOf<Command, Int>()
        val run = play(r.commands, seed) { _, s -> if (!s.showing) times[s.command] = (times[s.command] ?: 0) + 1 }
        assertTrue(r.commands.all { (times[it] ?: 0) >= 2 }, "${r.id}: ${r.commands.filter { (times[it] ?: 0) < 2 }.map { it.line.en }}")
        assertEquals(r.commands.toSet(), run.known.toSet()); assertTrue(run.missed.isEmpty()); assertEquals(1f, run.progress)
    } }

    @Test fun aMissIsShownAndComesBackBeforeAnotherJoins() {
        val r = routine("head"); val run = CommandRun(emptyList(), r.commands, 4); while (run.step!!.showing) run.answer(true)
        val c = run.step!!.command; run.answer(false)
        assertEquals(CommandStep(c, showing = true), run.step); run.answer(true)
        var back = false; while (run.open == 2) { val s = run.step!!; if (!s.showing && s.command == c) back = true; run.answer(true) }
        assertTrue(back); assertTrue(c in run.missed); assertFalse(c in run.known)
    }

    @Test fun itEndsEvenIfEverythingIsMissed() = all.forEach { r -> assertTrue(play(r.commands, 3, did = { false }).known.isEmpty()) }

    @Test fun theSameAnswersGiveTheSameSession() {
        val r = routine("book"); var answers = ""; val back = routine("body").commands.take(3); var n = 0
        play(r.commands, 11, back, did = { val ok = n++ % 5 != 4; answers += if (ok) '1' else '0'; ok }) { _, s -> assertEquals(s, CommandRun.replay(back, r.commands, 11, answers).step) }
    }

    @Test fun yesterdaysCommandsComeBackFirst() = repeat(30) { seed ->
        var day = 100L; val store = Store(null, { day }) {}; val body = routine("body"); val head = routine("head"); val book = routine("book")
        assertTrue(body.back(all, store, seed).isEmpty())
        store.finish(body.key); day++; store.finish(head.key)
        assertTrue(book.back(all, store, seed).all { it in body.commands }, "what was done today isn't yesterday's")
        day++; val back = book.back(all, store, seed)
        assertEquals(CommandRun.BACK, back.size); assertTrue(back.all { it in head.commands }, "only the last day's")
        assertTrue(head.back(all, store, seed).all { it in body.commands }, "a routine doesn't come back before itself")
        var begun = false; val met = mutableListOf<Command>()
        play(book.commands, seed, back) { run, s -> if (s.back) { assertFalse(begun); assertFalse(s.showing); assertEquals(0, run.open); met += s.command } else begun = true }
        assertTrue(met.size >= 2 && met.all { it in back }, "$met"); assertTrue(begun)
    }

    @Test fun oneMissedFromYesterdayIsShown() {
        val run = CommandRun(routine("head").commands.take(2), routine("book").commands, 1)
        run.answer(false); assertTrue(run.step!!.showing && run.step!!.back); run.answer(true); assertTrue(run.step!!.back && !run.step!!.showing)
    }

    @Test fun laterRoutinesJoinTwoActionsAndSayWhatNotToDo() {
        val later = all.drop(4).flatMap { it.commands }
        for (words in listOf("और फिर", "से पहले", "के बाद", "मत")) assertTrue(later.count { words in it.line.hi } >= 2, words)
        // The pictures are in the order in which things are done, whatever the order of the words.
        assertEquals(listOf("do_clap", "do_sit"), later.first { it.line.en == "Before you sit down, clap your hands" }.deeds.map { it.picture })
        later.forEach { c -> assertEquals("मत" in c.line.hi, c.deeds.any { it.not }, "${c.line}"); assertTrue(c.deeds.size >= 2) }
        assertTrue(all.take(4).flatMap { it.commands }.all { it.deeds.size == 1 && !it.deeds[0].not })
    }

    @Test fun thePauseIsLongEnoughForEachThingToBeDone() {
        assertEquals(5, routine("head").commands[0].seconds); assertEquals(10, routine("then").commands[0].seconds)
        assertTrue(routine("room").commands.first { it.deeds[0].picture == "do_door_go" }.seconds >= 8)
    }

    @Test fun whatToHaveAtHandCoversWhatComesBack() {
        var day = 5L; val store = Store(null, { day }) {}; store.finish(routine("book").key); day++
        assertEquals(listOf(routine("book").needs, routine("room").needs), routine("room").ready(all, store)); assertEquals(emptyList(), routine("head").ready(all, Store(null, { 1L }) {}))
    }

    @Test fun aBeginnerIsOfferedThemInTheFirstDays() {
        var day = 100L; val store = Store(null, { day }) {}
        store.update { it.withSpectrum(2).withPhase(1, pinned = true).copy(welcomed = true) }
        val key = (0..3).firstNotNullOfOrNull { val a = Guide.today(content, emptyList(), store); store.offer(a); val k = a.items.find { it.kind == Act.DO }?.key; a.items.forEach { store.finish(it.key) }; store.addTime(600); day++; k }
        assertEquals(all[0].key, key)
        store.finish(all[0].key); assertEquals(all[1], Routine.next(all, store, day))
    }
}
