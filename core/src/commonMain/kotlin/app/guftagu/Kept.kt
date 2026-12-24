package app.guftagu

/** A sentence the learner made with a kept word: written, recorded, or both. */
data class Own(val text: String, val voice: Boolean, val day: Long)

/** A word the learner kept, with the [line] it stood in. If that was in a recording, [clip] is its id and [at] the second its line starts. [meaning] is the learner's own. */
data class Kept(val word: Line, val line: Line, val day: Long, val clip: String = "", val at: Float = 0f, val meaning: String = "", val own: Own? = null) {
    val id get() = id(word)
    /** Its key among the cards. */
    val card get() = "$id:${Mode.WORD.tag}"
    val phrase get() = Phrase(id, "", word)
    /** The name under which the learner's recorded sentence is stored. */
    val file get() = "word/" + id.drop(2).map { it.code.toString(16) }.joinToString("").take(200)

    /** What brings the word back today: the learner's sentence once there is one; the line it was met in the first day; and after that someone else's. */
    fun cue(m: Memory?, today: Long) = if (own != null) Cue.OWN else if (m == null || m.last >= today) Cue.LINE else Cue.ELSEWHERE

    /** The learner's sentence with the word left out, or null if the word can't be found in it. Endings may differ. */
    fun gap(): String? {
        val text = own?.text ?: return null
        val said = Regex("\\S+").findAll(text).map { it.range to Match.fold(it.value) }.toList()
        for (form in listOf(word.ur, word.hi, word.ro)) {
            val want = form.split(Regex("\\s+")).map(Match::fold).filter { it.isNotEmpty() }
            if (want.isEmpty()) continue
            fun find(same: (String, String) -> Boolean) = said.windowed(want.size).firstOrNull { w -> w.indices.all { same(w[it].second, want[it]) } }
            val hit = find { a, b -> a == b } ?: find { a, b -> a.length <= b.length + 3 && a.commonPrefixWith(b).length >= maxOf(3, b.length - 1) } ?: continue
            return text.replaceRange(hit.first().first.first, hit.last().first.last + 1, "____")
        }
        return null
    }

    companion object {
        fun id(word: Line) = "w-" + Content.words(word.ur).joinToString(" ")
        /** Whether the learner knows a word well enough to make a sentence with it: recalled on a later day than the last time. */
        fun ready(before: Memory?, g: Grade, today: Long) = before != null && before.last < today && g >= Grade.GOOD
    }
}

enum class Cue { LINE, ELSEWHERE, OWN }

/**
 * What the app can say about a word, from its own texts and the dictionary. [simple] and [english] are for the word itself; [part] is an entry in a word list that it belongs to;
 * [phrase] is one of the app's phrases that uses it; [plainLine] and [lineEnglish] are for the whole line it came from. [found] is its entry in the dictionary, and [also] are
 * words that mean the same, commoner ones if there are any.
 */
data class Meaning(val simple: Line? = null, val english: String = "", val part: Line? = null, val phrase: Phrase? = null, val plainLine: Line? = null, val lineEnglish: String = "",
                   val found: Found? = null, val also: List<Headword> = emptyList()) {
    val hint get() = simple != null || plainLine != null || also.isNotEmpty()
    /** Whether there is a meaning for the word itself, not only something near it. */
    val exact get() = simple != null || english.isNotEmpty() || found != null
    /** Its meaning in a few English words, for lists. */
    val short get() = english.ifEmpty { found?.part?.senses?.take(2)?.joinToString("; ") { it.text } ?: "" }
}

object Meanings {
    /** Words everyone knows are in too many phrases for one to say anything about them. */
    private const val EVERYDAY = 300

    fun of(word: Line, line: Line, content: Content, words: Words, feminine: Boolean = false, dictionary: Dictionary? = null): Meaning {
        val want = Content.words(word.ur)
        if (want.isEmpty()) return Meaning()
        val found = dictionary?.find(word)
        // Where there's an entry, nothing that only comes near the word is needed.
        val rare = found == null && want.any { (content.common[it] ?: EVERYDAY) >= EVERYDAY }
        fun holds(l: Line) = Content.words(l.ur).windowed(want.size).any { it == want }
        val lists = content.allStories.flatMap { it.vocab } + content.clips.flatMap { it.vocab }
        val own = lists.find { Content.words(it.ur) == want }
        fun same(p: Phrase) = Content.words(p.line.forSpeaker(false).ur) == Content.words(line.ur) || Content.words(p.line.forSpeaker(true).ur) == Content.words(line.ur)
        val from = content.phrases.values.find(::same)
        val ro = word.ro.lowercase()
        // A phrase whose note explains the word says most.
        val phrase = if (!rare) null else content.phrases.values.filter { it != from && holds(it.line.forSpeaker(feminine)) }
            .minByOrNull { (if (explains(it.line.note, ro)) 0 else 1000) + it.line.ur.length }
        return Meaning(own?.let { words.plain(it.en) }, own?.en ?: "", if (own != null || !rare) null else lists.filter(::holds).minByOrNull { it.ur.length },
            phrase?.let { it.copy(line = it.line.forSpeaker(feminine)) }, from?.let { words.plain(it.id) }?.forSpeaker(feminine), if (own?.ur == line.ur) "" else line.en.ifEmpty { from?.line?.en ?: "" }, found, found?.let { dictionary.simpler(it.head).ifEmpty { dictionary.same(it.head).take(3) } }.orEmpty())
    }

    /** Whether a [note] on a phrase speaks of the word spelled [ro]. */
    fun explains(note: String, ro: String) = ro.length >= 3 && Regex("(?<![a-z])" + Regex.escape(ro) + "(?![a-z])").containsMatchIn(note.lowercase())
}
