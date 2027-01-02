package app.guftagu

import kotlin.math.abs

/** What a pair keeps a list of, to have something to do next. [first] is the step of [EventStep] that each thing on it begins with. */
enum class ListKind(val wire: String, val label: String, val sub: String, val hint: String, val picture: String, val first: EventStep = EventStep.LIST) {
    EVENTS("event", "Everyday events", "Things you've both done many times.", "Something you do often", "chai"),
    DAYS("day", "Days we shared", "What you've done together, or could do together. Cook a meal, visit a market, watch a match.", "A day you had, or could have", "friends"),
    PLACES("place", "Places we both know", "A room, a street, the way from one place to another.", "A place or a way", "bazaar"),
    THINGS("thing", "Things around us", "Something you can both hold and use while you talk.", "Something in the room", "lamp"),
    /** Nobody lists the steps of these beforehand: they are acted out, and that is recorded. */
    SITUATIONS("role", "Situations to act out", "Where you have to talk to get something done.", "A situation you often get into", "speaking", EventStep.RECORD),
    PLOTS("plot", "Plots of films and books", "A film or a book you both know: your guide tells what happens in it.", "Another film or book you both know", "poetry")
}

/** The words for one step, as they suit what the pair is going through. */
data class StepWords(val label: String, val sub: String)
/** What the pages for the first three steps say: about putting down a cue, what the next one is called, how many there must be, how to find what is missing, a place for it, a button for a place, and how to record. */
data class CueWords(val put: String, val next: String, val fewest: String, val gaps: String, val missing: String, val here: String, val record: String)

/** Something the pair put on a list: in their own [text], or something from the app, whose id is in [play]: a role-play, a [KnownPlots] title, or for a day on which they did what an everyday event is about, that event. [at] is when, and tells two of them apart. */
data class Idea(val id: String, val kind: ListKind, val text: String, val play: String, val at: Long)

/** A familiar story suggested to clear up in under half an hour. [band] runs from 1 (shortest) to 3 (longest). */
data class PlotSuggestion(val id: String, val title: Line, val band: Int, val steppedDown: Boolean) {
    val reason: String get() = when {
        steppedDown -> "The last story took more than thirty minutes to clear up — try a shorter one next."
        band == 1 -> "A shorter tale that fits in under thirty minutes to clear up."
        band == 2 -> "A medium tale that fits in under thirty minutes to clear up."
        else -> "A longer tale, now that shorter ones are clearing up easily."
    }
}

/** Titles of the familiar stories (the same as in bridge.txt), films and books whose plot a guide can tell, from core/src/texts/known_plots.txt. Only the titles are ours: what happens is for the guide to say. */
object KnownPlots {
    const val TEXTS = "known_plots.txt"
    /** What the parts of the file are called on the page. */
    val GROUPS = listOf("tale" to "Stories known the world over", "here" to "Films in Hindi and Urdu", "world" to "Films from elsewhere", "book" to "Books and stories")
    /** Relative clearing-up length for the twenty familiar tales: 1 = short plain fable, 2 = medium tale, 3 = longer multi-scene tale. */
    val TALE_BAND: Map<String, Int> = mapOf(
        "br_hare" to 1, "br_wolf" to 1, "br_lion" to 1, "br_fox" to 1, "br_crow" to 1, "br_goose" to 1, "br_dogbone" to 1,
        "br_bears" to 2, "br_ant" to 2, "br_sticks" to 2, "br_mice" to 2, "br_windsun" to 2, "br_pigs" to 2, "br_hood" to 2,
        "br_cinder" to 3, "br_duckling" to 3, "br_emperor" to 3, "br_jack" to 3, "br_snow" to 3, "br_sleeping" to 3,
    )
    private val file by lazy { HeldTexts(TEXTS) }
    fun of(group: String): List<Pair<String, Line>> = file.of(group).map { it[0] to it.line(1) }
    /** The title with [id], or null if it's gone, or if the web version hasn't fetched the file yet. */
    fun find(id: String): Line? = if (holdsText(TEXTS)) GROUPS.firstNotNullOfOrNull { (g, _) -> of(g).find { it.first == id } }?.second else null
    fun band(id: String): Int = TALE_BAND[id] ?: 2

    /** Which length band fits the pair now, and whether the last recorded timing stepped them down. */
    fun targetBand(store: Store): Pair<Int, Boolean> {
        val paced = TALE_BAND.keys.mapNotNull { id ->
            val key = Lists.plot(id, 0).id
            val run = store.events[key]
            if (run != null && run.clearPace != 0) Triple(id, store.ideas[key]?.at ?: 0L, run.clearPace) else null
        }.sortedWith(compareBy({ it.second }, { band(it.first) }, { it.first }))
        fun doneCount(b: Int) = TALE_BAND.entries.count { (id, tb) ->
            val key = Lists.plot(id, 0).id
            tb == b && ("story:$id" in store.finished || Events.key(key) in store.finished || (store.events[key]?.done ?: 0) > EventStep.CLEAR.ordinal)
        }
        var base = 1
        val noOver = paced.none { it.third == Events.CLEAR_OVER_30 }
        if (doneCount(1) >= 2 || (store.settings.effectivePhase >= 4 && noOver)) base = 2
        if (doneCount(2) >= 2 || (store.settings.effectivePhase >= 5 && noOver)) base = 3
        val last = paced.lastOrNull() ?: return base to false
        return when (last.third) {
            Events.CLEAR_OVER_30 -> maxOf(1, band(last.first) - 1) to true
            Events.CLEAR_UNDER_30 -> {
                val b = band(last.first)
                (if (doneCount(b) >= 2) maxOf(base, minOf(3, b + 1)) else maxOf(base, b)) to false
            }
            else -> base to false
        }
    }

    /** The next unlisted familiar tale that fits in under half an hour to clear up, or null if all twenty are listed or texts aren't loaded. */
    fun suggested(store: Store, all: Collection<Idea> = store.ideas.values): PlotSuggestion? {
        if (!holdsText(TEXTS)) return null
        val listed = all.mapTo(HashSet()) { it.id }
        val remaining = of("tale").filter { (id, _) -> Lists.plot(id, 0).id !in listed }
        if (remaining.isEmpty()) return null
        val (target, steppedDown) = targetBand(store)
        val (id, title) = remaining.firstOrNull { (id, _) -> band(id) == target }
            ?: remaining.minWith(compareBy({ abs(band(it.first) - target) }, { band(it.first) }))
        return PlotSuggestion(id, title, band(id), steppedDown)
    }
}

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
    private const val PLOT = "plot-"
    private const val OUTING = "shared_outing"

    fun own(id: String) = id.startsWith(OWN)
    /** The id of something that [Weeks] puts on a list for a plan. */
    fun own(plan: String, part: String) = "$OWN$plan-$part"
    /** Whether [line] is as the pair put it down, in one script only. One of the app's own ideas is in all of them. */
    fun plain(line: Line) = line.ur == line.en
    /** Something new in the pair's own words, or null if there are none, or it's on that list already. */
    fun idea(kind: ListKind, text: String, at: Long, all: Collection<Idea>): Idea? {
        val t = text.trim().take(LETTERS)
        if (t.isEmpty() || all.any { it.kind == kind && it.text.equals(t, ignoreCase = true) }) return null
        // Two in one moment must not share an id.
        return Idea(OWN + generateSequence(at) { it + 1 }.first { n -> all.none { it.id == OWN + n } }, kind, t, "", at)
    }
    fun idea(play: RolePlay, at: Long) = Idea(PLAY + play.id, ListKind.SITUATIONS, "", play.id, at)
    /** A film or a book from [KnownPlots]. */
    fun plot(id: String, at: Long) = Idea(PLOT + id, ListKind.PLOTS, "", id, at)
    /** What the app can put on the list of [kind] with one tap, under what heading, without what is there already. */
    fun offers(kind: ListKind, content: Content, all: Collection<Idea>): List<Pair<String, List<Pair<Idea, Line>>>> = when (kind) {
        ListKind.SITUATIONS -> listOf("Tap one to put it on the list" to content.rolePlays.map { idea(it, 0) to it.title })
        ListKind.PLOTS -> KnownPlots.GROUPS.map { (g, label) -> label to KnownPlots.of(g).map { (id, title) -> plot(id, 0) to title } }
        else -> emptyList()
    }.map { (label, l) -> label to l.filter { (i, _) -> all.none { it.id == i.id } } }.filter { it.second.isNotEmpty() }
    /** The role-play to act out with its cards first, if that is what [idea] is. */
    fun cards(idea: Idea?) = idea?.takeIf { it.kind == ListKind.SITUATIONS }?.play.orEmpty()

    /** The guide to the steps of [idea], or null if its role-play is gone. */
    fun guide(idea: Idea, content: Content): InterviewGuide? {
        val line = if (idea.play.isEmpty()) idea.text.let { t -> (if (idea.kind == ListKind.DAYS) Shared.idea(t) else null) ?: Line(t, t, t, t) } else when (idea.kind) { ListKind.PLOTS -> KnownPlots.find(idea.play); ListKind.DAYS -> content.interviews.find { it.id == idea.play }?.line; else -> content.rolePlays.find { it.id == idea.play }?.title } ?: return null
        // The app's own questions about a shared day come after those that suit any.
        val more = if (idea.kind == ListKind.DAYS) content.interviews.filter { it.id == OUTING }.flatMap { it.questions + it.probes } else emptyList()
        return InterviewGuide(idea.id, InterviewKind.ROUTINE, 3, line.en, line, QUESTIONS.getValue(idea.kind) + more, emptyList(), list = idea.kind)
    }
    /** The guide with [id], from the app or from the lists. */
    fun guide(id: String, store: Store, content: Content) = (Events.all(content) + Familiar.all(content)).find { it.id == id } ?: store.ideas[id]?.let { guide(it, content) }

    /** Everything on the lists, what was put there first leading. */
    fun all(content: Content, store: Store, stories: List<PrivateStory>, records: Boolean = true): List<OnList> {
        val there = stories.mapTo(HashSet()) { it.id }; val rounds = store.told.values.mapTo(HashSet()) { it.round }
        fun row(g: InterviewGuide, kind: ListKind, at: Long): OnList {
            val run = store.event(g.id); val heard = run.story in there
            val told = Events.round(g.id) in rounds || Events.key(g.id) in store.finished
            return OnList(g, kind, at, run.lived, heard && run.done > EventStep.RECORD.ordinal, heard && run.done > EventStep.CLEAR.ordinal, told, Events.next(run, heard, told, records, kind.first))
        }
        return Events.all(content).filter { it.id in store.events }.map { row(it, ListKind.EVENTS, 0) } +
            Familiar.all(content).filter { it.id in store.events }.map { row(it, it.list!!, 0) } +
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
        ListKind.THINGS -> Line("اس سے لوگ کیا کیا کرتے ہیں؟ پہلے بس موٹی موٹی باتیں بتائیے۔", "इससे लोग क्या-क्या करते हैं? पहले बस मोटी-मोटी बातें बताइए।", "isse log kya-kya karte hain? pehle bas moti-moti baatein bataaiye.", "what do people do with it? First just the main things.")
        ListKind.DAYS -> Line("اس دن کیا کیا ہوا تھا؟ پہلے بس موٹی موٹی باتیں بتائیے۔", "उस दिन क्या-क्या हुआ था? पहले बस मोटी-मोटी बातें बताइए।", "us din kya-kya hua tha? pehle bas moti-moti baatein bataaiye.", "what happened that day? First just the main things.")
        ListKind.PLACES -> Line("وہاں کیا کیا ہے؟ پہلے بس بڑی بڑی چیزیں بتائیے۔", "वहाँ क्या-क्या है? पहले बस बड़ी-बड़ी चीज़ें बताइए।", "wahaan kya-kya hai? pehle bas badi-badi cheezein bataaiye.", "what is there? First just the big things.")
        ListKind.PLOTS -> Line("اس میں کیا ہوتا ہے؟ پہلے بس موٹی موٹی باتیں بتائیے۔", "इसमें क्या होता है? पहले बस मोटी-मोटी बातें बताइए।", "ismein kya hota hai? pehle bas moti-moti baatein bataaiye.", "what happens in it? First just the main things.")
    }
    fun prompt(kind: ListKind) = when (kind) {
        ListKind.EVENTS -> Line("یہ کیسے ہوتا ہے؟ اب آپ شروع سے بتائیے۔", "यह कैसे होता है? अब आप शुरू से बताइए।", "yeh kaise hota hai? ab aap shuru se bataaiye.", "how does it go? Now you tell it, from the beginning.")
        ListKind.THINGS -> Line("اس سے لوگ کیا کیا کرتے ہیں؟ اب اسے ہاتھ میں لے کر آپ بتائیے۔", "इससे लोग क्या-क्या करते हैं? अब इसे हाथ में लेकर आप बताइए।", "isse log kya-kya karte hain? ab ise haath mein lekar aap bataaiye.", "what do people do with it? Now you take it in your hands and tell.")
        ListKind.DAYS -> Line("اس دن کیا کیا ہوا تھا؟ اب آپ شروع سے سنائیے۔", "उस दिन क्या-क्या हुआ था? अब आप शुरू से सुनाइए।", "us din kya-kya hua tha? ab aap shuru se sunaaiye.", "what happened that day? Now you tell it, from the beginning.")
        ListKind.PLACES -> Line("وہاں کیا کیا ہے؟ اب آپ بتائیے، جیسے ہم وہاں چل رہے ہوں۔", "वहाँ क्या-क्या है? अब आप बताइए, जैसे हम वहाँ चल रहे हों।", "wahaan kya-kya hai? ab aap bataaiye, jaise hum wahaan chal rahe hon.", "what is there? Now you tell it, as if we were walking there.")
        ListKind.SITUATIONS -> Line("کون کیا چاہتا تھا، اور بات کیسے بنی؟ اب آپ بتائیے۔", "कौन क्या चाहता था, और बात कैसे बनी? अब आप बताइए।", "kaun kya chaahta tha, aur baat kaise bani? ab aap bataaiye.", "who wanted what, and how was it settled? Now you tell it.")
        ListKind.PLOTS -> Line("اس میں کیا ہوتا ہے؟ اب آپ شروع سے آخر تک سنائیے۔", "इसमें क्या होता है? अब आप शुरू से आख़िर तक सुनाइए।", "ismein kya hota hai? ab aap shuru se aakhir tak sunaaiye.", "what happens in it? Now you tell it, from beginning to end.")
    }
    /** What the helper is asked before the recording. */
    fun whole(kind: ListKind) = when (kind) {
        ListKind.PLACES -> Line("اب شروع سے آخر تک لے چلیے، جیسے ہم دونوں وہاں چل رہے ہوں۔", "अब शुरू से आख़िर तक ले चलिए, जैसे हम दोनों वहाँ चल रहे हों।", "ab shuru se aakhir tak le chaliye, jaise hum donon wahaan chal rahe hon.", "Now take me through it from beginning to end, as if we were both walking there.")
        ListKind.THINGS -> Line("اب اسے ہاتھ میں لے کر سب کچھ بتائیے، اور ساتھ ساتھ کر کے دکھائیے۔", "अब इसे हाथ में लेकर सब कुछ बताइए, और साथ-साथ करके दिखाइए।", "ab ise haath mein lekar sab kuchh bataaiye, aur saath-saath karke dikhaaiye.", "Now take it in your hands and tell me everything, and show me as you go.")
        ListKind.SITUATIONS -> Line("اب شروع سے آخر تک بات کیجیے، جیسے سچ مچ ہو رہی ہو۔", "अब शुरू से आख़िर तक बात कीजिए, जैसे सचमुच हो रही हो।", "ab shuru se aakhir tak baat keejiye, jaise sachmuch ho rahi ho.", "Now act it out from beginning to end, as if it were real.")
        ListKind.PLOTS -> Line("اب پوری کہانی زبانی سنائیے، جیسے کسی دوست کو سناتے ہیں۔", "अब पूरी कहानी ज़बानी सुनाइए, जैसे किसी दोस्त को सुनाते हैं।", "ab poori kahaani zabaani sunaaiye, jaise kisi dost ko sunaate hain.", "Now tell the whole story from memory, the way you'd tell a friend.")
        ListKind.EVENTS, ListKind.DAYS -> Events.TELL_ALL
    }
    /** What a way from one place to another begins with, and what the learner is asked at the end of it. */
    val WAY = Line("راستے میں کیا کیا آتا ہے؟ پہلے بس بڑی بڑی چیزیں بتائیے۔", "रास्ते में क्या-क्या आता है? पहले बस बड़ी-बड़ी चीज़ें बताइए।", "raaste mein kya-kya aata hai? pehle bas badi-badi cheezein bataaiye.", "what do we pass on the way? First just the big things.")
    val WAY_BACK = Line("راستے میں کیا کیا آتا ہے؟ اب آپ بتائیے، جیسے ہم ساتھ چل رہے ہوں۔", "रास्ते में क्या-क्या आता है? अब आप बताइए, जैसे हम साथ चल रहे हों।", "raaste mein kya-kya aata hai? ab aap bataaiye, jaise hum saath chal rahe hon.", "what do we pass on the way? Now you tell it, as if we were going together.")

    /** What to ask to find what is still missing. */
    fun questions(kind: ListKind) = QUESTIONS.getValue(kind)
    fun between(g: InterviewGuide) = (g.questions + questions(g.list ?: ListKind.EVENTS)).distinct()

    /** What [step] is called for something of this [kind]. */
    fun step(kind: ListKind, step: EventStep): StepWords = when (kind to step) {
        ListKind.PLACES to EventStep.LIST -> StepWords("Name what's there", "Your guide names the big things, in the order you'd come to them.")
        ListKind.PLACES to EventStep.EXPAND -> StepWords(step.label, "Walk through it together in words, until nothing is missing.")
        ListKind.PLACES to EventStep.RECORD -> StepWords(step.label, "Your guide takes you through it, as if you were both walking there.")
        ListKind.PLACES to EventStep.TELL -> StepWords(step.label, "Now you take your guide through it.")
        ListKind.THINGS to EventStep.LIST -> StepWords("Say what it's for", "Your guide holds it, and says what people do with it.")
        ListKind.THINGS to EventStep.EXPAND -> StepWords("Try everything with it", "Open it, turn it, put it away, and talk about it as you go.")
        ListKind.THINGS to EventStep.RECORD -> StepWords(step.label, "Go on using it while you both talk.")
        ListKind.THINGS to EventStep.TELL -> StepWords(step.label, "Now you hold it and tell all about it.")
        ListKind.DAYS to EventStep.LIST -> StepWords("Say what happened", "Your guide goes back over the day, in a few plain steps.")
        ListKind.DAYS to EventStep.EXPAND -> StepWords(step.label, "Remember together what you've left out, until it's all there.")
        ListKind.DAYS to EventStep.RECORD -> StepWords(step.label, "Your guide tells the story of the day.")
        ListKind.SITUATIONS to EventStep.RECORD -> StepWords(step.label, "Act it out together, from beginning to end.")
        ListKind.PLOTS to EventStep.LIST -> StepWords("What happens, in short", "Your guide tells the plot in a few plain sentences.")
        ListKind.PLOTS to EventStep.EXPAND -> StepWords(step.label, "Remember the rest together: who wants what, what goes wrong, how it ends.")
        ListKind.PLOTS to EventStep.RECORD -> StepWords(step.label, "Your guide tells the whole plot from memory.")
        ListKind.PLOTS to EventStep.TELL -> StepWords(step.label, "Now you tell what happens in it.")
        else -> StepWords(step.label, if (kind != ListKind.EVENTS && step == EventStep.TELL) "Now you tell all of it." else step.sub)
    }
    fun words(kind: ListKind) = when (kind) {
        ListKind.PLACES -> CueWords("For each thing your guide names, put down a word or two that will remind them of it, in any script.", "The next thing", "At least %d things.",
            "Go through it together and ask what is in between: what stands next to it, who is there, what you hear and smell.", "Something that was missing", "Add something here", STEPS.record)
        ListKind.THINGS -> CueWords("For each thing people do with it, put down a word or two that will remind your guide, in any script.", "The next thing", "At least %d things.",
            "Keep it in your hands. One of you does something with it, and you both talk about what happens. One small thing can fill an hour.", "Something that was missing", "Add something here",
            "Both of you talk this time, and keep using it. Ask straight away about words you don't know: the answers are worth recording too.")
        ListKind.SITUATIONS -> STEPS.copy(record = "Act it out once without recording. Your guide plays you, and you play the other person, so that you hear first what you could say. Then record it.")
        ListKind.PLOTS -> CueWords("For each thing that happens, put down a word or two that will remind your guide of it, in any script.", "What happens next", "At least %d things.",
            "Go through it together and ask what else you both remember. If you remember it differently, all the better: talk it over.", "Something that was missing", "Add something here",
            "Let your guide tell it once without recording. Then record it. Nothing has to be exactly as in the film or the book.")
        ListKind.DAYS -> CueWords("For each thing that happened, put down a word or two that will remind your guide, in any script.", "What happened next", "At least %d things.",
            "Go back over the day together. Who was there, what did somebody say, what went wrong? You were there too, so help each other remember.", "Something you'd forgotten", "Add something here",
            "Let your guide tell it once without recording. Then record it. You were there, so you can put in what they forget.")
        ListKind.EVENTS -> STEPS
    }
    private val STEPS = CueWords("For each step your guide tells, put down a word or two that will remind them of it, in any script.", "The next step", "At least %d steps.",
        "Go through it together and ask what happens in between: who is there, what they say, what you hold in your hand. Even something short can grow to twenty steps.", "A step that was missing", "Add a step here",
        "Let your guide tell it once without recording. Then record it. You may help them remember what comes next.")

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
        ListKind.THINGS to listOf(
            Line("یہ کس چیز کا بنا ہے؟", "यह किस चीज़ का बना है?", "yeh kis cheez ka bana hai?", "What is it made of?"),
            Line("یہ کہاں سے ملتا ہے، اور کتنے کا؟", "यह कहाँ से मिलता है, और कितने का?", "yeh kahaan se milta hai, aur kitne ka?", "Where do you get one, and for how much?"),
            Line("اسے کون کون استعمال کرتا ہے؟", "इसे कौन-कौन इस्तेमाल करता है?", "ise kaun-kaun istemaal karta hai?", "Who uses it?"),
            Line("یہ نہ ہو تو کیسے کام چلاتے ہیں؟", "यह न हो तो कैसे काम चलाते हैं?", "yeh na ho to kaise kaam chalaate hain?", "How do people manage without one?"),
            Line("اس کے ساتھ اور کیا کیا کر سکتے ہیں؟", "इसके साथ और क्या-क्या कर सकते हैं?", "iske saath aur kya-kya kar sakte hain?", "What else can you do with it?")),
        ListKind.PLOTS to listOf(
            Line("یہ کس کی کہانی ہے؟", "यह किसकी कहानी है?", "yeh kiski kahaani hai?", "Whose story is it?"),
            Line("وہ کیا چاہتے ہیں؟", "वे क्या चाहते हैं?", "woh kya chaahte hain?", "What do they want?"),
            Line("گڑبڑ کہاں سے شروع ہوتی ہے؟", "गड़बड़ कहाँ से शुरू होती है?", "gadbad kahaan se shuru hoti hai?", "Where does the trouble begin?"),
            Line("وہ ایسا کیوں کرتے ہیں؟", "वे ऐसा क्यों करते हैं?", "woh aisa kyon karte hain?", "Why do they do that?"),
            Line("آخر میں کیا ہوتا ہے؟", "आख़िर में क्या होता है?", "aakhir mein kya hota hai?", "What happens in the end?"),
            Line("آپ کو کون سا حصہ سب سے اچھا لگا؟", "आपको कौन-सा हिस्सा सबसे अच्छा लगा?", "aapko kaun sa hissa sabse achha laga?", "Which part did you like best?")),
        ListKind.SITUATIONS to emptyList())
}
