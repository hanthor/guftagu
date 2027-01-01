package app.guftagu

/** Something to try with a newer learner: what to do, and something to [say] when it comes to it. */
data class NewerIdea(val id: String, val todo: Line, val say: Line)

/** What a speaker could record. It is easy enough for someone at the first levels if it is [easy]. [ask] is how to ask for it. */
data class NewerSubject(val id: String, val easy: Boolean, val label: String, val pic: String, val ask: Line)

/** Whom a recording is for: the learner, or somebody newer. */
enum class NewerFor(val wire: String, val label: String) { OTHER("other", "For someone newer"), ME("me", "For me") }

/**
 * Becoming someone's guide: lending a hand to a newer learner, and asking speakers to record. The learner brings people to speakers, and doesn't stand in for one.
 * Everything passes between people who know each other, in messages they send themselves. Nothing is published, nobody is matched with a stranger, and who it is about is never asked.
 * Only what was tried is kept, in [Store.begun]. That says nothing about anyone, so it goes along in a backup.
 */
object Newer {
    /** The page with all of it, and with a level after it, what helps somebody there. */
    const val PAGE = "newer"
    /** After that name: asking a speaker to record. */
    const val ASK = "ask"
    const val TITLE = "Be someone's guide"
    const val SUB = "Lend a hand to someone newer, and ask speakers to record"
    /** The file in core/src/texts, which the web version fetches when the page opens. */
    const val TEXTS = "newer.txt"
    /** The levels somebody newer can be at. */
    val LEVELS = 1..5
    /** The most activities to send at once. More would be a list and no advice. */
    const val MOST = 5
    private const val TRIED = "$PAGE:"
    private const val SITE = "https://guftagu.org"
    private val texts by lazy { HeldTexts(TEXTS) }

    /** What to try with somebody at [level]: what belongs there first, then what suits everyone. */
    fun ideas(level: Int): List<NewerIdea> = (texts.of("level $level") + texts.of("every")).map { NewerIdea(it[0], it.line(1), it.line(5)) }
    /** The same with what the learner hasn't tried yet first. */
    fun ideas(level: Int, store: Store): List<NewerIdea> = ideas(level).sortedBy { tried(it.id, store) }
    fun tried(id: String, store: Store) = TRIED + id in store.begun
    fun attempt(id: String, store: Store) = store.begin(TRIED + id)
    /** How many different things they have done for others. */
    fun count(store: Store) = store.begun.keys.count { it.startsWith(TRIED) }

    /** The activities of [level] that can be sent as a link, those the learner did themselves first. Who it's for may speak and may have a guide, whatever the learner does. */
    fun helped(level: Int, tally: Tally): List<RoadMark> = Road.ALL.filter { it.phase == level && it.onWeb }.map { RoadMark(it, it.count(tally)) }.sortedBy { it.n == 0 }.distinctBy { it.step.link }
    /** What to send a newer learner: [picked] by their links, in the order of the level. [say] puts a text in the language of the app. */
    fun start(level: Int, picked: Set<String>, say: (String) -> String): String =
        (listOf(say("These helped me when I was where you are. Try one at a time, and keep the ones you like.")) + Road.ALL.filter { it.phase == level && it.onWeb && it.link in picked }.distinctBy { it.link }.map { say(it.title) + "\n" + SITE + it.link }).joinToString("\n\n")

    /** What a speaker could record. For somebody newer the easiest come first, and for the learner the fullest. */
    fun subjects(whom: NewerFor): List<NewerSubject> = texts.of("subjects").map { NewerSubject(it[0], it[1] == "new", it[2], it[3], it.line(4)) }.sortedBy { it.easy == (whom == NewerFor.ME) }
    /** The message that asks a speaker: who is asking and why, what for, and what becomes of it. */
    fun message(whom: NewerFor, subject: NewerSubject): List<Line> = listOf(part("hello", whom), subject.ask, part("after", whom))
    private fun part(name: String, whom: NewerFor) = texts.of(name).first { it[0] == whom.wire }.line(1)
    /** That message as text in the [script] the speaker reads, from a man or a woman. */
    fun text(message: List<Line>, script: String, woman: Boolean) = message.joinToString("\n\n") { l -> l.forSpeaker(woman).let { when (script) { "ur" -> it.ur; "ro" -> it.ro; else -> it.hi } } }
}
