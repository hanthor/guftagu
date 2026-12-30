package app.guftagu

/** Something that can be found by its title or by a line in it: a recording, or a part of the app, by its route. */
class Doc(val id: String, val titles: List<String>, val lines: List<Line>, val clip: Clip? = null)

/** Something found. [at] is the line to hear the words in, or -1 if only the title has them. [near] says that nothing was spelled quite as asked. */
class Finding(val doc: Doc, val at: Int, val near: Boolean, private val spot: (Line) -> IntRange?) {
    val line get() = doc.lines.getOrNull(at)
    /** The recording found, for a search through recordings. */
    val clip get() = doc.clip!!
    val segment get() = doc.clip?.segments?.getOrNull(at)
    /** Where in the line's Urdu the words are. */
    val mark by lazy { line?.let(spot) }
}

/**
 * Finds things by words, in whichever script they're typed and however they spell roman. Reading everything takes a moment, so make one and keep it: it holds every word with the
 * lines that have it, and looking a word up reads no text.
 */
class Search(val docs: List<Doc>) {
    /** Every spelling, in order, so that those with the same first letters stand together; and for each the lines it's in. */
    private val words: Array<String>; private val places: Array<IntArray>
    /** For each line or title, what it's from, and which line it is. */
    private val doc: IntArray; private val line: IntArray
    /** The words of every text one after another, by their places in [words], with -1 between texts; and where those of each line begin. */
    private val row: IntArray; private val begin: IntArray

    init {
        val ids = HashMap<String, Int>(); val lists = ArrayList<Ints>(); val doc = Ints(); val line = Ints(); val row = Ints(); val begin = Ints()
        // Most words come again and again, so each is folded once.
        val folded = HashMap<String, IntArray>()
        fun read(d: Int, l: Int, texts: List<String>) {
            val unit = doc.size; doc.add(d); line.add(l); begin.add(row.size)
            for (t in texts) if (t.isNotEmpty()) {
                cut(t) { a, b -> for (k in t.substring(a, b).let { w -> folded.getOrPut(w) { keys(w).map { ids.getOrPut(it) { lists += Ints(); lists.size - 1 } }.toIntArray() } }) { row.add(k); lists[k].let { if (it.last != unit) it.add(unit) } } }
                row.add(-1)
            }
        }
        docs.forEachIndexed { d, x -> read(d, -1, x.titles); x.lines.forEachIndexed { l, s -> read(d, l, listOf(s.ur, s.hi, s.ro, s.en)) } }
        words = ids.keys.toTypedArray().also { it.sort() }; places = Array(words.size) { lists[ids.getValue(words[it])].done() }
        val now = IntArray(words.size).also { words.forEachIndexed { i, w -> it[ids.getValue(w)] = i } }
        begin.add(row.size); this.doc = doc.done(); this.line = line.done(); this.begin = begin.done(); this.row = row.done().also { for (i in it.indices) if (it[i] >= 0) it[i] = now[it[i]] }
    }

    /**
     * What has all the words of [query] in its title or in one line, the last of them perhaps unfinished. Those with the words in the title come first, then those that have them whole and
     * side by side; and each comes with the line to hear them in, if there is one. [also] has the words that are likeliest meant, in every form: what has none of them comes after what does.
     * It also finds what an English query doesn't. A blank query finds everything.
     */
    fun find(query: String, also: List<Forms> = emptyList()): List<Finding> {
        if (query.isBlank()) return docs.map { Finding(it, -1, false) { null } }
        val asked = asked(query); val best = Best()
        if (asked.isNotEmpty()) look(asked.map { k -> range(k).map { it to if (words[it] == k) 2 else 1 } }, asked, best)
        for (f in also) for (u in meet(f)) best.meant(u, f)
        if (best.none && asked.isNotEmpty()) look(asked.map { k -> range(k).map { it to 2 }.ifEmpty { close(k).map { it to 1 } } }, asked, best, near = true)
        return best.all(also.isNotEmpty())
    }
    /** The best title and line of each thing found. */
    private inner class Best {
        private val title = IntArray(docs.size) { NONE }; private val score = IntArray(docs.size) { NONE }; private val at = IntArray(docs.size) { -1 }
        private val spots = arrayOfNulls<(Line) -> IntRange?>(docs.size); private val meant = BooleanArray(docs.size); private var near = false
        var none = true; private set
        fun offer(unit: Int, n: Int, near: Boolean, spot: (Line) -> IntRange?) { val d = doc[unit]; none = false; this.near = near
            if (line[unit] < 0) title[d] = minOf(title[d], n) else if (n < score[d]) { score[d] = n; at[d] = line[unit]; spots[d] = spot } }
        /** A line with a word that was meant is better than any that only sounds like it. */
        fun meant(unit: Int, f: Forms) { val d = doc[unit]; none = false; val here = at[d] == line[unit]
            if (!meant[d] || here && score[d] < 0) { meant[d] = true; if (!here || spots[d] == null) spots[d] = { f.spot(it) }; at[d] = line[unit]; score[d] = -1 } }
        fun all(ask: Boolean) = docs.indices.filter { title[it] < NONE || score[it] < NONE }
            .sortedBy { d -> (if (ask && !meant[d]) 200 else 0) + (if (title[d] < NONE) title[d] else 100 + score[d]) }.map { d -> Finding(docs[d], at[d], near, spots[d] ?: { null }) }
    }

    /** The first word at or after [k]. */
    private fun from(k: String): Int { var a = 0; var b = words.size; while (a < b) { val m = (a + b) / 2; if (words[m] < k) a = m + 1 else b = m }; return a }
    private fun range(k: String): List<Int> { val a = from(k); var b = a; while (b < words.size && words[b].startsWith(k)) b++; return (a until b).toList() }

    /** Offers [best] every title and line for [asked], where [hits] has the words that answer to each part of it: 2 for the word itself and 1 for its start. */
    private fun look(hits: List<List<Pair<Int, Int>>>, asked: List<String>, best: Best, near: Boolean = false) {
        if (hits.any { it.isEmpty() }) return
        val sum = IntArray(doc.size); val had = IntArray(doc.size)
        hits.forEachIndexed { i, list ->
            // A word before the last is finished, so it counts as a start only where nothing has it whole. So is a very short one that is a word already: a great many begin with those letters.
            val whole = if (i < hits.lastIndex || asked[i].length <= if (asked[i][0] < 'z') SHORT else 2) list.filter { it.second == 2 }.ifEmpty { list } else list
            val here = IntArray(doc.size)
            for ((w, n) in whole) for (u in places[w]) if (here[u] < n) here[u] = n
            for (u in here.indices) if (here[u] > 0 && had[u] == i) { had[u] = i + 1; sum[u] += 2 - here[u] }
        }
        val spot = { l: Line -> spot(l, asked, if (near) hits.map { h -> h.map { words[it.first] } } else null) }
        for (u in had.indices) if (had[u] == hits.size) best.offer(u, sum[u] + if (hits.size > 1 && !together(u, hits)) 5 else 0, near, spot)
    }
    /** Whether the words stand side by side, all but the last of them whole. */
    private fun together(unit: Int, hits: List<List<Pair<Int, Int>>>): Boolean {
        // The words that begin alike stand in a row, and the whole word is the first of them.
        return (begin[unit]..begin[unit + 1] - hits.size).any { p -> hits.indices.all { i -> val h = hits[i]; row[p + i] == h[0].first && h[0].second == 2 || i == hits.lastIndex && row[p + i] in h[0].first..h.last().first } }
    }

    /** Lines with a word in one of the forms of [f], in both scripts. */
    private fun meet(f: Forms): List<Int> {
        fun units(all: Set<String>) = all.map(::plain).toSet().flatMap { k -> val i = from(k); if (i < words.size && words[i] == k) places[i].asList() else emptyList() }
        val ur = units(f.ur).toSet()
        return (if (f.hi.isEmpty()) ur.toList() else units(f.hi).filter { it in ur }.distinct()).filter { line[it] >= 0 }.sorted()
    }

    /** The words one slip away from [k], for when nothing begins with it. */
    private fun close(k: String): List<Int> = if (k.length < 4) emptyList() else words.indices.filter { words[it].length in k.length - 1..k.length + 1 && words[it][0] == k[0] && slip(words[it], k) }

    companion object {
        private const val NONE = 1000; private const val SHORT = 3
        /** Through [clips], each found as a [Finding.clip]. */
        fun clips(clips: List<Clip>) = Search(clips.map { c -> Doc("clip:${c.id}", listOfNotNull(c.title, c.sub, c.name?.en, c.name?.ur, c.name?.hi, c.name?.ro), c.segments.map { it.line }, c) })
        /** Through the app's own conversations, stories, phrases, topics, shows, books, scenes and videos. */
        fun own(c: Content, feminine: Boolean): Search {
            fun List<Line>.said() = map { it.forSpeaker(feminine) }
            return Search(c.dialogues.map { d -> Doc("talk:${d.id}", listOf(d.title, d.ur, d.sub), d.turns.flatMap { listOf(it.partner, it.best.line) }.said()) } +
                c.allStories.map { d -> Doc("story:${d.id}", listOf(d.title, d.ur, d.sub), d.lines.said()) } +
                c.decks.map { d -> Doc("deck:${d.id}", listOf(d.title, d.ur, d.sub), d.phrases.map { it.line }.said()) } +
                c.topics.mapIndexed { i, t -> Doc("topic:$i", t.line.forSpeaker(feminine).let { listOf(it.en, it.ur, it.hi, it.ro) }, emptyList()) } +
                c.shows.map { w -> Doc("show:${w.id}", listOf(w.title, w.sub), emptyList()) } +
                c.books.map { b -> Doc("book:${b.id}", listOf(b.title, b.ur, b.sub), b.leaves.map { it.line }.said()) } +
                c.strips.map { s -> Doc("strip:${s.id}", listOf(s.title), emptyList()) } +
                c.watch.map { w -> Doc("watch:${w.video}", listOf(w.title, w.by), emptyList()) } +
                c.silentVideos.map { v -> Doc("silent:${v.id}", listOf(v.title), emptyList()) })
        }

        private inline fun cut(s: String, word: (Int, Int) -> Unit) {
            var a = -1
            for (i in 0..s.length) { val gap = i == s.length || s[i].let { it.isWhitespace() || it == '-' || it == '/' || it == '–' || it == '—' || it == '\u200c' && !Bengali.joins(s.getOrNull(i - 1), it) || it == ',' || it == '.' }
                if (gap) { if (a >= 0) word(a, i); a = -1 } else if (a < 0) a = i }
        }
        private fun plain(k: String) = k.replace("़", "")
        /** A word as it's compared. Usually one spelling; a number stays as it is. */
        private fun keys(w: String): List<String> {
            val k = when {
                w.any { it in '\u0621'..'\u06D3' || Bengali.has(it) } -> Dictionary.urKey(w)
                w.any { it in '\u0900'..'\u0963' } -> plain(Dictionary.hiKey(w))
                // Before a glide a long a sounds as a short one: chaay, chai.
                else -> Dictionary.fold(w.lowercase().replace("aa", "a")).ifEmpty { w.filter { it.isDigit() } }
            }
            return if (k.isEmpty()) emptyList() else k.split(' ')
        }
        private fun asked(q: String): List<String> { val out = mutableListOf<String>(); cut(q) { a, b -> out += keys(q.substring(a, b)) }; return out }

        /** Where the words of [asked] stand side by side in [s], the last perhaps unfinished there. */
        private fun run(s: String, asked: List<String>, any: List<List<String>>? = null): IntRange? {
            val at = mutableListOf<Pair<String, IntRange>>(); cut(s) { a, b -> keys(s.substring(a, b)).forEach { at += it to (a until b) } }
            fun fits(i: Int, k: String, whole: Boolean) = if (any != null) k in any[i] else if (whole || i < asked.lastIndex) k == asked[i] else k.startsWith(asked[i])
            for (whole in listOf(true, false)) for (i in 0..at.size - asked.size) if (asked.indices.all { fits(it, at[i + it].first, whole) }) return at[i].second.first..at[i + asked.lastIndex].second.last
            return null
        }
        /** Where in the Urdu of [l] the words are, found in whichever script has them, or else the last of them alone. */
        private fun spot(l: Line, asked: List<String>, any: List<List<String>>?): IntRange? {
            fun part(asked: List<String>, any: List<List<String>>?): IntRange? = run(l.ur, asked, any) ?: listOf(l.hi, l.ro).firstNotNullOfOrNull { s -> run(s, asked, any)?.let { r ->
                val a = Follow.range(s, l.ur, r.first); val b = Follow.range(s, l.ur, s.substring(r.first, r.last + 1).indexOfLast { it == ' ' } + 1 + r.first); if (a == null || b == null) a else minOf(a.first, b.first)..maxOf(a.last, b.last) } }
            return part(asked, any) ?: if (asked.size > 1) part(listOf(asked.last()), any?.takeLast(1)) ?: part(listOf(asked.first()), any?.take(1)) else null
        }
        /** Whether one letter added, dropped, changed or swapped with the next makes [a] into [b]. */
        fun slip(a: String, b: String): Boolean {
            var i = 0; while (i < a.length && i < b.length && a[i] == b[i]) i++
            var x = a.length; var y = b.length; while (x > i && y > i && a[x - 1] == b[y - 1]) { x--; y-- }
            return x - i <= 1 && y - i <= 1 || x - i == 2 && y - i == 2 && a[i] == b[i + 1] && a[i + 1] == b[i]
        }
    }
}

/** A list of numbers without a box around each. */
private class Ints { private var all = IntArray(4); var size = 0; private set
    val last get() = if (size == 0) -1 else all[size - 1]
    fun add(n: Int) { if (size == all.size) all = all.copyOf(size * 2); all[size++] = n }
    fun done() = all.copyOf(size) }
