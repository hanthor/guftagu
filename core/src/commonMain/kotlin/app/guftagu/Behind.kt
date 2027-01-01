package app.guftagu

/** What sort of talk a recording is, which decides the questions that suit it. */
enum class BehindKind(val wire: String, val label: String, val sub: String) {
    STORY("story", "A story", "Somebody tells what happened"),
    TALK("talk", "A conversation", "People talk to each other"),
    SPEECH("speech", "A speech", "Somebody speaks to many people")
}

/** The sides from which to look at it, in order. */
enum class BehindSide(val wire: String, val label: String) { WHO("who", "Who are they?"), WHY("why", "Why do they say it like that?"), RIGHT("right", "Was it right?"), YOU("you", "And you?") }

/** One question to talk over. Its [id] is what a learner's list keeps it by. */
class BehindAsk(val id: String, val side: BehindSide, val line: Line)

/** What somebody told the learner about it, and on which day. */
data class FriendSaid(val day: Long, val text: String)

/**
 * Something that only a person can explain, kept to ask a friend: a question from the set by its id in [ask], or else what the learner put down in [note].
 * [recording] is where it came up, or "" for something heard elsewhere, and [at] the second in it, or below 0. It was kept on [day], comes up again from the day [next], and [clear] is set once it makes sense.
 */
data class ToAsk(val id: Int, val recording: String, val ask: String, val note: String, val at: Float, val day: Long, val next: Long, val said: List<FriendSaid> = emptyList(), val clear: Boolean = false) {
    val placed get() = at >= 0
    /** What is played so that the place makes sense by itself. */
    val from get() = maxOf(0f, at - LifeTalk.BEFORE)
    fun to(seconds: Float) = minOf(seconds, at + LifeTalk.AFTER)
}

/**
 * Talking over what really went on in a recording: who the people are to each other, why they say it like that, whether it was right, and what the other person would have done.
 * The questions are in core/src/texts/behind.txt. What nobody in the room can answer is kept, and comes up again another day, when there may be somebody to ask.
 */
object Behind {
    const val PAGE = "behind"
    /** The list of what to ask a friend, and one thing on it after a colon. */
    const val ASK = "askfriend"
    const val TEXTS = "behind.txt"
    const val LETTERS = 300
    /** The level from which a recording's own page leads here. */
    const val FROM = 4
    /** How many days something rests after it was put off, or after somebody explained it and it still isn't clear. */
    const val REST = 3
    /** How many recordings are offered to talk over. */
    const val RECENT = 6

    private val file by lazy { HeldTexts(TEXTS) }
    private val sets by lazy { BehindKind.entries.associateWith { k -> file.of(k.wire).map { r -> BehindAsk(r[0], BehindSide.entries.single { it.wire == r[1] }, r.line(2)) } } }
    fun asks(kind: BehindKind): List<BehindAsk> = sets.getValue(kind)
    fun asks(kind: BehindKind, side: BehindSide) = asks(kind).filter { it.side == side }
    /** The question with [id], or null if it's gone, or if the web version hasn't fetched the file yet. */
    fun find(id: String): BehindAsk? = if (id.isNotEmpty() && holdsText(TEXTS)) sets.values.firstNotNullOfOrNull { l -> l.find { it.id == id } } else null
    /** What to say to a friend when asking. */
    val asking: List<Line> get() = file.of("asking").map { it.line(0) }

    /** What [clip] seems to be. The learner can say otherwise: nothing in a recording shows that it is a speech. */
    fun kind(clip: Clip) = if (clip.roles.size > 1) BehindKind.TALK else BehindKind.STORY
    fun kind(wire: String) = BehindKind.entries.find { it.wire == wire }
    /** The name under which talking over [recording] is finished. For something heard elsewhere it is the kind's. */
    fun key(recording: String) = "$PAGE:$recording"
    /** The recordings heard last, those not talked over yet first. Only those that [has] are still here. */
    fun recent(finished: Map<String, Long>, has: (String) -> Boolean): List<String> =
        finished.entries.filter { it.key.startsWith(CLIP) && has(it.key.removePrefix(CLIP)) }.sortedByDescending { it.value }.map { it.key.removePrefix(CLIP) }.sortedBy { key(it) in finished }.take(RECENT)
    private const val CLIP = "clip:"

    /** The thing already kept from [recording] for the question [ask], if it isn't clear yet. Of things heard elsewhere, only what the learner calls them in [note] tells one from another. */
    fun kept(all: Collection<ToAsk>, recording: String, ask: String, note: String = "") = all.find { it.recording == recording && it.ask == ask && !it.clear && (recording.isNotEmpty() || it.note == note.trim().take(LETTERS)) }
    /** Keeps the question [ask], or what the learner says in [note], or only the place [at]. It waits at least until tomorrow. Null if there is nothing to keep, or it's there already. */
    fun keep(store: Store, recording: String, ask: String = "", note: String = "", at: Float = -1f): ToAsk? {
        val n = note.trim().take(LETTERS); val all = store.toAsk.values
        if (ask.isEmpty() && n.isEmpty() && at < 0 || ask.isNotEmpty() && kept(all, recording, ask, n) != null) return null
        return ToAsk((all.maxOfOrNull { it.id } ?: 0) + 1, recording, ask, n, at, store.day(), store.day() + 1).also(store::toAsk)
    }
    fun note(store: Store, id: Int, note: String) = change(store, id) { it.copy(note = note.take(LETTERS)) }
    /** Somebody explained it. Unless that made it clear, it comes up again, for somebody else may see it differently. */
    fun told(store: Store, id: Int, text: String) { val t = text.trim().take(LETTERS); if (t.isNotEmpty()) change(store, id) { it.copy(said = it.said + FriendSaid(store.day(), t), next = store.day() + REST) } }
    fun clear(store: Store, id: Int, clear: Boolean) = change(store, id) { it.copy(clear = clear, next = if (clear) it.next else store.day() + 1) }
    fun later(store: Store, id: Int) = change(store, id) { it.copy(next = store.day() + REST) }
    private fun change(store: Store, id: Int, f: (ToAsk) -> ToAsk) { store.toAsk[id]?.let { store.toAsk(f(it)) } }

    /** What is still to ask, longest kept first, and at the end what is clear. */
    fun order(all: Collection<ToAsk>) = all.sortedWith(compareBy({ it.clear }, { it.id }))
    /** What comes up today: what nobody has explained yet before what somebody has. */
    fun due(all: Collection<ToAsk>, today: Long) = all.filter { !it.clear && it.next <= today }.sortedWith(compareBy({ it.said.size }, { it.id }))
    fun today(store: Store): ToAsk? = due(store.toAsk.values, store.day()).firstOrNull()
}
