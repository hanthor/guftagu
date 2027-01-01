package app.guftagu

/** What a learner can tell a helper at length. [more] kinds are gone on with another day, a part at a time. [stretch] kinds are on a page of their own, for those who can already tell a story: arguing, explaining and giving a talk, with the subjects in core/src/texts/stretch.txt. */
enum class TaleKind(val wire: String, val label: String, val sub: String, val hint: String, val picture: String, val more: Boolean = false, val stretch: Boolean = false) {
    BACK("back", "Tell a story back", "A story you've both heard. Tell it in your own words, with the new ones you met in it.", "Another story you've both heard", "stories"),
    LIFE("life", "A story from my life", "Something that happened to you. Get all the way through it, however hard it gets.", "Something that happened to me", "speaking"),
    WEEKEND("weekend", "What I did at the weekend", "Or yesterday, if it wasn't like every other day. Tell every little thing.", "What was special about it", "chai"),
    PARTS("parts", "A long story, in parts", "A story that goes on and on. Tell a little more of it each time you meet.", "What the story is about", "books", more = true),
    NEWS("news", "What everyone is talking about", "Your guide tells you what people are discussing. Come back to it for what's new.", "What people are talking about", "bazaar", more = true),
    TURNS("turns", "Make up a story by turns", "A sentence each, until it has an ending. Then your guide tells all of it.", "What the story is about", "tale"),
    VIEW("view", "Argue for a view", "Say what you think and defend it, while your guide takes the other side.", "Something you have a firm view on", "opinion", more = true, stretch = true),
    WORK("work", "Explain what you do", "Your work, what you studied, or what you love doing, to someone who knows nothing about it.", "What you'll explain", "language", more = true, stretch = true),
    TALK("talk", "Give a short talk", "Five minutes on your feet, and questions at the end.", "What your talk is about", "speaking", more = true, stretch = true)
}

/** What is done with each part, always in this order. */
enum class TaleStep(val label: String) { TELL("Tell it"), RECORD("Your guide tells it"), CLEAR("Clear it up") }

/** One sitting: whether it was [told], a few words on where it stopped in [note], the id of the helper's recording in [story], and whether that is [clear] now. [day] is when it was told. [turns] are the sentences of a story made up by turns, a few words for each or none; see [ByTurns]. */
data class TalePart(val told: Boolean = false, val note: String = "", val story: String = "", val clear: Boolean = false, val day: Long = 0, val turns: List<String> = emptyList())

/** Something a learner tells a helper. It is about [text], in the pair's own words, or about what [about] names: one of [Tales.IDEAS], or a story from the app. [at] is when it was begun. [over] is set when a long one has come to its end. */
data class Tale(val id: String, val kind: TaleKind, val text: String, val about: String, val at: Long, val parts: List<TalePart> = listOf(TalePart()), val over: Boolean = false) {
    val part get() = parts.last()
    /** How far it has got, to compare two copies of it. */
    val reach get() = (parts.size * 4 + (if (part.told) 1 else 0) + (if (part.story.isNotEmpty()) 1 else 0) + (if (part.clear) 1 else 0)) * (ByTurns.MOST + 1) + part.turns.size
    /** Where a long one had got to when it was last told, or "" if nobody put it down. */
    val stopped get() = parts.lastOrNull { it.told && it.note.isNotEmpty() }?.note.orEmpty()
}

/** Getting to talk more: the learner tells something as far as they can, and then the helper tells the same in their own way, recorded, for the learner to hear again. */
object Tales {
    const val PAGE = "tales"
    /** One of them, and with a number after it one of its steps. */
    const val ONE = "tale"
    /** After the number of one of them, for the learner to record themselves telling it. */
    const val SELF = "self"
    /** Talking that stretches: the page of the [TaleKind.stretch] kinds and the long story. */
    const val STRETCH_PAGE = "stretch"
    /** The longest that a talk may be recorded, in seconds. Anything else a learner tells stops at [Telling.MOST]. */
    const val TALK_MOST = 900
    /** The longest a title or a note may be. */
    const val LETTERS = 80
    private const val ROUND = "tale-"
    private const val STORY = "story:"

    /** Something new to tell, or null if [text] is empty and [about] too. */
    fun new(kind: TaleKind, text: String, about: String, at: Long, all: Collection<Tale>): Tale? {
        val t = text.trim().take(LETTERS); if (t.isEmpty() && about.isEmpty()) return null
        // Two in one moment must not share an id.
        return Tale(generateSequence(at) { it + 1 }.map { "$it" }.first { n -> all.none { it.id == n } }, kind, t, about, at)
    }

    /** The story from the app that [t] is about, if it's about one and the app still has it. */
    fun story(t: Tale, content: Content) = if (t.about.startsWith(STORY)) content.allStories.find { STORY + it.id == t.about } else null
    /** What it is called, or null if it is about something the app no longer has. A story's own name isn't in every script. */
    fun title(t: Tale, content: Content): Line? = when {
        t.about.isEmpty() -> Line(t.text, t.text, t.text, t.text)
        t.about.startsWith(STORY) -> story(t, content)?.let { Line(it.ur, "", "", it.title) }
        else -> ideas(t.kind).find { it.first == t.about }?.second
    }
    /** The app's stories that the learner has heard and hasn't told back here, the latest first, with what each is known by. */
    fun heard(content: Content, store: Store): List<Pair<String, Story>> {
        val had = store.tales.values.mapTo(HashSet()) { it.about }
        return content.allStories.map { STORY + it.id to it }.filter { (k, _) -> k in store.finished && k !in had }.sortedByDescending { (k, _) -> store.finished[k] }
    }

    /** What [step] of [kind] is called. */
    fun label(kind: TaleKind, step: TaleStep) = if (kind == TaleKind.TURNS && step == TaleStep.TELL) "Make it up" else step.label
    /** What to do next with the part it is at, or null when that is done. If the recording is gone before it was cleared up, it is back to making one. */
    fun next(t: Tale, stories: Collection<PrivateStory>): TaleStep? = t.part.run { when {
        !told -> TaleStep.TELL
        clear -> null
        stories.none { it.id == story } -> TaleStep.RECORD
        else -> TaleStep.CLEAR
    } }
    /** Whether another part can be begun. */
    fun goesOn(t: Tale, stories: Collection<PrivateStory>) = t.kind.more && !t.over && next(t, stories) == null
    fun goOn(t: Tale) = t.copy(parts = t.parts + TalePart())
    /** Whether nothing is left to do. What people are talking about is never over, unless the pair says so. */
    fun done(t: Tale, stories: Collection<PrivateStory>) = next(t, stories) == null && !goesOn(t, stories)
    /** What to go on with, best first: what is half done, then a long one waiting for its next part; what was touched last leads. */
    fun open(all: Collection<Tale>, stories: Collection<PrivateStory>) = all.filter { !done(it, stories) }
        .sortedWith(compareBy<Tale>({ goesOn(it, stories) }, { t -> -t.parts.maxOf { it.day } }, { -it.at }).thenBy { it.id })
    /** The helper's last recording before the part it is at, to hear before going on. */
    fun before(t: Tale, stories: Collection<PrivateStory>): PrivateStory? = t.parts.dropLast(1).asReversed().firstNotNullOfOrNull { p -> stories.find { it.id == p.story } }

    /** What [Telling.round] has when a learner records themselves telling part [n]. */
    fun round(t: Tale, n: Int = t.parts.lastIndex) = "$ROUND${t.id}-$n"
    /** The learner's latest recording of themselves telling part [n]. */
    fun mine(t: Tale, n: Int, all: Collection<Telling>) = all.filter { it.round == round(t, n) }.maxByOrNull { it.id }
    /** The question that part [n] answers. */
    fun prompt(t: Tale, content: Content, n: Int = t.parts.lastIndex): Prompt? = if (t.kind.stretch && !holdsText("stretch.txt") || t.kind == TaleKind.TURNS && !holdsText("turns.txt")) null else title(t, content)?.let { l ->
        val ask = if (t.kind.stretch) question(t, n) else ask(t.kind, n)
        Prompt(round(t, n), if (l.hi.isEmpty()) ask else Line("${l.ur}: ${ask.ur}", "${l.hi}: ${ask.hi}", "${l.ro}: ${ask.ro}", "${l.en}: ${ask.en}"), emptySet())
    }
    fun asked(round: String, store: Store, content: Content): Prompt? {
        if (!round.startsWith(ROUND)) return null
        val (id, n) = round.removePrefix(ROUND).split('-').takeIf { it.size == 2 } ?: return null
        return store.tales[id]?.let { prompt(it, content, n.toIntOrNull() ?: return null) }
    }

    private fun said(kind: TaleKind, what: String) = (if (kind == TaleKind.TURNS) TURNS else STRETCH).of(kind.wire).filter { it[0] == what }.map { it.line(1) }
    /** Subjects of [kind] to begin with, for whoever can't think of anything, with what each is kept under. */
    fun ideas(kind: TaleKind): List<Pair<String, Line>> = IDEAS[kind].orEmpty() + if ((kind.stretch || kind == TaleKind.PARTS) && holdsText("stretch.txt")) STRETCH.all(kind.wire).map { (id, lines) -> id to lines[0].line(0) } else if (kind == TaleKind.TURNS && holdsText("turns.txt")) TURNS.all(kind.wire).map { (id, lines) -> id to lines[0].line(0) } else emptyList()
    /** What there is to say about [t] on each of the days it is come back to. A subject of the learner's own has questions that suit any. */
    fun questions(t: Tale): List<Line> = STRETCH.all(t.kind.wire).find { it.first == t.about }?.second?.drop(1)?.map { it.line(0) } ?: said(t.kind, "then")
    /** The question of day [n], from 0: first all of it, then a question a day, and once those are used up, the whole of it again. */
    fun question(t: Tale, n: Int): Line = if (n == 0) said(t.kind, "ask").single() else questions(t).getOrNull(n - 1) ?: said(t.kind, "again").single()
    /** Words that hold such talk together. */
    fun ways(kind: TaleKind): List<Line> = if (kind.stretch) said(kind, "way") else emptyList()
    /** What the learner should know before such talk. */
    fun how(kind: TaleKind) = when (kind) {
        TaleKind.VIEW -> "Say what you think and why. When your guide disagrees, answer that too. Go on for ten minutes or more."
        TaleKind.WORK -> "Go slowly and leave nothing out. Where a word is missing, describe the thing, and ask for its name. Go on for ten minutes or more."
        TaleKind.TALK -> "Take a few minutes to get ready, but don't write it out. Then speak without stopping, and leave the questions for the end."
        TaleKind.NEWS -> "Ask what happened, who says what, and why. Then say what you think."
        TaleKind.TURNS -> "One of you says a sentence, and the other goes on from there. Nobody knows how it will end. Two learners can do it too, with a guide beside them."
        else -> "Tell all of it, the hard parts too. Where a word is missing, find it together and go on."
    }
    /** How long the answer to [round] may be recorded for, in seconds. */
    fun most(round: String, store: Store) = if (round.startsWith(ROUND) && store.tales[round.removePrefix(ROUND).substringBefore('-')]?.kind?.stretch == true) TALK_MOST else if (round == LookBack.ASK.id) LookBack.MINUTE else Telling.MOST

    /** What the learner is asked at the start of part [n], for a kind whose questions don't depend on the subject. */
    fun ask(kind: TaleKind, n: Int) = when (kind) {
        TaleKind.BACK -> Line("اب یہ کہانی آپ اپنے لفظوں میں سنائیے۔ کیا ہوا تھا؟", "अब यह कहानी आप अपने लफ़्ज़ों में सुनाइए। क्या हुआ था?", "ab yeh kahaani aap apne lafzon mein sunaaiye. kya hua tha?", "now tell this story in your own words. What happened?")
        TaleKind.LIFE -> Line("یہ کب کی بات ہے، اور کیا ہوا تھا؟ شروع سے سنائیے۔", "यह कब की बात है, और क्या हुआ था? शुरू से सुनाइए।", "yeh kab ki baat hai, aur kya hua tha? shuru se sunaaiye.", "when was this, and what happened? Tell it from the beginning.")
        TaleKind.WEEKEND -> Line("شروع سے بتائیے، کیا کیا ہوا؟ چھوٹی چھوٹی باتیں بھی۔", "शुरू से बताइए, क्या-क्या हुआ? छोटी-छोटी बातें भी।", "shuru se bataaiye, kya-kya hua? chhoti-chhoti baatein bhi.", "tell me from the beginning, what happened? The little things too.")
        TaleKind.PARTS -> if (n == 0) Line("یہ کہانی کہاں سے شروع ہوتی ہے؟ آج بس پہلا حصہ سنائیے۔", "यह कहानी कहाँ से शुरू होती है? आज बस पहला हिस्सा सुनाइए।", "yeh kahaani kahaan se shuru hoti hai? aaj bas pehla hissa sunaaiye.", "where does this story begin? Just the first part today.")
            else Line("پچھلی بار کہانی کہاں رکی تھی؟ اب آگے سنائیے۔", "पिछली बार कहानी कहाँ रुकी थी? अब आगे सुनाइए।", "pichhli baar kahaani kahaan ruki thi? ab aage sunaaiye.", "where did the story stop last time? Now go on.")
        TaleKind.NEWS -> if (n == 0) Line("لوگ اس کے بارے میں کیا کہہ رہے ہیں؟ آپ کا کیا خیال ہے؟", "लोग इसके बारे में क्या कह रहे हैं? आपका क्या ख़याल है?", "log iske baare mein kya keh rahe hain? aapka kya khayaal hai?", "what are people saying about it? What do you think?")
            else Line("پچھلی بار کے بعد اس میں کیا نیا ہوا؟ اب لوگ کیا کہہ رہے ہیں؟", "पिछली बार के बाद इसमें क्या नया हुआ? अब लोग क्या कह रहे हैं?", "pichhli baar ke baad ismein kya naya hua? ab log kya keh rahe hain?", "what's new since last time? What are people saying now?")
        TaleKind.VIEW, TaleKind.WORK, TaleKind.TALK -> said(kind, if (n == 0) "ask" else "again").single()
        TaleKind.TURNS -> said(kind, "ask").single()
    }
    /** What the helper is asked to do while the learner talks. */
    fun help(kind: TaleKind) = if (kind.stretch || kind == TaleKind.TURNS) said(kind, "help").single() else if (kind == TaleKind.NEWS) Line("آسان لفظوں میں بتائیے کہ کیا ہوا ہے، اور انہیں بیچ بیچ میں سوال پوچھنے دیجیے۔", "आसान लफ़्ज़ों में बताइए कि क्या हुआ है, और उन्हें बीच-बीच में सवाल पूछने दीजिए।", "aasaan lafzon mein bataaiye ki kya hua hai, aur unhein beech-beech mein sawaal poochhne deejiye.", "Tell them in easy words what has happened, and let them ask questions as you go.")
        else Line("انہیں پوری بات کہنے دیجیے۔ کوئی لفظ نہ ملے تو مدد کیجیے، پر غلطیاں مت گنیے۔", "उन्हें पूरी बात कहने दीजिए। कोई लफ़्ज़ न मिले तो मदद कीजिए, पर ग़लतियाँ मत गिनिए।", "unhein poori baat kehne deejiye. koi lafz na mile to madad keejiye, par ghaltiyaan mat giniye.", "Let them say all of it. Help when a word is missing, but don't count the mistakes.")
    /** What the helper is asked for before the recording. */
    fun retell(kind: TaleKind) = when (kind) {
        TaleKind.VIEW, TaleKind.WORK, TaleKind.TALK, TaleKind.TURNS -> said(kind, "retell").single()
        TaleKind.PARTS -> Line("اب یہی حصہ آپ اپنے انداز میں سنائیے۔ آگے کی کہانی اگلی بار۔", "अब यही हिस्सा आप अपने अंदाज़ में सुनाइए। आगे की कहानी अगली बार।", "ab yahi hissa aap apne andaaz mein sunaaiye. aage ki kahaani agli baar.", "Now tell this same part your own way. The rest of the story is for next time.")
        TaleKind.NEWS -> Line("اب شروع سے بتائیے کہ کیا ہوا ہے، اور اس پر آپ کی کیا رائے ہے۔", "अब शुरू से बताइए कि क्या हुआ है, और इस पर आपकी क्या राय है।", "ab shuru se bataaiye ki kya hua hai, aur is par aapki kya raay hai.", "Now tell from the beginning what has happened, and what your own view of it is.")
        else -> Line("اب یہی بات آپ اپنے انداز میں شروع سے آخر تک سنائیے۔", "अब यही बात आप अपने अंदाज़ में शुरू से आख़िर तक सुनाइए।", "ab yahi baat aap apne andaaz mein shuru se aakhir tak sunaaiye.", "Now tell the same thing your own way, from beginning to end.")
    }

    /** Something to begin with, for whoever can't think of anything. The word before each is what it is kept under, so it must stay. [ideas] adds those from core/src/texts. */
    val IDEAS: Map<TaleKind, List<Pair<String, Line>>> = mapOf(
        TaleKind.BACK to emptyList(),
        TaleKind.LIFE to listOf(
            "lost" to Line("جب میں راستہ بھول {گیا تھا/گئی تھی}", "जब मैं रास्ता भूल {गया था/गई थी}", "jab main raasta bhool {gaya tha/gayi thi}", "When I got lost"),
            "friend" to Line("ایک دوست سے پہلی ملاقات", "एक दोस्त से पहली मुलाक़ात", "ek dost se pehli mulaaqaat", "How I met a friend"),
            "trouble" to Line("بچپن کی ایک شرارت", "बचपन की एक शरारत", "bachpan ki ek sharaarat", "A bit of mischief when I was small"),
            "job" to Line("میرا پہلا کام", "मेरा पहला काम", "mera pehla kaam", "My first job"),
            "laugh" to Line("ایک غلطی جس پر اب ہنسی آتی ہے", "एक ग़लती जिस पर अब हँसी आती है", "ek ghalti jis par ab hansi aati hai", "A mistake I can laugh about now")),
        TaleKind.WEEKEND to listOf(
            "weekend" to Line("چھٹی کا دن", "छुट्टी का दिन", "chhutti ka din", "The weekend"),
            "yesterday" to Line("کل کا دن", "कल का दिन", "kal ka din", "Yesterday"),
            "trip" to Line("ایک چھوٹا سا سفر", "एक छोटा-सा सफ़र", "ek chhota-sa safar", "A little trip")),
        TaleKind.PARTS to listOf(
            "family" to Line("میرے خاندان کی کہانی", "मेरे ख़ानदान की कहानी", "mere khaandaan ki kahaani", "The story of my family"),
            "school" to Line("میرے سکول کے دن", "मेरे स्कूल के दिन", "mere school ke din", "My school days"),
            "film" to Line("میری پسند کی ایک فلم", "मेरी पसंद की एक फ़िल्म", "meri pasand ki ek film", "A film I love"),
            "book" to Line("میری پسند کی ایک کتاب", "मेरी पसंद की एक किताब", "meri pasand ki ek kitaab", "A book I love")),
        TaleKind.NEWS to listOf(
            "area" to Line("محلے کی کوئی بات", "मोहल्ले की कोई बात", "mohalle ki koi baat", "Something in the neighbourhood"),
            "prices" to Line("مہنگائی", "महँगाई", "mehngaai", "Rising prices"),
            "weather" to Line("موسم", "मौसम", "mausam", "The weather"),
            "match" to Line("کوئی میچ", "कोई मैच", "koi match", "A match"),
            "show" to Line("کوئی نئی فلم یا ڈراما", "कोई नई फ़िल्म या ड्रामा", "koi nayi film ya drama", "A new film or series")))
}
