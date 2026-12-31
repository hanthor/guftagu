package app.guftagu

import kotlinx.datetime.*
import kotlin.math.*
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** Minutes since midnight, where the learner is. */
@OptIn(ExperimentalTime::class) fun deviceMinute() = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).let { it.hour * 60 + it.minute }

/** What the things of a [WhenSet] are shown on: drawings, clocks, a week, the days around today, a year, or a month. */
enum class Face { PICTURES, CLOCKS, WEEK, AROUND, YEAR, MONTH;
    val calendar get() = this != PICTURES && this != CLOCKS
}

/** A place on a calendar: [id] is the [PointItem] it stands for, or blank. [name] is for whoever reads English, and [today] rings it. */
data class DayCell(val id: String, val label: String, val name: String = "", val today: Boolean = false)

/** A few things to know by ear, such as the days of the week, in the order in which they're met. */
class WhenSet(val id: String, val title: String, val sub: String, val face: Face, val cover: String) {
    val key get() = "${When.KIND}:$id"

    /** What a learner who leans to Hindi, or to Urdu, hears about. [today] and [seed] decide which dates there are. */
    fun items(numbers: Map<Int, Line>, hindi: Boolean, today: Long, seed: Int): List<PointItem> = When.items(this, numbers, hindi, today, seed)
    fun keep(store: Store, common: Map<String, Int>, words: Int, run: PointRun) {
        run.known.forEach { Lexicon.followed(store, common, listOf(it.line), 0.35f) }
        run.missed.forEach { Lexicon.stopped(store, common, listOf(it.line), words, 0.35f) }
        store.finish(key)
    }
}

/**
 * Days, dates, clock times, times of day and the weather by ear, as docs/spec/phase-1.md sets out under P1-22. [PointRun] decides what comes, as it does for pictures.
 * The words are in core/src/texts/when.txt, and the numbers in numbers.txt.
 */
object When {
    const val KIND = "when"
    /** The page about today itself: "when:today". */
    const val TODAY = "today"
    private val TEXT by lazy { HeldTexts("when.txt") }

    val SETS = listOf(
        WhenSet("parts", "Morning, noon and night", "Four times of day", Face.PICTURES, "day_morning"),
        WhenSet("days", "The days of the week", "Seven days, on a calendar", Face.WEEK, "calendar"),
        WhenSet("near", "Yesterday, today, tomorrow", "One word for two days: the rest of the sentence tells you which", Face.AROUND, "calendar"),
        WhenSet("hours", "What time is it?", "From one o'clock to twelve", Face.CLOCKS, "clock"),
        WhenSet("weather", "What's it like outside?", "Sun, rain, wind and fog", Face.PICTURES, "wx_sunny"),
        WhenSet("halves", "Half past and quarter to", "Halves and quarters have words of their own", Face.CLOCKS, "clock"),
        WhenSet("months", "The months of the year", "January to December", Face.YEAR, "calendar"),
        WhenSet("dates", "Dates", "This month, on a calendar", Face.MONTH, "calendar"),
        WhenSet("daytimes", "Seven in the morning, seven in the evening", "The hour, and the part of the day it's in", Face.CLOCKS, "day_evening"),
        WhenSet("minutes", "To the minute", "Minutes past the hour, and minutes to it", Face.CLOCKS, "clock"),
    )
    /** The clocks of each set, as hours and minutes. The easiest come first, and those that sound alike are near each other. */
    private val TIMES = mapOf(
        "hours" to (listOf(3, 7, 1, 10, 5, 12, 2, 9, 6, 8, 4, 11).map { it * 60 }),
        "halves" to listOf(4 to 30, 7 to 30, 4 to 15, 7 to 15, 9 to 30, 9 to 15, 3 to 45, 6 to 45, 8 to 45, 1 to 30, 2 to 30, 1 to 15).map { (h, m) -> h * 60 + m },
        "daytimes" to listOf(7, 19, 10, 22, 14, 2, 17, 5, 12, 0).map { it * 60 },
        "minutes" to listOf(10 to 5, 10 to 10, 9 to 50, 9 to 55, 6 to 20, 5 to 40, 8 to 25, 7 to 35, 3 to 1, 2 to 59, 11 to 10, 10 to 50).map { (h, m) -> h * 60 + m },
    )
    private const val DATES = 9

    fun find(id: String) = SETS.find { it.id == id }
    fun done(store: Store) = SETS.filter { it.key in store.finished }
    /** What to do next: the first set not done yet, or else the one done longest ago, if that is three days or more. */
    fun next(store: Store, today: Long, skip: (String) -> Boolean = { false }): WhenSet? = SETS.filter { !skip(it.key) }.let { l ->
        l.firstOrNull { it.key !in store.finished } ?: l.filter { today - store.finished.getValue(it.key) >= 3 }.minByOrNull { store.finished.getValue(it.key) }
    }

    // ---- What is said.
    private fun Line.map(f: (String) -> String) = Line(f(ur), f(hi), f(ro), f(en))
    /** Puts [a] where @ stands, and [b] where # does. */
    private fun Line.with(a: Line, b: Line? = null) = Line(ur.with(a.ur, b?.ur), hi.with(a.hi, b?.hi), ro.with(a.ro, b?.ro), en.with(a.en, b?.en))
    private fun String.with(a: String, b: String?) = replace("@", a).let { if (b == null) it else it.replace("#", b) }
    private val EITHER = Regex("\\{(.*?)/(.*?)\\}")
    private fun Line.gender(feminine: Boolean) = map { it.replace(EITHER) { m -> m.groupValues[if (feminine) 2 else 1] } }
    private fun Line.capital() = copy(en = en.replaceFirstChar { it.uppercase() })
    private fun one(part: String, id: String) = TEXT.of(part).first { it[0] == id }.line(1)
    private fun own(kind: String, a: Line, b: Line? = null, feminine: Boolean = false) = TEXT.of("say $kind").map { it.line(0).gender(feminine).with(a, b).capital() }

    /** A day of the week, from Monday as 0. */
    fun weekday(n: Int, hindi: Boolean): Line = TEXT.of("days")[n].line(if (hindi) 4 else 0)
    private fun feminine(n: Int, hindi: Boolean) = !hindi && TEXT.of("days")[n].getOrNull(8) == "f"
    private fun LocalDate.weekday() = dayOfWeek.isoDayNumber - 1
    /** A month, from January as 1. */
    fun month(n: Int): Line = TEXT.of("months")[n - 1].line(0)
    fun date(d: LocalDate, numbers: Map<Int, Line>): Line { val m = month(d.month.number); val n = numbers.getValue(d.day).copy(en = "${d.day}"); return if (d.day == 1) one("today", "first").with(m) else one("today", "date").with(m, n) }

    /** What a clock says [minute] minutes after midnight, or after noon, as people say it: "saarhe teen baje hain". */
    fun clock(minute: Int, numbers: Map<Int, Line>): Line {
        val m = minute % 60; val h = (minute / 60 + 11) % 12 + 1; val then = h % 12 + 1
        fun say(id: String, hour: Int, minutes: Int = 1) = one("clock", id).with(numbers.getValue(hour), numbers.getValue(minutes))
        return when {
            m == 0 -> say(if (h == 1) "one" else "hour", h)
            m == 15 -> say(if (h == 1) "quarter_one" else "quarter", h)
            m == 30 -> say(if (h == 1) "half_one" else if (h == 2) "half_two" else "half", h)
            // Before one o'clock people don't agree on how to say it, so the minutes are counted.
            m == 45 && then != 1 -> say("to_quarter", then)
            m == 1 -> say("past_one", h)
            m == 59 -> say("to_one", then)
            m <= 35 || m == 45 -> say("past", h, m)
            else -> say("to", then, 60 - m)
        }
    }
    /** Which part of the day it is, by the names of "of" in when.txt. */
    fun part(minute: Int) = when (minute / 60) { in 4..11 -> "morning"; in 12..15 -> "noon"; in 16..19 -> "evening"; else -> "night" }
    /** The same with the part of the day: "subah ke saat baje hain". */
    fun daytime(minute: Int, numbers: Map<Int, Line>): Line = one("of", part(minute)).with(clock(minute, numbers))

    internal fun items(set: WhenSet, numbers: Map<Int, Line>, hindi: Boolean, today: Long, seed: Int): List<PointItem> = when (set.id) {
        "parts" -> TEXT.of("parts").map { val l = it.line(1); PointItem(it[0], l, own = own("part", l)) }
        "weather" -> weather()
        "days" -> (0..6).map { n -> val l = weekday(n, hindi); PointItem("day_$n", l, own = own("day", l)) }
        "months" -> (1..12).map { n -> val l = month(n); PointItem("month_$n", l, own = own("month", l)) }
        "near" -> listOf(0, -1, 1, -2, 2).map { by ->
            val name = TEXT.of("near").first { it[0] == "$by" }.line(1); val n = LocalDate.fromEpochDays(today + by).weekday()
            val own = own(if (by < 0) "past" else if (by > 0) "ahead" else "now", name, weekday(n, hindi), feminine(n, hindi))
            PointItem("near:$by", own[0].map { it.trimEnd('۔', '।', '.') }, own = own)
        }
        "dates" -> { val d = LocalDate.fromEpochDays(today); val last = days(d)
            (listOf(1) + (2..last).shuffled(Random(seed)).take(DATES - 1).sorted()).map { n -> val l = date(LocalDate(d.year, d.month, n), numbers); PointItem("date_$n", l, own = own("date", l)) } }
        else -> TIMES.getValue(set.id).map { t -> val l = if (set.id == "daytimes") daytime(t, numbers) else clock(t, numbers); PointItem("clock:$t", l, own = own("clock", l)) }
    }
    private fun weather() = TEXT.of("weather").map { PointItem(it[0], it.line(1), doing = true) }
    /** What it can be like outside, for the learner to choose from. */
    val outside: List<PointItem> by lazy { weather() }

    // ---- What it's shown on.
    private fun days(d: LocalDate) = LocalDate(d.year, d.month, 1).let { it.daysUntil(it.plus(1, DateTimeUnit.MONTH)) }
    /** The rows of the calendar that goes with [face], each week from Monday. */
    fun rows(face: Face, today: Long): List<List<DayCell>> {
        val d = LocalDate.fromEpochDays(today); val first = today - d.weekday()
        return when (face) {
            Face.WEEK -> listOf((0..6).map { DayCell("day_$it", SHORT[it], TEXT.of("days")[it][3]) })
            Face.AROUND -> (-1..1).map { w -> (0..6).map { i -> val at = first + w * 7 + i; val by = at - today
                DayCell(if (by in -2..2) "near:$by" else "", "${LocalDate.fromEpochDays(at).day}", today = by == 0L) } }
            Face.YEAR -> (1..12).map { DayCell("month_$it", "$it", month(it).en) }.chunked(3)
            Face.MONTH -> { val before = LocalDate(d.year, d.month, 1).weekday()
                (List(before) { DayCell("", "") } + (1..days(d)).map { DayCell("date_$it", "$it", today = it == d.day) }).chunked(7).map { w -> w + List(7 - w.size) { DayCell("", "") } } }
            else -> emptyList()
        }
    }
    /** The days at the head of a calendar, as [tr] knows them. */
    val SHORT = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

    /** The time of day in a clock's picture, for a set where that matters. */
    fun picture(set: WhenSet, item: PointItem): ArtPicture? = item.picture.takeIf { it.startsWith("clock:") }?.let { ClockFace.of(it.substringAfter(':').toInt(), set.id == "daytimes") }

    // ---- Today.
    /** What is true on [day] at [minute], and of the weather with the id [outside] if that isn't blank: a line for each. */
    fun facts(day: Long, minute: Int, outside: String, hindi: Boolean, numbers: Map<Int, Line>): List<Line> {
        val d = LocalDate.fromEpochDays(day)
        return listOfNotNull(one("today", "day").with(date(d, numbers), weekday(d.weekday(), hindi)), one("today", "time").with(daytime(minute, numbers)), this.outside.find { it.picture == outside }?.let { one("today", "weather").with(it.line) })
    }
    /** Whether a session with someone else opens with today: once the learner has met any of this, and from the second level on in any case. */
    fun opens(store: Store) = store.settings.effectivePhase >= 2 || done(store).isNotEmpty()

    /** How a session opens, as it goes from the learner's phone to the other one: "today:20818:1025:rain:h". The other phone may be in another place, so it is told the learner's day and time. */
    data class Opening(val day: Long, val minute: Int, val outside: String = "", val hindi: Boolean = true) {
        val id get() = "$TODAY:$day:$minute:$outside:${if (hindi) "h" else "u"}"
        fun facts(numbers: Map<Int, Line>) = facts(day, minute, outside, hindi, numbers)
        /** What the one who speaks the language is told to do. */
        fun guide(numbers: Map<Int, Line>, listenOnly: Boolean): Line { val l = facts(numbers); return one("opening", if (listenOnly) "tell" else "ask").with(Line(l.joinToString(" ") { it.ur }, l.joinToString(" ") { it.hi }, l.joinToString(" ") { it.ro }, l.joinToString(" ") { it.en })) }
        companion object {
            /** Null for anything else, and for what no version of the app would send. */
            fun of(id: String): Opening? { val p = id.split(':'); if (p.size != 5 || p[0] != TODAY) return null
                return Opening(p[1].toLongOrNull()?.takeIf { it in 0..100_000 } ?: return null, p[2].toIntOrNull()?.takeIf { it in 0..1439 } ?: return null, p[3].takeIf { w -> w.isEmpty() || outside.any { it.picture == w } } ?: return null, p[4] == "h") }
        }
    }
    /** What the learner is told at the same time. */
    fun learner(listenOnly: Boolean) = one("opening", if (listenOnly) "listen" else "answer")
}

/** A clock with hands, drawn for any time. */
object ClockFace {
    private const val X = 60f; private const val Y = 40f; private const val R = 34f
    private fun at(turn: Float, r: Float) = (turn * 2 * PI.toFloat()).let { X + r * sin(it) to Y - r * cos(it) }
    private fun hand(turn: Float, r: Float) = at(turn, r).let { (x, y) -> "M$X,${Y}L${ArtPath.n(x)},${ArtPath.n(y)}" }
    private fun circle(x: Float, y: Float, r: Float) = "M${ArtPath.n(x - r)},${ArtPath.n(y)}a$r,$r 0 1,1 ${2 * r},0a$r,$r 0 1,1 ${-2 * r},0Z"
    /** Digits in a box 4 wide and 6 high. */
    private val DIGITS = mapOf('0' to "M2,0C-.6,0 -.6,6 2,6C4.6,6 4.6,0 2,0", '1' to "M1,1.2L2.6,0V6", '2' to "M.2,1.4C.8,-.6 4,-.4 3.8,1.8C3.7,3.2 1.4,4.4 .2,6H4", '3' to "M.3,.6C1.6,-.4 3.8,0 3.7,1.5C3.6,2.7 2.4,2.9 1.6,2.9C2.8,2.9 4,3.3 3.9,4.5C3.8,6.2 1.3,6.4 .1,5.4",
        '4' to "M3,6V0L0,4.2H4", '5' to "M3.6,0H.8L.5,2.6C1.8,1.9 3.9,2.2 3.9,4C3.9,6.1 1.3,6.4 .1,5.4", '6' to "M3.4,.2C1.2,.6 .2,2.4 .2,4C.2,6.7 3.9,6.6 3.9,4.2C3.9,2 1,2 .3,3.8", '7' to "M.2,0H3.9L1.6,6", '8' to "M2,2.8C0,2.4 .1,0 2,0C3.9,0 4,2.4 2,2.8C-.5,3.2 -.4,6 2,6C4.4,6 4.5,3.2 2,2.8", '9' to "M.7,5.8C2.8,5.4 3.8,3.6 3.8,2C3.8,-.7 .1,-.6 .1,1.8C.1,4 3,4 3.7,2.2")
    private val FACE: List<ArtShape> = buildList {
        add(ArtShape(Drawings.colour("navy"), 0f, circle(X, Y, R + 4))); add(ArtShape(Drawings.colour("white"), 0f, circle(X, Y, R)))
        add(ArtShape(Drawings.colour("navy"), 1f, (0..59).filter { it % 5 != 0 }.joinToString("") { val (a, b) = at(it / 60f, R - 1); val (c, d) = at(it / 60f, R - 2.4f); "M${ArtPath.n(a)},${ArtPath.n(b)}L${ArtPath.n(c)},${ArtPath.n(d)}" }))
        add(ArtShape(Drawings.colour("navy"), 1.4f, (1..12).joinToString("") { h -> val text = "$h"; val (x, y) = at(h / 12f, R - 6.5f); val wide = text.length * 4f + (text.length - 1) * 1.4f
            text.mapIndexed { i, c -> ArtPath(DIGITS.getValue(c)).moved(1f, x - wide / 2 + i * 5.4f, y - 3) }.joinToString("") }))
    }
    /** The clock [minute] minutes after midnight. With [sky], there is a morning, a day, an evening or a night behind it. */
    fun of(minute: Int, sky: Boolean = false): ArtPicture {
        fun c(name: String) = Drawings.colour(name)
        val part = if (sky) When.part(minute) else ""
        val behind = when (part) {
            "morning" -> listOf(ArtShape(c("gold"), 0f, circle(11f, 66f, 9f)), ArtShape(c("teal"), 0f, "M0,66h120v14h-120Z"))
            "noon" -> listOf(ArtShape(c("gold"), 0f, circle(12f, 12f, 8f)), ArtShape(c("gold"), 2.4f, "M12,24v4M24,12h4M20.5,20.5l3,3"), ArtShape(c("teal"), 0f, "M0,66h120v14h-120Z"))
            "evening" -> listOf(ArtShape(c("red"), 0f, circle(109f, 66f, 9f)), ArtShape(c("purple"), 0f, "M0,66h120v14h-120Z"))
            "night" -> listOf(ArtShape(c("gold"), 0f, "M14,5a8,8 0 1,0 8,12a7,7 0 1,1 -8,-12Z"), ArtShape(c("white"), 0f, circle(107f, 14f, 1.4f) + circle(100f, 6f, 1f) + circle(112f, 30f, 1f) + circle(8f, 40f, 1.2f)), ArtShape(c("navy"), 0f, "M0,66h120v14h-120Z"))
            else -> emptyList()
        }
        val back = when (part) { "morning" -> c("cream"); "noon" -> c("sky"); "evening" -> c("orange"); "night" -> c("dark"); else -> c("mint") }
        return ArtPicture(back, behind + (if (part == "night") listOf(ArtShape(c("sky"), 0f, circle(X, Y, R + 5.4f))) else emptyList()) + FACE +
            ArtShape(c("navy"), 4f, hand(minute % 720 / 720f, 15f)) + ArtShape(c("clay"), 2.6f, hand(minute % 60 / 60f, 24f)) + ArtShape(c("navy"), 0f, circle(X, Y, 2.6f)))
    }
}
