package app.guftagu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The Urdu-only mode. In it nothing on screen is in English or roman: [tr] swaps each English text for its Urdu,
 * in Devanagari, or in Urdu script once the learner has turned Devanagari off.
 */
class Words(file: String, hindi: String = "") {
    private val text = HashMap<String, Pair<String, String>>()
    private val hindiNatural = HashMap<String, String>()
    init {
        file.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { l ->
            val (key, ur, hi) = l.split("|").map { it.trim() }
            text[key] = ur to hi
        }
        hindi.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { l ->
            val parts = l.split("|").map { it.trim() }
            if (parts.size == 2) hindiNatural[parts[0]] = parts[1]
        }
    }
    operator fun contains(key: String) = key in text
    fun find(key: String, devanagari: Boolean, hindiRegister: Boolean = false) =
        if (devanagari && hindiRegister) hindiNatural[key] ?: text[key]?.second
        else text[key]?.let { if (devanagari) it.second else it.first }
    /** The same thing in simpler Urdu, for a phrase or a word meaning. */
    fun plain(key: String): Line? = text[key]?.let { Line(it.first, it.second, "", "") }
}

/** Puts [args] where %s, %d and %02d stand, in order. */
private fun fill(form: String, args: Array<out Any>): String {
    var i = 0
    return Regex("%(0(\\d))?[sd]").replace(form) { m -> args[i++].toString().padStart(m.groupValues[2].toIntOrNull() ?: 0, '0') }
}

class Tongue(val words: Words, val urduOnly: Boolean, val devanagari: Boolean, val hindiRegister: Boolean = false) {
    fun say(en: String, vararg args: Any): String {
        val form = if (urduOnly) words.find(en, devanagari, hindiRegister) ?: en else en
        return if (args.isEmpty()) form else fill(form, args)
    }
    /** What to call a recording: its own short title, or else its topic. */
    fun name(c: Clip) = c.name?.let { if (!urduOnly) it.en else if (devanagari) it.hi else it.ur } ?: say(c.title)
}

val LocalTongue = staticCompositionLocalOf<Tongue> { error("No tongue") }

@Composable @ReadOnlyComposable fun called(c: Clip) = LocalTongue.current.name(c)
/** This text in the language the learner has chosen for the app. [en] is also the key in urdu.txt. */
@Composable @ReadOnlyComposable fun tr(en: String, vararg args: Any) = LocalTongue.current.say(en, *args)
