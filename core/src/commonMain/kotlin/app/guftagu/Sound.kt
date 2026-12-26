package app.guftagu

/** Which voice reads. [code] is the language of the phone voices that can be it. */
enum class Voice(private val code: String? = null) {
    LOADING, URDU("ur"), HINDI("hi"), BENGALI("bn"), NONE;

    /** Whether there is a voice to read with. */
    val reads get() = code != null

    /** The script of [line] this voice is given: the Hindi one the Devanagari, the others the first. */
    fun text(line: Line) = if (this == HINDI) line.hi else line.ur

    /** Whether [language], such as bn-IN, is one this voice reads. */
    fun speaks(language: String) = language.substringBefore('-') == code

    companion object {
        /** Whether a language whose settings name these [voices] is read in Bengali. */
        fun bengali(voices: List<String>) = voices.any(BENGALI::speaks)

        /**
         * The voices to try, best first, for a language whose settings name these [voices]. A Bengali one is read by Bengali voices only.
         * Otherwise it is Urdu and Hindi: the Hindi one unless [urduFirst].
         */
        fun wanted(voices: List<String>, urduFirst: Boolean, pakistanFirst: Boolean = false): List<Pair<Voice, String>> {
            if (bengali(voices)) return voices.filter(BENGALI::speaks).map { BENGALI to it }
            val urdu = if (pakistanFirst) listOf(URDU to "ur-PK", URDU to "ur-IN") else listOf(URDU to "ur-IN", URDU to "ur-PK")
            val hindi = listOf(HINDI to "hi-IN")
            return if (urduFirst) urdu + hindi else hindi + urdu
        }
    }
}
/** The voice is at character [char] of [text], which is [line] in one of its scripts. */
data class Spot(val line: Line, val text: String, val char: Int)

/** A voice an iPhone can read with. [man] is null when it doesn't say; a higher [quality] sounds better. */
data class PhoneVoice(val id: String, val language: String, val man: Boolean?, val quality: Int)

/** Which of the phone's voices reads what, for a language whose settings name these [languages]; see [Voice.wanted]. */
class Cast(all: List<PhoneVoice>, urduFirst: Boolean, languages: List<String> = emptyList(), pakistanFirst: Boolean = false) {
    private val order = compareBy<PhoneVoice>({ -it.quality }, { it.id })
    private val found = Voice.wanted(languages, urduFirst, pakistanFirst).map { it.first }.distinct()
        .map { v -> v to all.filter { v.speaks(it.language) }.sortedWith(order) }.firstOrNull { it.second.isNotEmpty() }
    private val voices = found?.second.orEmpty()
    val voice = found?.first ?: Voice.NONE

    /** The voice for a man's or a woman's line, and its pitch. Without one of its own, the usual one is made deeper or higher. */
    fun of(man: Boolean?): Pair<PhoneVoice, Float>? {
        val usual = voices.firstOrNull() ?: return null
        if (man == null || (usual.man ?: false) == man) return usual to 1f
        return voices.firstOrNull { it.man == man }?.let { it to 1f } ?: (usual to if (man) 0.75f else 1.25f)
    }
}

/** The language to listen in, of those a recogniser [knows]: Hindi first when [hindiFirst], Pakistani Urdu first when [pakistanFirst], else Indian Urdu first. */
fun hearing(knows: Collection<String>, hindiFirst: Boolean = false, pakistanFirst: Boolean = false): String? =
    knows.map { it.replace('_', '-') }.let { all ->
        val order = when {
            hindiFirst -> listOf("hi-IN", "ur-IN")
            pakistanFirst -> listOf("ur-PK", "ur-IN", "hi-IN")
            else -> listOf("ur-IN", "hi-IN")
        }
        order.firstOrNull { it in all }
    }

/** Notices that someone has finished speaking, which Apple's recogniser leaves to the app. Times are in milliseconds. */
class Hush {
    private var text = ""
    private var since = -1L
    /** Whether to stop listening [now], when [heard] is all there is so far. */
    fun over(heard: String, now: Long): Boolean {
        if (since < 0 || heard != text) { text = heard; since = now }
        return now - since >= if (heard.isBlank()) 6000 else 2000
    }
}

/** What the phone lets an app do with its sound. Each is for the whole app, not for one player. */
interface Session {
    /** Before playing. False if the phone won't allow sound now, as in a call. */
    fun play(): Boolean
    /** Before playing what is to go on with the phone locked. */
    fun carry(): Boolean = play()
    /** Once nothing is to go on with the phone locked any more: back to how [play] has it, and the sound back to other apps. */
    fun leave() {}
    /** Before using the microphone. While it is open nothing can play. */
    fun record(): Boolean
    /** Gives the sound back to other apps. This cuts off anything still playing. */
    fun rest()
}

/**
 * Shares the phone's one [Session] among everything in the app that plays or listens.
 * Opening the microphone stops what plays. Playing ends listening, which can be done again, but never a recording, which can't: until that stops, nothing plays.
 */
class Turns(private val phone: Session) {
    /** Someone who plays or listens. [stop] leaves them silent and is harmless when they already are. */
    class User internal constructor(internal val records: Boolean, internal val stop: () -> Unit)
    private val users = mutableListOf<User>()
    /** Who has the microphone. */
    private var mic: User? = null

    /** Whether the sound was last asked for to go on with the phone locked. */
    private var locked = false

    /** For things that live as long as the app. [records] is for one whose use of the microphone is to be kept. */
    fun join(records: Boolean = false, stop: () -> Unit) = User(records, stop).also { users += it }

    /** Whether a recording is being made, so that nothing may play. */
    val recording get() = mic?.records == true

    /** Before playing. False if nothing may play now. With [carried], what is played goes on with the phone locked. */
    fun play(carried: Boolean = false): Boolean {
        if (recording) return false
        mic?.let { it.stop(); done(it) }
        locked = carried
        return if (carried) phone.carry() else phone.play()
    }

    /** Nothing is to go on with the phone locked any more. Does nothing if something else has had the sound since. */
    fun leave() { if (locked) { locked = false; phone.leave() } }

    /** Opens the microphone for [user]. If that works, they must say when they are [done]. */
    fun record(user: User): Boolean {
        users.filter { it !== user }.forEach { it.stop() }
        mic = user
        locked = false
        return phone.record().also { if (!it) done(user) }
    }

    /** [user] has closed the microphone. Does nothing if it wasn't theirs, since something else may be playing by now. */
    fun done(user: User) { if (mic === user) { mic = null; phone.rest() } }

    /** For a call, an alarm or Siri. Nothing starts again by itself afterwards. */
    fun stopAll() = users.forEach { it.stop() }
}

/** What to tell the learner when listening fails. Each is also a key in urdu.txt. */
object Trouble {
    const val MICROPHONE = "The microphone isn't allowed. Turn it on in the phone's app settings."
    const val SPEECH = "Speech check isn't allowed. Turn it on in the phone's app settings."
    const val OFFLINE = "Speech check needs a connection. Say it aloud anyway, then reveal."
    const val UNHEARD = "Didn't catch that. Try once more."
    const val BROKEN = "Speech check isn't working right now. Say it aloud anyway, then reveal."

    /** For an error from Apple's recogniser. Apple doesn't document its numbers; 203 and 1110 are what it gives when nobody spoke. */
    fun of(domain: String?, code: Long) = when {
        domain == "NSURLErrorDomain" -> OFFLINE
        domain == "kAFAssistantErrorDomain" && (code == 203L || code == 1110L) -> UNHEARD
        else -> BROKEN
    }
}
