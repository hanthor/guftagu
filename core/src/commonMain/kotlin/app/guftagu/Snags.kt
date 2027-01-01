package app.guftagu

import kotlin.random.Random

/** How it goes with one sound or form that the learner missed: how often in all ([times]), on how many days it was right since then ([right]), and the day that counted last. */
data class Snag(val times: Int, val right: Int, val day: Long) {
    /** Whether it's time to hear it again. It waits longer each time it was right. */
    fun due(today: Long) = today - day >= WAIT[right.coerceIn(WAIT.indices)]
    /** After one more answer, or null once it has been right often enough. Right again before it was due says little, so that changes nothing. A miss always counts. */
    fun after(ok: Boolean, today: Long): Snag? = if (!ok) Snag(minOf(times + 1, MOST), 0, today) else if (!due(today)) this else if (right + 1 >= WAIT.size) null else copy(right = right + 1, day = today)
    companion object {
        /** Days until it comes back: after a miss, and after it was right once and twice. Right a third time, it's settled. */
        private val WAIT = listOf(1, 3, 7)
        private const val MOST = 9
    }
}

/** One question of the game that brings back what was missed. [answer] is the place of the right choice, [line] what is said, and [group] the pack, set or form it belongs to. */
sealed class SnagStep(val key: String, val group: String, val line: Line, val answer: Int) {
    class Sound(val pack: PhonemePack, val ask: PhonemeStep) : SnagStep(ask.key, "phonemes:${pack.id}", ask.first, ask.answerIndex)
    class Scene(val round: SiRound) : SnagStep(round.key, round.key.substringBeforeLast(':'), round.promptLine, round.answerIndex)
    /** What a sentence meant, by its form: one of two [options]. */
    class Meaning(key: String, val item: ContrastItem, answer: Int) : SnagStep(key, key.substringBeforeLast(':'), item.spoken, answer) {
        val options = if (answer == 0) listOf(item.rightOption, item.foilOption) else listOf(item.foilOption, item.rightOption)
    }
}

/**
 * The sounds and forms a learner misses most, and how they come back, as docs/spec/phase-2.md asks under P2-11.
 * Each game keeps what was missed with [Store.snag]: "Train your ear" by its pairs of words, "Listen and point" by its sentences, and the forms of [Frames] by their contrasts.
 * Those games then begin with it ([PhonemePack.session]) or mix it in ([back]), and a game of its own takes the worst of all of them ([order], [SnagRun]).
 */
object Snags {
    const val KEY = "snags"
    /** So many have to be due before the game joins the day. */
    const val FEWEST = 3
    /** Questions in one game, and how many of them only belong with what was missed, so that it's the sound that is learnt and not one word. */
    const val SITTING = 12
    private const val FELLOWS = 3
    /** How many sentences of other sets a set of "Listen and point" brings back. */
    private const val MIXED = 2

    fun form(id: String, n: Int) = "form:$id:$n"
    private fun group(key: String) = key.substringBeforeLast(':')

    /** How many wait to be heard again. */
    fun due(store: Store) = store.snags.values.count { it.due(store.day()) }

    /** Everything that can be asked for in the packs, sets and forms of [keys], as far as its file is here and it suits how the learner speaks. Sounds can be earOnly, for someone who doesn't want to read. */
    private fun all(content: Content, store: Store, keys: Collection<String>): Map<String, (Random, Boolean) -> SnagStep> = buildMap {
        val stop = store.settings.effectiveSpectrum; val groups = keys.map(::group).toSet()
        content.phonemes.filter { "phonemes:${it.id}" in groups && stop in Curriculum.phonemeRegister(it, content.metadata) }.forEach { p -> p.pairs.forEach { x -> put(p.key(x)) { luck, earOnly -> SnagStep.Sound(p, p.step(x, luck, earOnly)) } } }
        content.structuredInput.filter { "si:${it.id}" in groups && stop in Curriculum.siRegister(it, content.metadata) }.forEach { s -> s.items.forEach { x -> put(s.key(x)) { luck, _ -> SnagStep.Scene(s.round(x, luck)) } } }
        if (groups.any { it.startsWith("form:") }) Frames.ALL.filter { "form:${it.id}" in groups }.forEach { f -> f.contrasts.forEachIndexed { n, x -> val key = form(f.id, n); put(key) { luck, _ -> SnagStep.Meaning(key, x, luck.nextInt(2)) } } }
    }
    /** How much trouble each pack, set or form gives. */
    private fun weights(store: Store) = store.snags.entries.groupingBy { group(it.key) }.fold(0) { n, (_, x) -> n + x.times }
    /** How much trouble [group] gives, such as "phonemes:retro_dental". */
    fun weight(store: Store, group: String) = weights(store)[group] ?: 0
    /** What was missed of [group], the most often missed first. */
    private fun worst(store: Store, group: String) = store.snags.filterKeys { group(it) == group }.entries.sortedWith(compareBy({ -it.value.times }, { it.value.day })).map { it.key }

    /** The pairs of [pack] that its next round should begin with. */
    fun first(store: Store, pack: PhonemePack): List<String> = worst(store, "phonemes:${pack.id}")

    /** Sentences missed in other sets that are due, to be mixed in with those of [set]: the most often missed first. */
    fun back(content: Content, store: Store, set: StructuredInputSet): List<String> {
        val stop = store.settings.effectiveSpectrum; val here = content.structuredInput.filter { it.id != set.id && stop in Curriculum.siRegister(it, content.metadata) }.flatMap { s -> s.items.map(s::key) }.toSet()
        return store.snags.entries.filter { it.key in here && it.value.due(store.day()) }.sortedWith(compareBy({ -it.value.times }, { it.value.day }, { it.key })).take(MIXED).map { it.key }
    }

    /**
     * What the next game asks: what is due, the most often missed first, or everything missed while little is due. A few that go with the worst of it, and weren't missed, join in.
     * Packs, sets and forms take turns, so that nothing can be told from the question before.
     */
    fun order(content: Content, store: Store, seed: Int): List<String> {
        val all = all(content, store, store.snags.keys).keys; val luck = Random(seed); val today = store.day(); val weight = weights(store)
        val stuck = store.snags.entries.filter { it.key in all }; val due = stuck.filter { it.value.due(today) }
        val asked = (if (due.size >= FEWEST) due else stuck).sortedWith(compareBy({ !it.value.due(today) }, { -it.value.times }, { -weight.getValue(group(it.key)) }, { it.value.day }, { it.key })).take(SITTING - FELLOWS).map { it.key }
        val groups = asked.map(::group).distinct().sortedByDescending { weight.getValue(it) }
        val fellows = groups.filter { weight.getValue(it) > 1 }.take(FELLOWS).mapNotNull { g -> all.filter { group(it) == g && it !in store.snags }.randomOrNull(luck) }
        val turns = groups.map { g -> ArrayDeque((asked + fellows).filter { group(it) == g }) }
        return buildList { while (turns.any { it.isNotEmpty() }) turns.forEach { t -> t.removeFirstOrNull()?.let(::add) } }
    }

    /** A game about [keys]. The same [seed] and moves always give the same game. */
    fun run(content: Content, store: Store, keys: List<String>, seed: Int, moves: String = ""): SnagRun {
        val all = all(content, store, keys); val earOnly = store.settings.noReading; val run = SnagRun(keys.mapNotNull { k -> all[k]?.let { k to { luck: Random -> it(luck, earOnly) } } }, Random(seed))
        moves.split(' ').filter { it.isNotEmpty() }.forEach { if (it == SnagRun.ON) run.goOn() else run.pick(it.toInt()) }; return run
    }

    /** Keeps the first answer about [step] at once, so that a game can be left at any time. */
    fun keep(store: Store, common: Map<String, Int>, words: Int, step: SnagStep, ok: Boolean) {
        store.snag(step.key, ok); val sure = if (step is SnagStep.Sound) 0.25f else 0.35f
        if (ok) Lexicon.followed(store, common, listOf(step.line), sure) else Lexicon.stopped(store, common, listOf(step.line), words, sure)
    }
}

/** One game. What is missed comes back a little later, in another way where there is one, and twice at most. */
class SnagRun(asks: List<Pair<String, (Random) -> SnagStep>>, private val luck: Random) {
    private val asks = asks.toMap(); private val queue = ArrayDeque(this.asks.keys.toList())
    private val back = mutableMapOf<String, Int>(); private val rightly = mutableListOf<SnagStep>(); private val wrongly = mutableListOf<SnagStep>()
    /** How many different things are asked. */
    val size = this.asks.size
    /** What is asked now, or null at the end. */
    var step: SnagStep? = ask(); private set
    /** What was chosen, until it goes on. */
    var picked: Int? = null; private set
    /** Whether the last move was the first answer about its step. */
    var fresh = false; private set
    val right: List<SnagStep> get() = rightly
    val missed: List<SnagStep> get() = wrongly
    /** From 0 to 1. */
    val progress get() = if (size == 0) 1f else 1 - queue.toSet().size / size.toFloat()

    fun pick(n: Int) {
        fresh = false; val s = step ?: return; if (picked != null) return; picked = n; val ok = n == s.answer
        if ((rightly + wrongly).none { it.key == s.key }) { fresh = true; (if (ok) rightly else wrongly) += s }
        val times = back[s.key] ?: 0; if (!ok && times < BACK) { back[s.key] = times + 1; queue.add(minOf(queue.size, 1 + LATER), s.key) }
    }
    fun goOn() { fresh = false; if (picked == null) return; queue.removeFirst(); picked = null; step = ask() }
    private fun ask() = queue.firstOrNull()?.let { asks.getValue(it)(luck) }

    companion object {
        private const val BACK = 2
        private const val LATER = 3
        const val ON = "+"
    }
}
