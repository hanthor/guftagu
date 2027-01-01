package app.guftagu

/** What the learner noticed on hearing themselves. */
enum class Slip(val label: String) { STUCK("I got stuck"), ENGLISH("I used English") }
data class Mark(val at: Float, val slip: Slip)

/**
 * A minute or two of the learner talking, recorded and kept until they delete it. [topic] is the number of a speaking topic, or -1 for their day or for a question others answered, whose id is [round].
 * [text] is what they said, written down; [byPhone] when the phone's speech recognition helped. [first] is the telling this one repeats, or 0. [rest] when they'd rather not say it again.
 * [fixes] are the one or two things they want to say better next time, as they would say them.
 * [said] are the sentences a speaker would put another way, and [far] is how many seconds have been gone through to find them; see [Sentences].
 */
data class Telling(val id: Int, val day: Long, val seconds: Float, val topic: Int = -1, val marks: List<Mark> = emptyList(), val text: String = "", val byPhone: Boolean = false, val first: Int = 0, val rest: Boolean = false, val round: String = "", val fixes: List<String> = emptyList(), val said: List<Sentence> = emptyList(), val far: Float = 0f) {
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
        fun toMend(all: Collection<Telling>, t: Telling, before: Boolean = false): List<String> = chain(all, t).let { Sentences.meant(it, t, before) }?.let { l -> l.fixes + l.said.filter { it.next && it.theirs.isNotEmpty() }.map { it.theirs } }.orEmpty()
        val DAY = Topic(Line("آج آپ کا دن کیسا رہا؟ شروع سے سنائیے۔", "आज आपका दिन कैसा रहा? शुरू से सुनाइए।", "aaj aapka din kaisa raha? shuru se sunaaiye.", "How was your day? Tell me from the beginning."),
            listOf("subah-subah", "uske baad", "itne mein", "mazedaar baat yeh thi ki", "aakhir mein"))

        /** Varied speaking prompts so Tell never reduces to repeating "How was your day?" (Rule R7). */
        val PROMPTS: List<Prompt> = listOf(
            Prompt("tell-day", DAY.line, emptySet()),
            Prompt("tell-odd", Line("اس ہفتے کوئی عجیب یا مزیدار بات ہوئی ہو تو سنائیے۔", "इस हफ़्ते कोई अजीब या मज़ेदार बात हुई हो तो सुनाइए।", "is hafte koi ajeeb ya mazedaar baat hui ho to sunaaiye.", "Tell me about an odd or funny moment from this week."), emptySet()),
            Prompt("tell-person", Line("حال ہی میں آپ کس سے ملے یا بات کی؟ ان کے بارے میں بتائیے۔", "हाल ही में आप किससे मिले या बात की? उनके बारे में बताइए।", "haal hi mein aap kis se mile ya baat ki? unke baare mein bataaiye.", "Tell me about someone you met or spoke with recently."), emptySet()),
            Prompt("tell-place", Line("کوئی جگہ جہاں آپ اکثر جاتے ہیں — وہاں کا حال بتائیے۔", "कोई जगह जहाँ आप अक्सर जाते हैं — वहाँ का हाल बताइए।", "koi jagah jahaan aap aksar jaate hain — wahaan ka haal bataaiye.", "Describe a place you go often and what it's like."), emptySet()),
            Prompt("tell-make", Line("کوئی آسان چیز جو آپ بنا لیتے ہیں — کیسے بنتی ہے، بتائیے۔", "कोई आसान चीज़ जो आप बना लेते हैं — कैसे बनती है, बताइए।", "koi aasaan cheez jo aap bana lete hain — kaise banti hai, bataaiye.", "Explain how you make something simple."), emptySet()),
            Prompt("tell-errand", Line("کوئی کام یا بازار کا چکر جو آپ نے حال میں لگایا ہو۔", "कोई काम या बाज़ार का चक्कर जो आपने हाल में लगाया हो।", "koi kaam ya bazaar ka chakkar jo aapne haal mein lagaaya ho.", "Tell me about an errand or trip out of the house you did lately."), emptySet()),
            Prompt("tell-child", Line("بچپن کی کوئی چھوٹی سی یاد سنائیے۔", "बचपन की कोई छोटी-सी याद सुनाइए।", "bachpan ki koi chhoti-si yaad sunaaiye.", "Share a small memory from growing up."), emptySet()),
            Prompt("tell-plan", Line("آنے والے دنوں میں کوئی کام یا منصوبہ جس کے بارے میں سوچ رہے ہیں۔", "आने वाले दिनों में कोई काम या योजना जिसके बारे में सोच रहे हैं।", "aane waale dinon mein koi kaam ya yojana jiske baare mein soch rahe hain.", "Tell me about something you're planning or looking forward to."), emptySet()),
        )

        /** Rotates through [PROMPTS], skipping the last three prompt ids already told. */
        fun nextPrompt(all: Collection<Telling>, day: Long): Prompt {
            val recent = all.sortedByDescending { it.id }.map { it.round }.filter { r -> PROMPTS.any { it.id == r } }.take(3).toSet()
            val pool = PROMPTS.filter { it.id !in recent }.ifEmpty { PROMPTS }
            return pool[((day.coerceAtLeast(0L)) % pool.size).toInt()]
        }

        /** True when [t] is in the short-lag procedural retell window (1–3 days ago). */
        fun isShortLag(t: Telling, today: Long): Boolean = t.day in (today - 3)..(today - 1)

        /** What to offer to say again today: prefers short-lag (1–3 days), then falls back to 4–7 days. */
        fun again(all: Collection<Telling>, today: Long): Telling? {
            val eligible = all.filter { t ->
                t.first == 0 && !t.rest && !Life.holds(t) && !LookBack.holds(t) &&
                    t.day in today - 7..today - 1 &&
                    all.none { it.first == t.id && it.day > t.day }
            }
            return eligible.filter { isShortLag(it, today) }.maxByOrNull { it.id }
                ?: eligible.maxByOrNull { it.id }
        }
    }
}

/** The four answers to how well someone speaks, for [Settings.level] 1 to 4. */
val LEVELS = listOf("Just starting" to "I know some words and greetings", "Getting by" to "I manage simple, everyday talk",
    "Comfortable" to "I can talk about most things, with gaps", "Very comfortable" to "I follow fast talk, films and jokes")

object Report {
    const val WORDS = 10

    enum class FeedbackLens(val wire: String, val label: String, val instruction: String) {
        SURVIVAL_AND_GENDER(
            "basics",
            "Everyday chunks and gender agreement",
            "Focus your hints on high-frequency everyday phrases and simple masculine/feminine agreement.",
        ),
        ERGATIVE_AGREEMENT(
            "ne",
            "Past 'ne' and verb agreement",
            "Focus this week's hints on past-tense 'ne' and whether the verb matches the person or the thing.",
        ),
        POSTPOSITIONS_OBLIQUE(
            "oblique",
            "Postpositions and oblique forms",
            "Focus this week's hints on postpositions and word changes before them.",
        ),
        ASPECT_VECTORS(
            "vectors",
            "Verb aspect and compound verbs",
            "Focus this week's hints on ongoing vs completed actions and helping verbs.",
        ),
        POLITENESS_FLOW(
            "politeness",
            "Politeness and natural connectors",
            "Focus this week's hints on aap/tum consistency and natural spoken connectors.",
        ),
    }

    private val ROTATING = listOf(
        FeedbackLens.ERGATIVE_AGREEMENT,
        FeedbackLens.POSTPOSITIONS_OBLIQUE,
        FeedbackLens.ASPECT_VECTORS,
        FeedbackLens.POLITENESS_FLOW,
    )
    private val HAS_NE = Regex("""(?:^|\s)(?:मैंने|तुमने|उसने|उन्होंने|हमने|आपने|ने|نے|maine|usne|unhonne|aapne|tumne|hamne)(?:\s|$)""", RegexOption.IGNORE_CASE)

    /** Phase-gated weekly feedback lens (Rule R8): Phase 1–2 stays on basics unless past 'ne' already appears. */
    fun lensFor(day: Long, settings: Settings, text: String = ""): FeedbackLens {
        if (settings.effectivePhase <= 2 && !HAS_NE.containsMatchIn(text)) return FeedbackLens.SURVIVAL_AND_GENDER
        return ROTATING[((day.coerceAtLeast(0L) / 7L) % ROTATING.size).toInt()]
    }

    /** A text for any AI assistant, asking for help with [t]. It says everything it holds in plain words, since the learner reads it before it goes anywhere. [say] puts it in the app's language. */
    fun of(
        t: Telling,
        about: Line,
        s: Settings,
        kept: Collection<Kept>,
        say: (String, Array<Any>) -> String,
        lens: FeedbackLens = lensFor(t.day, s, t.text),
    ): String {
        fun tr(en: String, vararg args: Any) = Line(say(en, arrayOf(*args)), "", "", "").forSpeaker(s.feminine).ur
        fun face(l: Line) = listOfNotNull(l.ur, l.hi, l.ro.takeIf { !s.urduOnly }).filter { it.isNotEmpty() }.joinToString(" / ")
        val out = mutableListOf(tr("I'm learning to speak everyday Hindi and Urdu. Please help me say this better."), "")
        out += tr("What I was asked:") + " " + (if (s.urduOnly) (if (s.appInHi) about.hi else about.ur) else about.en)
        out += tr("What I said:"); out += t.text.trim()
        out += ""
        out += tr(if (t.byPhone) "My phone's speech recognition wrote some of this down and I checked it, so a few mistakes may be the phone's." else "I wrote this down myself from my recording.")
        if (t.marks.isNotEmpty()) out += tr("Listening back, places where I got stuck: %d. Places where I used English: %d.", t.count(Slip.STUCK), t.count(Slip.ENGLISH))
        if (t.fixes.isNotEmpty()) { out += tr("What I'd like to say better, as I would say it:"); t.fixes.forEach { out += "- $it" } }
        if (s.phase in 1..6) {
            val ph = Phase.of(s.phase)
            out += tr("My level:") + " " + tr(ph.title) + " (" + tr(ph.canDo) + ")"
        } else {
            LEVELS.getOrNull(s.level - 1)?.let { (name, sub) -> out += tr("My level:") + " " + tr(name) + " (" + tr(sub) + ")" }
        }
        val words = kept.sortedWith(compareBy({ -it.day }, { it.id })).take(WORDS)
        if (words.isNotEmpty()) { out += tr("Words I'm learning:"); words.forEach { out += "- " + face(it.word) } }
        out += ""; out += tr("How to answer me:")
        val spec = s.effectiveSpectrum
        out += listOf(
            tr(when { spec <= 1 -> "Answer in simple, everyday Hindi."; spec >= 3 -> "Answer in simple, everyday Urdu."; else -> "Answer in simple, everyday language, with the words that Hindi and Urdu share." }) + " " + tr(script(s)),
            tr("Choose at most three points, the ones that matter most for being understood. Leave out the rest."),
            tr("If a mistake completely breaks the meaning, fix that first.") + " " + tr(lens.instruction) + " " + tr("Ignore minor unrelated slips unless they block understanding."),
            tr("For each one, give me only a hint first, and let me try to fix it. Show me the right way after I've tried."),
            tr("If you aren't sure that something is wrong, say so."),
            tr("Don't turn everyday or local speech into bookish language. If people really say it that way, it's right."),
        ).plus(if (words.isEmpty()) emptyList() else listOf(tr("If one of the words I'm learning would have fitted, tell me where."))).mapIndexed { i, l -> "${i + 1}. $l" }
        return out.joinToString("\n")
    }

    /** The script the learner can read an answer in. */
    private fun script(s: Settings) = when {
        s.readsHi && (s.hindiFirst || !s.readsUr) -> "Write in Devanagari."
        s.readsUr -> "Write in Urdu script."
        s.roman -> "Write in roman letters, as people do in messages."
        s.showHi -> "Write in Devanagari."
        else -> "Write in Urdu script."
    }
}
