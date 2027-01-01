package app.guftagu

import kotlin.random.Random

/** Who is listening, from the one who is spoken to most lightly to the one who is spoken to most carefully. */
enum class Hearer(val label: String, private val picture: String) {
    CHILD("A child", "boy"), FRIEND("A close friend", "pl_you_friend_m"), ELDER("An elder", "old_man"), OFFICIAL("An official", "policeman");
    /** An elder may be a man or a woman, and the line says which. */
    fun picture(line: Line) = if (this == ELDER && "aunty" in line.ro.lowercase()) "old_woman" else picture
}

/** One thing to get said, and how it is said to each of four people. */
class TalkMoment(val id: String, val title: Line, val notice: Line, private val lines: Map<Hearer, Line>) {
    val key get() = "${Ways.ONE}:$id"
    fun to(h: Hearer) = lines.getValue(h)
    /** The order to hear them in, the same each time for the same [seed]. */
    fun order(seed: Int): List<Hearer> = Hearer.entries.shuffled(Random(seed))
}

/** Where people are talking in a recording. */
enum class TalkSetting(val label: String, val picture: String) {
    FRIENDS("Friends and neighbours", "pl_you_friend_pair"), SHOP("At a shop, or asking for a service", "bazaar"), SCHOOL("At school", "school"), CLINIC("At the doctor's", "doctor"),
    WORK("At work", "computer"), OFFICE("At an office, a bank or the police", "bank"), ASKED("Answering an interviewer", "voices");
    val id get() = name.lowercase()
    val key get() = "${Ways.SETTING}:$id"
}

/** The same thing said to a child, a friend, an elder and an official, and recordings marked by setting to compare. The texts are in core/src/texts/ways.txt. */
object Ways {
    const val PAGE = "ways"
    /** Not "way", which is the maps'. */
    const val ONE = "fourways"
    const val SETTING = "setting"
    private val file by lazy { HeldTexts("ways.txt") }
    val all: List<TalkMoment> by lazy { file.all("way").map { (id, rows) ->
        fun row(what: String) = rows.single { it[0] == what }.line(1)
        TalkMoment(id, row("title"), row("notice"), Hearer.entries.associateWith { row(it.name.lowercase()) })
    } }
    fun find(id: String) = all.find { it.id == id }
    /** The next one that isn't finished, after [id] if it's given. Null once all are. */
    fun next(finished: Set<String>, id: String? = null): TalkMoment? { val at = all.indexOfFirst { it.id == id } + 1; return (all.drop(at) + all.take(at)).find { it.key !in finished && it.id != id } }

    private val rows by lazy { file.all("in").toMap() }
    private val marks: Map<String, TalkSetting> by lazy { HashMap<String, TalkSetting>().apply {
        TalkSetting.entries.forEach { s -> rows.getValue(s.id).filter { it[0] == "clips" }.flatMap { it[1].split(' ') }.forEach { check(put(it, s) == null) { "$it is in two settings" } } }
    } }
    internal val marked get() = marks.keys
    fun setting(id: String) = TalkSetting.entries.find { it.id == id }
    fun notice(s: TalkSetting) = rows.getValue(s.id).single { it[0] == "notice" }.line(1)
    /** Where [c] was made, if its own words or the question that comes with it show that. Most that don't are left unmarked, and what a learner brought in always is. */
    fun of(c: Clip): TalkSetting? = of(c) { marks[c.id] }
    /** The same where the mark comes from somewhere else than the file, as on the web, where it comes with the recording's text. */
    fun of(c: Clip, mark: () -> TalkSetting?): TalkSetting? = when { c.private -> null; c.ask != null && c.roles.isEmpty() -> TalkSetting.ASKED; else -> mark() }
    /** Those made in each setting, for the settings that have any: what hasn't been heard first, and the shortest first. */
    fun sorted(clips: Collection<Clip>, finished: Set<String>): Map<TalkSetting, List<Clip>> {
        val by = clips.groupBy { of(it) }
        return TalkSetting.entries.mapNotNull { s -> by[s]?.let { l -> s to l.sortedWith(compareBy({ "clip:${it.id}" in finished }, { it.seconds })) } }.toMap()
    }
}
