package app.guftagu

enum class Voice { LOADING, URDU, HINDI, NONE }
/** The voice is at character [char] of [text], which is [line] in one of its scripts. */
data class Spot(val line: Line, val text: String, val char: Int)

/** A voice an iPhone can read with. [man] is null when it doesn't say; a higher [quality] sounds better. */
data class PhoneVoice(val id: String, val language: String, val man: Boolean?, val quality: Int)

/** Which of the phone's voices reads what. The Hindi one reads unless [urduFirst], and either stands in for the other. */
class Cast(all: List<PhoneVoice>, urduFirst: Boolean) {
    private val order = compareBy<PhoneVoice>({ -it.quality }, { it.id })
    private val hindi = all.filter { it.language.substringBefore('-') == "hi" }.sortedWith(order)
    private val urdu = all.filter { it.language.substringBefore('-') == "ur" }.sortedWith(order)
    private val voices = if (urduFirst) urdu.ifEmpty { hindi } else hindi.ifEmpty { urdu }
    val voice = when { voices.isEmpty() -> Voice.NONE; voices === hindi -> Voice.HINDI; else -> Voice.URDU }

    /** The voice for a man's or a woman's line, and its pitch. Without one of its own, the usual one is made deeper or higher. */
    fun of(man: Boolean?): Pair<PhoneVoice, Float>? {
        val usual = voices.firstOrNull() ?: return null
        if (man == null || (usual.man ?: false) == man) return usual to 1f
        return voices.firstOrNull { it.man == man }?.let { it to 1f } ?: (usual to if (man) 0.75f else 1.25f)
    }
}

/** The language to listen in, of those a recogniser [knows]: Urdu, or else Hindi. */
fun hearing(knows: Collection<String>): String? = knows.map { it.replace('_', '-') }.let { all -> listOf("ur-IN", "hi-IN").firstOrNull { it in all } }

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
