package app.guftagu

import androidx.compose.runtime.*
import kotlin.random.Random

/** A kept word in the real line to hear it in. */
data class InLine(
    val kept: Kept,
    val from: Example,
    val resurfaced: Boolean = false,
    val sameSpeakerFallback: Boolean = false,
)

/** The learner's kept words, going round and round in real lines. A word they call easy rests (+21d, +45d, +120d), then resurfaces in a new speaker's line. */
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
        /** Long-lag resurfacing schedule (days) for retired auditory-stream words. */
        const val RESURFACE_DAYS = 21L
        const val GRADUATE_DAYS = 45L
        const val MAINTAIN_DAYS = 120L

        /** Words in active rotation plus retired words due for their +21d, +45d, or +120d resurfacing check. */
        fun words(store: Store): List<Kept> {
            val now = store.day()
            return store.kept.values.filter { k ->
                val d1 = store.easy(k.id)
                val d2 = store.easySecond(k.id)
                val d3 = store.easyThird(k.id)
                when {
                    d1 == null -> true
                    d2 == null -> now - d1 >= RESURFACE_DAYS
                    d3 == null -> now - d2 >= GRADUATE_DAYS
                    else -> now - d3 >= MAINTAIN_DAYS
                }
            }.sortedWith(compareBy({ store.easy(it.id) != null }, { -it.day }, { it.id }))
        }

        /**
         * Up to [MOST] of [words] with a line for each. Resurfaced words prefer a different speaker/clip ([other])
         * before falling back to [own] with `sameSpeakerFallback = true`.
         */
        fun fill(
            words: List<Kept>,
            own: (Kept) -> Example?,
            other: (Kept) -> Example?,
            resurfacedIds: Set<String> = emptySet(),
        ): List<InLine> = words.asSequence().mapNotNull { k ->
            val isResurfaced = k.id in resurfacedIds
            if (isResurfaced) {
                val alt = other(k)
                if (alt != null) InLine(k, alt, resurfaced = true, sameSpeakerFallback = false)
                else own(k)?.let { InLine(k, it, resurfaced = true, sameSpeakerFallback = true) }
            } else {
                (own(k) ?: other(k))?.let { InLine(k, it) }
            }
        }.take(MOST).toList()
    }
}
