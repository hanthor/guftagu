package app.guftagu

import kotlinx.serialization.json.*

/** A story that came up by itself while a recording was talked about: [from] one second [to] another of that talk, and what it's about in the learner's words. */
data class Inner(val from: Float, val to: Float, val name: String = "") { val seconds get() = to - from }

/**
 * What makes a private recording a talk about another: [of] is the other one's id, which can be a talk itself. [stories] are those told inside it, in order, and no two overlap.
 * [open] is where a story began that is still being told, or below 0. All of it is kept with the recording, so it is in no backup.
 */
data class Discussion(val of: String, val stories: List<Inner> = emptyList(), val open: Float = NONE) {
    val telling get() = open >= 0
    /** Whether a story can begin [at] this second, which is so anywhere but inside another. */
    fun free(at: Float) = !telling && stories.none { at >= it.from && at < it.to }
    /** A story has begun. Nobody notices that at its first word, so it is taken from a little earlier. */
    fun begin(at: Float) = if (!free(at)) this else copy(open = maxOf(0f, at - LEAD, stories.filter { it.to <= at }.maxOfOrNull { it.to } ?: 0f))
    /** It is over. One that would last no time at all was a slip of the finger. */
    fun end(at: Float): Discussion {
        if (!telling) return this
        val to = minOf(at, stories.filter { it.from >= open }.minOfOrNull { it.from } ?: at)
        return copy(stories = if (to - open < SHORT) stories else (stories + Inner(open, to)).sortedBy { it.from }, open = NONE)
    }
    fun name(n: Int, name: String) = copy(stories = stories.mapIndexed { i, s -> if (i == n) s.copy(name = name.take(LETTERS)) else s })
    /** Lets story [n] begin a little earlier, as far as the one before it. */
    fun earlier(n: Int) = copy(stories = stories.mapIndexed { i, s -> if (i == n) s.copy(from = maxOf(0f, s.from - LEAD, stories.getOrNull(i - 1)?.to ?: 0f)) else s })
    /** And end a little later, as far as the next one or [seconds], where the talk ends. */
    fun later(n: Int, seconds: Float) = copy(stories = stories.mapIndexed { i, s -> if (i == n) s.copy(to = maxOf(s.to, minOf(s.to + LEAD, stories.getOrNull(i + 1)?.from ?: seconds, seconds))) else s })
    fun drop(n: Int) = copy(stories = stories.filterIndexed { i, _ -> i != n })

    fun json(): JsonObject = buildJsonObject {
        put("of", of); put("stories", JsonArray(stories.map { s -> buildJsonObject { put("from", s.from); put("to", s.to); put("name", s.name) } }))
    }

    companion object {
        const val NONE = -1f
        /** How much earlier than the tap a story is taken to have begun, and how far one more tap moves its beginning or end. */
        const val LEAD = 5f
        const val SHORT = 6f
        const val LETTERS = 80
        /** Null if it says of no recording that it is about it. */
        fun of(o: JsonObject): Discussion? = o["of"]?.jsonPrimitive?.contentOrNull?.ifEmpty { null }?.let { id ->
            Discussion(id, o["stories"]?.jsonArray.orEmpty().map { it.jsonObject }.map { s -> Inner(s["from"]?.jsonPrimitive?.floatOrNull ?: 0f, s["to"]?.jsonPrimitive?.floatOrNull ?: 0f, s["name"]?.jsonPrimitive?.contentOrNull.orEmpty()) }.filter { it.to > it.from }.sortedBy { it.from })
        }
    }
}

/** Playing somebody's recording to them and talking it through, while a second recording keeps all of it. */
object Discussions {
    /** The page where one is recorded, before the id of the recording it is about, and the page of one, before its own id. */
    const val PAGE = "discuss"
    const val ONE = "discussed"
    /** The longest a recording can be, in seconds. The talk goes on in another. */
    const val MOST = PairProtocol.MAX_AUDIO_SECONDS

    /** The talks about the recording [id], in the order they were had. */
    fun of(stories: Collection<PrivateStory>, id: String) = stories.filter { it.discussion?.of == id }.sortedBy { it.createdAt }
    /** Those, and the talks about them in turn. Pieces of [id] can be heard in every one. */
    fun all(stories: Collection<PrivateStory>, id: String): List<PrivateStory> {
        val found = mutableListOf<PrivateStory>(); val seen = mutableSetOf(id); var next = listOf(id)
        while (next.isNotEmpty()) { val more = next.flatMap { of(stories, it) }.filter { seen.add(it.id) }; found += more; next = more.map { it.id } }
        return found
    }
}
