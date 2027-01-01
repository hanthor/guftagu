package app.guftagu

/** What a day with a story is for. The first three come once, in this order, and the last two by turns for as long as the story goes on. */
enum class NewsDay(val wire: String, val label: String) {
    MEET("meet", "Meet the story"), NEW("new", "What's new?"), OTHER("other", "Somebody else tells it"), GUESS("guess", "What will happen now?"), VIEWS("views", "What do people say?")
}

/** Something to do on such a day, and something to [say] when it comes to it. */
data class NewsTask(val todo: Line, val say: Line)

/** Where there is news, outside the app. It is in Urdu or else in Hindi, and either to [hear] or to read. */
class NewsSource(val id: String, val urdu: Boolean, val hear: Boolean, val url: String, val name: Line, val about: Line) { val how get() = if (hear) "To hear" else "To read" }

/** A word that comes up in stories of one sort. [side] is "hi" or "ur" where the news in one language says it otherwise than in the other, or null. */
class NewsWord(val side: String?, val line: Line)

/** A sort of story, with the words that come up in it. */
class NewsTopic(val id: String, val label: Line, val words: List<NewsWord>)

/** One day on which the learner followed a story, with what they noted. [source] is the id of the last place they opened that day, or "". */
data class Followed(val day: Long, val source: String = "", val note: String = "")

/** A story the learner follows, by what they call it. [topic] is a [NewsTopic]'s id or "", and [at] is when they began. The first day comes first. [over] is set when they're done with it. */
data class NewsStory(val id: String, val name: String, val topic: String, val at: Long, val days: List<Followed> = emptyList(), val over: Boolean = false)

/** Following one story in the news for several days, in Hindi or Urdu. The same words come back every day. Everything is read or heard elsewhere: only the steps and the links are ours. */
object News {
    const val PAGE = "news"
    /** The file in core/src/texts, which the web version fetches when the page opens. */
    const val TEXTS = "news.txt"
    /** When the links were last looked at; see docs/news-links.md. */
    const val CHECKED = "1.1.2027"
    /** After so many days the story counts as followed. It can go on for as long as it likes. */
    const val ENOUGH = 3
    private val file by lazy { HeldTexts(TEXTS) }

    val sources: List<NewsSource> by lazy { file.of("sources").map { NewsSource(it[0], it[1] == "ur", it[2] == "hear", it[3], it.line(4), it.line(8)) } }
    val topics: List<NewsTopic> by lazy { file.all("topic").map { (id, rows) -> NewsTopic(id, rows.single { it[0] == "label" }.line(1), rows.filter { it[0] != "label" }.map { NewsWord(it[0].takeIf { s -> s != "both" }, it.line(1)) }) } }
    fun topic(id: String) = topics.find { it.id == id }
    /** Those in Hindi and those in Urdu, the learner's own side first. */
    fun shelves(settings: Settings): List<Pair<String, List<NewsSource>>> = listOf("In Hindi" to sources.filter { !it.urdu }, "In Urdu" to sources.filter { it.urdu }).let { if (settings.effectiveSpectrum > 2) it.reversed() else it }

    fun key(id: String) = "$PAGE:$id"
    /** Something new to follow, or null without a name to know it by. */
    fun new(name: String, topic: String, at: Long, all: Collection<NewsStory>): NewsStory? {
        val t = name.trim().take(Tales.LETTERS); if (t.isEmpty()) return null
        // Two in one moment must not share an id.
        return NewsStory(generateSequence(at) { it + 1 }.map { "$it" }.first { n -> all.none { it.id == n } }, t, topic, at)
    }

    /** What day [n] of a story is for, from 0. */
    fun plan(n: Int): NewsDay = NewsDay.entries.let { all -> if (n < ENOUGH) all[n] else all[ENOUGH + (n - ENOUGH) % (all.size - ENOUGH)] }
    fun tasks(day: NewsDay): List<NewsTask> = file.of("day ${day.wire}").map { NewsTask(it.line(0), it.line(4)) }

    /** Whether it has been followed today. The next day's steps wait until there can be something new. */
    fun rests(s: NewsStory, today: Long) = s.days.lastOrNull()?.day == today
    /** Notes that the story was followed [today]. A second time on one day adds to the first, for there is nothing new yet. */
    fun follow(s: NewsStory, today: Long, source: String, note: String): NewsStory {
        val n = note.trim().take(Meeting.LETTERS); val last = s.days.lastOrNull()
        return if (last == null || last.day != today) s.copy(days = s.days + Followed(today, source, n))
        else s.copy(days = s.days.dropLast(1) + last.copy(source = source.ifEmpty { last.source }, note = listOf(last.note, n).filter { it.isNotEmpty() }.joinToString("\n").take(Meeting.LETTERS)))
    }
    /** The same for what is kept in [store], where a story followed for long enough counts as finished. */
    fun follow(store: Store, id: String, source: String, note: String) { val s = follow(store.news[id] ?: return, store.day(), source, note); store.news(s); if (enough(s)) store.finish(key(id)) }
    fun enough(s: NewsStory) = s.days.size >= ENOUGH

    /** Where to look for it on the learner's side first: the place they used last, or those they haven't used on the day that asks for another. */
    fun suggest(s: NewsStory, settings: Settings): List<NewsSource> {
        val used = s.days.map { it.source }.filter { it.isNotEmpty() }; val all = shelves(settings).flatMap { it.second }; val last = used.lastOrNull()
        return if (plan(s.days.size) == NewsDay.OTHER) all.sortedBy { it.id in used } else all.sortedBy { it.id != last }
    }

    /** What to go on with first: the stories that aren't over, those that wait for today leading, and of these the one followed last. */
    fun order(all: Collection<NewsStory>, today: Long) = all.sortedWith(compareBy<NewsStory>({ it.over }, { rests(it, today) }, { s -> -(s.days.lastOrNull()?.day ?: Long.MAX_VALUE) }, { -it.at }))

    /** The same story talked over with a guide, who then tells it in their own words, recorded: one of [TaleKind.NEWS]. Null if that hasn't begun. */
    fun talk(s: NewsStory, tales: Collection<Tale>): Tale? = tales.find { it.kind == TaleKind.NEWS && it.about.isEmpty() && it.text == s.name }
    /** Begins that, or gives the one there is. */
    fun talk(s: NewsStory, store: Store, at: Long): Tale? = talk(s, store.tales.values) ?: Tales.new(TaleKind.NEWS, s.name, "", at, store.tales.values)?.also(store::tale)
}
