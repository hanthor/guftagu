package app.guftagu

import kotlin.random.Random

/** Where something stands in a planned session. */
enum class Slot(val title: String) { HELLO("Say hello"), BACK("From last time"), NEW("New today"), SOUND("Sounds to tell apart"), STRIP("An everyday situation") }

/** One thing on the page of a session. [id] is what it is called among the things done in it. [page] opens it in the app and [web] on the web; without one it is gone through here, with the words said by the guide. */
class SessionPart(val id: String, val slot: Slot, val title: String, val sub: String, val picture: String, val page: String? = null, val web: String = "", /** What the guide is told before it, by its name in sessions.txt. */ val tip: String = "")

/** One of the forty as sessions.txt has it. */
class PlannedSession(val n: Int, val new: List<String>, val sound: String, val strip: String)

/**
 * How far a pair has got with one session: what they [did], what they [opened] last, and whether it is [over]. It was last begun on [day], as the [at]th of all that were begun.
 * [back] says that something was there to bring back when it began. [chosen] is what they put in it themselves, from [Sessions.FREE] on.
 */
data class SessionRun(val day: Long, val at: Int, val did: Set<String> = emptySet(), val opened: String = "", val over: Boolean = false, val back: Boolean = true, val chosen: List<String> = emptyList())

/**
 * Forty sessions for a learner and a guide, as docs/spec/phase-1.md sets out under P1-27. Each has hellos, something from last time, something new, sound work and an everyday situation.
 *
 * Nothing here goes by the calendar. What comes back is taken from what the pair really did, never from what an earlier session should have held. So a session can be missed, left halfway or held twice, in any order.
 * sessions.txt has the plan. Something new to do joins it there, by the name of its page.
 */
object Sessions {
    const val PAGE = "sessions"
    /** The page of one session, and after its number one thing in it. Finished, a session is called the same. */
    const val ONE = "session"
    const val COUNT = 40
    /** From here on the pair can choose what goes in. */
    const val FREE = 36
    /** From here on the learner talks about the pictures, and says words known from another day. Before, they only listen. */
    const val SAYS = 16
    /** From here on the learner also tells each situation as a story. */
    const val TELLS = 33
    /** The most new things in one session. */
    const val MOST = 4
    /** How a step begins in which something to do is shown, and no picture is named. */
    internal const val SHOW = "show:"
    private const val GREETS = 3
    private const val HELLO = "hello"; private const val BACK = "back"
    /** Packs of people, about whom one asks who and not what. */
    private val PEOPLE = setOf("people", "family", "work", "jobs")

    private val TEXT by lazy { HeldTexts("sessions.txt") }
    val ALL by lazy { TEXT.of("sessions").map { PlannedSession(it[0].toInt(), it[1].split(' '), it[2], it[3]) } }
    /** What the guide is told before something: see [SessionPart.tip], and "start". */
    fun guide(tip: String): Line = TEXT.of("guide").first { it[0] == tip }.line(1)
    private fun say(id: String, a: Line? = null, b: Line? = null) = TEXT.of("say").first { it[0] == id }.line(1).let { l ->
        fun f(s: String, open: String, close: String, of: (Line) -> String) = s.let { t -> a?.let { t.replace("@", open + of(it) + close) } ?: t }.let { t -> b?.let { t.replace("#", open + of(it) + close) } ?: t }
        Line(f(l.ur, "«", "»") { it.ur }, f(l.hi, "“", "”") { it.hi }, f(l.ro, "\"", "\"") { it.ro }, f(l.en, "\"", "\"") { it.en }) }

    // ---- What is in a session.
    /** Of "si:hello_namaste/hello_salaam", the one that suits how the learner speaks. */
    private fun fit(key: String, kind: String, content: Content, store: Store): String {
        val of = key.substringAfter(':').split('/'); val stop = store.settings.effectiveSpectrum
        return of.firstOrNull { content.metadata.of(kind, it)?.let { m -> stop in m.register } != false } ?: of.first()
    }
    private fun sound(key: String, content: Content, store: Store): SessionPart? = content.phonemes.find { it.id == fit(key, "phoneme", content, store) }?.let { SessionPart("phonemes:${it.id}", Slot.SOUND, it.title, it.cue, "voices", "phonemes:${it.id}", "/phonemes/${it.id}", "sounds") }
    private fun strip(id: String): SessionPart? = Together.STRIPS.find { it.id == id }?.let { SessionPart("strip:$id", Slot.STRIP, it.title, "", "strips/$id-01.jpg") }

    /** What [key] stands for, or null for what isn't there or asks somebody who only listens to speak. */
    fun new(key: String, content: Content, store: Store): SessionPart? {
        val kind = key.substringBefore(':'); val id = key.substringAfter(':', ""); val quiet = store.settings.listenOnly
        fun part(title: String, sub: String, picture: String, here: Boolean = false, name: String = key) = SessionPart(name, Slot.NEW, title, sub, picture, if (here) null else name, if (here) "" else "/$kind/$id", if (here) "" else "phone")
        return when (kind) {
            PointPack.KIND -> if (id.isEmpty()) null else content.pointing.find { it.id == id }?.let { part(it.title, it.sub, it.cover, here = true) }
            Routine.KIND -> if (id.isEmpty()) null else content.routines.find { it.id == id }?.let { part(it.title, it.sub, it.cover, here = true) }
            RoadItem.SI -> fit(key, RoadItem.SI, content, store).let { i -> content.structuredInput.find { it.id == i }?.let { part(it.title, it.sub, it.cover, here = true, name = "$kind:$i") } }
            Busy.KIND -> if (Busy.PICTURES.none { it.id == id }) null else part("A busy picture", "One crowded picture, from “where is…” to “why…”", "$kind/$id.jpg", here = true)
            Board.KIND -> content.boards.find { it.id == id }?.let { part(it.title, it.sub, it.cover) }
            When.KIND -> When.find(id)?.let { part(it.title, it.sub, it.cover) }
            TownMap.KIND -> content.maps.find { it.id == id }?.let { part(it.title, it.sub, it.cover) }
            "partner" -> BarrierKind.of(id)?.takeIf { !quiet }?.let { SessionPart(key, Slot.NEW, it.title, it.sub, if (it.scene) "si_near_table" else "friends", key, "/partner", "game") }
            // Whatever else has a place on the way through a level.
            else -> Road.ALL.find { it.start == key && !(quiet && it.speaks) }?.let { SessionPart(key, Slot.NEW, it.title, it.sub, it.picture, key, it.address, if (it.helper || it.speaks || kind == Questions.GAME) "game" else "phone") }
        }
    }
    /** Everything that can be new, as sessions.txt names it and in its order, then the clock and the busy pictures that no session has. */
    private val news by lazy { (ALL.flatMap { it.new } + When.SETS.map { it.key } + Busy.PICTURES.map { "${Busy.KIND}:${it.id}" }).distinct() }

    /** What goes into session [n]: its plan, or from [FREE] on what the pair chose. */
    private fun inside(n: Int, content: Content, store: Store): List<SessionPart> {
        val p = ALL.first { it.n == n }; val mine = store.sessions[n]?.chosen.orEmpty().takeIf { n >= FREE }.orEmpty()
        fun of(kind: String) = mine.firstOrNull { it.startsWith("$kind:") }?.substringAfter(':')
        val own = mine.filterNot { it.startsWith("phonemes:") || it.startsWith("strip:") }.mapNotNull { new(it, content, store) }
        return own.ifEmpty { p.new.mapNotNull { new(it, content, store) } } + listOfNotNull(sound(of("phonemes") ?: p.sound, content, store), strip(of("strip") ?: p.strip) ?: strip(p.strip))
    }

    /** The page of session [n], from the hellos to the situation. Where there is nothing behind the pair yet, what comes back is today's, at the end. */
    fun parts(n: Int, content: Content, store: Store): List<SessionPart> {
        val inside = inside(n, content, store); val back = begun(store)[n]?.back ?: store.pictures.isNotEmpty()
        val hello = SessionPart(HELLO, Slot.HELLO, if (n <= GREETS) "Hello, and your names" else "The day, and a question", "", "welcome")
        val again = if (back) SessionPart(BACK, Slot.BACK, if (n >= SAYS && !store.settings.listenOnly) "What you heard last time, now to say too" else "What you heard last time", "", "tale") else SessionPart(BACK, Slot.BACK, "Today's once more, in other words", "", "tale")
        return if (back) listOf(hello, again) + inside else listOf(hello) + inside + again
    }

    // ---- Which comes next, and what is done.
    /** Those that were begun, and not only filled by the pair beforehand. */
    fun begun(store: Store) = store.sessions.filterValues { it.at > 0 }
    /** The session to go on with: the one begun last if it isn't over, or else the next after the furthest. Then come those that were passed over, and after them null. */
    fun next(store: Store): Int? {
        val far = begun(store).keys.maxOrNull() ?: return 1; fun done(n: Int) = "$ONE:$n" in store.finished
        return (far..COUNT).firstOrNull { !done(it) } ?: (1 until far).firstOrNull { !done(it) }
    }
    /** The one that ended today, if any. */
    fun today(store: Store): Int? = store.sessions.filter { (n, r) -> r.over && store.finished["$ONE:$n"] == store.day() }.maxByOrNull { it.value.at }?.key

    private fun fresh(store: Store, chosen: List<String>) = SessionRun(store.day(), (store.sessions.values.maxOfOrNull { it.at } ?: 0) + 1, back = store.pictures.isNotEmpty(), chosen = chosen)
    private fun run(n: Int, store: Store) = store.sessions[n].let { r -> if (r == null || r.at == 0) fresh(store, r?.chosen.orEmpty()) else r }
    /** Opens the part [id] of session [n], which begins it if need be. */
    fun open(n: Int, id: String, store: Store) { store.session(n, run(n, store).copy(opened = id)) }
    /** Holds session [n] once more. That it was held before stays. */
    fun again(n: Int, store: Store) = store.session(n, fresh(store, store.sessions[n]?.chosen.orEmpty()))
    /** Part [id] is done. The last one ends the session. */
    fun did(n: Int, id: String, content: Content, store: Store) {
        val r = run(n, store).let { it.copy(did = it.did + id, opened = if (it.opened == id) "" else it.opened) }; store.session(n, r)
        if (!r.over && parts(n, content, store).all { it.id in r.did }) end(n, store)
    }
    /** They leave it at that. What wasn't done isn't missed: nothing later counts on it. */
    fun end(n: Int, store: Store) { store.session(n, run(n, store).copy(over = true, opened = "")); store.finish("$ONE:$n"); LookBack.met(store) }
    /** Back on the page of session [n]: a page of the app that was opened from it and worked through today counts. */
    fun returned(n: Int, content: Content, store: Store) {
        val id = store.sessions[n]?.opened?.ifEmpty { null } ?: return
        val page = parts(n, content, store).find { it.id == id }?.page ?: return; val name = page.replace("partner:", "barrier:")
        if (store.finished.any { (k, d) -> d == store.day() && (k == name || k.startsWith("$name:")) }) did(n, id, content, store)
    }

    // ---- What the pair chooses, from session FREE on.
    /** What could go into [slot], what hasn't been done yet first. */
    fun choices(slot: Slot, content: Content, store: Store): List<SessionPart> = when (slot) {
        Slot.NEW -> news.mapNotNull { new(it, content, store) }.distinctBy { it.id }.sortedBy { (it.page ?: it.id).replace("partner:", "barrier:").let { k -> store.finished[k] ?: store.finished["$TOGETHER:$k"] } ?: 0L }
        Slot.SOUND -> content.phonemes.mapNotNull { sound(it.id, content, store) }.sortedBy { store.finished[it.id] ?: 0L }
        Slot.STRIP -> Together.STRIPS.mapNotNull { strip(it.id) }.sortedBy { store.finished["$TOGETHER:${it.id}"] ?: 0L }
        else -> emptyList()
    }
    /** What session [n] holds now, for the page on which it is chosen. */
    fun chosen(n: Int, content: Content, store: Store): List<String> = inside(n, content, store).map { it.id }
    /** Puts [id] into session [n] or takes it out again. One new thing always stays, and there are [MOST] at the most. Another sound or situation takes the place of the one that was there. */
    fun toggle(n: Int, id: String, content: Content, store: Store) { val now = chosen(n, content, store)
        val kind = listOf("phonemes:", "strip:").find { id.startsWith(it) }; fun isNew(k: String) = !k.startsWith("phonemes:") && !k.startsWith("strip:")
        choose(n, if (kind != null) now.filterNot { it.startsWith(kind) } + id else if (id in now) { if (now.count(::isNew) > 1) now - id else now } else if (now.count(::isNew) < MOST) now + id else now, store) }
    /** Puts [ids] into session [n]. There is always something new, sound work and a situation: where one is left out, the plan's stays. */
    fun choose(n: Int, ids: List<String>, store: Store) { if (n < FREE) return
        val new = ids.filterNot { it.startsWith("phonemes:") || it.startsWith("strip:") }.take(MOST); val r = store.sessions[n] ?: SessionRun(store.day(), 0)
        store.session(n, r.copy(chosen = new + ids.filter { it.startsWith("phonemes:") }.take(1) + ids.filter { it.startsWith("strip:") }.take(1))) }

    // ---- What the guide says. A part is settled when it is opened and kept as words, so that what it teaches doesn't change it on the way: "meet cat", "ask cat dog,cat,cow", "say cat", "show body 3", "do body 3", "which done_to 2", "greet 0".
    /** Whether the hellos of session [n] are ours. Later ones open with the day and with small talk. */
    fun greets(n: Int) = n <= GREETS

    fun script(n: Int, id: String, content: Content, store: Store, seed: Int): List<String> = when (id.substringBefore(':')) {
        HELLO -> Together.HELLOS.indices.map { "greet $it" }
        BACK -> back(n, content, store, seed).ifEmpty { Together.HELLOS.indices.map { "greet $it" } }
        PointPack.KIND -> words(content.pointing.first { it.key == id }.items, content, store, seed)
        Routine.KIND -> deeds(content.routines.first { it.key == id }, seed)
        RoadItem.SI -> content.structuredInput.first { "si:${it.id}" == id }.let { s -> s.items.indices.shuffled(Random(seed)).map { "which ${s.id} $it" } }
        else -> emptyList()
    }

    private fun asked(i: PointItem, board: List<PointItem>, luck: Random) = "ask ${i.picture} " + (board.filter { it != i && !it.clashes(i) }.distinctBy { it.picture }.take(3) + i).shuffled(luck).joinToString(",") { it.picture }

    /** The words of a pack: each is met, and asked for among those met so far. Then all of them come once more. Those met on another occasion are only asked for. */
    private fun words(items: List<PointItem>, content: Content, store: Store, seed: Int): List<String> {
        val luck = Random(seed); val known = PictureBook.items(content, store).map { it.picture }.toSet(); val all = content.pointing.flatMap { it.items }
        val (old, new) = items.partition { it.picture in known }; val here = old.shuffled(luck).toMutableList(); val out = mutableListOf<String>()
        /** Others to choose from, with the two most like it always among them. A lone first picture has to have company. */
        fun board(i: PointItem): List<PointItem> { val from = here.filter { it != i && !it.clashes(i) }.shuffled(luck); val near = from.filter { it.near(i) > 0 }.sortedByDescending { it.near(i) }.take(2)
            return (near + (from - near.toSet())).ifEmpty { all.filter { it.doing == i.doing && !YesNo.fits(i, it) && !it.clashes(i) }.shuffled(luck).take(1) } }
        new.forEachIndexed { n, i ->
            out += "meet ${i.picture}"; here += i; if (n == 0 && new.size > 1) return@forEachIndexed
            out += asked(i, board(i), luck)
            // Before the next one comes, an earlier one again.
            if (n > 0) new[if (n == 1) 0 else luck.nextInt(n)].let { out += asked(it, board(it), luck) }
        }
        val last = out.lastOrNull()?.split(' ')?.get(1)
        val end = (items.shuffled(luck) + if (new.isEmpty() && items.size <= 8) items.shuffled(luck) else emptyList()).let { l -> if (l.size > 1 && l[0].picture == last) l.drop(1) + l[0] else l }
        return out + end.map { asked(it, board(it), luck) }
    }

    /** The commands of a routine, in an order in which each makes sense: shown once, then asked for. It ends soon after the last has joined. */
    private fun deeds(r: Routine, seed: Int): List<String> {
        val run = CommandRun(emptyList(), r.commands, seed); val out = mutableListOf<String>(); val waiting = r.commands.toMutableSet(); var more = 4
        while (true) { val s = run.step ?: break; if (waiting.isEmpty() && more-- == 0) break
            out += "${if (s.showing) "show" else "do"} ${r.id} ${r.commands.indexOf(s.command)}"; if (!s.showing) waiting -= s.command; run.answer(true) }
        return out
    }

    /** What the pair did last before session [n], or earlier today in it when nothing is behind them: the least known of its pictures, a few from longer ago, two sentences and some things to do. Later on some of them are to be said too. */
    private fun back(n: Int, content: Content, store: Store, seed: Int): List<String> {
        val luck = Random(seed); val run = store.sessions[n]
        fun real(r: SessionRun) = r.did.any { it.substringBefore(':') in setOf(PointPack.KIND, Routine.KIND, RoadItem.SI) }
        val from = (if (run?.back == false) run else store.sessions.filter { (k, r) -> k != n && real(r) }.values.maxByOrNull { it.at })?.did.orEmpty()
        val met = PictureBook.items(content, store).map { it.picture }.toSet(); val packed = content.pointing.flatMap { it.items }.associateBy { it.picture }
        fun sure(i: PointItem) = Content.words(i.line.ur).minOfOrNull { store.words[it]?.sure ?: 0f } ?: 0f
        val last = content.pointing.filter { it.key in from }.flatMap { it.items }.filter { it.picture in met }.shuffled(luck).sortedBy(::sure)
        val recent = last.take(5); val older = Refresh.order(content, store, seed).filter { it.picture in packed && it !in last }.take(7 - recent.size); val refresh = Refresh(content)
        val asks = (recent + older).map { asked(it, refresh.beside(it, met, luck), luck) }.filter { ',' in it }
        val which = content.structuredInput.filter { "si:${it.id}" in from }.flatMap { s -> s.items.indices.map { "which ${s.id} $it" } }.shuffled(luck).take(2)
        val routine = content.routines.filter { it.key in from }.ifEmpty { listOfNotNull(content.routines.filter { it.key in store.finished && run?.back != false }.maxByOrNull { store.finished.getValue(it.key) }) }.firstOrNull()
        val does = routine?.let { r -> val state = mutableMapOf<String, String>(); val left = r.commands.shuffled(luck).toMutableList(); List(3) { left.firstOrNull { it.fits(state) }?.also { left -= it; state += it.makes } }.filterNotNull().map { "do ${r.id} ${r.commands.indexOf(it)}" } }.orEmpty()
        val says = if (n < SAYS || store.settings.listenOnly) emptyList() else Sayable.of(last + Refresh.order(content, store, seed).filter { it.picture in packed && it !in last }, store, content.pointing).take(Together.NAMES).map { "say ${it.picture}" }
        return asks.take(4) + which + asks.drop(4) + does + says
    }

    /** What is done in the part [id] of session [n], from its [script]. [seed] turns the wording: what is missed comes back in other words. */
    fun run(n: Int, id: String, script: List<String>, content: Content, seed: Int, listenOnly: Boolean): Together {
        when (id.substringBefore(':')) {
            "strip" -> return Together.situation(id.substringAfter(':'), listenOnly || n < SAYS, tells = n >= TELLS)
            Busy.KIND -> return Busy.session(id.substringAfter(':'), listenOnly || n < SAYS)
        }
        val items = content.pointing.flatMap { it.items }.associateBy { it.picture }; val people = content.pointing.filter { it.id in PEOPLE }.flatMap { it.items }.map { it.picture }.toSet()
        fun command(w: List<String>) = content.routines.first { it.id == w[1] }.commands[w[2].toInt()]
        return Together(script.mapIndexedNotNull { at, line -> val w = line.split(' '); val turn = seed.mod(PointItem.WAYS) + at; val ways = turn % PointItem.WAYS to (turn + 1) % PointItem.WAYS
            when (w[0]) {
                "meet" -> items[w[1]]?.let { Together.meet(it, turn) }
                "ask" -> items[w[1]]?.let { i -> Together.worded(ways) { Together.point(i, it, w[2].split(',')) } }
                "say" -> items[w[1]]?.let { Together.name(it, ways.first, it.picture in people) }
                "show" -> command(w).let { c -> TogetherStep("$SHOW${w[1]}:${w[2]}", Doing.MEET, say("show", c.line), say("watch"), c.line, c.deeds.singleOrNull()?.takeIf { !it.not }?.picture) }
                "do" -> command(w).let { c -> Together.worded(ways) { Together.command("${w[1]}:${w[2]}", c.line, c.line, it) } }
                "which" -> content.structuredInput.first { it.id == w[1] }.items[w[2].toInt()].let { i -> TogetherStep("which:${w[1]}:${w[2]}", Doing.POINT, say("which", i.line), Together.LISTEN, i.line, i.target, (i.distractors.take(3) + i.target).shuffled(Random(seed + at))) }
                else -> Together.HELLOS[w[1].toInt()].let { (q, a) -> if (!listenOnly) Together.hello(q.first, q.second, a) else TogetherStep("talk:${q.first}", Doing.TALK, say("greet", q.second, a), Together.LISTEN, a) }
            }
        })
    }

    /** Keeps what came of the part [id]. Names say something about themselves, and sentences less about each of their words. A pack, routine or set gone through with the guide is done as if it had been done alone. */
    fun keep(n: Int, id: String, end: Together, content: Content, store: Store, words: Int) {
        val names = content.pointing.flatMap { p -> p.items.filter { !it.doing }.map { it.line } }.toSet(); val common = content.common
        end.knew.forEach { if (it in names) Lexicon.shown(store, common, it, 1f) else Lexicon.followed(store, common, listOf(it), 0.35f) }
        end.notYet.forEach { if (it in names) Lexicon.shown(store, common, it, -1.5f) else Lexicon.stopped(store, common, listOf(it), words, 0.35f) }
        store.meet(end.met); store.finish(TOGETHER); if (end.tale.isNotEmpty()) store.finish("$TOGETHER:${end.tale}") else if (':' in id) store.finish(id)
        did(n, id, content, store)
    }
}
