package app.guftagu

import kotlin.random.Random

/** A picture story to hear before it is seen: each picture as it happens, in [now], and once it is over, in [then]. */
class UnseenStory(val id: String, val title: String, val now: List<Line>, val then: List<Line>) {
    val pages = now.indices.map { "wordless/$id-0${it + 1}.jpg" }
    /** What is finished once its pictures have been found, and once the whole of it has been heard in the past. */
    val first get() = "${Unseen.FIRST}:$id"
    val key get() = "${Unseen.KIND}:$id"
}

/**
 * Stories that are heard first and seen later (docs/spec/phase-2.md, P2-07). The pictures are those of [Wordless], which has only questions about them, because there the story is the pair's own.
 * Here it is told: by a guide in their own words, or by the app from core/src/texts/unseen.txt. No native speaker has checked those lines yet.
 */
object Unseen {
    const val KIND = "unseen"; const val FIRST = "unseen1"
    private val file by lazy { HeldTexts("unseen.txt") }
    val stories: List<UnseenStory> by lazy {
        val now = file.all("now").toMap(); val then = file.all("then").toMap()
        file.of("titles").map { (id, title) -> UnseenStory(id, title, now.getValue(id).map { it.line(0) }, then.getValue(id).map { it.line(0) }) }
    }
    fun find(id: String) = stories.find { it.id == id }
    /** What the guide reads at [stage], or null where there is nothing for them to do. */
    fun guide(stage: Unseen.Stage): Line? = stage.guide?.let { g -> file.of("guide").first { it[0] == g }.line(1) }

    /** The steps of a story, in order. Only a guide, who has to tell it, has a [LOOK] at the pictures before anything is told. */
    enum class Stage(internal val guide: String? = null) { LOOK("look"), NOW("now"), FIND("find"), SEEN, WHOLE("whole"), THEN("then"), END("tell") }

    /** Whether the learner already knows the pictures, from here or from making up a story about them with a guide. */
    fun seen(s: UnseenStory, store: Store) = s.first in store.finished || s.key in store.finished || "$TOGETHER:${s.id}" in store.finished
    /** The stories to choose from: those begun and not yet heard to the end, then the ones whose pictures are still unseen, then the rest. */
    fun order(store: Store) = stories.sortedBy { if (it.first in store.finished && it.key !in store.finished) 0 else if (!seen(it, store)) 1 else if (it.key !in store.finished) 2 else 3 }
    /** What the day suggests: the rest of a story begun on another day, or a new one three days after the last. */
    fun next(store: Store, today: Long, skip: (String) -> Boolean = { false }): String? {
        val begun = stories.filter { it.first in store.finished && it.key !in store.finished }
        begun.firstOrNull { store.finished.getValue(it.first) < today && !skip(it.key) }?.let { return it.key }
        if (begun.isNotEmpty()) return null
        val last = stories.maxOfOrNull { store.finished[it.key] ?: 0L } ?: 0L
        return order(store).firstOrNull { it.key !in store.finished && it.first !in store.finished && !skip(it.first) }?.first?.takeIf { today - last >= 3 }
    }
}

/**
 * One story from beginning to end. First each picture is told as it happens, with nothing to see. Then the pictures come, all mixed up, and the learner points at the one each part belongs to.
 * Later, the same day or another, the whole story is told in the past, and its parts come once more in any order. When [whole], it begins there.
 * The app asks for one part after another. A guide, when it is [guided], tells whichever they like and says whether the learner pointed at the right picture. The same [seed] and answers always give the same run.
 */
class UnseenRun(val story: UnseenStory, seed: Int, val guided: Boolean = false, whole: Boolean = false) {
    private val luck = Random(seed); private val all = story.pages.indices.toList()
    private fun mixed(not: List<Int>): List<Int> { while (true) { val l = all.shuffled(luck); if (l != not && l != all) return l } }
    private val boards = mixed(all).let { it to mixed(it) }; private val parts = mixed(all)

    var stage = if (whole) Unseen.Stage.WHOLE else if (guided) Unseen.Stage.LOOK else Unseen.Stage.NOW; private set
    /** How many parts of this step are done. */
    var n = 0; private set
    /** How the pictures lie: in order once they have been seen, and mixed up where one has to be found. */
    val board get() = when (stage) { Unseen.Stage.FIND -> boards.first; Unseen.Stage.THEN -> boards.second; else -> all }
    /** Which picture is being told, or null where a guide chooses. */
    val part: Int? get() = when (stage) { Unseen.Stage.NOW -> n; Unseen.Stage.FIND -> n.takeIf { !guided }; Unseen.Stage.THEN -> parts.getOrNull(n).takeIf { !guided }; else -> null }
    /** What the app says now. With a guide it says nothing. */
    val say: List<Line> get() = if (guided) emptyList() else when (stage) { Unseen.Stage.NOW, Unseen.Stage.FIND -> listOf(story.now[part!!]); Unseen.Stage.WHOLE -> story.then; Unseen.Stage.THEN -> listOf(story.then[part!!]); else -> emptyList() }
    /** The picture found last, those tried in vain for this part, and with a guide the ones already told and the one they have to say yes or no to. */
    var hit: Int? = null; private set
    val out = mutableSetOf<Int>()
    val told = mutableSetOf<Int>()
    var pointed: Int? = null; private set
    private val known = mutableListOf<Line>(); private val missed = mutableListOf<Line>()
    /** How many parts were found at the first try in this half of the story, and how many there were. */
    var right = 0; private set
    var total = 0; private set
    val finding get() = stage == Unseen.Stage.FIND || stage == Unseen.Stage.THEN
    val progress: Float get() { val parts = all.size; val steps = 3 * parts + 3
        return when (stage) { Unseen.Stage.LOOK -> 0; Unseen.Stage.NOW -> n; Unseen.Stage.FIND -> parts + n; Unseen.Stage.SEEN -> 2 * parts + 1; Unseen.Stage.WHOLE -> 2 * parts + 2; Unseen.Stage.THEN -> 2 * parts + 3 + n; Unseen.Stage.END -> steps } / steps.toFloat() }

    /** Goes on from what is only heard or looked at. */
    fun goOn() {
        when (stage) { Unseen.Stage.NOW -> if (++n == all.size) to(Unseen.Stage.FIND); Unseen.Stage.LOOK, Unseen.Stage.SEEN, Unseen.Stage.WHOLE -> to(Unseen.Stage.entries[stage.ordinal + 1]); else -> Unit }
    }
    private fun to(s: Unseen.Stage) {
        stage = s; n = 0; hit = null; out.clear(); told.clear()
        // What was understood before is kept by now, and the rest of the story is counted by itself.
        if (s == Unseen.Stage.WHOLE) { known.clear(); missed.clear(); right = 0; total = 0 }
    }

    /** The learner points at picture [page]. */
    fun tap(page: Int) {
        if (!finding || page !in all || pointed != null || page in out || page in told) return
        if (guided) pointed = page else settle(page, page == part)
    }
    /** What the guide says about the picture that was [pointed] at. */
    fun say(yes: Boolean) { pointed?.let { pointed = null; settle(it, yes) } }
    private fun settle(page: Int, yes: Boolean) {
        if (!yes) { out += page; hit = null; return }
        val line = (if (stage == Unseen.Stage.FIND) story.now else story.then)[page]
        total++; if (out.isEmpty()) { right++; known += line } else missed += line
        out.clear(); hit = page; if (guided) told += page
        if (++n == all.size) to(Unseen.Stage.entries[stage.ordinal + 1])
    }

    /** Remembers how far they got. What a guide says is their own, so only the app's lines tell which words were understood. */
    fun keep(store: Store, common: Map<String, Int>, words: Int) {
        if (!guided) { known.forEach { Lexicon.followed(store, common, listOf(it), 0.5f) }; missed.forEach { Lexicon.stopped(store, common, listOf(it), words, 0.5f) } }
        if (stage == Unseen.Stage.SEEN) store.finish(story.first) else if (stage == Unseen.Stage.END) store.finish(story.key)
    }

    companion object {
        /** [moves] has the number of each picture tapped, + to go on, and y and n for what a guide says. */
        fun replay(story: UnseenStory, seed: Int, guided: Boolean, whole: Boolean, moves: String) = UnseenRun(story, seed, guided, whole).also { r -> moves.forEach { when (it) { '+' -> r.goOn(); 'y' -> r.say(true); 'n' -> r.say(false); else -> r.tap(it.digitToInt()) } } }
    }
}
