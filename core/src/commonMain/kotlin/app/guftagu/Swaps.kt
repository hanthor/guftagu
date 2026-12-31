package app.guftagu

/**
 * "Be me for a while": a role-play in which the helper first plays the learner, so that the learner hears what they could say, and then the learner plays themselves.
 * Both rounds can be recorded, and each is cleared up before going on. How far a round has got is kept as an [EventRun], and its cards are those of [RoleRun].
 */
object Swaps {
    /** The page they are all on, and what opens one of them. After its id may come a round, 0 or 1, and one of the [STEPS]. */
    const val PAGE = "swaps"
    const val ONE = "swap"
    /** What is done in each round, in this order. */
    val STEPS = listOf(EventStep.RECORD, EventStep.CLEAR, EventStep.WORDS)
    private val OVER = STEPS.last().ordinal + 1

    fun key(play: RolePlay) = "$ONE:${play.id}"
    /** What a round is kept under in [Store.events]. */
    fun id(play: RolePlay, round: Int) = "$ONE-${play.id}-$round"
    /** Where a round begins: the helper has the learner's own part, the first of the two, in the first round. */
    fun start(round: Int) = RoleRun(RoleStep.LEARNER, first = 1, time = round.coerceIn(0, 1))

    /** What to do next in a round, or null when it's over. If the recording is gone before it was cleared up, it is back to making one. */
    fun next(run: EventRun, there: Boolean): EventStep? = when {
        run.done >= OVER -> null
        !there || run.done <= EventStep.RECORD.ordinal -> EventStep.RECORD
        else -> EventStep.entries[run.done]
    }
    fun next(play: RolePlay, round: Int, store: Store, stories: Collection<PrivateStory>): EventStep? =
        store.event(id(play, round)).let { run -> next(run, stories.any { it.id == run.story }) }
    /** The round they are at, or null when both are over. The helper always goes first. */
    fun round(play: RolePlay, store: Store, stories: Collection<PrivateStory>): Int? = (0 until RolePlay.TIMES).find { next(play, it, store, stories) != null }

    /** Notes that [step] of a round is done, and with the last step of the last round, the whole of it. Without new words there is none to explain. */
    fun done(play: RolePlay, round: Int, step: EventStep, store: Store, stories: Collection<PrivateStory>) {
        store.event(id(play, round)) { it.copy(done = maxOf(it.done, if (step == EventStep.CLEAR && it.words.isEmpty()) OVER else step.ordinal + 1)) }
        if (round(play, store, stories) == null) store.finish(key(play))
    }
    /** A round that was played has been kept as [story]. Whatever was done with an earlier recording of it begins again. */
    fun recorded(play: RolePlay, round: Int, story: String, store: Store) = store.event(id(play, round)) { EventRun(story = story, done = EventStep.RECORD.ordinal + 1) }
    /** A round that was played without recording it leaves nothing to clear up. */
    fun unrecorded(play: RolePlay, round: Int, store: Store, stories: Collection<PrivateStory>) {
        store.event(id(play, round)) { EventRun(done = OVER) }
        if (round(play, store, stories) == null) store.finish(key(play))
    }

    /** A round as the steps of an everyday event know it. */
    fun guide(play: RolePlay, round: Int) = InterviewGuide(id(play, round), InterviewKind.ROUTINE, 3, play.title.en, play.title, emptyList(), emptyList(), list = ListKind.SITUATIONS)

    /** What the helper is asked at the start of each round. */
    val ASK = listOf(
        Line("اس بار میری جگہ آپ ہیں۔ آسان لفظوں میں بولیے۔", "इस बार मेरी जगह आप हैं। आसान लफ़्ज़ों में बोलिए।", "is baar meri jagah aap hain. aasaan lafzon mein boliye.", "This time you're in my place. Use easy words."),
        Line("اب اپنی جگہ میں خود ہوں۔ مجھے پوری بات کہنے دیجیے۔", "अब अपनी जगह मैं ख़ुद हूँ। मुझे पूरी बात कहने दीजिए।", "ab apni jagah main khud hoon. mujhe poori baat kehne deejiye.", "Now I'm in my own place. Let me say all of it."))
    /** For the learner's own round, where what matters is what they couldn't say. */
    val BETTER = listOf(
        Line("یہ بات اور کیسے کہی جاتی ہے؟", "यह बात और कैसे कही जाती है?", "yeh baat aur kaise kahi jaati hai?", "How else is this said?"),
        Line("یہاں کون سا لفظ اچھا رہے گا؟", "यहाँ कौन सा लफ़्ज़ अच्छा रहेगा?", "yahaan kaun sa lafz achchha rahega?", "Which word would be good here?"),
        Line("کیا یہ بات سمجھ میں آئی تھی؟", "क्या यह बात समझ में आई थी?", "kya yeh baat samajh mein aayi thi?", "Was this clear to you?"))
}
