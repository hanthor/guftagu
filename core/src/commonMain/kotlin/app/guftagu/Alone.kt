package app.guftagu

/** One thing to do that stands in for something a helper would do. [route] is its page in the app, [web] on the web, and [name] what screens call it. The learner speaks in it if [speaks]. */
data class StandIn(val route: String, val web: String, val name: String, val speaks: Boolean, val why: Line)

/**
 * For someone with nobody to practise with ([Settings.alone]): what stands in for a helper at each level, and what shows that a level is behind them.
 * It explains. What to do each day is for [Guide], which then leaves out what takes two, and whom to look for is in [Meeting].
 */
object Alone {
    const val PAGE = "alone"
    /** The file in core/src/texts, which the web version fetches when the page opens. */
    const val TEXTS = "alone.txt"
    private val texts by lazy { HeldTexts(TEXTS) }

    /** What stands in for a helper at [level]. Someone who only listens for now isn't sent to speak. */
    fun standIns(level: Int, listenOnly: Boolean = false): List<StandIn> =
        texts.of("level $level").map { StandIn(it[0], it[1], it[2], it[3] == "say", it.line(4)) }.filter { !listenOnly || !it.speaks }
    /** What someone can do by the end of [level], as [LevelCheck] asks of them; null for the last level, which has no end. */
    fun end(level: Int): Line? = texts.of("ends").find { it[0] == "$level" }?.line(1)
}
