package app.guftagu

/** Something the app has all the pieces for: the part of life in [Sprints] it belongs to, its drawing, and what its everyday event and its role-play are called. */
data class WeeksPick(val id: String, val domain: String, val picture: String, val event: String, val play: String)

/** What is done for one situation, in the order that suits it: the learner first, then the guide, then the real thing. */
enum class WeeksStep(val title: String, val sub: String) {
    WORDS("Collect the words", "Ask different people what everything there is called, and make a list of it."),
    SAY("Say it your own way first", "Tell what you'd say there, gaps and all. Then go through it with your guide."),
    STEPS("Hear how it goes", "Your guide tells it step by step, and you tell it back."),
    PLAY("Act it out, in both parts", "First your guide is you. Then you're yourself."),
    GO("Go there", "The real thing, with your guide beside you if they can come."),
    TALK("Talk it over", "Afterwards, go back over it together: what happened, and what was said.")
}

/**
 * A few weeks on one situation. [id] is that of a [WeeksPick], or of the learner's own, which is called [text]. [event] and [play] are what its everyday event and its role-play are kept under, [list] the id of its [LifeList], or 0,
 * [at] when it was begun, and [note] what the learner still wants to work on.
 */
data class WeeksPlan(val id: String, val text: String, val event: String, val play: String, val at: Long, val list: Long = 0, val note: String = "")

/** Plans for one situation from the learner's life. They hold no activities of their own: each step opens one from an earlier level, and is done when that is done there. */
object Weeks {
    /** The page with all of them. After its name may come the id of one. */
    const val PAGE = "weeks"
    /** What opens the learner's own telling of one. */
    const val TELL = "weeks-say"
    /** The file in core/src/texts, which the web version fetches when a page opens. */
    const val TEXTS = "weeks.txt"
    /** How long a note may be. */
    const val LETTERS = 240
    const val TITLE = "A few weeks on one part of life"
    const val SUB = "The mechanic, the hairdresser, a few words at a wedding: stay with one until it's easy"
    private const val ROUND = "weeks-"
    /** What the learner's own ones begin with. */
    private const val MINE = "w"
    private val texts by lazy { HeldTexts(TEXTS) }

    val picks: List<WeeksPick> by lazy { texts.of("situations").map { WeeksPick(it[0], it[1], it[2], it[3], it[4]) } }
    fun key(p: WeeksPlan) = "$PAGE:${p.id}"
    fun begin(p: WeeksPick, now: Long, note: String = "") = WeeksPlan(p.id, "", p.event, p.play, now, note = note)
    /** A situation of the learner's own, or null if they gave it no name. */
    fun begin(text: String, now: Long, all: Collection<WeeksPlan>, note: String = ""): WeeksPlan? {
        val t = text.trim().take(Lists.LETTERS); if (t.isEmpty()) return null
        val id = MINE + generateSequence(now) { it + 1 }.first { n -> all.none { it.id == MINE + n } }
        return WeeksPlan(id, t, Lists.own(id, "event"), id, now, note = note)
    }
    /** What it is called, or null if its event is gone, or if the web version hasn't fetched that yet. One of the learner's own is as they wrote it. */
    fun title(p: WeeksPlan, content: Content): Line? = if (p.text.isNotEmpty()) p.text.let { Line(it, it, it, it) } else content.interviews.find { it.id == p.event }?.line
    /** The day on which they went, as it is called on the list of [ListKind.DAYS]. */
    fun day(p: WeeksPlan) = Lists.own(p.id, "day")

    /** Where the parts of life that matter most come first, by what the learner said of them in [Sprints]. Those with a plan already are left out. */
    fun offers(store: Store): List<WeeksPick> { val order = (listOf(Sprints.activeDomain(store.sprint)) + Sprints.ranked(store.sprint).map { it.first }).map { it.id }.distinct()
        return picks.filter { it.id !in store.weeks }.sortedBy { order.indexOf(it.domain) } }
    /** Those begun: what was taken up last leads, and what is finished comes last. */
    fun order(store: Store) = store.weeks.values.sortedWith(compareBy({ next(it, store) == null }, { -it.at }))

    private fun told(round: String, store: Store) = store.told.values.any { it.round == round }
    private fun gone(event: String, store: Store) = Events.key(event) in store.finished || told(Events.round(event), store)
    fun did(p: WeeksPlan, step: WeeksStep, store: Store): Boolean = when (step) {
        WeeksStep.WORDS -> store.lifeLists[p.list]?.did(ListStep.MORE) == true
        WeeksStep.SAY -> told(round(p.id), store)
        WeeksStep.STEPS -> gone(p.event, store)
        WeeksStep.PLAY -> "${Swaps.ONE}:${p.play}" in store.finished
        WeeksStep.GO -> Shared.over(store.event(day(p))) || gone(day(p), store)
        WeeksStep.TALK -> gone(day(p), store)
    }
    /** What to do next, or null when all of it is done. Any other can be opened before. */
    fun next(p: WeeksPlan, store: Store) = WeeksStep.entries.firstOrNull { !did(p, it, store) }

    /** Gives the page of the activity for [step], and puts there first what it needs: a list, or a line on the pair's lists. [name] is what the learner sees the situation called. */
    fun open(p: WeeksPlan, step: WeeksStep, store: Store, name: String, now: Long): String = when (step) {
        WeeksStep.WORDS -> {
            val list = store.lifeLists[p.list] ?: LifeLists.begin(name, "part", now, store.lifeLists.values)!!.also { store.lifeList(it); store.weeks(p.copy(list = it.id)) }
            "${LifeLists.ONE}:${list.id}"
        }
        WeeksStep.SAY -> "$TELL:${p.id}"
        WeeksStep.STEPS -> { if (p.text.isNotEmpty()) put(Idea(p.event, ListKind.EVENTS, p.text, "", now), store); "${Events.STEP}:${p.event}" }
        WeeksStep.PLAY -> "${Swaps.ONE}:${p.play}"
        WeeksStep.GO, WeeksStep.TALK -> { put(Idea(day(p), ListKind.DAYS, p.text, if (p.text.isEmpty()) p.event else "", now), store); "${Events.STEP}:${day(p)}" }
    }
    private fun put(idea: Idea, store: Store) { if (idea.id !in store.ideas) store.list(idea) }

    /** The role-play with [id]: one from the app, or the cards that suit any situation of the learner's own. */
    fun play(id: String, store: Store, content: Content): RolePlay? = content.rolePlays.find { it.id == id } ?: store.weeks[id]?.takeIf { it.text.isNotEmpty() && holdsText(TEXTS) }?.let { p ->
        val l = texts.of("own").map { it.line(0) }
        RolePlay(id, 6, "", title(p, content)!!, l[0], listOf(1, 5).map { RolePart(l[it], l[it + 1], listOf(l[it + 2], l[it + 3])) })
    }

    /** What the learner's own telling answers, as [Telling.round] has it. */
    fun round(id: String) = ROUND + id
    /** The plan that [round] belongs to, if it belongs to one. */
    fun of(round: String) = if (round.startsWith(ROUND)) round.removePrefix(ROUND) else null
    fun asked(round: String?, store: Store, content: Content): Prompt? = of(round.orEmpty())?.let { store.weeks[it] }?.let { p -> title(p, content)?.let { t ->
        Prompt(round(p.id), Line("${t.ur}: ${SAY.ur}", "${t.hi}: ${SAY.hi}", "${t.ro}: ${SAY.ro}", "${t.en}: ${SAY.en}"), emptySet()) } }
    /** The latest telling of it, or null. */
    fun last(store: Store, id: String) = store.told.values.filter { it.round == round(id) }.maxByOrNull { it.id }
    private val SAY = Line("وہاں کیا کیا کہنا ہوگا؟ ایسے بولیے جیسے آپ وہیں ہوں۔", "वहाँ क्या-क्या कहना होगा? ऐसे बोलिए जैसे आप वहीं हों।", "wahaan kya-kya kehna hoga? aise boliye jaise aap wahin hon.", "what will you have to say there? Speak as if you were there.")
}
