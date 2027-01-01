package app.guftagu

import kotlin.random.Random

enum class ActKind { FEELING, TASTE, SMALL, BIG }

/** Something to act out. What is said of it depends on who acts, and on whether that is a man or a woman. */
data class ActCard(val picture: String, val kind: ActKind, private val watcher: Line, private val actor: Line) {
    /** What the one who watches says: "You're coughing." */
    fun you(feminine: Boolean) = watcher.forSpeaker(feminine)
    /** What the one who acts would say: "I'm coughing." */
    fun me(feminine: Boolean) = actor.forSpeaker(feminine)
}

/** How a card went, and the points both of them get for it. */
enum class Guess(val points: Int) { MISSED(0), PROP(1), PLAIN(2) }

/**
 * "Act it out": charades for a learner and a guide with one phone (docs/spec/phase-1.md, P1-26). One of them sees a card and acts it, and the other says what is happening.
 * The texts are in core/src/texts/acting.txt, and no native speaker has checked them yet.
 */
object Acting {
    const val TEXTS = "acting.txt"
    const val KEY = "acting"
    /** The packs that teach the words of these cards by ear. */
    val PACKS = listOf("feelings", "tastes", "small", "moving", "doing")
    private val file by lazy { HeldTexts(TEXTS) }

    val cards: List<ActCard> by lazy {
        val you = file.of("you").associateBy { it[0] }; val me = file.of("me").associateBy { it[0] }
        file.of("cards").map { c ->
            val words = c.line(3)
            fun put(frame: List<String>, whose: String): Line { val f = frame.line(1); return Line(f.ur.replace("@", words.ur), f.hi.replace("@", words.hi), f.ro.replace("@", words.ro), f.en.replace("@", words.en.replace("@", whose))) }
            ActCard(c[0], ActKind.valueOf(c[1].uppercase()), put(you.getValue(c[2]), "your"), put(me.getValue(c[2]), "my"))
        }
    }
    /** What the watcher is asked. */
    val asked by lazy { file.of("ask").single().line(1) }
    /** What the guide reads, in their own script: "look", "show", "hide" and "how". */
    fun guide(id: String) = file.of("guide").first { it[0] == id }.line(1)
}

/** Where a turn is: the phone goes to whoever acts, they look at the card, they act, and then both see what it was. */
enum class ActStep { PASS, CARD, ACT, AFTER }

/**
 * One game: the two of them take turns, the guide first. What the learner has [met] is for the guide to act, so that the learner has the words to say.
 * What is new to the learner goes to the learner to act, so that they hear the guide say it first. Each of them gets a feeling, a taste and a small action.
 * The same [seed], [met] and moves always give the same game.
 */
class ActGame(seed: Int, met: Set<String>) {
    /** The cards in the order in which they are acted, the guide's and the learner's in turn. */
    val cards: List<ActCard>
    init {
        val luck = Random(seed); val left = Acting.cards.shuffled(luck).toMutableList()
        fun hand(known: Boolean): List<ActCard> {
            fun draw(from: (ActCard) -> Boolean) = (left.firstOrNull { from(it) && (it.picture in met) == known } ?: left.first(from)).also { left -= it }
            return (listOf(ActKind.FEELING, ActKind.TASTE, ActKind.SMALL).map { k -> draw { it.kind == k } } + List(EACH - 3) { draw { c -> c.kind == ActKind.BIG || c.kind == ActKind.SMALL } }).shuffled(luck)
        }
        val guide = hand(known = true); val learner = hand(known = false)
        cards = guide.zip(learner).flatMap { it.toList() }
    }
    val guesses = mutableListOf<Guess>()
    var step = ActStep.PASS; private set
    /** Which card it is, from 0. */
    val turn get() = if (step == ActStep.AFTER) guesses.size - 1 else guesses.size
    val over get() = turn == cards.size
    /** The card now, or null at the end. */
    val card get() = cards.getOrNull(turn)
    val learnerActs get() = acts(turn)
    private fun acts(turn: Int) = turn % 2 == 1
    val guess get() = if (step == ActStep.AFTER) guesses.last() else null
    val points get() = guesses.sumOf { it.points }
    val most get() = cards.size * Guess.PLAIN.points
    val progress get() = guesses.size / cards.size.toFloat()
    /** The cards that weren't guessed, and whether the learner acted them. */
    val missed get() = guesses.indices.filter { guesses[it] == Guess.MISSED }.map { cards[it] to acts(it) }

    /** Goes on: to the card, to the acting, and after the answer to the next card. */
    fun goOn() { if (!over) step = when (step) { ActStep.PASS -> ActStep.CARD; ActStep.CARD -> ActStep.ACT; ActStep.ACT -> ActStep.ACT; ActStep.AFTER -> ActStep.PASS } }
    /** The one who acts looks at the card once more. */
    fun again() { if (step == ActStep.ACT) step = ActStep.CARD }
    fun settle(guess: Guess) { if (step == ActStep.ACT) { guesses += guess; step = ActStep.AFTER } }

    /** What the learner said themselves counts for the words they know, and what they couldn't say counts against them. */
    fun keep(store: Store, common: Map<String, Int>, words: Int, guideFeminine: Boolean) {
        guesses.forEachIndexed { n, g -> if (!acts(n)) listOf(cards[n].you(guideFeminine)).let { l -> if (g == Guess.MISSED) Lexicon.stopped(store, common, l, words, 0.35f) else Lexicon.followed(store, common, l, 0.35f) } }
        store.finish(Acting.KEY)
    }

    companion object {
        /** How many cards each of them acts. */
        const val EACH = 5
        /** [moves] has + to go on, c to look at the card again, and the points, 0 to 2, for how it went. */
        fun replay(seed: Int, met: Set<String>, moves: String) = ActGame(seed, met).also { g -> moves.forEach { when (it) { '+' -> g.goOn(); 'c' -> g.again(); else -> g.settle(Guess.entries[it.digitToInt()]) } } }
    }
}
