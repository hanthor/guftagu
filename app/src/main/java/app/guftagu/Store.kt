package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class Settings(
    val showUr: Boolean = true, val showHi: Boolean = true, val showRo: Boolean = true,
    val feminine: Boolean = false, val newPerDay: Int = 8, val voice: String = "auto",
    val nudges: Nudges = Nudges(), val welcomed: Boolean = false, val urduOnly: Boolean = false,
) {
    val roman get() = showRo && !urduOnly
}
data class DayLog(val reviews: Int = 0, val passed: Int = 0, val fresh: Int = 0, val seconds: Int = 0, val done: Set<String> = emptySet()) {
    val active get() = reviews > 0 || done.isNotEmpty()
}

/** All progress, held in memory and written as one JSON document through [persist]. */
class Store(initial: String?, private val today: () -> Long = { LocalDate.now().toEpochDay() }, private val persist: (String) -> Unit) {
    val memory = mutableStateMapOf<String, Memory>()
    val days = mutableStateMapOf<Long, DayLog>()
    /** Activity id ("talk:mehmaan", "story:khat", "script:3", "topic:2") to last epoch day it was finished. */
    val finished = mutableStateMapOf<String, Long>()
    val scriptMisses = mutableStateMapOf<String, Int>()
    var settings by mutableStateOf(Settings())
        private set

    init { if (initial != null) runCatching { load(initial) } }

    fun day() = today()
    fun log(d: Long = today()) = days[d] ?: DayLog()

    fun grade(card: Card, g: Grade) {
        val before = memory[card.key]
        memory[card.key] = Fsrs.review(before, g, today())
        val l = log()
        days[today()] = l.copy(reviews = l.reviews + 1, passed = l.passed + if (g != Grade.AGAIN) 1 else 0,
            fresh = l.fresh + if (before == null && card.mode == Mode.LISTEN) 1 else 0)
        save()
    }

    fun finish(id: String) {
        finished[id] = today()
        days[today()] = log().let { it.copy(done = it.done + id) }
        save()
    }

    fun addTime(seconds: Int) {
        if (seconds <= 0) return
        days[today()] = log().let { it.copy(seconds = it.seconds + seconds) }
        save()
    }

    fun scriptAnswer(word: String, right: Boolean) {
        val n = (scriptMisses[word] ?: 0) + if (right) -1 else 2
        if (n <= 0) scriptMisses.remove(word) else scriptMisses[word] = n
        save()
    }

    fun update(f: (Settings) -> Settings) { settings = f(settings); save() }

    fun playedDialogues() = finished.keys.filter { it.startsWith("talk:") }.map { it.removePrefix("talk:") }.toSet()

    /** Practice days in a row, counting back from today, or from yesterday if today hasn't started. Days off don't break it. */
    fun streak(): Int {
        fun off(d: Long) = LocalDate.ofEpochDay(d).dayOfWeek.value !in settings.nudges.days
        var d = if (log().active) today() else today() - 1
        var n = 0
        while (log(d).active || off(d)) { if (log(d).active) n++; d-- }
        return n
    }

    fun export(): String = JSONObject().apply {
        put("version", 1)
        put("memory", JSONObject().also { o -> memory.forEach { (k, m) ->
            o.put(k, JSONArray(listOf(m.stability, m.difficulty, m.last, m.due, m.reps, m.lapses))) } })
        put("days", JSONObject().also { o -> days.forEach { (d, l) -> o.put("$d", JSONObject()
            .put("r", l.reviews).put("p", l.passed).put("n", l.fresh).put("s", l.seconds).put("d", JSONArray(l.done.toList()))) } })
        put("finished", JSONObject().also { o -> finished.forEach { (k, v) -> o.put(k, v) } })
        put("misses", JSONObject().also { o -> scriptMisses.forEach { (k, v) -> o.put(k, v) } })
        put("settings", settings.run { JSONObject().put("ur", showUr).put("hi", showHi).put("ro", showRo).put("f", feminine)
            .put("new", newPerDay).put("voice", voice).put("hour", if (nudges.practice < 0) -1 else nudges.practice / 60).put("welcomed", welcomed).put("only", urduOnly).put("nudges", nudges.run { JSONObject().put("practice", practice)
                .put("days", JSONArray(days.toList())).put("streak", streak).put("phrases", phrases).put("message", message).put("weekly", weekly).put("from", from).put("to", to).put("offered", offered) }) })
    }.toString()

    /** Replaces everything with a backup. Throws, leaving current progress untouched, if it can't be read. */
    fun restore(json: String) { load(json); save() }

    private fun load(json: String) {
        val o = JSONObject(json)
        val mem = o.getJSONObject("memory").let { m -> m.keys().asSequence().associateWith { k ->
            m.getJSONArray(k).run { Memory(getDouble(0), getDouble(1), getLong(2), getLong(3), getInt(4), getInt(5)) } } }
        val log = o.getJSONObject("days").let { d -> d.keys().asSequence().associate { k -> k.toLong() to d.getJSONObject(k).run {
            val done = getJSONArray("d")
            DayLog(getInt("r"), getInt("p"), getInt("n"), getInt("s"), (0 until done.length()).map(done::getString).toSet()) } } }
        val fin = o.getJSONObject("finished").let { f -> f.keys().asSequence().associateWith(f::getLong) }
        val mis = o.getJSONObject("misses").let { f -> f.keys().asSequence().associateWith(f::getInt) }
        val set = o.getJSONObject("settings").run { Settings(getBoolean("ur"), getBoolean("hi"), getBoolean("ro"), getBoolean("f"),
            getInt("new"), getString("voice"), nudges(optJSONObject("nudges"), getInt("hour")), getBoolean("welcomed"), optBoolean("only")) }
        memory.clear(); memory.putAll(mem)
        days.clear(); days.putAll(log)
        finished.clear(); finished.putAll(fin)
        scriptMisses.clear(); scriptMisses.putAll(mis)
        settings = set
    }

    /** Up to version 1.3 there was only an hour for the daily reminder. */
    private fun nudges(o: JSONObject?, hour: Int) = if (o == null) Nudges(practice = if (hour < 0) -1 else hour * 60) else o.run {
        val on = getJSONArray("days").let { a -> (0 until a.length()).map(a::getInt).filter { it in 1..7 }.toSet() }
        Nudges(getInt("practice").coerceIn(-1, 1439), on.ifEmpty { (1..7).toSet() }, getBoolean("streak"), getInt("phrases").coerceIn(0, 6), getBoolean("message"),
            getBoolean("weekly"), getInt("from").coerceIn(5, 19), getInt("to").coerceIn(getInt("from").coerceIn(5, 19) + 4, 23), getBoolean("offered"))
    }

    private fun save() = persist(export())
}
