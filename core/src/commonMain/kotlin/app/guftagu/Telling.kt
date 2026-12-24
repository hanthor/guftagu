package app.guftagu

/** What the learner noticed on hearing themselves. */
enum class Slip(val label: String) { STUCK("I got stuck"), ENGLISH("I used English") }
data class Mark(val at: Float, val slip: Slip)

/**
 * A minute or two of the learner talking, recorded and kept until they delete it. [topic] is the number of a speaking topic, or -1 for their day or for a question others answered, whose id is [round].
 * [text] is what they said, written down; [byPhone] when the phone's speech recognition helped. [first] is the telling this one repeats, or 0. [rest] when they'd rather not say it again.
 * [fixes] are the one or two things they want to say better next time, as they would say them.
 */
data class Telling(val id: Int, val day: Long, val seconds: Float, val topic: Int = -1, val marks: List<Mark> = emptyList(), val text: String = "", val byPhone: Boolean = false, val first: Int = 0, val rest: Boolean = false, val round: String = "", val fixes: List<String> = emptyList()) {
    /** The name under which the recording is stored. */
    val file get() = "day/$id"
    fun count(s: Slip) = marks.count { it.slip == s }

    companion object {
        /** Talk stops by itself after this many seconds. */
        const val MOST = 180
        /** More than this at once is too much to keep in mind while talking. */
        const val FIXES = 2
        /** [t] with everything told again of the same story, in order. */
        fun chain(all: Collection<Telling>, t: Telling): List<Telling> { val root = if (t.first > 0) t.first else t.id; return all.filter { it.id == root || it.first == root }.sortedBy { it.id } }
        /** What the learner last meant to say better in the story of [t]; with [before], as it was when they told [t]. */
        fun toMend(all: Collection<Telling>, t: Telling, before: Boolean = false): List<String> = chain(all, t).filter { !before || it.id < t.id }.lastOrNull { it.fixes.isNotEmpty() }?.fixes.orEmpty()
        val DAY = Topic(Line("آج آپ کا دن کیسا رہا؟ شروع سے سنائیے۔", "आज आपका दिन कैसा रहा? शुरू से सुनाइए।", "aaj aapka din kaisa raha? shuru se sunaaiye.", "How was your day? Tell me from the beginning."),
            listOf("subah-subah", "uske baad", "itne mein", "mazedaar baat yeh thi ki", "aakhir mein"))

        /** What to offer to say again today: the latest told in the past week on an earlier day, if it hasn't been repeated on a later day or put aside. */
        fun again(all: Collection<Telling>, today: Long): Telling? =
            all.filter { t -> t.first == 0 && !t.rest && !Life.holds(t) && t.day in today - 7..today - 1 && all.none { it.first == t.id && it.day > t.day } }.maxByOrNull { it.id }
    }
}

/** The four answers to how well someone speaks, for [Settings.level] 1 to 4. */
val LEVELS = listOf("Just starting" to "I know some words and greetings", "Getting by" to "I manage simple, everyday talk",
    "Comfortable" to "I can talk about most things, with gaps", "Very comfortable" to "I follow fast talk, films and jokes")

object Report {
    const val WORDS = 10

    /** A text for any AI assistant, asking for help with [t]. It says everything it holds in plain words, since the learner reads it before it goes anywhere. [say] puts it in the app's language. */
    fun of(t: Telling, about: Line, s: Settings, kept: Collection<Kept>, say: (String, Array<Any>) -> String): String {
        fun tr(en: String, vararg args: Any) = Line(say(en, arrayOf(*args)), "", "", "").forSpeaker(s.feminine).ur
        fun face(l: Line) = listOfNotNull(l.ur, l.hi, l.ro.takeIf { !s.urduOnly }).filter { it.isNotEmpty() }.joinToString(" / ")
        val out = mutableListOf(tr("I'm learning to speak everyday Hindi and Urdu. Please help me say this better."), "")
        out += tr("What I was asked:") + " " + (if (s.urduOnly) (if (s.appInHi) about.hi else about.ur) else about.en)
        out += tr("What I said:"); out += t.text.trim()
        out += ""
        out += tr(if (t.byPhone) "My phone's speech recognition wrote some of this down and I checked it, so a few mistakes may be the phone's." else "I wrote this down myself from my recording.")
        if (t.marks.isNotEmpty()) out += tr("Listening back, places where I got stuck: %d. Places where I used English: %d.", t.count(Slip.STUCK), t.count(Slip.ENGLISH))
        if (t.fixes.isNotEmpty()) { out += tr("What I'd like to say better, as I would say it:"); t.fixes.forEach { out += "- $it" } }
        LEVELS.getOrNull(s.level - 1)?.let { (name, sub) -> out += tr("My level:") + " " + tr(name) + " (" + tr(sub) + ")" }
        val words = kept.sortedWith(compareBy({ -it.day }, { it.id })).take(WORDS)
        if (words.isNotEmpty()) { out += tr("Words I'm learning:"); words.forEach { out += "- " + face(it.word) } }
        out += ""; out += tr("How to answer me:")
        out += listOf(
            tr(when (s.lean) { "ur" -> "Answer in simple, everyday Urdu."; "hi" -> "Answer in simple, everyday Hindi."; else -> "Answer in simple, everyday language, with the words that Hindi and Urdu share." }) + " " + tr(script(s)),
            tr("Choose at most three points, the ones that matter most for being understood. Leave out the rest."),
            tr("For each one, give me only a hint first, and let me try to fix it. Show me the right way after I've tried."),
            tr("If you aren't sure that something is wrong, say so."),
            tr("Don't turn everyday or local speech into bookish language. If people really say it that way, it's right."),
        ).plus(if (words.isEmpty()) emptyList() else listOf(tr("If one of the words I'm learning would have fitted, tell me where."))).mapIndexed { i, l -> "${i + 1}. $l" }
        return out.joinToString("\n")
    }

    /** The script the learner can read an answer in. */
    private fun script(s: Settings) = when {
        s.readsUr && (s.lean != "hi" || !s.readsHi) -> "Write in Urdu script."
        s.readsHi -> "Write in Devanagari."
        s.roman -> "Write in roman letters, as people do in messages."
        s.showHi -> "Write in Devanagari."
        else -> "Write in Urdu script."
    }
}
