package app.guftagu

/** What the phone apps open from one language's folder. [read] takes a name inside it, and throws for a file that isn't there. */
class LanguageFolder(private val read: (String) -> String) {
    val content by lazy { Content(read) }
    /** A language with a course needs urdu.txt. One without has none, and its screens stay in English. */
    val words by lazy {
        val urdu = runCatching { read("urdu.txt") }.getOrElse { if (content.language.course) throw it else "" }
        Words(urdu, runCatching { read("hindi.txt") }.getOrDefault(""))
    }
    val dictionary = lazy { Dictionary(read("dictionary/words.tsv"), runCatching { read("dictionary/twins.tsv") }.getOrDefault("")) }
}
