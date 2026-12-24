package app.guftagu

import kotlin.math.abs

/** A line of a recording in which someone says a word. */
data class Example(val clip: Clip, val segment: Segment)

/** Finds words in what real people say in the recordings on the phone. */
object Examples {
    /** Lines with [word], which may be a few words in Urdu script, one from each recording. Those with the fewest rare words come first, and lengths near ten words. */
    fun find(word: String, clips: List<Clip>, common: Map<String, Int>, known: Int): List<Example> {
        val want = Content.words(word)
        if (want.isEmpty()) return emptyList()
        return clips.mapNotNull { c ->
            c.segments.mapNotNull { s -> val w = Content.words(s.line.ur)
                if (w.size >= 3 && w.windowed(want.size).any { it == want }) Example(c, s) to w.count { (common[it] ?: common.size) >= known } * 4 + abs(w.size - 10) else null
            }.minByOrNull { it.second }
        }.sortedBy { it.second }.map { it.first }
    }

    /** Someone saying a kept word elsewhere than where it was met, and if possible a different sort of speaker. [turn] moves on to another each time. */
    fun elsewhere(kept: Kept, clips: List<Clip>, common: Map<String, Int>, known: Int, turn: Int): Example? {
        val from = clips.find { it.id == kept.clip }
        val all = find(kept.word.ur, clips.filter { it.id != kept.clip }, common, known).take(8).sortedBy { from != null && it.clip.who == from.who && it.clip.sub == from.sub }.take(5)
        return all.getOrNull(turn % maxOf(1, all.size))
    }

    /** The line of the recording a kept word came from, if it is still on the phone. */
    fun source(kept: Kept, clip: Clip?): Example? = clip?.takeIf { it.id == kept.clip }?.let { c -> c.segments.find { it.start == kept.at }?.let { Example(c, it) } }

    /** Where in [ur] the word is said, whole words only. */
    fun spot(ur: String, word: String): IntRange? {
        val want = Content.words(word)
        val said = Regex("\\S+").findAll(ur).flatMap { m -> Content.words(m.value).map { it to m.range } }.toList()
        return said.windowed(maxOf(1, want.size)).firstOrNull { w -> w.map { it.first } == want }?.let { it.first().second.first..it.last().second.last }
    }

    /** The word of [line] most worth hearing elsewhere: the rarest that someone in [clips] says, leaving out the few hundred everyone knows. */
    fun key(line: Line, clips: List<Clip>, common: Map<String, Int>): String? {
        val words = Content.words(line.ur).filter { (common[it] ?: return@filter false) >= 300 }.toSet()
        if (words.isEmpty()) return null
        val said = clips.asSequence().flatMap { it.segments }.map { s -> Content.words(s.line.ur) }.filter { it.size >= 3 }.flatMap { w -> w.filter { it in words } }.toSet()
        return words.filter { it in said }.maxByOrNull { common.getValue(it) }
    }
}
