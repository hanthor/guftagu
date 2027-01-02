@file:OptIn(ExperimentalJsExport::class)
package app.guftagu

import kotlin.js.json

/** The recordings of the app and the library, for what is done with one of them in the learner's own pages. [near] has those to offer, and how far each is from the learner's level. */
internal class Rack(val clip: (String) -> Clip?, val name: (Clip) -> String, val near: () -> Pair<List<Clip>, (Clip) -> Int>)

/**
 * What the web version sees of the learner's own talking, and of the stories other people tell them. Like [Web], it has no rules of its own.
 * The sound itself is in the browser's own storage and never comes through here: [holds] only says which recordings there are.
 */
@JsExport
class WebOwn internal constructor(private val store: Store, private val content: Content, private val clips: Map<String, Clip>, private val pictures: () -> DayPhotos, private val people: () -> People, private val passed: () -> PassedOn, private val noted: () -> Sights, private val shelf: () -> Rack, private val say: (String, Array<Any>) -> String) {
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
    private class Held(val id: String, val title: String, val speaker: String, val seconds: Float, val made: Double, /** Recorded for one activity, so not one to choose for another. */ val apart: Boolean, val talk: Discussion? = null, val friend: String = "")
    private var held = emptyMap<String, Held>()
    private val has = { id: String -> id in held }
    /** The same for the rules that go by stories. They only ask which there are. */
    private val stories get() = held.values.map { PrivateStory(it.id, it.title, it.speaker, StorySource.IMPORT, "", seconds = it.seconds, createdAt = it.made.toLong(), segments = emptyList(), discussion = it.talk, friend = it.friend) }
    /** Says which recordings are here now, as {id, title, speaker, seconds, createdAt, apart, talk, friend}. Call it before asking about a story, and after recording or deleting one. */
    fun holds(rows: Array<dynamic>) {
        held = rows.map { r -> Held(r.id as String, (r.title ?: "") as String, (r.speaker ?: "") as String, ((r.seconds ?: 0.0) as Double).toFloat(), (r.createdAt ?: 0.0) as Double, r.apart == true || !(r.friend as String?).isNullOrEmpty(), talkOf(r.talk), (r.friend ?: "") as String) }.associateBy { it.id }
    }
    private fun Held.data(): dynamic = json("id" to id, "title" to title, "speaker" to speaker, "seconds" to seconds)

    // ---- Telling something oneself.
    private fun asked(id: String?): Prompt? = content.prompts.find { it.id == id } ?: Life.STORIES.find { it.id == id } ?: LookBack.ASK.takeIf { it.id == id } ?: content.real.prompts.find { it.id == id } ?: Telling.PROMPTS.find { it.id == id }
        ?: Events.of(id.orEmpty())?.let { e -> Lists.guide(e, store, content) }?.let(Events::prompt) ?: Retellings.asked(id) ?: GuideStories.asked(id) ?: TenSteps.asked(id) ?: Tales.asked(id.orEmpty(), store, content) ?: Weeks.asked(id, store, content)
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
        val topic = prompt?.let { Topic(it.line, if (Retellings.pages(it.id).isEmpty() && !GuideStories.holds(it.id)) ANSWER else Retellings.HELPERS) } ?: content.topics.getOrNull(old?.topic ?: -1) ?: Telling.DAY
        val most = Tales.most(prompt?.id.orEmpty(), store)
        val ways = if (most > Telling.MOST) Tales.ways(store.tales.getValue(prompt!!.id.split('-')[1]).kind).data { face(you(it)) } else null
        return json("title" to tr(if (life) "Three stories from your life" else if (prompt != null) "Now you" else if (topic === Telling.DAY) "Tell me about your day" else "Speak at length"),
            "line" to you(topic.line).data(), "helpers" to (ways ?: topic.helpers.data { tr(it) }), "life" to life, "pages" to Retellings.pages(prompt?.id).ifEmpty { Events.of(prompt?.id.orEmpty())?.let(pictures()::of).orEmpty() }.toTypedArray(), "round" to (prompt?.id ?: ""), "topic" to (old?.topic ?: -1),
            "first" to (old?.let { if (it.first > 0) it.first else it.id } ?: 0), "last" to (old?.let { clock(it.seconds) } ?: ""),
            "fixes" to meant(old?.let { Sentences.meant(store.told.values, it) }),
            "words" to store.kept.values.sortedWith(compareBy({ -it.day }, { it.id })).take(3).data { face(it.word) }, "most" to most, "long" to (most > Telling.MOST))
    }
    private fun face(w: Line) = if (set.roman) w.ro.ifEmpty { w.hi } else if (set.appInHi) w.hi else w.ur

    /** The name the next telling's recording goes under. */
    fun nextFile() = Telling(nextId(), 0, 0f).file
    private fun nextId() = (store.told.keys.maxOrNull() ?: 0) + 1
    /** Keeps what was just told, whose sound is already stored under [nextFile]. Gives its number. */
    fun told(seconds: Double, round: String, topic: Int, first: Int): Int {
        val t = Telling(nextId(), store.day(), seconds.toFloat().coerceIn(1f, Tales.most(round, store).toFloat()), topic, first = first, round = round)
        store.tell(t); store.finish("tell"); if (Telling.PROMPTS.any { it.id == round }) store.finish("tell-prompt:$round")
        return t.id
    }
    /** Everything told, newest first. */
    fun tellings(): Array<Any?> = store.told.values.sortedByDescending { it.id }.data { short(it) }
    fun telling(id: Int): dynamic {
        val t = store.told[id] ?: return null; val all = store.told.values
        val latest = Telling.chain(all, t).last().id == t.id; val life = Life.holds(t); val first = store.told[t.first]
        val later = all.filter { it.first == t.id }.maxByOrNull { it.id }
        return json("it" to short(t), "line" to about(t).data(), "text" to t.text, "fixes" to t.fixes.toTypedArray(), "most" to Telling.FIXES - t.said.count { it.next }, "latest" to latest,
            "marks" to t.marks.mapIndexed { i, m -> json("n" to i, "at" to m.at, "label" to clock(m.at) + " · " + tr(m.slip.label)) }.toTypedArray(),
            "slips" to Slip.entries.data { json("id" to it.name, "label" to tr(it.label)) },
            "first" to first?.let { short(it) }, "later" to later?.let { short(it) }, "meant" to meant(Sentences.meant(all, t, before = true)), "ready" to Sentences.ready(t), "sentences" to (if (t.said.isNotEmpty()) 2 else if (t.far > 0) 1 else 0), "over" to Sentences.over(t),
            // Said once and with nothing to mend, it can still be told again on a later day; the three stories wait their three months.
            "again" to (latest && t.day < store.day() && !Sentences.ready(t) && !life && !LookBack.holds(t)),
            "hope" to if (first != null || later != null || Sentences.ready(t)) "" else tr(if (LookBack.holds(t)) "After a few more sessions there's another, and you can hear both." else if (life) "In three months you can tell it again, and hear both." else "Tell it again to hear both."))
    }
    /** The sound that a helper made of [x], as the browser keeps it, or null if they made none. */
    private fun sound(t: Telling, x: Sentence): dynamic = if (x.voice > 0) json("file" to Sentences.file(t, x), "day" to x.day.toDouble(), "seconds" to x.voice) else null
    /** What the learner means to say better after [t]: what they wrote, and how a speaker put their sentences, as {text, sound}. */
    private fun meant(t: Telling?): Array<Any?> = if (t == null) emptyArray() else (t.fixes.map { json("text" to it, "sound" to null) } + t.said.filter { it.next }.map { json("text" to it.theirs, "sound" to sound(t, it)) }).toTypedArray()
    /** Every sound the learner's own tellings refer to, as {file, day, seconds}: the tellings themselves and what helpers said beside them. */
    fun sounds(): Array<Any?> = (store.told.values.flatMap { sounds(it) } + noted().all.flatMap { s -> s.of(NoteSort.VOICE).map { sound(s, it) } }).toTypedArray()
    private fun sounds(t: Telling) = listOf(json("file" to t.file, "day" to t.day.toDouble(), "seconds" to t.seconds)) + t.said.mapNotNull { sound(t, it) }
    fun soundsOf(id: Int): Array<Any?> = store.told[id]?.let { sounds(it) }.orEmpty().toTypedArray()

    // ---- One's own recording, sentence by sentence, with someone who speaks the language.
    fun sentences(id: Int): dynamic {
        val t = store.told[id] ?: return null; val sets = content.real.forms
        return json("it" to short(t), "far" to t.far, "start" to Sentences.start(t), "over" to Sentences.over(t), "ready" to Sentences.ready(t), "room" to Sentences.room(t), "short" to Sentences.SHORT, "lead" to Sentences.LEAD, "letters" to Sentences.LETTERS,
            "how" to you(Sentences.HOW).data(), "ask" to you(Sentences.ASK).data(), "say" to you(Sentences.SAY).data(), "n" to Sentences.number(t), "file" to Sentences.file(t, Sentence(Sentences.number(t), 0f, 0f, 0)), "day" to store.day().toDouble(),
            "said" to t.said.data { x -> json("n" to x.n, "from" to x.from, "to" to x.to, "clock" to clock(x.from), "mine" to x.mine, "theirs" to x.theirs, "why" to x.why, "file" to Sentences.file(t, x), "day" to x.day.toDouble(), "sound" to sound(t, x), "next" to x.next) },
            "often" to Sentences.often(store, t, sets.map { it.id }).mapNotNull { r -> sets.find { it.id == r.form }?.let { json("id" to it.id, "gist" to gist(it.title), "times" to r.times) } }.take(Telling.FIXES).toTypedArray())
    }
    /** Everything up to [to] has been gone through. */
    fun sentencesHeard(id: Int, to: Double) = change(id) { Sentences.heard(it, to.toFloat()) }
    fun sentencesAfresh(id: Int) = change(id) { it.copy(far = 0f) }
    /** Puts a speaker's version beside sentence [n], from one second to another. [voice] is how long their recording of it is, or 0. */
    fun sentence(id: Int, n: Int, from: Double, to: Double, mine: String, theirs: String, why: String, voice: Double) = change(id) { t ->
        val old = t.said.find { it.n == n } ?: Sentence(n, from.toFloat(), to.toFloat(), store.day())
        Sentences.put(t, old.copy(mine = mine, theirs = theirs, why = why, voice = voice.toFloat())) }
    fun unsentence(id: Int, n: Int) = change(id) { Sentences.drop(it, n) }
    fun sentenceNext(id: Int, n: Int, on: Boolean) = change(id) { Sentences.choose(it, n, on) }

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
    fun due(): dynamic = (Telling.again(store.told.values, store.day()))?.let { json("id" to it.id, "gist" to if (it.round.isEmpty() || asked(it.round) != null) gist(about(it)) else "") }
    /** What was told about, by the ids of the questions, for the page to know which texts it needs here. */
    fun rounds(): Array<String> = store.told.values.map { it.round }.distinct().toTypedArray()

    // ---- Things to talk about.
    fun topics(): Array<Any?> = content.topics.mapIndexed { i, t -> json("n" to i, "gist" to gist(t.line), "ro" to if (set.urduOnly) "" else t.line.ro, "done" to ("topic:$i" in store.finished), "pic" to Art.of("topic:$i")) }.toTypedArray()
    fun topic(n: Int): dynamic = content.topics.getOrNull(n)?.let { json("line" to you(it.line).data(), "helpers" to it.helpers.data { h -> tr(h) }) }
    fun topicDone(n: Int) = store.finish("topic:$n")
    fun prompts(): Array<Any?> = Telling.PROMPTS.data { json("id" to it.id, "gist" to gist(it.line), "done" to ("tell-prompt:${it.id}" in store.finished)) }

    // ---- The end of a session: what went well and what next, and now and then a minute of the learner.
    fun looked() = LookBack.done(store)
    /** What the pair wanted to do this time, or "". */
    fun wanted() = LookBack.wanted(store)
    /** For the page where they look back. The two have sat down together, whatever comes of it. */
    fun lookBack(): dynamic { LookBack.met(store); val l = store.looks[store.day()]
        return json("guide" to LookBack.GUIDE.data(), "asks" to LookBack.QUESTIONS.data { (id, q) -> json("id" to id, "gist" to gist(q), "line" to q.data()) }, "well" to l?.well.orEmpty(), "next" to l?.next.orEmpty(),
            "most" to LookBack.MOST, "letters" to LookBack.LETTERS, "minute" to (LookBack.due(store) || LookBack.today(store) != null)) }
    // ---- What comes after the small talk, from the third level on.
    fun chats() = AfterChat.due(store)
    /** What to do once they have chatted, after [turn] taps on "Other ideas", and whether there is more than that. */
    fun afterChat(turn: Int): dynamic { val all = AfterChat.offers(listed(), Tally(content, emptyList(), store), web = true); val few = AfterChat.few(all, turn)
        return json("guide" to AfterChat.guide().data(), "more" to (all.size > few.size), "all" to few.data { o -> json("id" to o.id, "own" to (o.line != null), "name" to (o.line?.let(::called) ?: tr(o.title)), "sub" to tr(o.sub), "pic" to o.picture, "to" to o.web) }) }
    /** They go on to something together, so they have sat down together today. */
    fun chatOver() = LookBack.met(store)
    fun lookKept(well: String, next: String) = LookBack.keep(store, well, next)
    fun lookDone() = LookBack.finish(store)
    /** What to talk about for a minute, every minute so far with the earliest first, today's if there is one, and the name for the next one's sound. */
    fun minutes(): dynamic = LookBack.today(store).let { now -> json("line" to you(LookBack.ASK.line).data(), "gist" to gist(you(LookBack.ASK.line)), "most" to LookBack.MINUTE, "all" to LookBack.minutes(store).data { short(it) }, "today" to now?.let { short(it) }, "file" to (now?.file ?: nextFile())) }
    /** Keeps the minute just recorded, whose sound is already stored. Another try on the same day takes the place of the first. */
    fun minute(seconds: Double) { val new = LookBack.minute(store, seconds.toFloat()); store.tell(LookBack.today(store)?.copy(seconds = new.seconds, marks = emptyList(), text = "", byPhone = false, fixes = emptyList(), said = emptyList(), far = 0f) ?: new); store.finish("tell") }

    // ---- Three stories from the learner's life.
    fun life(): Array<Any?> = Life.STORIES.data { p -> val last = Life.last(store.told.values, p); val wait = Life.wait(store.told.values, p, store.day()).toInt()
        json("id" to p.id, "gist" to gist(p.line), "wait" to wait, "last" to (last?.id ?: 0), "sub" to if (last == null) tr("Not told yet") else if (wait == 0) tr("Time to tell it again") else tr("Tell it again in %d days", wait)) }

    // ---- Asking somebody about their life.
    private fun opener(id: String) = Asking.OPENERS.find { it.first == id }?.second
    private fun List<Line>.mine() = data { mine(it).data() }
    fun asking(): dynamic {
        val (done, going) = store.lives.values.sortedByDescending { it.id }.partition { it.done }
        return json("next" to (store.talks.values.filter { it.next.isNotEmpty() }.maxByOrNull { it.id }?.next ?: ""),
            "going" to going.data { t -> val s = t.at(has); json("id" to t.id, "gist" to asked(t), "sub" to tr("Step %d of %d", s.ordinal + 1, LifeStep.WAY.size) + " · " + tr(s.title)) },
            "done" to done.data { t -> json("id" to t.id, "gist" to asked(t), "sub" to if (t.leftToAsk.isEmpty()) "" else tr("Still to ask about: %d", t.leftToAsk.size)) },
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
    /** What it is called: the question, or for one that began with a tap while listening, the recording. */
    private fun asked(t: LifeTalk) = if (t.ask.isEmpty()) held[t.story]?.title?.ifEmpty { null } ?: tr("The recording") else gist(question(t))
    fun begin(ask: String) = store.beginLife(ask).id
    /** A place in a later recording is shown as a note alone: the steps of a story play the first one. */
    private fun Moment.data(): dynamic = (if (from.isEmpty()) this else copy(at = Moment.NOWHERE)).shown()
    private fun Moment.shown(): dynamic = json("n" to n, "at" to at, "placed" to placed, "clock" to if (placed) clock(at) else "", "about" to about(this), "over" to (next(has) == null), "from" to (at - LifeTalk.BEFORE).coerceAtLeast(0f), "to" to at + LifeTalk.AFTER, "note" to note, "done" to done, "story" to story)
    /** The recordings to choose from: the latest, less what this or another story, event or tale already uses. */
    private fun free(): List<Held> {
        val used = store.lives.values.flatMap { it.recordings }.toSet() + store.events.values.map { it.story } + store.tales.values.flatMap { t -> t.parts.map { it.story } }
        return held.values.filter { it.id !in used && !it.apart }.sortedByDescending { it.made }.take(5)
    }
    fun story(id: Int): dynamic {
        val kept = store.lives[id] ?: return null; val t = kept.copy(step = kept.at(has)); val picked = t.picked; val line = question(t)
        return json("id" to t.id, "step" to t.step.name, "title" to tr(t.step.title), "n" to t.step.ordinal + 1, "of" to LifeStep.WAY.size, "done" to t.done, "ready" to t.ready(has), "far" to t.far, "line" to (if (t.ask.isEmpty()) null else line.data()), "gist" to asked(t), "sum" to t.sum,
            "story" to (held[t.story]?.data()), "elsewhere" to (t.story == LifeTalk.ELSEWHERE), "unclear" to t.unclear("").data { it.data() }, "more" to t.more("").data { it.data() }, "left" to t.leftToAsk.data { it.data() }, "leftUnclear" to t.leftUnclear,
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
    /** Marks the place [at], or with a place below 0 only the words of [note]. [more] is for what to ask more about, and otherwise it's for what wasn't clear. [from] is the later recording it is in, blank for the first. */
    fun spot(id: Int, more: Boolean, at: Double, note: String, from: String = "") = live(id) { if (more) it.markMore(at.toFloat(), note, from) else it.markUnclear(at.toFloat(), note, from) }
    fun spotNote(id: Int, more: Boolean, n: Int, note: String) = spotted(id, more, n) { it.copy(note = note.take(200)) }
    fun spotClear(id: Int, n: Int, on: Boolean) = spotted(id, false, n) { it.copy(done = on) }
    private fun spotted(id: Int, more: Boolean, n: Int, f: (Moment) -> Moment) = live(id) { t -> (if (more) t.more else t.unclear).find { it.n == n }?.let(f)?.let { if (more) t.changeMore(it) else t.changeUnclear(it) } ?: t }
    fun unspot(id: Int, more: Boolean, n: Int) = live(id) { if (more) it.dropMore(n) else it.dropUnclear(n) }
    fun unlive(id: Int) = store.unlive(id)

    // ---- What to ask more about, over all the stories.
    private fun found(key: String) = AskMore.find(key, store.lives, has)
    private fun about(m: Moment) = m.note.trim().ifEmpty { if (m.placed) tr("Something they said at %s", clock(m.at)) else tr("Something they mentioned") }
    /** Where it was mentioned: in the answer to another line, or in the story it all began with. */
    private fun source(l: AskLine) = l.parent?.note?.trim()?.ifEmpty { null } ?: (if (l.moment.from.isEmpty()) null else held[l.from]?.title) ?: asked(l.talk)
    private fun steps(m: Moment) = AskStep.entries.data { json("label" to tr(it.title), "on" to m.state(it, has)) }
    /** The list, with what to go on with first. "step" is what comes next for a line, or blank when all of it is done. */
    fun asks(): Array<Any?> = AskMore.all(store.lives.values, has).data { json("key" to it.key, "about" to about(it.moment), "source" to source(it), "step" to (it.next?.name ?: ""), "steps" to steps(it.moment)) }
    /** One line of it. Its "place" is what marks made in its answer have as where they are from. */
    fun line(key: String): dynamic {
        val l = found(key) ?: return null; val t = l.talk; val m = l.moment; val here = m.place
        return json("key" to l.key, "story" to t.id, "step" to (l.next?.name ?: ""), "about" to about(m), "source" to source(l), "steps" to steps(m), "moment" to m.shown(), "from" to held[l.from]?.data(), "far" to t.far, "place" to here,
            "answer" to held[m.story]?.data(), "elsewhere" to (m.story == LifeTalk.ELSEWHERE), "undo" to (m.did.isNotEmpty() && m.recorded(has)), "back" to LifeTalk.PHRASE,
            "unclear" to (if (here.isEmpty()) emptyList() else t.unclear(here)).data { it.shown() }, "more" to (if (here.isEmpty()) emptyList() else t.more(here)).data { it.shown() },
            "label" to when (l.next) { AskStep.CLEARED -> tr("It's all clear now"); AskStep.WORDS -> tr("That's all of them"); AskStep.LOOKED -> tr("I've looked all through it"); AskStep.HEARD -> tr("I've heard it again"); else -> "" },
            // What the next recording will be called, and those to choose from.
            "name" to (m.note.trim().ifEmpty { gist(Asking.MENTIONED.first()) }).take(80), "free" to free().data { it.data() })
    }
    /** Keeps [recording] as what they told about the line, or with none, says that it is kept outside the app. */
    fun askAnswer(key: String, recording: String) { found(key)?.let { store.answer(it.talk.id, it.moment.n, recording.ifEmpty { LifeTalk.ELSEWHERE }) } }
    /** The line has been through [step]. */
    fun askOver(key: String, step: String) { found(key)?.let { if (it.next?.name == step) store.follow(it.talk.id, it.moment.n, AskStep.valueOf(step)) } }
    /** Undoes the last step, for one that was ticked too soon. */
    fun askBack(key: String) { found(key)?.let { l -> if (l.moment.did.isNotEmpty()) live(l.talk.id) { it.changeMore(l.moment.copy(did = l.moment.did - l.moment.did.max())) } } }
    /** While somebody's recording plays, one tap puts the place [at] on the list. */
    fun askHere(recording: String, at: Double) = store.askMore(recording, at.toFloat())
    /** How many lines come from [recording], and the line it was itself the answer to, or null. */
    fun askedHere(recording: String): dynamic = json("count" to store.lives.values.sumOf { t -> if (recording in t.recordings) t.more(t.from(recording)).size else 0 },
        "origin" to AskMore.origin(recording, store.lives.values, has)?.let { json("key" to it.key, "source" to source(it)) })

    // ---- The talk about a recording, kept in a second one that runs while the first plays. The page keeps its marks with its sound, as {of, stories, open}.
    private fun talkOf(d: dynamic): Discussion? = if (d == null || d.of == null) null else Discussion(d.of as String, (d.stories as Array<dynamic>).map { Inner((it.from as Double).toFloat(), (it.to as Double).toFloat(), it.name as String) }, ((d.open ?: -1.0) as Double).toFloat())
    private fun Discussion.data(): dynamic = json("of" to of, "stories" to stories.data { json("from" to it.from, "to" to it.to, "name" to it.name) }, "open" to open)
    private fun Discussion.shown() = stories.mapIndexed { n, s -> json("n" to n, "from" to s.from, "to" to s.to, "name" to s.name, "label" to s.name.trim().ifEmpty { tr("The story at %s", clock(s.from)) }, "long" to clock(s.seconds)) }.toTypedArray()
    private fun row(st: PrivateStory): dynamic = json("id" to st.id, "title" to st.title, "sub" to listOfNotNull(tr("A talk about a recording"), clock(st.seconds), st.discussion!!.stories.size.let { if (it > 0) tr("Stories inside: %d", it) else null }).joinToString(" · "))
    /** What there is to go by while the recording [id] is talked about, or null if it isn't here. */
    fun discuss(id: String): dynamic {
        val r = held[id] ?: return null; val t = store.lives.values.sortedBy { it.id }.find { id in it.recordings }; val unclear = t?.let { it.unclear(it.from(id)) }.orEmpty()
        return json("it" to r.data(), "name" to tr("Talk: %s", r.title).take(80), "story" to (t?.id ?: 0), "unclear" to unclear.data { it.shown() }, "left" to unclear.count { !it.done }, "inside" to (r.talk?.shown() ?: emptyArray<Any?>()), "talks" to talks(id), "most" to Discussions.MOST, "back" to LifeTalk.PHRASE)
    }
    /** The talks about the recording [id], and the ids of every one that has pieces of it. */
    fun talks(id: String): Array<Any?> = Discussions.of(stories, id).data { row(it) }
    fun talksWith(id: String): Array<String> = Discussions.all(stories, id).map { it.id }.toTypedArray()
    /** One talk: what it is about, its marks, and the stories in it as they are shown. */
    fun discussed(id: String): dynamic { val r = held[id] ?: return null; val d = r.talk ?: return null
        return json("it" to r.data(), "of" to held[d.of]?.data(), "ofTalk" to (held[d.of]?.talk != null), "talk" to d.data(), "stories" to d.shown(), "back" to LifeTalk.PHRASE, "letters" to Discussion.LETTERS) }
    /** The marks [talk] with one thing done to them, by the app's rules: a story begins or ends [at] a second, or the [n]th is named, made longer or taken off. */
    fun marked(talk: dynamic, act: String, at: Double, n: Int, name: String): dynamic { val d = talkOf(talk)!!; val x = at.toFloat()
        return when (act) { "begin" -> d.begin(x); "end" -> d.end(x); "name" -> d.name(n, name); "earlier" -> d.earlier(n); "later" -> d.later(n, x); "drop" -> d.drop(n); else -> d }.data() }

    /** What a recording is called: a line in the script the learner reads. */
    private fun name(l: Line) = you(l).let { if (set.showUr && !set.hindiFirst) it.ur else it.hi.ifEmpty { it.ur } }

    // ---- Telling a helper something at length, a part at a time.
    private fun titled(t: Tale) = Tales.story(t, content)?.let { tr(it.title) } ?: Tales.title(t, content)?.let(::gist) ?: tr(t.kind.label)
    private fun row(t: Tale): dynamic {
        val next = Tales.next(t, stories); val stopped = if (t.stopped.isNotEmpty()) tr("It stopped at: %s", t.stopped) else ""
        return json("id" to t.id, "name" to titled(t), "done" to Tales.done(t, stories), "sub" to (if (t.kind.more && t.parts.size > 1) tr(if (t.kind.stretch) "Day %d" else "Part %d", t.parts.size) + " · " else "") +
            if (next == TaleStep.TELL && stopped.isNotEmpty()) stopped else if (next != null) tr("Next: %s", tr(Tales.label(t.kind, next))) else if (Tales.goesOn(t, stories)) stopped.ifEmpty { tr("Ready to go on") } else tr("Done"))
    }
    fun tales(): dynamic { val all = store.tales.values.filter { !it.kind.stretch }; return json("going" to Tales.open(all, stories).take(3).data { row(it) },
        "kinds" to TaleKind.entries.filter { !it.stretch }.data(::kind)) }
    private fun kind(k: TaleKind): dynamic { val n = store.tales.values.count { it.kind == k }; return json("id" to k.wire, "label" to tr(k.label), "sub" to if (n > 0) tr(if (k.stretch) "Subjects so far: %d" else "Told so far: %d", n) else tr(k.sub), "pic" to k.picture) }
    /** The same for the page of talking that stretches: arguing, explaining, giving a talk, and the long story. */
    fun stretch(): dynamic { val kinds = TaleKind.entries.filter { it.stretch } + TaleKind.PARTS; return json("going" to Tales.open(store.tales.values.filter { it.kind in kinds }, stories).take(3).data { row(it) }, "kinds" to kinds.data(::kind)) }
    fun taleKind(id: String): dynamic = TaleKind.entries.find { it.wire == id }?.let { k ->
        json("label" to tr(k.label), "sub" to tr(k.sub), "hint" to tr(k.hint), "stretch" to k.stretch, "most" to Tales.LETTERS, "all" to store.tales.values.filter { it.kind == k }.sortedByDescending { it.at }.data { row(it) },
            "heard" to (if (k == TaleKind.BACK) Tales.heard(content, store).take(6) else emptyList()).data { (about, st) -> json("about" to about, "name" to tr(st.title)) }, "ideas" to Tales.ideas(k).data { (about, l) -> json("about" to about, "name" to gist(l)) })
    }
    /** Begins something to tell, in the pair's own words or about something from the app. Gives its id, or "" if there was nothing to go by. */
    fun taleNew(kind: String, text: String, about: String, now: Double): String = TaleKind.entries.find { it.wire == kind }?.let { Tales.new(it, text, about, now.toLong(), store.tales.values) }?.also { store.tale(it) }?.id ?: ""
    fun tale(id: String): dynamic {
        val t = store.tales[id] ?: return null; val next = Tales.next(t, stories); val at = t.parts.lastIndex; val prompt = Tales.prompt(t, content); val title = titled(t)
        val called = Tales.title(t, content)?.let(::name)?.ifEmpty { title } ?: title
        return json("name" to title, "kind" to t.kind.wire, "label" to tr(t.kind.label), "more" to t.kind.more, "stretch" to t.kind.stretch, "how" to tr(Tales.how(t.kind)), "ways" to Tales.ways(t.kind).data { face(you(it)) }, "over" to t.over, "goesOn" to Tales.goesOn(t, stories), "done" to Tales.done(t, stories), "step" to (next?.name ?: ""), "next" to (next?.let { tr(Tales.label(t.kind, it)) } ?: ""),
            "parts" to t.parts.mapIndexed { i, p -> json("n" to i + 1, "ask" to (if (t.kind.stretch) gist(Tales.question(t, i)) else ""), "told" to p.told, "whole" to (p.told && (i < at || next == null)), "when" to ago(p.day), "note" to p.note, "story" to held[p.story]?.data(), "clear" to p.clear, "mine" to Tales.mine(t, i, store.told.values)?.let { short(it) }) }.toTypedArray(),
            "stopped" to t.stopped, "before" to Tales.before(t, stories)?.let { held[it.id]?.data() }, "prompt" to prompt?.let { you(it.line).data() }, "round" to Tales.round(t), "help" to Tales.help(t.kind).data(), "retell" to Tales.retell(t.kind).data(),
            "called" to if (t.parts.size > 1) "$called · ${t.parts.size}" else called, "most" to Tales.LETTERS, "turns" to if (t.kind == TaleKind.TURNS) turns(t) else null)
    }
    /** A story made up by turns: what was said, whose turn it is, and something to help them on. */
    private fun turns(t: Tale): dynamic { val first = ByTurns.opening(t)?.let(::you)
        return json("first" to first?.data(), "all" to t.part.turns.mapIndexed { i, w -> json("mine" to ByTurns.mine(t, i), "words" to w) }.toTypedArray(), "mine" to ByTurns.mine(t), "full" to (t.part.turns.size >= ByTurns.MOST), "canEnd" to ByTurns.canEnd(t.part), "least" to ByTurns.LEAST,
            "cues" to ByTurns.cues(t.part, first?.let(::name).orEmpty()).toTypedArray(), "hint" to { more: Int -> ByTurns.hint(t, more).let { (way, ask) -> arrayOf(way.data(), ask.data()) } })
    }
    fun turnSaid(id: String, words: String) = store.part(id) { ByTurns.said(it, words) }
    fun turnUndo(id: String) = store.part(id) { ByTurns.undo(it) }
    fun taleNote(id: String, note: String) = store.part(id) { it.copy(note = note.trim().take(Tales.LETTERS)) }
    fun taleTold(id: String) = store.part(id) { it.copy(told = true, day = if (it.told) it.day else store.day()) }
    /** The helper has told it too, as [recording], or without one if that is "". */
    fun taleKept(id: String, recording: String) = store.part(id) { if (recording.isEmpty()) it.copy(clear = true) else it.copy(story = recording, clear = false) }
    fun taleClear(id: String) { store.tales[id]?.part?.story?.takeIf { it in held }?.let { store.finish("clip:$it") }; store.part(id) { it.copy(clear = true) } }
    fun taleOn(id: String) { store.tales[id]?.let { if (Tales.goesOn(it, stories)) store.tale(Tales.goOn(it)) } }
    fun taleOver(id: String, over: Boolean) { store.tales[id]?.let { store.tale(it.copy(over = over)) } }
    fun untale(id: String) { store.untale(id); passed().forget("tale:$id") }

    // ---- The same story for one person after another.
    private fun tellable() = PassOn.all(store, stories.filter { held[it.id]?.apart != true }, passed())
    private fun called(t: Tellable) = if (t.theirs && t.open) t.going.name else t.tale?.let(::titled) ?: t.story!!.toClip().title
    private fun Tellable.row(): dynamic = json("key" to key, "name" to called(this), "enough" to (people >= PassOn.PEOPLE), "sub" to
        if (private) tr("Private") else if (undecided) tr("May you pass this on?") else if (people == 0) tr("Not told yet") else tr("People who've heard it: %d", people) + (last?.let { " · " + ago(it) } ?: ""))
    fun passOn(): dynamic { val all = tellable(); val due = PassOn.due(all, store.day()).firstOrNull(); val rest = all - setOfNotNull(due)
        return json("due" to due?.row(), "mine" to rest.filter { !it.theirs }.data { it.row() }, "theirs" to rest.filter { it.theirs }.data { it.row() }, "most" to Tales.LETTERS) }
    /** Whether Today may suggest something. If so, [passToday] says what, or null, once the recordings are known. */
    fun passTime() = PassOn.time(store) && (store.tales.isNotEmpty() || passed().all.isNotEmpty())
    fun passToday(): dynamic = PassOn.today(tellable(), store)?.row()
    fun passLater() = store.pass(PassOn.PAGE)
    fun passOne(key: String): dynamic = tellable().find { it.key == key }?.let { t ->
        json("key" to key, "name" to called(t), "private" to t.private, "undecided" to t.undecided, "theirs" to t.theirs, "enough" to (t.people >= PassOn.PEOPLE), "guided" to t.guided, "tale" to t.tale?.id,
            "begin" to you(if (t.theirs) PassOn.THEIRS else PassOn.MINE).data(), "after" to PassOn.AFTER.data(), "others" to PassOn.others(t, people(), passed()).take(6).toTypedArray(),
            "told" to t.going.told.withIndex().sortedByDescending { it.value.day }.data { (n, h) -> json("n" to n, "who" to h.who, "when" to ago(h.day)) }, "most" to Tales.LETTERS, "long" to Meeting.WHO)
    }
    private fun teller(key: String) = held[key.removePrefix("story:")]?.speaker.orEmpty()
    fun passNames(key: String, name: String) = PassOn.names(name, teller(key))
    fun passAllow(key: String, name: String) = passed().allow(key, name, teller(key))
    fun passClose(key: String) = passed().close(key)
    fun passReopen(key: String) = passed().reopen(key)
    fun passTold(key: String, who: String, daysAgo: Int) = PassOn.told(key, who, store.day() - daysAgo, passed(), store)
    fun passUntold(key: String, n: Int) = passed().untold(key, n)
    /** A recording was deleted, and what was decided about it goes too. */
    fun passForget(recording: String) { passed().forget(PassOn.key(recording)); store.unwork(recording) }

    // ---- Ten steps through one recording. All of it needs steps.txt, and [holds] first.
    private val near = { id: String -> id in held || shelf().clip(id) != null }
    private fun called(id: String) = held[id]?.title ?: shelf().clip(id)?.let { shelf().name(it) } ?: ""
    private fun long(id: String) = held[id]?.seconds ?: shelf().clip(id)?.seconds ?: 0f
    private fun stands(w: Worked) = if (w.over) tr("Finished") else listOfNotNull(if (w.long && w.step.parted) tr("Part %d of %d", w.part + 1, w.parts) else null, tr("Step %d of %d", w.step.n, TenStep.entries.size), if (TenSteps.rests(w, store.day())) tr("More tomorrow") else null).joinToString(" · ")
    private fun row(w: Worked): dynamic = json("id" to w.id, "name" to called(w.id), "sub" to stands(w), "done" to w.over)
    /** The recordings being gone through, those to choose from and those that are done. [ids] are the learner's own that are somebody talking. */
    fun steps(ids: Array<String>): dynamic { val help = TenSteps.help(TenStep.CHOOSE, set.alone); val (clips, hard) = shelf().near()
        return json("going" to TenSteps.going(store, near).data { row(it) }, "done" to TenSteps.done(store, near).data { row(it) }, "label" to tr(TenStep.CHOOSE.label), "todo" to help.todo.data { gist(it) }, "say" to help.say.data { mine(it).data() },
            "own" to ids.mapNotNull { held[it] }.filter { it.id !in store.worked && it.talk == null }.sortedByDescending { it.made }.data { json("id" to it.id, "name" to it.title, "sub" to listOf(clock(it.seconds), it.speaker).filter(String::isNotBlank).joinToString(" · ")) },
            "library" to TenSteps.offers(clips, store, hard).take(30).data { json("id" to it.id, "name" to shelf().name(it), "sub" to clock(it.seconds)) }) }
    fun stepsBegin(id: String) { if (near(id)) TenSteps.begin(id, long(id), store) }
    /** What the page of a recording offers: to begin, to go on, or "" for one that isn't worth ten steps. */
    fun stepsOffer(id: String): String = if (store.worked[id]?.over == false) "on" else if (id in held || long(id) >= TenSteps.LEAST && set.level >= 4) "begin" else ""
    /** One recording at the step it has reached, or null if it isn't being gone through or isn't here. */
    fun stepsOne(id: String): dynamic { val w = store.worked[id] ?: return null; if (!near(id)) return null
        val n = w.part.coerceAtMost(w.parts - 1); val clip = shelf().clip(id); val (from, to) = if (w.step.parted && !w.over) TenSteps.cuts(long(id), w.parts, clip?.segments.orEmpty())[n] else 0f to long(id)
        val help = TenSteps.help(w.step, w.alone); val told = { round: String -> TenSteps.last(store.told.values, round)?.let { short(it) } }; val d = row(w)
        d.private = id in held; d.seconds = long(id); d.step = w.step.wire; d.n = w.step.n; d.label = tr(w.step.label); d.alone = w.alone; d.over = w.over; d.rests = TenSteps.rests(w, store.day()); d.long = w.long; d.part = n; d.parts = w.parts; d.from = from; d.to = to
        // The part that was done last, to hear once more the same evening.
        if (w.part > 0) TenSteps.cuts(long(id), w.parts, clip?.segments.orEmpty())[w.part - 1].let { d.lastFrom = it.first; d.lastTo = it.second }
        d.passed = w.part; d.todo = help.todo.data { gist(it) }; d.say = help.say.data { mine(it).data() }; d.sum = w.sum; d.found = w.found; d.answer = w.answer.takeIf { it in held } ?: ""; d.most = Meeting.LETTERS; d.speaks = !set.listenOnly
        d.round = TenSteps.round(w); d.first = told(TenSteps.first(id)); d.end = told(TenSteps.end(id)); d.now = told(TenSteps.round(w)); d.partAsk = gist(TenSteps.PART_ASK); d.ask = TenSteps.REPLY_ASK.data()
        d.marks = TenSteps.here(w, w.step, from to to, n == w.parts - 1).data { it.shown() }; d.open = TenSteps.open(w); d.behind = Behind.key(id) in store.finished; d.life = w.life.filter { !it.done }.data { it.shown() }; d.progress = 100.0 * (w.reach.coerceAtMost(w.parts * 10 + 9) + 1) / (w.parts * 10 + 10)
        return d }
    private fun worked(id: String, f: (Worked) -> Worked) { store.worked[id]?.let { store.work(f(it)) } }
    fun stepsNext(id: String) = TenSteps.next(id, store)
    fun stepsBack(id: String) = TenSteps.back(id, store)
    fun stepsAlone(id: String, on: Boolean) = worked(id) { it.copy(alone = on) }
    fun stepsSum(id: String, text: String) = worked(id) { it.copy(sum = text.take(Meeting.LETTERS)) }
    fun stepsFound(id: String, text: String) = worked(id) { it.copy(found = text.take(Meeting.LETTERS)) }
    fun stepsAnswer(id: String, recording: String) = worked(id) { it.copy(answer = recording) }
    fun stepsMark(id: String, at: Double, note: String) = worked(id) { TenSteps.mark(it, it.step, at.toFloat(), note.take(200)) }
    private fun marked(id: String, n: Int, f: (Moment) -> Moment) = worked(id) { w -> w.marks(w.step).find { it.n == n }?.let { TenSteps.change(w, w.step, f(it)) } ?: w }
    fun stepsNote(id: String, n: Int, note: String) = marked(id, n) { it.copy(note = note.take(200)) }
    fun stepsTick(id: String, n: Int, on: Boolean) = marked(id, n) { it.copy(done = on) }
    fun stepsDrop(id: String, n: Int) = worked(id) { TenSteps.drop(it, it.step, n) }
    fun stepsForget(id: String) = store.unwork(id)
    /** The recording that the telling [id], or what is to be told for [round], is about, or "". */
    fun stepsOf(id: Int, round: String): String = TenSteps.of(store.told[id]?.round ?: round) ?: ""
    /** Whether Today may have one to go on with, before anything is fetched, and which that is. */
    fun stepsTime() = TenSteps.waiting(store) { true } != null
    fun stepsToday(): dynamic = TenSteps.waiting(store, near)?.let { row(it) }
    fun stepsLater(id: String) = store.pass(TenSteps.key(id))

    // ---- One story in the news, followed for several days. All of it needs news.txt.
    private fun row(s: NewsStory): dynamic = json("id" to s.id, "name" to s.name, "over" to s.over, "sub" to tr("Days so far: %d", s.days.size) + " · " + tr(if (s.over) "Finished" else if (News.rests(s, store.day())) "More tomorrow" else News.plan(s.days.size).label))
    private fun row(s: NewsSource): dynamic = json("id" to s.id, "url" to s.url, "name" to gist(s.name), "how" to tr(if (s.urdu) "In Urdu" else "In Hindi") + " · " + tr(s.how), "about" to gist(s.about))
    fun news(): dynamic = json("stories" to News.order(store.news.values, store.day()).data { row(it) }, "topics" to News.topics.data { json("id" to it.id, "label" to gist(it.label)) },
        "sources" to News.shelves(set).flatMap { it.second }.data { row(it) }, "checked" to News.CHECKED, "most" to Tales.LETTERS)
    /** Begins to follow a story and gives its id, or "" without a name. */
    fun newsNew(name: String, topic: String, now: Double): String = News.new(name, topic, now.toLong(), store.news.values)?.also { store.news(it) }?.id ?: ""
    fun newsOne(id: String): dynamic = store.news[id]?.let { s -> val d = row(s); val day = News.plan(s.days.size)
        d.rests = News.rests(s, store.day()); d.long = if (News.enough(s)) s.days.size else 0; d.day = tr("Day %d", s.days.size + 1) + ": " + tr(day.label); d.tasks = News.tasks(day).data { json("todo" to gist(it.todo), "say" to it.say.data()) }
        d.sources = News.suggest(s, set).data { row(it) }; d.checked = News.CHECKED; d.most = Meeting.LETTERS
        d.words = News.topic(s.topic)?.words.orEmpty().data { w -> json("side" to (w.side?.let { tr(if (it == "ur") "Mostly in Urdu news" else "Mostly in Hindi news") } ?: ""), "line" to w.line.data()) }
        d.days = s.days.withIndex().reversed().data { (i, f) -> json("when" to listOfNotNull(tr("Day %d", i + 1), ago(f.day), News.sources.find { it.id == f.source }?.let { gist(it.name) }).joinToString(" · "), "note" to f.note) }; d }
    fun newsFollow(id: String, source: String, note: String) = News.follow(store, id, source, note)
    fun newsOver(id: String, over: Boolean) { store.news[id]?.let { store.news(it.copy(over = over)) } }
    fun newsTalk(id: String, now: Double): String = store.news[id]?.let { News.talk(it, store, now.toLong()) }?.id ?: ""
    fun unfollow(id: String) = store.unfollow(id)

    // ---- Lists of how life is divided up. Their ids are too long for a number here, so they go as texts.
    private fun life(id: String) = id.toLongOrNull()?.let { store.lifeLists[it] }
    private fun change(id: String, f: (LifeList) -> LifeList) { life(id)?.let { store.lifeList(f(it)) } }
    private fun marks(l: LifeList) = ListStep.entries.data { json("label" to tr(it.title), "on" to l.did(it)) }
    private fun heardIn(story: String, at: Float): dynamic = held[story]?.let { r -> val (from, to) = LifeLists.span(LifeList(0, "", "", story = story, at = at), if (r.seconds > 0) r.seconds else Float.MAX_VALUE); json("story" to r.data(), "from" to from, "to" to to) }
    fun lifeTies(): Array<Any?> = LifeLists.ties.data { json("id" to it.id, "label" to tr(it.label), "example" to tr(it.example)) }
    fun lifeLists(): Array<Any?> = LifeLists.order(store.lifeLists.values).data { json("id" to "${it.id}", "title" to it.title, "sub" to tr("On the list: %d", it.items.size) + " · " + tr("People asked: %d", it.people), "steps" to marks(it)) }
    /** What [arg] says was heard, to begin a list from, or null. */
    fun lifeHeard(arg: String): dynamic = LifeLists.source(arg, store.lives)?.let { json("about" to it.about, "heard" to heardIn(it.story, it.at)) }
    fun lifeHere(recording: String, at: Double) = LifeLists.heard(recording, at.toFloat())
    fun lifeLine(key: String) = LifeLists.line(key)
    val lifeMost get() = LifeLists.LETTERS
    fun lifeBegin(about: String, tie: String, now: Double, heard: String): String? = LifeLists.begin(about, tie, now.toLong(), store.lifeLists.values, LifeLists.source(heard, store.lives))?.let { store.lifeList(it); "${it.id}" }
    /** One list, as person [by] is being asked about it. */
    fun lifeList(id: String, by: Int): dynamic = life(id)?.let { l -> val who = by.coerceIn(0, l.asked.size)
        json("title" to l.title, "about" to l.about, "steps" to marks(l), "next" to l.next?.let { tr(it.title) }, "tie" to l.tie, "heard" to heardIn(l.story, l.at), "ordered" to LifeLists.ordered(l), "who" to who,
            "items" to l.items.data { json("text" to it.text, "by" to l.asked.getOrNull(it.by - 1)) }, "people" to (listOf(tr("Whoever brought it up")) + l.asked).toTypedArray(), "more" to LifeLists.more(l, who).data { it.data() },
            "naming" to (l.did(ListStep.MORE) || l.did(ListStep.NAME)), "name" to LifeLists.name.data { it.data() }, "names" to l.names.sorted().toTypedArray(), "nameless" to l.nameless, "differ" to LifeLists.differ.data { it.data() })
    }
    fun lifeTie(id: String, tie: String) = change(id) { it.copy(tie = tie) }
    fun lifeAdd(id: String, text: String, by: Int) = change(id) { it.add(text, by) }
    fun lifeDrop(id: String, n: Int) = change(id) { it.drop(n) }
    fun lifeEarlier(id: String, n: Int) = change(id) { it.earlier(n) }
    /** Somebody else is being asked. Gives which of them it is. */
    fun lifeAsk(id: String, who: String): Int { change(id) { it.ask(who) }; return life(id)?.asked?.size ?: 0 }
    fun lifeUnask(id: String, by: Int) = change(id) { it.unask(by) }
    fun lifeName(id: String, text: String) = change(id) { it.name(text) }
    fun lifeChoose(id: String, name: String) = change(id) { it.choose(name) }
    fun lifeUnname(id: String, name: String) = change(id) { it.unname(name) }
    fun lifeNameless(id: String, on: Boolean) = change(id) { it.copy(nameless = on) }
    fun lifeDelete(id: String) { id.toLongOrNull()?.let(store::unlistLife) }
    // ---- "Look closely, then talk it over": what the learner noted somewhere, and what people said it meant. Only [sightToday] does without noticing.txt.
    fun sights(): dynamic = json("most" to Meeting.WHO, "places" to Noticing.places.map(::gist).toTypedArray(), "all" to noted().all.data { json("id" to it.id, "place" to it.place, "sub" to ago(it.day) + " · " + if (it.asked.isEmpty()) tr("Nobody asked yet") else tr("People asked: %d", it.people)) })
    /** Gives its number, or 0 if [place] says nothing. */
    fun sightBegin(place: String): Int = noted().begin(place, store.day())?.id ?: 0
    private fun sound(s: Sight, n: SightNote): dynamic = json("file" to n.what, "day" to s.day.toDouble(), "seconds" to n.seconds)
    private fun SightNote.data(s: Sight): dynamic = json("n" to n, "sort" to sort.wire, "what" to what, "sound" to (if (sort == NoteSort.VOICE) sound(s, this) else null))
    fun sight(id: Int): dynamic { val s = noted().of(id) ?: return null
        return json("place" to s.place, "day" to s.day.toDouble(), "seen" to s.seen, "people" to s.people, "between" to s.between, "next" to Noticing.next(s)?.let { tr(it) }, "most" to Meeting.LETTERS, "notes" to s.notes.data { it.data(s) },
            "room" to json(*NoteSort.entries.map { it.wire to Noticing.room(s, it) }.toTypedArray()), "asked" to s.asked.withIndex().toList().data { (n, a) -> json("at" to n, "who" to a.who, "when" to ago(a.day), "story" to a.story) }, "others" to Noticing.others(s, noted(), people()).filter { it.length <= 40 }.take(6).toTypedArray(),
            "watch" to Noticing.watch.data { it.data() }, "begin" to mine(Noticing.begin).data(), "describe" to Noticing.describe.data { it.data() }, "ask" to Noticing.ask.data(), "more" to Noticing.more.data { it.data() }, "compare" to Noticing.compare(content).data { it.data() }) }
    fun sightSeconds() = Noticing.SECONDS
    /** What the sound of the next note is called. */
    fun sightSound(id: Int): String = Noticing.sound(id, noted().next(id))
    /** Adds a note. A drawing comes as the page has it. False if there is nothing in it or no room. */
    fun sightNote(id: Int, sort: String, what: String, seconds: Double): Boolean { val kind = NoteSort.entries.find { it.wire == sort } ?: return false
        return noted().note(id, kind, if (kind == NoteSort.DRAWING) SketchData.decode(what)?.takeIf { it.strokes.isNotEmpty() }?.let(SketchData::encode).orEmpty() else what, seconds.toFloat()) != null }
    fun sightDrop(id: Int, n: Int): dynamic { val s = noted().of(id) ?: return null; return noted().drop(id, n)?.data(s) }
    /** Forgets it all. Gives its notes, for their sounds and photos to go too. */
    fun sightForget(id: Int): Array<Any?> = noted().forget(id)?.let { s -> s.notes.data { it.data(s) } } ?: emptyArray()
    fun sightAsked(id: Int, who: String, story: String): Boolean = Noticing.explained(id, who, story, noted(), store)
    fun sightUnasked(id: Int, at: Int) = noted().unexplained(id, at)
    fun sightCompare(id: Int, text: String) = noted().compare(id, text)
    fun sightToday(): dynamic = Noticing.today(noted().all, store)?.let { json("id" to it.id, "place" to it.place, "next" to tr(Noticing.next(it)!!), "sub" to tr(if (it.asked.isEmpty()) "You noted what you saw. Now find out what it meant." else "Someone else may see it differently.")) }
    fun sightLater() = store.pass(Noticing.PAGE)

    // ---- What was really going on in a recording, and what is kept to ask a friend. The questions need behind.txt. A recording that isn't this browser's own is named by the page.
    private fun known(id: String) = id in clips || id in held
    private fun secondsOf(id: String) = held[id]?.seconds ?: clips[id]?.seconds ?: 0f
    private fun kindOf(id: String) = clips[id]?.let(Behind::kind) ?: if (id in held) BehindKind.STORY else Behind.kind(id)
    private fun kinds() = BehindKind.entries.data { json("id" to it.wire, "label" to tr(it.label), "sub" to tr(it.sub), "key" to it.wire) }
    private fun row(a: ToAsk): dynamic { val q = Behind.find(a.ask)
        return json("id" to a.id, "recording" to a.recording, "title" to if (a.recording.isNotEmpty()) held[a.recording]?.title.orEmpty() else a.note.takeIf { a.ask.isNotEmpty() && it.isNotBlank() } ?: tr("Something you heard elsewhere"), "here" to known(a.recording), "own" to (a.recording in held),
            "line" to q?.line?.data(), "about" to (q?.let { gist(it.line) } ?: a.note.ifBlank { if (a.placed) tr("Something they said at %s", clock(a.at)) else tr("Something they mentioned") }),
            "clear" to a.clear, "how" to tr(if (a.clear) "Clear now" else if (a.said.isEmpty()) "Nobody has explained it yet" else "Somebody has explained it")) }
    /** Whether a recording's page should lead here. */
    fun behindHere() = set.effectivePhase >= Behind.FROM
    /** Recordings heard lately, the kinds for what was heard elsewhere, and how many things wait for a friend. */
    fun behind(): dynamic = json("recent" to Behind.recent(store.finished) { known(it) && held[it]?.apart != true }.data { json("id" to it, "title" to held[it]?.title.orEmpty(), "sub" to tr(kindOf(it)!!.label) + " · " + clock(secondsOf(it)), "done" to (Behind.key(it) in store.finished)) },
        "kinds" to kinds(), "any" to store.toAsk.isNotEmpty(), "open" to store.toAsk.values.count { !it.clear })
    /** What there is to talk over about [of], a recording's id or a kind's, or null if there is no such thing. */
    fun behindOf(of: String): dynamic = kindOf(of)?.let { k -> json("kind" to k.wire, "kinds" to kinds(), "elsewhere" to !known(of), "own" to (of in held), "title" to held[of]?.title.orEmpty(), "seconds" to secondsOf(of), "most" to Meeting.WHO, "long" to Behind.LETTERS) }
    /** The questions of a [kind], side by side. */
    fun behindAsks(kind: String): Array<Any?> = Behind.kind(kind)?.let { k -> BehindSide.entries.data { s -> json("label" to tr(s.label), "asks" to Behind.asks(k, s).data { json("id" to it.id, "line" to it.line.data()) }) } } ?: emptyArray()
    /** The number under which a question is kept already, or 0. */
    fun askKept(recording: String, ask: String, note: String) = Behind.kept(store.toAsk.values, recording, ask, note)?.id ?: 0
    fun askKeep(recording: String, ask: String, note: String, at: Double) = Behind.keep(store, recording, ask, note, at.toFloat()) != null
    fun askCount(recording: String) = store.toAsk.values.count { it.recording == recording && !it.clear }
    fun unask(id: Int) = store.unask(id)
    fun behindDone(of: String) = store.finish(Behind.key(of))
    fun toAsk(): Array<Any?> = Behind.order(store.toAsk.values).data { row(it) }
    fun askOne(id: Int): dynamic = store.toAsk[id]?.let { a -> val d = row(a); val long = secondsOf(a.recording); d.note = a.note; d.placed = a.placed; d.seconds = long; d.from = if (a.placed) a.from else 0f; d.to = if (a.placed) a.to(long) else long
        d.asking = Behind.asking.data { it.data() }; d.said = a.said.data { json("when" to ago(it.day), "text" to it.text) }; d.most = Behind.LETTERS; d }
    fun askNote(id: Int, note: String) = Behind.note(store, id, note)
    fun askTold(id: Int, text: String) = Behind.told(store, id, text)
    fun askClear(id: Int, clear: Boolean) = Behind.clear(store, id, clear)
    fun askLater(id: Int) = Behind.later(store, id)
    /** Whether something comes up today, which needs no texts. */
    fun askDue() = Behind.today(store) != null
    fun askToday(): dynamic = Behind.today(store)?.let { row(it) }

    // ---- Everyday events, and the lists a pair keeps to choose from.
    private fun row(l: OnList): dynamic = json("id" to l.id, "name" to called(l.guide.line), "told" to l.told, "begun" to l.begun, "list" to tr(l.kind.label), "step" to (l.next ?: l.kind.first).name, "next" to tr(Shared.next(l, store.event(l.id))),
        "marks" to listOf("Recorded" to l.recorded, "Cleared up" to l.cleared, "Told back" to l.told).data { (label, done) -> json("label" to tr(label), "done" to done, "said" to tr(label) + ": " + tr(if (done) "Done" else "Not yet")) })
    private fun called(l: Line) = if (Lists.plain(l)) l.en else gist(l)
    private fun listed() = Lists.all(content, store, stories)
    fun lists(): dynamic { val all = listed(); val next = Lists.next(all, store.chosen)
        return json("next" to next.firstOrNull()?.let(::row), "others" to (next.size > 1), "kinds" to ListKind.entries.data { k -> val here = all.filter { it.kind == k }
            json("id" to k.wire, "label" to tr(k.label), "sub" to if (here.isEmpty()) tr(k.sub) else tr("On the list: %d", here.size) + " · " + tr("Told back: %d", here.count { it.told }), "pic" to k.picture) }) }
    /** Offers another thing than the one that is next. */
    fun other() { val all = listed(); val now = Lists.next(all, store.chosen).firstOrNull() ?: return; val order = Lists.next(all, ""); store.choose(order[(order.indexOfFirst { it.id == now.id } + 1) % order.size].id) }
    fun choose(id: String) = store.choose(id)
    fun list(id: String): dynamic = ListKind.entries.find { it.wire == id }?.let { k -> val all = listed()
        json("label" to tr(k.label), "sub" to tr(k.sub), "hint" to tr(k.hint), "most" to Lists.LETTERS, "events" to (k == ListKind.EVENTS), "known" to (k == ListKind.PLACES || k == ListKind.THINGS), "next" to (Lists.next(all, store.chosen).firstOrNull()?.id ?: ""), "all" to all.filter { it.kind == k }.sortedBy { it.told }.data { row(it) },
            "plots" to (k == ListKind.PLOTS), "fit" to if (k == ListKind.PLOTS) KnownPlots.suggested(store, store.ideas.values)?.let { json("id" to Lists.plot(it.id, 0).id, "name" to gist(it.title), "reason" to tr(it.reason), "band" to it.band, "down" to it.steppedDown) } else null,
            "offers" to Lists.offers(k, content, store.ideas.values).data { (label, l) -> json("label" to tr(label), "all" to l.data { (i, title) -> json("id" to i.id, "name" to gist(title)) }) }) }
    fun listAdd(kind: String, text: String, now: Double) { val k = ListKind.entries.find { it.wire == kind } ?: return
        Lists.idea(k, text, now.toLong(), store.ideas.values)?.let { i -> store.list(i); if (k == ListKind.EVENTS) store.event(i.id) { it.copy(lived = true) } } }
    /** Puts one of the app's own on the list of [kind], by the id it was offered under. */
    fun listOffer(kind: String, id: String, now: Double) { val k = ListKind.entries.find { it.wire == kind } ?: return; Lists.offers(k, content, store.ideas.values).firstNotNullOfOrNull { (_, l) -> l.find { it.first.id == id } }?.let { store.list(it.first.copy(at = now.toLong())) } }
    /** Takes [id] off its list. Gives the names of its photos, for those to go too. */
    fun unlist(id: String): Array<String> { store.unlist(id); return pictures().forget(id).toTypedArray() }

    // ---- "Remember when we…": days the two shared, and their photos. It needs shared.txt.
    fun days(): dynamic { val all = Shared.days(listed(), store); val had = all.mapTo(HashSet()) { called(it.guide.line) }
        return json("hint" to tr(ListKind.DAYS.hint), "most" to Lists.LETTERS, "all" to all.data(::row), "ideas" to Shared.ideas.map(::gist).filter { it !in had }.toTypedArray(),
            "old" to content.interviews.find { it.id == "old_photo" }?.let { json("id" to it.id, "name" to gist(it.line), "done" to (Events.key(it.id) in store.finished)) }, "lost" to lost().sumOf { pictures().of(it).size }) }
    /** Puts a day on the list. Gives its id, or nothing if it's there already. */
    fun dayAdd(text: String, now: Double): String = Lists.idea(ListKind.DAYS, text, now.toLong(), store.ideas.values)?.also(store::list)?.id.orEmpty()
    private fun lost() = pictures().lost(store.ideas.keys)
    fun photosLost(): Array<String> = lost().flatMap { pictures().forget(it) }.toTypedArray()
    fun photosOf(id: String): Array<String> = pictures().of(id).toTypedArray()
    fun photoRoom(id: String): Int = pictures().room(id)
    fun photoMost(): Int = Shared.PHOTOS
    fun photoName(id: String): String = Shared.name(id)
    /** Gives those there was no room for. */
    fun photoAdd(id: String, names: Array<String>): Array<String> = pictures().add(id, names.toList()).toTypedArray()
    fun photoMove(id: String, n: Int, to: Int) = pictures().move(id, n, to)
    fun photoDrop(id: String, name: String) = pictures().drop(id, name)
    /** The [names] with the second each was come to, as a recording keeps them. */
    fun photosShown(names: Array<String>, turns: Array<Double>): Array<Any?> = Shared.shown(names.toList(), turns.map { it.toFloat() }).data { json("photo" to it.photo, "at" to it.at) }
    /** Which photo is talked about [at] this second, by when each was come to. With [piece], which one the piece that begins there is about. */
    fun photoAt(times: Array<Double>, at: Double, piece: Boolean = false): Int = times.map { Shown("", it.toFloat()) }.let { Shared.at(it, if (piece) at.toFloat() + Events.SHORT else at.toFloat()) }


    fun events(): Array<Any?> = EventArea.entries.data { a -> json("label" to tr(a.label), "all" to Events.all(content).filter { it.area == a }.sortedBy { g -> store.event(g.id).let { if (it.done > 0 && Events.key(g.id) !in store.finished) 0 else if (it.lived) 1 else 2 } }.data { g ->
        val run = store.event(g.id); val next = Events.next(g.id, store, stories)
        json("id" to g.id, "name" to gist(g.line), "lived" to run.lived, "done" to (Events.key(g.id) in store.finished), "sub" to if (run.done > 0 && next != null) tr("Next: %s", tr(next.label)) else if (run.lived) tr("You've done this yourself") else "") }) }
    /** Every place and thing the pair may both know, by where it's found, and the two lists for more of them. */
    fun known(): dynamic = json("spots" to FamiliarSpot.entries.data { p -> json("label" to tr(p.label), "all" to Familiar.at(p, content, store).data { g ->
        val run = store.event(g.id); val next = Events.next(g.id, store, stories)
        json("id" to g.id, "name" to gist(g.line), "pic" to g.picture, "done" to (Events.key(g.id) in store.finished), "sub" to if (run.done > 0 && next != null) tr("Next: %s", tr(Lists.step(g.list!!, next).label)) else if (run.lived) tr(Familiar.lived(g.list!!)) else "") }) },
        "lists" to listOf(ListKind.PLACES, ListKind.THINGS).data { json("id" to it.wire, "label" to tr(it.hint)) })
    fun event(id: String): dynamic {
        val g = Lists.guide(id, store, content) ?: return null; val run = store.event(id); val next = Events.next(id, store, stories); val there = run.story in held; val kind = g.list ?: ListKind.EVENTS; val words = Lists.words(kind); val day = Shared.day(g); val before = day && !Shared.over(run)
        return json("name" to called(g.line), "own" to Lists.plain(g.line), "before" to before, "speak" to !set.listenOnly, "photos" to (if (day) pictures().of(id) else emptyList()).toTypedArray(),
            "during" to (if (day) Shared.during else emptyList()).data { it.data() }, "asks" to (if (day) Shared.asks else emptyList()).data { it.data() }, "line" to g.line.data(), "list" to (g.list?.wire ?: ""), "play" to Lists.cards(store.ideas[id]), "events" to (kind == ListKind.EVENTS), "known" to (g.spot != null), "livedLabel" to tr(if (g.spot != null) Familiar.lived(kind) else "I've done this myself"),
            "notYet" to tr(if (g.spot != null) Familiar.notYet(kind) else "It's much easier to follow when you've been through it. If you haven't yet, go and do it first, or choose another."), "map" to if (kind == ListKind.PLACES) Sketches.PLACE else "", "doings" to (if (g.kind == InterviewKind.THING) g.probes else emptyList()).data { it.data() },
            "says" to json("put" to tr(words.put), "next" to tr(words.next), "fewest" to tr(words.fewest, Events.FEWEST), "gaps" to tr(words.gaps), "missing" to tr(words.missing), "here" to tr(words.here), "record" to tr(words.record)), "lived" to run.lived,
            "there" to there, "story" to held[run.story]?.data(), "next" to (next?.name ?: ""), "nextLabel" to (next?.let { tr(Lists.step(kind, it).label) } ?: ""), "shelved" to (there && (next == null || next > EventStep.CLEAR)),
            "steps" to EventStep.entries.filter { it >= kind.first }.data { st -> val over = st.ordinal < (next?.ordinal ?: EventStep.entries.size); val empty = !there && (st == EventStep.CLEAR || st == EventStep.WORDS)
                json("id" to st.name, "n" to st.ordinal - kind.first.ordinal + (if (day) 2 else 1), "label" to tr(Lists.step(kind, st).label), "sub" to tr(Lists.step(kind, st).sub), "over" to (over && !empty), "open" to (!before && (st == next || over && !empty))) },
            "ask" to Events.ask(g).data(), "cues" to run.cues.toTypedArray(), "enough" to (run.cues.size >= Events.FEWEST), "full" to (run.cues.size >= Events.MOST), "fewest" to Events.FEWEST, "most" to Events.LETTERS, "between" to Lists.between(g).data { it.data() },
            "whole" to Lists.whole(kind).data(), "called" to name(g.line), "words" to run.words.toTypedArray(), "round" to Events.round(id),
            "plot" to (kind == ListKind.PLOTS), "clearPace" to run.clearPace)
    }
    /** The new words from the recording of an event, or of a round someone acted out. */
    fun newWords(id: String): dynamic = store.event(id).words.let { json("all" to it.toTypedArray(), "room" to (it.size < Events.WORDS), "most" to Events.LETTERS, "explain" to Events.EXPLAIN.data()) }
    fun unclear(): Array<Any?> = Events.UNCLEAR.data { it.data() }
    fun lived(id: String, on: Boolean) = store.event(id) { it.copy(lived = on) }
    fun cue(id: String, at: Int, text: String) = store.event(id) { it.copy(cues = Events.put(it.cues, at, text)) }
    fun uncue(id: String, at: Int) = store.event(id) { it.copy(cues = it.cues.filterIndexed { n, _ -> n != at }) }
    fun newWord(id: String, text: String) = store.event(id) { it.copy(words = Events.word(it.words, text)) }
    fun unword(id: String, word: String) = store.event(id) { it.copy(words = it.words - word) }
    fun clearPace(id: String, pace: Int) = store.event(id) { it.copy(clearPace = pace.coerceIn(0, Events.CLEAR_OVER_30)) }
    fun eventOver(id: String, step: String) { val st = EventStep.valueOf(step); if (st == EventStep.CLEAR) store.event(id).story.takeIf { it in held }?.let { store.finish("clip:$it") }; store.event(id) { it.copy(done = maxOf(it.done, st.ordinal + 1)) } }
    /** A new recording has to be cleared up from the start. */
    fun eventKept(id: String, recording: String) = store.event(id) { it.copy(story = recording, done = EventStep.RECORD.ordinal + 1) }
    /** The pieces of a recording, from when each step after the first began. */
    fun pieces(starts: Array<Double>, seconds: Double): Array<Any?> = Events.pieces(starts.map { it.toFloat() }, seconds.toFloat()).data { json("from" to it.start, "to" to it.end) }

    // ---- "Be me for a while": the helper plays the learner first, and then they swap.
    private fun played(id: String) = Weeks.play(id, store, content)
    private fun label(st: EventStep) = tr(if (st == EventStep.RECORD) "Act it out" else st.label)
    /** Every situation, with what the pair is in the middle of first. Call it once the role-plays are loaded. */
    fun swaps(): Array<Any?> = content.rolePlays.map { p -> val done = Swaps.key(p) in store.finished; Triple(p, done, !done && (0 until RolePlay.TIMES).any { store.event(Swaps.id(p, it)).done > 0 }) }.sortedByDescending { it.third }.data { (p, done, begun) ->
        json("id" to p.id, "name" to gist(p.title), "pic" to p.picture, "done" to done, "sub" to (Swaps.round(p, store, stories)?.takeIf { begun }?.let { tr("Next: %s", tr(ROUNDS[it])) } ?: p.parts.joinToString(" · ") { gist(it.who) })) }
    /** One situation with its two rounds. `at` is the round they are at, or -1 when both are over, and `start` is where the cards of a round begin, for `web.roleStep`. */
    fun swap(id: String): dynamic {
        val p = played(id) ?: return null; val at = Swaps.round(p, store, stories)
        return json("name" to gist(p.title), "pic" to p.picture, "scene" to gist(p.scene), "called" to name(p.title), "whole" to Lists.whole(ListKind.SITUATIONS).data(), "at" to (at ?: -1), "rounds" to ROUNDS.withIndex().toList().data { (i, title) ->
            val key = Swaps.id(p, i); val run = store.event(key); val there = run.story in held; val next = Swaps.next(p, i, store, stories); val start = Swaps.start(i)
            json("n" to i, "id" to key, "label" to tr(title), "you" to gist(start.part(p, true).who), "helper" to gist(start.part(p, false).who), "ask" to Swaps.ASK[i].data(), "start" to start.text(), "done" to (next == null), "next" to (next?.name ?: ""), "nextLabel" to (next?.let(::label) ?: ""), "story" to held[run.story]?.data(),
                // What is done can be done again.
                "again" to Swaps.STEPS.filter { st -> (if (next == null) run.done > 0 else st < next) && (st == EventStep.RECORD || there) && (st != EventStep.WORDS || run.words.isNotEmpty()) }.data { json("id" to it.name, "label" to tr(if (it == EventStep.RECORD) "Act it out again" else it.label)) }) })
    }
    /** For the learner's own round, where what matters is what they couldn't say. */
    fun better(): Array<Any?> = Swaps.BETTER.data { it.data() }
    /** A round was acted out and kept as [recording], or not recorded if that is empty. */
    fun swapKept(id: String, round: Int, recording: String) { val p = played(id) ?: return; if (recording.isEmpty()) Swaps.unrecorded(p, round, store, stories) else Swaps.recorded(p, round, recording, store) }
    fun swapOver(id: String, round: Int, step: String) { val p = played(id) ?: return; val st = EventStep.valueOf(step)
        if (st == EventStep.CLEAR) store.event(Swaps.id(p, round)).story.takeIf { it in held }?.let { store.finish("clip:$it") }; Swaps.done(p, round, st, store, stories) }

    // ---- A few weeks on one situation. Each step is done in an activity from an earlier level.
    private fun called(p: WeeksPlan) = Weeks.title(p, content)?.let { if (p.text.isEmpty()) gist(it) else p.text }.orEmpty()
    private fun begun(p: WeeksPlan): String { store.weeks(p); if (store.sprint.gapNote.isNotEmpty()) store.saveSprint(store.sprint.copy(gapNote = "")); return p.id }
    /** What is under way, and what there is to choose. Call it, and all below, once weeks.txt and the everyday events are loaded. */
    fun weeks(): dynamic = json("plans" to Weeks.order(store).data { p -> json("id" to p.id, "name" to called(p), "sub" to (Weeks.next(p, store)?.let { tr("Next: %s", tr(it.title)) } ?: tr("You've been all the way through it."))) },
        "offers" to Weeks.offers(store).mapNotNull { p -> content.interviews.find { it.id == p.event }?.let { p to it } }.data { (p, e) -> json("id" to p.id, "name" to gist(e.line), "pic" to p.picture, "sub" to tr(Sprints.DOMAINS.first { it.id == p.domain }.title)) }, "most" to Lists.LETTERS)
    /** Begins a plan for one that the app has, or for what the learner wrote. Gives its id. */
    fun weeksBegin(id: String, now: Double) = Weeks.picks.find { it.id == id }?.let { begun(store.weeks[id] ?: Weeks.begin(it, now.toLong(), store.sprint.gapNote)) }
    fun weeksOwn(text: String, now: Double) = Weeks.begin(text, now.toLong(), store.weeks.values, store.sprint.gapNote)?.let(::begun)
    fun weeksPlan(id: String): dynamic = store.weeks[id]?.let { p -> val next = Weeks.next(p, store)
        json("name" to called(p), "note" to p.note, "most" to Weeks.LETTERS, "next" to next?.let { json("id" to it.name, "label" to tr(it.title)) }, "said" to (Weeks.last(store, id)?.id ?: 0),
            "steps" to WeeksStep.entries.data { json("id" to it.name, "label" to tr(it.title), "sub" to tr(it.sub), "done" to Weeks.did(p, it, store)) }) }
    /** Puts there what a step needs, and gives the address of its page. */
    fun weeksOpen(id: String, step: String, now: Double): String? = store.weeks[id]?.let { p -> val page = Weeks.open(p, WeeksStep.valueOf(step), store, called(p), now.toLong()); val arg = page.substringAfter(':')
        when (page.substringBefore(':')) { LifeLists.ONE -> "/lifelists?n=$arg"; Events.STEP -> "/events?n=$arg"; Swaps.ONE -> "/swaps?n=$arg"; else -> "/tell?q=${Weeks.round(arg)}" } }
    fun weeksNote(id: String, text: String) { store.weeks[id]?.let { store.weeks(it.copy(note = text.take(Weeks.LETTERS))) } }
    fun weeksDrop(id: String) = store.unweek(id)
    /** The plan that a telling belongs to, or null. */
    fun weeksOf(round: String) = Weeks.of(round)

    // ---- Stories and everyday situations a pair makes up from pictures.
    /** The helper's text for a button, in the script the learner reads, and what it means. */
    private fun Line.button(): dynamic = json("said" to name(this), "hi" to (name(this) == hi), "gist" to if (set.urduOnly) "" else en)
    /** What to do with the next story, or everyday situation if [strip], or the one [skip] places after it. */
    fun sitting(strip: Boolean, skip: Int): dynamic {
        val all = if (strip) Together.STRIPS.map { it.id } else Together.TALES.map { it.first }; val next = if (strip) Together.nextStrip(store.finished) else Together.nextTale(store.finished)
        return sat(if (strip) "strip:" + all[(all.indexOf(next) + skip).mod(all.size)] else all[(all.indexOf(next) + skip).mod(all.size)])
    }
    private fun sat(tale: String): dynamic {
        val strip = tale.startsWith("strip:"); val id = tale.removePrefix("strip:"); val book = content.books.find { it.id == tale }; val old = content.fables.find { it.id == tale }
        var now = if (strip) Together.situation(id, set.listenOnly) else Together.story(tale); val pages = now.pages; val steps = ArrayList<Any?>()
        while (true) { val s = now.step ?: break; steps.add(json("part" to s.part.name, "helper" to s.helper.data(), "learner" to s.learner.data(), "pages" to s.pages.toTypedArray(), "tip" to SittingSay.TIPS.getValue(s.part).data())); now = now.tap(true) }
        return json("tale" to tale, "strip" to strip, "title" to (if (strip) tr(Together.STRIPS.first { it.id == id }.title) else book?.let { tr(it.title) } ?: old?.let { tr(it.title) } ?: ""), "pages" to pages.toTypedArray(), "steps" to steps.toTypedArray(),
            // Where the pictures come from, to see afterwards how it tells the story.
            "from" to if (book != null) "/book/$id" else if (old != null) "/story/$id" else "", "word" to Together.ASK.data(), "thanks" to SittingSay.TOLD.data(), "most" to NewWords.MOST)
    }
    fun satDown(tale: String) = Together(emptyList(), tale = tale).keep(store, content.common)
    fun recap(): dynamic = SittingSay.RECAP.data()
    /** What the helper is told about recording the new words. */
    fun wordSays(): dynamic = NewWordSay.let { json("title" to it.TITLE.data(), "say" to it.SAY.data(), "record" to it.RECORD.button(), "again" to it.AGAIN.button(), "stop" to it.STOP.button(), "done" to it.DONE.data()) }
    /** Finding the new words again: [words] are the numbers and pages of those recorded, and [taps] what was chosen so far. */
    fun hunt(words: Array<dynamic>, seed: Int, taps: Array<String>): dynamic {
        val all = words.map { NewWord("", it.number as Int, WordMark(it.page as String)) }; val h = taps.fold(WordHunt.of(all, seed)) { x, t -> x.answer(t) }
        return json("number" to (h.word?.number ?: 0), "right" to (h.word?.let(h::right) ?: ""), "byPage" to h.byPage, "pages" to h.pages.toTypedArray(), "done" to h.done, "left" to h.left, "found" to h.found.size)
    }
    fun wordsHeard(ids: Array<String>) = ids.forEach { store.finish(NewWords.key(it)) }
    fun wordsKnown(ids: Array<String>) = ids.all { NewWords.key(it) in store.finished }
    fun heardAll(ids: Array<String>) = ids.all { "clip:$it" in store.finished }
    fun heardPast(id: String) = store.finish("clip:$id")
    // ---- A story the learner knows, told once more to a friend. The page says which recordings are stories.
    private fun fit(ids: Array<String>) = ids.toSet().let { all -> stories.filter { it.id in all } }
    private fun teller(s: PrivateStory): dynamic = json("id" to s.id, "title" to s.toClip().title, "sub" to listOf(s.speaker.trim(), clock(s.seconds)).filter { it.isNotEmpty() }.joinToString(" · "), "seconds" to s.seconds, "done" to ToFriend.done(s.id, store))
    fun friends(ids: Array<String>): dynamic = fit(ids).let { all -> json("both" to ToFriend.both(all, store).data { teller(it) }, "old" to ToFriend.old(all, store).data { teller(it) }) }
    /** One of them by its first telling, or null if that isn't here. */
    fun bothWays(id: String, ids: Array<String>): dynamic { val all = fit(ids); val first = all.find { it.id == id } ?: return null; val ur = !set.hindiFirst
        return json("first" to teller(first), "told" to ToFriend.tellings(all, id).data { teller(it) }, "choices" to ToFriend.choices(all, id).data { teller(it) }, "ask" to ToFriend.ASK.data(), "asks" to ToFriend.ASKS.data { it.data() },
            "called" to ToFriend.title(first.copy(script = if (ur) "ur" else "hi")), "message" to ToFriend.message(first, ur)) }
    fun bothDone(id: String) = store.finish(ToFriend.key(id))

    // ---- Stories that a guide drew and told. The drawings are in the browser's storage, with the learner's own.
    /** What there is to say about the story [id], and the learner's own last telling of it. */
    fun guideStory(id: String): dynamic = json("round" to GuideStories.key(id), "done" to GuideStories.done(id, store), "mine" to GuideStories.last(store.told.values, id)?.let { short(it) }, "speak" to !set.listenOnly, "help" to GuideStories.HELP.data())
    fun guideDraws(): dynamic = GuideStories.DRAW.data()
    /** It was told back face to face. */
    fun guideStoryTold(id: String) = store.finish(GuideStories.key(id))

    /** The story that [page] is from, for telling it in the past: its pages, the ways to tell it, and the learner's own last telling. */
    fun past(page: String): dynamic = json("title" to tr(RETOLD), "pages" to NewWords.pages(page).toTypedArray(), "round" to Retellings.prompt(page).id, "mine" to Retellings.last(store.told.values, page)?.let { short(it) }, "speak" to !set.listenOnly,
        "ways" to Way.entries.data { w -> json("id" to w.name, "label" to tr(w.label), "how" to RetoldSay.HOW.getValue(w).data(), "blind" to (w == Way.MEMORY), "slow" to (w == Way.DETAIL), "hint" to tr(when (w) {
            Way.DETAIL -> "You know what happens. Listen to how it's said now that it's over."
            Way.FLOW -> "The same story, faster. Let it run, and look at the pictures."
            Way.MEMORY -> "Your guide told this one without looking. Find each picture yourself as you listen."
        })) }, "says" to RetoldSay.let { json("title" to it.TITLE.data(), "past" to it.PAST.data(), "next" to it.NEXT.button(), "held" to it.HELD.data(), "on" to it.GO_ON.button(), "end" to it.END.button(), "done" to it.DONE.data()) })

    private companion object {
        val WEEK = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        /** Ways into an answer. */
        val ANSWER = listOf("hamaare yahaan to", "mere khayaal se", "ek baar yeh hua ki", "zyaada tar")
    }
}

private val ROUNDS = listOf("Your guide is you", "Now you're yourself")
