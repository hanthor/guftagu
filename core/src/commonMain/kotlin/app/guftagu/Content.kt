package app.guftagu

/** One utterance in all three scripts plus English. Text may hold {masculine/feminine} forms. [man] says whether a man or a woman speaks it, where that matters. */
data class Line(val ur: String, val hi: String, val ro: String, val en: String, val note: String = "", val man: Boolean? = null) {
    fun forSpeaker(feminine: Boolean) = Line(pick(ur, feminine), pick(hi, feminine), pick(ro, feminine), en, note, man)
    private fun pick(s: String, f: Boolean) =
        GENDERED.replace(s) { it.groupValues[if (f) 2 else 1] }
    private companion object { val GENDERED = Regex("\\{([^/}]*)/([^}]*)\\}") }
}

data class Phrase(val id: String, val deck: String, val line: Line) {
    private var ranked: Pair<Map<String, Int>, Int>? = null
    /** The place in [common] of its rarest word, as said to a man. Kept, since splitting text into words is slow on an iPhone. */
    internal fun maxRank(common: Map<String, Int>): Int = ranked?.takeIf { it.first === common }?.second
        ?: (common.scored(line.forSpeaker(false)).maxOfOrNull { it.second } ?: 0).also { ranked = common to it }
}
data class Deck(val id: String, val title: String, val ur: String, val sub: String, val phrases: List<Phrase>)
data class Reply(val quality: Char, val line: Line)
data class Turn(val partner: Line, val goal: String, val replies: List<Reply>) {
    val best get() = replies.first { it.quality == '+' }
}
data class Dialogue(val id: String, val title: String, val ur: String, val sub: String, /** Whether the other person is a man. */ val man: Boolean, val turns: List<Turn>)
/** The first option is always the right one; the UI shuffles. */
data class Question(val line: Line, val options: List<String>)
data class Story(val id: String, val title: String, val ur: String, val sub: String,
                 val lines: List<Line>, val questions: List<Question>, val vocab: List<Line>, /** Whose story it is, or null for the app's own. */ val credit: Credit? = null) {
    private var loaded: Pair<Map<String, Int>, Int>? = null
    /** How much there is to take in: its words, with every different one that isn't common counted four times more. Kept, as [Phrase.maxRank] is. */
    fun load(common: Map<String, Int>): Int = loaded?.takeIf { it.first === common }?.second
        ?: lines.flatMap(common::scored).let { all -> all.size + 4 * all.toSet().count { it.second >= 2000 } }.also { loaded = common to it }
}
/** Who wrote a story from Pratham Books, who put it into Hindi and English if that was someone else, where it is on StoryWeaver, and what was changed besides the usual.
 * An [old] tale belongs to nobody: we tell it in our own words, and only its drawing, by [cover], comes from the book at [url]. */
data class Credit(val author: String, val hindi: String, val english: String, val url: String, val changed: String, /** Who drew the cover. */ val cover: String = "") { val old get() = author.isEmpty() }
/** A stretch of a recording, in seconds. [speaker] indexes [Clip.roles] and is -1 when only one person talks. */
data class Segment(val start: Float, val end: Float, val speaker: Int, val line: Line, /** When each word is said, packed by [Times]; empty where only the whole line is timed. */ val beats: String = "") {
    /** Where in the line's Devanagari the word being said at [time] begins, or null if that isn't known or the first hasn't come yet. */
    fun wordAt(time: Float): Int? {
        if (beats.isEmpty() || time !in start..end) return null
        val i = Times.read(beats).indexOfLast { start + it <= time }
        return if (i < 0) null else WORD.findAll(line.hi).elementAtOrNull(i)?.range?.first
    }
    /** When the word at [part] of the Urdu is said. */
    fun whenSaid(part: IntRange): Float? {
        if (beats.isEmpty()) return null
        val said = Follow.range(line.ur, line.hi, part.first) ?: return null
        return Times.read(beats).getOrNull(WORD.findAll(line.hi).indexOfFirst { it.range.first == said.first })?.let { start + it }
    }
    private companion object { val WORD = Regex("\\S+") }
}
/** A recording of a real person. [step] is its rung on the ladder from short to long. */
data class Clip(val id: String, val step: Int, val title: String, val sub: String, val who: String, val seconds: Float, val roles: List<String>,
                val segments: List<Segment>, val questions: List<Question>, val vocab: List<Line>,
                val ask: Line? = null, val file: String? = null,
                /** Written down in Devanagari by a person, with the Urdu script made by machine. In other downloads it is the other way round. */
                val fromHindi: Boolean = false,
                /** A short title of its own, for a downloaded recording; [title] is then only its topic. */ val name: Line? = null, val tags: Set<String> = emptySet(),
                /** Whether it waits for a person's check before it may be recommended. */ val held: Boolean = false,
                /** True for private nurturer stories and learner-imported audio kept strictly on this phone. */ val private: Boolean = false,
                /** Origin tag for private clips: "nurturer", "import", or empty for public clips. */ val source: String = "",
                /** The id of the longer recording this one's sound was cut from, as in [Cuts]. */ val cutFrom: String? = null,
                /** The ids of the stretches cut from this one's sound, as [Cuts.link] finds them. */ val cutInto: List<String> = emptyList(),
                /** Read by the phone's voice, a segment at a time, with no sound of its own; see [Shelf.spoken]. */ val spoken: Boolean = false) {
    /** What it's about, as tags. */
    val about get() = tags.ifEmpty { Labels.TOPICS[title].orEmpty() }
    /** [need], once worked out. The web version is told it, before it has the text. */
    internal var needed = 0
    private var scoredCommon: Map<String, Int>? = null
    private var scoredRanks: IntArray? = null
    private var ranked: IntArray? = null
    private fun ensureRanks(common: Map<String, Int>) {
        if (scoredCommon === common && scoredRanks != null) return
        val scored = segments.flatMap { common.scored(it.line) }
        val sr = IntArray(scored.size) { scored[it].second }
        val r = IntArray(scored.size) { common[scored[it].first] ?: common.size }
        scoredRanks = sr
        ranked = r
        scoredCommon = common
        if (scored.isNotEmpty() || needed == 0) {
            needed = if (sr.isEmpty()) 1 else sr.sortedArray()[needIndex(sr.size)] + 1
        }
    }
    /** How many of the commonest words someone must know to catch ~95% of this recording, tolerating one extra outlier on clips under 35 tokens. */
    fun need(common: Map<String, Int>): Int {
        if (needed == 0 || (segments.isNotEmpty() && scoredCommon !== common)) ensureRanks(common)
        return needed
    }
    /** The place in [common] of each word said, or its size for others. Empty in the web version until the text is here. */
    internal fun ranks(common: Map<String, Int>): IntArray {
        if (segments.isNotEmpty()) ensureRanks(common)
        return ranked ?: IntArray(0)
    }
    /** [need] for someone to whom some words are rarer or commoner than usual by [shift], as in [Lexicon.shift]. */
    internal fun need(common: Map<String, Int>, shift: FloatArray?): Int {
        if (shift == null) return need(common)
        if (segments.isNotEmpty()) ensureRanks(common)
        val r = ranked ?: return need(common)
        val sr = scoredRanks ?: return need(common)
        if (r.isEmpty() || r.none { shift[it] != 1f }) return need(common)
        // What is known of a word goes by how it is written, and how rare it is by how it is read.
        val l = FloatArray(r.size) { sr[it] * shift[r[it]] }; l.sort(); return l[needIndex(l.size)].toInt() + 1
    }
}

/** The places of common.txt, with those of readings.txt for words whose Devanagari shows them to be rarer or commoner than their Urdu spelling. */
class Common private constructor(private val places: Map<String, Int>, readings: String) : Map<String, Int> by places {
    constructor(common: String, readings: String = "") : this(common.lines().filter { it.isNotBlank() }
        // Bengali lists are written by hand, so they're spelled as [Content.words] spells; two spellings of a word are one word.
        .map { if (it.any(Bengali::has)) Content.words(it).joinToString(" ") else it }.distinct().mapIndexed { i, w -> w to i }.toMap(), readings)

    private val read: Map<Pair<String, String>, Int> = readings.lines().filter { '|' in it && !it.startsWith("#") }
        .associate { l -> Content.cells(l).let { (u, h, place) -> (u to h) to place.toInt() } }

    /** Each word of [line] with its place. The Devanagari counts only where it has as many words as the Urdu. */
    internal fun scored(line: Line): List<Pair<String, Int>> {
        val ur = Content.words(line.ur); val hi = DEVANAGARI.findAll(line.hi).map { Dictionary.hiKey(it.value) }.toList()
        return ur.mapIndexed { i, w -> w to ((if (hi.size == ur.size) read[w to hi[i]] else null) ?: places[w] ?: size) }
    }
    private companion object { val DEVANAGARI = Regex("[\u0900-\u0963\u0966-\u097F\u200C\u200D]+") }
}

/** [Common.scored], or by the Urdu alone for a bare list of places. */
internal fun Map<String, Int>.scored(line: Line) = (this as? Common)?.scored(line) ?: Content.words(line.ur).map { it to (this[it] ?: size) }

private fun needIndex(size: Int): Int {
    if (size < 8) return (size - 1).coerceAtLeast(0)
    val skip = maxOf(1, size * 5 / 100) + if (size < 35) 1 else 0
    return (size - 1 - skip).coerceAtLeast(0)
}
/** A podcast or programme elsewhere, only linked to. [bank] holds questions that suit any episode of its kind. */
data class Show(val id: String, val title: String, val sub: String, val url: String, val bank: List<Line>, /** One video or episode, not a series to choose from. */ val single: Boolean = false, /** How hard it likely is and whether it leans Hindi or Urdu, for levels 3 to 5. */ val notes: List<String> = emptyList()) {
    /** Its video, if it is one on YouTube. */
    val video get() = YouTube.read(url)?.video
    /** Four questions, moving through the bank from day to day so a second episode is asked about differently. */
    fun questions(day: Long): List<Line> = List(4) { bank[((day * 4 + it) % bank.size).toInt()] }
}
data class Topic(val line: Line, val helpers: List<String>)

class Content(read: (String) -> String) {
    val language = Language.parse(read("language.txt"))
    /** A file written for the course, or nothing for a language that has none. */
    private val taught: (String) -> String = { if (language.course) read(it) else "" }
    private val tryTaught: (String) -> String = { if (language.course) runCatching { read(it) }.getOrDefault("") else "" }

    var decks = parseDecks(taught("phrases.txt")); private set
    /** Takes in phrases.txt later. The web version fetches it only once someone opens Recall, Reading lines, or Search. */
    fun decks(text: String) { decks = parseDecks(text); rebuildPhrases() }
    var dialogues = parseDialogues(taught("dialogues.txt")); private set
    /** Takes in dialogues.txt later. The web version fetches it only once someone opens Conversations, Recall, or Search. */
    fun dialogues(text: String) { dialogues = parseDialogues(text); rebuildPhrases() }
    /** Picture books, the easiest first. */
    var books = Book.read(taught("books.txt"), taught("book-times.txt")); private set
    /** Takes in books.txt and the times of its words later, as with [tales]. */
    fun books(text: String, times: String) { books = Book.read(text, times) }
    /** Videos for beginners, in the order to watch them. */
    val watch = Watch.read(taught("watch.txt"))

    /** The app's own stories. Each has its place in the course. */
    var stories = parseStories(taught("stories.txt")); private set
    /** Takes in stories.txt later. The web version fetches it only once someone opens Stories or a story. */
    fun stories(text: String) { stories = parseStories(text) }
    /** Universally known public-domain Phase 3A bridge stories. Lazy-loaded on Web. */
    var bridge = parseStories(taught("bridge.txt")); private set
    fun bridge(text: String) { bridge = parseStories(text) }
    /** Wordless CC-BY animated shorts for Phase 3A live narration & retelling. Lazy-loaded on Web. */
    var silentVideos = SilentVideos.read(taught("silent_videos.txt")); private set
    fun silentVideos(text: String) { silentVideos = SilentVideos.read(text) }
    /** Phase 2C sketch-anchored personal life-story prompts. Lazy-loaded on Web. */
    var lifePrompts = Sketches.readPrompts(tryTaught("life_prompts.txt")); private set
    fun lifePrompts(text: String) { lifePrompts = Sketches.readPrompts(text) }
    /** Phase 3A-4 structured interviews, walk-of-life tours, and observation guides. Lazy-loaded on Web. */
    var interviews = Interviews.read(tryTaught("interviews.txt")); private set
    fun interviews(text: String) { interviews = Interviews.read(text) }
    /** Small changes to an ordinary week (P4-13). Lazy-loaded on Web. */
    var week = Week.read(tryTaught("week.txt")); private set
    fun week(text: String) { week = Week.read(text) }
    /** Situations from daily life for two people to act out. The web version fetches them only once someone opens the role-plays. */
    var rolePlays = RolePlay.readAll(tryTaught("role_plays.txt")); private set
    fun rolePlays(text: String) { rolePlays = RolePlay.readAll(text) }
    /** Optional watercolor scene illustrations anchored to stories, dialogues, and clips. */
    val sceneArt = SceneArt.read(tryTaught("scenes.txt"))
    val clips = Times.add(clips(read("voices.txt")), read("times.txt"))
    val topics = taught("topics.txt").lines().filter { it.isNotBlank() }.map { l ->
        val p = cells(l)
        Topic(line(p.take(4)), p[4].split("·").map { it.trim() })
    }
    /** Subjects a learner may know well, each with recordings of people explaining it and questions for a guide. */
    val subjects = Subjects.read(tryTaught("topics_clips.txt"))
    /** Lessons in reading each script. */
    var lessons: Map<Script, List<ScriptLesson>> = parseLessons(
        language,
        if (Script.DEVANAGARI.id in language.scripts) taught("devanagari.txt") else "",
        if (Script.NASTALIQ.id in language.scripts) taught("script.txt") else "",
    ); private set
    /** Takes in devanagari.txt and script.txt later. The web version fetches them only once someone opens Reading. */
    fun lessons(devanagari: String, script: String) { lessons = parseLessons(language, devanagari, script) }

    /** Questions that several people answer, for [Rounds]. */
    var prompts = parsePrompts(taught("rounds.txt")); private set
    /** Takes in rounds.txt later. The web version fetches it only once someone opens Speaking. */
    fun prompts(text: String) { prompts = parsePrompts(text) }

    /** Lines picked by hand from the recordings, to practise with. */
    var real = Real(taught("real.txt")); private set
    /** Takes in real.txt later. The web version fetches it only once someone opens what is practised with it. */
    fun real(text: String) { real = Real(text) }

    /** Everyday procedural routines, to do, say and teach. Read when opened. */
    val makes: List<Make> get() = made ?: Make.readAll(tryTaught("make.txt")).also { made = it }
    private var made: List<Make>? = null
    /** Takes in make.txt later. The web version fetches it only once someone opens them. */
    fun makes(text: String) { made = Make.readAll(text) }
    val make get() = makes.first()
    fun make(id: String) = makes.firstOrNull { it.id == id } ?: makes.first()
    /** Four-panel wordless everyday situations for solo listening and sequencing. */
    var strips = SoloStrip.readAll(tryTaught("strips.txt")); private set
    /** Takes in strips.txt later. The web version fetches it only once someone opens Stories or a strip. */
    fun strips(text: String) { strips = SoloStrip.readAll(text) }
    /** Minimal-pair contrast packs for the Phase 1B daily phonemic acuity suite. */
    var phonemes = PhonemePack.readAll(tryTaught("phonemes.txt")); private set
    /** Takes in phonemes.txt later. The web version fetches it only once someone opens ear training. */
    fun phonemes(text: String) { phonemes = PhonemePack.readAll(text) }
    /** How each number up to a hundred is said, and a few round ones above. */
    var numbers = Numbers.read(tryTaught("numbers.txt")); private set
    /** Packs of pictures to point at by ear, from the very first day. */
    var pointing = PointPack.readAll(tryTaught("pointing.txt"), numbers); private set
    /** Takes in pointing.txt and numbers.txt later. The web version fetches them only once someone opens the packs or the number game. */
    fun pointing(text: String, numbers: String) { this.numbers = Numbers.read(numbers); pointing = PointPack.readAll(text, this.numbers) }
    /** Routines of commands to do alone, by ear. */
    var routines = Routine.readAll(tryTaught("commands.txt")); private set
    /** Takes in commands.txt later. The web version fetches it only once someone opens them. */
    fun routines(text: String) { routines = Routine.readAll(text) }
    /** Boards where things are put by ear. */
    var boards = Board.readAll(tryTaught("places.txt")); private set
    /** Takes in places.txt later. The web version fetches it only once someone opens them. */
    fun boards(text: String) { boards = Board.readAll(text) }
    /** Maps to find the way on by ear. */
    var maps = TownMap.readAll(tryTaught("maps.txt")); private set
    /** Takes in maps.txt later. The web version fetches it only once someone opens them. */
    fun maps(text: String) { maps = TownMap.readAll(text) }
    /** What the games with a hidden half are made of. */
    var halves = Halves(tryTaught("halves.txt"), boards); private set
    /** Takes in halves.txt later, and places.txt with it. The web version fetches them only once someone opens the games. */
    fun halves(places: String, text: String) { if (boards.isEmpty()) boards(places); halves = Halves(text, boards) }
    /** Phase 1B-2A structured input sets ("Listen and point"). */
    var structuredInput = StructuredInputSet.readAll(tryTaught("structured_input.txt")); private set
    /** Takes in structured_input.txt later. The web version fetches it only once someone opens Listen and point. */
    fun structuredInput(text: String) { structuredInput = StructuredInputSet.readAll(text) }
    /** Unified content metadata manifest (single source of truth shared with ramp_audit.py). */
    val metadata: ContentMetadata = ContentMetadata.parse(tryTaught("metadata.txt"))
    fun meta(kind: String, id: String): ContentMeta? = metadata.of(kind, id)
    fun previewOf(story: Story): String = (metadata.of("story", story.id) ?: metadata.of("tale", story.id))?.preview.orEmpty()
    /** The Library's drawings. */
    val art by lazy { Art(read("art.txt"), read("drawings.txt")) }

    /** The commonest words in the recordings, each with its place, the commonest being 0. */
    val common: Map<String, Int> = Common(read("common.txt"), runCatching { read("readings.txt") }.getOrDefault(""))

    /** Longer stories from Pratham Books, the easiest first. They come up once a unit's own story is done. */
    var tales = ordered(taught("tales.txt")); private set
    var taleIds: Set<String> = tales.mapTo(HashSet()) { it.id }; private set
    /** Takes in tales.txt later. The web version fetches it only once someone wants a story. */
    fun tales(text: String) { tales = ordered(text); taleIds = tales.mapTo(HashSet()) { it.id } }
    private fun ordered(text: String) = parseStories(text).sortedBy { it.load(common) }
    /** Those among them from Pratham Books, and the old tales. */
    val longer get() = tales.filter { !it.credit!!.old }; val fables get() = tales.filter { it.credit!!.old }
    val allStories get() = stories + bridge + tales

    /** Recordings that may have been read aloud, by tools/library/readaloud.py. Nobody has listened to check, so they only come later. */
    /** How fast and how clearly each recording is spoken. The web version adds those of its packs. */
    val pace: MutableMap<String, Pace> = read("pace.txt").lines().filter { it.isNotBlank() }.associateTo(HashMap()) { l -> l.split(" ").let { it[0] to Pace(it[1].toFloat(), it[2].toInt()) } }
    val doubts: Set<String> = read("doubts.txt").lines().filter { it.isNotBlank() }.toSet()

    var shows = parseShows(taught("shows.txt")); private set
    /** Takes in shows.txt later. The web version fetches it only once someone opens Videos. */
    fun shows(text: String) { shows = parseShows(text) }

    /** Questions about clips of videos, by people who watched them. There may be none. */
    val quizzes = Quiz.read(taught("video-questions.txt"))
    /** Two-person video moments showing how listeners listen, signed by people who watched them. There may be none. */
    var listening = ListenerCues.read(tryTaught("listener_cues.txt")); private set
    fun listening(text: String) { listening = ListenerCues.read(text) }

    /** What the teacher says at each moment. */
    val teacher: Map<String, Line> = blocks(taught("teacher.txt")).associate { (h, body) -> h[0] to line(cells(body.single())) }
    /** Optional natural Hindi (spectrum 0..1) and shared Hindustani (spectrum 2) instructor lines. */
    val teacherHi: Map<String, Line> = blocks(tryTaught("teacher_hi.txt")).associate { (h, body) -> h[0] to line(cells(body.single())) }
    val teacherBoth: Map<String, Line> = blocks(tryTaught("teacher_both.txt")).associate { (h, body) -> h[0] to line(cells(body.single())) }
    fun teacherFor(moment: String, spectrum: Int): Line = when {
        spectrum <= 1 -> teacherHi[moment]
        spectrum == 2 -> teacherBoth[moment]
        else -> null
    } ?: teacher.getValue(moment)

    /** The course: every phrase, conversation, story, speaking topic and built-in recording has its place in one unit. */
    val course = blocks(taught("course.txt")).mapIndexed { i, (h, body) ->
        fun of(kind: String) = body.filter { it.startsWith("$kind:") }.map { it.substringAfter(':').trim() }
        fun ids(kind: String) = of(kind).flatMap { it.split(" ") }
        CourseUnit(i, h[0], h[1], h[2], ids("phrases"), ids("clips"), ids("talk"), ids("story"), ids("speak").map { it.toInt() }, of("topics").flatMap { t -> t.split(",").map { it.trim() } }, ids("shows"))
    }

    /** The model replies of each dialogue; they enter review once that dialogue has been played. */
    var talkPhrases: Map<String, List<Phrase>> = emptyMap(); private set
    var phrases: Map<String, Phrase> = emptyMap(); private set
    private fun rebuildPhrases() {
        talkPhrases = dialogues.associate { d ->
            d.id to d.turns.mapIndexed { i, t -> Phrase("${d.id}$i", d.id, t.best.line) }
        }
        phrases = (decks.flatMap { it.phrases } + talkPhrases.values.flatten()).associateBy { it.id }
    }
    init { rebuildPhrases() }

    companion object {
        /** Recordings shorter than this many seconds teach nothing and aren't listed. */
        const val SHORT = 5f
        /** The words of a line of Urdu, or of Bengali, spelled one way, as in common.txt. */
        fun words(ur: String): List<String> {
            // Read letter by letter, since looking a word up goes through every line of every recording.
            val out = ArrayList<String>(); val word = StringBuilder()
            for (c in Bengali.spell(ur)) when (c) {
                in '\u064b'..'\u0655', '\u0670', '\u0640' -> {}   // vowel marks and stretched letters
                '\u200c', '\u200d' -> if (!Bengali.joins(word.lastOrNull(), c) && word.isNotEmpty()) { out += word.toString(); word.clear() }
                in '\u0980'..'\u09ff' -> if (Bengali.has(c)) word.append(c) else if (word.isNotEmpty()) { out += word.toString(); word.clear() }
                '۔', '،', '؟', !in '\u0600'..'\u06ff' -> if (word.isNotEmpty()) { out += word.toString(); word.clear() }
                'ي' -> word.append('ی'); 'ك' -> word.append('ک'); 'ۂ' -> word.append('ہ'); 'ۓ' -> word.append('ے')
                else -> word.append(c)
            }
            if (word.isNotEmpty()) out += word.toString()
            return out
        }
        /** Recordings, built in or from a pack. "@" is the question the speaker was asked; packs have no English or quiz, and their roman is made here by rule. */
        fun clips(text: String) = blocks(text).map { (h, body) ->
            fun of(c: Char) = body.filter { it[0] == c }.map { cells(it.drop(1)) }
            val roles = h.drop(6)
            Clip(h[0], h[1].toInt(), h[2], h[3], h[4], h[5].toFloat(), roles, of('=').map { p ->
                // On a call every text cell starts with "A: " or "B: ".
                val speaker = if (roles.isEmpty()) -1 else p[2][0] - 'A'
                Segment(p[0].toFloat(), p[1].toFloat(), speaker, line(p.drop(2).map { if (speaker < 0) it else it.drop(3) }).let { if (it.ro.isEmpty()) it.copy(ro = Roman.of(it.hi)) else it })
            }, of('?').map { Question(line(it.take(4)), it.drop(4)) }, of('*').map(::line), of('@').firstOrNull()?.let { Line(it[0], it[1], Roman.of(it[1]), "") }, cutFrom = of('<').firstOrNull()?.get(0))
        }

        private fun parseDecks(text: String) = blocks(text).map { (h, body) ->
            Deck(h[0], h[1], h[2], h[3], body.map { l ->
                val p = cells(l)
                val whole = line(p.drop(1))
                // Couplets are set as two half-lines, broken at the comma.
                Phrase(p[0], h[0], if (h[0] != "poetry" && h[0] != "dohe") whole else whole.copy(
                    ur = whole.ur.replace("، ", "\n"), hi = whole.hi.replace(", ", "\n"), ro = whole.ro.replace(", ", "\n")))
            })
        }

        private fun parseDialogues(text: String) = blocks(text).map { (h, body) ->
            val turns = mutableListOf<Turn>()
            var partner: Line? = null
            val man = when (h[4]) { "man" -> true; "woman" -> false; else -> error("${h[0]}: man or woman?") }
            var goal = ""
            var replies = mutableListOf<Reply>()
            fun flush() { partner?.let { turns += Turn(it, goal, replies) }; replies = mutableListOf() }
            body.forEach { l ->
                val rest = l.drop(1).trim()
                when (l[0]) {
                    '>' -> { flush(); partner = line(cells(rest)).copy(man = man) }
                    '?' -> goal = rest
                    else -> replies += Reply(l[0], line(cells(rest)))
                }
            }
            flush()
            Dialogue(h[0], h[1], h[2], h[3], man, turns)
        }

        private fun parseLessons(language: Language, devaText: String, scriptText: String): Map<Script, List<ScriptLesson>> =
            mapOf(Script.DEVANAGARI to devaText, Script.NASTALIQ to scriptText).mapValues { (script, raw) ->
                blocks(if (script.id in language.scripts) raw else "").mapIndexed { i, (h, body) ->
                    val letters = if (body.size > 1) cells(body[0]).map { l -> l.split("=").let { Letter(it[0], it[1].substringBefore('~'), it[1].substringAfter('~'), it.getOrElse(2) { "" }) } } else emptyList()
                    ScriptLesson(script, i, h[0], h.getOrElse(1) { "" }, letters, cells(body.last()).map { w -> w.split(",").let { (a, b, ro) ->
                        if (script == Script.NASTALIQ) ScriptWord(a, b, ro) else ScriptWord(b, a, ro) } })
                }
            }

        private fun parseStories(text: String) = blocks(text).map { (h, body) ->
            fun of(c: Char) = body.filter { it[0] == c }.map { cells(it.drop(1)) }
            Story(h[0], h[1], h[2], h[3], of('=').map(::line), of('?').map { Question(line(it.take(4)), it.drop(4)) }, of('*').map(::line), of('@').firstOrNull()?.let { Credit(it[0], it[1], it[2], it[3], it[4], it.getOrElse(5) { "" }) })
        }

        private fun parsePrompts(text: String) = blocks(text).map { (h, body) ->
            Prompt(h[0], line(cells(body.first { it[0] == '=' }.drop(1))), body.filter { it[0] == '@' }.map { Rounds.key(it) }.toSet())
        }

        private val SHOW_HARD = mapOf(
            "easy" to "Likely easier: read aloud for young children",
            "read" to "Likely middling: a story told or read aloud",
            "talk" to "Likely harder: people talking at their own speed",
            "formal" to "Likely hard: formal or bookish words",
        )
        private val SHOW_LEAN = mapOf("hi" to "Leans Hindi", "ur" to "Leans Urdu", "both" to "Both Hindi and Urdu", "?" to "Hindi or Urdu: not checked")

        private fun parseShows(text: String): List<Show> = text.lines().filter { it.isNotBlank() }.map { it[0] to cells(it.drop(1)) }.let { rows ->
            val bank = rows.filter { it.first == '?' }.groupBy({ it.second[0] }) { line(it.second.drop(1)) }
            rows.filter { it.first == '#' }.map { (_, h) -> Show(h[0], h[1], h[2], h[4], bank.getValue(h[3]), h[3] == "life" || h.getOrNull(5) == "one", listOfNotNull(SHOW_HARD[h.getOrNull(6)], SHOW_LEAN[h.getOrNull(7)])) }
        }

        internal fun cells(l: String) = l.split("|").map { it.trim() }
        internal fun line(p: List<String>) = Line(p[0], p[1], p[2], p[3], p.getOrElse(4) { "" })
        internal fun blocks(text: String): List<Pair<List<String>, List<String>>> =
            text.lines().filter { it.isNotBlank() }.fold(mutableListOf<Pair<List<String>, MutableList<String>>>()) { acc, l ->
                if (l.startsWith("#")) acc += cells(l.drop(1)) to mutableListOf() else acc.last().second += l
                acc
            }
    }
}
