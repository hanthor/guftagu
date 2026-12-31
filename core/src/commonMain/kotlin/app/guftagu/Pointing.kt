package app.guftagu

import kotlin.random.Random

/** The numbers, as numbers.txt has them, and the numbers at the end of pictures' names. */
object Numbers {
    private val RANGE = Regex("(.*_)(\\d+)\\.\\.(\\d+)")
    fun read(text: String): Map<Int, Line> = text.lines().filter { '|' in it && !it.startsWith("//") }.associate { val c = Content.cells(it); c[0].toInt() to Line(c[1], c[2], c[3], c[4]) }
    /** "number_21..29" is nine names, and any other is itself. */
    fun each(name: String): List<String> = RANGE.matchEntire(name)?.destructured?.let { (start, from, to) -> (from.toInt()..to.toInt()).map { "$start$it" } } ?: listOf(name)
    /** 40 for "chai_40", or null for a name without a number. */
    fun of(name: String): Int? = name.substringAfterLast('_', "").toIntOrNull()
}

/** A picture and its name. [many] when speakers use the plural for it: ye chaawal hain. With [doing], [line] is a whole sentence instead of a name: larka daur raha hai.
 * [own] is for what isn't talked about as pictures are, such as a day: two lines that name it, then [WAYS] that ask for it. */
data class PointItem(val picture: String, val line: Line, val many: Boolean = false, val doing: Boolean = false, val own: List<Line>? = null) {
    private fun say(ur: String, hi: String, ro: String, en: String): Line {
        val the = "the " + line.en.removePrefix("a ").removePrefix("an ").removePrefix("the ")
        return Line(ur.replace("@", line.ur).replace("#", if (many) "ہیں" else "ہے"), hi.replace("@", line.hi).replace("#", if (many) "हैं" else "है"),
            ro.replace("@", line.ro).replace("#", if (many) "hain" else "hai"), en.replace("@", the).replace("#", if (manyInEnglish) "are" else "is"))
    }
    /** English counts some things differently: chashma is one, glasses are several. */
    private val manyInEnglish get() = !line.en.startsWith("a ") && !line.en.startsWith("an ") && (line.en.endsWith("s") && !line.en.endsWith("ss") || line.en == "people")
    /** What is said around a whole sentence. */
    private fun around(ur: String, hi: String, ro: String, en: String) = Line(ur.replace("@", line.ur), hi.replace("@", line.hi), ro.replace("@", line.ro), en.replace("@", line.en).replaceFirstChar { it.uppercase() })
    /** "This is a cup." [turn] changes the wording from one time to the next. */
    fun name(turn: Int = 0): Line {
        if (own != null) return own[turn % 2]
        if (doing) return if (turn % 2 == 0) around("@۔", "@।", "@.", "@.") else around("دیکھیے، @۔", "देखिए, @।", "dekhiye, @.", "Look, @.")
        val hi = if (many) "ये" else "यह"; val ro = if (many) "ye" else "yeh"; val en = (if (manyInEnglish) "These are " else "This is ") + line.en
        return if (turn % 2 == 0) say("یہ @ #۔", "$hi @ #।", "$ro @ #.", "$en.") else say("دیکھیے، یہ @ #۔", "देखिए, $hi @ #।", "dekhiye, $ro @ #.", "Look, ${en.replaceFirstChar { it.lowercase() }}.")
    }
    /** "Where is the cup?" None of the ways to ask needs a different form of the noun, so that each fits every word. */
    fun ask(turn: Int = 0): Line = if (own != null) own[2 + turn % WAYS] else if (doing) when (turn % WAYS) {
        0 -> around("کس تصویر میں @؟", "किस तस्वीर में @?", "kis tasveer mein @?", "Which is the picture where @?")
        1 -> around("وہ تصویر دکھائیے جس میں @۔", "वह तस्वीर दिखाइए जिसमें @।", "vo tasveer dikhaaiye jis mein @.", "Show me the picture where @.")
        2 -> around("@۔ یہ کون سی تصویر ہے؟", "@। यह कौन-सी तस्वीर है?", "@. yeh kaun si tasveer hai?", "@. Which picture is it?")
        else -> around("اب وہ تصویر ڈھونڈیے جس میں @۔", "अब वह तस्वीर ढूँढिए जिसमें @।", "ab vo tasveer dhoondiye jis mein @.", "Now find the picture where @.")
    } else when (turn % WAYS) {
        0 -> say("@ کہاں #؟", "@ कहाँ #?", "@ kahaan #?", "Where # @?")
        1 -> say("@ دکھائیے۔", "@ दिखाइए।", "@ dikhaaiye.", "Show me @.")
        2 -> say("کس تصویر میں @ #؟", "किस तस्वीर में @ #?", "kis tasveer mein @ #?", "Which picture has @?")
        else -> say("اب @ ڈھونڈیے۔", "अब @ ढूँढिए।", "ab @ dhoondiye.", "Now find @.")
    }
    /** "What is this?", or for people, "Who is this?" */
    fun what(turn: Int = 0, who: Boolean = false): Line {
        val hi = if (many) "ये" else "यह"; val ro = if (many) "ye" else "yeh"; val en = (if (who) "who " else "what ") + if (manyInEnglish) "are these?" else "is this?"
        fun q(ur: String, h: String, r: String, e: String) = say("${ur}یہ ${if (who) "کون" else "کیا"} #؟", "$h$hi ${if (who) "कौन" else "क्या"} #?", "$r$ro ${if (who) "kaun" else "kya"} #?", (e + en).replaceFirstChar { it.uppercase() })
        return when (turn % WAYS) {
            0 -> q("", "", "", "")
            1 -> q("دیکھیے، ", "देखिए, ", "dekhiye, ", "Look, ")
            2 -> q("بتائیے، ", "बताइए, ", "bataaiye, ", "Tell me, ")
            else -> q("اچھا، ", "अच्छा, ", "achchha, ", "Okay, ")
        }
    }
    /** Something to answer with yes or no: "This is a cup.", "Is this a cup?", "Look, this is a cup." What isn't happening is only ever stated, since yes and no are muddling after such a question. */
    fun claim(turn: Int = 0): Line = when (turn % 3) {
        1 -> if (!doing) { val hi = if (many) "ये" else "यह"; val ro = if (many) "ye" else "yeh"
            say("کیا یہ @ #؟", "क्या $hi @ #?", "kya $ro @ #?", (if (manyInEnglish) "Are these " else "Is this ") + line.en + "?")
        } else if ("नहीं" in line.hi) name(0) else around("کیا @؟", "क्या @?", "kya @?", ASKED.matchEntire(line.en)!!.destructured.let { (who, be, what) -> "$be $who $what?" })
        2 -> name(1)
        else -> name(0)
    }
    private val words by lazy { line.hi.split(' ').toSet() }
    /** Whether one name fits both pictures: a big red ball is a red ball too, so nobody could say which is meant. */
    fun clashes(o: PointItem) = own == null && (words.containsAll(o.words) || o.words.containsAll(words))
    /** How easily one is taken for the other: by the words both names have, or for two numbers by the digits they share. */
    fun near(o: PointItem): Int {
        val a = Numbers.of(picture); val b = Numbers.of(o.picture)
        return words.count { it in o.words } + if (a == null || b == null) 0 else (if (a / 10 == b / 10) 1 else 0) + if (a % 10 == b % 10) 1 else 0
    }
    companion object {
        const val WAYS = 4
        /** "The boy | is | eating." */
        private val ASKED = Regex("(the \\w+|they) (is|are) (.+)")
    }
}

/** What to do now: tap the picture being [naming] named, or find the one asked for among [board]. */
data class PointStep(val item: PointItem, val naming: Boolean, val say: Line, val board: List<PointItem>)

/**
 * One session of pointing at pictures by ear, as docs/spec/phase-1.md sets out under P1-02. It starts with two pictures. Another joins only once the newest has been found
 * and nothing is left that was missed. The newest and the missed ones are asked for most. Two misses in a row bring the choice down to two pictures.
 * The same [seed] and taps always give the same session, so a page can be closed and opened again.
 */
class PointRun(val order: List<PointItem>, seed: Int) {
    private val luck = Random(seed)
    /** How many pictures are in play, and how often the newest has been asked for since it joined. */
    var open = 1; private set
    private var sinceJoined = 0
    private var newestFound = false
    private val finds = mutableMapOf<PointItem, Int>()
    private val toRepeat = mutableListOf<PointItem>()
    private val everMissed = mutableSetOf<PointItem>()
    private var asked = 0
    private var last: PointItem? = null
    private var twice = false
    private var misses = 0
    /** How many more questions are asked with only two pictures to choose from. */
    private var eased = 0

    private val tired get() = asked >= order.size * MOST

    /** Null once everything has been found. */
    var step: PointStep? = named(order.first(), listOf(order.first())); private set

    val known get() = order.filter { it !in everMissed && it in finds }
    val missed get() = order.filter { it in everMissed }
    /** From 0 to 1. */
    val progress get() = if (step == null) 1f else (open - 1f + minOf(sinceJoined, EACH) / (EACH + 1f)) / order.size

    private fun named(i: PointItem, board: List<PointItem>) = PointStep(i, true, i.name(luck.nextInt(2)), board)

    /** Takes in a tap on [picture], and says whether it was the right one. While a picture is being named, only that one does anything. */
    fun tap(picture: String): Boolean {
        val s = step ?: return false
        val right = s.item.picture == picture
        if (s.naming) { if (right) step = if (open < 2) join() else if (tired) null else ask(); return right }
        if (s.board.none { it.picture == picture }) return false
        sinceJoined++; asked++
        if (!right) {
            everMissed += s.item; if (s.item !in toRepeat) toRepeat += s.item
            if (++misses >= 2) eased = 2
            // The right one is shown and named, and then the asking goes on.
            step = PointStep(s.item, true, s.item.name(1), s.board)
            return false
        }
        misses = 0; if (eased > 0) eased--
        finds[s.item] = (finds[s.item] ?: 0) + 1; toRepeat -= s.item
        if (s.item == order[open - 1]) newestFound = true
        val settled = newestFound && toRepeat.isEmpty() && eased == 0 && sinceJoined >= EACH
        step = when {
            tired -> null
            settled && open < order.size -> join()
            settled && order.all { (finds[it] ?: 0) >= 2 } -> null
            else -> ask()
        }
        return true
    }

    private fun join(): PointStep {
        open++; sinceJoined = 0; newestFound = false
        val new = order[open - 1]
        return named(new, (others(new, WIDEST - 1) + new).shuffled(luck))
    }

    /** Others to choose from. The two most like it are always there, such as the small red ball and the big blue one for the big red one, so that every word counts. */
    private fun others(than: PointItem, most: Int): List<PointItem> {
        val from = order.take(open).filter { it != than }.shuffled(luck)
        val near = if (most <= LIKE) emptyList() else from.filter { it.near(than) > 0 && !it.clashes(than) }.sortedByDescending { it.near(than) }.take(LIKE)
        // No two that one name fits. With nothing else to choose from, there still has to be a choice.
        return (near + (from - near.toSet())).fold(emptyList<PointItem>()) { l, i -> if (l.size == most || i.clashes(than)) l else l + i }.ifEmpty { from.take(1) }
    }

    private fun ask(): PointStep {
        val inPlay = order.take(open); val newest = inPlay.last()
        // Once all are in, those found least come round again.
        fun weight(i: PointItem) = when {
            i == newest && !newestFound || i in toRepeat -> 4
            i == newest || (finds[i] ?: 0) < 2 -> 2
            else -> 1
        }
        val from = inPlay.filter { !(it == last && twice) }
        val i = if (!newestFound && sinceJoined >= 2 && newest in from) newest else {
            var at = luck.nextInt(from.sumOf(::weight)); from.first { at -= weight(it); at < 0 }
        }
        twice = i == last; last = i
        val board = (others(i, if (eased > 0) 1 else WIDEST - 1) + i).shuffled(luck)
        return PointStep(i, false, i.ask(luck.nextInt(PointItem.WAYS)), board)
    }

    companion object {
        /** The most pictures on the screen at once. */
        const val WIDEST = 6
        /** How many of them are the ones most like the one asked for. */
        private const val LIKE = 2
        /** Questions before another picture may join. */
        private const val EACH = 3
        /** Questions for each picture, after which the session ends however it went. */
        private const val MOST = 7

        fun replay(order: List<PointItem>, seed: Int, taps: List<String>) = PointRun(order, seed).also { r -> taps.forEach { r.tap(it) } }
    }
}

/** Pictures on one subject, in the order in which they're met. */
data class PointPack(val id: String, val title: String, val sub: String, val items: List<PointItem>) {
    val key get() = "$KIND:$id"
    val cover get() = items.first().picture

    /** This pack's pictures, with two from the packs already [done] mixed in once a few are known. A plain ball would never come with the coloured ones: its name fits them all. */
    fun order(done: List<PointPack>, seed: Int): List<PointItem> {
        val old = done.filter { it.id != id }.flatMap { it.items }.filter { o -> items.none { it.picture == o.picture || it.clashes(o) } }.shuffled(Random(seed)).take(2)
        return items.toMutableList().apply { old.forEachIndexed { n, o -> add(minOf(3 + 2 * n, size), o) } }
    }

    fun keep(store: Store, common: Map<String, Int>, words: Int, known: List<PointItem>, missed: List<PointItem>) {
        known.forEach { Lexicon.followed(store, common, listOf(it.line), 0.35f) }
        missed.forEach { Lexicon.stopped(store, common, listOf(it.line), words, 0.35f) }
        store.finish(key)
    }

    companion object {
        const val KIND = "point"
        /** The page of every picture met so far; see [PictureBook]. */
        const val BOOK = "pointed"

        /** The top of pointing.txt says how it is written. */
        fun readAll(text: String, numbers: Map<Int, Line> = emptyMap()): List<PointPack> = Content.blocks(text.lines().filter { !it.startsWith("//") }.joinToString("\n")).map { (h, body) ->
            PointPack(h[0], h[1], h[2], body.filter { it.startsWith('=') }.flatMap { raw ->
                val p = Content.cells(raw.drop(1))
                Numbers.each(p[0]).map { pic ->
                    val n = if (p.drop(1).any { '@' in it }) requireNotNull(numbers[Numbers.of(pic)]) { "numbers.txt has no number for $pic" } else null
                    fun cell(i: Int, said: String?) = if (said == null) p[i] else p[i].replace("@", said)
                    PointItem(pic, Line(cell(1, n?.ur), cell(2, n?.hi), cell(3, n?.ro), cell(4, n?.en)), p.getOrNull(5) == "many", p.getOrNull(5) == "doing")
                }
            })
        }

        fun done(packs: List<PointPack>, store: Store) = packs.filter { it.key in store.finished }
        /** What to do next: the first pack not done yet, or else the one done longest ago, if that is three days or more. */
        fun next(packs: List<PointPack>, store: Store, today: Long, skip: (String) -> Boolean = { false }): PointPack? = packs.filter { !skip(it.key) }.let { p ->
            p.firstOrNull { it.key !in store.finished } ?: p.filter { today - store.finished.getValue(it.key) >= 3 }.minByOrNull { store.finished.getValue(it.key) }
        }
    }
}
