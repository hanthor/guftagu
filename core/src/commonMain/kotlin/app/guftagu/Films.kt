package app.guftagu

/** What a learner and a helper do with one scene, in this order. */
enum class FilmStep(val label: String, val sub: String) {
    LOOK("Watch with the sound off", "Tell your helper everything you can see: who is there, where they are, what they do. Ask for the words you're missing."),
    HEAR("Now with the sound", "Watch it again, without subtitles. Say what you understood before you ask."),
    CLEAR("Clear it up", "Go back, a little at a time. Your helper says each hard part slowly, or in easier words."),
    WHY("Ask why", "Now ask about what nobody says in the film: customs, feelings, jokes."),
}
enum class FilmKind(val label: String) { FILM("Film"), SHORT("Short film"), SERIAL("Serial") }
/** What it takes to watch it where the link leads. */
enum class FilmAccess(val label: String) { FREE("Free to watch"), PAID("With a subscription"), APP("In a free app"), SEE("See who has it where you are") }

class FilmScene(val title: Line, val look: Line, val hear: Line, val why: Line) {
    /** The question for a step. Clearing up has none: what was hard is different for everyone. */
    fun ask(step: FilmStep): Line? = when (step) { FilmStep.LOOK -> look; FilmStep.HEAR -> hear; FilmStep.CLEAR -> null; FilmStep.WHY -> why }
}
/** A film or serial outside the app. [care] says what to know before choosing it, and [whole] is for when it is over. */
class Film(val id: String, val year: Int, val kind: FilmKind, val urdu: Boolean, private val size: Int?, private val firstOnly: Boolean,
    val title: Line, val by: Line, val about: Line, val care: Line?, val place: Line, val url: String, val access: FilmAccess, val scenes: List<FilmScene>, val whole: List<Line>) {
    val key get() = "${Films.PAGE}:$id"
    fun key(scene: Int) = "$key:$scene"
    fun isDone(scene: Int, finished: Set<String>) = key(scene) in finished
    /** The scene to go on with. Those after it aren't named, so as not to give the story away. Null once all are done. */
    fun next(finished: Set<String>): Int? = scenes.indices.firstOrNull { !isDone(it, finished) }
    fun named(scene: Int, finished: Set<String>) = isDone(scene, finished) || scene == next(finished)
    /** How long it is, with the number that goes in it. */
    val length: Pair<String, Int>? get() = size?.let { (if (kind != FilmKind.SERIAL) "%d minutes" else if (firstOnly) "Episodes in the first season: %d" else "Episodes: %d") to it }
}

/** Films and serials to go through scene by scene with someone who speaks the language, from core/src/texts/films.txt. */
object Films {
    const val PAGE = "cinema"
    /** When the links and what they cost were last looked at. */
    const val CHECKED = "31.12.2026"
    private val file by lazy { HeldTexts("films.txt") }
    private val steps by lazy { file.of("steps").groupBy({ l -> FilmStep.entries.first { it.name.equals(l[0], true) } }) { it.line(1) } }
    val all: List<Film> by lazy { file.all("film").map { (id, lines) -> film(id, lines) } }
    fun find(id: String) = all.find { it.id == id }
    /** What the learner can say to their helper at a step, whatever the film. */
    fun say(step: FilmStep): List<Line> = steps.getValue(step)
    /** Those in Hindi and those in Urdu, the learner's own side first. */
    fun shelves(settings: Settings): List<Pair<String, List<Film>>> = listOf("In Hindi" to all.filter { !it.urdu }, "In Urdu" to all.filter { it.urdu }).let { if (settings.effectiveSpectrum > 2) it.reversed() else it }

    private fun film(id: String, lines: List<List<String>>): Film {
        fun row(what: String) = lines.first { it[0] == what }
        val fact = row("fact"); val where = row("where")
        val scenes = lines.indices.filter { lines[it][0] == "scene" }.map { at ->
            fun part(n: Int, what: String) = lines[at + n].also { check(it[0] == what) { "$id: $what is missing after ${lines[at][4]}" } }.line(1)
            FilmScene(lines[at].line(1), part(1, "look"), part(2, "hear"), part(3, "why"))
        }
        return Film(id, fact[1].toInt(), FilmKind.valueOf(fact[2].uppercase()), fact[3] == "ur", fact.getOrNull(4)?.toIntOrNull(), fact.getOrNull(5) == "first",
            row("title").line(1), row("by").line(1), row("about").line(1), lines.find { it[0] == "care" }?.line(1),
            Line(where[1], where[2], where[3], where[3]), where[4], FilmAccess.valueOf(where[5].uppercase()), scenes, lines.filter { it[0] == "whole" }.map { it.line(1) })
    }
}
