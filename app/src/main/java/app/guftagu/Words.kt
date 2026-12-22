package app.guftagu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The Urdu-only mode. In it nothing on screen is in English or roman: [tr] swaps each English text for its Urdu,
 * in Devanagari, or in Urdu script once the learner has turned Devanagari off.
 */
class Words(file: String) {
    private val text = HashMap<String, Pair<String, String>>()
    init {
        file.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { l ->
            val (key, ur, hi) = l.split("|").map { it.trim() }
            text[key] = ur to hi
        }
    }
    operator fun contains(key: String) = key in text
    fun find(key: String, devanagari: Boolean) = text[key]?.let { if (devanagari) it.second else it.first }
    /** The same thing in simpler Urdu, for a phrase or a word meaning. */
    fun plain(key: String): Line? = text[key]?.let { Line(it.first, it.second, "", "") }
}

class Tongue(val words: Words, val urduOnly: Boolean, val devanagari: Boolean) {
    fun say(en: String, vararg args: Any): String {
        val form = if (urduOnly) words.find(en, devanagari) ?: en else en
        return if (args.isEmpty()) form else form.format(java.util.Locale.ENGLISH, *args)
    }
}

val LocalTongue = staticCompositionLocalOf<Tongue> { error("No tongue") }

/** This text in the language the learner has chosen for the app. [en] is also the key in urdu.txt. */
@Composable @ReadOnlyComposable fun tr(en: String, vararg args: Any) = LocalTongue.current.say(en, *args)
