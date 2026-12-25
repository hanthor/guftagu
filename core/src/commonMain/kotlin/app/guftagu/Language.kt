package app.guftagu

/** Bengali script, which a language may write in the first text place of its lines, where Urdu has Urdu script. */
object Bengali {
    /** Its letters, marks and digits. The full stop, ।, is among Devanagari's characters, not these. */
    fun has(c: Char) = c in '\u0980'..'\u09E3' || c in '\u09E6'..'\u09F1'
    /** ড়, ঢ় and য় can each be one character or a letter and a dot: always the two. */
    fun spell(c: Char) = when (c) { '\u09DC' -> "\u09A1\u09BC"; '\u09DD' -> "\u09A2\u09BC"; '\u09DF' -> "\u09AF\u09BC"; else -> c.toString() }
    /** Whether [c] is a joiner inside a Bengali word, after [before]: it shapes the letters and ends nothing. */
    fun joins(before: Char?, c: Char) = (c == '\u200C' || c == '\u200D') && before != null && has(before)
}

/** What a language's settings file, language.txt, says about it. */
class Language(val name: String, val parts: List<String>, val scripts: List<String>, val voices: List<String>, val places: List<String>) {
    /** Whether it has a course, with everything written for one. Without, there are only recordings and word help. */
    val course get() = "course" in parts

    companion object {
        /** Where a language's files are among the assets. Urdu, with Hindi, is the only one the app comes with. */
        fun folder(code: String = "ur") = "languages/$code"

        fun parse(text: String): Language {
            val said = text.lines().filter { '|' in it && !it.startsWith("#") }.map { l -> l.split('|').map { it.trim() } }.associate { it[0] to it.drop(1) }
            return Language(said.getValue("name").single(), said.getValue("parts"), said.getValue("scripts"), said.getValue("voices"), said.getValue("places"))
        }
    }
}
