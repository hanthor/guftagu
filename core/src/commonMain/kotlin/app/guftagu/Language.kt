package app.guftagu

/** Bengali script, which a language may write in the first text place of its lines, where Urdu has Urdu script. */
object Bengali {
    /** Its letters, marks and digits. The full stop, ।, is among Devanagari's characters, not these. */
    fun has(c: Char) = c in '\u0980'..'\u09E3' || c in '\u09E6'..'\u09F1'
    /**
     * [s] with its Bengali spelled one way. ড়, ঢ় and য় can each be one character or a letter and a dot: always the two. The vowels o and au
     * can each be one sign or two: always the one. This is Unicode's NFC.
     */
    fun spell(s: String) = if (s.none(::has)) s else s.replace("\u09DC", "\u09A1\u09BC").replace("\u09DD", "\u09A2\u09BC").replace("\u09DF", "\u09AF\u09BC")
        .replace("\u09C7\u09BE", "\u09CB").replace("\u09C7\u09D7", "\u09CC")
    /** Whether [c] is a joiner inside a Bengali word, after [before]: it shapes the letters and ends nothing. */
    fun joins(before: Char?, c: Char) = (c == '\u200C' || c == '\u200D') && before != null && has(before)
}

/** Who to thank for something a language uses, with where it is from and the licence it is under. */
data class Source(val text: String, val url: String, val licenceUrl: String)

/** What a language's settings file, language.txt, says about it. */
class Language(val name: String, val parts: List<String>, val scripts: List<String>, val voices: List<String>, val places: List<String>,
    /** The credits for its recordings and its word help, which a language with a course has on its screens already. */
    val recordings: Source? = null, val words: Source? = null) {
    /** Whether it has a course, with everything written for one. Without, there are only recordings and word help. */
    val course get() = "course" in parts

    companion object {
        /** Where a language's files are among the assets. Urdu, with Hindi, is the only one the app comes with. */
        fun folder(code: String = "ur") = "languages/$code"

        fun parse(text: String): Language {
            val said = text.lines().filter { '|' in it && !it.startsWith("#") }.map { l -> l.split('|').map { it.trim() } }.associate { it[0] to it.drop(1) }
            fun source(key: String) = said[key]?.let { (text, url, licence) -> Source(text, url, licence) }
            return Language(said.getValue("name").single(), said.getValue("parts"), said.getValue("scripts"), said.getValue("voices"), said.getValue("places"),
                source("recordings credit"), source("words credit"))
        }
    }
}
