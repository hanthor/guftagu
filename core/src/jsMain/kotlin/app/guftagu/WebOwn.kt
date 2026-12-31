@file:OptIn(ExperimentalJsExport::class)
package app.guftagu

import kotlin.js.json

/**
 * What the web version sees of the learner's own talking, and of the stories other people tell them. Like [Web], it has no rules of its own.
 * The sound itself is in the browser's own storage and never comes through here: [holds] only says which recordings there are.
 */
@JsExport
class WebOwn internal constructor(private val store: Store, private val content: Content, private val say: (String, Array<Any>) -> String) {
    private val set get() = store.settings
    private fun tr(en: String, vararg args: Any) = say(en, arrayOf(*args))
    private fun Line.data(): dynamic = json("ur" to ur, "hi" to hi, "ro" to ro, "en" to en, "man" to man)
    private fun <T> Collection<T>.data(f: (T) -> Any?): Array<Any?> = map(f).toTypedArray()
    private fun you(l: Line) = l.forSpeaker(set.feminine)
    /** The learner's own words, in the voice of a man or a woman to match them. */
    private fun mine(l: Line) = you(l).copy(man = !set.feminine)
    private fun gist(l: Line) = you(l).let { if (!set.urduOnly) it.en else if (set.appInHi) it.hi else it.ur }
    private fun ago(day: Long): String { val n = store.day() - day; return if (n <= 0) tr("Today") else tr("%d days ago", n.toInt()) }

    // ---- The recordings of other people that this browser holds.
    private class Held(val id: String, val title: String, val speaker: String, val seconds: Float, val made: Double, /** Recorded for one activity, so not one to choose for another. */ val apart: Boolean)
    private var held = emptyMap<String, Held>()
    private val has = { id: String -> id in held }
    /** Says which recordings are here now, as {id, title, speaker, seconds, createdAt, apart}. Call it before asking about a story, and after recording or deleting one. */
    fun holds(rows: Array<dynamic>) {
        held = rows.map { r -> Held(r.id as String, (r.title ?: "") as String, (r.speaker ?: "") as String, ((r.seconds ?: 0.0) as Double).toFloat(), (r.createdAt ?: 0.0) as Double, r.apart == true) }.associateBy { it.id }
    }
    private fun Held.data(): dynamic = json("id" to id, "title" to title, "speaker" to speaker, "seconds" to seconds)

    // ---- Telling something oneself.
    private fun asked(id: String?): Prompt? = content.prompts.find { it.id == id } ?: Life.STORIES.find { it.id == id } ?: Telling.PROMPTS.find { it.id == id }
    private fun about(t: Telling): Line = you((asked(t.round)?.line) ?: (content.topics.getOrNull(t.topic) ?: Telling.DAY).line)
    private fun whenSaid(t: Telling) = store.day().let { today -> (if (today - t.day in 1..6) tr(WEEK[((t.day + 3) % 7).toInt()]) else ago(t.day)) + " · " + clock(t.seconds) }
    private fun short(t: Telling): dynamic = json("id" to t.id, "day" to t.day.toDouble(), "seconds" to t.seconds, "file" to t.file, "gist" to gist(about(t)), "when" to whenSaid(t), "again" to (t.first > 0))

    /** What there is to talk about, for the start of a telling: the day, the question [round], or the telling [again] to repeat. Null where there is no such thing. */
    fun ask(round: String, again: Int): dynamic {
        val of = store.told[again]; if (again > 0 && of == null) return null
        val prompt = asked(of?.round ?: round); if (of == null && round.isNotEmpty() && prompt == null) return null
        val life = prompt in Life.STORIES
        // One of the three stories is told again whenever its time comes, so its last telling is looked up here.
        val old = of ?: prompt?.takeIf { life }?.let { Life.last(store.told.values, it) }
        val topic = prompt?.let { Topic(it.line, ANSWER) } ?: content.topics.getOrNull(old?.topic ?: -1) ?: Telling.DAY
        return json("title" to tr(if (life) "Three stories from your life" else if (prompt != null) "Now you" else if (topic === Telling.DAY) "Tell me about your day" else "Speak at length"),
            "line" to you(topic.line).data(), "helpers" to topic.helpers.data { tr(it) }, "life" to life, "round" to (prompt?.id ?: ""), "topic" to (old?.topic ?: -1),
            "first" to (old?.let { if (it.first > 0) it.first else it.id } ?: 0), "last" to (old?.let { clock(it.seconds) } ?: ""),
            "fixes" to (old?.let { Telling.toMend(store.told.values, it) }.orEmpty()).toTypedArray(),
            "words" to store.kept.values.sortedWith(compareBy({ -it.day }, { it.id })).take(3).data { face(it.word) }, "most" to Telling.MOST)
    }
    private fun face(w: Line) = if (set.roman) w.ro.ifEmpty { w.hi } else if (set.appInHi) w.hi else w.ur

    /** The name the next telling's recording goes under. */
    fun nextFile() = Telling(nextId(), 0, 0f).file
    private fun nextId() = (store.told.keys.maxOrNull() ?: 0) + 1
    /** Keeps what was just told, whose sound is already stored under [nextFile]. Gives its number. */
    fun told(seconds: Double, round: String, topic: Int, first: Int): Int {
        val t = Telling(nextId(), store.day(), seconds.toFloat().coerceIn(1f, Telling.MOST.toFloat()), topic, first = first, round = round)
        store.tell(t); store.finish("tell"); if (Telling.PROMPTS.any { it.id == round }) store.finish("tell-prompt:$round")
        return t.id
    }
    /** Everything told, newest first. */
    fun tellings(): Array<Any?> = store.told.values.sortedByDescending { it.id }.data { short(it) }
    fun telling(id: Int): dynamic {
        val t = store.told[id] ?: return null; val all = store.told.values
        val latest = Telling.chain(all, t).last().id == t.id; val life = Life.holds(t); val first = store.told[t.first]
        val later = all.filter { it.first == t.id }.maxByOrNull { it.id }
        return json("it" to short(t), "line" to about(t).data(), "text" to t.text, "fixes" to t.fixes.toTypedArray(), "most" to Telling.FIXES, "latest" to latest,
            "marks" to t.marks.mapIndexed { i, m -> json("n" to i, "at" to m.at, "label" to clock(m.at) + " · " + tr(m.slip.label)) }.toTypedArray(),
            "slips" to Slip.entries.data { json("id" to it.name, "label" to tr(it.label)) },
            "first" to first?.let { short(it) }, "later" to later?.let { short(it) }, "meant" to Telling.toMend(all, t, before = true).toTypedArray(),
            // Said once and with nothing to mend, it can still be told again on a later day; the three stories wait their three months.
            "again" to (latest && t.day < store.day() && t.fixes.isEmpty() && !life),
            "hope" to if (first != null || later != null || t.fixes.isNotEmpty()) "" else tr(if (life) "In three months you can tell it again, and hear both." else "Tell it again to hear both."))
    }
    private fun change(id: Int, f: (Telling) -> Telling) { store.told[id]?.let { t -> val n = f(t); if (n != t) store.tell(n) } }
    fun mark(id: Int, at: Double, slip: String) = change(id) { t -> t.copy(marks = (t.marks + Mark(at.toFloat(), Slip.valueOf(slip))).sortedBy { it.at }) }
    fun unmark(id: Int, n: Int) = change(id) { t -> t.copy(marks = t.marks.filterIndexed { i, _ -> i != n }) }
    fun write(id: Int, text: String) = change(id) { it.copy(text = text.trim()) }
    fun mend(id: Int, fixes: Array<String>) = change(id) { t -> t.copy(fixes = fixes.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(Telling.FIXES)) }
    fun untell(id: Int) = store.untell(id)
    /** The ways a report can be aimed, with the one that suits this telling marked. */
    fun lenses(id: Int): Array<Any?> { val on = store.told[id]?.let { Report.lensFor(it.day, set, it.text) }; return Report.FeedbackLens.entries.data { json("wire" to it.wire, "label" to tr(it.label), "active" to (it == on)) } }
    fun report(id: Int, lens: String): String { val t = store.told[id] ?: return ""
        return Report.of(t, about(t), set, store.kept.values, say, Report.FeedbackLens.entries.find { it.wire == lens } ?: Report.lensFor(t.day, set, t.text)) }
    /** Something told on an earlier day that is worth telling again now, or null. */
    fun due(): dynamic = (Telling.again(store.told.values, store.day()))?.let { json("id" to it.id, "gist" to gist(about(it))) }

    // ---- Things to talk about.
    fun topics(): Array<Any?> = content.topics.mapIndexed { i, t -> json("n" to i, "gist" to gist(t.line), "ro" to if (set.urduOnly) "" else t.line.ro, "done" to ("topic:$i" in store.finished), "pic" to Art.of("topic:$i")) }.toTypedArray()
    fun topic(n: Int): dynamic = content.topics.getOrNull(n)?.let { json("line" to you(it.line).data(), "helpers" to it.helpers.data { h -> tr(h) }) }
    fun topicDone(n: Int) = store.finish("topic:$n")
    fun prompts(): Array<Any?> = Telling.PROMPTS.data { json("id" to it.id, "gist" to gist(it.line), "done" to ("tell-prompt:${it.id}" in store.finished)) }

    // ---- Three stories from the learner's life.
    fun life(): Array<Any?> = Life.STORIES.data { p -> val last = Life.last(store.told.values, p); val wait = Life.wait(store.told.values, p, store.day()).toInt()
        json("id" to p.id, "gist" to gist(p.line), "wait" to wait, "last" to (last?.id ?: 0), "sub" to if (last == null) tr("Not told yet") else if (wait == 0) tr("Time to tell it again") else tr("Tell it again in %d days", wait)) }

    // ---- Asking somebody about their life.
    private fun opener(id: String) = Asking.OPENERS.find { it.first == id }?.second
    private fun List<Line>.mine() = data { mine(it).data() }
    fun asking(): dynamic {
        val (done, going) = store.lives.values.sortedByDescending { it.id }.partition { it.done }
        return json("next" to (store.talks.values.filter { it.next.isNotEmpty() }.maxByOrNull { it.id }?.next ?: ""),
            "going" to going.data { t -> val s = t.at(has); json("id" to t.id, "gist" to gist(question(t)), "sub" to tr("Step %d of %d", s.ordinal + 1, LifeStep.WAY.size) + " · " + tr(s.title)) },
            "done" to done.data { t -> json("id" to t.id, "gist" to gist(question(t)), "sub" to if (t.leftToAsk.isEmpty()) "" else tr("Still to ask about: %d", t.leftToAsk.size)) },
            "openers" to Asking.OPENERS.data { (id, l) -> json("id" to id, "gist" to gist(l), "done" to store.talks.values.any { it.ask == id }) },
            "learned" to store.talks.values.sortedByDescending { it.id }.data { t -> json("id" to t.id, "ask" to t.ask, "ago" to ago(t.day), "gist" to (opener(t.ask)?.let(::gist) ?: ""), "fresh" to t.fresh, "next" to t.next) })
    }
    fun question(id: String): dynamic = opener(id)?.let { json("line" to it.data(), "more" to Asking.MORE.mine()) }
    fun noted(id: Int): dynamic = store.talks[id]?.let { json("fresh" to it.fresh, "next" to it.next) }
    /** Keeps what came of a talk: a new one with [id] 0, or an earlier one changed. */
    fun note(id: Int, ask: String, fresh: String, next: String) {
        val old = store.talks[id]
        store.talked(Talk(old?.id ?: ((store.talks.keys.maxOrNull() ?: 0) + 1), old?.day ?: store.day(), ask, fresh.trim(), next.trim())); if (old == null) store.finish(ASKED)
    }
    fun unnote(id: Int) = store.untalked(id)

    // ---- One story from somebody's life, a step at a time.
    private fun question(t: LifeTalk) = opener(t.ask) ?: Asking.OPENERS.first().second
    fun begin(ask: String) = store.beginLife(ask).id
    private fun Moment.data(): dynamic = json("n" to n, "at" to at, "placed" to placed, "clock" to if (placed) clock(at) else "", "from" to (at - LifeTalk.BEFORE).coerceAtLeast(0f), "to" to at + LifeTalk.AFTER, "note" to note, "done" to done, "story" to story)
    /** The recordings to choose from: the latest, less what this or another story, event or tale already uses. */
    private fun free(): List<Held> {
        val used = store.lives.values.flatMap { it.recordings }.toSet() + store.events.values.map { it.story } + store.tales.values.flatMap { t -> t.parts.map { it.story } }
        return held.values.filter { it.id !in used && !it.apart }.sortedByDescending { it.made }.take(5)
    }
    fun story(id: Int): dynamic {
        val kept = store.lives[id] ?: return null; val t = kept.copy(step = kept.at(has)); val picked = t.picked; val line = question(t)
        return json("id" to t.id, "step" to t.step.name, "title" to tr(t.step.title), "n" to t.step.ordinal + 1, "of" to LifeStep.WAY.size, "done" to t.done, "ready" to t.ready(has), "far" to t.far, "line" to line.data(), "gist" to gist(line), "sum" to t.sum,
            "story" to (held[t.story]?.data()), "elsewhere" to (t.story == LifeTalk.ELSEWHERE), "unclear" to t.unclear.data { it.data() }, "more" to t.more.data { it.data() }, "left" to t.leftToAsk.data { it.data() }, "leftUnclear" to t.leftUnclear,
            "pick" to t.pick, "picked" to picked?.data(), "answer" to picked?.let { held[it.story]?.data() }, "answerElsewhere" to (picked?.story == LifeTalk.ELSEWHERE),
            // What the next recording will be called.
            "name" to ((picked?.note?.trim()?.takeIf { t.step == LifeStep.MORE && it.isNotEmpty() } ?: gist(if (t.step == LifeStep.MORE) Asking.MENTIONED.first() else line)).take(80)),
            "recordings" to t.recordings.mapNotNull { held[it] }.data { it.data() }, "free" to free().data { it.data() }, "back" to LifeTalk.PHRASE)
    }
    fun phrases(): dynamic = json("mayI" to Asking.MAY_I.data(), "sendMe" to Asking.SEND_ME.data(), "hearing" to Asking.HEARING.mine(), "clearing" to Asking.CLEARING.mine(), "mentioned" to (Asking.MENTIONED + Asking.MORE).mine(), "mention" to Asking.MENTIONED.first().data(), "understood" to Asking.UNDERSTOOD.mine())
    /** From what is kept now, not from what was on screen when a button was made. */
    private fun live(id: Int, f: (LifeTalk) -> LifeTalk) { store.lives[id]?.let { store.live(f(it.copy(step = it.at(has)))) } }
    fun far(id: Int, on: Boolean) = live(id) { it.copy(far = on) }
    fun before(id: Int) = live(id) { it.back() }
    fun onward(id: Int) { store.lives[id]?.let { k -> val t = k.copy(step = k.at(has)); if (t.ready(has)) store.step(t) } }
    /** Leaves asking for another day, and goes on to hear it all again. */
    fun later(id: Int) = live(id) { it.copy(step = LifeStep.AGAIN) }
    fun another(id: Int) = live(id) { it.another() }
    fun recorded(id: Int, recording: String) = live(id) { it.recorded(recording) }
    fun elsewhere(id: Int) = recorded(id, LifeTalk.ELSEWHERE)
    fun pick(id: Int, n: Int) = live(id) { it.copy(pick = n) }
    fun sum(id: Int, text: String) = live(id) { it.copy(sum = text.take(1000)) }
    /** Marks the place [at], or with a place below 0 only the words of [note]. [more] is for what to ask more about, and otherwise it's for what wasn't clear. */
    fun spot(id: Int, more: Boolean, at: Double, note: String) = live(id) { if (more) it.markMore(at.toFloat(), note) else it.markUnclear(at.toFloat(), note) }
    fun spotNote(id: Int, more: Boolean, n: Int, note: String) = spotted(id, more, n) { it.copy(note = note.take(200)) }
    fun spotClear(id: Int, n: Int, on: Boolean) = spotted(id, false, n) { it.copy(done = on) }
    private fun spotted(id: Int, more: Boolean, n: Int, f: (Moment) -> Moment) = live(id) { t -> (if (more) t.more else t.unclear).find { it.n == n }?.let(f)?.let { if (more) t.changeMore(it) else t.changeUnclear(it) } ?: t }
    fun unspot(id: Int, more: Boolean, n: Int) = live(id) { if (more) it.dropMore(n) else it.dropUnclear(n) }
    fun unlive(id: Int) = store.unlive(id)

    private companion object {
        val WEEK = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        /** Ways into an answer. */
        val ANSWER = listOf("hamaare yahaan to", "mere khayaal se", "ek baar yeh hua ki", "zyaada tar")
    }
}
