@file:OptIn(ExperimentalJsExport::class)
package app.guftagu

import app.guftagu.Reading.plain
import kotlin.js.json

private fun Line.data(): dynamic = json("ur" to ur, "hi" to hi, "ro" to ro, "en" to en)
private fun <T> List<T>.data(f: (T) -> Any?): Array<Any?> = map(f).toTypedArray()
/** The titles as a table again. The site sends them a column at a time, which packs a fifth smaller, and those in Urdu and Devanagari by themselves ([Web.names]). Until they are here the English ones stand in. */
private fun rows(table: String): String { val columns = table.split('\u000c').map { it.split('\n') }.let { if (it.size == 3) it + listOf(it[2], it[2]) else it }; return if (columns.size < 2) table else columns[0].indices.joinToString("\n") { i -> columns.joinToString("|") { it[i] } } }
/** One question about two sounds, and one sentence with its pictures, as the pages know them. */
internal fun PhonemeStep.data(line: (Line) -> dynamic): dynamic = json("kind" to kind.name, "first" to line(first), "second" to second?.let(line), "a" to line(pair.a), "b" to line(pair.b), "answer" to answerIndex, "key" to key)
internal fun SiRound.data(line: (Line) -> dynamic): dynamic = json("line" to line(promptLine), "target" to targetTileId, "choices" to choices.toTypedArray(), "answer" to answerIndex, "key" to key)
internal fun line(d: dynamic) = Line(d.ur as String, d.hi as String, d.ro as String, (d.en ?: "") as String)

/**
 * What the web version (web/) sees of the shared code: plain values in and out, and no rules of its own.
 * [read] gives a content file by name. [index] lists the packs' recordings without their text, one a line, as [lines] makes it; the text of each comes with [text] or [texts] once it's wanted.
 */
@JsExport
class Web(read: (String) -> String, index: String, private val labels: String, saved: String?, today: () -> Double, persist: (String) -> Unit) {
    private val folder = LanguageFolder(read)
    private val content = folder.content
    private val store = Store(saved, { today().toLong() }, persist)
    private var words = Words("")
    private var named = Labels(rows(labels))
    /** Every recording by its id, the app's own first. Those from packs have no lines until their text is here. */
    private val clips = LinkedHashMap<String, Clip>()
    private val pack = HashMap<String, String>(); private val bytes = HashMap<String, Int>(); private val own = content.clips.map { it.id }.toSet()
    private val searches = HashMap<String, Search>()

    init {
        content.clips.forEach { clips[it.id] = it }
        var at = ""; var title = ""; var hindi = false
        index.lineSequence().filter { it.isNotBlank() }.forEach { l ->
            val p = l.substring(1).split("|").map { it.trim() }
            when (l[0]) {
                '%' -> { at = p[0]; title = p[1]; hindi = p[2] == "hindi" }
                '=' -> bytes[p[0]] = p[1].toInt()
                // The question a recording's speaker was asked, which [rounds] goes by.
                '?' -> clips[p[0]]?.let { was -> clips[p[0]] = was.copy(ask = Line(p[1], "", "", "")).also { it.needed = was.needed } }
                // What a stretch was cut from, as in [Cuts].
                '<' -> clips[p[0]]?.let { was -> clips[p[0]] = was.copy(cutFrom = p[1]).also { it.needed = was.needed } }
                else -> { val c = Clip(p[0], 0, p[3], p[4], p[5], p[6].toFloat(), p.drop(7), emptyList(), emptyList(), emptyList(), file = "$at/${p[0]}.ogg", fromHindi = hindi)
                    clips[p[0]] = named.on(c).also { it.needed = p[1].substringBefore("/").toInt() }; p[1].split("/").let { if (it.size == 3) content.pace[p[0]] = Pace(it[1].toFloat(), it[2].toInt()) }; bytes[p[0]] = p[2].toInt(); pack[p[0]] = title }
            }
        }
        Cuts.link(clips.values).forEach { clips[it.id] = it }
    }

    // ---- What the learner has chosen, and the words on screen.
    private val set get() = store.settings
    private val tongue get() = Tongue(words, set.urduOnly, set.appInHi, set.hindiFirst)
    /** Takes in urdu.txt and optional natural hindi.txt overrides for No English and meanings. */
    fun tongues(file: String, hindi: String = "") { words = Words(file, hindi) }
    /** The names of recordings in Urdu and Devanagari, for those who read no English and for searching. */
    fun names(file: String) {
        named = Labels(rows(labels + '\u000c' + file)); searches.clear()
        for ((id, was) in clips.entries.toList()) if (id !in own) clips[id] = named.on(was).also { it.needed = was.needed }
    }
    /** Opens what [read] holds of the language's own folder, as the phone apps do: its screen words, which a language without a course has none of, and its word help. Urdu and Hindi's come later, through [tongues] and [book]. */
    fun opened() { words = folder.words; book = folder.dictionary.value }
    fun say(en: String, args: Array<Any>) = tongue.say(en, *args)
    fun settings(): dynamic = set.run { json("ur" to showUr, "hi" to showHi, "ro" to roman, "only" to urduOnly, "level" to level, "readsHi" to readsHi, "readsUr" to readsUr, "welcomed" to welcomed, "woman" to feminine,
        "phase" to effectivePhase, "speakPhase" to effectiveSpeakPhase, "listenOnly" to listenOnly, "spectrum" to effectiveSpectrum, "hindiFirst" to hindiFirst,
        "scenePics" to scenePics, "alone" to alone,
        "app" to if (!urduOnly) "en" else if (appInHi) "hi" else "ur") }
    /** [level] from 1 to 4. */
    fun level(level: Int) = store.update { it.copy(level = level) }
    /** Moves the five-stop Hindi–Urdu spectrum slider (0..4). */
    fun spectrum(stop: Int) = store.update { it.withSpectrum(stop) }
    /** Sets the learner's roadmap phase (1..6) and pins it. */
    fun phase(p: Int) = store.update { it.withPhase(p, pinned = true) }
    /** Turns ALG listening-only start on or off. */
    fun listenOnly(on: Boolean) = store.update { it.copy(listenOnly = on) }
    /** Whether they have nobody to practise with. */
    fun alone(on: Boolean) = store.update { it.copy(alone = on) }
    /** What stands in for a helper at the learner's level, and what shows they're through it. Needs alone.txt. */
    fun standIns(): dynamic = set.effectivePhase.let { n -> json("level" to n, "title" to say(Phase.of(n).title, emptyArray()), "end" to Alone.end(n)?.data(), "all" to Alone.standIns(n, set.listenOnly).data { json("to" to it.web, "name" to it.name, "why" to it.why.data()) }) }
    /** Turns optional scene illustrations on or off. */
    fun scenePics(on: Boolean) = store.update { it.copy(scenePics = on) }
    /** Scene illustration beats for a story, dialogue, or recording. */
    fun sceneArt(kind: String, id: String): Array<Any?> =
        content.sceneArt.forItem(kind, id).data { json("from" to it.from, "file" to if (it.isRemote) it.file else it.file.removePrefix("scenes/")) }
    /** Clip-specific or topic-fallback photo path/URL for a Real voices recording. */
    fun clipScene(id: String): String? =
        clips[id]?.let { content.sceneArt.forClip(it) }?.let { if (it.isRemote) it.file else it.file.removePrefix("scenes/") }
    /** What the learner reads is what they're shown; with neither script, roman. */
    fun reads(hi: Boolean, ur: Boolean, only: Boolean) = store.update { it.copy(readsHi = hi, readsUr = ur, showUr = ur, showHi = hi || only && !ur, showRo = !hi && !ur, urduOnly = only) }
    /** Shows a script or hides it. At least one stays. */
    fun show(script: String, on: Boolean) { val n = when (script) { "ur" -> set.copy(showUr = on); "hi" -> set.copy(showHi = on); else -> set.copy(showRo = on) }; if (n.showUr || n.showHi || n.roman) store.update { n } }
    /** No English and no roman anywhere. */
    fun only(on: Boolean) = store.update { it.copy(urduOnly = on, showHi = it.showHi || on && !it.showUr, showRo = it.showRo || !on && !it.showUr && !it.showHi) }
    /** Whether the learner speaks of themselves as a woman, for what they say in conversations. */
    fun woman(on: Boolean) = store.update { it.copy(feminine = on) }
    fun welcomed() = store.update { it.copy(welcomed = true) }

    // ---- Progress.
    fun export() = store.export()
    /** Replaces everything with a backup, the Android app's or this one's. Throws if it can't be read. */
    fun restore(json: String) = store.restore(json)
    fun merge(json: String) = store.merge(json)
    fun exportWordsCsv() = store.exportWordsCsv()
    fun streak() = store.streak()
    fun heard() = store.finished.keys.count { it.startsWith("clip:") }
    fun hasMemory() = store.memory.isNotEmpty()
    fun finish(id: String, felt: String?, right: Int, asked: Int, plays: Int) { val how = Felt.entries.find { it.name == felt }; if (how == Felt.EASY || how == Felt.RIGHT) clips[id]?.let { c -> Lexicon.followed(store, content.common, c.segments.map { it.line }, if (how == Felt.EASY) 0.4f else 0.2f) }; store.finish("clip:$id"); store.rate(id, how, right, asked, plays) }
    fun time(seconds: Int) = store.addTime(seconds)

    // ---- Stories and conversations.
    /** Takes in tales.txt, the longer stories. */
    fun tales(file: String) = content.tales(file)
    fun hasTales() = content.tales.isNotEmpty()
    fun hasStories() = content.stories.isNotEmpty()
    fun loadStories(file: String) = content.stories(file)
    fun hasBridge() = content.bridge.isNotEmpty()
    fun loadBridge(file: String) = content.bridge(file)
    fun hasSilentVideos() = content.silentVideos.isNotEmpty()
    fun loadSilentVideos(file: String) = content.silentVideos(file)
    fun hasLifePrompts() = content.lifePrompts.isNotEmpty()
    fun loadLifePrompts(file: String) = content.lifePrompts(file)
    fun hasInterviews() = content.interviews.isNotEmpty()
    fun loadInterviews(file: String) = content.interviews(file)
    fun hasRolePlays() = content.rolePlays.isNotEmpty()
    fun loadRolePlays(file: String) = content.rolePlays(file)
    /** Takes in a file of core/src/texts, which has what the helper sessions or the forms need. */
    fun hold(name: String, text: String) = holdText(name, text)
    fun holdsIt(name: String) = holdsText(name)
    fun hasRounds() = content.prompts.isNotEmpty()
    fun loadRounds(file: String) = content.prompts(file)
    fun hasPhrases() = content.decks.isNotEmpty()
    fun loadPhrases(file: String) = content.decks(file)
    fun hasTalks() = content.dialogues.isNotEmpty()
    fun loadTalks(file: String) = content.dialogues(file)
    fun hasLessons() = content.lessons.values.any { it.isNotEmpty() }
    fun loadLessons(deva: String, script: String) = content.lessons(deva, script)
    fun hasShows() = content.shows.isNotEmpty()
    fun loadShows(file: String) = content.shows(file)
    private fun card(kind: String, id: String, title: String, ur: String, sub: String, more: String = "", pic: String = picture("$kind:$id")): dynamic = json("kind" to kind, "id" to id, "title" to tongue.say(title),
        "ur" to if (set.showUr && !set.urduOnly) ur else "", "sub" to tongue.say(sub), "more" to more, "done" to ("$kind:$id" in store.finished), "pic" to pic)
    private fun picture(item: String) = item.substringAfter(':').let { id -> if (content.tales.any { "story:${it.id}" == item }) "cover-$id" else Art.of(item) }
    private fun card(s: Story) = card("story", s.id, s.title, s.ur, s.sub, if (s.credit == null && content.bridge.none { it.id == s.id }) "" else tongue.say("Sentences: %d", s.lines.size))
    private fun card(d: Dialogue) = card("talk", d.id, d.title, d.ur, d.sub)
    /** The app's own stories. */
    fun stories() = content.stories.data { card(it) }
    /** Phase 3A universally known bridge stories. */
    fun bridge() = content.bridge.data { card(it) }
    /** Phase 2C sketch-anchored life-story prompts. */
    fun lifePrompts(): Array<Any?> = content.lifePrompts.data { p ->
        json("id" to p.id, "mode" to p.mode.wire, "title" to tongue.say(p.title), "line" to p.line.data(), "cues" to p.cues.data { it.data() })
    }
    /** Phase 3A–4 structured interview, reminiscing, tour, and observation guides. Places and things have a page of their own; see `web.mine`. */
    fun interviews(): Array<Any?> = content.interviews.filter { it.spot == null }.data { g ->
        val title = if (!set.urduOnly) g.line.en else if (set.appInHi) g.line.hi else g.line.ur
        json("id" to g.id, "kind" to g.kind.wire, "kindLabel" to tongue.say(g.kind.label), "phase" to g.phase, "title" to title, "line" to g.line.data(), "done" to ("interview:${g.id}" in store.finished), "area" to (g.area?.wire ?: ""), "lived" to store.event(g.id).lived)
    }
    /** Where everyday events happen, which the list is divided by. */
    fun eventAreas(): Array<Any?> = EventArea.entries.data { json("id" to it.wire, "label" to it.label) }
    fun setLived(id: String, lived: Boolean) = store.event(id) { it.copy(lived = lived) }
    fun interview(id: String): dynamic = content.interviews.find { it.id == id && it.spot == null }?.let { g ->
        val title = if (!set.urduOnly) g.line.en else if (set.appInHi) g.line.hi else g.line.ur
        json(
            "id" to g.id,
            "kind" to g.kind.wire,
            "kindLabel" to tongue.say(g.kind.label),
            "phase" to g.phase,
            "title" to title,
            "line" to g.line.data(),
            "done" to ("interview:${g.id}" in store.finished),
            "questions" to g.questions.data { it.data() },
            "asks" to g.byAsk.data { (ask, lines) -> json("id" to ask.wire, "label" to ask.label, "sub" to ask.sub, "lines" to lines.data { it.data() }) },
            "before" to g.before.data { it.data() },
            "probes" to g.after.data { it.data() },
            "area" to (g.area?.wire ?: ""),
            "lived" to store.event(id).lived,
        )
    }
    fun interviewDone(id: String, note: String = "") {
        store.finish("interview:$id")
        if (note.isNotBlank()) {
            val nextId = (store.talks.keys.maxOrNull() ?: 0) + 1
            store.talked(Talk(nextId, store.day(), "interview:$id", note.trim(), ""))
        }
    }
    private fun gist(l: Line) = if (!set.urduOnly) l.en else if (set.appInHi) l.hi else l.ur
    /** Situations for two people with one screen. */
    fun rolePlays(): Array<Any?> = content.rolePlays.data { json("id" to it.id, "title" to gist(it.title), "pic" to it.picture, "sub" to it.parts.joinToString(" · ") { p -> gist(p.who) }, "done" to (it.key in store.finished)) }
    /** One sitting, as [RoleRun] has it. [state] is where they are, empty at the start; null when there is no such situation. The learner's side is in the app's language, and the helper's in both scripts. */
    fun roleStep(id: String, state: String): dynamic {
        val p = content.rolePlays.find { it.id == id } ?: return null; val run = RoleRun.of(state)
        fun side(learner: Boolean): dynamic = json("who" to gist(run.part(p, learner).who), "gist" to run.card(p, learner).data { gist(it) }, "whoLine" to run.part(p, learner).who.data(), "card" to run.card(p, learner).data { it.data() })
        return json("title" to gist(p.title), "titleLine" to p.title.data(), "pic" to p.picture, "scene" to gist(p.scene), "sceneLine" to p.scene.data(), "step" to run.step.name, "last" to run.last, "over" to run.over,
            "parts" to p.parts.mapIndexed { i, r -> json("who" to gist(r.who), "go" to run.choose(i).text()) }.toTypedArray(),
            "learner" to side(true), "helper" to side(false), "next" to run.next().text())
    }
    /** What the helper reads. */
    fun roleWords(): dynamic = json("ready" to RolePlay.READY.data(), "secret" to RolePlay.SECRET.data(), "begin" to RolePlay.BEGIN.data(), "again" to RolePlay.AGAIN.data(), "hide" to RolePlay.HIDE.data())
    fun roleDone(id: String) { content.rolePlays.find { it.id == id }?.let { store.finish(it.key) } }
    /** Phase 3A CC-BY wordless animated shorts. */
    fun silentVideos(): Array<Any?> = content.silentVideos.data { v ->
        json("id" to v.id, "video" to v.video, "title" to tongue.say(v.title), "length" to v.length, "credit" to v.credit, "sub" to tongue.say(v.sub), "done" to ("silent:${v.id}" in store.finished))
    }
    fun silentVideo(id: String): dynamic = content.silentVideos.find { it.id == id }?.let { v ->
        json(
            "id" to v.id,
            "video" to v.video,
            "title" to tongue.say(v.title),
            "length" to v.length,
            "credit" to v.credit,
            "sub" to tongue.say(v.sub),
            "done" to ("silent:${v.id}" in store.finished),
            "cues" to v.cues.data { c -> json("at" to c.atSeconds, "clock" to clock(c.atSeconds.toFloat()), "line" to c.label.data()) },
            "connectors" to v.connectors.data { it.data() },
        )
    }
    fun silentDone(id: String) = store.finish("silent:$id")
    /** Those from Pratham Books, the easiest first. */
    fun longer() = content.longer.data { card(it) }
    /** The old tales, the easiest first. */
    fun fables() = content.fables.data { card(it) }
    // ---- Picture books, and videos for beginners.
    private fun card(b: Book) = card("book", b.id, b.title, b.ur, b.sub, pic = b.cover.removePrefix("books/"))
    /** Takes in the picture books: books.txt, a form feed, and book-times.txt. */
    fun shelf(file: String) = file.split('\u000c').let { content.books(it[0], it[1]) }
    fun hasBooks() = content.books.isNotEmpty()
    fun books() = content.books.data { card(it) }
    /** Whether they come first in the stories. */
    fun early() = set.effectivePhase <= 2
    /** A picture book with its pages, and which pictures to choose from for some of them, by page; or null. */
    fun picture(id: String, seed: Int): dynamic { val b = content.books.find { it.id == id } ?: return null
        return json("card" to card(b), "clip" to b.clip.id, "seconds" to b.clip.seconds, "pages" to b.leaves.data { json("start" to it.start, "end" to it.end, "pic" to b.picture(it).removePrefix("books/"), "line" to it.lineFor(set.effectiveSpectrum, set.place).data()) },
            "rounds" to b.rounds(kotlin.random.Random(seed)).data { r -> json("page" to b.leaves.indexOf(r.leaf), "among" to r.among.map { b.leaves.indexOf(it) }.toTypedArray(), "right" to r.among.indexOf(r.leaf)) },
            "credit" to json("writer" to b.writer, "artist" to b.artist, "licence" to b.licence, "url" to b.url)) }
    /** The book is done: these pages were known by ear, and these weren't. */
    fun pictured(id: String, right: Array<Int>, wrong: Array<Int>) { val b = content.books.first { it.id == id }; b.keep(store, content.common, aim.words, right.map { b.leaves[it].lineFor(set.effectiveSpectrum, set.place) }, wrong.map { b.leaves[it].lineFor(set.effectiveSpectrum, set.place) }) }
    // ---- Everyday situations picture strips (#198).
    private fun card(s: SoloStrip) = card("strip", s.id, s.title, "", "4 panels", pic = s.cover.removePrefix("strips/"))
    fun hasStrips() = content.strips.isNotEmpty()
    fun loadStrips(file: String) = content.strips(file)
    fun strips() = content.strips.data { card(it) }
    fun strip(id: String, seed: Int): dynamic { val s = content.strips.find { it.id == id } ?: return null
        return json("card" to card(s), "done" to ("strip:$id" in store.finished),
            "panels" to s.panels.data { json("index" to it.index, "pic" to it.image.removePrefix("strips/"), "line" to it.line.data(), "cue" to it.cue.data(), "says" to it.says.data { l -> l.data() }) },
            "order" to s.shuffledOrder(kotlin.random.Random(seed)).toTypedArray()) }
    fun stripped(id: String, right: Array<Int>, wrong: Array<Int>) { val s = content.strips.first { it.id == id }; s.keep(store, content.common, aim.words, right.map { s.panels[it].line }, wrong.map { s.panels[it].line }) }
    // ---- Nurturer Together mode (#199).
    fun together(none: Boolean, listenOnly: Boolean, busy: Boolean = false): dynamic {
        val seed = store.helped; if (!busy) store.sitDown()
        val plan = if (busy) Busy.session(Busy.next(store.finished), listenOnly) else Together.plan(Together.choose(store, seed), seed, none, listenOnly, Sayable.things(store, content.pointing, seed))
        return plan.data()
    }
    /** What to say alone, up to [sayMost] tries each. */
    fun sayAlone(seed: Int) = Sayable.alone(store, content.pointing, seed).data { it.data() }
    fun sayMost() = Tries.MOST
    fun sayDone() = store.finish(Sayable.PAGE)
    fun togetherDone(knew: Array<dynamic>, notYet: Array<dynamic>, tale: String = "") {
        Together(emptyList(), knew.map(::line), notYet.map(::line), 0, tale).keep(store, content.common)
    }
    // ---- Small talk to open a meeting. The notes have a place of their own in the browser, apart from the progress, so that no backup takes them along.
    private var small = SmallNotes()
    fun smallNotes(saved: String?, persist: (String) -> Unit) { small = SmallNotes(saved, persist) }
    /** The question to open with, and an older one to come after it, or null. */
    fun smallTalk(listenOnly: Boolean): dynamic = json("ask" to asked(SmallTalk.next(store), false, listenOnly), "older" to SmallTalk.due(small.all, store.day())?.let { asked(it.ask, true, listenOnly) }, "chat" to if (AfterChat.due(store)) AfterChat.CHAT else 0)
    private fun asked(id: String, again: Boolean, listenOnly: Boolean) = json("id" to id, "line" to SmallTalk.question(id)!!.data(), "helper" to SmallTalk.helper(id, again, listenOnly)!!.data(), "learner" to SmallTalk.learner(again, listenOnly).data())
    fun smallUsed(id: String) = SmallTalk.use(id, store)
    /** Keeps a note. [sketch] is a drawing as [SketchData] has it, or blank. */
    fun smallKeep(id: String, note: String, sketch: String) = small.keep(Learned(id, store.day(), note, SketchData.decode(sketch)?.strokes.orEmpty()))
    fun smallRecalled(id: String) = small.recalled(id, store.day())
    fun smallForget(id: String) = small.forget(id)
    fun smallAll() = small.all.data { l -> json("id" to l.ask, "line" to SmallTalk.question(l.ask)?.data(), "note" to l.note, "sketch" to if (l.drawing.isEmpty()) "" else SketchData.encode(SketchData(strokes = l.drawing))) }
    // ---- Meeting people. Whom the learner has met has a place of its own in the browser too.
    private var people = People()
    fun people(saved: String?, persist: (String) -> Unit) { people = People(saved, persist) }
    /** Where the learner may live, and which they chose; blank until they have. */
    fun livings() = Living.entries.toList().data { json("id" to it.wire, "label" to it.label, "on" to (it == people.living)) }
    fun live(id: String) = people.live(Living.entries.find { it.wire == id })
    /** The ideas that suit, or none until the learner has said where they live. */
    fun meetingIdeas() = people.living?.let { Meeting.suited(it, store) }.orEmpty().data { json("id" to it.id, "todo" to it.todo.data(), "say" to it.say.forSpeaker(set.feminine).data(), "tried" to Meeting.tried(it.id, store)) }
    fun meetingFew(all: Array<dynamic>, turn: Int) = Meeting.few(all.toList(), turn).toTypedArray()
    fun meetingTried(id: String) = Meeting.attempt(id, store)
    /** Whether Today suggests meeting somebody. */
    fun meetingDue() = Meeting.due(store)
    /** Leaves an idea, or with a blank the question of where they live, for another week. */
    fun meetingLater(id: String) = Meeting.later(id.ifEmpty { null }, store)
    fun met() = people.all.data { json("id" to it.id, "ago" to (store.day() - it.day).toInt(), "who" to it.who, "note" to it.note, "next" to it.next) }
    fun metKeep(id: Int, who: String, note: String, next: String) = people.keep(Met(id, people.all.find { it.id == id }?.day ?: store.day(), who, note, next))
    fun metForget(id: Int) = people.forget(id)
    // ---- The learner's own week, which has a place of its own in the browser as well.
    private var week = MyWeek()
    fun week(saved: String?, persist: (String) -> Unit) { week = MyWeek(saved, persist) }
    // ---- Which stories may be told to others, and who has heard them: kept in the same way.
    private var passed = PassedOn()
    fun passed(saved: String?, persist: (String) -> Unit) { passed = PassedOn(saved, persist) }
    fun hasWeek() = content.week.isNotEmpty()
    fun loadWeek(file: String) = content.week(file)
    private fun weekIdea(id: String) = content.week.find { it.id == id }
    private fun weekPartOf(id: String) = WeekPart.entries.find { it.wire == id }
    private fun WeekPart.data(): dynamic = json("id" to wire, "label" to label, "about" to about, "pic" to pic, "how" to week.how[this]?.wire)
    private fun WeekIdea.data(): dynamic = json("id" to id, "todo" to gist(todo), "say" to say.forSpeaker(set.feminine).data(), "where" to making?.where?.label, "start" to making?.start?.let(::gist))
    fun weekPart(id: String): dynamic = weekPartOf(id)?.data()
    /** The parts of the week by what the learner said of each, with those not looked at yet before those left as they are. */
    fun weekParts() = listOf(WeekHow.LIVED, WeekHow.COULD, null, WeekHow.OUT).data { h -> json("heading" to (h?.heading ?: "Not looked at yet"), "parts" to week.parts(h).data { it.data() }) }
    fun weekHows() = WeekHow.entries.toList().data { json("id" to it.wire, "label" to it.label) }
    fun weekMark(part: String, how: String) { week.mark(weekPartOf(part) ?: return, WeekHow.entries.find { it.wire == how } ?: return) }
    /** What there is to take up, or none until the learner has said where they live. */
    fun weekIdeas(part: String) = weekPartOf(part)?.let { p -> people.living?.let { week.ideas(content.week, p, it) } }.orEmpty().data { it.data() }
    fun weekRoom() = week.room
    /** Whose week there is to be more room in, and where in it. */
    fun roomFor() = RoomFor.entries.toList().data { json("id" to it.wire, "label" to it.label, "on" to (it == week.whose)) }
    fun roomIn() = RoomIn.entries.toList().data { json("id" to it.wire, "label" to it.label) }
    fun roomMake(whose: String) { week.makeRoom(RoomFor.entries.find { it.wire == whose } ?: return) }
    /** The bigger changes for them, [at] one place or with a blank anywhere. None until they've said whose week it is and where they live. */
    fun roomIdeas(at: String) = week.whose?.let { w -> people.living?.let { week.making(content.week, w, RoomIn.entries.find { it.wire == at }, it) } }.orEmpty().data { it.data() }
    fun roomPass(idea: String) = week.pass(idea)
    fun weekHas(idea: String) = week.has(idea)
    fun weekChoose(idea: String) = weekIdea(idea)?.let { week.choose(it, store.day()) } == true
    fun weekChooseOwn(part: String, own: String) = weekPartOf(part)?.let { week.choose(it, own, store.day()) } == true
    fun weekChanges() = week.changes.data { c -> json("id" to c.id, "ago" to (store.day() - c.day).toInt(), "part" to c.part.data(), "idea" to weekIdea(c.idea)?.data(), "own" to c.own, "kept" to c.kept, "note" to c.note) }
    fun weekNote(id: Int, text: String) = week.note(id, text)
    fun weekKeep(id: Int) = week.keep(id)
    fun weekDrop(id: Int) = week.drop(id)
    // ---- The groups the learner belongs to, which have a place of their own in the browser as well. What to try needs groups.txt.
    private var groups = MyGroups()
    fun groups(saved: String?, persist: (String) -> Unit) { groups = MyGroups(saved, persist) }
    private fun GroupIdea.data(): dynamic = json("id" to id, "todo" to todo.let { if (!set.urduOnly) it.en else if (set.appInHi) it.hi else it.ur }, "say" to say.forSpeaker(set.feminine).data())
    private fun GroupKind.data(): dynamic = json("id" to id, "label" to label, "about" to about, "pic" to pic)
    fun groupKinds() = Groups.kinds.data { it.data() }
    fun groupKind(id: String): dynamic = Groups.kind(id)?.data()
    /** How to find a group of this kind, or nothing until the learner has said where they live. */
    fun groupFind(kind: String) = people.living?.let { at -> Groups.kind(kind)?.let { Groups.ways(it, at) } }.orEmpty().data { it.data() }
    fun groupJoin(kind: String, name: String): Int = groups.join(kind, name, store.day()) ?: 0
    fun myGroups() = groups.all.data { it.data() }
    fun myGroup(id: Int): dynamic = groups.all.find { it.id == id }?.data()
    private fun MyGroup.data(): dynamic = json("id" to id, "name" to name, "label" to (Groups.kind(kind)?.label ?: "Join a group"), "at" to at.wire, "step" to at.label, "about" to at.about, "done" to done.toTypedArray(),
        "next" to Groups.next(this, set.listenOnly)?.let { json("id" to it.wire, "ask" to it.onward) }, "visits" to visits.data { v -> json("ago" to (store.day() - v.day).toInt(), "step" to v.at.label, "note" to v.note) })
    fun groupIdeas(id: Int) = groups.all.find { it.id == id }?.let { Groups.ideas(it) }.orEmpty().data { it.data() }
    fun groupSteps() = Joining.entries.toList().data { json("id" to it.wire, "label" to it.label) }
    fun groupMove(id: Int, to: String) { groups.move(id, Joining.entries.find { it.wire == to } ?: return) }
    fun groupTried(id: Int, idea: String) = groups.tried(id, idea)
    fun groupWent(id: Int, note: String) = groups.went(id, store.day(), note)
    fun groupUnvisit(id: Int, n: Int) = groups.unvisit(id, n)
    fun groupLeave(id: Int) = groups.leave(id)
    // ---- The learner's journal, each page written to somebody, which has a place of its own in the browser as well. Ideas and the words for whoever reads it need writing.txt.
    private var journal = MyJournal()
    fun journal(saved: String?, persist: (String) -> Unit) { journal = MyJournal(saved, persist) }
    private fun scriptOf(id: String) = Script.entries.find { it.id == id } ?: Script.DEVANAGARI
    private fun Line.each(): dynamic = json(Script.DEVANAGARI.id to hi, Script.NASTALIQ.id to ur)
    private fun Penned.data(): dynamic = json("id" to id, "to" to to, "ago" to (store.day() - day).toInt(), "text" to text, "script" to Writing.script(text)?.id, "shown" to (shown?.let { (store.day() - it).toInt() } ?: -1), "answer" to answer, "better" to better, "answered" to (answered != null))
    fun pages() = journal.all.data { it.data() }
    fun penned(id: Int): dynamic = journal.of(id)?.data()
    fun draft(): dynamic = journal.draft.let { json("who" to it.who, "text" to it.text, "script" to (it.script ?: if (set.appInHi) Script.DEVANAGARI else Script.NASTALIQ).id) }
    fun drafted(who: String, text: String, script: String) = journal.draft(Draft(who, text, scriptOf(script)))
    fun penKeep(): Int = journal.keep(store.day())?.also { store.finish(Writing.PAGE) } ?: 0
    fun penRewrite(id: Int, text: String) = journal.rewrite(id, text)
    fun penShown(id: Int) = journal.shown(id, store.day())
    fun penAnswer(id: Int, answer: String, better: String) = journal.answer(id, answer, better, store.day())
    fun penRemove(id: Int) = journal.remove(id)
    fun penPeople() = Writing.people(journal, people).take(6).toTypedArray()
    fun penIdea(n: Int): dynamic = Writing.ideas.let { it[n % it.size] }.let { i -> val begin = i.begin.forSpeaker(set.feminine).copy(man = !set.feminine)
        json("todo" to i.todo.let { if (!set.urduOnly) it.en else if (set.appInHi) it.hi else it.ur }, "begin" to begin.data(), "begins" to begin.each(), "ask" to i.ask.copy(man = !set.feminine).data(), "asks" to i.ask.each()) }
    fun penReader(): dynamic = json("hello" to Writing.reader.forSpeaker(set.feminine).each(), "answer" to Writing.theirs.each(), "better" to Writing.better.each(), "most" to Writing.LETTERS, "long" to Meeting.WHO)
    fun penAdd(text: String, more: String) = Writing.add(text, more)
    fun penLatin(text: String) = Writing.latin(text)
    fun penPut(text: String, word: String) = Writing.put(text, word)
    /** With the dictionary, so beside the page: what a word in Latin letters could be in [script], and a text in both scripts. */
    fun spell(typed: String, script: String): Array<String> = book?.let { Writing.spell(typed, scriptOf(script), it) }.orEmpty().toTypedArray()
    fun bothScripts(text: String) = Writing.lines(text, book).data { it.data() }
    // ---- Daily phonemic acuity suite (Phase 1B).
    fun hasPhonemes() = content.phonemes.isNotEmpty()
    fun loadPhonemes(file: String) = content.phonemes(file)
    fun phonemes() = content.phonemes.sortedBy { if (set.effectiveSpectrum in Curriculum.phonemeRegister(it, content.metadata)) 0 else 1 }.data {
        json("id" to it.id, "title" to tongue.say(it.title), "cue" to tongue.say(it.cue), "done" to ("phonemes:${it.id}" in store.finished))
    }
    fun phonemePack(id: String, seed: Int): dynamic {
        val p = content.phonemes.find { it.id == id } ?: return null
        val steps = p.session(seed, set.noReading, Snags.first(store, p))
        return json(
            "id" to p.id,
            "title" to tongue.say(p.title),
            "cue" to tongue.say(p.cue),
            "sideA" to p.sideA.data(),
            "sideB" to p.sideB.data(),
            "steps" to steps.data { st -> st.data { it.data() } },
        )
    }
    /** Keeps how one question of a game about sounds or forms went, by its key, so that what was missed comes back. */
    fun snag(key: String, ok: Boolean) = store.snag(key, ok)
    fun phonemeDone(id: String, right: Array<dynamic>, wrong: Array<dynamic>) {
        val p = content.phonemes.first { it.id == id }
        p.keep(store, content.common, aim.words, right.map(::line), wrong.map(::line))
    }
    // ---- First words, one at a time (Phase 1A).
    fun hasPointing() = content.pointing.isNotEmpty()
    fun loadPointing(packs: String, numbers: String) = content.pointing(packs, numbers)
    fun pointPacks() = content.pointing.data { json("id" to it.id, "title" to tongue.say(it.title), "sub" to tongue.say(it.sub), "pic" to it.cover, "done" to (it.key in store.finished)) }
    private fun PointItem.data() = json("pic" to picture, "line" to line.data(), "say" to name().data())
    /** Every picture met so far, in order. The packs and routines have to be here, and the boards too where [pointedBoards] says so. */
    fun pointed() = PictureBook.items(content, store).data { it.data() }
    fun hasPictures() = store.pictures.isNotEmpty()
    fun pointedBoards() = store.pictures.any { "${Board.KIND}:" in it }
    fun meet(picture: String) = store.meet(picture)
    /** One session: step() is what to do now, or null at the end, and tap() answers it. */
    fun pointSession(id: String, seed: Int): dynamic {
        val p = content.pointing.find { it.id == id } ?: return null
        val order = p.order(PointPack.done(content.pointing, store), seed); val run = PointRun(order, seed)
        return json("title" to tongue.say(p.title), "items" to order.data { it.data() },
            "step" to { run.step?.let { s -> store.meet(PictureBook.of(s)); json("naming" to s.naming, "pic" to s.item.picture, "say" to s.say.data(), "board" to s.board.map { it.picture }.toTypedArray()) } },
            "tap" to { pic: String -> run.tap(pic) }, "progress" to { run.progress }, "known" to { run.known.size },
            "keep" to { p.keep(store, content.common, aim.words, run.known, run.missed) })
    }
    /** A round of true and false about the pictures met so far, or null while there are too few: step() is what is said, or null at the end. */
    fun yesNo(seed: Int): dynamic {
        val run = YesNoRun(YesNo(content.pointing), YesNo.known(content, store), seed); if (run.total == 0) return null
        return json("total" to run.total, "items" to run.items.data { it.data() }, "right" to { run.right }, "progress" to { run.progress },
            "step" to { run.step?.let { c -> json("pic" to c.item.picture, "telling" to run.telling, "say" to (if (run.telling) c.truth else c.say).data()) } },
            "answer" to { yes: Boolean -> run.answer(yes) }, "goOn" to { run.goOn() }, "keep" to { run.keep(store, content.common, aim.words) })
    }
    // ---- The number game (Phase 1A).
    fun numberLine(n: Int) = content.numbers.getValue(n).data()
    fun bingo(top: Int, players: Int, seed: Int): dynamic {
        val b = Bingo(top, players, seed)
        return json("cards" to b.cards.map { it.toTypedArray() }.toTypedArray(), "pool" to b.pool.toTypedArray(), "size" to b.size, "called" to { b.called }, "line" to { b.called?.let { content.numbers.getValue(it).data() } }, "past" to { b.past.toTypedArray() },
            "tap" to { player: Int, n: Int -> b.tap(player, n) }, "marks" to { player: Int -> b.marks[player].toTypedArray() }, "next" to { b.next() }, "winner" to { b.winner }, "keep" to { b.keep(store) })
    }
    // ---- Commands done alone (Phase 1A).
    fun hasRoutines() = content.routines.isNotEmpty()
    fun loadRoutines(file: String) = content.routines(file)
    fun routines() = content.routines.data { json("id" to it.id, "title" to tongue.say(it.title), "sub" to tongue.say(it.sub), "pic" to it.cover, "done" to (it.key in store.finished)) }
    private fun Command.data() = json("line" to line.data(), "deeds" to deeds.data { json("pic" to it.picture, "not" to it.not) }, "seconds" to seconds)
    /** One session: step() is what to do now, or null at the end, and answer() goes on from it. */
    fun routine(id: String, seed: Int): dynamic {
        val r = content.routines.find { it.id == id } ?: return null
        val back = r.back(content.routines, store, seed); val run = CommandRun(back, r.commands, seed)
        return json("title" to tongue.say(r.title), "pic" to r.cover, "ready" to r.ready(content.routines, store).map { tongue.say(it) }.toTypedArray(), "back" to back.isNotEmpty(), "commands" to r.commands.data { it.data() },
            "step" to { run.step?.let { s -> store.meet(PictureBook.of(s)); json("showing" to s.showing, "command" to s.command.data()) } }, "answer" to { did: Boolean -> run.answer(did) },
            "progress" to { run.progress }, "known" to { r.commands.count { it in run.known } }, "keep" to { r.keep(store, content.common, aim.words, run.known, run.missed) })
    }
    // ---- Boards to put things on by ear (Phase 1A).
    private var boardArt: Drawings? = null
    fun hasBoards() = boardArt != null
    /** [file] is places.txt, and [art] what [boardDrawings] cut out for it. */
    fun loadBoards(file: String, art: String) { content.boards(file); boardArt = Drawings(art) }
    fun boards() = content.boards.data { json("id" to it.id, "title" to tongue.say(it.title), "sub" to tongue.say(it.sub), "done" to (it.key in store.finished)) }
    /** One session: step() is what to do now, or null at the end, and take() answers it, as MoveRun.replay says. svg() draws the board: as it stands, or for a helper as it should be. */
    fun boardSession(id: String, seed: Int): dynamic {
        val b = content.boards.find { it.id == id } ?: return null; val art = boardArt ?: return null; val run = MoveRun(b, seed)
        return json("title" to tongue.say(b.title), "needs" to tongue.say(b.needs), "count" to b.places.size,
            "places" to b.places.data { json("id" to it.id, "x" to it.spot.x, "y" to it.spot.y) }, "things" to b.things.data { json("id" to it.id, "svg" to art.picture(it.drawn).svg()) },
            "step" to { run.step?.let { s -> store.meet(PictureBook.of(s, content)); json("part" to s.part.name, "place" to s.place.id, "say" to s.say.data(), "places" to s.places.map { it.id }.toTypedArray(), "things" to s.things.map { it.id }.toTypedArray(), "at" to json(*s.at.map { (p, t) -> p.id to t.id }.toTypedArray())) } },
            "svg" to { helped: Boolean -> b.picture(art, run.step?.let { if (helped) it.after else it.at } ?: run.now).svg() }, "now" to { run.now.entries.toList().data { (p, t) -> json("place" to p.id, "line" to b.isAt(t, p).data()) } },
            "take" to { answer: String -> run.take(answer) }, "progress" to { run.progress }, "known" to { run.known }, "keep" to { b.keep(store, content.common, aim.words, run.knownLines, run.missedLines) })
    }
    // ---- Maps to find the way on by ear (Phase 1B).
    private var mapArt: Drawings? = null
    fun hasMaps() = mapArt != null
    /** [file] is maps.txt, and [art] what [mapDrawings] cut out for it. */
    fun loadMaps(file: String, art: String) { content.maps(file); mapArt = Drawings(art) }
    fun maps() = content.maps.data { json("id" to it.id, "title" to tongue.say(it.title), "sub" to tongue.say(it.sub), "done" to (it.key in store.finished)) }
    /** One session: step() is what to do now, or null at the end, and take() answers it, as WayRun.replay says. svg() draws the map: as it stands, or for a guide with the car where it goes. */
    fun waySession(id: String, seed: Int): dynamic {
        val m = content.maps.find { it.id == id } ?: return null; val art = mapArt ?: return null; val run = WayRun(m, seed)
        return json("title" to tongue.say(m.title), "needs" to tongue.say(m.needs), "count" to m.ways.size, "halts" to m.halts.data { json("id" to it.id, "x" to it.x, "y" to it.y) }, "lines" to m.lines.data { it.data() },
            "step" to { run.step?.let { s -> json("showing" to s.showing, "say" to s.say.data(), "from" to s.from.at.id, "goals" to s.goals.map { it.to.at.id }.toTypedArray()) } },
            "svg" to { guided: Boolean -> (run.step?.let { s -> if (guided) m.picture(art, s.goals[0].to, listOf(s.from.at) + s.goals[0].via + s.goals[0].to.at) else m.picture(art, s.car, if (s.showing) s.trail else emptyList()) } ?: m.picture(art, run.car)).svg() },
            "take" to { answer: String -> run.take(answer) }, "progress" to { run.progress }, "known" to { run.known }, "keep" to { m.keep(store, content.common, aim.words, run.knownLines, run.missedLines) })
    }
    // ---- Structured input sets (Phase 1B-2A: Listen and point).
    fun hasSi() = content.structuredInput.isNotEmpty()
    fun loadSi(file: String) = content.structuredInput(file)
    fun siSets() = content.structuredInput.sortedBy { if (Curriculum.siPhase(it, content.metadata) <= set.effectivePhase) 0 else 1 }.data {
        json("id" to it.id, "title" to tongue.say(it.title), "sub" to tongue.say(it.sub), "pic" to it.cover, "category" to it.category.wire, "done" to ("si:${it.id}" in store.finished))
    }
    fun siSession(id: String, seed: Int): dynamic {
        val s = content.structuredInput.find { it.id == id } ?: return null
        val rounds = s.session(seed, Snags.back(content, store, s), content.structuredInput)
        return json(
            "id" to s.id,
            "title" to tongue.say(s.title),
            "sub" to tongue.say(s.sub),
            "category" to s.category.wire,
            "rounds" to rounds.data { r -> r.data { it.data() } },
        )
    }
    fun siDone(id: String, right: Array<dynamic>, wrong: Array<dynamic>) {
        val s = content.structuredInput.first { it.id == id }
        s.keep(store, content.common, aim.words, right.map(::line), wrong.map(::line))
    }
    private fun row(w: Watch) = json("video" to w.video, "title" to tongue.say(w.title), "length" to w.length, "by" to w.by, "level" to w.level, "phase" to Curriculum.watchPhase(w, content.metadata), "matches" to (set.effectiveSpectrum in Curriculum.watchRegister(w, content.metadata)), "done" to ("watch:${w.video}" in store.finished))
    /** Videos others made for beginners, in order. */
    fun watching() = content.watch.data { row(it) }
    fun toWatch() = row(Watch.next(content.watch, store.finished, set.level, set.effectivePhase, set.effectiveSpectrum, content.metadata))
    /** Structured metadata for one content item from metadata.txt, or null. */
    fun meta(kind: String, id: String): dynamic = content.meta(kind, id)?.let {
        json("key" to it.key, "phase" to it.phase, "subphase" to it.subphase, "register" to "${it.register.first}..${it.register.last}",
            "varieties" to it.varieties.toTypedArray(), "archetype" to it.archetype, "modes" to it.modes.toTypedArray(), "status" to it.status, "preview" to if (set.urduOnly) "" else it.preview)
    }

    fun talks() = content.dialogues.data { card(it) }
    /** A story to hear, read and answer questions on, or null. */
    fun story(id: String): dynamic { val s = content.allStories.find { it.id == id } ?: return null
        return json("card" to card(s), "preview" to if (set.urduOnly) "" else content.previewOf(s), "plot" to when { !Plots.on(set) || Plots.stories(content).none { it.id == id } -> ""; Plots.known(id, store) -> "known"; else -> "new" }, "lines" to s.lines.data { json("line" to it.data()) }, "vocab" to s.vocab.data { json("line" to it.data(), "simple" to words.plain(it.en)?.data()) },
            "questions" to s.questions.data { q -> json("line" to q.line.data(), "right" to tongue.say(q.options[0]), "options" to q.options.shuffled().data { tongue.say(it) }) },
            "credit" to s.credit?.run { json("old" to old, "author" to author, "hindi" to hindi, "english" to english, "url" to url, "changed" to changed, "cover" to cover) }) }
    /** A conversation, with what the learner could say each time, in the forms for a man or a woman. [man] is the other person. The replies are shuffled; "+" is the best, "~" will do and "-" misses. */
    fun talk(id: String): dynamic { val d = content.dialogues.find { it.id == id } ?: return null
        fun Line.said() = forSpeaker(set.feminine)
        return json("card" to card(d), "man" to d.man, "turns" to d.turns.data { t -> json("partner" to t.partner.said().data(), "goal" to tongue.say(t.goal), "best" to t.best.line.said().data(),
            "replies" to t.replies.shuffled().data { json("q" to it.quality.toString(), "line" to it.line.said().data(), "note" to it.line.note) }) }) }
    /** [kind] is story, talk, round or lines. */
    fun finished(kind: String, id: String) = store.finish("$kind:$id")
    /** Where each word of [line] stands in every script, by the characters from which a voice says it in [script], "hi" or "ur". */
    fun spots(line: dynamic, script: String): Array<Any?> { val l = line(line); val spoken = if (script == "hi") l.hi else l.ur; val at = Follow.words(spoken)
        val (ur, hi, ro) = listOf(l.ur, l.hi, l.ro).map { Follow.map(spoken, it) }
        fun mark(r: IntRange?) = r?.let { arrayOf(it.first, it.last + 1) }
        return at.indices.toList().data { i -> json("from" to at[i].first, "to" to (at.getOrNull(i + 1)?.first ?: spoken.length + 1), "ur" to mark(ur.getOrNull(i)), "hi" to mark(hi.getOrNull(i)), "ro" to mark(ro.getOrNull(i))) } }
    private var toldCache: Pair<Int, Search>? = null
    private val told: Search get() {
        val key = content.allStories.size * 31 + content.dialogues.size * 7 + (if (set.feminine) 1 else 0)
        toldCache?.takeIf { it.first == key }?.let { return it.second }
        return Search.own(content, set.feminine).also { toldCache = key to it }
    }
    /** Stories and conversations whose title or words hold [query], each with the line it was found in, if any. */
    fun findTold(query: String): Array<Any?> = told.find(query).filter { it.doc.id.startsWith("story:") || it.doc.id.startsWith("talk:") }.data { json("kind" to it.doc.id.substringBefore(':'), "id" to it.doc.id.substringAfter(':'), "line" to it.line?.data()) }
    /** One of them for a list. */
    fun shown(kind: String, id: String): dynamic = if (kind == "talk") content.dialogues.find { it.id == id }?.let { card(it) } else content.allStories.find { it.id == id }?.let { card(it) }

    // ---- Reading lessons. A script goes by its [Script.id].
    private fun lessonsIn(script: String) = content.lessons.getValue(Script.entries.first { it.id == script })
    /** The script to open with: the one [Reading.today] suggests. */
    fun reading() = (Reading.today(content.lessons, store.finished, store.day(), set.learning) ?: if (set.hindiFirst) Script.DEVANAGARI else Script.NASTALIQ).id
    fun lessons(script: String) = lessonsIn(script).data { json("index" to it.index, "title" to tongue.say(it.title), "sample" to it.sample(), "letters" to it.letters.joinToString("  ") { l -> l.shown() }, "done" to (it.id in store.finished)) }
    private fun Letter.shown() = if (sign) "◌$glyph" else glyph
    /** A lesson, with its tasks: new letters to write by hand first, then what's answered by picking or spelling. Or null. */
    fun lesson(script: String, index: Int): dynamic {
        val lessons = lessonsIn(script); val l = lessons.getOrNull(index) ?: return null
        val s = l.script; val roman = set.romanFor(s); val all = lessons.flatMap { it.words }
        // The language of the script being learnt, and of what the learner already reads.
        val written = if (s == Script.NASTALIQ) "ur" else "hi"; val plain = if (roman) "ro" else if (s == Script.NASTALIQ) "hi" else "ur"
        // A vowel sign or mark on its own needs something to sit on.
        fun piece(p: String) = p.trim().let { if (it[0] in '\u093E'..'\u094C' || it[0] in '\u0900'..'\u0903') "◌$it" else it }
        fun word(w: ScriptWord): dynamic = json("written" to w.written(s), "plain" to w.plain(s, roman), "line" to w.line.data(), "parts" to Reading.soundOut(w, lessons).data { (p, letter) ->
            json("piece" to piece(p), "sound" to letter?.plain(roman)) })
        fun desc(x: Letter) = if (x.desc.isEmpty()) "" else tongue.say(x.desc)
        val due = Reading.due(lessons, store.memory, store.day()).filter { it !in l.words }.take(4)
        val tasks = Reading.tasks(l.letters, l.words, due).data { t ->
            val w = t.word
            if (t.kind == ReadTask.Kind.WRITE) return@data t.letter!!.let { x -> json("kind" to t.kind.name, "glyph" to x.shown(), "sound" to x.plain(roman), "desc" to desc(x)) }
            // Spelt from its pieces and two that don't belong.
            if (t.kind == ReadTask.Kind.SPELL) return@data json("kind" to t.kind.name, "word" to word(w!!), "pieces" to Reading.pieces(w.written(s)).toTypedArray(),
                "tiles" to Reading.tiles(w, lessons, l.index).data { json("piece" to it, "face" to piece(it)) })
            val options = if (w == null) Reading.sounds(t.letter!!, lessons.flatMap { it.letters }).map { it.plain(roman) }
                else Reading.lookAlikes(w, s, all).map { if (t.kind == ReadTask.Kind.READ) it.plain(s, roman) else it.written(s) }
            json("kind" to t.kind.name, "face" to (w?.written(s) ?: t.letter!!.shown()), "right" to (if (w == null) t.letter!!.plain(roman) else if (t.kind == ReadTask.Kind.READ) w.plain(s, roman) else w.written(s)),
                "options" to options.toTypedArray(), "word" to w?.let { word(it) })
        }
        return json("title" to tongue.say(l.title), "tip" to if (l.tip.isEmpty()) "" else tongue.say(l.tip), "written" to written, "plain" to plain,
            "letters" to l.letters.data { x -> json("glyph" to x.shown(), "sound" to x.plain(roman), "desc" to desc(x), "shapes" to Reading.shapes(x, s)?.toTypedArray(),
                "word" to l.words.firstOrNull { x.glyph in it.written(s) }?.let { word(it) }) },
            "words" to l.words.data { word(it) }, "tasks" to tasks)
    }
    /** An answer about a word, as it's written. */
    fun answered(written: String, right: Boolean) = store.scriptAnswer(written, right)

    /** Whether there are lines made only of letters met, and whether they've been read today. */
    fun linesCard(script: String): dynamic { val lessons = lessonsIn(script)
        if (lessons.isEmpty()) return json("ready" to false, "done" to (store.finished["lines:$script"] == store.day()))
        return json("ready" to (Reading.readable(content.phrases.values, lessons[0].script, Reading.met(lessons, store.finished)).size >= Reading.LINES), "done" to (store.finished["lines:$script"] == store.day())) }
    /** Whole lines to read aloud, in the learner's forms, each with what it's checked against in the other scripts. */
    fun wholeLines(script: String): dynamic { val lessons = lessonsIn(script); val s = lessons[0].script; val roman = set.romanFor(s)
        val other = Settings(showUr = s == Script.DEVANAGARI && !roman, showHi = s == Script.NASTALIQ && !roman, urduOnly = set.urduOnly)
        return json("rounds" to Reading.ROUNDS, "lines" to Reading.lines(content.phrases.values, s, Reading.met(lessons, store.finished)).data {
            val l = it.line.forSpeaker(set.feminine)
            // As the app shows them: a line is never left blank for want of one spelling.
            val bare = !other.showUr && !other.showHi && l.ro.isEmpty()
            json("written" to if (s == Script.NASTALIQ) l.ur else l.hi, "line" to l.data(), "other" to json(
                "ur" to if (other.showUr || l.hi.isBlank() && !(other.roman && l.ro.isNotBlank())) l.ur else "", "hi" to if (other.showHi || bare) l.hi else "",
                "ro" to if (other.roman) l.ro else "", "en" to if (other.urduOnly) "" else l.en))
        }) }

    // ---- Videos on YouTube.
    val terms = YouTube.TERMS
    val google = YouTube.GOOGLE_PRIVACY
    fun clock(seconds: Double): String = clock(seconds.toFloat())
    /** The video a link leads to, or null. */
    fun video(link: String): dynamic = YouTube.read(link)?.let { json("id" to it.video, "at" to it.at) }
    fun outside(video: String, at: Int) = YouTube.watch(video, at.toFloat())
    fun problem(n: Int) = YouTube.problem(n)?.let { tongue.say(it) }
    /** The app's shows that are one video. */
    fun shows() = content.shows.filter { it.video != null }.data { json("video" to it.video, "key" to it.title, "title" to tongue.say(it.title), "sub" to tongue.say(it.sub), "notes" to it.notes.joinToString(" · ") { n -> tongue.say(n) }, "phase" to Curriculum.showPhase(it.id, content.metadata), "matches" to (set.effectiveSpectrum in Curriculum.showRegister(it.id, content.metadata))) }
    /** The clips the learner kept, from one [video] or, if it's empty, from all, the latest first. */
    fun scenes(video: String) = store.scenes.values.filter { video.isEmpty() || it.video == video }.sortedWith(compareBy({ -it.day }, { it.video }, { it.from }))
        .data { json("id" to it.id, "video" to it.video, "from" to it.from, "to" to it.to, "title" to tongue.say(it.title), "named" to if (it.title == UNNAMED) "" else it.title, "ask" to it.ask, "note" to it.note) }
    fun keep(video: String, from: Double, to: Double, title: String, ask: String, note: String) = store.keep(Scene(video, from.toFloat(), to.toFloat(), title.ifBlank { UNNAMED }, store.day(), ask, note))
    fun drop(id: String) = store.dropScene(id)

    // ---- Words the learner kept, and bringing them back.
    /** Keeps a word of [line]. [from] is the recording it was in, if it was in one. */
    fun keepWord(word: dynamic, line: dynamic, from: String) { val l = line(line); val s = clips[from]?.segments?.find { it.line.ur == l.ur }
        store.keep(Kept(line(word), l, store.day(), if (s == null) "" else from, s?.start ?: 0f)) }
    fun dropWord(id: String) = store.drop(id)
    fun dueWords(): Array<Any?> = due().filter { it.mode == Mode.WORD }.data { it.phrase.id }
    private fun shown(k: Kept): dynamic { val m = store.memory[k.card]; val today = store.day(); val cue = k.cue(m, today)
        val off = m == null && set.newPerDay == 0
        val back = when { off -> tongue.say("Waiting: new cards are turned off. You can turn them on in My words."); m == null && k.day >= today -> tongue.say("Comes back tomorrow"); m == null -> tongue.say("Waiting for its turn in Recall")
            m.due <= today -> tongue.say("Ready in Recall"); m.due == today + 1 -> tongue.say("Comes back tomorrow"); else -> tongue.say("Comes back in %d days", m.due - today) }
        return json("id" to k.id, "word" to k.word.data(), "line" to k.line.data(), "clip" to k.clip, "meaning" to k.meaning, "back" to back, "off" to off,
            // A sentence that was only recorded isn't here: recordings stay out of backups.
            "own" to if (cue == Cue.OWN) k.own?.text?.ifBlank { null } else null, "gap" to if (cue == Cue.OWN) k.gap() else null,
            "days" to Grade.entries.data { (Fsrs.review(m, it, today).due - today).toInt() }) }
    /** The newest first. */
    fun keptWords(): Array<Any?> = store.kept.values.sortedWith(compareBy({ -it.day }, { it.id })).data { shown(it) }
    fun kept(word: dynamic): dynamic = store.kept[Kept.id(line(word))]?.let { shown(it) }
    /** Where the line a word was met in is said, if that was in a recording whose text is here. */
    fun source(id: String): dynamic = store.kept[id]?.let { k -> Examples.source(k, clips[k.clip]?.takeIf { it.id !in away }) }?.let { json("start" to it.segment.start, "end" to it.segment.end) }
    fun newCardsOn() = store.update { it.copy(newPerDay = Settings().newPerDay) }

    // ---- Recall: phrases and kept words, in one session.
    /** Today's cards, chosen as the app chooses them. Clips from videos aren't recalled here yet. */
    private fun due() = Queue.build(content, store.memory, store.playedDialogues(), store.log().fresh, set.newPerDay, store.day(), unit = set.unit, level = set.level, kept = store.kept,
        phase = set.phase, speakPhase = set.speakPhase, listenOnly = set.listenOnly, spectrum = set.effectiveSpectrum)
    fun recall(): Array<Any?> = due().data { json("key" to it.key, "isNew" to it.isNew) }
    /** How many cards to offer on the start page. None to a first-time visitor, who has not kept, recalled or heard anything. */
    fun recallDue(): Int = if (store.kept.isEmpty() && heard() == 0 && (content.phrases.isEmpty() || store.memory.keys.none { it.substringBefore(':') in content.phrases })) 0 else due().size
    private fun cardOf(key: String): Card? { val id = key.substringBeforeLast(':'); val mode = Mode.entries.find { it.tag == key.substringAfterLast(':') } ?: return null
        val phrase = (if (mode == Mode.WORD) store.kept[id]?.phrase else content.phrases[id]) ?: return null
        return Card(phrase, mode, key !in store.memory) }
    /** What a card asks, in the forms the app would use, or null if it's gone. */
    fun recallCard(key: String): dynamic { val c = cardOf(key) ?: return null
        fun you(l: Line) = l.forSpeaker(set.feminine)
        // Forms such as raha or rahi are the learner's own words, said in a voice to match.
        val line = you(c.phrase.line).let { if ('{' in c.phrase.line.ur) it.copy(man = !set.feminine) else it }
        val plain = words.plain(c.phrase.id)?.let(::you)
        val start = (if (!set.urduOnly) line.ro else if (set.showHi) line.hi else line.ur).split(" ").take(2).joinToString(" ")
        val said = line.data(); said.man = line.man
        return json("mode" to c.mode.name, "id" to c.phrase.id, "line" to said, "note" to line.note, "plain" to plain?.data(), "start" to start,
            "days" to Grade.entries.data { (Fsrs.review(store.memory[key], it, store.day()).due - store.day()).toInt() }) }
    /** [grade] is from 0, again, to 3, easy. One that was missed is asked again the same day, so the card needn't still be due. */
    fun grade(key: String, grade: Int) { val c = cardOf(key) ?: return; val g = Grade.entries[grade]; val known = aim.words
        store.grade(c, g); Lexicon.recalled(store, content.common, c.phrase.line, g, known) }

    // ---- Recordings.
    private val away get() = store.away
    private val built get() = content.clips.filter { it.id !in away }
    /** As in the app: not from places turned off, reported as faulty, or too short. */
    private val library get() = clips.values.filter { it.id !in own && pack[it.id] !in set.placesOff && it.id !in away && it.seconds >= Content.SHORT }
    private val aim get() = Ladder.aim(content, library, store, reach = false)
    /** The first one is always the app's own, as it is on a phone, because those have questions and English. Someone who learns here only never gets through a unit, so the course's order counts only for a learner who came with a backup. */
    private fun today() = Course.recording(content, if (heard() == 0) emptyList() else library, store, if (store.memory.isEmpty() && set.unit.isEmpty()) null else Course.now(content, library, store))
    private fun who(c: Clip) = c.who.split(", ").joinToString(" · ") { if (it[0].isDigit()) "\u2066$it\u2069" else tongue.say(it) }
    private fun row(c: Clip, aim: Aim): dynamic = json("id" to c.id, "name" to tongue.name(c), "who" to who(c), "place" to tongue.say(c.sub), "time" to clock(c.seconds), "seconds" to c.seconds,
        "fit" to aim.fit(c).name, "done" to ("clip:${c.id}" in store.finished), "bytes" to (bytes[c.id] ?: 0), "own" to (c.id in own))

    /** Today's recording, why it was chosen, and what to go on with after it. */
    fun next(): dynamic { val p = today(); val a = aim; val all = Course.about(content, built, library, "")
        return json("today" to row(p.clip, a), "why" to p.why.name, "interest" to tongue.say(p.interest), "place" to tongue.say(Places.shown(set.place)), "ahead" to Course.ahead(p.clip, all, a, store).data { row(it, a) }) }
    private fun about(theme: String) = Course.about(content, built, library, theme)
    private fun title(theme: String) = if (theme.isEmpty()) "All recordings" else content.course.find { it.id == theme }?.title ?: "Everything else"
    fun themes(): Array<Any?> = (content.course.map { it.id } + Course.OTHER).map { it to about(it) }.filter { it.second.isNotEmpty() }
        .data { (id, l) -> json("id" to id, "title" to tongue.say(title(id)), "count" to l.size, "heard" to l.count { "clip:${it.id}" in store.finished }) }
    /** Every recording on [theme], or on any if it's blank, the shortest first, or null if there's no such theme. */
    fun all(theme: String): dynamic { if (theme.isNotEmpty() && (about(theme).isEmpty() || theme != Course.OTHER && content.course.none { it.id == theme })) return null; val a = aim; return json("title" to tongue.say(title(theme)), "rows" to about(theme).data { row(it, a) }) }
    fun has(id: String) = id in clips
    fun row(id: String): dynamic = clips[id]?.let { row(it, aim) }

    /** Takes in a recording's text with its word times, as [beats] makes them, which may be followed by others to draw wrong answers from. */
    fun text(id: String, text: String) { val times = "#$id\n" + text.lineSequence().filter { it.startsWith("~") }.joinToString("\n") { it.drop(1) }
        others[id] = Content.clips(text).also { take(Times.add(it.take(1), times)) }.drop(1) }
    fun ready(id: String) = clips[id]?.segments?.isNotEmpty() == true
    private val others = HashMap<String, List<Clip>>()
    /** Takes in the text of many. */
    fun texts(text: String) = take(Content.clips(text))
    private fun take(l: List<Clip>) = l.forEach { c -> clips[c.id]?.let { was -> clips[c.id] = named.on(c.copy(file = was.file, fromHindi = was.fromHindi, cutInto = was.cutInto)); searches.clear() } }

    /** A recording to practise with. Its questions come in order, their answers shuffled. */
    fun open(id: String): dynamic {
        val c = clips.getValue(id); val s = set
        // As in the app: library lines carry no punctuation, so it would give the answer away.
        val roman = s.roman && !s.showHi && !s.showUr; val hindi = s.showHi
        fun face(l: Line) = (if (roman) l.ro else if (hindi) l.hi else l.ur).replace(Regex("[،۔؟!,।?.]"), "")
        val lines = if (c.questions.isEmpty()) heardLines(c, others[id].orEmpty() + content.clips.filter { others[id].isNullOrEmpty() }) else emptyList()
        val asked = c.questions.map { q -> json("line" to q.line.data(), "right" to tongue.say(q.options[0]), "options" to q.options.shuffled().data { tongue.say(it) }) } +
            lines.map { l -> l.map(::face).let { o -> json("line" to null, "right" to o[0], "options" to o.shuffled().toTypedArray(), "script" to if (roman) "ro" else if (hindi) "hi" else "ur") } }
        val why = if (heard() == 0 || "clip:$id" in store.finished) null else today().takeIf { it.clip.id == id }
        return json("row" to row(c, aim), "ask" to c.ask?.data(), "why" to why?.why?.name, "interest" to tongue.say(why?.interest ?: ""), "place" to tongue.say(Places.shown(set.place)), "hardBefore" to (store.heard[id]?.felt == Felt.HARD),
            "questions" to asked.toTypedArray(), "fromHindi" to c.fromHindi, "lines" to c.segments.data { json("start" to it.start, "end" to it.end, "role" to c.roles.getOrNull(it.speaker)?.let { r -> tongue.say(r) }, "line" to it.line.data()) },
            "vocab" to c.vocab.data { json("line" to it.data(), "simple" to words.plain(it.en)?.data()) })
    }

    // ---- Speaking.
    /** Questions that several people answer, each with their recordings in the order to hear them. One is [finished] as a "round". */
    fun rounds(): Array<Any?> = Rounds.all(content, library, aim).data { r -> json("id" to r.prompt.id, "line" to r.prompt.line.forSpeaker(set.feminine).data(), "clips" to r.clips.map { it.id }.toTypedArray(), "done" to (r.key in store.finished)) }

    // ---- Words.
    /** When each word of a recording's line [n] is said, and where it stands in each script. Empty if only the whole line is timed. */
    fun words(id: String, n: Int): Array<Any?> {
        val s = (clips[id] ?: content.books.find { it.clip.id == id }?.clip)?.segments?.getOrNull(n) ?: return emptyArray(); val said = Times.read(s.beats).map { s.start + it }; if (said.isEmpty()) return emptyArray()
        val (ur, hi, ro) = listOf(s.line.ur, s.line.hi, s.line.ro).map { Follow.map(s.line.hi, it) }
        fun mark(l: List<IntRange?>, i: Int) = l.getOrNull(i)?.let { arrayOf(it.first, it.last + 1) }
        return said.indices.toList().data { i -> json("from" to said[i], "to" to minOf(said.getOrElse(i + 1) { s.end }, s.end), "ur" to mark(ur, i), "hi" to mark(hi, i), "ro" to mark(ro, i)) }
    }
    /** The word at character [at] of [line] as shown in [script], in every script, or null. */
    fun word(line: dynamic, script: String, at: Int): dynamic { val l = line(line); val shown = when (script) { "ur" -> l.ur; "hi" -> l.hi; else -> l.ro }
        return Follow.range(shown, l.ur, at)?.let { Follow.cut(l, it) }?.takeIf { Content.words(it.ur).isNotEmpty() }?.data() }
    /** The dictionary, once its file is here. */
    private var book: Dictionary? = null
    fun book(file: String) {
        val parts = file.split('\u000C')
        book = Dictionary(parts[0], parts.getOrElse(1) { "" })
    }
    /** Words for what was [typed] in any script or in English, the likeliest first, or those spelled much like it when [close]. Null until the dictionary is here. */
    fun look(typed: String): dynamic { val b = book ?: return null; val hits = b.search(typed, 40)
        return json("close" to hits.isEmpty(), "words" to hits.ifEmpty { b.close(typed) }.data { json("line" to it.found.head.line.data(), "gloss" to (it.gloss ?: ""), "kind" to it.found.part.called) }) }
    /** A word's entry in the dictionary, or null. Rude meanings go last there, and [rude] says if that's all there is. */
    fun entry(word: dynamic): dynamic { val b = book; val w = line(word); val f = b?.find(w) ?: return null
        val tw = b.twinsOf(f.head, set.effectiveSpectrum, 4)
        val twIds = tw.mapNotNull { it.head?.id }.toSet()
        return json("head" to if (Dictionary.hiKey(w.hi).ifEmpty { w.ur } != Dictionary.hiKey(f.head.line.hi)) f.head.line.data() else null, "ours" to f.head.ours, "rude" to f.part.senses.all { it.rude },
            "parts" to f.parts.take(2).data { p -> json("kind" to p.called, "senses" to p.senses.take(if (p === f.part) 3 else 1).data { it.shown }) },
            "register" to b.register(f.head),
            "twins" to tw.data { json("line" to it.line.data(), "stop" to it.stop, "band" to it.band) },
            "same" to (b.simpler(f.head) + b.same(f.head)).distinct().filter { it.id !in twIds }.take(3).data { it.line.data() }) }
    /** What the app's own texts say about a word. */
    fun meaning(word: dynamic, line: dynamic): dynamic = Meanings.of(line(word), line(line), content, words).run {
        json("simple" to simple?.data(), "english" to english, "part" to part?.data(), "phrase" to phrase?.line?.data(), "plainLine" to plainLine?.data(), "lineEnglish" to lineEnglish) }
    /** How many of the commonest words the learner is taken to know, for [examples]. */
    fun known() = aim.words
    /** Lines in which people say [word], in Urdu script. [words] takes their "n", and [marks] says where the word stands in them. */
    fun examples(word: String, known: Int): Array<Any?> = Examples.find(word, built + library, content.common, known).data { (c, s) ->
        json("id" to c.id, "n" to c.segments.indexOf(s), "start" to s.start, "end" to s.end, "line" to s.line.data()) }
    /** Where [word], in Urdu script, stands in each script of a [line]. It takes a moment for each, so ask only for lines that are shown. */
    fun marks(line: dynamic, word: String): dynamic { val l = line(line); val at = Examples.spot(l.ur, word)
        fun mark(shown: String) = at?.let { Follow.range(l.ur, shown, it.first) }?.let { arrayOf(it.first, it.last + 1) }
        return json("ur" to mark(l.ur), "hi" to mark(l.hi), "ro" to mark(l.ro)) }
    /** Recordings on [theme] whose title or words hold [query]: their ids, each with the line it was found in, if any. Needs the text of them all. */
    fun find(theme: String, query: String): Array<Any?> = searches.getOrPut(theme) { Search.clips(about(theme)) }.find(query).data { json("id" to it.clip.id, "line" to it.line?.data()) }

    /** Phrases, sayings, routines, and lines picked from the recordings. */
    val more by lazy { WebMore(store, content, clips) { en, args -> tongue.say(en, *args) } }
    /** Listening without stopping, and the short checks. */
    val play by lazy { WebPlay(store, content, { library }) { en, args -> tongue.say(en, *args) } }
    /** Votes on the activities, from what the browser kept of them. */
    fun ratings(saved: String?, keep: (String) -> Unit) = WebRatings(saved, keep, store, { Tally(content, library, store) }) { en, args -> tongue.say(en, *args) }
    val market by lazy { WebMarket(store, content, { aim.words }) { en, args -> tongue.say(en, *args) } }
    /** The learner's own talking and other people's stories. */
    val mine by lazy { WebOwn(store, content, { photos }, { people }, { passed }, { sights }) { en, args -> tongue.say(en, *args) } }
    private var sights = Sights()
    fun sights(saved: String?, persist: (String) -> Unit) { sights = Sights(saved, persist) }
    // The names of the learner's photos have a place of their own in the browser, and the photos another.
    private var photos = DayPhotos()
    fun photos(saved: String?, persist: (String) -> Unit) { photos = DayPhotos(saved, persist) }

    // ---- Speaking report lenses & zero-network report generator.
    fun feedbackLenses(): Array<Any?> {
        val active = Report.lensFor(store.day(), set)
        return Report.FeedbackLens.entries.data { l ->
            json("wire" to l.wire, "label" to tongue.say(l.label), "active" to (l == active))
        }
    }
    fun makeReport(text: String, promptId: String, lensWire: String): String {
        val prompt = content.prompts.find { it.id == promptId }?.line ?: Telling.DAY.line
        val chosen = Report.FeedbackLens.entries.find { it.wire == lensWire } ?: Report.lensFor(store.day(), set, text)
        val temp = Telling(id = 0, day = store.day(), seconds = 0f, text = text, round = promptId)
        return Report.of(temp, prompt, set, store.kept.values, { en, args -> tongue.say(en, *args) }, chosen)
    }

    // ---- Intermediate "Key words first" anchors (Stage 2 / Stage 5 only).
    fun clipAnchors(id: String): Array<Any?> {
        val c = clips[id] ?: return emptyArray()
        return Anchors.of(c.segments.map { it.line }, content.common, maxWords = 3).data { it.data() }
    }

    // ---- Stateless Barrier information-gap games (/partner).
    fun barrierGames(): Array<Any?> = BarrierKind.entries.data { k ->
        json("wire" to k.wire, "title" to tongue.say(k.title), "sub" to tongue.say(k.sub), "scene" to k.scene, "done" to ("barrier:${k.wire}" in store.finished))
    }
    private var halfArt: Drawings? = null
    fun hasHalves() = halfArt != null
    /** What the games with things to arrange, draw or tell apart take: places.txt, halves.txt, and what [halfDrawings] cut out for them. */
    fun loadHalves(places: String, text: String, art: String) { content.halves(places, text); halfArt = Drawings(art) }
    /** Picks written as "0:under_table", with spaces between. */
    private fun picks(s: String) = s.split(' ').filter { ':' in it }.associate { it.substringBefore(':').toInt() to it.substringAfter(':') }
    /** The pictures of such a game and what can be done with them, or null for the others. "whole" is how it should be, and "across" what the other side sees. */
    private fun half(b: BarrierBoard, r: BarrierRole): dynamic {
        val art = halfArt ?: return null; if (!b.kind.scene) return null; val scene = b.scene
        fun other() = when (r) { BarrierRole.PEER_A -> BarrierRole.PEER_B; BarrierRole.PEER_B -> BarrierRole.PEER_A; BarrierRole.HELPER -> BarrierRole.LEARNER; BarrierRole.LEARNER -> BarrierRole.HELPER }
        return json("spots" to (scene?.board?.places.orEmpty()).data { json("id" to it.id, "x" to it.spot.x, "y" to it.spot.y) },
            "things" to (if (b.kind == BarrierKind.PLACE) b.slots.filter { b.asksSlot(r, it.index) } else emptyList()).data { json("slot" to it.index, "svg" to art.picture(b.thing(it.index).drawn).svg()) },
            "standing" to { p: String -> b.standing(r, picks(p)).keys.map { it.id }.toTypedArray() },
            "svg" to { p: String, which: String -> (if (scene == null) b.drawing(if (which == "across") other() else r, art, whole = which == "whole") else scene.board.picture(art, if (which == "across") scene.across(r) else b.standing(r, picks(p), whole = which == "whole"))).svg() },
            "mark" to { p: String, id: String -> b.mark(picks(p), id)?.let { (slot, at) -> json("slot" to slot, "at" to at) } },
            "right" to { p: String -> b.right(r, picks(p)) },
            "facts" to b.facts(r).data { json("label" to it.label.data(), "line" to it.line.data()) },
            "both" to { id: String -> scene?.let { x -> x.board.places.find { it.id == id }?.let { site -> arrayOf<dynamic>(x.line(x.of(r), site).data(), x.line(x.across(r), site).data()) } } })
    }
    fun barrierDecode(hash: String): dynamic = Barrier.decodeHash(hash)?.let {
        json("game" to it.game.wire, "seed" to it.seed, "role" to it.role.wire, "script" to it.script, "byEar" to it.byEar, "round" to it.round)
    }
    /** Whether the game in an address needs [loadHalves]. */
    fun barrierScene(hash: String) = Barrier.decodeHash(hash)?.game?.scene == true
    fun barrierEncode(kindWire: String, seed: Int, roleWire: String, script: String, byEar: Boolean, round: Int): String {
        val k = BarrierKind.of(kindWire) ?: BarrierKind.GRID16
        val r = BarrierRole.of(roleWire) ?: BarrierRole.HELPER
        return Barrier.encodeHash(PartnerLink(k, seed, r, if (script == "ur") "ur" else "hi", byEar, round))
    }
    fun barrierBoard(kindWire: String, seed: Int, round: Int, roleWire: String): dynamic {
        val k = BarrierKind.of(kindWire) ?: BarrierKind.GRID16
        val r = BarrierRole.of(roleWire) ?: BarrierRole.LEARNER
        val b = Barrier.build(k, seed, round, content.halves)
        return json(
            "half" to half(b, r),
            "kind" to b.kind.wire,
            "title" to tongue.say(b.kind.title),
            "seed" to b.seed,
            "round" to b.round,
            "badge" to json("n" to b.badge.roundNumber, "pic" to b.badge.pic, "word" to b.badge.word.data()),
            "tiles" to b.tiles.toTypedArray(),
            "helperCue" to b.helperCue.data(),
            "learnerCue" to b.learnerCue.data(),
            "slots" to b.slots.data { sl ->
                json(
                    "index" to sl.index,
                    "label" to sl.label.data(),
                    "pic" to (sl.pic ?: ""),
                    "knows" to b.knowsSlot(r, sl.index),
                    "asks" to b.asksSlot(r, sl.index),
                    "answer" to sl.answer,
                    "answerLine" to sl.answerLine.data(),
                    "detail" to sl.detailLine.data(),
                    "choices" to sl.choices.data { (code, line) -> json("code" to code, "line" to line.data()) },
                )
            },
        )
    }
    fun barrierDone(kindWire: String) {
        BarrierKind.of(kindWire)?.let { Barrier.keep(store, it) }
    }

    // ---- Phase 6 Needs Matrix, Stage A -> B sprints, and 90-day lifestyle check-in.
    fun sprintState(): dynamic {
        val sp = store.sprint
        val active = Sprints.activeDomain(sp)
        val today = store.day()
        return json(
            "active" to active.id,
            "doneCount" to store.finished.keys.count { it.startsWith("sprint:") },
            "stageA" to Sprints.STAGE_A_STEPS.mapIndexed { i, label -> json("index" to i, "label" to tongue.say(label), "done" to (i in sp.stageA)) }.toTypedArray(),
            "stageB" to Sprints.STAGE_B_STEPS.mapIndexed { i, label -> json("index" to i, "label" to tongue.say(label), "done" to (i in sp.stageB)) }.toTypedArray(),
            "gapNote" to sp.gapNote,
            "habit" to sp.habit,
            "lastCheckinDays" to (store.finished["un6:checkin"]?.let { (today - it).toInt() } ?: -1),
            "checkinDue" to Sprints.checkinDue(store.finished, today),
            "domains" to Sprints.ranked(sp).data { (d, r) ->
                json(
                    "id" to d.id,
                    "title" to tongue.say(d.title),
                    "line" to d.line.data(),
                    "freq" to r.freq,
                    "imp" to r.imp,
                    "skill" to r.skill,
                    "priority" to r.priority,
                    "active" to (d.id == active.id),
                )
            },
        )
    }
    fun rateSprintDomain(id: String, freq: Int, imp: Int, skill: Int) {
        if (Sprints.DOMAINS.none { it.id == id }) return
        val sp = store.sprint
        val next = sp.ratings + (id to DomainRating(freq.coerceIn(1, 5), imp.coerceIn(1, 5), skill.coerceIn(1, 5)))
        store.saveSprint(sp.copy(ratings = next))
    }
    fun focusSprintDomain(id: String) {
        if (Sprints.DOMAINS.none { it.id == id }) return
        store.saveSprint(store.sprint.copy(activeDomain = id))
    }
    fun toggleSprintStep(stage: String, idx: Int, on: Boolean) {
        val sp = store.sprint
        val active = Sprints.activeDomain(sp).id
        if (stage == "A") {
            if (idx !in Sprints.STAGE_A_STEPS.indices) return
            store.saveSprint(sp.copy(activeDomain = active, stageA = if (on) sp.stageA + idx else sp.stageA - idx))
        } else if (stage == "B") {
            if (idx !in Sprints.STAGE_B_STEPS.indices) return
            store.saveSprint(sp.copy(activeDomain = active, stageB = if (on) sp.stageB + idx else sp.stageB - idx))
        }
    }
    fun setSprintNotes(gapNote: String, habit: String) {
        store.saveSprint(store.sprint.copy(gapNote = gapNote.take(240), habit = habit.take(240)))
    }
    fun finishSprint(domainId: String) {
        if (Sprints.DOMAINS.none { it.id == domainId }) return
        store.finish("sprint:$domainId")
        store.saveSprint(store.sprint.copy(activeDomain = domainId, stageA = emptySet(), stageB = emptySet(), gapNote = ""))
    }
    fun checkinUn6(habit: String) {
        store.finish("un6:checkin")
        store.saveSprint(store.sprint.copy(habit = habit.trim().take(240)))
    }
}

/** For building the web version: a pack's clips.txt as lines for [Web]'s index, given how each is spoken, from pace.txt, and the size of its file. */
@JsExport
fun lines(clips: String, common: String, pace: String, bytes: (String) -> Int, readings: String = ""): Array<String> {
    val rank = Common(common, readings)
    val spoken = pace.lines().filter { it.isNotBlank() }.associate { it.substringBefore(" ") to "/" + it.substringAfter(" ").replace(" ", "/") }
    return Content.clips(clips).filter { it.seconds >= Content.SHORT }.map { c -> "#" + (listOf(c.id, "${c.need(rank)}${spoken[c.id] ?: ""}", "${bytes(c.id)}", c.title, c.sub, c.who, "${c.seconds}") + c.roles).joinToString("|") + c.ask?.let { "\n?${c.id}|${it.ur}" }.orEmpty() + c.cutFrom?.let { "\n<${c.id}|$it" }.orEmpty() }.toTypedArray()
}

/** For building the web version: a pack's file of word times as lines to add to each recording's text, by its id. Versions from before word times pass over them. */
@JsExport
fun beats(times: String): dynamic = json(*Times.parse(times).map { (id, rows) -> id to rows.joinToString("") { "~$it\n" } }.toTypedArray())

/** For building the web version: only the drawings that the boards in [places] are made of. */
@JsExport
fun boardDrawings(places: String, art: String, more: String) = Drawings.only(Board.readAll(places).flatMap { it.drawn }.toSet(), art, more)
/** The same for the maps. */
@JsExport
fun mapDrawings(maps: String, art: String, more: String) = Drawings.only(TownMap.readAll(maps).flatMap { it.drawn }.toSet(), art, more)
/** The same for the games with a hidden half, which use some of those boards. */
@JsExport
fun halfDrawings(places: String, halves: String, art: String, more: String) = Board.readAll(places).let { b -> Drawings.only(b.flatMap { it.drawn }.toSet() + Halves(halves, b).drawn, art, more) }
/** For building the web version: the app's drawings as SVG pictures, by name. */
@JsExport
fun drawings(art: String, more: String): dynamic = json(*Art(art, more).pictures.map { (name, p) -> name to p.svg() }.toTypedArray())

/** The levels a learner can choose from, with what each can do. */
@JsExport
fun levels(): Array<Array<String>> = LEVELS.map { arrayOf(it.first, it.second) }.toTypedArray()

/** The six roadmap phases (number, title, canDo, summary). */
@JsExport
fun phases(): Array<Array<String>> = Phase.entries.map { arrayOf("${it.number}", it.title, it.canDo, it.summary) }.toTypedArray()

/** The five discrete Hindi–Urdu spectrum stops (stop, label, sub). */
@JsExport
fun spectra(): Array<Array<String>> = Spectrum.entries.map { arrayOf("${it.stop}", it.label, it.sub) }.toTypedArray()
