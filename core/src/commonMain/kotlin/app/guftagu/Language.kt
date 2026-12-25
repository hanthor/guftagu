package app.guftagu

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
