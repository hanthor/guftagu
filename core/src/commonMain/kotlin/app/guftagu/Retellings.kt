package app.guftagu

/** The three ways a helper tells a finished picture story in the past: all that was talked about, a picture at a time; straight through; and with the pictures put away. */
enum class Way(val label: String) { DETAIL("Slowly, picture by picture"), FLOW("Straight through"), MEMORY("From memory") }

/** One of a helper's tellings: the session it is from, a [page] of the story, and [turns], the seconds at which the picture was turned while they spoke, so that the pictures can follow the voice again. */
data class Retold(val set: String, val page: String, val way: Way, val turns: List<Float> = emptyList()) {
    /** Which picture was being told [at] this many seconds. */
    fun pageAt(at: Float) = turns.count { it <= at }
    /** When picture [n] begins, or null if they didn't get as far. */
    fun start(n: Int) = if (n == 0) 0f else turns.getOrNull(n - 1)
}

/** A picture story told in the past, once the two of them have made it up: a helper records it three times, and the learner hears each with its pictures and then tells it back. */
object Retellings {
    /** What the id of each recording begins with. */
    const val PREFIX = "${PRIVATE_PREFIX}past_"
    /** The page where they are heard, and the one where the learner tells the story. */
    const val PAGE = "past"
    const val TELL = "tellback"
    /** What a [Telling] of a picture story has as its round, before a page of the story. */
    private const val ROUND = "past:"
    private const val STEP = "past"

    fun mine(id: String) = id.startsWith(PREFIX)
    /** The same for the same way in the same session, so that telling it again takes the place of the first try. */
    fun id(set: String, way: Way) = PREFIX + set.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '_' }.take(40) + "_${way.ordinal + 1}"

    fun write(turns: List<Float>) = turns.joinToString(",") { (it * 10).toInt().toString() }
    /** Only times that go forward. */
    fun read(text: String) = text.split(',').mapNotNull { it.toIntOrNull() }.fold(emptyList<Int>()) { l, t -> if (t >= (l.lastOrNull() ?: 0)) l + t else l }.map { it / 10f }

    /** What a recording is called when it goes to the learner's phone, and what it was, once there. */
    fun step(way: Way, turns: List<Float>) = "$STEP:${way.name.lowercase()}:${write(turns)}"
    fun sent(sessionId: String, step: String, page: String): Retold? {
        val p = step.split(':'); if (p.size != 3 || p[0] != STEP || page.isEmpty()) return null
        val way = Way.entries.find { it.name.lowercase() == p[1] } ?: return null
        return Retold(sessionId, page, way, read(p[2]).take(NewWords.pages(page).size - 1))
    }

    /** The tellings of one session, in the order to hear them. */
    fun of(stories: List<PrivateStory>, set: String) = stories.filter { it.retold?.set == set }.sortedBy { it.retold!!.way }
    /** The sessions that have any, the newest first. */
    fun sets(stories: List<PrivateStory>) = stories.filter { it.retold != null }.groupBy { it.retold!!.set }.values.sortedByDescending { l -> l.maxOf { it.createdAt } }.map { l -> l.sortedBy { it.retold!!.way } }

    private val ASK = Line("ان تصویروں کی کہانی سنائیے۔ کیا ہوا تھا؟", "इन तस्वीरों की कहानी सुनाइए। क्या हुआ था?", "in tasveeron ki kahaani sunaaiye. kya hua tha?", "Tell the story of these pictures. What happened?")
    /** What helps a story along. */
    val HELPERS = listOf("ek din", "uske baad", "itne mein", "aakhir mein")

    /** The learner's own telling of the story that [page] is from. The story's first page stands for all of it, so that every session with the same story asks for the same one. */
    fun prompt(page: String) = Prompt(ROUND + NewWords.pages(page).first(), ASK, emptySet())
    fun asked(round: String?): Prompt? = round?.takeIf { it.startsWith(ROUND) }?.let { Prompt(it, ASK, emptySet()) }
    /** The pictures of the story told in [round], or none if it is about something else. */
    fun pages(round: String?): List<String> = round?.takeIf { it.startsWith(ROUND) }?.let { NewWords.pages(it.removePrefix(ROUND)) }.orEmpty()
    /** The learner's latest telling of the story that [page] is from. */
    fun last(all: Collection<Telling>, page: String): Telling? = prompt(page).id.let { id -> all.filter { it.round == id }.maxByOrNull { it.id } }
}
