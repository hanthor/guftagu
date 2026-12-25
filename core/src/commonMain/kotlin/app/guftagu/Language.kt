package app.guftagu

/** What a language's settings file, language.txt, says about it. */
class Language(val name: String, val scripts: List<String>, val voices: List<String>, val places: List<String>) {
    companion object {
        /** Where the language's files are among the assets. Urdu, with Hindi, is the only one. */
        const val FOLDER = "languages/ur"

        fun parse(text: String): Language {
            val said = text.lines().filter { '|' in it && !it.startsWith("#") }.map { l -> l.split('|').map { it.trim() } }.associate { it[0] to it.drop(1) }
            return Language(said.getValue("name").single(), said.getValue("scripts"), said.getValue("voices"), said.getValue("places"))
        }
    }
}
