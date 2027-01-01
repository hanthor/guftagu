package app.guftagu

/** One thing a pair could do once they have chatted. Something from their own lists has its name in [line], and anything else in [title]. [page] opens it in the app and [web] on the web. */
class Chance(val id: String, val title: String, val line: Line?, val sub: String, val picture: String, val page: String, val web: String)

/**
 * What comes after the small talk, as docs/spec/phase-3.md sets it out under P3-18. By now a learner can chat for an hour, and would say only what they can say already.
 * So a session keeps its few minutes of small talk, and then offers something to do. Nothing is forced: they may chat on, and are offered something again later.
 */
object AfterChat {
    /** The level from which this is so. Before it, nobody can chat for long. */
    const val FROM = 3
    /** How long the small talk goes on before the page says that something else comes next, in seconds. Nothing is cut off. */
    const val CHAT = 300
    /** How many things are offered at a time. */
    const val FEW = 3
    /** What the other phone is told while the pair chooses, in the place of a question of [SmallTalk]. */
    const val ASK = "after-chat"

    fun due(store: Store) = store.settings.effectivePhase >= FROM
    /** What the guide is told. With [two] they have a phone of their own, and don't see what there is to choose from. */
    fun guide(two: Boolean = false): Line = SITTINGS.of("after chat").first { it[0] == if (two) "two" else "guide" }.line(1)

    /**
     * What to offer, best first. What the pair has on its lists leads, as they put it there to do it, and after it what the learner kept to ask a friend, once it comes up. Then come the things for two of the learner's level and those before it, down to [FROM]:
     * what they haven't tried, then what there is more of to do, then the rest. [all] is everything on the lists, and on the [web] only what is there is offered.
     */
    fun offers(all: List<OnList>, tally: Tally, web: Boolean = false): List<Chance> {
        val store = tally.store; val listed = Lists.next(all, store.chosen).firstOrNull()
        // Only these are counted: for other activities the web may not have the texts here.
        val road = (store.settings.effectivePhase downTo FROM).flatMap { n -> Road.ALL.filter { it.phase == n } }.filter { it.helper && it.enough > 0 && !(it.speaks && store.settings.listenOnly) && (it.onWeb || !web) && !(listed != null && it.start == Lists.PAGE) && ready(it.start, store) }
            .distinctBy { it.start }.map { RoadMark(it, it.count(tally)) }
        return listOfNotNull(listed?.let { l ->
            val step = Shared.next(l, store.event(l.id)); val at = if (step == Shared.DO) "" else ":${(l.next ?: l.kind.first).ordinal}"
            Chance(l.id, "", l.guide.line, step, l.kind.picture, "${Events.STEP}:${l.id}$at", "/events?n=${l.id}")
        }, Behind.today(store)?.let { Chance(Behind.ASK, "Ask a friend", null, "You kept something that only a person can explain.", "voices", "${Behind.ASK}:${it.id}", "/askfriend?n=${it.id}") }) + road.sortedBy { if (it.n == 0) 0 else if (!it.enough) 1 else 2 }.map { m -> Chance(m.step.start, m.step.title, null, m.step.sub, m.step.picture, m.step.page(tally), m.step.web(tally)) }
    }
    /** Whether there is anything to do on [page] yet. Some begin with what was recorded elsewhere. */
    private fun ready(page: String, store: Store) = when (page) { AskMore.PAGE -> store.lives.isNotEmpty(); Sentences.PAGE -> store.told.isNotEmpty(); PassOn.PAGE -> store.tales.isNotEmpty(); else -> true }
    /** Those to show after [turn] taps on "Other ideas", going round. */
    fun few(offers: List<Chance>, turn: Int, n: Int = FEW): List<Chance> = if (offers.size <= n) offers else List(n) { offers[(turn * n + it) % offers.size] }
}
