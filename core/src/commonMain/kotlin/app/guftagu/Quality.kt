package app.guftagu

/** How the speaker sounded to a listener. */
enum class Sounded { TALKING, STIFF, READ }

/** What listeners who send in their answers said of one recording, counted. */
data class Said(val talking: Int = 0, val stiff: Int = 0, val read: Int = 0) {
    /** Enough of them to go by. */
    val settled get() = talking + stiff + read >= 3
}
/** What the voting service last said. Empty, with [on] false, for everyone who hasn't chosen to take part. */
data class Crowd(val on: Boolean = false, val said: Map<String, Said> = emptyMap(), val hidden: Set<String> = emptySet(),
                 /** How much harder learners found a recording than it measures, on the scale of [Ability]; below 0 for easier. */ val hard: Map<String, Float> = emptyMap())

/** Which recordings are worth hearing, as far as anyone has said. It moves recordings up and down; only a reported fault hides one. */
object Quality {
    /** Days of practice before someone taking part is given recordings that nobody has judged yet. */
    const val SETTLING = 14

    /**
     * How far back each recording goes for this learner, in seconds of length, like the rest of [Aim.miss].
     * Their own answer counts first, then other listeners', and last [doubts], the ones a program thinks were read aloud.
     */
    fun sink(store: Store, doubts: Set<String>): (String) -> Float {
        val crowd = store.crowd; val today = store.day()
        // Every fifth day goes to one nobody has judged, or nothing new ever would be.
        val explore = crowd.on && today % 5 == 2L && (store.days.keys.minOrNull() ?: today) <= today - SETTLING
        return { id ->
            val own = store.heard[id]?.sounded; val said = crowd.said[id]?.takeIf { it.settled }
            when {
                own != null -> if (own == Sounded.READ) 60f else if (own == Sounded.STIFF) 15f else 0f
                said != null -> 50f * (said.read + said.stiff / 2f) / (said.talking + said.stiff + said.read) + if (explore) 60 else 0
                else -> (if (id in doubts) 20f else 0f) + if (crowd.on && !explore) 30 else 0
            }
        }
    }

    /** Whether to ask how the speaker of [id] sounded: from the third recording on, after about one in four, and every other time for a doubtful one. Never twice. */
    fun ask(store: Store, id: String, doubts: Set<String>): Boolean {
        if (isPrivateClipId(id)) return false
        val before = store.finished.keys.count { it.startsWith("clip:") && it != "clip:$id" }
        return store.heard[id]?.sounded == null && before >= 2 && (before % 4 == 2 || id in doubts && before % 2 == 0)
    }
}
