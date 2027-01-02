package app.guftagu

/** Where everyday events happen, to find one by. */
enum class EventArea(val wire: String, val label: String) {
    HOME("home", "Around the house"), FOOD("food", "Food and drink"), ERRANDS("errands", "Errands"),
    TRAVEL("travel", "Getting about"), CARE("care", "Health and hair"), PEOPLE("people", "With other people")
}

/** What is done with one everyday event, always in this order. */
enum class EventStep(val label: String, val sub: String) {
    LIST("List the steps", "Your guide tells how it goes, in a few plain steps."),
    EXPAND("Fill in the gaps", "Find together what happens in between, until it's all there."),
    RECORD("Record it", "Your guide tells the whole of it."),
    CLEAR("Clear it up", "Listen a piece at a time, and ask about what you don't follow."),
    WORDS("Keep the new words", "Your guide explains each new word in an easy sentence."),
    TELL("Tell it back", "Now you tell how it goes.")
}

/**
 * How far a learner and a helper have got with one everyday event. [lived] is whether the learner has been through it themselves.
 * [cues] are a word or two for each step, in any script, [words] the new words, and [story] the id of the helper's recording. [done] is how many steps are finished, telling it back aside.
 * [clearPace] is how long clearing up took for a familiar story: 0 = not recorded, 1 = under thirty minutes, 2 = more than thirty minutes.
 */
data class EventRun(val lived: Boolean = false, val cues: List<String> = emptyList(), val words: List<String> = emptyList(), val story: String = "", val done: Int = 0, val clearPace: Int = 0)

/** Everyday events, told step by step by someone who does them, about something the learner has done too. */
object Events {
    /** The page they are all on, and what opens one of their steps. */
    const val PAGE = "events"
    const val STEP = "event"
    /** Fewer steps than this is no story yet. */
    const val FEWEST = 3
    const val MOST = 40
    /** More new words than this from one recording is more than anyone keeps. */
    const val WORDS = 12
    /** The longest a cue or a word may be. */
    const val LETTERS = 40
    const val CLEAR_UNDER_30 = 1
    const val CLEAR_OVER_30 = 2
    private const val ROUND = "event-"

    fun all(content: Content) = content.interviews.filter { it.kind == InterviewKind.ROUTINE }
    /** What is finished once it has been told back. */
    fun key(id: String) = "interview:$id"
    /** The question that a learner's own telling of it answers, as [Telling.round] has it. */
    fun round(id: String) = ROUND + id
    /** The event that [round] is about, if it is about one. */
    fun of(round: String) = if (round.startsWith(ROUND)) round.removePrefix(ROUND) else null

    /** What to do next, or null when all is done. Without the recording it is back to making one, unless this phone [records] nothing. Steps before [first] are left out. */
    fun next(run: EventRun, there: Boolean, told: Boolean, records: Boolean = true, first: EventStep = EventStep.LIST): EventStep? {
        val done = maxOf(first.ordinal, if (records && !there) minOf(run.done, EventStep.RECORD.ordinal) else run.done)
        return EventStep.entries.getOrNull(if (told && done == EventStep.TELL.ordinal) done + 1 else done)
    }
    fun next(id: String, store: Store, stories: List<PrivateStory>, records: Boolean = true): EventStep? {
        val run = store.event(id)
        return next(run, stories.any { it.id == run.story }, store.told.values.any { it.round == round(id) }, records, store.ideas[id]?.kind?.first ?: EventStep.LIST)
    }

    /** [cues] with [text] put in before the one at [at], or at the end. */
    fun put(cues: List<String>, at: Int, text: String): List<String> {
        val t = text.trim().take(LETTERS)
        return if (t.isEmpty() || cues.size >= MOST) cues else cues.toMutableList().apply { add(at.coerceIn(0, size), t) }
    }
    /** [words] with one more, unless it is there already or there are enough. */
    fun word(words: List<String>, text: String): List<String> {
        val t = text.trim().take(LETTERS)
        return if (t.isEmpty() || t in words || words.size >= WORDS) words else words + t
    }

    /** The pieces of a recording of [seconds], from when each step after the first began. What wasn't marked stays with the piece before it, and a piece too short to hear goes with the next. */
    fun pieces(starts: List<Float>, seconds: Float): List<StoryDraftSegment> {
        val whole = seconds.coerceAtLeast(1f)
        val from = starts.sorted().filter { it < whole - SHORT }.fold(listOf(0f)) { l, s -> if (s - l.last() < SHORT) l else l + s }
        return from.mapIndexed { i, s -> StoryDraftSegment(s, from.getOrNull(i + 1) ?: whole, "", "", "") }
    }
    internal const val SHORT = 1f

    private fun about(g: InterviewGuide, what: Line) = Line("${g.line.ur}: ${what.ur}", "${g.line.hi}: ${what.hi}", "${g.line.ro}: ${what.ro}", "${g.line.en}: ${what.en}")
    /** What to say to the helper at the start. */
    fun ask(g: InterviewGuide) = about(g, if (g.spot == FamiliarSpot.WAY) Lists.WAY else Lists.ask(g.list ?: ListKind.EVENTS))
    /** What the learner is asked at the end. */
    fun prompt(g: InterviewGuide) = Prompt(round(g.id), about(g, if (g.spot == FamiliarSpot.WAY) Lists.WAY_BACK else Lists.prompt(g.list ?: ListKind.EVENTS)), emptySet())
    val TELL_ALL = Line("اب شروع سے آخر تک پوری بات سنائیے۔", "अब शुरू से आख़िर तक पूरी बात सुनाइए।", "ab shuru se aakhir tak poori baat sunaaiye.", "Now tell the whole thing from beginning to end.")
    val EXPLAIN = Line("یہ لفظ ایک آسان جملے میں سمجھائیے۔", "यह लफ़्ज़ एक आसान जुमले में समझाइए।", "yeh lafz ek aasaan jumle mein samjhaaiye.", "Explain this word in one easy sentence.")
    /** Questions that find what was left out of any event. */
    val BETWEEN = listOf(
        Line("اس سے پہلے کیا ہوتا ہے؟", "इससे पहले क्या होता है?", "isse pehle kya hota hai?", "What happens before that?"),
        Line("پھر کیا ہوتا ہے؟", "फिर क्या होता है?", "phir kya hota hai?", "What happens then?"),
        Line("وہاں اور کون ہوتا ہے؟", "वहाँ और कौन होता है?", "wahaan aur kaun hota hai?", "Who else is there?"),
        Line("اس وقت کیا کہتے ہیں؟", "उस वक़्त क्या कहते हैं?", "us waqt kya kehte hain?", "What do people say at that point?"),
        Line("کبھی گڑبڑ بھی ہو جاتی ہے؟", "कभी गड़बड़ भी हो जाती है?", "kabhi gadbad bhi ho jaati hai?", "Does it ever go wrong?"))
    /** For what isn't clear in the recording. */
    val UNCLEAR = listOf(
        Line("یہ حصہ پھر سے بتائیے۔", "यह हिस्सा फिर से बताइए।", "yeh hissa phir se bataaiye.", "Tell me this part again."),
        Line("اس کا کیا مطلب ہوتا ہے؟", "इसका क्या मतलब होता है?", "iska kya matlab hota hai?", "What does this mean?"),
        Line("کسی اور طرح سے سمجھائیے۔", "किसी और तरह से समझाइए।", "kisi aur tarah se samjhaaiye.", "Explain it another way."))
}
