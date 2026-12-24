package app.guftagu

import androidx.compose.runtime.*
import kotlin.random.Random

/** A kept word in the real line to hear it in. */
data class InLine(val kept: Kept, val from: Example)

/** The learner's kept words, going round and round in real lines. A word they call easy leaves, until none are left. */
class Track(words: List<InLine>, private val dice: Random = Random) {
    var left by mutableStateOf(words.shuffled(dice)); private set
    /** The words taken out, the latest last. */
    var out by mutableStateOf(emptyList<InLine>()); private set
    private var at by mutableIntStateOf(0)
    /** Goes up with each line, also when the same word comes again. */
    var turn by mutableIntStateOf(0); private set
    val now get() = left.getOrNull(at)

    /** On to the next. After each round the order changes, so that a word can't be known by its place. */
    fun next() {
        val last = now ?: return
        turn++; at++
        if (at < left.size) return
        at = 0; left = left.shuffled(dice)
        if (left.size > 1 && left[0] == last) left = left.drop(1) + last
    }

    /** Takes out the word playing now. */
    fun easy() {
        val w = now ?: return
        val following = left.getOrNull(at + 1)
        next(); left = left - w; out = out + w
        at = following?.let(left::indexOf)?.coerceAtLeast(0) ?: 0
    }

    /** Puts a word back, to come last in this round. */
    fun back(w: InLine) { if (w in out) { out = out - w; if (left.isEmpty()) turn++; left = left + w } }

    companion object {
        /** More at once would be too long between one hearing of a word and the next. */
        const val MOST = 10
        /** Fewer than this is no track yet. */
        const val FEWEST = 3

        /** The words not yet called easy, the latest kept first. */
        fun words(store: Store): List<Kept> = store.kept.values.filter { store.easy(it.id) == null }.sortedWith(compareBy({ -it.day }, { it.id }))

        /** Up to [MOST] of [words] with a line for each: the one it was met in where that was a recording, or else someone else's. Words nobody says in the recordings are left out. */
        fun fill(words: List<Kept>, own: (Kept) -> Example?, other: (Kept) -> Example?): List<InLine> =
            words.asSequence().mapNotNull { k -> (own(k) ?: other(k))?.let { InLine(k, it) } }.take(MOST).toList()
    }
}
