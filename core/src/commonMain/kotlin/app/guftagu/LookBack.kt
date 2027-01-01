package app.guftagu

/** A day on which a learner and a guide sat down together, and what the two said at its end: what went [well] and what to do [next], in a few words. */
data class Look(val day: Long, val well: String = "", val next: String = "")

/**
 * The end of a session with a guide, as docs/spec/phase-2.md sets it out under P2-05: up to five minutes in which either language may be used, about what went well and what to do next.
 * Every few sessions the learner also answers one question for a minute, always the same one, so that months later the recordings can be compared. Each is a [Telling], kept until they delete it.
 *
 * Several rounds on one day are one session. Only [Store.looks] knows of them, so a session that ended without looking back counts too.
 */
object LookBack {
    /** The page where the two look back, and its name among the things done. Opened as "[PAGE]:[TWO]", the guide has a phone of their own. */
    const val PAGE = "lookback"
    const val TWO = "two"
    /** The page with the minutes, the first beside the latest. */
    const val MINUTES = "minutes"
    /** How long the look back may take, in seconds. After that the page says so and nothing else happens. */
    const val MOST = 300
    /** How long a minute is. */
    const val MINUTE = 60
    /** A minute is recorded at the first look back, and then at every fourth session. */
    const val EVERY = 4
    /** The longest a note may be. */
    const val LETTERS = 200

    /** What the learner talks about for a minute. It stays the same, or there would be nothing to compare. */
    val ASK = Prompt("minute", Line("اپنے بارے میں بتائیے، اور یہ بھی کہ آج کل زندگی میں کیا چل رہا ہے۔", "अपने बारे में बताइए, और यह भी कि आजकल ज़िंदगी में क्या चल रहा है।", "apne baare mein bataaiye, aur yeh bhi ke aaj kal zindagi mein kya chal raha hai.", "Tell me about yourself, and what's going on in your life these days."), emptySet())

    /** What the guide is told. It may be read or heard, so it is in their language. */
    val GUIDE by lazy { SITTINGS.of("look back").first { it[0] == "guide" }.line(1) }
    /** What the two talk about, in the order of the page: "well", "stuck" and "next". */
    val QUESTIONS by lazy { SITTINGS.of("look back").filter { it[0] != "guide" }.map { it[0] to it.line(1) } }

    /** The two sat down together today. */
    fun met(store: Store) { val d = store.day(); if (d !in store.looks) store.look(Look(d)) }
    /** Keeps what they noted today. */
    fun keep(store: Store, well: String, next: String) = store.look(Look(store.day(), well.trim().take(LETTERS), next.trim().take(LETTERS)))
    fun finish(store: Store) { met(store); store.finish(PAGE) }
    /** Whether they have looked back today. */
    fun done(store: Store) = store.finished[PAGE] == store.day()
    /** What they wanted to do this time, as they said at the end of the session before today's, or "". A wish from before that one has had its chance. */
    fun wanted(store: Store): String = store.looks.values.filter { it.day < store.day() }.maxByOrNull { it.day }?.next.orEmpty()

    fun holds(t: Telling) = t.round == ASK.id
    /** The minutes so far, the earliest first. */
    fun minutes(store: Store): List<Telling> = store.told.values.filter(::holds).sortedBy { it.id }
    /** The one recorded today, if any. */
    fun today(store: Store): Telling? = minutes(store).lastOrNull { it.day == store.day() }
    /** Whether it's time for another. Somebody who only listens, or is still at the first level, isn't asked for any. */
    fun due(store: Store): Boolean {
        if (store.settings.listenOnly || store.settings.effectivePhase < 2) return false
        val last = minutes(store).lastOrNull() ?: return true
        return store.looks.keys.count { it > last.day } >= EVERY
    }
    /** A new minute of [seconds], to be kept with [Store.tell] once its sound is stored. It belongs to the first one. */
    fun minute(store: Store, seconds: Float) = Telling((store.told.keys.maxOrNull() ?: 0) + 1, store.day(), seconds.coerceIn(1f, MINUTE.toFloat()), first = minutes(store).firstOrNull()?.let { if (it.first in store.told) it.first else it.id } ?: 0, round = ASK.id)
}
