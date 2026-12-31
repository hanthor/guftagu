package app.guftagu

/** What a pair keeps a list of, to have something to do next. [first] is the step of [EventStep] that each thing on it begins with. */
enum class ListKind(val wire: String, val label: String, val sub: String, val hint: String, val picture: String, val first: EventStep = EventStep.LIST) {
    EVENTS("event", "Everyday events", "Things you've both done many times.", "Something you do often", "chai"),
    DAYS("day", "Days we shared", "What you've done together, or could do together. Cook a meal, visit a market, watch a match.", "A day you had, or could have", "friends"),
    PLACES("place", "Places we both know", "A room, a street, the way from one place to another.", "A place or a way", "bazaar"),
    /** Nobody lists the steps of these beforehand: they are acted out, and that is recorded. */
    SITUATIONS("role", "Situations to act out", "Where you have to talk to get something done.", "A situation you often get into", "speaking", EventStep.RECORD)
}

/** Something the pair put on a list: in their own [text], or a role-play from the app, whose id is in [play]. [at] is when, and tells two of them apart. */
data class Idea(val id: String, val kind: ListKind, val text: String, val play: String, val at: Long)

/** One line of a list: how far the pair has got with it. [next] is the step to do now, or null when there is none left. */
data class OnList(val guide: InterviewGuide, val kind: ListKind, val at: Long, val lived: Boolean, val recorded: Boolean, val cleared: Boolean, val told: Boolean, val next: EventStep?) {
    val id get() = guide.id
    /** Whether they are in the middle of it. */
    val begun get() = !told && (recorded || next != null && next > kind.first)
}

/**
 * The lists that a learner and a helper keep together and choose from. Everything on them goes through the steps of [Events], as far as they fit.
 * An everyday event from the app is on the list as soon as it's marked as lived through, or begun.
 */
object Lists {
    const val PAGE = "lists"
    /** The longest a line of a list may be. */
    const val LETTERS = 60
    private const val OWN = "own-"
    private const val PLAY = "play-"

    fun own(id: String) = id.startsWith(OWN)
    /** Something new in the pair's own words, or null if there are none, or it's on that list already. */
    fun idea(kind: ListKind, text: String, at: Long, all: Collection<Idea>): Idea? {
        val t = text.trim().take(LETTERS)
        if (t.isEmpty() || all.any { it.kind == kind && it.text.equals(t, ignoreCase = true) }) return null
        // Two in one moment must not share an id.
        return Idea(OWN + generateSequence(at) { it + 1 }.first { n -> all.none { it.id == OWN + n } }, kind, t, "", at)
    }
    fun idea(play: RolePlay, at: Long) = Idea(PLAY + play.id, ListKind.SITUATIONS, "", play.id, at)

    /** The guide to the steps of [idea], or null if its role-play is gone. */
    fun guide(idea: Idea, content: Content): InterviewGuide? {
        val line = if (idea.play.isEmpty()) idea.text.let { Line(it, it, it, it) } else content.rolePlays.find { it.id == idea.play }?.title ?: return null
        return InterviewGuide(idea.id, InterviewKind.ROUTINE, 3, line.en, line, QUESTIONS.getValue(idea.kind), emptyList(), list = idea.kind)
    }
    /** The guide with [id], from the app or from the lists. */
    fun guide(id: String, store: Store, content: Content) = Events.all(content).find { it.id == id } ?: store.ideas[id]?.let { guide(it, content) }

    /** Everything on the lists, what was put there first leading. */
    fun all(content: Content, store: Store, stories: List<PrivateStory>, records: Boolean = true): List<OnList> {
        val there = stories.mapTo(HashSet()) { it.id }; val rounds = store.told.values.mapTo(HashSet()) { it.round }
        fun row(g: InterviewGuide, kind: ListKind, at: Long): OnList {
            val run = store.event(g.id); val heard = run.story in there
            val told = Events.round(g.id) in rounds || Events.key(g.id) in store.finished
            return OnList(g, kind, at, run.lived, heard && run.done > EventStep.RECORD.ordinal, heard && run.done > EventStep.CLEAR.ordinal, told, Events.next(run, heard, told, records, kind.first))
        }
        return Events.all(content).filter { it.id in store.events }.map { row(it, ListKind.EVENTS, 0) } +
            store.ideas.values.sortedWith(compareBy({ it.at }, { it.id })).mapNotNull { i -> guide(i, content)?.let { row(it, i.kind, i.at) } }
    }

    /**
     * What to do next, best first: what the pair chose, then what they are in the middle of, the nearest to its end leading, then something new.
     * New things come from the lists by turns, beginning with the one that least has been done from.
     */
    fun next(all: List<OnList>, chosen: String): List<OnList> {
        val open = all.filter { !it.told }
        val done = all.filter { it.told || it.begun }.groupingBy { it.kind }.eachCount()
        val turn = ListKind.entries.flatMap { k -> open.filter { it.kind == k && !it.begun }.mapIndexed { i, l -> l to i + (done[k] ?: 0) } }.toMap()
        return open.sortedWith(compareBy({ it.id != chosen }, { !it.begun }, { l -> if (l.begun) -(l.next?.ordinal ?: 0) else turn.getValue(l) }, { it.kind }, { it.at }))
    }

    /** What a guide of the pair's own begins with, and what the learner is asked at the end. */
    fun ask(kind: ListKind) = when (kind) {
        ListKind.EVENTS, ListKind.SITUATIONS -> Line("یہ کیسے ہوتا ہے؟ پہلے بس موٹی موٹی باتیں بتائیے۔", "यह कैसे होता है? पहले बस मोटी-मोटी बातें बताइए।", "yeh kaise hota hai? pehle bas moti-moti baatein bataaiye.", "how does it go? First just the main steps.")
        ListKind.DAYS -> Line("اس دن کیا کیا ہوا تھا؟ پہلے بس موٹی موٹی باتیں بتائیے۔", "उस दिन क्या-क्या हुआ था? पहले बस मोटी-मोटी बातें बताइए।", "us din kya-kya hua tha? pehle bas moti-moti baatein bataaiye.", "what happened that day? First just the main things.")
        ListKind.PLACES -> Line("وہاں کیا کیا ہے؟ پہلے بس بڑی بڑی چیزیں بتائیے۔", "वहाँ क्या-क्या है? पहले बस बड़ी-बड़ी चीज़ें बताइए।", "wahaan kya-kya hai? pehle bas badi-badi cheezein bataaiye.", "what is there? First just the big things.")
    }
    fun prompt(kind: ListKind) = when (kind) {
        ListKind.EVENTS -> Line("یہ کیسے ہوتا ہے؟ اب آپ شروع سے بتائیے۔", "यह कैसे होता है? अब आप शुरू से बताइए।", "yeh kaise hota hai? ab aap shuru se bataaiye.", "how does it go? Now you tell it, from the beginning.")
        ListKind.DAYS -> Line("اس دن کیا کیا ہوا تھا؟ اب آپ شروع سے سنائیے۔", "उस दिन क्या-क्या हुआ था? अब आप शुरू से सुनाइए।", "us din kya-kya hua tha? ab aap shuru se sunaaiye.", "what happened that day? Now you tell it, from the beginning.")
        ListKind.PLACES -> Line("وہاں کیا کیا ہے؟ اب آپ بتائیے، جیسے ہم وہاں چل رہے ہوں۔", "वहाँ क्या-क्या है? अब आप बताइए, जैसे हम वहाँ चल रहे हों।", "wahaan kya-kya hai? ab aap bataaiye, jaise hum wahaan chal rahe hon.", "what is there? Now you tell it, as if we were walking there.")
        ListKind.SITUATIONS -> Line("کون کیا چاہتا تھا، اور بات کیسے بنی؟ اب آپ بتائیے۔", "कौन क्या चाहता था, और बात कैसे बनी? अब आप बताइए।", "kaun kya chaahta tha, aur baat kaise bani? ab aap bataaiye.", "who wanted what, and how was it settled? Now you tell it.")
    }
    /** What the helper is asked before the recording. */
    fun whole(kind: ListKind) = if (kind == ListKind.SITUATIONS) Line("اب شروع سے آخر تک بات کیجیے، جیسے سچ مچ ہو رہی ہو۔", "अब शुरू से आख़िर तक बात कीजिए, जैसे सचमुच हो रही हो।", "ab shuru se aakhir tak baat keejiye, jaise sachmuch ho rahi ho.", "Now act it out from beginning to end, as if it were real.") else Events.TELL_ALL

    private val QUESTIONS = mapOf(
        ListKind.EVENTS to Events.BETWEEN,
        ListKind.DAYS to listOf(
            Line("سب سے پہلے کیا ہوا تھا؟", "सबसे पहले क्या हुआ था?", "sabse pehle kya hua tha?", "What happened first of all?"),
            Line("کون کون ساتھ تھا؟", "कौन-कौन साथ था?", "kaun-kaun saath tha?", "Who was there with us?"),
            Line("اس کے بعد کیا ہوا؟", "उसके बाद क्या हुआ?", "uske baad kya hua?", "What happened after that?"),
            Line("سب سے زیادہ مزہ کب آیا؟", "सबसे ज़्यादा मज़ा कब आया?", "sabse zyaada maza kab aaya?", "When was it the most fun?"),
            Line("کچھ گڑبڑ بھی ہوئی تھی؟", "कुछ गड़बड़ भी हुई थी?", "kuchh gadbad bhi hui thi?", "Did anything go wrong?")),
        ListKind.PLACES to listOf(
            Line("وہاں پہنچتے ہی کیا دکھتا ہے؟", "वहाँ पहुँचते ही क्या दिखता है?", "wahaan pahunchte hi kya dikhta hai?", "What do you see as soon as you get there?"),
            Line("اس کے پاس کیا ہے؟", "उसके पास क्या है?", "uske paas kya hai?", "What is next to that?"),
            Line("آگے چلیں تو کیا آتا ہے؟", "आगे चलें तो क्या आता है?", "aage chalein to kya aata hai?", "What comes if we go on?"),
            Line("وہاں کون لوگ ملتے ہیں؟", "वहाँ कौन लोग मिलते हैं?", "wahaan kaun log milte hain?", "Who do you meet there?"),
            Line("وہاں کیسی آوازیں آتی ہیں؟", "वहाँ कैसी आवाज़ें आती हैं?", "wahaan kaisi aawaazein aati hain?", "What do you hear there?")),
        ListKind.SITUATIONS to emptyList())
}
