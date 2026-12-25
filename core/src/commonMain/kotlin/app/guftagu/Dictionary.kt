package app.guftagu

import kotlin.math.ln

/** One meaning, in English. [label] says if it is rude, old, bookish and so on, or is empty. */
data class Sense(val text: String, val label: String) {
    val rude get() = label in Dictionary.RUDE
    /** With its label, as shown. */
    val shown get() = text + (NAMES[label]?.let { " ($it)" } ?: "")
    private companion object { val NAMES = mapOf("vulgar" to "vulgar", "slur" to "a slur", "insult" to "an insult", "old" to "old", "rare" to "rare", "slang" to "slang", "bookish" to "bookish", "casual" to "casual", "local" to "in some places", "image" to "not literally", "polite" to "polite") }
}

/** What a word is as one part of speech. [kind] is Wiktionary's, shortened; [gender] is m, f, mf or empty. [hi] and [ur] are its other forms, the ones met most first. */
class Part(val kind: String, val gender: String, val senses: List<Sense>, val hi: List<String>, val ur: List<String>) {
    /** The part of speech in plain words. */
    val called get() = when (kind) {
        "n" -> when (gender) { "m" -> "Noun, masculine"; "f" -> "Noun, feminine"; "mf" -> "Noun, masculine or feminine"; else -> "Noun" }
        "v" -> "Verb"; "adj" -> "Adjective"; "adv" -> "Adverb"; "pron" -> "Pronoun"; "post" -> "Comes after a noun"; "conj" -> "Joining word"; "num" -> "Number"
        "intj" -> "Exclamation"; "name" -> "Name"; "phrase" -> "Set phrase"; "suf" -> "Word ending"; "loan" -> "English word"; else -> "Small word"
    }
    /** Up to six other forms in Devanagari, leaving out spellings that only lack a dot. */
    fun shown(head: Line): List<String> {
        val best = LinkedHashMap<String, String>(); val own = Dictionary.hiKey(head.hi).replace("़", "")
        for (f in hi) { val b = f.replace("़", ""); if (b != own && (best[b]?.count { it == '़' } ?: -1) < f.count { it == '़' }) best[b] = f }
        return best.values.take(6)
    }
}

/** A headword. [rank] is its place by how often it is said in the recordings. [same] and [near] are the headwords, in Devanagari or else in the first script, of words that mean the same or are related. [ours] is an entry nobody has checked. */
class Headword(val rank: Int, val line: Line, val parts: List<Part>, val same: List<String>, val near: List<String>, val ours: Boolean, twin: Int = 0) {
    /** Its name among the words looked up. [twin] counts the headwords before it that are written the same. */
    val id = "${line.ur}|${line.hi}" + if (twin > 0) "|$twin" else ""
    override fun equals(other: Any?) = other is Headword && other.rank == rank && other.id == id
    override fun hashCode() = rank
}

/** A headword and which of its [parts][Headword.parts] a spelling belongs to. */
data class Found(val head: Headword, val at: Int) {
    val part get() = head.parts[at]
    /** Every part of speech, the one meant first. */
    val parts get() = listOf(part) + (head.parts - part)
}

/** A search result. [gloss] is the English meaning that was asked for, if it was found by that. [sure] says that it's the very word typed, and not only one that begins or sounds like it. */
data class Hit(val found: Found, val gloss: String?, val sure: Boolean = true)

/** The dictionary: assets/dictionary/words.tsv, made from Wiktionary by tools/library/dictionary.py, which finds words in the same way. */
class Dictionary(file: String, twinsFile: String = "") {
    val heads: List<Headword>
    val twins: Twins
    /** Spelling to headwords: rank * 32 + part * 2, and 1 more unless the spelling belongs first to that word. */
    private val hi = HashMap<String, IntArray>(80_000); private val ur = HashMap<String, IntArray>(60_000); private val bare = HashMap<String, IntArray>()
    private val named = HashMap<String, Int>()

    init {
        fun HashMap<String, IntArray>.put(k: String, code: Int) { if (k.isNotEmpty()) this[k] = this[k]?.plus(code) ?: intArrayOf(code) }
        val out = ArrayList<Headword>(13_000); val twinCounts = HashMap<String, Int>()
        fun HashMap<String, Int>.merge(k: String) = (this[k] ?: -1).plus(1).also { this[k] = it }
        // Urdu's file is made with its forms spelled one way already. Bengali's is written by hand.
        fun spelled(s: String) = if (s.any(Bengali::has)) urKey(s) else s
        file.lineSequence().filter { it.isNotEmpty() && it[0] != '#' }.forEach { l ->
            val c = l.split('\t'); val rank = out.size
            var ours = false
            val parts = c[3].split('|').mapIndexed { i, p ->
                val (what, his, urs) = p.split('~'); val cells = what.split('#')
                if (cells[0][0] == '*') ours = true
                val code = rank * 32 + minOf(i, 15) * 2
                fun forms(s: String) = if (s.isEmpty()) emptyList() else s.split(' ')
                fun hindi(k: String, first: Boolean) { val n = code + if (first) 0 else 1; hi.put(k, n); if ('़' in k) bare.put(k.replace("़", ""), n) }
                hindi(hiKey(c[1]), false); forms(his).forEach { hindi(it.removePrefix("!"), it[0] == '!') }
                val others = forms(urs).map(::spelled).filter { it.isNotEmpty() }
                // Without Devanagari to settle it, a spelling belongs first to the headword written so, before any word it is a form of.
                ur.put(urKey(c[0]), code + if (c[1].isEmpty()) 0 else 1); others.forEach { ur.put(it, code + 1) }
                Part(cells[0].removePrefix("*").substringBefore(' '), cells[0].substringAfter(' ', ""), cells.drop(1).map { s -> if (s.startsWith('[')) Sense(s.substringAfter(']'), s.substring(1, s.indexOf(']'))) else Sense(s, "") },
                    forms(his).map { it.removePrefix("!") }, others)
            }
            fun list(s: String) = if (s.isEmpty()) emptyList() else s.split(',').map(::spelled)
            named.getOrPut(c[1].ifEmpty { spelled(c[0]) }) { rank }
            out += Headword(rank, Line(c[0], c[1], c[2].ifEmpty { Roman.of(c[1]) }, ""), parts, list(c[4]), list(c[5]), ours, twinCounts.merge(c[0] + "|" + c[1]))
        }
        heads = out
        twins = Twins.read(twinsFile, heads, named)
    }

    private fun at(code: Int) = Found(heads[code / 32], code % 32 / 2)
    private fun first(codes: List<Int>) = codes.minWithOrNull(compareBy({ it % 2 }, { it }))
    private fun hindi(k: String): List<Int> = hi[k]?.asList() ?: k.replace("़", "").let { b -> hi[b]?.asList().orEmpty() + bare[b]?.asList().orEmpty() }

    /** The headword that a word heard or read belongs to. The two scripts together settle most spellings that several words share. */
    fun find(word: Line): Found? = find(urKey(word.ur), hiKey(word.hi))
    private fun find(u: String, h: String): Found? {
        val a = hindi(h); val b = ur[u]?.asList().orEmpty(); val both = b.map { it / 2 }.toSet()
        val got = a.filter { it % 2 == 0 }.minOrNull() ?: first(a.filter { it / 2 in both }) ?: first(a.ifEmpty { b })
        if (got != null) return at(got)
        // Urdu writes the postposition or the ending apart: آپ کو, کریں گے.
        // Bengali may have no Devanagari beside it, and is then looked up alone.
        return if ((' ' in u || ' ' in h) && u.isNotEmpty() && (h.isNotEmpty() || u.any(Bengali::has))) find(u.substringBefore(' '), h.substringBefore(' ')) else null
    }
    /** The headword with this [id][Headword.id]. */
    fun named(id: String) = heads.getOrNull(named[id.split('|').let { p -> p.getOrNull(1)?.ifEmpty { urKey(p[0]) } }] ?: -1)?.takeIf { it.id == id } ?: heads.find { it.id == id }
    fun same(h: Headword) = h.same.mapNotNull { named[it]?.let(heads::get) }.filter { it != h }
    fun near(h: Headword) = h.near.mapNotNull { named[it]?.let(heads::get) }.filter { it != h }
    /** Words for the same thing that a learner is likelier to know: said more often, or among the few thousand said most. */
    fun simpler(h: Headword) = same(h).filter { it.rank < maxOf(h.rank, EVERYDAY) }.take(3)
    /** Register stop (0 pure Hindi .. 4 literary Urdu) of [h], if indexed in twins.tsv. */
    fun register(h: Headword): Int? = twins.register(h)
    /** Cross-register Hindi–Urdu spectrum twins of [h], ordered toward [spectrum] (0..4). */
    fun twinsOf(h: Headword, spectrum: Int = 2, limit: Int = 6): List<Twin> = twins.of(h, spectrum, limit)

    /** Every spelling of [f]'s word, to look for it in what people say. */
    fun forms(f: Found): Forms = f.part.let { p -> Forms((p.ur + urKey(f.head.line.ur)).toSet(), (p.hi + hiKey(f.head.line.hi)).filter { it.isNotEmpty() }.toSet()) }

    // ---- Search. Everything that can be worked out beforehand is, so that each letter typed only looks things up.
    private class Key(val sound: String, val bones: String, val glosses: List<List<String>>) { val open = open(sound) }
    /** Spellings in order, each with its codes, or a headword's rank. */
    private class Sorted(all: List<Pair<String, Int>>) {
        private val list = all.sortedBy { it.first }
        fun from(k: String): Sequence<Pair<String, Int>> { var a = 0; var b = list.size; while (a < b) { val m = (a + b) / 2; if (list[m].first < k) a = m + 1 else b = m }
            return generateSequence(a) { it + 1 }.takeWhile { it < list.size && list[it].first.startsWith(k) }.map { list[it] } }
    }
    private val keys by lazy { heads.map { h -> val s = fold(h.line.ro); Key(s, bones(s), h.parts.flatMap { p -> p.senses.map { g -> if (g.rude) emptyList() else pieces(g.text) } }) } }
    private val sounds by lazy { heads.indices.groupBy { keys[it].sound.firstOrNull() } }
    private val said by lazy { HashMap<String, MutableList<Int>>().also { m -> heads.forEach { h -> h.parts.flatMap { it.hi }.mapTo(HashSet()) { fold(Roman.of(it)) }.forEach { m.getOrPut(it) { mutableListOf() } += h.rank } } } }
    /** The words of the English meanings. */
    private val english by lazy { Sorted(heads.flatMap { h -> keys[h.rank].glosses.flatMapTo(HashSet()) { ps -> ps.flatMap { LATIN.findAll(it).map { w -> w.value } } }.map { it to h.rank } }) }
    private val urHeads by lazy { Sorted(heads.map { urKey(it.line.ur) to it.rank }) }; private val hiHeads by lazy { Sorted(heads.map { hiKey(it.line.hi).replace("़", "") to it.rank }) }
    private val urForms by lazy { Sorted(ur.flatMap { (w, c) -> c.map { w to it } }) }; private val hiForms by lazy { Sorted(hi.flatMap { (w, c) -> c.map { w to it } }) }
    /** Works out beforehand what the first search needs, which takes a moment. */
    fun ready() { search("ab"); search("اب"); search("अब") }

    /** Words for what the learner typed so far, in either script, in roman however they spell it, or in English. The likeliest first. */
    fun search(typed: String, most: Int = 30): List<Hit> {
        val q = typed.trim()
        if (q.isEmpty()) return emptyList()
        val out = HashMap<Int, Pair<Double, Hit>>()
        fun add(rank: Int, score: Double, found: () -> Found, gloss: String? = null) {
            val s = score + ln(rank + 2.0) / 3
            if ((out[rank]?.first ?: Double.MAX_VALUE) > s) out[rank] = s to Hit(found(), gloss, score < 3)
        }
        val inUr = q.any(::isUrdu); val inHi = q.any(::isHindi)
        if (inUr || inHi) {
            val k = if (inUr) urKey(q) else hiKey(q)
            if (k.isEmpty()) return emptyList()
            // One entry for each headword, at the part of speech the spelling belongs to.
            (if (inUr) ur[k]?.asList().orEmpty() else hindi(k)).sortedWith(compareBy({ it % 2 }, { it })).forEach { c -> if (c / 32 !in out) add(c / 32, if (c % 2 == 0) -3.0 else 0.0, { at(c) }) }
            val b = k.replace("़", "")
            (if (inUr) urHeads else hiHeads).from(b).forEach { (w, r) -> add(r, if (w == b) 0.0 else 3.0, { Found(heads[r], 0) }) }
            // Forms that the first letters lead to, once few headwords do.
            if (out.size < 8 && k.length > 2) (if (inUr) urForms else hiForms).from(k).forEach { (_, c) -> add(c / 32, 5.0, { at(c) }) }
        } else {
            val s = fold(q); val o = open(s); val b = bones(s); val en = q.lowercase().removePrefix("to ").trim()
            if (s.isNotEmpty()) {
                sounds[s[0]]?.forEach { rank -> val k = keys[rank]; val h = heads[rank]
                    when {
                        k.sound == s -> add(rank, if (h.line.ro == en && rank < 2 * EVERYDAY) -1.0 else 0.0, { Found(h, 0) })
                        o == k.open -> add(rank, 0.9, { Found(h, 0) })
                        s.length > 1 && k.sound.startsWith(s) -> add(rank, 3.0, { Found(h, 0) })
                        b.length > 2 && k.bones == b -> add(rank, 3.0, { Found(h, 0) })
                    } }
                said[s]?.forEach { rank -> val h = heads[rank]; add(rank, 0.7, { Found(h, h.parts.indexOfFirst { p -> p.hi.any { fold(Roman.of(it)) == s } }.coerceAtLeast(0)) }) }
            }
            if (en.length > 1) LATIN.find(en)?.value?.let { first ->
                val word = Regex("\\b" + Regex.escape(en) + if (en.length < 3) "\\b" else "")
                english.from(first).mapTo(HashSet()) { it.second }.forEach { rank -> val h = heads[rank]; var n = 0
                    h.parts.forEachIndexed { i, p -> p.senses.forEachIndexed { j, sense ->
                        val order = j * 0.7 + i * 0.7
                        val ps = keys[rank].glosses[n++]
                        val x = ps.indexOf(en)
                        val old = if (sense.label == "old" || sense.label == "rare") 2 else 0
                        // A word that English has borrowed, such as chai, is surely the one meant.
                        if (x >= 0) add(rank, (if (b.isNotEmpty() && keys[rank].bones == b) -2.0 else 0.2) + order + x * 0.5 + old, { Found(h, i) }, sense.text)
                        else if (ps.any { en in it && word.containsMatchIn(it) }) add(rank, (if (en.length < 3) 5.0 else 3.5) + order + old, { Found(h, i) }, sense.text)
                    } }
                }
            }
        }
        return out.entries.sortedWith(compareBy({ it.value.first }, { it.key })).take(most).map { it.value.second }
    }

    /** Words one slip of the finger away from [typed], for when [search] finds nothing. */
    fun close(typed: String): List<Hit> {
        val q = typed.trim(); val inUr = q.any(::isUrdu); val inHi = q.any(::isHindi)
        val k = if (inUr) urKey(q) else if (inHi) hiKey(q).replace("़", "") else fold(q)
        if (k.length < if (inUr || inHi) 3 else 4) return emptyList()
        return heads.filter { h -> val w = if (inUr) urKey(h.line.ur) else if (inHi) hiKey(h.line.hi).replace("़", "") else keys[h.rank].sound
            w.length in k.length - 1..k.length + 1 && Search.slip(w, k) }.take(5).map { Hit(Found(it, 0), null, false) }
    }

    companion object {
        val RUDE = setOf("slur", "vulgar", "insult")
        /** Headwords before this one are said often. */
        const val EVERYDAY = 1500
        private val OTHER_HI = Regex("[^\u0900-\u0963 ]")
        private val UR = "يىكهةۂۀۓئؤأإ".toList().zip("ییکہہہہےیواا".toList()).toMap()
        private val LATIN = Regex("[a-z0-9_]+")
        /** Whether [c] is of the first script of a line. */
        private fun isUrdu(c: Char) = c in '\u0600'..'\u06FF' || Bengali.has(c)
        private fun isHindi(c: Char) = c in '\u0900'..'\u097F'
        private val HALF = Regex("[ङञणनम]्(?=[कखगघचछजझटठडढतथदधपफबभ])")
        private val BUILT = "\u0958\u0959\u095A\u095B\u095C\u095D\u095E\u095F\u0929\u0931\u0934".toList().zip("कखगजडढफयनरळ".toList()).toMap()

        /** Urdu spelled one way. The same rules as ur_key in dictionary.py, which makes no Bengali: that is kept here too, spelled as [Bengali.spell] has it. */
        fun urKey(s: String): String = buildString(s.length) {
            for (c in Bengali.spell(if ('\u0653' in s) s.replace("ا\u0653", "آ") else s)) if (c !in '\u064b'..'\u0670') { val k = UR[c] ?: c; if (k in '\u0621'..'\u06d3' || k == ' ') append(k) else if (Bengali.has(k)) append(k) }
        }.trim()
        /** Devanagari spelled one way. The same rules as hi_key in dictionary.py. */
        fun hiKey(s: String): String {
            var t = buildString { for (c in s) BUILT[c]?.let { append(it).append('़') } ?: append(when (c) { 'ँ' -> 'ं'; '-' -> ' '; else -> c }) }
            t = HALF.replace(t, "ं")
            if (t.endsWith("यें")) t = t.dropLast(3) + "एं"
            if (t.endsWith("यी")) t = t.dropLast(2) + "ई"
            if (t.endsWith("ये")) t = t.dropLast(2) + "ए"
            return OTHER_HI.replace(t, "").trim()
        }

        private val FOLDS = listOf("ch" to "c", "sh" to "s", "ph" to "f", "x" to "k", "q" to "k", "w" to "v", "z" to "j", "ei" to "e", "ai" to "e", "ay" to "e", "ey" to "e", "au" to "o", "aw" to "o", "ou" to "o", "ee" to "i", "oo" to "u")
        private val BREATH = Regex("(?<=[bcdfgjklmnprst])h"); private val TWICE = Regex("(.)\\1+"); private val GLIDE = Regex("(?<=[ie])y(?=[aeiou])"); private val LAST = Regex("(?<=[aeiou])[nh]+$")
        /** Roman as it sounds, so that khushi, khushii and kushi are alike. */
        fun fold(ro: String): String {
            var s = ro.lowercase().filter { it in 'a'..'z' }
            for ((a, b) in FOLDS) s = s.replace(a, b)
            s = TWICE.replace(GLIDE.replace(BREATH.replace(s, ""), ""), "$1")
            return s
        }
        /** Without the n that is only a nose sound, as in main and hain, or an h that isn't said. */
        private fun open(s: String) = if (s.length > 2) LAST.replace(s, "") else s
        private fun bones(s: String) = s.filter { it !in "aeiouyh" }
        /** The separate meanings in a gloss: "to get, receive" is "get" and "receive". */
        fun pieces(gloss: String) = gloss.lowercase().replace(Regex("\\([^)]*\\)"), "").split(',', ';', ':', '/').map { it.trim().trim('.', '!', '?').removePrefix("to ").removePrefix("a ").removePrefix("an ").removePrefix("the ").trim() }.filter { it.isNotEmpty() }
    }
}

/** A word's spellings in both scripts, as [Dictionary.urKey] and [Dictionary.hiKey] write them. */
class Forms(internal val ur: Set<String>, internal val hi: Set<String> = emptySet()) {
    /** Only [word] as it stands, for one the dictionary doesn't have. */
    constructor(word: Line) : this(setOf(Dictionary.urKey(word.ur)))
    /** Where in [line]'s Urdu the word is said. Its Devanagari must have the word too, since many words are spelled alike in one script. */
    fun spot(line: Line): IntRange? {
        val at = Follow.words(line.ur); val words = at.map { Dictionary.urKey(line.ur.substring(it)) }
        val hit = words.indices.firstOrNull { words[it] in ur }?.let { at[it] } ?: (0 until words.size - 1).firstOrNull { "${words[it]} ${words[it + 1]}" in ur }?.let { at[it].first..at[it + 1].last } ?: return null
        return hit.takeIf { hi.isEmpty() || line.hi.isEmpty() || line.hi.split(' ').any { Dictionary.hiKey(it) in hi } }
    }
}
