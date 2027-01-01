package app.guftagu

/**
 * A sentence of the learner's own telling that a speaker would put another way. It runs [from] one second [to] another of the recording. [mine] is what they said and [theirs] how a speaker says it, both only if somebody wrote them down,
 * and [why] is the difference in the learner's own words. [voice] is how long the helper's own recording of it is, or 0 without one. [next] marks one to say better in the next telling. [day] is when it was put down.
 */
data class Sentence(val n: Int, val from: Float, val to: Float, val day: Long, val mine: String = "", val theirs: String = "", val why: String = "", val voice: Float = 0f, val next: Boolean = false)

/** Going through one's own recording with someone who speaks the language, stopping at the end of every sentence: would people here say it like that, and if not, how? */
object Sentences {
    /** The recordings to go through, or with the number of one of them, that one. */
    const val PAGE = "sentences"
    /** The longest a note may be. */
    const val LETTERS = 300
    /** People stop a moment after the sentence has ended, when the next may have begun, so that one is played from this many seconds sooner. */
    const val LEAD = 0.5f
    /** Less than this is too short to be a sentence. */
    const val SHORT = 0.5f

    val HOW = Line("یہ ان کی ریکارڈنگ ہے۔ ہر جملے کے بعد روکیے اور سوچیے: کیا یہاں کے لوگ ایسے ہی کہتے ہیں؟", "यह उनकी रिकॉर्डिंग है। हर जुमले के बाद रोकिए और सोचिए: क्या यहाँ के लोग ऐसे ही कहते हैं?", "yeh unki recording hai. har jumle ke baad rokiye aur sochiye: kya yahaan ke log aise hi kehte hain?", "This is their recording. Stop after every sentence and think: do people here say it like that?")
    val ASK = Line("کیا یہاں کے لوگ ایسے ہی کہتے ہیں؟", "क्या यहाँ के लोग ऐसे ही कहते हैं?", "kya yahaan ke log aise hi kehte hain?", "Do people here say it like that?")
    val SAY = Line("یہی بات آپ اپنے انداز میں کہیے، جیسے گھر میں کہتے ہیں۔", "यही बात आप अपने अंदाज़ में कहिए, जैसे घर में कहते हैं।", "yahi baat aap apne andaaz mein kahiye, jaise ghar mein kehte hain.", "Say the same thing your own way, the way it's said at home.")

    /** The name under which the helper's own version of [s] is stored. */
    fun file(t: Telling, s: Sentence) = "${t.file}-${s.n}"
    /** Everything recorded for [t]: the learner, and the helper's versions. */
    fun files(t: Telling) = listOf(t.file) + t.said.filter { it.voice > 0 }.map { file(t, it) }

    /** Where to go on listening. */
    fun start(t: Telling) = (t.far - LEAD).coerceAtLeast(0f)
    fun over(t: Telling) = t.far > 0 && t.far >= t.seconds - LEAD
    /** Everything up to [to] has been gone through. */
    fun heard(t: Telling, to: Float) = t.copy(far = maxOf(t.far, to))

    /** The number of the next sentence. A number isn't used again, for a recording may still go by it. */
    fun number(t: Telling) = (t.said.maxOfOrNull { it.n } ?: 0) + 1
    /** How many more things there is room for in the next telling. */
    fun room(t: Telling) = Telling.FIXES - t.fixes.size - t.said.count { it.next }
    /** Adds [s], or puts it in place of the one with its number. The first ones are for the next telling, unless the learner chooses others. Nothing changes if there is no version in it to go by. */
    fun put(t: Telling, s: Sentence): Telling {
        val clean = s.copy(mine = s.mine.trim().take(LETTERS), theirs = s.theirs.trim().take(LETTERS), why = s.why.trim().take(LETTERS))
        if (clean.theirs.isEmpty() && clean.voice <= 0) return t
        val old = t.said.any { it.n == s.n }
        val new = if (old) t.said.map { if (it.n == s.n) clean else it } else t.said + clean.copy(next = room(t) > 0)
        return heard(t, s.to).copy(said = new.sortedWith(compareBy({ it.from }, { it.n })))
    }
    fun drop(t: Telling, n: Int) = t.copy(said = t.said.filter { it.n != n })
    /** Keeps sentence [n] for the next telling, or no longer, as far as there is room. */
    fun choose(t: Telling, n: Int, on: Boolean) = if (on && room(t) <= 0) t else t.copy(said = t.said.map { if (it.n == n) it.copy(next = on) else it })

    /** The telling whose fixes and sentences the learner means to say better in the story of [t]: the last one that has any. With [before], as it was when they told [t]. */
    fun meant(all: Collection<Telling>, t: Telling, before: Boolean = false) = Telling.chain(all, t).filter { !before || it.id < t.id }.lastOrNull { l -> l.fixes.isNotEmpty() || l.said.any { it.next } }
    /** Whether [t] itself has something to say better next time. */
    fun ready(t: Telling) = t.fixes.isNotEmpty() || t.said.any { it.next }

    /** The forms that made the difference: those in only one of the two versions, for a form left out and one that didn't belong are both missed. With only the speaker's version, the forms in it. */
    fun missed(s: Sentence): Set<String> {
        if (s.theirs.isBlank()) return emptySet()
        val theirs = Reaches.uses(s.theirs); if (s.mine.isBlank()) return theirs
        val mine = Reaches.uses(s.mine); return (theirs - mine) + (mine - theirs)
    }
    /** What comes up often, of the forms missed in [t]: those tried for and missed more than once since the learner last worked through them. */
    fun often(store: Store, t: Telling, forms: Collection<String>): List<Reach> {
        val here = t.said.flatMapTo(HashSet()) { missed(it) }
        return if (here.isEmpty()) emptyList() else Reaches.of(store, forms).filter { it.times > 1 && it.form in here }
    }
}
