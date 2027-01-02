package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** The level where reading starts: the Growing Participator Approach takes it up in its third phase, and Automatic Language Growth later still. */
const val READING = 3

data class Settings(
    val showUr: Boolean = true, val showHi: Boolean = true, val showRo: Boolean = true,
    val feminine: Boolean = false, val newPerDay: Int = 8, val voice: String = "auto",
    val nudges: Nudges = Nudges(), val welcomed: Boolean = false, val urduOnly: Boolean = false,
    val readsHi: Boolean = false, val readsUr: Boolean = false,
    /** The unit of the course the learner chose to work on; blank follows the order. */
    val unit: String = "",
    /** Whether a teacher speaks the instructions, in Urdu. */
    val teacher: Boolean = true,
    /** Kinds of practice the teacher has introduced, which is done once. */
    val taught: Set<String> = emptySet(),
    /** Places whose recordings the learner has turned off, by pack title, such as "Hyderabad". New places start on. */
    val placesOff: Set<String> = emptySet(),
    /** Whether new recordings from places already on the phone download by themselves on Wi-Fi. */
    val keepUp: Boolean = false,
    /** Whether the learner has waved away the card on Today about downloading recordings. */
    val askedMore: Boolean = false,
    /** How well the learner says they speak, from 1, just starting, to 4, very comfortable. 0 if they haven't said. Only a first guess: use moves it. */
    val level: Int = 0,
    /** Which way the learner wants to lean: "ur", "hi", or blank for both. */
    val lean: String = "",
    /** Up to three keys of [Course.INTERESTS]. */
    val interests: Set<String> = emptySet(),
    /** Whether Today leaves out reading lessons, though there's a script the learner can't read. */
    val noReading: Boolean = false,
    /** The place whose voices the learner wants to hear most, as in [Places]; blank for anywhere. */
    val place: String = "",
    /** Current roadmap phase (1..6), or 0 if unset (falls back to [level]). */
    val phase: Int = 0,
    /** Speaking phase (1..6), clamped <= [effectivePhase], or 0 to follow [phase] (or 1 when [listenOnly]). */
    val speakPhase: Int = 0,
    /** Optional ALG listening-only start: suppresses production activities and :P cards on Today while leaving Library open. */
    val listenOnly: Boolean = false,
    /** True when the learner chose a phase manually so automatic phase-up waits. */
    val phasePinned: Boolean = false,
    /** True once the learner has completed or skipped the ear placement check. */
    val placed: Boolean = false,
    /** Five-stop Hindi–Urdu spectrum (0..4), or -1 if unset (falls back to [lean]). */
    val spectrum: Int = -1,
    /** Explicit opt-in to learn Devanagari; null follows [effectiveSpectrum]. */
    val learnHi: Boolean? = null,
    /** Explicit opt-in to learn Nastaliq; null follows [effectiveSpectrum]. */
    val learnUr: Boolean? = null,
    /** Whether to show optional scene illustrations for stories, conversations, and recordings. */
    val scenePics: Boolean = true,
    /** Whether the learner went through the questions at the start, rather than skipping them. */
    val answered: Boolean = false,
    /** The learner's own wish to read before [READING]. */
    val readEarly: Boolean = false,
    /** Whether the learner has nobody to practise with, so that nothing which takes two is put forward; see [Alone]. */
    val alone: Boolean = false,
    /** How the guide reads what they are to say: "ur", "hi" or "ro", "ear" for not at all, or blank for the letters that lead. */
    val guideReads: String = "",
) {
    val roman get() = showRo && !urduOnly
    /** Alias for [urduOnly] reflecting immersion mode in either Hindi or Urdu. Keeps JSON key "only" for backups. */
    val noEnglish: Boolean get() = urduOnly
    /** Effective Hindi–Urdu spectrum stop (0..4). */
    val effectiveSpectrum: Int get() = if (spectrum in 0..4) spectrum else Spectrum.fromLean(lean).stop
    /** Whether Devanagari, Hindi wording, and hi-IN ASR lead. */
    val hindiFirst: Boolean get() = effectiveSpectrum <= 2
    /** Effective listening phase (1..6). */
    val effectivePhase: Int get() = if (phase in 1..6) phase else Phase.fromLegacyLevel(level).number
    /** Effective speaking phase (1..6), never above [effectivePhase] (Rule R3). */
    /** Listening comes first: at the first two levels nothing to read is put forward, unless the learner asks. */
    val earFirst: Boolean get() = effectivePhase < READING && !readEarly
    val effectiveSpeakPhase: Int get() = (if (speakPhase in 1..6) speakPhase else if (listenOnly) 1 else effectivePhase).coerceAtMost(effectivePhase)
    val effectiveLearnHi: Boolean get() = learnHi ?: (effectiveSpectrum <= 2)
    val effectiveLearnUr: Boolean get() = learnUr ?: (effectiveSpectrum >= 3)
    /** Whether the learner already reads [s], rather than learning it. */
    fun reads(s: Script) = if (s == Script.DEVANAGARI) readsHi else readsUr
    /** Target scripts the learner opted into and doesn't yet read, in spectrum priority order. */
    val learning: List<Script> get() = buildList {
        if (hindiFirst) {
            if (effectiveLearnHi && !readsHi) add(Script.DEVANAGARI)
            if (effectiveLearnUr && !readsUr) add(Script.NASTALIQ)
        } else {
            if (effectiveLearnUr && !readsUr) add(Script.NASTALIQ)
            if (effectiveLearnHi && !readsHi) add(Script.DEVANAGARI)
        }
    }
    /** While learning [s], answers come in the other script if the learner reads that, and otherwise in roman. */
    fun romanFor(s: Script) = !urduOnly && Script.entries.none { it != s && reads(it) }
    /** In No-English mode, whether the app itself speaks in Devanagari. */
    val appInHi get() = showHi && (readsHi || !readsUr)

    val pakistani get() = place == Places.PAKISTAN

    /** Chooses the place to hear most. Pakistan with Urdu leading reads with the Urdu voice, so that it is Pakistani Urdu that is heard. */
    fun withPlace(p: String) = copy(place = p, voice = when {
        p == Places.PAKISTAN && !hindiFirst -> "ur"
        pakistani && effectiveSpectrum == 3 -> "auto"
        else -> voice
    })

    /** Moves the five-stop Hindi–Urdu slider and keeps legacy [lean], scripts, and reading targets aligned. */
    fun withSpectrum(stop: Int): Settings {
        val s = stop.coerceIn(0, 4)
        val sp = Spectrum.of(s)
        return when (s) {
            0 -> copy(spectrum = 0, lean = sp.lean, showHi = true, showUr = false, learnHi = !readsHi, learnUr = false, voice = "auto")
            1 -> copy(spectrum = 1, lean = sp.lean, showHi = true, showUr = readsUr, learnHi = !readsHi, learnUr = false, voice = "auto")
            2 -> copy(spectrum = 2, lean = sp.lean, showHi = true, showUr = readsUr || showUr, learnHi = !readsHi, learnUr = learnUr ?: false, voice = "auto")
            3 -> copy(spectrum = 3, lean = sp.lean, showUr = true, showHi = readsHi || !readsUr, learnUr = !readsUr, learnHi = false, voice = if (pakistani) "ur" else "auto")
            else -> copy(spectrum = 4, lean = sp.lean, showUr = true, showHi = readsHi, learnUr = !readsUr, learnHi = false, voice = "ur")
        }
    }

    /** Moves the learner to phase [p] (1..6) and keeps legacy [level] and [speakPhase] aligned. */
    fun withPhase(p: Int, pinned: Boolean = false): Settings {
        val target = p.coerceIn(1, 6)
        return copy(
            phase = target,
            level = Phase.toLegacyLevel(target),
            phasePinned = pinned,
            speakPhase = if (speakPhase > target) target else speakPhase,
            newPerDay = if (newPerDay in listOf(4, 8)) (if (target <= 2) 4 else 8) else newPerDay,
        )
    }
}
data class DayLog(val reviews: Int = 0, val passed: Int = 0, val fresh: Int = 0, val seconds: Int = 0, val done: Set<String> = emptySet(), val listened: Int = 0) {
    val active get() = reviews > 0 || done.isNotEmpty()
}

/** All progress, held in memory and written as one JSON document through [persist]. */
class Store(initial: String?, private val today: () -> Long = ::deviceDay, private val persist: (String) -> Unit) {
    val memory = mutableStateMapOf<String, Memory>()
    val days = mutableStateMapOf<Long, DayLog>()
    /** Activity id ("talk:mehmaan", "story:khat", "script:3", "topic:2") to last epoch day it was finished. */
    val finished = mutableStateMapOf<String, Long>()
    val scriptMisses = mutableStateMapOf<String, Int>()
    /** What the learner made of each recording, by its id. */
    val heard = mutableStateMapOf<String, Heard>()
    /** Words the learner kept, by [Kept.id]. */
    val kept = mutableStateMapOf<String, Kept>()
    /** Clips the learner kept from videos on YouTube, by [Scene.id]. */
    val scenes = mutableStateMapOf<String, Scene>()
    /** Talks with real people, as noted afterwards, by [Talk.id]. */
    val talks = mutableStateMapOf<Int, Talk>()
    /** Stories from people's lives being worked through step by step, by [LifeTalk.id]. */
    val lives = mutableStateMapOf<Int, LifeTalk>()
    /** What the learner has recorded about their days, by [Telling.id]. */
    val told = mutableStateMapOf<Int, Telling>()
    /** How far the learner and a helper have got with each everyday event, by the id of its guide; see [Events]. */
    val events = mutableStateMapOf<String, EventRun>()
    fun event(id: String) = events[id] ?: EventRun()
    fun event(id: String, change: (EventRun) -> EventRun) { val e = change(event(id)); if (e == EventRun()) events.remove(id) else events[id] = e; save() }
    /** What the pair put on their lists, by [Idea.id], and what they chose to do next, or ""; see [Lists]. */
    val ideas = mutableStateMapOf<String, Idea>()
    var chosen by mutableStateOf(""); private set
    fun choose(id: String) { chosen = id; save() }
    fun list(idea: Idea) { ideas[idea.id] = idea; save() }
    /** Takes it off, with what was put down about it. A recording of it stays. */
    fun unlist(id: String) { ideas.remove(id); events.remove(id); if (chosen == id) chosen = ""; save() }
    /** What the learner is telling a helper, by [Tale.id]; see [Tales]. */
    val tales = mutableStateMapOf<String, Tale>()
    fun tale(t: Tale) { tales[t.id] = t; save() }
    /** Changes the part it is at. */
    fun part(id: String, change: (TalePart) -> TalePart) { tales[id]?.let { tale(it.copy(parts = it.parts.dropLast(1) + change(it.part))) } }
    /** Stories in the news that the learner follows, by id. */
    val news = mutableStateMapOf<String, NewsStory>()
    fun news(s: NewsStory) { news[s.id] = s; save() }
    fun unfollow(id: String) { news.remove(id); save() }
    /** What to ask a friend, by [ToAsk.id]; see [Behind]. */
    val toAsk = mutableStateMapOf<Int, ToAsk>()
    fun toAsk(a: ToAsk) { toAsk[a.id] = a; save() }
    fun unask(id: Int) { toAsk.remove(id); save() }
    /** The recordings being gone through step by step, by the id of each; see [TenSteps]. */
    val worked = mutableStateMapOf<String, Worked>()
    fun work(w: Worked) { if (worked[w.id] != w) { worked[w.id] = w; save() } }
    /** Forgets the steps, the marks and the notes. The recording stays. */
    fun unwork(id: String) { if (worked.remove(id) != null) save() }
    /** Forgets what the learner was telling. The recordings stay. */
    fun untale(id: String) { tales.remove(id); save() }
    /** The lists of how life is divided up, by [LifeList.id]; see [LifeLists]. */
    val lifeLists = mutableStateMapOf<Long, LifeList>()
    /** Keeps a list. Whatever is added to one came from asking somebody, so it counts as practice today. */
    fun lifeList(l: LifeList) { val old = lifeLists[l.id]; if (old == l) return; lifeLists[l.id] = l; if (l.reach > (old?.reach ?: 0)) finish(ASKED) else save() }
    fun unlistLife(id: Long) { if (lifeLists.remove(id) != null) save() }
    /** The days on which a learner and a guide sat down together, with what they noted at the end; see [LookBack]. */
    val looks = mutableStateMapOf<Long, Look>()
    fun look(l: Look) { if (looks[l.day] != l) { looks[l.day] = l; save() } }
    /** How far a learner and a guide have got with each of the forty planned sessions, by its number; see [Sessions]. */
    val sessions = mutableStateMapOf<Int, SessionRun>()
    fun session(n: Int, run: SessionRun) { if (sessions[n] != run) { sessions[n] = run; save() } }
    /** Where somebody who came back after a long break started again, and how far they've got; see [Comeback]. */
    var restart by mutableStateOf<Restart?>(null); private set
    fun restart(r: Restart?) { if (restart != r) { restart = r; save() } }
    /** Plans for a few weeks on one situation, by [WeeksPlan.id]; see [Weeks]. */
    val weeks = mutableStateMapOf<String, WeeksPlan>()
    fun weeks(p: WeeksPlan) { if (weeks[p.id] != p) { weeks[p.id] = p; save() } }
    /** Forgets a plan. What was done for it stays where it was done. */
    fun unweek(id: String) { if (weeks.remove(id) != null) save() }
    /** What the learner needs most, and a note on an everyday habit. */
    var sprint by mutableStateOf(SprintState()); private set
    fun saveSprint(state: SprintState) { sprint = state; save() }
    /** What the learner said when last asked whether they are still growing; see [Growing]. */
    var grown by mutableStateOf<Grown?>(null); private set
    fun grow(g: Grown) { grown = g; save() }
    /** What Today offers, once the learner has seen it; how often they do each kind; and what they turned down, with the day. See [Guide]. */
    var offer by mutableStateOf<Agenda?>(null); private set
    /** Seconds of whole recordings played through [Flow]; shown to the learner and nobody else. */
    var listened by mutableStateOf(0); private set
    /** Seconds of beginner videos marked as watched, a second watching included. */
    var watched by mutableStateOf(0); private set
    /** How many sessions of pointing, doing and naming with a helper have been begun, so that the next one puts things in other words; see [Together.plan]. */
    var helped by mutableStateOf(0); private set
    fun sitDown() { helped++; save() }
    /** The pictures the learner has met, by name and in order; see [PictureBook]. One entry may instead be the keys of what was finished on one day, from before they were kept here. */
    var pictures by mutableStateOf(emptyList<String>()); private set
    fun meet(picture: String?) = meet(listOfNotNull(picture))
    fun meet(all: List<String>) { val new = all.distinct() - pictures.toSet(); pictures = pictures + new; if (!hear(all) && new.isNotEmpty()) save() }
    /** The day each picture was last named or asked for by ear, by its name; see [Refresh]. */
    val named = mutableStateMapOf<String, Long>()
    fun hear(picture: String) = hear(listOf(picture))
    /** Says whether anything is new. */
    fun hear(all: List<String>): Boolean { val new = all.filter { named[it] != today() }; if (new.isEmpty()) return false; new.forEach { named[it] = today() }; save(); return true }
    /** The sounds and forms that were missed in a game and haven't settled yet, by what the game calls each; see [Snags]. */
    val snags = mutableStateMapOf<String, Snag>()
    /** Keeps how one question about a sound or form went. What was never missed isn't kept. */
    fun snag(key: String, ok: Boolean) {
        val old = snags[key]; val new = if (old == null) { if (ok) return; Snag(1, 0, today()) } else old.after(ok, today())
        if (new == old) return; if (new == null) snags.remove(key) else snags[key] = new; save()
    }
    /** What has been opened, by its route, with the day: the lists mark what is started and not finished. */
    val begun = mutableStateMapOf<String, Long>()
    fun begin(key: String) { if (key !in begun) { begun[key] = today(); save() } }
    val tastes = mutableStateMapOf<Act, Taste>()
    val passed = mutableStateMapOf<String, Long>()
    /** What is known of single words, by how they are written in common.txt; see [Lexicon]. [lexicon] counts its changes. */
    val words = HashMap<String, Known>()
    var lexicon by mutableStateOf(0); private set
    internal fun learnt() { lexicon++; save() }
    /** Words looked up lately, by [Headword.id], the latest first. */
    var looked by mutableStateOf(emptyList<String>()); private set
    /** The last few searches that found something, the latest first. */
    var sought by mutableStateOf(emptyList<String>()); private set
    /** Recordings the learner reported as faulty, which are hidden. */
    val hidden get() = heard.filterValues { it.fault != null }.keys
    /** What other listeners said, for someone taking part in the votes; see [Votes]. It isn't part of the record. */
    var crowd by mutableStateOf(Crowd())
    /** Recordings not to offer: the learner's own [hidden] ones, and those set aside after other listeners' reports. */
    val away get() = hidden + crowd.hidden
    /** Told the id of each recording the learner has just answered something about. */
    var answered: (String) -> Unit = {}
    var settings by mutableStateOf(Settings())
        private set

    /** Whether there was progress from before that couldn't be read, so that this began empty. */
    val unread = initial != null && runCatching { load(initial) }.isFailure

    fun day() = today()
    /** Keeps today's list. The one before then says what the learner does and what they leave. A day without any practice says nothing. */
    fun offer(o: Agenda) {
        val old = offer; if (o == old) return
        if (old != null && old.day < o.day) {
            val did = log(old.day)
            if (did.active) old.items.forEach { i -> val t = (tastes[i.kind] ?: Taste()).let { if (it.offered >= 20) it.copy(offered = it.offered / 2, done = it.done / 2) else it }
                val yes = when (i.kind) {
                    Act.RECALL -> did.reviews > 0
                    Act.HEAR -> did.done.any { it.startsWith("clip:") }
                    Act.RETELL -> told.values.any { it.day == old.day && it.first > 0 }
                    Act.LIFE, Act.TELL -> told.values.any { it.day == old.day && it.round == i.key.substringAfter(':') }
                    Act.TOGETHER -> did.done.any { it == TOGETHER || it.startsWith("$TOGETHER:") }
                    Act.ASK -> asked(old.day)
                    else -> i.key in did.done
                }
                tastes[i.kind] = Taste(t.offered + 1, t.done + if (yes) 1 else 0, old.day) }
            passed.entries.filter { o.day - it.value > 90 }.map { it.key }.forEach(passed::remove)
        }
        offer = o; save()
    }
    /** Something the learner would rather not do now. */
    fun pass(key: String) { passed[key] = today(); save() }
    fun log(d: Long = today()) = days[d] ?: DayLog()

    fun grade(card: Card, g: Grade) {
        val before = memory[card.key]
        memory[card.key] = Fsrs.review(before, g, today())
        val l = log()
        days[today()] = l.copy(reviews = l.reviews + 1, passed = l.passed + if (g != Grade.AGAIN) 1 else 0,
            fresh = l.fresh + if (before == null && card.mode != Mode.SPEAK) 1 else 0)
        save()
    }

    /** Keeps a word. One already kept stays as it is. */
    fun keep(k: Kept) { if (k.id.length > 2 && k.id !in kept) { kept[k.id] = k; save() } }
    /** Forgets a word and how well it was known. */
    fun drop(id: String) { val k = kept.remove(id) ?: return; memory.remove(k.card); finished.remove("easy:$id"); finished.remove("easy2:$id"); finished.remove("easy3:$id"); save() }
    /** The day the learner called a kept word easy on their track, if they have; see [Track]. */
    fun easy(id: String) = finished["easy:$id"]
    fun easySecond(id: String) = finished["easy2:$id"]
    fun easyThird(id: String) = finished["easy3:$id"]
    fun easyTier(id: String): Int = when {
        "easy3:$id" in finished -> 3
        "easy2:$id" in finished -> 2
        "easy:$id" in finished -> 1
        else -> 0
    }
    fun easy(id: String, yes: Boolean) {
        if (yes) {
            when {
                "easy:$id" !in finished -> finished["easy:$id"] = today()
                "easy2:$id" !in finished -> finished["easy2:$id"] = today()
                else -> finished["easy3:$id"] = today()
            }
        } else {
            finished.remove("easy:$id")
            finished.remove("easy2:$id")
            finished.remove("easy3:$id")
        }
        save()
    }
    fun look(id: String) { if (looked.firstOrNull() != id) { looked = (listOf(id) + (looked - id)).take(30); save() } }
    /** What was searched for, once it led somewhere. */
    fun seek(words: String) { val w = words.trim(); if (w.isNotEmpty() && sought.firstOrNull() != w) { sought = (listOf(w) + (sought - w)).take(8); save() } }
    fun forgetLooked() { looked = emptyList(); sought = emptyList(); save() }
    fun mean(id: String, meaning: String) { kept[id]?.let { kept[id] = it.copy(meaning = meaning.trim()); save() } }
    /** The learner's own sentence for a word, which brings the word back tomorrow. With neither text nor voice it goes. */
    fun own(id: String, text: String, voice: Boolean) {
        val k = kept[id] ?: return
        val some = text.isNotBlank() || voice
        kept[id] = k.copy(own = if (some) Own(text.trim(), voice, today()) else null)
        if (some) memory[k.card]?.let { memory[k.card] = it.copy(due = minOf(it.due, today() + 1).coerceAtLeast(it.last + 1)) }
        save()
    }

    /** Whether the learner asked somebody about their life on day [d]: noted a talk, or took a step in a recorded one. */
    fun asked(d: Long) = talks.values.any { it.day == d } || ASKED in log(d).done
    /** Keeps where the learner is in somebody's story. */
    fun live(t: LifeTalk) { if (lives[t.id] != t) { lives[t.id] = t; save() } }
    /** Begins a story with the question [ask], or gives the one already begun with it that has no recording yet. */
    fun beginLife(ask: String): LifeTalk = lives.values.find { it.ask == ask && it.story.isEmpty() } ?: LifeTalk((lives.keys.maxOrNull() ?: 0) + 1, today(), ask).also(::live)
    /** Goes on from [t] to its next step, which counts as practice today. At the end what was understood is kept as a [Talk] too, with what is still to be asked. */
    fun step(t: LifeTalk): LifeTalk {
        val on = if (t.step != LifeStep.TELL) t.next() else {
            val old = talks[t.talk]
            val talk = Talk(old?.id ?: ((talks.keys.maxOrNull() ?: 0) + 1), today(), t.ask, t.sum.trim(), t.leftToAsk.map { it.note.trim() }.filter { it.isNotEmpty() }.joinToString("\n"))
            talks[talk.id] = talk; t.next().copy(talk = talk.id)
        }
        lives[t.id] = on
        // Heard whole and cleared up, they are easy listening from now on.
        if (t.step == LifeStep.AGAIN) {
            t.recordings.forEach { finish("clip:$it") }
            // A line counts as heard again only once it was cleared up.
            lives[t.id] = on.copy(more = on.more.map { if (AskStep.CLEARED in it.did) it.copy(did = it.did + AskStep.HEARD) else it })
        }
        finish(ASKED)
        return lives.getValue(t.id)
    }
    /** Puts the place [at] in [recording] on the list to ask more about. A recording that belongs to no story yet begins one, with no question of ours. */
    fun askMore(recording: String, at: Float) {
        val t = lives.values.sortedBy { it.id }.find { recording in it.recordings } ?: LifeTalk((lives.keys.maxOrNull() ?: 0) + 1, today(), "", LifeStep.LISTEN, recording)
        live(t.markMore(at, from = t.from(recording)))
    }
    /** Keeps [recording] as what they told about line [n] of story [id]. */
    fun answer(id: Int, n: Int, recording: String) { lives[id]?.let { live(it.answered(n, recording)); finish(ASKED) } }
    /** Line [n] of story [id] has been through [f]. Once heard again it's easy listening. */
    fun follow(id: Int, n: Int, f: AskStep) {
        val t = lives[id] ?: return; val m = t.more.find { it.n == n } ?: return
        live(t.changeMore(m.copy(did = m.did + f)))
        if (f == AskStep.HEARD && m.story != LifeTalk.ELSEWHERE) finish("clip:${m.story}")
        finish(ASKED)
    }
    /** Forgets the steps. The recordings stay among the learner's own, and what was noted at the end stays too. */
    fun unlive(id: Int) { if (lives.remove(id) != null) save() }
    fun talked(t: Talk) { talks[t.id] = t; save() }
    fun untalked(id: Int) { if (talks.remove(id) != null) save() }
    /** Keeps a clip, or changes the learner's words about one. */
    fun keep(c: Scene) { if (c.valid) { scenes[c.id] = c.copy(title = c.title.trim(), day = scenes[c.id]?.day ?: c.day, ask = c.ask.trim(), note = c.note.trim()); save() } }
    /** Forgets a clip and how well it was known. */
    fun dropScene(id: String) { val c = scenes.remove(id) ?: return; memory.remove(c.card); save() }

    /** Adds a telling, or replaces the one with its id. */
    fun tell(t: Telling) {
        told[t.id] = t
        // Telling it back is the last step of an everyday event, and of a story the guide drew.
        val event = Events.of(t.round)?.let { if (it == chosen) chosen = ""; Events.key(it) } ?: t.round.takeIf(GuideStories::holds)
        if (event != null && event !in finished) finish(event) else save()
    }
    /** Forgets a telling. Its recordings, [Sentences.files], are for whoever calls this to delete. One that repeated it stands alone from then on. */
    fun untell(id: Int) { told.remove(id); told.values.filter { it.first == id }.forEach { told[it.id] = it.copy(first = 0, rest = true) }; save() }

    /** The names of the learner's own recordings that something still refers to. */
    fun recordings(): Set<String> = (kept.values.filter { it.own?.voice == true }.map { it.file } + told.values.flatMap(Sentences::files)).toSet()

    /** A video marked as watched: watching one again on a later day is listening too. */
    fun watched(video: Watch) {
        if (finished["watch:${video.video}"] != today()) watched += video.minutes * 60
        finish("watch:${video.video}")
    }

    fun finish(id: String) {
        finished[id] = today()
        days[today()] = log().let { it.copy(done = it.done + id) }
        save()
    }

    /** A recording has played to its end in [Flow]. */
    fun played(clip: Clip) { finished[Flow.key(clip)] = today(); save() }
    fun addListening(seconds: Int) {
        if (seconds <= 0) return
        listened += seconds; addTime(seconds)
        val l = log().let { it.copy(listened = it.listened + seconds) }
        days[today()] = l
        // A minute makes it a day of practice; [Flow.GOAL] of them finish Today's listening.
        if (l.listened >= 60 && "listened" !in l.done) finish("listened")
        if (l.listened >= Flow.GOAL * 60 && Flow.ITEM !in l.done) finish(Flow.ITEM) else save()
    }

    /** [finished], with recordings that are [away] counted as done long from now: never offered again, and never holding up a unit. */
    fun past(): Map<String, Long> = finished + away.associate { "clip:$it" to Long.MAX_VALUE } +
        // When one that is away was heard, for [Cuts].
        away.mapNotNull { id -> finished["clip:$id"]?.let { d -> "on:$id" to maxOf(d, finished["on:$id"] ?: d) } }

    /** The latest listen replaces an earlier one, so an old "too hard" doesn't linger. */
    fun rate(id: String, felt: Felt?, right: Int, asked: Int, plays: Int = 0, stops: Map<Stop, Int> = emptyMap(), again: Int? = null) { heard[id] = Heard(felt, right, asked, heard[id]?.fault, heard[id]?.sounded, plays, stops, again); save(); answered(id) }
    /** What has stopped the learner in recordings, the commonest first. Empty until there is enough to tell. */
    fun stops(): List<Pair<Stop, Int>> = Stop.entries.map { s -> s to heard.values.sumOf { it.stops[s] ?: 0 } }.filter { it.second > 0 }.sortedByDescending { it.second }.takeIf { l -> l.sumOf { it.second } >= 5 }.orEmpty()
    /** How the speaker sounded to the learner. */
    fun rate(id: String, sounded: Sounded) { heard[id] = (heard[id] ?: Heard()).copy(sounded = sounded); save(); answered(id) }
    /** Reports a recording as faulty, or with null brings it back. */
    fun flag(id: String, fault: Fault?) {
        val now = (heard[id] ?: Heard()).copy(fault = fault)
        if (now == Heard()) heard.remove(id) else heard[id] = now
        save(); answered(id)
    }

    /** What the learner may choose to share: a line for each recording with its id, how it felt, first-try answers, fault and, if they said, how it sounded. Nothing else. The faulty ones come first, and there are at most [most]. */
    fun report(most: Int = Int.MAX_VALUE) = (listOf("guftagu-recordings 1") + heard.entries.filterNot { isPrivateClipId(it.key) }.sortedWith(compareBy({ it.value.fault == null }, { it.key })).take(most).map { (id, h) ->
        "$id ${h.felt?.name?.lowercase() ?: "-"} ${h.right}/${h.asked} ${h.fault?.name?.lowercase() ?: "-"}${h.sounded?.let { " " + it.name.lowercase() } ?: ""}" }).joinToString("\n")

    fun addTime(seconds: Int) {
        if (seconds <= 0) return
        days[today()] = log().let { it.copy(seconds = it.seconds + seconds) }
        save()
    }

    fun scriptAnswer(word: String, right: Boolean) {
        // The first try each day decides when the word comes back.
        val before = memory["$word:R"]
        if (before == null || before.last < today()) memory["$word:R"] = Fsrs.review(before, if (right) Grade.GOOD else Grade.AGAIN, today())
        val n = (scriptMisses[word] ?: 0) + if (right) -1 else 2
        if (n <= 0) scriptMisses.remove(word) else scriptMisses[word] = n
        save()
    }

    fun update(f: (Settings) -> Settings) { settings = f(settings); save() }

    fun playedDialogues() = finished.keys.filter { it.startsWith("talk:") }.map { it.removePrefix("talk:") }.toSet()

    /** Practice days in a row, counting back from [day], or from the day before if nothing was practised on it. Days off don't break it. */
    fun streak(day: Long = today()): Int {
        fun off(d: Long) = isoWeekday(d) !in settings.nudges.days
        var d = if (log(day).active) day else day - 1
        var n = 0
        while (log(d).active || off(d)) { if (log(d).active) n++; d-- }
        return n
    }

    fun export(): String = json(
        "version" to 1,
        "memory" to JsonObject(memory.mapValues { (_, m) -> array(listOf(m.stability, m.difficulty, m.last, m.due, m.reps, m.lapses)) }),
        "days" to JsonObject(days.entries.associate { (d, l) -> "$d" to json("r" to l.reviews, "p" to l.passed, "n" to l.fresh, "s" to l.seconds, "d" to array(l.done)).let { o -> if (l.listened == 0) o else JsonObject(o + ("l" to JsonPrimitive(l.listened))) } }),
        "finished" to JsonObject(finished.mapValues { JsonPrimitive(it.value) }),
        "misses" to JsonObject(scriptMisses.mapValues { JsonPrimitive(it.value) }),
        "heard" to JsonObject(heard.mapValues { (_, h) -> json("felt" to (h.felt?.name ?: ""), "right" to h.right, "asked" to h.asked, "fault" to (h.fault?.name ?: ""), "sounded" to (h.sounded?.name ?: ""), "plays" to h.plays).let { o -> if (h.again == null) o else JsonObject(o + ("again" to JsonPrimitive(h.again))) }.let { if (h.stops.isEmpty()) it else JsonObject(it + ("stops" to JsonObject(h.stops.entries.associate { (k, n) -> k.name to JsonPrimitive(n) }))) } }),
        "kept" to JsonObject(kept.mapValues { (_, k) -> json("word" to lines(k.word), "line" to lines(k.line), "day" to k.day, "clip" to k.clip, "at" to k.at, "meaning" to k.meaning,
            "own" to (k.own?.let { json("text" to it.text, "voice" to it.voice, "day" to it.day) } ?: json())) }),
        "told" to JsonArray(told.values.sortedBy { it.id }.map { t -> json("id" to t.id, "day" to t.day, "seconds" to t.seconds, "topic" to t.topic, "text" to t.text, "phone" to t.byPhone, "first" to t.first, "rest" to t.rest,
            "marks" to JsonArray(t.marks.map { json("at" to it.at, "slip" to it.slip.name) })).let { if (t.round.isEmpty()) it else JsonObject(it + ("round" to JsonPrimitive(t.round))) }.let { if (t.fixes.isEmpty()) it else JsonObject(it + ("fixes" to array(t.fixes))) }.let { if (t.far == 0f && t.said.isEmpty()) it else JsonObject(it + ("far" to JsonPrimitive(t.far)) + ("said" to JsonArray(t.said.map { x ->
                json("n" to x.n, "from" to x.from, "to" to x.to, "day" to x.day, "mine" to x.mine, "theirs" to x.theirs, "why" to x.why, "voice" to x.voice, "next" to x.next) }))) } }),
        "looked" to array(looked),
        "scenes" to JsonArray(scenes.values.sortedWith(compareBy({ it.day }, { it.id })).map { json("video" to it.video, "from" to it.from, "to" to it.to, "title" to it.title, "day" to it.day, "ask" to it.ask, "note" to it.note) }),
        "settings" to settings.run { json("ur" to showUr, "hi" to showHi, "ro" to showRo, "f" to feminine, "new" to newPerDay, "voice" to voice,
            // Read by versions up to 1.3.
            "hour" to if (nudges.practice < 0) -1 else nudges.practice / 60,
            "welcomed" to welcomed, "only" to urduOnly, "readsHi" to readsHi, "readsUr" to readsUr, "unit" to unit, "teacher" to teacher, "taught" to array(taught), "placesOff" to array(placesOff), "keepUp" to keepUp, "askedMore" to askedMore, "level" to level, "lean" to lean, "interests" to array(interests), "noReading" to noReading, "place" to place, "nudges" to nudges.run { json("practice" to practice, "days" to array(days), "streak" to streak,
                "phrases" to phrases, "message" to message, "weekly" to weekly, "from" to from, "to" to to, "offered" to offered) }).let { base ->
            val extra = buildMap<String, JsonElement> {
                if (answered) put("answered", JsonPrimitive(true))
                if (phase > 0) put("phase", JsonPrimitive(phase))
                if (speakPhase > 0) put("speakPhase", JsonPrimitive(speakPhase))
                if (listenOnly) put("listenOnly", JsonPrimitive(true))
                if (readEarly) put("readEarly", JsonPrimitive(true))
                if (alone) put("alone", JsonPrimitive(true))
                if (guideReads.isNotEmpty()) put("guideReads", JsonPrimitive(guideReads))
                if (phasePinned) put("phasePinned", JsonPrimitive(true))
                if (placed) put("placed", JsonPrimitive(true))
                if (spectrum in 0..4) put("spectrum", JsonPrimitive(spectrum))
                if (learnHi != null) put("learnHi", JsonPrimitive(learnHi))
                if (learnUr != null) put("learnUr", JsonPrimitive(learnUr))
                if (!scenePics) put("scenePics", JsonPrimitive(false))
            }
            if (extra.isEmpty()) base else JsonObject(base + extra)
        } },
    ).let { if (talks.isEmpty()) it else JsonObject(it + ("talks" to JsonArray(talks.values.sortedBy { t -> t.id }.map { t -> json("id" to t.id, "day" to t.day, "ask" to t.ask, "fresh" to t.fresh, "next" to t.next) }))) }.let { if (lives.isEmpty()) it else JsonObject(it + ("lives" to JsonArray(lives.values.sortedBy { t -> t.id }.map(::life)))) }.let { if (sought.isEmpty()) it else JsonObject(it + ("sought" to array(sought))) }.let { if (listened == 0) it else JsonObject(it + ("listened" to JsonPrimitive(listened))) }.let { if (watched == 0) it else JsonObject(it + ("watched" to JsonPrimitive(watched))) }.let { if (helped == 0) it else JsonObject(it + ("helped" to JsonPrimitive(helped))) }.let { if (pictures.isEmpty()) it else JsonObject(it + ("pictures" to array(pictures))) }
        // By day, since many are heard on one.
        .let { if (named.isEmpty()) it else JsonObject(it + ("named" to JsonObject(named.entries.groupBy({ e -> e.value }, { e -> e.key }).entries.sortedBy { e -> e.key }.associate { (d, l) -> "$d" to array(l.sorted()) }))) }
        .let { if (snags.isEmpty()) it else JsonObject(it + ("snags" to JsonObject(snags.mapValues { (_, x) -> array(listOf(x.times, x.right, x.day)) }))) }.let { all ->
        val o = offer; val more = listOfNotNull(o?.let { "offer" to json("day" to it.day, "sign" to it.sign, "items" to JsonArray(it.items.map { i -> array(listOf(i.kind.name, i.key, i.cause.name, i.note)) })) },
            if (tastes.isEmpty()) null else "tastes" to JsonObject(tastes.entries.associate { (k, t) -> k.name to array(listOf(t.offered, t.done, t.last)) }), if (passed.isEmpty()) null else "passed" to JsonObject(passed.mapValues { JsonPrimitive(it.value) }),
            if (begun.isEmpty()) null else "begun" to JsonObject(begun.mapValues { JsonPrimitive(it.value) }))
        if (weeks.isEmpty() && lifeLists.isEmpty() && more.isEmpty() && words.isEmpty() && sprint.isEmpty && events.isEmpty() && ideas.isEmpty() && chosen.isEmpty() && tales.isEmpty() && news.isEmpty() && toAsk.isEmpty() && worked.isEmpty() && sessions.isEmpty() && looks.isEmpty() && grown == null && restart == null) all else JsonObject(
            all + more
                + (if (words.isEmpty()) emptyList() else listOf("words" to JsonObject(words.mapValues { (_, k) -> array(listOf((k.sure * 100).toInt() / 100.0, k.met, k.last)) })))
                + (if (events.isEmpty()) emptyList() else listOf("events" to JsonObject(events.mapValues { (_, e) ->
                    json(*listOfNotNull("lived" to e.lived, "cues" to array(e.cues), "words" to array(e.words), "story" to e.story, "done" to e.done,
                        if (e.clearPace != 0) "clearPace" to e.clearPace else null).toTypedArray())
                })))
                + (if (ideas.isEmpty()) emptyList() else listOf("ideas" to JsonObject(ideas.mapValues { (_, i) -> json("kind" to i.kind.wire, "text" to i.text, "play" to i.play, "at" to i.at) })))
                + (if (lifeLists.isEmpty()) emptyList() else listOf("lifeLists" to JsonArray(lifeLists.values.sortedBy { it.id }.map { json("id" to it.id, "about" to it.about, "tie" to it.tie, "items" to JsonArray(it.items.map { i -> array(listOf(i.text, i.by)) }),
                    "asked" to array(it.asked), "names" to array(it.names), "nameless" to it.nameless, "story" to it.story, "at" to it.at) })))
                + (if (weeks.isEmpty()) emptyList() else listOf("weeks" to JsonObject(weeks.mapValues { (_, p) -> json("text" to p.text, "event" to p.event, "play" to p.play, "at" to p.at, "list" to p.list, "note" to p.note) })))
                + (if (tales.isEmpty()) emptyList() else listOf("tales" to JsonObject(tales.mapValues { (_, t) -> json("kind" to t.kind.wire, "text" to t.text, "about" to t.about, "at" to t.at, "over" to t.over,
                    "parts" to JsonArray(t.parts.map { json("told" to it.told, "note" to it.note, "story" to it.story, "clear" to it.clear, "day" to it.day, "turns" to array(it.turns)) })) })))
                + (if (news.isEmpty()) emptyList() else listOf("news" to JsonObject(news.mapValues { (_, n) -> json("name" to n.name, "topic" to n.topic, "at" to n.at, "over" to n.over, "days" to JsonArray(n.days.map { json("day" to it.day, "source" to it.source, "note" to it.note) })) })))
                + (if (toAsk.isEmpty()) emptyList() else listOf("toAsk" to JsonArray(toAsk.values.sortedBy { it.id }.map { a -> json("id" to a.id, "of" to a.recording, "ask" to a.ask, "note" to a.note, "at" to a.at, "day" to a.day, "next" to a.next, "clear" to a.clear,
                    "said" to JsonArray(a.said.map { json("day" to it.day, "text" to it.text) })) })))
                + (if (worked.isEmpty()) emptyList() else listOf("worked" to JsonObject(worked.mapValues { (_, w) -> json("at" to w.at, "parts" to w.parts, "alone" to w.alone, "step" to w.step.wire, "sum" to w.sum, "found" to w.found, "answer" to w.answer,
                    "unclear" to moments(w.unclear), "words" to moments(w.words), "life" to moments(w.life), "days" to array(w.days), "over" to w.over) })))
                + (if (sessions.isEmpty()) emptyList() else listOf("sessions" to JsonObject(sessions.entries.sortedBy { it.key }.associate { (n, r) -> "$n" to json("day" to r.day, "at" to r.at, "did" to array(r.did), "opened" to r.opened, "over" to r.over, "back" to r.back, "chosen" to array(r.chosen)) })))
                + (if (looks.isEmpty()) emptyList() else listOf("looks" to JsonArray(looks.values.sortedBy { it.day }.map { json("day" to it.day, "well" to it.well, "next" to it.next) })))
                + listOfNotNull(restart?.let { "restart" to json("day" to it.day, "level" to it.level, "at" to it.at, "did" to array(it.did), "opened" to it.opened) })
                + listOfNotNull(grown?.let { "grown" to json("day" to it.day, "follows" to it.follows?.wire.orEmpty(), "hears" to it.hears) })
                + (if (chosen.isEmpty()) emptyList() else listOf("chosen" to JsonPrimitive(chosen)))
                + (if (sprint.isEmpty) emptyList() else listOf("sprint" to json(
                    "active" to sprint.activeDomain,
                    "ratings" to JsonObject(sprint.ratings.mapValues { (_, r) -> array(listOf(r.freq, r.imp, r.skill)) }),
                    "gap" to sprint.gapNote,
                    "habit" to sprint.habit,
                )))
        ) }.toString()

    /** Replaces everything with a backup. Throws, leaving current progress untouched, if it can't be read. */
    fun restore(json: String) { load(json); save() }

    /**
     * Merges another device's backup into this store without overwriting current settings or losing progress.
     * Throws, leaving current progress untouched, if [json] can't be read.
     */
    fun merge(json: String) {
        val other = Store(null, today) {}
        other.load(json)
        other.memory.forEach { (k, m) ->
            val cur = memory[k]
            if (cur == null || m.last > cur.last || (m.last == cur.last && m.reps > cur.reps)) memory[k] = m
        }
        other.days.forEach { (d, l) ->
            val cur = days[d]
            days[d] = if (cur == null) l else DayLog(
                maxOf(cur.reviews, l.reviews),
                maxOf(cur.passed, l.passed),
                maxOf(cur.fresh, l.fresh),
                maxOf(cur.seconds, l.seconds),
                cur.done + l.done,
                maxOf(cur.listened, l.listened),
            )
        }
        other.finished.forEach { (k, day) -> finished[k] = maxOf(finished[k] ?: day, day) }
        other.named.forEach { (p, day) -> named[p] = maxOf(named[p] ?: day, day) }
        other.snags.forEach { (k, x) -> val cur = snags[k]; if (cur == null || x.day > cur.day || x.day == cur.day && x.times > cur.times) snags[k] = x }
        other.begun.forEach { (k, day) -> begun[k] = minOf(begun[k] ?: day, day) }
        other.scriptMisses.forEach { (k, n) -> scriptMisses[k] = maxOf(scriptMisses[k] ?: 0, n) }
        other.heard.forEach { (k, h) -> if (k !in heard) heard[k] = h }
        other.kept.forEach { (k, v) -> if (k !in kept) kept[k] = v }
        other.told.forEach { (id, t) -> if (id !in told) told[id] = t }
        other.talks.forEach { (id, t) -> if (id !in talks) talks[id] = t }
        other.lives.forEach { (id, t) -> if (id !in lives) lives[id] = t }
        other.scenes.forEach { (id, s) -> if (id !in scenes) scenes[id] = s }
        other.words.forEach { (w, k) ->
            val cur = words[w]
            if (cur == null || k.last > cur.last || (k.last == cur.last && k.met > cur.met)) words[w] = k
        }
        if (other.words.isNotEmpty()) lexicon++
        // The one that got further, whole: its words belong to its recording.
        other.events.forEach { (id, e) ->
            val cur = event(id)
            val pick = if (e.done > cur.done || cur.done == 0 && cur.cues.isEmpty()) e else cur
            val otherPace = if (pick === e) cur.clearPace else e.clearPace
            events[id] = pick.copy(lived = cur.lived || e.lived, clearPace = if (pick.clearPace != 0) pick.clearPace else otherPace)
        }
        other.ideas.forEach { (id, i) -> if (id !in ideas) ideas[id] = i }
        // The one that got further, whole: its parts belong together.
        other.tales.forEach { (id, t) -> val cur = tales[id]; if (cur == null || t.reach > cur.reach) tales[id] = t }
        other.weeks.forEach { (id, p) -> val cur = weeks[id]; weeks[id] = cur?.copy(list = if (cur.list == 0L) p.list else cur.list, note = cur.note.ifEmpty { p.note }) ?: p }
        other.news.forEach { (id, n) -> val cur = news[id]; if (cur == null || n.days.size > cur.days.size) news[id] = n }
        // The one that got further, whole.
        other.lifeLists.forEach { (id, l) -> val cur = lifeLists[id]; if (cur == null || l.reach > cur.reach) lifeLists[id] = l }
        // Numbers are given out on each device, so another thing under the same number gets a new one. Of the same thing, the one with more said about it stays.
        other.worked.forEach { (id, w) -> val cur = worked[id]; if (cur == null || w.reach > cur.reach) worked[id] = w }
        other.toAsk.values.sortedBy { it.id }.forEach { a ->
            val cur = toAsk.values.find { it.recording == a.recording && it.ask == a.ask && it.at == a.at && it.day == a.day && (it.note == a.note || a.ask.isNotEmpty() || a.placed) }
            if (cur == null) { val id = if (a.id in toAsk) toAsk.keys.max() + 1 else a.id; toAsk[id] = a.copy(id = id) } else if (a.said.size > cur.said.size || a.said.size == cur.said.size && a.clear) toAsk[cur.id] = a.copy(id = cur.id)
        }
        other.looks.forEach { (d, l) -> val cur = looks[d]; looks[d] = Look(d, cur?.well.orEmpty().ifEmpty { l.well }, cur?.next.orEmpty().ifEmpty { l.next }) }
        // The one held last, whole.
        other.sessions.forEach { (n, r) -> val cur = sessions[n]; if (cur == null || r.day > cur.day || r.day == cur.day && r.did.size > cur.did.size) sessions[n] = r }
        other.grown?.let { g -> if (g.day > (grown?.day ?: Long.MIN_VALUE)) grown = g }
        // The one started last, and then the one that got further.
        other.restart?.let { r -> val cur = restart; if (cur == null || compareValuesBy(r, cur, { it.day }, { it.at }, { it.did.size }) > 0) restart = r }
        if (!other.sprint.isEmpty) {
            sprint = if (sprint.isEmpty) other.sprint else sprint.copy(
                ratings = other.sprint.ratings + sprint.ratings,
                activeDomain = sprint.activeDomain.ifEmpty { other.sprint.activeDomain },
                gapNote = sprint.gapNote.ifEmpty { other.sprint.gapNote },
                habit = sprint.habit.ifEmpty { other.sprint.habit },
            )
        }
        listened = maxOf(listened, other.listened)
        watched = maxOf(watched, other.watched)
        helped = maxOf(helped, other.helped)
        looked = (looked + other.looked).distinct().take(40)
        sought = (sought + other.sought).distinct().take(40)
        save()
    }

    /** Exports saved words as RFC-4180 CSV suitable for Anki or spreadsheets. */
    fun exportWordsCsv(): String = buildString {
        fun esc(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        append("urdu,devanagari,roman,english,context_ur,context_hi,context_ro,context_en,own_sentence,day_saved\n")
        kept.values.sortedWith(compareBy({ it.day }, { it.id })).forEach { k ->
            val row = listOf(
                k.word.ur, k.word.hi, k.word.ro, k.meaning.ifBlank { k.word.en },
                k.line.ur, k.line.hi, k.line.ro, k.line.en,
                k.own?.text.orEmpty(), k.day.toString(),
            )
            append(row.joinToString(",", transform = ::esc)).append('\n')
        }
    }

    private fun load(json: String) {
        val o = Json.parseToJsonElement(json).jsonObject
        val mem = o.at("memory").jsonObject.mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive }.let { Memory(it[0].double, it[1].double, it[2].long, it[3].long, it[4].int, it[5].int) } }
        val log = o.at("days").jsonObject.entries.associate { (k, v) -> k.toLong() to v.jsonObject.run {
            DayLog(int("r"), int("p"), int("n"), int("s"), at("d").jsonArray.map { it.jsonPrimitive.content }.toSet(), get("l")?.jsonPrimitive?.int ?: 0) } }
        val fin = o.at("finished").jsonObject.mapValues { it.value.jsonPrimitive.long }
        val mis = o.at("misses").jsonObject.mapValues { it.value.jsonPrimitive.int }
        val his = o["heard"]?.jsonObject.orEmpty().mapValues { (_, v) -> v.jsonObject.run {
            Heard(Felt.entries.find { it.name == at("felt").jsonPrimitive.content }, int("right"), int("asked"), Fault.entries.find { it.name == at("fault").jsonPrimitive.content },
                Sounded.entries.find { it.name == get("sounded")?.jsonPrimitive?.content }, get("plays")?.jsonPrimitive?.int ?: 0,
                get("stops")?.jsonObject.orEmpty().mapNotNull { (k, n) -> Stop.entries.find { it.name == k }?.to(n.jsonPrimitive.int) }.toMap(), get("again")?.jsonPrimitive?.int) } }
        val kep = o["kept"]?.jsonObject.orEmpty().mapValues { (_, v) -> v.jsonObject.run {
            Kept(line(at("word")), line(at("line")), at("day").jsonPrimitive.long, at("clip").jsonPrimitive.content, at("at").jsonPrimitive.float, at("meaning").jsonPrimitive.content,
                at("own").jsonObject.takeIf { it.isNotEmpty() }?.run { Own(at("text").jsonPrimitive.content, flag("voice"), at("day").jsonPrimitive.long) }) } }
        val tol = o["told"]?.jsonArray.orEmpty().map { v -> v.jsonObject.run {
            Telling(int("id"), at("day").jsonPrimitive.long, at("seconds").jsonPrimitive.float, int("topic"), at("marks").jsonArray.mapNotNull { m -> m.jsonObject.run { Slip.entries.find { it.name == at("slip").jsonPrimitive.content }?.let { Mark(at("at").jsonPrimitive.float, it) } } },
                at("text").jsonPrimitive.content, flag("phone"), int("first"), flag("rest"), get("round")?.jsonPrimitive?.content ?: "", get("fixes")?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
                get("said")?.jsonArray.orEmpty().map { x -> x.jsonObject.run { Sentence(int("n"), at("from").jsonPrimitive.float, at("to").jsonPrimitive.float, at("day").jsonPrimitive.long, at("mine").jsonPrimitive.content, at("theirs").jsonPrimitive.content, at("why").jsonPrimitive.content, at("voice").jsonPrimitive.float, flag("next")) } },
                get("far")?.jsonPrimitive?.float ?: 0f) } }
        val loo = o["looked"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content }
        val tal = o["talks"]?.jsonArray.orEmpty().map { v -> v.jsonObject.run { Talk(int("id"), at("day").jsonPrimitive.long, at("ask").jsonPrimitive.content, at("fresh").jsonPrimitive.content, at("next").jsonPrimitive.content) } }
        val liv = o["lives"]?.jsonArray.orEmpty().map { v -> v.jsonObject.run { LifeTalk(int("id"), at("day").jsonPrimitive.long, at("ask").jsonPrimitive.content,
            LifeStep.entries.find { it.name == at("step").jsonPrimitive.content } ?: LifeStep.RECORD, at("story").jsonPrimitive.content, flag("far"), moments("unclear"), moments("more"), int("pick"), at("sum").jsonPrimitive.content, int("talk")) } }
        // The id goes into a web page, so nothing but a real one may pass.
        val sce = o["scenes"]?.jsonArray.orEmpty().map { v -> v.jsonObject.run {
            Scene(at("video").jsonPrimitive.content, at("from").jsonPrimitive.float, at("to").jsonPrimitive.float, at("title").jsonPrimitive.content, at("day").jsonPrimitive.long, at("ask").jsonPrimitive.content, at("note").jsonPrimitive.content) } }.filter { it.valid }
        val set = o.at("settings").jsonObject.run { Settings(flag("ur"), flag("hi"), flag("ro"), flag("f"), int("new"), at("voice").jsonPrimitive.content,
            nudges(get("nudges")?.jsonObject, int("hour")), flag("welcomed"), get("only")?.jsonPrimitive?.boolean ?: false,
            get("readsHi")?.jsonPrimitive?.boolean ?: false, get("readsUr")?.jsonPrimitive?.boolean ?: false, get("unit")?.jsonPrimitive?.content ?: "", get("teacher")?.jsonPrimitive?.boolean ?: true,
            get("taught")?.jsonArray?.map { it.jsonPrimitive.content }?.toSet() ?: emptySet(),
            get("placesOff")?.jsonArray?.map { it.jsonPrimitive.content }?.toSet() ?: emptySet(),
            get("keepUp")?.jsonPrimitive?.boolean ?: false, get("askedMore")?.jsonPrimitive?.boolean ?: false,
            get("level")?.jsonPrimitive?.int ?: 0, get("lean")?.jsonPrimitive?.content ?: "", get("interests")?.jsonArray?.map { it.jsonPrimitive.content }?.toSet() ?: emptySet(),
            get("noReading")?.jsonPrimitive?.boolean ?: false, get("place")?.jsonPrimitive?.content ?: "",
            get("phase")?.jsonPrimitive?.int ?: 0, get("speakPhase")?.jsonPrimitive?.int ?: 0,
            get("listenOnly")?.jsonPrimitive?.boolean ?: false, get("phasePinned")?.jsonPrimitive?.boolean ?: false,
            get("placed")?.jsonPrimitive?.boolean ?: false, get("spectrum")?.jsonPrimitive?.int ?: -1,
            get("learnHi")?.jsonPrimitive?.boolean, get("learnUr")?.jsonPrimitive?.boolean,
            get("scenePics")?.jsonPrimitive?.boolean ?: true, answered = get("answered")?.jsonPrimitive?.boolean ?: false,
            readEarly = get("readEarly")?.jsonPrimitive?.boolean ?: false,
            alone = get("alone")?.jsonPrimitive?.boolean ?: false, guideReads = get("guideReads")?.jsonPrimitive?.content ?: "") }
        // A kind or a cause from a later version is left out.
        val off = o["offer"]?.jsonObject?.run { Agenda(at("day").jsonPrimitive.long, at("sign").jsonPrimitive.content, at("items").jsonArray.map { i -> i.jsonArray.map { it.jsonPrimitive.content } }
            .mapNotNull { (k, key, c, n) -> Item(Act.entries.find { it.name == k } ?: return@mapNotNull null, key, Cause.entries.find { it.name == c } ?: Cause.KIND, n) }) }
        val tas = o["tastes"]?.jsonObject.orEmpty().mapNotNull { (k, v) -> Act.entries.find { it.name == k }?.to(v.jsonArray.map { it.jsonPrimitive.long }.let { Taste(it[0].toInt(), it[1].toInt(), it[2]) }) }.toMap()
        val pas = o["passed"]?.jsonObject.orEmpty().mapValues { it.value.jsonPrimitive.long }
        val nam = o["named"]?.jsonObject.orEmpty().flatMap { (d, l) -> l.jsonArray.map { it.jsonPrimitive.content to d.toLong() } }.toMap()
        val sna = o["snags"]?.jsonObject.orEmpty().mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive }.let { Snag(it[0].int, it[1].int, it[2].long) } }
        val beg = o["begun"]?.jsonObject.orEmpty().mapValues { it.value.jsonPrimitive.long }
        val wor = o["words"]?.jsonObject.orEmpty().mapValues { (_, v) -> v.jsonArray.map { it.jsonPrimitive }.let { Known(it[0].float, it[1].int, it[2].long) } }
        val spr = o["sprint"]?.jsonObject?.run {
            val rats = get("ratings")?.jsonObject.orEmpty().mapNotNull { (k, v) ->
                val a = v.jsonArray.map { it.jsonPrimitive.int }
                if (a.size >= 3) k to DomainRating(a[0].coerceIn(1, 5), a[1].coerceIn(1, 5), a[2].coerceIn(1, 5)) else null
            }.toMap()
            SprintState(
                ratings = rats,
                activeDomain = get("active")?.jsonPrimitive?.content ?: "",
                gapNote = get("gap")?.jsonPrimitive?.content ?: "",
                habit = get("habit")?.jsonPrimitive?.content ?: "",
            )
        } ?: SprintState()
        val eve = o["events"]?.jsonObject.orEmpty().mapValues { (_, v) -> v.jsonObject.run {
            EventRun(flag("lived"), at("cues").jsonArray.map { it.jsonPrimitive.content }, at("words").jsonArray.map { it.jsonPrimitive.content }, at("story").jsonPrimitive.content, int("done").coerceIn(0, EventStep.TELL.ordinal), (get("clearPace")?.jsonPrimitive?.int ?: 0).coerceIn(0, Events.CLEAR_OVER_30)) } }
        val ide = o["ideas"]?.jsonObject.orEmpty().mapNotNull { (id, v) -> v.jsonObject.run {
            ListKind.entries.find { it.wire == at("kind").jsonPrimitive.content }?.let { id to Idea(id, it, at("text").jsonPrimitive.content, at("play").jsonPrimitive.content, at("at").jsonPrimitive.long) } } }.toMap()
        val telling = o["tales"]?.jsonObject.orEmpty().mapNotNull { (id, v) -> v.jsonObject.run {
            val parts = at("parts").jsonArray.map { p -> p.jsonObject.run { TalePart(flag("told"), at("note").jsonPrimitive.content, at("story").jsonPrimitive.content, flag("clear"), at("day").jsonPrimitive.long, p.jsonObject["turns"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content }) } }
            TaleKind.entries.find { it.wire == at("kind").jsonPrimitive.content }?.takeIf { parts.isNotEmpty() }?.let { id to Tale(id, it, at("text").jsonPrimitive.content, at("about").jsonPrimitive.content, at("at").jsonPrimitive.long, parts, flag("over")) } } }.toMap()
        val wks = o["weeks"]?.jsonObject.orEmpty().mapValues { (id, v) -> v.jsonObject.run { WeeksPlan(id, at("text").jsonPrimitive.content, at("event").jsonPrimitive.content, at("play").jsonPrimitive.content, at("at").jsonPrimitive.long, at("list").jsonPrimitive.long, at("note").jsonPrimitive.content) } }
        val fol = o["news"]?.jsonObject.orEmpty().mapValues { (id, v) -> v.jsonObject.run { NewsStory(id, at("name").jsonPrimitive.content, at("topic").jsonPrimitive.content, at("at").jsonPrimitive.long,
            at("days").jsonArray.map { d -> d.jsonObject.run { Followed(at("day").jsonPrimitive.long, at("source").jsonPrimitive.content, at("note").jsonPrimitive.content) } }, flag("over")) } }
        val puz = o["toAsk"]?.jsonArray.orEmpty().map { v -> v.jsonObject.run { ToAsk(int("id"), at("of").jsonPrimitive.content, at("ask").jsonPrimitive.content, at("note").jsonPrimitive.content, at("at").jsonPrimitive.float, at("day").jsonPrimitive.long, at("next").jsonPrimitive.long,
            at("said").jsonArray.map { d -> d.jsonObject.run { FriendSaid(at("day").jsonPrimitive.long, at("text").jsonPrimitive.content) } }, flag("clear")) } }
        val gon = o["worked"]?.jsonObject.orEmpty().mapNotNull { (id, v) -> v.jsonObject.run { TenStep.entries.find { it.wire == at("step").jsonPrimitive.content }?.let { step ->
            id to Worked(id, at("at").jsonPrimitive.long, int("parts").coerceAtLeast(1), flag("alone"), step, at("sum").jsonPrimitive.content, at("found").jsonPrimitive.content, at("answer").jsonPrimitive.content,
                moments("unclear"), moments("words"), moments("life"), at("days").jsonArray.map { it.jsonPrimitive.long }, flag("over")) } } }.toMap()
        val sit = o["sessions"]?.jsonObject.orEmpty().mapNotNull { (n, v) -> v.jsonObject.run {
            n.toIntOrNull()?.let { it to SessionRun(at("day").jsonPrimitive.long, int("at"), at("did").jsonArray.map { d -> d.jsonPrimitive.content }.toSet(), at("opened").jsonPrimitive.content, flag("over"), flag("back"), at("chosen").jsonArray.map { c -> c.jsonPrimitive.content }) } } }.toMap()
        val sat = o["looks"]?.jsonArray.orEmpty().map { v -> v.jsonObject.run { Look(at("day").jsonPrimitive.long, at("well").jsonPrimitive.content, at("next").jsonPrimitive.content) } }
        val dom = o["lifeLists"]?.jsonArray.orEmpty().map { v -> v.jsonObject.run { LifeList(at("id").jsonPrimitive.long, at("about").jsonPrimitive.content, at("tie").jsonPrimitive.content,
            at("items").jsonArray.map { i -> LifeItem(i.jsonArray[0].jsonPrimitive.content, i.jsonArray[1].jsonPrimitive.int) }, at("asked").jsonArray.map { it.jsonPrimitive.content }, at("names").jsonArray.map { it.jsonPrimitive.content },
            flag("nameless"), at("story").jsonPrimitive.content, at("at").jsonPrimitive.float) } }
        val gro = o["grown"]?.jsonObject?.run { Grown(at("day").jsonPrimitive.long, Follows.entries.find { it.wire == at("follows").jsonPrimitive.content }, flag("hears")) }
        val res = o["restart"]?.jsonObject?.run { Restart(at("day").jsonPrimitive.long, int("level").coerceIn(1, 6), int("at").coerceAtLeast(1), at("did").jsonArray.map { it.jsonPrimitive.content }.toSet(), at("opened").jsonPrimitive.content) }
        val cho = o["chosen"]?.jsonPrimitive?.content ?: ""
        memory.clear(); memory.putAll(mem)
        ideas.clear(); ideas.putAll(ide); chosen = cho; restart = res
        tales.clear(); tales.putAll(telling)
        news.clear(); news.putAll(fol)
        weeks.clear(); weeks.putAll(wks)
        lifeLists.clear(); lifeLists.putAll(dom.associateBy { it.id })
        toAsk.clear(); toAsk.putAll(puz.associateBy { it.id })
        worked.clear(); worked.putAll(gon)
        sessions.clear(); sessions.putAll(sit)
        looks.clear(); looks.putAll(sat.associateBy { it.day })
        events.clear(); events.putAll(eve)
        words.clear(); words.putAll(wor); lexicon++
        sprint = spr; grown = gro
        offer = off; tastes.clear(); tastes.putAll(tas); passed.clear(); passed.putAll(pas)
        days.clear(); days.putAll(log)
        begun.clear(); begun.putAll(beg)
        named.clear(); named.putAll(nam)
        snags.clear(); snags.putAll(sna)
        finished.clear(); finished.putAll(fin)
        scriptMisses.clear(); scriptMisses.putAll(mis)
        heard.clear(); heard.putAll(his)
        kept.clear(); kept.putAll(kep)
        told.clear(); told.putAll(tol.associateBy { it.id })
        listened = o["listened"]?.jsonPrimitive?.int ?: 0
        watched = o["watched"]?.jsonPrimitive?.int ?: 0
        helped = o["helped"]?.jsonPrimitive?.int ?: 0
        // Before they were kept, only what was finished tells which pictures were met.
        pictures = o["pictures"]?.jsonArray?.map { it.jsonPrimitive.content }
            ?: fin.entries.filter { it.key.substringBefore(':') in setOf(PointPack.KIND, Routine.KIND, Board.KIND) && ':' in it.key }.groupBy({ it.value }, { it.key }).entries.sortedBy { it.key }.map { it.value.sorted().joinToString(" ") }
        looked = loo; sought = o["sought"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content }
        scenes.clear(); scenes.putAll(sce.associateBy { it.id })
        talks.clear(); talks.putAll(tal.associateBy { it.id })
        lives.clear(); lives.putAll(liv.associateBy { it.id })
        settings = set
    }

    /** Up to version 1.3 there was only an hour for the daily reminder. */
    private fun nudges(o: JsonObject?, hour: Int) = if (o == null) Nudges(practice = if (hour < 0) -1 else hour * 60) else o.run {
        val on = at("days").jsonArray.map { it.jsonPrimitive.int }.filter { it in 1..7 }.toSet()
        val from = int("from").coerceIn(5, 19)
        Nudges(int("practice").coerceIn(-1, 1439), on.ifEmpty { (1..7).toSet() }, flag("streak"), int("phrases").coerceIn(0, 6), flag("message"),
            flag("weekly"), from, int("to").coerceIn(from + 4, 23), flag("offered"))
    }

    private fun save() = persist(export())
}

private fun value(v: Any): JsonElement = when (v) { is JsonElement -> v; is Number -> JsonPrimitive(v); is Boolean -> JsonPrimitive(v); else -> JsonPrimitive(v.toString()) }
private fun array(l: Iterable<Any>) = JsonArray(l.map(::value))
private fun json(vararg pairs: Pair<String, Any>) = JsonObject(pairs.associate { (k, v) -> k to value(v) })
private fun lines(l: Line) = array(listOf(l.ur, l.hi, l.ro, l.en))
private fun line(e: JsonElement) = e.jsonArray.map { it.jsonPrimitive.content }.let { Line(it[0], it[1], it[2], it[3]) }
private fun life(t: LifeTalk) = json("id" to t.id, "day" to t.day, "ask" to t.ask, "step" to t.step.name, "story" to t.story, "far" to t.far, "unclear" to moments(t.unclear), "more" to moments(t.more), "pick" to t.pick, "sum" to t.sum, "talk" to t.talk)
private fun moments(l: List<Moment>) = JsonArray(l.map { m -> JsonObject(json("n" to m.n, "at" to m.at, "note" to m.note, "done" to m.done, "story" to m.story) +
    (if (m.from.isEmpty()) emptyMap() else json("from" to m.from)) + (if (m.did.isEmpty()) emptyMap() else json("did" to array(m.did.sorted().map { it.name })))) })
private fun JsonObject.moments(key: String) = at(key).jsonArray.map { v -> v.jsonObject.run { Moment(int("n"), at("at").jsonPrimitive.float, at("note").jsonPrimitive.content, flag("done"), at("story").jsonPrimitive.content,
    get("from")?.jsonPrimitive?.content ?: "", get("did")?.jsonArray.orEmpty().mapNotNull { d -> AskStep.entries.find { it.name == d.jsonPrimitive.content } }.toSet()) } }
/** What [Store.finished] calls having asked somebody about their life. */
const val ASKED = "ask"
private fun JsonObject.at(key: String) = getValue(key)
private fun JsonObject.int(key: String) = at(key).jsonPrimitive.int
private fun JsonObject.flag(key: String) = at(key).jsonPrimitive.boolean
