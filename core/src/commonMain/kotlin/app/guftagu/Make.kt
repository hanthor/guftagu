package app.guftagu

/** One thing to do: how you're told to, what it is called, and how you say that you're doing it. */
data class MakeStep(val told: Line, val cue: Line, val doing: Line)
/** What somebody gets wrong, and one way to put them right. */
data class Mistake(val wrong: Line, val right: Line)

/**
 * Something made by hand in three rounds: do it as you're told, say it as you do it, then teach somebody who gets it wrong. From make.txt, where ">" is
 * what is made, "*" what it needs, "=" a step with its "~" name and "+" what you say while doing it, "!" a slip with "-" the answer, and "." the last word.
 */
class Make(text: String) {
    private val body = Content.blocks(text).single().second
    private fun of(c: Char) = body.filter { it[0] == c }.map { Content.line(Content.cells(it.drop(1))) }
    val title = of('>').single()
    val needs = of('*').single()
    val steps = of('=').zip(of('~').zip(of('+'))) { told, (cue, doing) -> MakeStep(told, cue, doing) }
    /** Asked by a younger man, who is told to with tum. */
    val slips = of('!').zip(of('-')) { wrong, right -> Mistake(wrong.copy(man = true), right) }
    val thanks = of('.').single().copy(man = true)
}
