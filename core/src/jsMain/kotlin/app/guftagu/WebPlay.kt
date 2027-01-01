@file:OptIn(ExperimentalJsExport::class)
package app.guftagu

import kotlin.js.json
import kotlin.random.Random

/** What the web version sees of listening without stopping, and of the checks that say which level suits. Like [Web], it has no rules of its own. */
@JsExport
class WebPlay internal constructor(private val store: Store, private val content: Content, private val library: () -> List<Clip>, private val say: (String, Array<Any>) -> String) {
    private val set get() = store.settings
    private fun tr(en: String, vararg args: Any) = say(en, arrayOf(*args))
    private fun Line.data(): dynamic = json("ur" to ur, "hi" to hi, "ro" to ro, "en" to en, "man" to man)
    private fun <T> Collection<T>.data(f: (T) -> Any?): Array<Any?> = map(f).toTypedArray()
    private fun ago(day: Long) = when (val n = (store.day() - day).toInt()) { 0 -> tr("Heard today"); 1 -> tr("Heard yesterday"); else -> tr("Heard %d days ago", n) }

    // ---- What has been worked through, and new recordings one after another.
    /** The files the shelf needs, by the names the page knows them by, for what has been finished. */
    fun wants(voice: Boolean): Array<String> = KINDS.filter { (kind, _) -> (voice || kind == "book") && store.finished.keys.any { it.startsWith("$kind:") } }.flatMap { it.second }.distinct().toTypedArray()
    /** Whether there is enough on it to show the way in. */
    fun shelved(voice: Boolean) = store.finished.keys.count { k -> val kind = k.substringBefore(':'); kind == "clip" || kind == "book" || voice && KINDS.any { it.first == kind } } >= Shelf.FEWEST
    fun lengths(): Array<Int> = Shelf.LENGTHS.toTypedArray()
    private fun item(c: Clip, day: Long?): dynamic = json("id" to c.id, "title" to tr(c.title), "sub" to tr(c.sub), "who" to if (c.spoken) "" else c.who.split(", ").joinToString(" · ") { if (it[0].isDigit()) "\u2066$it\u2069" else tr(it) }, "seconds" to c.seconds, "time" to clock(c.seconds), "heard" to day?.let(::ago))
    private var drawn = emptyList<Clip>()
    /** A mix for so many [minutes]. [here] are the recordings that can be played now, or null for all of them. */
    fun shelf(minutes: Int, turn: Int, voice: Boolean, here: Array<String>?): dynamic {
        val all = Shelf.all((content.clips + library()).filter { here == null || it.id in here }, store, content, emptyList(), voice).filter { here == null || it.clip.spoken || it.id in here }
        val mix = if (all.isEmpty()) emptyList() else Shelf.mix(all, store, minutes, turn); drawn = mix.map { it.clip }
        return json("items" to mix.data { item(it.clip, it.day) }, "more" to (mix.size < all.size), "choose" to (all.sumOf { it.clip.seconds.toDouble() } > Shelf.LENGTHS[0] * 60), "short" to (mix.sumOf { it.clip.seconds.toDouble() } < minutes * 45))
    }
    /** What to hear next at this level, one after another. */
    fun flow(here: Array<String>?): dynamic {
        drawn = Flow.queue((content.clips + library()).filter { here == null || it.id in here }, content, store); val minutes = store.listened / 60
        return json("count" to drawn.size, "minutes" to (drawn.sumOf { it.seconds.toDouble() } / 60).toInt(), "today" to (store.finished[Flow.ITEM] == store.day()), "so" to if (minutes == 0) "" else if (minutes < 60) tr("You've listened here for %d min.", minutes) else tr("You've listened here for %d h %d min.", minutes / 60, minutes % 60))
    }
    /** Whether real recordings suit this level yet. */
    fun flows() = set.effectivePhase >= Flow.LEVEL
    /** Plays what [shelf] or [flow] gave last, with [out], the page's player. */
    fun run(out: dynamic, flowing: Boolean): WebRun { val mix = drawn; return WebRun(ShelfRun(Out(out), store::addListening), mix, if (flowing) Flow.NAME else Shelf.NAME, { if (flowing) store.played(it) }) { item(it, null) }.also { if (!flowing) store.finish("shelf") } }

    /** The page's player, as [ShelfRun] knows players. */
    private class Out(private val out: dynamic) : Playing {
        private var now: Clip? = null; private var since = 0f
        override val playing: Boolean get() = out.playing() as Boolean
        override val position: Float get() = now?.let { c -> if (c.spoken) c.segments.getOrNull(out.line() as Int)?.start ?: since else out.at() as Float } ?: 0f
        override val failed: Boolean get() = false
        override var onFail: () -> Unit = {}
            set(value) { field = value; out.failed = value }
        override fun on(clip: Clip) = now?.id == clip.id
        override fun on(clip: Clip, from: Float) = on(clip) && since == from
        override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) { now = clip; since = from
            if (clip.spoken) { val first = clip.segments.indexOfLast { it.start <= from }.coerceAtLeast(0); out.read(clip.segments.drop(first).map { val l = it.line; json("ur" to l.ur, "hi" to l.hi, "ro" to l.ro, "man" to l.man) }.toTypedArray(), first, onEnd) } else out.play(clip.id, from, to, onEnd) }
        override fun stop() { out.stop() }
    }

    // ---- Everything met so far, by ear.
    private fun PointItem.data(): dynamic = json("pic" to picture, "line" to line.data(), "say" to name().data())
    /** The big review, for one or as a game for two, or null while there is too little to review. Each answer is kept at once. */
    fun refresh(players: Int, seed: Int): dynamic {
        val order = Refresh.order(content, store, seed); if (order.size < Refresh.FEWEST) return null
        val run = RefreshRun(Refresh(content), order, seed, players)
        fun kept(act: () -> Unit) { act(); run.answered?.let { Refresh.keep(store, content.common, Ladder.aim(content, library(), store).words, it, players == 1) } }
        return json("win" to RefreshRun.WIN, "progress" to { run.progress }, "left" to { run.left }, "known" to { run.known.size }, "missed" to { run.missed.data { it.data() } }, "scores" to { run.scores.toTypedArray() }, "winner" to { run.winner },
            "step" to { run.step?.let { s -> json("pic" to s.item.picture, "say" to s.say.data(), "board" to s.board.map { it.picture }.toTypedArray(), "telling" to run.telling, "finder" to run.finder, "waiting" to run.waiting.toTypedArray()) } },
            "tap" to { p: Int, pic: String -> kept { run.tap(p, pic) } }, "giveUp" to { kept { run.giveUp() } }, "goOn" to { kept { run.goOn() } },
            "finish" to { if (players == 1) store.finish(Refresh.KEY) else { store.finish("${Refresh.KEY}:${Refresh.TWO}"); store.finish(TOGETHER) } })
    }

    // ---- The forty planned sessions. They need sessions.txt and whatever goes into one.
    private fun SessionPart.data(did: Set<String>): dynamic = json("id" to id, "slot" to tr(slot.title), "kind" to slot.name.lowercase(), "title" to tr(title), "sub" to if (sub.isEmpty()) "" else tr(sub), "pic" to picture, "web" to web, "here" to (page == null), "tip" to if (tip.isEmpty()) null else Sessions.guide(tip).data(), "done" to (id in did))
    /** Whether a pair has begun with them, and the one they are at, or 0 once all are done. */
    fun sessionNext(): dynamic = json("begun" to Sessions.begun(store).isNotEmpty(), "n" to (Sessions.next(store) ?: 0), "of" to Sessions.COUNT)
    fun sessions(): Array<Any?> = Sessions.next(store).let { next -> Sessions.ALL.data { p -> val l = Sessions.parts(p.n, content, store)
        json("n" to p.n, "next" to (p.n == next), "done" to ("${Sessions.ONE}:${p.n}" in store.finished), "new" to l.filter { it.slot == Slot.NEW }.joinToString(" · ") { tr(it.title) }, "strip" to tr(l.first { it.slot == Slot.STRIP }.title)) } }
    /** One session laid out, or for 0 the one the pair is at; null where there is none. */
    fun session(number: Int): dynamic { if (number !in 0..Sessions.COUNT) return null; val n = if (number > 0) number else Sessions.today(store) ?: Sessions.next(store) ?: Sessions.COUNT
        val run = store.sessions[n]; return json("n" to n, "of" to Sessions.COUNT, "over" to (run?.over == true), "free" to (n >= Sessions.FREE), "greets" to Sessions.greets(n), "after" to (Sessions.next(store) ?: 0), "start" to Sessions.guide("start").data(), "parts" to Sessions.parts(n, content, store).data { it.data(run?.did.orEmpty()) }) }
    fun sessionOpen(n: Int, id: String) = Sessions.open(n, id, store)
    fun sessionReturned(n: Int) = Sessions.returned(n, content, store)
    fun sessionDid(n: Int, id: String) = Sessions.did(n, id, content, store)
    fun sessionEnd(n: Int) = Sessions.end(n, store)
    fun sessionAgain(n: Int) = Sessions.again(n, store)
    /** What is gone through on the page itself in part [id] of session [n], and keep() for what came of it. */
    fun sessionRun(n: Int, id: String): dynamic { val seed = store.helped; store.sitDown(); val quiet = set.listenOnly; val plan = Sessions.run(n, id, Sessions.script(n, id, content, store, seed), content, seed, quiet)
        return json("plan" to plan.data(), "keep" to { knew: Array<dynamic>, notYet: Array<dynamic> -> Sessions.keep(n, id, Together(emptyList(), knew.map(::line), notYet.map(::line), 0, plan.tale), content, store, Ladder.aim(content, library(), store).words) }) }
    /** What could go into session [n], a group for each kind, with what is in it marked. */
    fun sessionChoices(n: Int): Array<Any?> = Sessions.chosen(n, content, store).toSet().let { now -> listOf(Slot.NEW, Slot.SOUND, Slot.STRIP).data { s -> json("title" to tr(s.title), "most" to if (s == Slot.NEW) Sessions.MOST else 1, "parts" to Sessions.choices(s, content, store).let { l -> l.filter { it.id in now } + l.filter { it.id !in now } }.data { it.data(emptySet()) }) } }
    fun sessionChosen(n: Int): Array<String> = Sessions.chosen(n, content, store).toTypedArray()
    fun sessionToggle(n: Int, id: String) = Sessions.toggle(n, id, content, store)
    /** Whether the guide would rather hear what they are to say than read it. */
    fun guideByEar() = set.guideReads == "ear"
    fun guideReads(ear: Boolean) = store.update { it.copy(guideReads = if (ear) "ear" else "") }

    // ---- The sounds and forms missed most in other games.
    /** How many wait to be heard again, and whether that is enough to offer them on the first page. */
    fun snagsDue() = Snags.due(store)
    fun snagsOffered() = Snags.due(store) >= Snags.FEWEST
    /** The files that hold what was missed. */
    fun snagFiles(): Array<String> = store.snags.keys.map { mapOf("phonemes" to "phonemes", "si" to "si", "form" to "frames").getValue(it.substringBefore(':')) }.distinct().toTypedArray()
    /** A game of them, or null while there is nothing to bring back: step() is what is asked, or null at the end, pick() answers and goOn() goes on. Each first answer is kept at once. */
    fun snags(seed: Int): dynamic {
        val run = Snags.run(content, store, Snags.order(content, store, seed), seed); if (run.size == 0) return null
        fun gist(l: Line) = if (!set.urduOnly) l.en else if (set.appInHi) l.hi else l.ur
        fun SnagStep.data(): dynamic = json("line" to line.data(), "answer" to answer,
            "sound" to (this as? SnagStep.Sound)?.ask?.data { it.data() }, "pack" to (this as? SnagStep.Sound)?.pack?.let { json("cue" to tr(it.cue), "sideA" to it.sideA.data(), "sideB" to it.sideB.data()) },
            "scene" to (this as? SnagStep.Scene)?.round?.data { it.data() }, "meaning" to (this as? SnagStep.Meaning)?.let { m -> json("prompt" to gist(m.item.prompt), "options" to m.options.map(::gist).toTypedArray()) })
        return json("size" to run.size, "progress" to { run.progress }, "right" to { run.right.size }, "missed" to { run.missed.data { it.data() } }, "left" to { store.snags.size }, "picked" to { run.picked }, "step" to { run.step?.data() },
            "pick" to { n: Int -> val s = run.step; run.pick(n); if (run.fresh && s != null) Snags.keep(store, content.common, Ladder.aim(content, library(), store).words, s, n == s.answer) }, "goOn" to { run.goOn() }, "finish" to { store.finish(Snags.KEY) })
    }

    // ---- Days, dates, the clock and the weather. They need when.txt, and the numbers that come with the picture packs.
    fun whens(): Array<Any?> = When.SETS.data { json("id" to it.id, "title" to tr(it.title), "sub" to tr(it.sub), "pic" to it.cover, "done" to (it.key in store.finished)) }
    /** Each week or row of a calendar. A place has an id if it can stand for something. */
    private fun rows(face: Face, today: Long): Array<Any?> = When.rows(face, today).data { r -> r.data { c -> json("id" to c.id, "label" to if (face == Face.WEEK) tr(c.label) else c.label, "name" to if (face == Face.YEAR && !set.urduOnly) c.name else "", "today" to c.today) } }
    private fun head(face: Face): Array<String>? = if (face == Face.AROUND || face == Face.MONTH) When.SHORT.map { tr(it) }.toTypedArray() else null
    /** One session: step() is what to do now, or null at the end, and tap() answers it. A thing is shown on the calendar, as an SVG in "clock", or as a picture. */
    fun whenSession(id: String, seed: Int): dynamic {
        val w = When.find(id) ?: return null; val today = store.day(); val order = w.items(content.numbers, set.hindiFirst, today, seed); val run = PointRun(order, seed)
        fun PointItem.shown(): dynamic = json("id" to picture, "clock" to When.picture(w, this)?.svg(), "line" to line.data(), "say" to name().data())
        return json("title" to tr(w.title), "rows" to if (w.face.calendar) rows(w.face, today) else null, "head" to head(w.face), "face" to w.face.name.lowercase(), "items" to order.data { it.shown() },
            "step" to { run.step?.let { s -> json("naming" to s.naming, "id" to s.item.picture, "say" to s.say.data(), "board" to s.board.data { it.shown() }) } },
            "tap" to { on: String -> run.tap(on) }, "progress" to { run.progress }, "known" to { run.known.size },
            "keep" to { w.keep(store, content.common, Ladder.aim(content, library(), store).words, run) })
    }
    fun whenOpens() = When.opens(store)
    /** What is true today at [minute], with the weather the learner chose in [outside]: to hear, to see, and to tell whoever sits with them. */
    fun whenToday(minute: Int, outside: String, listenOnly: Boolean): dynamic { val o = When.Opening(store.day(), minute, outside, set.hindiFirst)
        return json("facts" to o.facts(content.numbers).data { it.data() }, "guide" to o.guide(content.numbers, listenOnly).data(), "learner" to When.learner(listenOnly).data(), "rows" to rows(Face.MONTH, o.day), "head" to head(Face.MONTH), "clock" to ClockFace.of(minute, sky = true).svg(),
            "hour" to "${"${minute / 60}".padStart(2, '0')}:${"${minute % 60}".padStart(2, '0')}", "outside" to When.outside.data { json("id" to it.picture, "name" to if (set.urduOnly) "" else it.line.en) })
    }

    // ---- The plot of a story before the story. All but plotsWaiting need plots.txt, stories.txt and tales.txt.
    fun plotsWaiting() = Plots.waiting(store)
    private fun plotData(s: Story, p: Plot): dynamic = json("id" to s.id, "title" to s.title, "ur" to if (store.settings.showUr) s.ur else null, "step" to Plots.step(p, store).name.lowercase(), "read" to Plots.read(p, store), "parts" to p.parts.toTypedArray(), "done" to ("story:${s.id}" in store.finished))
    fun plots(): Array<Any?> = if (!Plots.on(store.settings)) emptyArray() else Plots.order(content, store).mapNotNull { s -> Plots.find(s.id)?.let { s to it } }.data { (s, p) -> plotData(s, p) }
    fun plot(id: String): dynamic = if (!Plots.on(store.settings)) null else Plots.find(id)?.let { p -> Plots.stories(content).find { it.id == id }?.let { plotData(it, p) } }
    fun plotRead(id: String) { Plots.find(id)?.let { Plots.finish(it, store) } }

    // ---- Stories heard first and seen later. They need unseen.txt.
    fun unseens(): Array<Any?> = Unseen.order(store).data { s -> val done = s.key in store.finished; val begun = s.first in store.finished; json("id" to s.id, "title" to tr(s.title), "done" to done, "begun" to (begun && !done), "cover" to s.pages[0].takeIf { begun || done }) }
    fun unseenBegun(id: String) = Unseen.find(id)?.let { it.first in store.finished } ?: false
    /** One story: step() is what to do now, where pictures are numbers from 0 in the story's order. With a guide the app has nothing to say. */
    fun unseen(id: String, seed: Int, guided: Boolean, whole: Boolean): dynamic {
        val s = Unseen.find(id) ?: return null; val r = UnseenRun(s, seed, guided, whole)
        return json("title" to tr(s.title), "pages" to s.pages.toTypedArray(), "now" to s.now.data { it.data() }, "then" to s.then.data { it.data() },
            "step" to { json("stage" to r.stage.name.lowercase(), "n" to r.n, "board" to r.board.toTypedArray(), "part" to r.part, "say" to r.say.data { it.data() }, "hit" to r.hit, "out" to r.out.toTypedArray(), "told" to r.told.toTypedArray(), "pointed" to r.pointed,
                "right" to r.right, "total" to r.total, "progress" to r.progress, "guide" to Unseen.guide(r.stage)?.data()) },
            "goOn" to { r.goOn() }, "tap" to { page: Int -> r.tap(page) }, "say" to { yes: Boolean -> r.say(yes) }, "keep" to { r.keep(store, content.common, Ladder.aim(content, library(), store).words) })
    }

    // ---- Question words, by ear and then asked. Both need questions.txt.
    private fun AskTile.data(): dynamic = json("ask" to ask.ordinal, "pic" to picture, "small" to small)
    /** A round of question words by ear: step() is what is said and shown, or null at the end. */
    fun questions(seed: Int): dynamic {
        val run = QuestionRun(seed)
        return json("total" to run.total, "right" to { run.right }, "progress" to { run.progress }, "hard" to { run.hard.data { Questions.words.getValue(it).data() } },
            "step" to { run.step?.let { s -> json("showing" to s.showing, "telling" to run.telling, "ask" to s.ask.ordinal, "say" to s.say.data { it.data() }, "tiles" to s.tiles.data { it.data() }) } },
            "tap" to { ask: Int -> run.tap(Ask.entries[ask]) }, "goOn" to { run.goOn() }, "keep" to { run.keep(store, content.common, Ladder.aim(content, library(), store).words) })
    }
    /** The game in which the learner asks, and with [guided] somebody beside them answers. */
    fun askGame(seed: Int, guided: Boolean): dynamic {
        val g = AskGame(seed, guided)
        return json("rounds" to AskGame.ROUNDS, "progress" to { g.progress }, "counts" to { g.counts.toTypedArray() }, "all" to Ask.entries.data { g.question(it).data() },
            "step" to { if (g.over) null else json("open" to g.open, "found" to g.found, "pointed" to g.pointed, "out" to g.out.toTypedArray(), "cards" to g.cards.indices.toList().data { c -> g.tiles(c).data { it.data() } },
                "asks" to g.asks.data { a -> json("ask" to a.ordinal, "word" to Questions.words.getValue(a).data(), "question" to g.question(a).data(), "done" to (a in g.asked)) },
                "asked" to g.asked.asReversed().toList().data { a -> json("question" to g.question(a).data(), "answer" to g.answer(a).data()) }) },
            "ask" to { a: Int -> g.ask(Ask.entries[a]); (if (guided) null else g.answer(Ask.entries[a])).let { json("question" to g.question(Ask.entries[a]).data(), "answer" to it?.data()) } },
            "point" to { c: Int -> g.point(c) }, "say" to { yes: Boolean -> g.say(yes) }, "goOn" to { g.goOn() }, "keep" to { g.keep(store) })
    }

    // ---- Charades for two. They need acting.txt, the picture packs and the routines.
    /** What both of them are asked, and what the guide reads. */
    fun actingWords(): dynamic = json("asked" to Acting.asked.data(), "look" to Acting.guide("look").data(), "show" to Acting.guide("show").data(), "hide" to Acting.guide("hide").data(), "how" to Acting.guide("how").data())
    /** The packs whose words the cards use. */
    fun actingPacks(): Array<Any?> = Acting.PACKS.mapNotNull { id -> content.pointing.find { it.id == id } }.data { json("id" to it.id, "title" to tr(it.title), "sub" to tr(it.sub), "pic" to it.cover, "done" to (it.key in store.finished)) }
    /** One game: step() is where they are, or null at the end. [woman] is whether the guide is one. */
    fun acting(seed: Int, woman: Boolean): dynamic {
        val g = ActGame(seed, PictureBook.items(content, store).map { it.picture }.toSet())
        fun gist(l: Line) = if (!set.urduOnly) l.en else if (set.appInHi) l.hi else l.ur
        fun feminine(learner: Boolean) = if (learner) set.feminine else woman
        return json("most" to g.most, "points" to { g.points }, "progress" to { g.progress }, "missed" to { g.missed.data { (c, mine) -> json("pic" to c.picture, "you" to c.you(feminine(mine)).data()) } },
            "step" to { g.card?.let { c -> val f = feminine(g.learnerActs); json("step" to g.step.name, "learner" to g.learnerActs, "pic" to c.picture, "gist" to gist(c.me(f)), "you" to c.you(f).data(), "me" to c.me(f).data()) } },
            "goOn" to { g.goOn() }, "again" to { g.again() }, "settle" to { points: Int -> g.settle(Guess.entries[points]) }, "keep" to { g.keep(store, content.common, Ladder.aim(content, library(), store).words, woman) })
    }

    // ---- The short checks.
    /** Which level is next, when practice says someone may be ready for it: the first two are offered after enough listening, and the later ones are there to be tried. */
    fun offer(): dynamic { val s = PhaseEngine.status(content, library(), store, record = true); val n = s.current.number; val next = s.readyFor
        return json("level" to n, "ready" to (next != null), "try" to (n in 3..LevelCheck.LAST && !PhaseEngine.snoozed(store, n + 1)), "next" to (n + 1).coerceAtMost(6)) }
    private fun Phase.data(): dynamic = json("number" to number, "title" to tr(title), "summary" to tr(summary))
    fun level(n: Int): dynamic = Phase.of(n).data()
    /** The files that the way through level [n] counts from. */
    fun pathFiles(n: Int): Array<String> = Road.files(n).toTypedArray()
    /** The activities of level [n] in order, with what is done. */
    fun path(n: Int): dynamic {
        val tally = Tally(content, library(), store); val road = Road.of(n, tally, web = true); val here = set.effectivePhase == n; val next = if (here) Road.next(road) else null; val finished = Road.finished(road)
        return json("canDo" to tr(Phase.of(n).canDo), "finished" to finished, "alone" to (set.alone && road.any { it.step.helper }), "offer" to (finished && here && n <= LevelCheck.LAST && !PhaseEngine.snoozed(store, n + 1)),
            "steps" to steps(road, tally, next))
    }
    private fun steps(road: List<RoadMark>, tally: Tally, next: RoadMark? = null) = road.data { m -> json("title" to tr(m.step.title), "sub" to tr(m.step.sub), "pic" to m.step.picture, "to" to m.step.web(tally), "done" to m.enough, "next" to (m === next),
        "notes" to listOfNotNull(tr("With a guide").takeIf { m.step.helper }, tr("Only if you'd like to").takeIf { m.step.free }, tr("Finished: %d of %d", m.n, m.step.enough).takeIf { m.n > 0 && !m.enough }).joinToString(" · ")) }
    // ---- Whether they are still growing, asked every three months.
    fun growingWaits() = Growing.waiting(store)
    fun growing(): dynamic = json("asks" to Growing.asks(store), "follows" to Follows.entries.data { json("id" to it.wire, "ask" to tr(it.ask)) }, "hears" to tr(Growing.HEARS))
    fun grow(follows: String, hears: Boolean) = Growing.answer(store, Follows.entries.find { it.wire == follows }, hears)
    /** What they said last, with the level whose activities would help, or 0. */
    fun grown(): dynamic = store.grown!!.let { json("growing" to it.growing, "hears" to it.hears, "from" to (it.from ?: 0), "name" to it.from?.let { n -> tr(Phase.of(n).title) }.orEmpty(), "minutes" to (LookBack.minutes(store).size > 1)) }
    /** What would help, once the files of that level are here ([pathFiles]). */
    fun growHelp(): dynamic { val tally = Tally(content, library(), store); val g = store.grown!!
        return json("help" to steps(g.from?.let { Growing.help(it, tally, web = true) }.orEmpty(), tally), "more" to steps(if (g.hears) emptyList() else Growing.more(tally), tally)) }
    // ---- Becoming someone's guide. All of it needs newer.txt.
    private fun gist(l: Line) = if (!set.urduOnly) l.en else if (set.appInHi) l.hi else l.ur
    /** The learner's own words, in the voice of a man or a woman to match them. */
    private fun mine(l: Line) = l.forSpeaker(set.feminine).copy(man = !set.feminine)
    private fun whom(id: String) = NewerFor.entries.first { it.wire == id }
    private fun asked(whom: String, subject: String) = whom(whom).let { w -> Newer.message(w, Newer.subjects(w).first { it.id == subject }) }
    fun newerIdeas(level: Int) = Newer.ideas(level, store).data { json("id" to it.id, "todo" to gist(it.todo), "say" to mine(it.say).data(), "tried" to Newer.tried(it.id, store)) }
    fun newerTried(id: String) = Newer.attempt(id, store)
    fun newerMost() = Newer.MOST
    fun newerHelped(level: Int) = Newer.helped(level, Tally(content, library(), store)).data { json("title" to tr(it.step.title), "to" to it.step.link) }
    fun newerStart(level: Int, picked: Array<String>) = Newer.start(level, picked.toSet()) { tr(it) }
    fun newerWhom() = NewerFor.entries.data { json("id" to it.wire, "label" to tr(it.label)) }
    fun newerSubjects(whom: String) = Newer.subjects(whom(whom)).data { json("id" to it.id, "label" to tr(it.label)) }
    fun newerMessage(whom: String, subject: String) = asked(whom, subject).data { mine(it).data() }
    fun newerText(whom: String, subject: String, script: String) = Newer.text(asked(whom, subject), script, set.feminine)
    fun moveUp(to: Int) = PhaseEngine.moveUp(store, to)
    fun snooze(to: Int) = PhaseEngine.snooze(store, to)
    /** The files that the check on leaving [level] needs. */
    fun checks(level: Int): Array<String> = if (level <= 2) arrayOf("books", "sittings") else emptyArray()
    /** What is asked on leaving [level]: pictures to point at, [few] of them for a newcomer, or a recording to follow. [here] is as in [shelf]. */
    fun check(level: Int, few: Boolean, voice: Boolean, here: Array<String>?): dynamic {
        val signs = LevelCheck.signs(level, LevelCheck.tells(set))
        if (Sign.PICTURES in signs) return json("rounds" to LevelCheck.rounds(content, level, voice, Random(store.day())).take(if (few) PlacementCheck.ROUNDS else LevelCheck.ROUNDS).data { r ->
            json("pictures" to r.pictures.toTypedArray(), "right" to r.pictures.indexOf(r.answer), "word" to r.word?.data(), "clip" to r.clip?.id, "from" to r.from, "to" to r.to) })
        // The words of the packs' recordings come only once one is wanted, and none that is here has fewer than a few lines.
        val all = library().filter { here == null || it.id in here }.map { c -> if (c.segments.isEmpty()) c.copy(segments = List(4) { Segment(0f, 0f, 0, Line("", "", "", "")) }) else c }
        val clip = LevelCheck.clip(content, all, store, level) ?: return null; LevelCheck.used(store, clip)
        return json("id" to clip.id, "seconds" to clip.seconds, "sub" to tr(clip.sub), "two" to (clip.roles.size > 1), "clarifies" to LevelCheck.clarifies(level), "tells" to (Sign.RETELL in signs))
    }
    /** How it went: [right] of [asked], with [opened] of [lines] looked at, and [told] of them told back, or -1 if that wasn't asked. */
    fun checked(right: Int, asked: Int, opened: Int, lines: Int, told: Int): dynamic { val little = LevelCheck.little(opened, lines); val followed = LevelCheck.passed(right, asked) && little; val back = told < 0 || LevelCheck.toldBack(told, lines)
        return json("right" to right, "asked" to asked, "followed" to followed, "passed" to (followed && back), "why" to tr(when { followed -> "You followed it, but telling it back is still hard. Tell a few stories back, and try again in a week."; !little -> "You needed the words for much of it. Keep listening, and try again in a week."; else -> "Not yet. Keep listening, and try again in a week." })) }
    /** Finds where a newcomer should start. */
    fun placing(): WebPlacing = WebPlacing(PlacementSession(set.effectivePhase)) { PlacementCheck.apply(store, it) }

    // ---- Coming back after a long break. What is laid out needs comeback.txt, and the packs and routines to know what was met.
    private fun tally() = Tally(content, library(), store)
    /** Whether Today asks about it, and the session they're at: 0 before the first and after the last. */
    fun comebackNow(): dynamic = json("due" to Comeback.due(store), "at" to (store.restart?.takeIf { !it.over }?.at ?: 0), "begun" to (store.restart != null), "of" to Comeback.COUNT)
    fun comebackLater() = Comeback.later(store)
    /** What there is to say one can still follow, from the first level to the last. */
    fun follows(): Array<Any?> = Phase.entries.data { json("level" to it.number, "says" to tr(it.canDo)) }
    /** The checks for somebody who says they can still follow what [level] is about. */
    fun comebackChecks(level: Int): WebPlacing = WebPlacing(Comeback.checks(level)) { Comeback.start(store, it) }
    fun comebackStart(level: Int) = Comeback.start(store, level)
    /** The session they're at, or null before the first. Something opened from it and finished today is ticked. */
    fun comeback(): dynamic { if (store.restart == null) return null; Comeback.returned(tally(), web = true); val r = store.restart!!
        return json("at" to r.at, "of" to Comeback.COUNT, "over" to r.over, "parts" to Comeback.parts(r, tally(), web = true).data { x ->
            json("id" to x.id, "stage" to x.stage.name, "title" to tr(x.title), "sub" to tr(x.sub), "pic" to x.picture, "to" to x.web, "done" to (x.id in r.did)) }) }
    fun comebackOpen(id: String) = Comeback.open(id, store)
    fun comebackDid(id: String) = Comeback.did(id, tally(), web = true)
    fun comebackEnd() = Comeback.end(store)

    private companion object {
        val KINDS = listOf("book" to listOf("books"), "point" to listOf("pointing"), "do" to listOf("routines"), "put" to listOf("boards"), "way" to listOf("maps"), "strip" to listOf("strips"), "si" to listOf("si"), "chai" to listOf("makes"), "make" to listOf("makes"), "story" to listOf("stories", "bridge", "tales"), "talk" to listOf("talks"))
    }
}

/** A mix being played. */
@JsExport
class WebRun internal constructor(private val run: ShelfRun, private val mix: List<Clip>, private val name: String, private val ended: (Clip) -> Unit, private val item: (Clip) -> dynamic) {
    fun watch(f: () -> Unit) { run.changed = f }
    fun start(first: Int) = run.start(mix, first, name, ended)
    fun play() = run.play()
    fun pause() = run.pause()
    fun next() = run.next()
    fun back() = run.back()
    fun stop() = run.stop()
    /** Something else may have stopped the sound. */
    fun check() { if (run.on && !run.sounding) run.pause() }
    fun now(): dynamic = json("at" to run.at, "of" to mix.size, "on" to run.on, "over" to run.over, "item" to run.clip?.let(item), "far" to (run.clip?.let { (run.position / it.seconds).coerceIn(0f, 1f) } ?: 0f), "ahead" to mix.getOrNull(run.at + 1)?.takeIf { !it.spoken }?.id)
}

@JsExport
class WebPlacing internal constructor(private val session: PlacementSession, private val put: (Int) -> Unit) {
    /** The level being tried for now, or 0 at the end. */
    val level get() = session.current ?: 0
    val far get() = session.far.toDouble()
    val placed get() = session.placedPhase()
    fun record(passed: Boolean) { session.record(passed) }
    fun apply() = put(placed)
}
