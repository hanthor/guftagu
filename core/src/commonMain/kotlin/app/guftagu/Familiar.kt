package app.guftagu

/** Where a place or a thing is found, to choose one by. */
enum class FamiliarSpot(val wire: String, val label: String) {
    HOME("home", "At home"), NEAR("near", "Near home"), WAY("way", "From one place to another"), HOLD("hold", "Things to hold and use")
}

/**
 * Places that the learner and the helper both know, and things that they can both hold. The helper goes through one of them in words, and that is recorded.
 * They go through the steps of [Events], in words that suit them; see [Lists.step].
 */
object Familiar {
    const val PAGE = "known"

    fun all(content: Content) = content.interviews.filter { it.spot != null }
    /** Those at [spot]: what the pair is in the middle of leads, then what they said they both know. */
    fun at(spot: FamiliarSpot, content: Content, store: Store) = all(content).filter { it.spot == spot }
        .sortedBy { g -> store.event(g.id).let { if (it.done > 0 && Events.key(g.id) !in store.finished) 0 else if (it.lived) 1 else 2 } }

    /** What the pair can say about it before they begin, and what follows if they can't. */
    fun lived(kind: ListKind) = if (kind == ListKind.THINGS) "We have one here" else "We both know this place"
    fun notYet(kind: ListKind) = if (kind == ListKind.THINGS) "Fetch one first, or choose something else. It has to be in your hands." else "It's much easier to follow when you've both been there. If you haven't, go together first, or choose another."
}
