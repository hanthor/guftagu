package app.guftagu

import kotlin.random.Random

/** One picture of a command. [not] when it is what the learner is told to leave. */
data class Deed(val picture: String, val not: Boolean = false)

/**
 * Something to do on hearing it. [deeds] are its pictures, in the order in which things are done, which isn't always the order in which they're said.
 * [makes] is how it leaves things (the door is open), and [needs] how they have to be before. Nobody is told to do what is already done.
 */
data class Command(val deeds: List<Deed>, val line: Line, val makes: Map<String, String> = emptyMap(), val needs: Map<String, String> = emptyMap(), private val time: Int? = null) {
    /** How long it takes to do, in seconds. */
    val seconds get() = time ?: (EACH * maxOf(1, deeds.count { !it.not }))
    /** Whether it makes sense when things are as in [state]. What nobody has said anything about yet is no hindrance. */
    fun fits(state: Map<String, String>) = makes.none { (k, v) -> state[k] == v } && needs.all { (k, v) -> state[k] == null || state[k] == v }

    companion object { const val EACH = 5 }
}

/** What to do now. With [showing] the picture comes together with the voice, and otherwise only after the pause. [back] when it comes from an earlier day. */
data class CommandStep(val command: Command, val showing: Boolean, val back: Boolean = false)

/**
 * One routine done alone, as docs/spec/phase-1.md sets out under P1-06. What was done on the last day comes back [first]. Then the routine starts with two commands:
 * each is shown once, and then they are asked for without a picture. Another joins only once the newest has been done and nothing is left that was missed, unless it takes the new one to undo the newest: a hand is put down before it can be raised again.
 * The same [seed] and answers always give the same session, so a page can be closed and opened again.
 */
class CommandRun(first: List<Command>, val order: List<Command>, seed: Int) {
    private val luck = Random(seed)
    private val earlier = first.toMutableList()
    private val state = mutableMapOf<String, String>()
    /** How many of the routine's commands are in play. */
    var open = 0; private set
    private var sinceJoined = 0
    private var newestDone = false
    private var asked = 0
    private val dones = mutableMapOf<Command, Int>()
    private val toRepeat = mutableListOf<Command>()
    private val everMissed = mutableSetOf<Command>()

    /** Null once everything has been done. */
    var step: CommandStep? = next(); private set

    val known get() = dones.keys.filter { it !in everMissed }
    val missed get() = everMissed.toList()
    /** From 0 to 1. */
    val progress get() = if (step == null) 1f else (maxOf(open - 1, 0) + minOf(sinceJoined, BETWEEN) / (BETWEEN + 1f)) / order.size

    /** Goes on from the present step. [did] is whether the learner knew what to do. */
    fun answer(did: Boolean) {
        val s = step ?: return; val c = s.command
        if (!s.showing) {
            if (!s.back) { asked++; sinceJoined++ }
            if (!did) {
                everMissed += c; if (!s.back && c !in toRepeat) toRepeat += c
                // It is shown, and done along with the picture.
                step = s.copy(showing = true); return
            }
            dones[c] = (dones[c] ?: 0) + 1; toRepeat -= c
            if (open > 0 && c == order[open - 1]) newestDone = true
        }
        state += c.makes
        step = next(c)
    }

    private fun next(last: Command? = null): CommandStep? {
        while (open == 0 && earlier.isNotEmpty()) {
            val c = earlier.firstOrNull { it.fits(state) } ?: break
            earlier -= c; return CommandStep(c, showing = false, back = true)
        }
        if (open < 2) return join()
        if (asked >= order.size * MOST) return null
        if (newestDone && toRepeat.isEmpty() && sinceJoined >= BETWEEN) {
            if (open < order.size) return join()
            if (order.all { (dones[it] ?: 0) >= 2 }) return null
        }
        val newest = order[open - 1]
        // A hand that is up can only be raised again once the command to put it down has joined.
        if (!newestDone && open < order.size && !newest.fits(state) && towards(newest) == null) { if (newest !in toRepeat) toRepeat += newest; return join() }
        return ask(last)
    }

    private fun join(): CommandStep {
        val new = order[open]
        // A door has to be shut before anyone can be shown how to open it.
        if (!new.fits(state)) towards(new)?.let { return CommandStep(it, showing = false) }
        open++; sinceJoined = 0; newestDone = false
        return CommandStep(new, showing = true)
    }

    private fun ask(last: Command?): CommandStep {
        val inPlay = order.take(open); val newest = inPlay.last()
        fun weight(c: Command) = when {
            c == newest && !newestDone || c in toRepeat -> 4
            c == newest || (dones[c] ?: 0) < 2 -> 2
            else -> 1
        }
        // One that was only just done isn't asked for again, unless there is nothing else.
        val others = inPlay.filter { it != last }
        // Once all are in, those done least come round until each has been done twice.
        val from = if (open == order.size && newestDone && toRepeat.isEmpty()) others.filter { (dones[it] ?: 0) < 2 }.ifEmpty { others } else others
        val wanted = if (!newestDone && sinceJoined >= 1 && newest in from) newest else {
            var at = luck.nextInt(from.sumOf(::weight)); from.first { at -= weight(it); at < 0 }
        }
        val c = if (wanted.fits(state)) wanted else towards(wanted) ?: others.filter { it.fits(state) }.randomOrNull(luck) ?: wanted
        return CommandStep(c, showing = false)
    }

    /** What to ask for now so that [goal] soon makes sense: the first of the fewest commands in play that lead there. */
    private fun towards(goal: Command): Command? {
        val inPlay = order.take(open).shuffled(luck); val seen = mutableSetOf(state.toMap())
        var ways = inPlay.filter { it.fits(state) }.map { it to state + it.makes }
        while (ways.isNotEmpty()) {
            ways = ways.filter { seen.add(it.second) }
            ways.firstOrNull { goal.fits(it.second) }?.let { return it.first }
            ways = ways.flatMap { (c, s) -> inPlay.filter { it.fits(s) }.map { c to s + it.makes } }
        }
        return null
    }

    companion object {
        /** Commands before another may join. */
        const val BETWEEN = 3
        /** Commands asked for each one in the routine, after which the session ends however it went. */
        private const val MOST = 7
        /** How many come back from the last day. */
        const val BACK = 4

        /** [answers] has a 1 for each step that was done and a 0 for each that was missed. */
        fun replay(first: List<Command>, order: List<Command>, seed: Int, answers: String) = CommandRun(first, order, seed).also { r -> answers.forEach { r.answer(it == '1') } }
    }
}

/** Commands that belong together, in the order in which they're met. [needs] is what to have at hand, or empty. */
data class Routine(val id: String, val title: String, val sub: String, val needs: String, val commands: List<Command>) {
    val key get() = "$KIND:$id"
    val cover get() = commands.first().deeds.first { !it.not }.picture

    /** What comes back before this routine begins: some of what was done on the last day before today, whichever routines that was in. */
    fun back(all: List<Routine>, store: Store, seed: Int): List<Command> =
        before(all, store).flatMap { it.commands }.filter { it !in commands }.shuffled(Random(seed)).take(CommandRun.BACK)

    /** Everything to have at hand, for what comes back too. */
    fun ready(all: List<Routine>, store: Store): List<String> = (before(all, store) + this).map { it.needs }.filter { it.isNotEmpty() }.distinct()

    private fun before(all: List<Routine>, store: Store): List<Routine> {
        val today = store.day(); val done = all.filter { it.id != id }.mapNotNull { r -> store.finished[r.key]?.takeIf { it < today }?.let { r to it } }
        val last = done.maxOfOrNull { it.second }
        return done.filter { it.second == last }.map { it.first }
    }

    fun keep(store: Store, common: Map<String, Int>, words: Int, known: List<Command>, missed: List<Command>) {
        known.forEach { Lexicon.followed(store, common, listOf(it.line), 0.35f) }
        missed.forEach { Lexicon.stopped(store, common, listOf(it.line), words, 0.35f) }
        store.finish(key)
    }

    companion object {
        const val KIND = "do"
        private val STATE = Regex("([a-z]+)([:?])([a-z]+)")

        /** The top of commands.txt says how it is written. */
        fun readAll(text: String): List<Routine> = Content.blocks(text.lines().filter { !it.startsWith("//") }.joinToString("\n")).map { (h, body) ->
            Routine(h[0], h[1], h[2], h.getOrElse(3) { "" }, body.filter { it.startsWith('=') }.map { raw ->
                val c = Content.cells(raw.drop(1)); val more = c.getOrElse(5) { "" }.split(' ').filter { it.isNotEmpty() }
                val states = more.filter { it.toIntOrNull() == null }.map { requireNotNull(STATE.matchEntire(it)) { "can't tell what \"$it\" means in \"$raw\"" }.destructured }
                fun of(mark: String) = states.filter { it.component2() == mark }.associate { it.component1() to it.component3() }
                Command(c[0].split(' ').map { Deed(it.removePrefix("!"), it.startsWith('!')) }, Line(c[1], c[2], c[3], c[4]), of(":"), of("?"), more.firstNotNullOfOrNull { it.toIntOrNull() })
            })
        }

        /** What to do next: the first routine not done yet, or else the one done longest ago, if that is three days or more. */
        fun next(all: List<Routine>, store: Store, today: Long, skip: (String) -> Boolean = { false }): Routine? = all.filter { !skip(it.key) }.let { l ->
            l.firstOrNull { it.key !in store.finished } ?: l.filter { today - store.finished.getValue(it.key) >= 3 }.minByOrNull { store.finished.getValue(it.key) }
        }
    }
}
