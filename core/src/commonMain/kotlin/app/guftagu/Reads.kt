package app.guftagu

/** How hard a thing to read is, from the easiest. Nothing waits for the one before it. */
enum class ReadStep(val label: String, val sub: String) {
    ONE("1. A few short lines", "Notes, notices and messages, in the plainest words"),
    TWO("2. A short page", "Everyday things, told simply"),
    THREE("3. A longer page", "More to say, and now and then a word you'll want to look up"),
    FOUR("4. For a quiet evening", "Stories, history and opinions in fuller sentences"),
    FIVE("5. As it is written", "Newspaper Hindi, literary Urdu, and lives worth knowing"),
}
enum class ReadKind(val label: String) {
    NOTICE("A notice"), MESSAGE("Messages"), LETTER("A letter"), RECIPE("A recipe"), JOKES("Jokes"), STORY("A story"), TALE("An old tale"), HOWTO("How it's done"), LIFE("A life"),
    DIARY("A diary"), REVIEW("A review"), SCIENCE("Science"), HISTORY("History"), ESSAY("An essay"), NEWS("News"), TALK("An interview")
}

/** One thing to read. [side] is the language whose words it leans on, "hi" or "ur", or null where it's what both say. [from] says whose the words or the story are, if not only ours. */
class Read internal constructor(val id: String, val step: ReadStep, val kind: ReadKind, val side: String?, val title: Line, private val rows: List<List<String>>, val from: Line?) {
    val key get() = "${Reads.PAGE}:$id"
    val lines: List<Line> by lazy { rows.map { it.line(0) } }
    /** About how long it is. The scripts divide words differently, and this is by the Devanagari. */
    val words: Int by lazy { rows.sumOf { r -> r[1].split(' ').count { w -> w.any { it in '\u0900'..'\u0963' } } } }
    /** What the learner kept while reading it, in the order of the text. */
    fun kept(kept: Collection<Kept>): List<Kept> { val at = (listOf(title) + lines).withIndex().associate { (i, l) -> l.ur to i }
        return kept.filter { it.line.ur in at }.sortedWith(compareBy({ at[it.line.ur] }, { it.line.ur.indexOf(it.word.ur) })) }
}

/** Things for adults to read alone, graded, in both scripts. The texts are in core/src/texts/reads.txt, and where they come from is in docs/graded-reading.md. */
object Reads {
    const val PAGE = "reads"
    private val file by lazy { HeldTexts("reads.txt") }
    val all: List<Read> by lazy { file.all("piece").map { (id, rows) ->
        val about = rows.first(); check(about[0] == "about") { "$id says nothing about itself" }
        Read(id, ReadStep.entries[about[1].toInt() - 1], ReadKind.valueOf(about[2].uppercase()), about[3].takeIf { it != "-" }, rows.single { it[0] == "title" }.line(1),
            rows.filter { it[0] !in setOf("about", "title", "from") }, rows.find { it[0] == "from" }?.line(1))
    } }
    fun find(id: String) = all.find { it.id == id }
    fun of(step: ReadStep) = all.filter { it.step == step }

    /** What to go on with: the next of the hardest step the learner has finished something in, then harder ones, then whatever is left. Null once all are read. */
    fun next(finished: Set<String>): Read? { val step = all.filter { it.key in finished }.maxOfOrNull { it.step.ordinal } ?: 0
        return all.filter { it.key !in finished }.let { left -> left.find { it.step.ordinal == step } ?: left.find { it.step.ordinal > step } ?: left.lastOrNull() } }

    /** One of step [step] that comes after [read] and isn't finished, or else any other of that step. */
    fun after(read: Read, step: ReadStep, finished: Set<String>): Read? { val at = all.indexOf(read)
        return (all.drop(at + 1) + all.take(at)).filter { it.step == step }.let { l -> l.find { it.key !in finished } ?: l.firstOrNull() } }
    /** What to offer after [read], as the learner found it: easier, much the same, and harder. */
    fun choices(read: Read, finished: Set<String>): List<Pair<String, Read>> = listOf("Something easier" to -1, "More like this" to 0, "Something harder" to 1)
        .mapNotNull { (label, by) -> ReadStep.entries.getOrNull(read.step.ordinal + by)?.let { after(read, it, finished) }?.let { label to it } }
}
