@file:OptIn(ExperimentalJsExport::class)
package app.guftagu

import app.guftagu.Reading.plain
import kotlin.js.json

private fun Line.data(): dynamic = json("ur" to ur, "hi" to hi, "ro" to ro, "en" to en)
private fun <T> List<T>.data(f: (T) -> Any?): Array<Any?> = map(f).toTypedArray()
private fun line(d: dynamic) = Line(d.ur as String, d.hi as String, d.ro as String, (d.en ?: "") as String)

/**
 * What the web version (web/) sees of the shared code: plain values in and out, and no rules of its own.
 * [read] gives a content file by name. [index] lists the packs' recordings without their text, one a line, as [lines] makes it; the text of each comes with [text] or [texts] once it's wanted.
 */
@JsExport
class Web(read: (String) -> String, index: String, labels: String, saved: String?, today: () -> Double, persist: (String) -> Unit) {
    private val content = Content(read)
    private val store = Store(saved, { today().toLong() }, persist)
    private var words = Words("")
    private val named = Labels(labels)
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
                else -> { val c = Clip(p[0], 0, p[3], p[4], p[5], p[6].toFloat(), p.drop(7), emptyList(), emptyList(), emptyList(), file = "$at/${p[0]}.ogg", fromHindi = hindi)
                    clips[p[0]] = named.on(c).also { it.needed = p[1].substringBefore("/").toInt() }; p[1].split("/").let { if (it.size == 3) content.pace[p[0]] = Pace(it[1].toFloat(), it[2].toInt()) }; bytes[p[0]] = p[2].toInt(); pack[p[0]] = title }
            }
        }
    }

    // ---- What the learner has chosen, and the words on screen.
    private val set get() = store.settings
    private val tongue get() = Tongue(words, set.urduOnly, set.appInHi, set.hindiFirst)
    /** Takes in urdu.txt and optional natural hindi.txt overrides for No English and meanings. */
    fun tongues(file: String, hindi: String = "") { words = Words(file, hindi) }
    fun say(en: String, args: Array<Any>) = tongue.say(en, *args)
    fun settings(): dynamic = set.run { json("ur" to showUr, "hi" to showHi, "ro" to roman, "only" to urduOnly, "level" to level, "readsHi" to readsHi, "readsUr" to readsUr, "welcomed" to welcomed, "woman" to feminine,
        "phase" to effectivePhase, "speakPhase" to effectiveSpeakPhase, "listenOnly" to listenOnly, "spectrum" to effectiveSpectrum, "hindiFirst" to hindiFirst,
        "app" to if (!urduOnly) "en" else if (appInHi) "hi" else "ur") }
    /** [level] from 1 to 4. */
    fun level(level: Int) = store.update { it.copy(level = level) }
    /** Moves the five-stop Hindi–Urdu spectrum slider (0..4). */
    fun spectrum(stop: Int) = store.update { it.withSpectrum(stop) }
    /** Sets the learner's roadmap phase (1..6) and pins it. */
    fun phase(p: Int) = store.update { it.withPhase(p, pinned = true) }
    /** Turns ALG listening-only start on or off. */
    fun listenOnly(on: Boolean) = store.update { it.copy(listenOnly = on) }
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
    fun hasRounds() = content.prompts.isNotEmpty()
    fun loadRounds(file: String) = content.prompts(file)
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
        return json("card" to card(s),
            "panels" to s.panels.data { json("index" to it.index, "pic" to it.image.removePrefix("strips/"), "line" to it.line.data(), "cue" to it.cue.data()) },
            "order" to s.shuffledOrder(kotlin.random.Random(seed)).toTypedArray()) }
    fun stripped(id: String, right: Array<Int>, wrong: Array<Int>) { val s = content.strips.first { it.id == id }; s.keep(store, content.common, aim.words, right.map { s.panels[it].line }, wrong.map { s.panels[it].line }) }
    // ---- Daily phonemic acuity suite (Phase 1B).
    fun hasPhonemes() = content.phonemes.isNotEmpty()
    fun loadPhonemes(file: String) = content.phonemes(file)
    fun phonemes() = content.phonemes.sortedBy { if (set.effectiveSpectrum in Curriculum.phonemeRegister(it, content.metadata)) 0 else 1 }.data {
        json("id" to it.id, "title" to tongue.say(it.title), "cue" to tongue.say(it.cue), "done" to ("phonemes:${it.id}" in store.finished))
    }
    fun phonemePack(id: String, seed: Int): dynamic {
        val p = content.phonemes.find { it.id == id } ?: return null
        val steps = p.session(seed, set.noReading)
        return json(
            "id" to p.id,
            "title" to tongue.say(p.title),
            "cue" to tongue.say(p.cue),
            "sideA" to p.sideA.data(),
            "sideB" to p.sideB.data(),
            "steps" to steps.data { st ->
                json(
                    "kind" to st.kind.name,
                    "first" to st.first.data(),
                    "second" to st.second?.data(),
                    "a" to st.pair.a.data(),
                    "b" to st.pair.b.data(),
                    "answer" to st.answerIndex,
                )
            },
        )
    }
    fun phonemeDone(id: String, right: Array<dynamic>, wrong: Array<dynamic>) {
        val p = content.phonemes.first { it.id == id }
        p.keep(store, content.common, aim.words, right.map(::line), wrong.map(::line))
    }
    // ---- Structured input sets (Phase 1B-2A: Listen and point).
    fun hasSi() = content.structuredInput.isNotEmpty()
    fun loadSi(file: String) = content.structuredInput(file)
    fun siSets() = content.structuredInput.sortedBy { if (Curriculum.siPhase(it, content.metadata) <= set.effectivePhase) 0 else 1 }.data {
        json("id" to it.id, "title" to tongue.say(it.title), "sub" to tongue.say(it.sub), "pic" to it.cover, "category" to it.category.wire, "done" to ("si:${it.id}" in store.finished))
    }
    fun siSession(id: String, seed: Int): dynamic {
        val s = content.structuredInput.find { it.id == id } ?: return null
        val rounds = s.session(seed)
        return json(
            "id" to s.id,
            "title" to tongue.say(s.title),
            "sub" to tongue.say(s.sub),
            "category" to s.category.wire,
            "rounds" to rounds.data { r ->
                json(
                    "line" to r.promptLine.data(),
                    "target" to r.targetTileId,
                    "choices" to r.choices.toTypedArray(),
                    "answer" to r.answerIndex,
                )
            },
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
        return json("card" to card(s), "preview" to if (set.urduOnly) "" else content.previewOf(s), "lines" to s.lines.data { json("line" to it.data()) }, "vocab" to s.vocab.data { json("line" to it.data(), "simple" to words.plain(it.en)?.data()) },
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
        val key = content.allStories.size * 31 + (if (set.feminine) 1 else 0)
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
    fun shows() = content.shows.filter { it.video != null }.data { json("video" to it.video, "key" to it.title, "title" to tongue.say(it.title), "sub" to tongue.say(it.sub), "phase" to Curriculum.showPhase(it.id, content.metadata), "matches" to (set.effectiveSpectrum in Curriculum.showRegister(it.id, content.metadata))) }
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
    fun recallDue(): Int = if (store.kept.isEmpty() && heard() == 0 && store.memory.keys.none { it.substringBefore(':') in content.phrases }) 0 else due().size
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
    private fun take(l: List<Clip>) = l.forEach { c -> clips[c.id]?.let { was -> clips[c.id] = named.on(c.copy(file = was.file, fromHindi = was.fromHindi)); searches.clear() } }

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

    // ---- Practising with someone, on one phone.
    /** A new session's subject. Keep it for as long as the session lasts, since what it teaches changes the choice. */
    fun togetherAbout(seed: Int): String = Together.choose(store, seed).joinToString(" ")
    /** Whether the learner is taken to know nothing yet. */
    fun togetherNone() = set.effectivePhase == 1 && TOGETHER !in store.finished
    private fun session(about: String, seed: Int, none: Boolean, listenOnly: Boolean, taps: String) = taps.fold(Together.plan(about.split(" "), seed, none, listenOnly)) { t, c -> t.tap(c == '1') }
    /** Where the session stands after [taps], a "1" or a "0" for each: what to do now, or nothing in "step" once it's over. */
    fun together(about: String, seed: Int, none: Boolean, listenOnly: Boolean, taps: String): dynamic { val now = session(about, seed, none, listenOnly, taps)
        fun gist(l: Line) = if (!set.urduOnly) l.en else if (set.appInHi) l.hi else l.ur
        return json("knew" to now.knew.data { it.data() }, "notYet" to now.notYet.data { it.data() }, "done" to now.done, "left" to now.left, "step" to now.step?.let { s ->
            json("part" to s.part.name, "checked" to s.part.checked, "helper" to s.helper.data(), "tip" to TIPS.getValue(s.part).data(), "learner" to gist(s.learner), "picture" to s.picture, "among" to s.among.toTypedArray(),
                "word" to s.word.data(), "meaning" to (if (s.part == Doing.DO) Together.COMMANDS.first { "do:${it.first}" == s.id }.second.second else s.word).data()) }) }
    /** Remembers which words the learner knew. */
    fun keepTogether(about: String, seed: Int, none: Boolean, listenOnly: Boolean, taps: String) = session(about, seed, none, listenOnly, taps).keep(store, content.common)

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
        json("wire" to k.wire, "title" to tongue.say(k.title), "sub" to tongue.say(k.sub), "done" to ("barrier:${k.wire}" in store.finished))
    }
    fun barrierDecode(hash: String): dynamic = Barrier.decodeHash(hash)?.let {
        json("game" to it.game.wire, "seed" to it.seed, "role" to it.role.wire, "script" to it.script, "byEar" to it.byEar, "round" to it.round)
    }
    fun barrierEncode(kindWire: String, seed: Int, roleWire: String, script: String, byEar: Boolean, round: Int): String {
        val k = BarrierKind.of(kindWire) ?: BarrierKind.GRID16
        val r = BarrierRole.of(roleWire) ?: BarrierRole.HELPER
        return Barrier.encodeHash(PartnerLink(k, seed, r, if (script == "ur") "ur" else "hi", byEar, round))
    }
    fun barrierBoard(kindWire: String, seed: Int, round: Int, roleWire: String): dynamic {
        val k = BarrierKind.of(kindWire) ?: BarrierKind.GRID16
        val r = BarrierRole.of(roleWire) ?: BarrierRole.LEARNER
        val b = Barrier.build(k, seed, round)
        return json(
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
}

/** For building the web version: a pack's clips.txt as lines for [Web]'s index, given how each is spoken, from pace.txt, and the size of its file. */
@JsExport
fun lines(clips: String, common: String, pace: String, bytes: (String) -> Int): Array<String> {
    val rank = common.lines().filter { it.isNotBlank() }.mapIndexed { i, w -> w to i }.toMap()
    val spoken = pace.lines().filter { it.isNotBlank() }.associate { it.substringBefore(" ") to "/" + it.substringAfter(" ").replace(" ", "/") }
    return Content.clips(clips).filter { it.seconds >= Content.SHORT }.map { c -> "#" + (listOf(c.id, "${c.need(rank)}${spoken[c.id] ?: ""}", "${bytes(c.id)}", c.title, c.sub, c.who, "${c.seconds}") + c.roles).joinToString("|") + c.ask?.let { "\n?${c.id}|${it.ur}" }.orEmpty() }.toTypedArray()
}

/** For building the web version: a pack's file of word times as lines to add to each recording's text, by its id. Versions from before word times pass over them. */
@JsExport
fun beats(times: String): dynamic = json(*Times.parse(times).map { (id, rows) -> id to rows.joinToString("") { "~$it\n" } }.toTypedArray())

/** For building the web version: the app's drawings as SVG pictures, by name. */
@JsExport
fun drawings(art: String): dynamic { fun hex(c: Long) = "#" + (c and 0xFFFFFF).toString(16).padStart(6, '0')
    return json(*Art(art).pictures.map { (name, p) -> name to """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 120 80"><path fill="${hex(p.back)}" d="M0 0h120v80H0z"/>""" + p.shapes.joinToString("") { s ->
        if (s.width == 0f) """<path fill="${hex(s.color)}" d="${s.path}"/>""" else """<path fill="none" stroke="${hex(s.color)}" stroke-width="${s.width}" stroke-linecap="round" stroke-linejoin="round" d="${s.path}"/>""" } + "</svg>" }.toTypedArray()) }

/** What the helper of a [Together] session is told, apart from the steps. */
@JsExport
fun helperSays(): dynamic = json("hello" to Say.HELLO.data(), "helper" to Say.HELPER.data(), "tap" to Say.TAP.data(), "yes" to Say.YES.data(), "no" to Say.NO.data(), "next" to Say.NEXT.data(), "listen" to Say.LISTEN.data(), "thanks" to Say.THANKS.data())
/** What a learner can say to keep things going. */
@JsExport
fun rescue(): Array<Any?> = Together.RESCUE.data { it.data() }

/** The levels a learner can choose from, with what each can do. */
@JsExport
fun levels(): Array<Array<String>> = LEVELS.map { arrayOf(it.first, it.second) }.toTypedArray()

/** The six roadmap phases (number, title, canDo, summary). */
@JsExport
fun phases(): Array<Array<String>> = Phase.entries.map { arrayOf("${it.number}", it.title, it.canDo, it.summary) }.toTypedArray()

/** The five discrete Hindi–Urdu spectrum stops (stop, label, sub). */
@JsExport
fun spectra(): Array<Array<String>> = Spectrum.entries.map { arrayOf("${it.stop}", it.label, it.sub) }.toTypedArray()
