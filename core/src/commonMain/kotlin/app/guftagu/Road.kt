package app.guftagu

/**
 * One activity on the way through a level. [entry] is what the specification in docs/spec calls it, and [title] and [sub] are what the learner sees.
 * [page] opens it in the app and [web] on the web, where it is "" for what only the app has. For sets of "Listen and point", [ids] are those that belong to it, and both open the next of them.
 * It counts as done after [enough] different ones, or as many days, by [count]. With 0 there is nothing to tick: it's there for whenever it suits.
 * [helper] needs somebody else and [free] is for those who want it, so the end of a level waits for neither. [speaks] is left out while someone only listens, and [english] for someone who wants to see no English.
 */
class RoadItem(
    val entry: String, val title: String, val sub: String, val picture: String, private val page: String, private val web: String, val enough: Int = 1,
    val helper: Boolean = false, val speaks: Boolean = false, val free: Boolean = false, val english: Boolean = false, private val ids: List<String> = emptyList(), val count: Tally.() -> Int = { 0 },
) {
    /** The level it belongs to: "P3-02" is in the third. */
    val phase get() = entry[1].digitToInt()
    /** Whether the end of the level waits for it. */
    val needed get() = enough > 0 && !helper && !free
    /** What votes on it go by ([Ratings]). Two steps of one entry that open the same page are one activity. Votes already cast stay with the old name if [entry] or [page] changes. */
    val id get() = "$entry:${page.trimEnd(':')}"
    /** What its page is called, before any set of it is chosen. */
    internal val start get() = page
    internal val address get() = web
    internal val sets get() = ids
    val onWeb get() = web.isNotEmpty()
    /** Where it is on the web for anybody, whatever they have done: of its sets, the first. */
    val link get() = web + ids.firstOrNull().orEmpty()

    fun page(tally: Tally) = page + next(tally)
    fun web(tally: Tally) = web + next(tally)
    /** Of its sets, the first that suits how the learner speaks and isn't done, or else the first that suits. */
    private fun next(tally: Tally): String {
        if (ids.isEmpty()) return ""
        val stop = tally.store.settings.effectiveSpectrum
        val fit = ids.filter { id -> tally.content.metadata.of(SI, id)?.let { stop in it.register } != false }.ifEmpty { ids }
        return fit.firstOrNull { "$SI:$it" !in tally.store.finished } ?: fit.first()
    }
    internal companion object { const val SI = "si" }
}

/** What a learner has done, as [RoadItem.count] asks about it. The web has the names of the app's stories only once their file is there. */
class Tally(val content: Content, library: List<Clip>, val store: Store) {
    private val clips by lazy { (content.clips + library).associateBy { it.id } }
    private val done get() = store.finished.keys
    /** Different things finished whose name begins with [start], leaving out those that begin with one of [not]. */
    fun of(start: String, vararg not: String) = done.count { k -> k.startsWith(start) && not.none { k.startsWith(it) } }
    /** How many of the [ids] of one [kind] are finished. */
    fun of(kind: String, ids: Collection<String>) = ids.count { "$kind:$it" in done }
    /** On how many days [key] was finished. */
    fun days(key: String) = store.days.values.count { key in it.done }
    /** How many different questions whose name begins with [start] the learner has answered at length, leaving out those that begin with one of [not]. */
    fun told(start: String, vararg not: String) = store.told.values.map { it.round }.filter { r -> r.startsWith(start) && not.none { r.startsWith(it) } }.distinct().size
    /** Books heard of the second level, or of the first. */
    fun books(second: Boolean) = done.count { it.startsWith("book:") && (Curriculum.bookPhase(it.substringAfter(':'), content.metadata) > 1) == second }
    /** Recordings of real people heard that are of level [phase]. */
    fun recordings(phase: Int) = done.count { k -> k.startsWith("clip:") && clips[k.substringAfter(':')]?.let { Curriculum.clipPhase(it, content.common, content.pace) == phase } == true }
    /** Scenes of films gone through with a helper. A whole film has a name of its own, without the scene. */
    fun scenes() = done.count { it.startsWith("${Films.PAGE}:") && it.count { c -> c == ':' } == 2 }
    /** Plots read to the end. A part of one has a name of its own, with its number. */
    fun plots() = done.count { it.startsWith("${Plots.KIND}:") && it.count { c -> c == ':' } == 1 }
    /** Programmes heard, up to the fifth level or beyond it. */
    fun shows(beyond: Boolean) = done.count { it.startsWith("show:") && (Curriculum.showPhase(it.substringAfter(':'), content.metadata) > 5) == beyond }
}

/** How far a learner has got with [step]: [n] done, and whether that is [enough]. */
class RoadMark(val step: RoadItem, val n: Int) { val enough get() = step.enough in 1..n }

/**
 * The way through each level: its activities, in the order in which docs/spec gives them, and what is done. It opens everything and forces nothing.
 *
 * A new activity joins with one [RoadItem] in [ALL], where its entry stands in the specification. An entry that is built and isn't something to open is named in [ASIDE] instead.
 * `just spec-check` says so when one is in neither. Titles and subtitles need their line in urdu.txt, as every text does.
 */
object Road {
    private const val POINT = "Hear a sentence and tap the matching picture before seeing the words"
    private const val GUIDES = "Guided routines, memories, tours, and field listening"
    private val WHOM = listOf("pronoun_actions", "who_speaks", "done_to", "me_or_you", "given_to", "whose_is_it", "mine_yours", "left_out")
    private val POLITE = listOf("hello_namaste", "hello_salaam", "thanks_sorry", "which_you", "polite_offers")
    private val GRAMMAR = listOf("negation_pairs", "want_things", "want_to_do", "can_cannot", "must_neednt", "because_why", "ifthen_choices", "if_weather", "before_after", "one_then_other", "neither_both", "one_who")
    private fun sets(entry: String, title: String, sub: String, picture: String, enough: Int, ids: List<String>) =
        RoadItem(entry, title, sub, picture, "si:", "/si/", enough, ids = ids) { of(RoadItem.SI, ids) }

    val ALL: List<RoadItem> = listOf(
        // ---- Level 1
        RoadItem("P1-02", "First words, one at a time", "Two pictures to begin with. Another joins when you know them by ear.", "cat", PointPack.KIND, "/point", 12) { of("point:") },
        RoadItem("P1-05", "Your picture words", "Listen, and point at each picture as you hear it.", "words", PointPack.BOOK, "/pointed", 0),
        RoadItem("P1-06", "Hear it and do it", "Stand, sit, open, close: a voice says it, and you do it.", "do_clap", Routine.KIND, "/do", 4) { of("do:") },
        RoadItem("P1-07", "Put it there", "A room, a market and a town: hear where things go, and put them there.", "bazaar", Board.KIND, "/put", 3) { of("put:") },
        sets("P1-07", "Where is it?", "Hear on, under, inside, near, toward, and from", "si_on_table", 1, listOf("to_from_spatial")),
        sets("P1-08", "Who is doing it?", POINT, "si_girl_read", 4, WHOM),
        RoadItem("P1-09", "Number bingo", "Two or more people, a card each, and numbers to listen for", "number_47", Bingo.KEY, "/bingo", helper = true) { days(Bingo.KEY) },
        RoadItem("P1-10", "Yes or no?", "Hear a sentence about a picture you know. Is it true?", "si_no_eat", YesNo.KEY, "/yesno", 2) { days(YesNo.KEY) },
        sets("P1-11", "How are you? Three ways to ask", POINT, "pl_in_dadi", 3, POLITE),
        RoadItem("P1-12", "Practise with someone", "A teacher, a friend or a relative beside you, and the app between you", "friends", TOGETHER, "/together", 3, helper = true) { days(TOGETHER) },
        RoadItem("P1-13", "Videos for beginners", "Slow talk about what you can see, almost without English", "world", "watching", "/watching", 12) { of("watch:") },
        RoadItem("P1-13", "Picture books", "The pictures tell you what the words mean", "rain", "part:books", "/books", 4) { books(second = false) },
        RoadItem("P1-14", "The big review", "Everything you've met so far, by ear", "eye", Refresh.KEY, "/refresh", 2) { days(Refresh.KEY) },
        RoadItem("P1-14", "Who finds it first?", "Two players, the same pictures, and one voice", "ear", "${Refresh.KEY}:${Refresh.TWO}", "/race", helper = true) { of("${Refresh.KEY}:${Refresh.TWO}") },
        RoadItem("P1-15", "Train your ear", "Tell tricky Hindi and Urdu sounds apart by ear", "voices", "phonemes", "/phonemes", 5) { of("phonemes:") },
        RoadItem("P1-16", "Say what you know by ear", "Up to three tries at a word, beside a speaker", "calls", Sayable.PAGE, "/say", 3, speaks = true) { days(Sayable.PAGE) },
        RoadItem("P1-17", "Half the facts each", "Each person sees half the facts on their own screen", "friends", "partner", "/partner", 3, helper = true, speaks = true) { of("barrier", BarrierKind.entries.filter { !it.scene }.map { it.wire }) },
        RoadItem("P1-18", "Arrange, draw, find what differs", "Three more games in which each of you has half", "si_near_table", "partner", "/partner", 3, helper = true, speaks = true) { of("barrier", BarrierKind.entries.filter { it.scene }.map { it.wire }) },
        RoadItem("P1-19", "Everyday situations", "Four pictures, listened to by ear before seeing the words", "chai", "strips", "/strips", 10) { of("strip:") },
        RoadItem("P1-20", "A busy picture", "A teacher, a friend or a relative beside you, and the app between you", "city", TOGETHER, "/together", 3, helper = true) { of("$TOGETHER:${Busy.KIND}:") },
        RoadItem("P1-21", "Who, where, when, why?", "Somebody is going somewhere. Hear a question, and tap its answer.", "school", Questions.KEY, "/questions", 2) { days(Questions.KEY) },
        sets("P1-21", "Who, where, when, what?", "Match everyday questions to the right scene", "si_near_table", 1, listOf("question_words")),
        RoadItem("P1-21", "Now you ask", "Six journeys, and one of them is meant. Ask until you know which.", "on_foot", Questions.GAME, "/youask", 2) { days(Questions.GAME) },
        RoadItem("P1-22", "Days, the clock and the weather", "Hear a day, a time or the weather, and find it on a calendar or a clock.", "clock", When.KIND, "/when", 5) { of("${When.KIND}:") },
        RoadItem("P1-23", "Find the way", "Turn right, go past the bank: drive a car where the voice says.", "crossing", TownMap.KIND, "/way", 3) { of("way:") },
        RoadItem("P1-24", "At the market", "Ask the price, bargain, pay, and count your change", "note_50", Market.KEY, "/market", 2) { of(Market.KEY, TradeKind.entries.filter { !it.aloud }.map { it.id }) },
        RoadItem("P1-24", "Buy and sell aloud", "Ask the price and bargain in your own voice", "bazaar", Market.KEY, "/market", 2, speaks = true) { of(Market.KEY, TradeKind.entries.filter { it.aloud }.map { it.id }) },
        RoadItem("P1-24", "Buy and sell together", "A secret card each, and money on the table. Then you swap.", "friends", "${Market.KEY}:${Market.TWO}", "/market?n=${Market.TWO}", helper = true, speaks = true) { of("${Market.KEY}:${Market.TWO}") },
        sets("P1-25", "Can they or can't they?", POINT, "gr_can_reach", 6, GRAMMAR),
        RoadItem("P1-26", "Act it out", "One of you acts without a word, and the other says what's happening.", "feel_surprised", Acting.KEY, "/acting", 2, helper = true, speaks = true) { days(Acting.KEY) },
        RoadItem("P1-27", "Forty sessions with a guide", "An hour each, laid out for the two of you", "friends", Sessions.PAGE, "/sessions", 40, helper = true) { of("${Sessions.ONE}:") },

        // ---- Level 2
        RoadItem("P2-01", "Make up a story from pictures", "A story in pictures, and the words are yours", "stories", TOGETHER, "/pictures", 4, helper = true) { of("$TOGETHER:", "$TOGETHER:strip:", "$TOGETHER:${Busy.KIND}:") },
        RoadItem("P2-02", RETOLD, "The same pictures, and how the story sounds once it is over.", "tale", RECORDED, "/recordings", 1, helper = true) { told("past:") },
        RoadItem("P2-03", "New words from a picture story", "Hear them again after the story, one at a time.", "words", RECORDED, "/recordings", 6, helper = true) { of("newword:") },
        RoadItem("P2-05", "Three stories from your life", "Tell each one now, and again every three months", "speaking", "stories3", "/life", 3, speaks = true) { told("life-") },
        RoadItem("P2-05", "A short look back", "After a session: what went well, what next, and now and then a minute of you", "friends", LookBack.PAGE, "/lookback", 3, helper = true) { days(LookBack.PAGE) },
        RoadItem("P2-06", "Real voices", "Short recordings of real people", "voices", "part:voices", "/all", 5) { recordings(2) },
        RoadItem("P2-07", "Heard first, seen later", "A story for your ears. The pictures come afterwards.", "ear", Unseen.KIND, "/unseen", 4) { of("${Unseen.KIND}:") },
        RoadItem("P2-07", "Picture books", "The pictures tell you what the words mean", "rain", "part:books", "/books", 4) { books(second = true) },
        RoadItem("P2-08", "Old tales", "To hear and to read", "tale", "part:stories", "/stories", 3) { of("story", content.fables.map { it.id }) },
        RoadItem("P2-09", "Routines", "Do it, say it, then teach it", "chai", "routines", "/routines", 4) { of("make:") + of("chai:") },
        RoadItem("P2-10", "Role-plays for two", "Two people, two secret cards, and your own words", "friends", "roles", "/roles", 4, helper = true, speaks = true) { of("${RolePlay.KIND}:") },
        RoadItem("P2-11", "What you missed comes back", "The sounds and sentences you miss most, until you have them", "ear", Snags.KEY, "/snags", 0),
        RoadItem("P2-12", "Sketch a life story", "Draw scenes, boxes, or a quick map while recording a personal story", "home", "sketch", "/sketches", 1, helper = true, speaks = true) { of("$SKETCH:") },
        RoadItem("P2-13", GuideStories.TITLE, GuideStories.SUB, "stories", GuideStories.PAGE, "/theirs", 1, helper = true, speaks = true) { of("${GuideStories.PAGE}:") },
        RoadItem("P2-14", "Keep the talk going", "Short phrases from real phone calls, for when you'd otherwise fall silent", "calls", "keep", "/calls", 3) { of("keep:") },

        // ---- Level 3
        RoadItem("P3-01", "Familiar stories", "Well-known tales retold in everyday Hindi and Urdu, so you already know the plot before listening.", "tale", "part:stories", "/stories", 4) { of("story", content.bridge.map { it.id }) },
        RoadItem("P3-02", "How a day goes", "Buying bread, catching a bus: told step by step by someone who does it", "bazaar", Events.PAGE, "/events", 3, helper = true) { told("event-", "event-place_", "event-way_", "event-thing_", "event-plot-") },
        RoadItem("P3-03", "Remember when we…", "Do something together, and next time tell each other what happened", "friends", Shared.PAGE, "/remember", 2, helper = true) { store.ideas.values.count { it.kind == ListKind.DAYS && Events.key(it.id) in store.finished } },
        RoadItem("P3-04", "Wordless shorts to narrate", "Wordless CC-BY shorts to narrate live or retell smoothly", "world", "silents", "/silent", 3, speaks = true) { of("silent:") },
        RoadItem("P3-05", "Be me for a while", "Hear what you could say, then say it yourself", "speaking", Swaps.PAGE, "/swaps", 3, helper = true, speaks = true) { of("${Swaps.ONE}:") },
        RoadItem("P3-05", "Conversations", "You take one side", "talks", "part:talks", "/talks", 4, speaks = true) { of("talk:") },
        RoadItem("P3-06", "Places and things we both know", "Your street, the market, a lock and key: talked through by someone who knows them", "lamp", Familiar.PAGE, "/known", 3, helper = true) { listOf("place", "way", "thing").sumOf { of("interview:${it}_") } },
        RoadItem("P3-07", "Ten real lines", "Hear one form in lines people really said, then tell something with it", "language", "forms", "/forms", 4) { of("form:") },
        RoadItem("P3-08", "Make up a story by turns", "A sentence each, until it has an ending", "tale", "${Tales.PAGE}:${TaleKind.TURNS.wire}", "/tales?kind=turns", 2, helper = true, speaks = true) { store.tales.values.count { t -> t.kind == TaleKind.TURNS && t.part.told } },
        RoadItem("P3-09", "Lists to draw on", "Events, days, places, things and situations for the two of you", "friends", Lists.PAGE, "/lists", 1, helper = true) { store.ideas.size },
        RoadItem("P3-10", "Know the plot first", "A little of it each day in English, and then the story itself", "tale", Plots.PAGE, "/plots", 2, free = true, english = true) { plots() },
        RoadItem("P3-10", "Stories", "To hear and to read", "stories", "part:stories", "/stories", 4) { of("story", (content.stories + content.longer).map { it.id }) },
        RoadItem("P3-12", "Meet new people", "A few ideas at a time, for where you live", "welcome", Meeting.PAGE, "/meeting", 0),
        RoadItem("P3-13", "Things to talk about", "A question, and your own answer", "speaking", "things", "/topics", 3, speaks = true) { of("topic:") },
        RoadItem("P3-14", "Plots of films and books", "A film or a book you both know: your guide tells what happens in it.", "poetry", "${Lists.PAGE}:${ListKind.PLOTS.wire}", "/lists?kind=${ListKind.PLOTS.wire}", 2, helper = true) { store.ideas.values.count { it.kind == ListKind.PLOTS && Events.key(it.id) in store.finished } },
        RoadItem("P3-14", "Follow a news story", "The same story for several days, until its words are yours", "radio", News.PAGE, "/news", 1, free = true) { of("${News.PAGE}:") },
        RoadItem("P3-15", ToFriend.TITLE, ToFriend.SUB, "friends", ToFriend.PAGE, "/friend", 1, helper = true) { of("${ToFriend.PAGE}:") },
        RoadItem("P3-16", "Tell it to your guide", "Your stories, your weekend, a long story in parts", "stories", Tales.PAGE, "/tales", 2, helper = true, speaks = true) { store.tales.values.count { t -> !t.kind.stretch && t.kind != TaleKind.TURNS && t.parts.any { it.told } } },
        RoadItem("P3-17", "Learn to read", "A few letters at a time", "poetry", "part:reading", "/reading", 5, free = true) { Script.entries.sumOf { of("${it.id}:") } },

        // ---- Level 4
        RoadItem("P4-01", "Ask someone about their life", "Questions for a call to a friend or a relative", "friends", "asking", "/asking", 2, helper = true) { store.talks.size },
        RoadItem("P4-02", "What to ask more about", "Your plan for the weeks ahead, from what people told you", "other", AskMore.PAGE, "/askmore", 3, helper = true) { store.lives.values.sumOf { l -> l.more.count { it.story.isNotEmpty() } } },
        RoadItem("P4-03", "Talk about the recording", "Talk about it, and record the talk", "talks", RECORDED, "/recordings", 0, helper = true),
        RoadItem("P4-04", "A day in someone's work", GUIDES, "city", "interviews", "/interviews", 3, helper = true) { of("interview:work_") + of("interview:grand_workday") },
        RoadItem("P4-05", "Lists of life", "What else do people do after supper? And what is all of it called?", "people", LifeLists.PAGE, "/lifelists", 2, helper = true) { store.lifeLists.values.count { it.did(ListStep.OTHERS) } + of("interview:lists_") },
        RoadItem("P4-06", Noticing.TITLE, Noticing.SUB, "bazaar", Noticing.PAGE, "/noticing", 3, helper = true, speaks = true) { days(Noticing.PAGE) + of("interview", listOf("observe_market", "triangulate_topic")) },
        RoadItem("P4-08", "Tell me about your day", "Talk for a minute or two, listen back, and get help from any AI assistant if you like.", "speaking", "tell", "/tell", 4, speaks = true) { store.told.values.count { it.first == 0 } },
        RoadItem("P4-08", "Sentence by sentence", "Hear yourself with a guide, and how they'd say it", "voices", Sentences.PAGE, "/sentences", 1, helper = true, speaks = true) { store.told.values.count { it.said.isNotEmpty() } },
        RoadItem("P4-09", "Tell it to many people", "The same story gets better with every person you tell", "friends", PassOn.PAGE, "/passon", 3, helper = true, speaks = true) { days(PassOn.PAGE) },
        RoadItem("P4-10", "Write to someone", "A journal for somebody you know, with room for their answer", "letter", Writing.PAGE, "/writing", 3, helper = true, speaks = true) { days(Writing.PAGE) },
        RoadItem("P4-11", "Sorry, please, would you mind", "Hear how people ask, agree, say no, apologise and promise, and how it changes with who they're talking to", "pl_bump_sorry", "acts", "/acts", 3) { of("act:") },
        RoadItem("P4-12", "Real voices", "People talking about their lives and work", "voices", "part:voices", "/all", 8) { recordings(4) },
        RoadItem("P4-13", "Your week in the language", "Home, work, friends: small changes you choose", "clock", Week.PAGE, "/week", 0),

        // ---- Level 5
        RoadItem("P5-01", "Real voices", "People talking to each other, not to you", "calls", "part:voices", "/all", 8) { recordings(5) },
        RoadItem("P5-01", "Shows and podcasts", "Listen there, come back, and talk about it here.", "world", "part:world", "/shows", 3) { shows(beyond = false) },
        RoadItem("P5-02", TenSteps.TITLE, TenSteps.SUB, "voices", TenSteps.PAGE, "/steps", 1) { of("${TenSteps.PAGE}:") },
        RoadItem("P5-03", "Recordings and stories", "Record someone you know, or bring in what you have", "friends", RECORDED, "/recordings", 0),
        RoadItem("P5-04", "Watch a film together", "Films and serials, one scene at a time", "poetry", Films.PAGE, "/cinema", 4, helper = true) { scenes() },
        RoadItem("P5-05", "Words that shrink away", "Hear them in real lines, and take out each one as it gets easy", "words", "track", "", 3, free = true) { days("track") },
        RoadItem("P5-06", "What was really going on?", "Talk over a recording: who they are, why they say it like that, and what you'd have done", "voices", Behind.PAGE, "/behind", 3, free = true) { of("${Behind.PAGE}:") },
        RoadItem("P5-07", "A proverb for the moment", "A hundred moments, and what people say in them", "poetry", "sayings", "/sayings", 4) { of("say:") },
        RoadItem("P5-08", "Talks that stretch you", "Argue for a view, explain your work, give a short talk", "opinion", Tales.STRETCH_PAGE, "/stretch", 3, helper = true, speaks = true) { store.tales.values.count { t -> t.kind.stretch && t.parts.any { it.told } } },
        RoadItem("P5-09", "One thing, four ways", "Say it to a child, a friend, an elder and an official", "people", Ways.PAGE, "/ways", 6) { of("${Ways.ONE}:") },
        RoadItem("P5-10", "Something to read", "Letters, stories, news and jokes, from easy to hard", "newspaper", Reads.PAGE, "/reads", 5) { of("${Reads.PAGE}:") },
        RoadItem("P5-11", "Join a group", "Find people who do what you like, and become one of them", "people", Groups.PAGE, "/groups", 0),

        // ---- Level 6
        // The tick goes once it is time to ask again.
        RoadItem("P6-01", "Am I still growing?", "A few quick questions, every three months", "nature", Growing.PAGE, "/growing", 1) { if (Growing.due(store)) 0 else 1 },
        RoadItem("P6-02", "Focus sprints & lifestyle", "Rate the parts of your life, and see where to work first", "world", "sprints", "/sprints", 1) { of("sprint:") + of("un6:") + store.sprint.ratings.size },
        RoadItem("P6-03", Weeks.TITLE, Weeks.SUB, "mechanic", Weeks.PAGE, "/weeks", 1, helper = true, speaks = true) { store.weeks.values.count { Weeks.next(it, store) == null } },
        RoadItem("P6-04", Comeback.TITLE, Comeback.SUB, "welcome", Comeback.PAGE, "/comeback", Comeback.COUNT, free = true) { days(Comeback.PAGE) },
        RoadItem("P6-05", "Shows and podcasts", "Listen there, come back, and talk about it here.", "city", "part:world", "/shows", 4) { shows(beyond = true) },
        RoadItem("P6-06", "Making room in the week", "Bigger changes, one at a time: for you, your family or your team", "family", Week.ROOM, "/room", 0),
        RoadItem("P6-07", Newer.TITLE, Newer.SUB, "give", Newer.PAGE, "/newer", 3, helper = true) { Newer.count(store) },
    )

    /** Each activity that can be voted on, once. */
    val activities: List<RoadItem> = ALL.distinctBy { it.id }
    /** How often the activity [id] has been done, all its steps together. */
    fun done(id: String, tally: Tally) = ALL.filter { it.id == id }.sumOf { it.count(tally) }
    /** The activity that the app's page [route] belongs to, or the web's page if [web], or null where that isn't plain: some pages serve several. */
    fun at(route: String, web: Boolean = false): RoadItem? {
        val parts = route.trim('/').split(if (web) '/' else ':'); val head = ONE[parts[0]] ?: parts[0]
        val here = activities.filter { (if (web) it.address.trim('/').substringBefore('?') else it.start.trimEnd(':')) == head }
        return here.singleOrNull() ?: here.singleOrNull { parts.getOrNull(1) in it.sets }
    }
    /** What one of something is called, where its list has another name. */
    private val ONE = mapOf("strip" to "strips", "act" to "acts", "form" to "forms", "silent" to "silents", "chai" to "routines", "make" to "routines", Plots.KIND to Plots.PAGE, Sessions.ONE to Sessions.PAGE, RolePlay.KIND to "roles", Ways.ONE to Ways.PAGE, "topic" to "things", "subject" to "things", "watch" to "watching", "talk" to "part:talks", Unseen.FIRST to Unseen.KIND)

    /** What is built, wholly or in part, and has no step of its own, with the reason. */
    val ASIDE = mapOf(
        "P1-01" to "the drawings", "P1-03" to "how every sentence is made", "P1-04" to "the packs of P1-02",
        "P2-04" to "opens each session with a guide",
        "P3-18" to "what comes after the small talk in a session with a guide",
        "P3-11" to "how the next recording is chosen",
        "P4-07" to "the films of P3-04",
    )

    /** The page that keeps what helpers recorded. */
    private const val RECORDED = "recordings"
    /** What a sketched story is called among the things done, before the name of what it is about. */
    const val SKETCH = "sketched"

    /** The files with the stories that level [phase] counts, by the names the web knows them by. */
    fun files(phase: Int): List<String> = when (phase) { 2 -> listOf("tales"); 3 -> listOf("bridge", "stories", "tales"); else -> emptyList() }

    /** The activities of level [phase] in order. Speaking is left out for someone who only listens for now, English for whoever wants to see none, and on the [web] what only the app has. */
    fun of(phase: Int, tally: Tally, web: Boolean = false): List<RoadMark> =
        ALL.filter { it.phase == phase && !(it.speaks && tally.store.settings.listenOnly) && !(it.english && !Plots.on(tally.store.settings)) && (it.onWeb || !web) }.map { RoadMark(it, it.count(tally)) }

    /** What to go on with: the first thing not tried yet, or else the first with more to do. Whoever has no helper isn't sent to look for one. */
    fun next(road: List<RoadMark>): RoadMark? = road.filter { it.step.needed && !it.enough }.let { open -> open.firstOrNull { it.n == 0 } ?: open.firstOrNull() }

    /** Whether enough of everything is done that one person can do alone. */
    fun finished(road: List<RoadMark>) = road.any { it.step.needed } && next(road) == null
}
