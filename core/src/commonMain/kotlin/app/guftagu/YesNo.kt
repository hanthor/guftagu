package app.guftagu

import kotlin.random.Random

/** Something said about the picture of [item]: that it is [about], which is the same thing when it's true. */
data class Claim(val item: PointItem, val about: PointItem, val say: Line) {
    val holds get() = item == about
    /** "Yes, this is a cat.", or "No, this is a dog." */
    val truth: Line get() { val l = item.name(); val en = if (l.en.startsWith("This ") || l.en.startsWith("These ") || l.en.startsWith("The ") || l.en.startsWith("They ")) l.en.replaceFirstChar { it.lowercase() } else l.en
        return if (holds) Line("ہاں، ${l.ur}", "हाँ, ${l.hi}", "haan, ${l.ro}", "Yes, $en") else Line("نہیں، ${l.ur}", "नहीं, ${l.hi}", "nahin, ${l.ro}", "No, $en") }
}

/** What can be said wrongly about a picture, as docs/spec/phase-1.md sets out under P1-10: only what is one thing away from the truth, and what nobody could defend. */
class YesNo(packs: List<PointPack>) {
    private val home = packs.flatMap { p -> p.items.map { it.picture to p } }.toMap()
    /** Packs where every name describes, such as "a blue cup" or "five eggs". A wrong name there changes one word. */
    private val describing = packs.filter { p -> p.items.all { !it.doing && ' ' in it.line.hi } }.toSet()

    /** Whether [b] can be said of the picture of [a] as something false, and is one thing away from what is true. */
    fun wrong(a: PointItem, b: PointItem): Boolean {
        // How somebody feels, or what something tastes like, says nothing about a picture of anything else: a boy who runs may be happy.
        if ((home[a.picture]?.id in MOODS || home[b.picture]?.id in MOODS) && home[a.picture] != home[b.picture]) return false
        if (home[a.picture]?.id in MOODS) return a.picture != b.picture && b.picture !in SEEN[a.picture].orEmpty()
        if (a.picture == b.picture || a.doing != b.doing || b.picture in GENERAL || b.picture in SEEN[a.picture].orEmpty()) return false
        val x = a.line.hi.split(' '); val y = b.line.hi.split(' ')
        if (a.doing) return when {
            // "The boy isn't eating" is true of a boy who runs, so it can only be said of one who eats.
            NOT in x || NOT in y -> x.told() == y.told()
            x[0] == y[0] -> true
            else -> x.drop(1).told() == y.drop(1).told()
        }
        val pack = home[a.picture]
        if (pack == null || pack != home[b.picture] || a.clashes(b)) return false
        if (pack !in describing) return true
        val p = x.told(); val q = y.told()
        // A number may be one word or two: forty rupees, a hundred and fifty rupees.
        if (p.size != q.size) return Numbers.of(a.picture) != null && Numbers.of(b.picture) != null &&
            p.asReversed().zip(q.asReversed()).takeWhile { (m, n) -> m == n }.size == minOf(p.size, q.size) - 1
        return p.zip(q).count { (m, n) -> m != n } == 1
    }

    /** What could be said wrongly of [item], out of what is [known]. */
    fun wrongs(item: PointItem, known: List<PointItem>) = known.filter { wrong(item, it) }
    /** The pictures there is something to say about, both true and false. */
    fun usable(known: List<PointItem>) = known.filter { a -> known.any { wrong(a, it) } }
    /** Whether [item] is a whole sentence, or a name with something to say about the thing. */
    fun rich(item: PointItem) = item.doing || home[item.picture] in describing

    companion object {
        const val KEY = "yesno"
        /** Fewer pictures than this, and there's nothing to play with. */
        const val FEWEST = 4
        private const val NOT = "नहीं"

        /** The words without what only agrees with others: neela and neeli, raha and rahi, hai and hain. */
        private fun List<String>.told() = filter { it != NOT && it != "है" && it != "हैं" }.map { it.trimEnd('ा', 'ी', 'े') }

        /** What fits so much that it is hardly ever false: a mango is fruit, and a boy who waves is standing. */
        private val GENERAL = setOf("people", "family", "food", "fruit", "clothes", "toys", "pot", "city", "blue_sky", "grass", "stand", "think")
        private val MOODS = setOf("feelings", "tastes")
        /** For a picture, what else is in it or could be said of it with some right. Nobody is asked about these. */
        private val SEEN: Map<String, Set<String>> = """
            people: man woman boy girl baby old_man old_woman
            boy: baby
            girl: baby
            cup: bowl tumbler
            tumbler: cup
            bowl: cup
            jug: kettle
            kettle: jug
            rolling_pin: griddle
            words: pen stories
            stories: words
            roof: wall window
            window: wall
            bazaar: mango apple onion potato
            fruit: orange lemon pomegranate guava
            nose: face eye mouth
            mouth: tooth tongue
            tongue: face mouth tooth eye ear hair
            hair: face
            face: eye ear nose mouth hair
            moustache: face eye ear nose mouth
            beard: face eye ear nose mouth moustache hair
            palm: finger thumb arm
            finger: palm thumb
            thumb: palm finger
            foot: leg
            knee: leg
            leg: knee foot
            arm: palm shoulder
            shoulder: arm
            family: mother father son daughter grandfather grandmother parents brothers sisters couple
            parents: mother father couple
            couple: mother father parents son daughter
            mother: daughter
            father: son
            grandfather: father son
            grandmother: mother daughter
            brothers: son father twins
            sisters: daughter mother twins
            twins: brothers son
            bride: daughter mother
            groom: son father
            wing: beak tail
            food: bread lentils samosa biryani meat yoghurt
            biryani: meat
            cake: sweets
            ice_cream: sweets
            biscuit: sweets
            honey: sweets
            shirt: kurta
            kurta: shirt
            sweater: shirt
            sari: dupatta
            clothes: shirt trousers
            pocket: handkerchief
            newspaper: paper
            needle: thread
            money: coin
            coin: money
            truck: wheel
            tractor: wheel
            motorbike: wheel
            ambulance: wheel truck
            rickshaw: wheel
            cart: wheel
            city: mosque fort temple street
            nature: river
            forest: tree leaf
            tree: leaf forest
            sea: lake
            lake: sea
            cloud: ice
            lightning: cloud
            blue_sky: cloud
            path: tree field
            field: path
            farmer: gardener labourer
            gardener: farmer labourer
            labourer: farmer
            bathroom: toilet
            toilet: bathroom
            courtyard: veranda
            veranda: courtyard
            bakery: sweet_shop
            sweet_shop: bakery
            electrician: mechanic plumber
            mechanic: electrician plumber
            plumber: electrician mechanic
            bat: ball
            toys: doll ball
            si_both_eat: si_boy_eat si_girl_eat
            si_boy_eat: sit play
            si_boy_drink: sit play
            write: sit
            run: play jump si_to_house si_from_house
            play: run jump si_to_house si_from_house
            jump: run play wave fall
            swim: play
            fall: jump
            climb: play
            wave: play si_to_house si_from_house
            push: play si_to_house si_from_house
            stand: play si_to_house si_from_house
            give: play si_to_house si_from_house
            drive: laugh listen carry
            listen: laugh
            cut: carry
            feel_happy: feel_surprised
            feel_sad: feel_worried feel_tired
            feel_angry: feel_worried
            feel_scared: feel_surprised feel_worried feel_cold
            feel_surprised: feel_scared feel_happy
            feel_tired: feel_sleepy feel_sad feel_hot
            feel_hungry: feel_sad
            feel_thirsty: feel_hot feel_tired
            feel_cold: feel_scared
            feel_hot: feel_thirsty feel_tired
            feel_sleepy: feel_tired feel_bored
            feel_worried: feel_sad feel_scared
            feel_shy: feel_happy
            feel_bored: feel_tired feel_sleepy feel_sad
            si_light_off: si_door_closed
            si_door_closed: si_light_off
        """.trimIndent().lines().associate { l -> l.substringBefore(':') to l.substringAfter(": ").split(' ').toSet() }
        /** Whether the name of [a] could be meant for the picture of [b] with some right, so that the two can't stand side by side when it is asked for. */
        fun fits(a: PointItem, b: PointItem) = a.picture in SEEN[b.picture].orEmpty() || a.picture in GENERAL && b.picture in SEEN[a.picture].orEmpty()
        /** Every picture the two lists above name, for a test that each is still there. */
        internal val NAMED get() = GENERAL + SEEN.keys + SEEN.values.flatten()

        /** The pictures the learner knows that have a name in pointing.txt, wherever they were met. */
        fun known(content: Content, store: Store): List<PointItem> { val met = PictureBook.items(content, store).map { it.picture }.toSet(); return content.pointing.flatMap { it.items }.filter { it.picture in met } }

        /** How many pictures there should be before the day suggests it: about three packs. */
        private const val ENOUGH = 20
        /** It joins the day once enough pictures are known, and again after three days. */
        fun due(content: Content, store: Store, today: Long) = known(content, store).size >= ENOUGH && store.finished[KEY].let { it == null || today - it >= 3 }
    }
}

/**
 * One round of true and false, about pictures the learner knows. A sentence is heard, and the answer is yes or no. Whoever gets one wrong hears how it is, and the picture
 * comes back later with something else said about it. The same [seed] and answers always give the same round, so a page can be closed and opened again.
 */
class YesNoRun(private val rules: YesNo, private val known: List<PointItem>, seed: Int) {
    private val luck = Random(seed)
    private val queue = ArrayDeque<Claim>()
    private val again = mutableSetOf<PointItem>()
    private val rightly = mutableListOf<Claim>()
    private val wrongly = mutableListOf<Claim>()
    private var way = luck.nextInt(WAYS)
    private var asked = 0

    /** What the round is about, in the order in which it comes. */
    val items: List<PointItem>
    init {
        val from = rules.usable(known).shuffled(luck)
        // Up to half are whole sentences or describe something, since those show best that all of it was understood.
        val rich = from.filter(rules::rich).take(MANY / 2)
        items = if (from.size < YesNo.FEWEST) emptyList() else (rich + (from - rich.toSet())).take(MANY).shuffled(luck)
        // About half are true, and not always the same number, so that nobody can count to the answer.
        val trues = items.size / 2 + luck.nextInt(-1, 2)
        var holds: List<Boolean>; do holds = items.indices.map { it < trues }.shuffled(luck) while (holds.windowed(4).any { it.distinct().size == 1 })
        items.zip(holds) { i, h -> queue += claim(i, h) }
    }
    val total = items.size

    /** What is being said, or null at the end. */
    val step get() = queue.firstOrNull()
    /** Whether the last answer was wrong, and the truth is being told. */
    var telling = false; private set
    /** How many were understood the first time. */
    val right get() = rightly.size
    /** From 0 to 1. */
    val progress get() = if (step == null) 1f else asked / (asked + queue.size).toFloat()

    private fun claim(i: PointItem, holds: Boolean): Claim {
        val about = if (holds) i else rules.wrongs(i, known).let { w -> val near = w.maxOf(i::near); w.filter { it.near(i) == near }.random(luck) }
        return Claim(i, about, about.claim(way++))
    }

    /** Takes in an answer, and says whether it was right. */
    fun answer(yes: Boolean): Boolean {
        val c = step ?: return false; if (telling) return false
        val ok = yes == c.holds; val first = c.item !in again
        if (first) (if (ok) rightly else wrongly) += c
        if (!ok) { telling = true; return false }
        next(); return true
    }
    /** Goes on once the truth has been told. */
    fun goOn() {
        if (!telling) return
        val c = queue.first(); telling = false
        // It comes back once, after a few others, and is as likely to be true as false.
        if (again.add(c.item)) queue.add(minOf(queue.size, 1 + LATER), claim(c.item, luck.nextBoolean()))
        next()
    }
    private fun next() { queue.removeFirst(); asked++ }

    /** Tells [store] which sentences were understood. */
    fun keep(store: Store, common: Map<String, Int>, words: Int) {
        rightly.forEach { Lexicon.followed(store, common, listOf(it.about.line), 0.35f) }
        wrongly.forEach { Lexicon.stopped(store, common, listOf(it.about.line), words, 0.35f) }
        store.hear((rightly + wrongly).map { it.item.picture })
        store.finish(YesNo.KEY)
    }

    companion object {
        /** Sentences in a round. */
        const val MANY = 10
        private const val LATER = 3
        private const val WAYS = 3

        /** [answers] has y for yes, n for no, and + to go on. */
        fun replay(rules: YesNo, known: List<PointItem>, seed: Int, answers: String) = YesNoRun(rules, known, seed).also { r -> answers.forEach { if (it == '+') r.goOn() else r.answer(it == 'y') } }
    }
}
