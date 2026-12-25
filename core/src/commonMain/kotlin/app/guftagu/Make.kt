package app.guftagu

/** One thing to do: how you're told to, what it is called, and how you say that you're doing it. */
data class MakeStep(val told: Line, val cue: Line, val doing: Line)
/** What somebody gets wrong, and one way to put them right. */
data class Mistake(val wrong: Line, val right: Line)

/**
 * Something made by hand in three rounds: do it as you're told, say it as you do it, then teach somebody who gets it wrong. From make.txt, where ">" is
 * what is made, "*" what it needs, "=" a step with its "~" name and "+" what you say while doing it, "!" a slip with "-" the answer, and "." the last word.
 */
class Make(val id: String, val label: String, private val body: List<String>) {
    constructor(text: String) : this(
        Content.blocks(text).first().first[0],
        Content.blocks(text).first().first.getOrNull(1) ?: "Make chai",
        Content.blocks(text).first().second,
    )

    private fun of(c: Char) = body.filter { it[0] == c }.map { Content.line(Content.cells(it.drop(1))) }
    val title = of('>').single()
    val needs = of('*').single()
    val steps = of('=').zip(of('~').zip(of('+'))) { told, (cue, doing) -> MakeStep(told, cue, doing) }
    /** Asked by a younger man, who is told to with tum. */
    val slips = of('!').zip(of('-')) { wrong, right -> Mistake(wrong.copy(man = true), right) }
    val thanks = of('.').single().copy(man = true)

    fun finishKey(part: String) = if (id == "chai") "chai:$part" else "make:$id:$part"
    fun route(part: String? = null) = when {
        id == "chai" && part == null -> "chai"
        id == "chai" -> "chai:$part"
        part == null -> "make:$id"
        else -> "make:$id:$part"
    }

    companion object {
        fun readAll(text: String): List<Make> = Content.blocks(text).map { (h, body) ->
            Make(h[0], h.getOrNull(1) ?: if (h[0] == "chai") "Make chai" else h[0], body)
        }
    }
}
