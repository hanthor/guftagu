@file:OptIn(ExperimentalJsExport::class)
package app.guftagu

import kotlin.js.json

/** What the web version sees of the phrases, the sayings, the routines, the shows outside the app, and the lines picked by hand from the recordings. Like [Web], it has no rules of its own. */
@JsExport
class WebMore internal constructor(private val store: Store, private val content: Content, private val clips: Map<String, Clip>, private val say: (String, Array<Any>) -> String) {
    private val set get() = store.settings
    private fun tr(en: String, vararg args: Any) = say(en, arrayOf(*args))
    private fun Line.data(): dynamic = json("ur" to ur, "hi" to hi, "ro" to ro, "en" to en, "man" to man)
    private fun <T> Collection<T>.data(f: (T) -> Any?): Array<Any?> = map(f).toTypedArray()
    private fun you(l: Line) = l.forSpeaker(set.feminine)
    /** The learner's own words, in the voice of a man or a woman to match them. */
    private fun mine(l: Line) = you(l).copy(man = !set.feminine)
    private fun gist(l: Line) = you(l).let { if (!set.urduOnly) it.en else if (set.appInHi) it.hi else it.ur }
    private fun done(key: String) = key in store.finished
    fun finish(key: String) = store.finish(key)

    // ---- Phrases by what they are for.
    fun decks(): Array<Any?> = content.decks.data { d -> val met = d.phrases.count { "${it.id}:L" in store.memory }
        json("id" to d.id, "title" to tr(d.title), "sub" to tr(d.sub), "met" to tr("Met %d of %d", met, d.phrases.size), "done" to (met == d.phrases.size)) }
    fun deck(id: String): dynamic = content.decks.find { it.id == id }?.let { d ->
        json("title" to tr(d.title), "phrases" to d.phrases.data { p -> val l = if ('{' in p.line.ur) mine(p.line) else you(p.line); json("line" to l.data(), "note" to if (set.urduOnly) "" else l.note) }) }

    // ---- Proverbs, each with a moment it fits.
    fun hasReal() = content.real.proverbs.isNotEmpty()
    fun loadReal(file: String) = content.real(file)
    /** The one for today, or [skip] after it. */
    fun saying(skip: Int): dynamic { val all = content.real.proverbs; val x = all[((store.day() + skip) % all.size).toInt()]
        return json("id" to x.id, "moment" to x.moment.data(), "line" to x.line.data(), "meaning" to gist(x.meaning)) }
    fun saidIt(id: String) { store.finish("say:$id"); store.finish("sayings") }

    // ---- Something made or done by hand: do it as told, say it while doing it, then teach somebody.
    fun hasMakes() = content.makes.isNotEmpty()
    fun loadMakes(file: String) = content.makes(file)
    private val parts = listOf(
        Triple("do", "Do it as you're told", "Listen and do each step, in the kitchen or with your hands in the air."),
        Triple("say", "Say it as you do it", "Now you're the one talking: say what you're doing."),
        Triple("teach", "Teach somebody who gets it wrong", "A younger cousin is trying it. Put him right before things go wrong."))
    fun makes(): Array<Any?> = content.makes.data { m -> json("id" to m.id, "label" to tr(m.label), "sub" to tr(if (m.id == "chai") "Do it as you're told, say it as you do it, then teach somebody" else "Everyday routine in short steps"), "done" to parts.all { done(m.finishKey(it.first)) }, "pic" to Art.of("make:${m.id}")) }
    fun make(id: String): dynamic = content.makes.find { it.id == id }?.let { m ->
        json("label" to tr(m.label), "title" to m.title.data(), "needs" to m.needs.data(), "listenOnly" to set.listenOnly,
            "parts" to parts.data { (p, title, sub) -> json("id" to p, "title" to tr(title), "sub" to tr(if (p == "teach" && m.id == "chai") "A younger cousin is making it. Put him right before the tea is ruined." else sub), "done" to done(m.finishKey(p)), "key" to m.finishKey(p),
                "over" to tr(if (m.id == "chai") { if (p == "teach") "The tea is saved." else "The tea is ready." } else if (p == "teach") "Saved just in time." else "All done."),
                // What is heard, what is shown to say something about, and one way to say it.
                "steps" to when (p) { "do" -> m.steps.data { json("hear" to it.told.data()) }; "say" -> m.steps.data { json("cue" to it.cue.data(), "say" to mine(it.doing).data()) }; else -> m.slips.data { json("hear" to it.wrong.data(), "say" to mine(it.right).data()) } },
                "last" to if (p == "teach") you(m.thanks).data() else null) }) }

    // ---- What people really say: on the phone, to ask or refuse, and with one form.
    private fun of(kind: String) = when (kind) { "keep" -> content.real.talk; "act" -> content.real.acts; else -> content.real.forms }
    private fun least(kind: String) = when (kind) { "keep" -> Real.TALK; "act" -> Real.ACT; else -> Real.FORM }
    /** Where the words at [part] of the Urdu stand in each script. */
    private fun marks(line: Line, part: IntRange): dynamic {
        fun at(s: String): Array<Int>? { val all = Follow.words(line.ur).filter { it.first in part }.mapNotNull { if (s.isEmpty()) null else Follow.range(line.ur, s, it.first) }; return if (all.isEmpty()) null else arrayOf(all.minOf { it.first }, all.maxOf { it.last } + 1) }
        return json("ur" to arrayOf(part.first, part.last + 1), "hi" to at(line.hi), "ro" to at(line.ro))
    }
    private fun Spoken.data(): dynamic = json("from" to from, "to" to to, "line" to line.data())
    /** The sets of one [kind]: "keep", "act" or "form". The forms the learner has tried for and missed come first, with what they wanted to say. */
    fun sets(kind: String): Array<Any?> {
        val here = of(kind).filter { Real.here(it, clips).size >= least(kind) }; val reached = if (kind == "form") Reaches.of(store, here.map { it.id }) else emptyList()
        return here.sortedBy { s -> reached.indexOfFirst { it.form == s.id }.let { if (it < 0) reached.size else it } }.data { s -> val r = reached.find { it.form == s.id }
            json("id" to s.id, "title" to gist(s.title), "done" to done("$kind:${s.id}"), "reached" to (r != null), "sub" to when { r == null || set.urduOnly && r.said.isNotEmpty() -> tr("%d lines", Real.here(s, clips).size); r.said.isEmpty() -> tr("This stopped you while you were listening."); else -> tr("You wanted to say:") + " " + r.said }) }
    }
    fun set(kind: String, id: String): dynamic = of(kind).find { it.id == id }?.let { s -> val here = Real.here(s, clips); if (here.isEmpty()) return null
        json("title" to gist(s.title), "notice" to gist(s.notice), "task" to you(s.task).data(), "round" to if (kind == "form") "form-$id" else "",
            "lines" to here.data { (l, c) -> json("clip" to c.id, "place" to tr(c.sub), "who" to if (l.who.isEmpty()) "" else tr(l.who), "before" to l.before?.data(), "said" to l.said.data(), "mark" to l.mark?.let { marks(l.said.line, it) }) },
            "contrasts" to (if (kind == "form") Frames.of(id)?.contrasts.orEmpty() else emptyList()).mapIndexed { i, x -> val right = gist(x.rightOption); val foil = gist(x.foilOption)
                json("key" to Snags.form(id, i), "spoken" to x.spoken.data(), "prompt" to gist(x.prompt), "right" to right, "options" to if ((id.hashCode() + i) and 1 == 0) arrayOf(right, foil) else arrayOf(foil, right)) }.toTypedArray()) }

    // ---- Podcasts and programmes to listen to somewhere else, and talk about here.
    fun shows(): Array<Any?> = content.shows.filter { it.video == null }.sortedBy { Curriculum.showPhase(it.id, content.metadata) }.data { json("id" to it.id, "title" to tr(it.title), "sub" to tr(it.sub), "done" to done("show:${it.id}")) }
    fun show(id: String): dynamic = content.shows.find { it.id == id && it.video == null }?.let { s ->
        json("title" to tr(s.title), "sub" to tr(s.sub), "url" to s.url, "single" to s.single, "notes" to s.notes.joinToString(" · ") { tr(it) }, "questions" to s.questions(store.day()).data { it.data() }) }

    // ---- One thing said to four people, and recordings by where they were made.
    fun moments(): Array<Any?> = Ways.all.data { json("id" to it.id, "title" to gist(it.title), "done" to done(it.key)) }
    fun nextMoment(): dynamic = Ways.next(store.finished.keys)?.let { json("id" to it.id, "title" to gist(it.title)) }
    /** One of them, with its four lines in the order to hear them in, which changes with [seed]. */
    fun moment(id: String, seed: Int): dynamic = Ways.find(id)?.let { m -> val order = m.order(seed)
        json("key" to m.key, "title" to m.title.data(), "notice" to m.notice.data(), "listenOnly" to set.listenOnly,
            "people" to Hearer.entries.data { h -> val line = you(m.to(h)); json("label" to tr(h.label), "line" to line.data(), "pic" to h.picture(line), "at" to order.indexOf(h)) }) }
    private fun count(n: Int) = if (n == 1) tr("1 recording") else tr("%d recordings", n)
    /** The settings that have recordings here. */
    fun settings(): Array<Any?> = Ways.sorted(clips.values, store.finished.keys).entries.data { (w, l) -> json("id" to w.id, "label" to tr(w.label), "pic" to w.picture, "count" to count(l.size)) }
    fun setting(id: String): dynamic = Ways.setting(id)?.let { w -> val l = Ways.sorted(clips.values, store.finished.keys)[w].orEmpty()
        json("id" to w.id, "label" to tr(w.label), "count" to count(l.size), "notice" to Ways.notice(w).data(), "clips" to l.map { it.id }.toTypedArray()) }
    /** Where a recording was made, if it shows that. [mark] is what came with its text, which saves fetching all of ways.txt for one word. */
    fun settingOf(id: String, mark: String?): dynamic = clips[id]?.let { c -> Ways.of(c) { mark?.let(Ways::setting) } }?.let { json("id" to it.id, "label" to tr(it.label)) }

    // ---- Things for adults to read alone.
    private fun row(r: Read): dynamic = json("id" to r.id, "title" to gist(r.title), "done" to done(r.key), "facts" to listOfNotNull(tr(r.kind.label), tr("Words: %d", r.words), when (r.side) { "hi" -> tr("In formal Hindi"); "ur" -> tr("In literary Urdu"); else -> null }).joinToString(" · "))
    fun reads(): Array<Any?> = ReadStep.entries.data { s -> json("label" to tr(s.label), "sub" to tr(s.sub), "reads" to Reads.of(s).data { row(it) }) }
    fun nextRead(): dynamic = Reads.next(store.finished.keys)?.let { row(it) }
    fun read(id: String): dynamic = Reads.find(id)?.let { r -> val d = row(r); d.key = r.key; d.line = r.title.data(); d.lines = r.lines.data { it.data() }; d.from = r.from?.let { gist(it) }; d }
    /** Once it's read: what was kept from it, and what to read next. */
    fun readOver(id: String): dynamic = Reads.find(id)?.let { r -> json("kept" to r.kept(store.kept.values).data { k -> json("word" to k.word.data(), "line" to k.line.data(), "meaning" to k.meaning) },
        "choices" to Reads.choices(r, store.finished.keys).data { (label, to) -> val d = row(to); d.label = tr(label); d }) }

    // ---- Films and serials outside the app, scene by scene with a helper.
    private fun facts(f: Film) = listOfNotNull(f.year.toString(), tr(f.kind.label), f.length?.let { (text, n) -> tr(text, n) }).joinToString(" · ")
    fun filmSteps(): Array<Any?> = FilmStep.entries.data { json("title" to tr(it.label), "sub" to tr(it.sub)) }
    fun films(): Array<Any?> = Films.shelves(set).data { (heading, films) -> json("heading" to tr(heading), "films" to films.data { f -> json("id" to f.id, "title" to gist(f.title), "sub" to gist(f.about), "facts" to facts(f), "done" to done(f.key)) }) }
    fun film(id: String): dynamic = Films.find(id)?.let { f ->
        json("id" to f.id, "key" to f.key, "title" to gist(f.title), "facts" to facts(f), "by" to tr("Directed by %s", gist(f.by)), "about" to f.about.data(), "care" to f.care?.let { gist(it) }, "url" to f.url, "place" to gist(f.place) + " · " + tr(f.access.label), "checked" to Films.CHECKED,
            "done" to done(f.key), "next" to (f.next(store.finished.keys) ?: f.scenes.size), "whole" to f.whole.data { you(it).data() },
            "scenes" to f.scenes.indices.toList().data { i -> val s = f.scenes[i]
                json("key" to f.key(i), "title" to s.title.data(), "gist" to gist(s.title), "named" to f.named(i, store.finished.keys), "done" to done(f.key(i)),
                    "steps" to FilmStep.entries.data { step -> json("ask" to s.ask(step)?.let { you(it).data() }, "say" to Films.say(step).data { you(it).data() }) }) }) }
}
