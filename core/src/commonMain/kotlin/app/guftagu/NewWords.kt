package app.guftagu

import kotlin.random.Random

/** Where a new word came up in a picture story: the [page], and the spot on it that was tapped, as parts of its width and height. Below 0 when it can't be pointed at. */
data class WordMark(val page: String, val x: Float = -1f, val y: Float = -1f) {
    val spotted get() = x >= 0f && y >= 0f
}

/** A helper's recording of one new word: which session it is from, its number there, and where it came up. */
data class NewWord(val set: String, val number: Int, val mark: WordMark)

/**
 * The new words of a picture story. While the two of them talk, a word is marked with a number where it is in the picture, so that nobody has to write or read.
 * At the end the helper records each in a sentence that shows its meaning, and the learner hears them in another order and finds the page each belongs to.
 */
object NewWords {
    /** What the id of each recording begins with. */
    const val PREFIX = "${PRIVATE_PREFIX}nw_"
    /** The page where they are found again. */
    const val PAGE = "newwords"
    /** More than this in one session is more than anyone keeps. */
    const val MOST = 12
    private const val STEP = "word"

    fun mine(id: String) = id.startsWith(PREFIX)
    /** The same for the same word of the same session, so that recording it again takes the place of the first try. */
    fun id(set: String, number: Int) = PREFIX + set.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '_' }.take(40) + "_$number"

    /** What is finished once the learner has worked through a recording. Not "clip:", which would count a few seconds as a whole recording heard. */
    fun key(id: String) = "newword:$id"

    /** [marks] with one more, unless there are enough. */
    fun add(marks: List<WordMark>, mark: WordMark) = if (marks.size >= MOST) marks else marks + mark
    fun remove(marks: List<WordMark>, number: Int) = marks.filterIndexed { i, _ -> i != number - 1 }
    /** The marks on [page], with their numbers. */
    fun on(page: String, marks: List<WordMark>) = marks.mapIndexed { i, m -> i + 1 to m }.filter { it.second.page == page }

    private fun part(f: Float) = if (f < 0f) "-" else (f.coerceAtMost(1f) * 1000).toInt().toString()
    /** Marks as a text, to keep through a turn of the phone or send to another one. */
    fun write(marks: List<WordMark>) = marks.joinToString("\n") { "${it.page} ${part(it.x)} ${part(it.y)}" }
    fun read(text: String) = text.lines().mapNotNull { l ->
        val p = l.split(' ')
        fun at(s: String) = if (s == "-") -1f else s.toIntOrNull()?.takeIf { it in 0..1000 }?.let { it / 1000f }
        if (p.size != 3 || p[0].isEmpty()) null else WordMark(p[0], at(p[1]) ?: return@mapNotNull null, at(p[2]) ?: return@mapNotNull null)
    }.take(MOST)

    /** What a recording is called when it goes to the learner's phone, and what it was, once there. */
    fun step(number: Int, mark: WordMark) = "$STEP:$number:${part(mark.x)}:${part(mark.y)}"
    fun sent(sessionId: String, step: String, page: String): NewWord? {
        val p = step.split(':'); if (p.size != 4 || p[0] != STEP) return null
        val n = p[1].toIntOrNull()?.takeIf { it in 1..MOST } ?: return null
        return read("$page ${p[2]} ${p[3]}").singleOrNull()?.let { NewWord(sessionId, n, it) }
    }

    /** The recordings of one session, by number. */
    fun of(stories: List<PrivateStory>, set: String) = stories.filter { it.newWord?.set == set }.sortedBy { it.newWord!!.number }
    /** The sessions that have any, the newest first. */
    fun sets(stories: List<PrivateStory>) = stories.filter { it.newWord != null }.groupBy { it.newWord!!.set }.values.sortedByDescending { l -> l.maxOf { it.createdAt } }.map { l -> l.sortedBy { it.newWord!!.number } }

    /** Every page of the story or strip that has [page] in it, in order; only [page] itself if the app no longer has the story. */
    fun pages(page: String): List<String> =
        (Together.TALES.asSequence().map { Together.story(it.first) } + Together.STRIPS.asSequence().map { Together.situation(it.id) }).map { it.pages }.firstOrNull { page in it } ?: listOf(page)
}

/** Hearing the new words again, not in the order they came: which page is each from, or, where the story has a single picture, which number is it? One that was missed comes back once, at the end. */
data class WordHunt(private val queue: List<NewWord>, val pages: List<String>, val done: Int = 0, val missed: Set<Int> = emptySet(), val found: Set<Int> = emptySet()) {
    val word get() = queue.firstOrNull()
    val left get() = queue.size
    /** Whether a page is asked for. With one picture there is only its numbers to point at. */
    val byPage get() = pages.size > 1
    fun right(w: NewWord) = if (byPage) w.mark.page else w.number.toString()

    fun answer(choice: String): WordHunt {
        val w = word ?: return this
        val good = choice == right(w); val again = w.number in missed
        return copy(queue = queue.drop(1) + if (!good && !again) listOf(w) else emptyList(), done = done + 1,
            missed = if (!good) missed + w.number else missed, found = if (good && !again) found + w.number else found)
    }

    companion object {
        fun of(words: List<NewWord>, seed: Int): WordHunt {
            val pages = words.firstOrNull()?.let { NewWords.pages(it.mark.page) }.orEmpty()
            val mixed = words.shuffled(Random(seed))
            // The order they came in would give the pages away.
            return WordHunt(if (words.size > 1 && mixed == words) mixed.drop(1) + mixed.first() else mixed, pages)
        }
    }
}
