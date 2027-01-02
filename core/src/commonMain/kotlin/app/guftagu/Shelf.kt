package app.guftagu

import androidx.compose.runtime.*
import kotlin.math.ln
import kotlin.random.Random

/** Something on the shelf, and the [day] it was last worked through. */
data class Shelved(val clip: Clip, val day: Long) { val id get() = clip.id }

/** What the learner has worked through, to hear again without looking at the phone: recordings, and what the phone's voice reads. */
object Shelf {
    const val NAME = "Your listening shelf"
    /** Fewer than this is no shelf yet. */
    const val FEWEST = 3
    /** Days for which something counts as recent, and comes in every mix there's room for. After that it comes less and less. */
    const val RECENT = 14
    /** The lengths of a mix to choose from, in minutes. */
    val LENGTHS = listOf(10, 20, 40)
    /** Who speaks where the phone's voice reads. */
    const val VOICE = "The phone's voice"
    /** What a helper's recording of one word is called. */
    const val WORD = "A new word"

    /** What finishing the recording [c] is kept under. */
    fun key(c: Clip) = if (NewWords.mine(c.id)) NewWords.key(c.id) else "clip:${c.id}"

    /**
     * All that is on it, whatever phase it is from. [clips] are the recordings, the learner's private ones too, and [stories] those private ones with the words explained in them.
     * What the phone's voice reads is there only if it can be [heard]. It should all feel easy, so what was found hard stays off, and so does what was reported or waits for a check.
     */
    fun all(clips: List<Clip>, store: Store, content: Content? = null, stories: List<PrivateStory> = emptyList(), heard: Boolean = false): List<Shelved> {
        fun shelved(key: String, clip: () -> Clip) = store.finished[key]?.let { Shelved(clip(), it) }
        // One that a helper made for this learner is worth hearing however short it is.
        val recorded = clips.filter { !it.held && it.id !in store.away && (it.private || it.seconds >= Content.SHORT) && store.heard[it.id]?.felt != Felt.HARD }.mapNotNull { c -> shelved(key(c)) { c } }
        val books = content?.books.orEmpty().mapNotNull { b -> shelved("book:${b.id}") { b.clip } }
        return (recorded + books + words(stories, store) + if (heard && content != null) read(content, store) else emptyList()).distinctBy { it.id }
    }

    /** The recordings that explain a word, once the story they belong to has been worked through. They stay even if it was hard, since they are what makes it easier. */
    private fun words(stories: List<PrivateStory>, store: Store) = stories.flatMap { st ->
        val done = store.finished["clip:${st.id}"] ?: return@flatMap emptyList()
        val who = st.toClip().who
        st.clarifications.map { w ->
            Shelved(Clip("clar_${w.id}", 1, w.word, WORD, who, w.seconds.coerceAtLeast(1f), emptyList(), emptyList(), emptyList(), emptyList(), file = w.audioFile, private = true, source = st.source.wire),
                // One may be added long after the story.
                maxOf(done, minOf(w.made / DAY, store.day())))
        }
    }

    /** What the phone's voice reads: picture packs, commands, places, strips, short sentences to point at, things to make, stories and conversations. */
    private fun read(content: Content, store: Store): List<Shelved> {
        val feminine = store.settings.feminine
        fun item(key: String, title: String, kind: String, lines: () -> List<Line>) = store.finished[key]?.let { Shelved(spoken(key, title, kind, lines().map { l -> l.forSpeaker(feminine) }), it) }
        return listOf(
            content.pointing.map { p -> item(p.key, p.title, "First words, one at a time") { p.items.map { it.name() } } },
            content.routines.map { r -> item(r.key, r.title, "Hear it and do it") { r.commands.map { it.line } } },
            content.boards.map { b -> item(b.key, b.title, "Put it there") { b.lines } },
            content.maps.map { m -> item(m.key, m.title, "Find the way") { m.lines } },
            content.strips.map { st -> item("strip:${st.id}", st.title, "Everyday situations") { st.panels.map { it.line } } },
            content.structuredInput.map { x -> item("si:${x.id}", x.title, "Listen and point") { x.items.map { it.line } } },
            content.makes.map { m -> item(m.finishKey("do"), m.label, "Routines") { m.steps.map { it.told } } },
            content.allStories.map { st -> item("story:${st.id}", st.title, "Stories") { st.lines } },
            content.dialogues.map { d -> item("talk:${d.id}", d.title, "Conversations") { d.turns.flatMap { listOf(it.partner, it.best.line.copy(man = !feminine)) } } },
        ).flatten().filterNotNull()
    }

    /** [lines] for the phone's voice, as a recording a line to a part. How long it takes is a guess. */
    fun spoken(id: String, title: String, kind: String, lines: List<Line>): Clip {
        var at = 0f
        val parts = lines.map { l -> Segment(at, at + PAUSE + WORD_TIME * l.ur.split(' ').count { it.isNotBlank() }, -1, l).also { at = it.end } }
        return Clip(id, 1, title, kind, VOICE, at, emptyList(), parts, emptyList(), emptyList(), spoken = true)
    }
    private const val PAUSE = 0.6f
    private const val WORD_TIME = 0.4f
    private const val DAY = 86_400_000L

    /** Up to [minutes] of [all], in the order to play them: mostly recent ones, with an older one now and then. The same all day for the same [turn]. */
    fun mix(all: List<Shelved>, store: Store, minutes: Int, turn: Int = 0): List<Shelved> {
        val dice = Random(store.day() * 1000 + turn)
        // Drawn without putting back, each as likely as it is recent.
        val drawn = all.sortedBy { it.id }.map { c ->
            val ago = (store.day() - c.day).coerceAtLeast(0)
            c to -ln(1 - dice.nextDouble()) * maxOf(1.0, ago / RECENT.toDouble() * 3 - 2)
        }.sortedBy { it.second }.map { it.first }
        var left = minutes * 60f
        return drawn.filter { c -> (c.clip.seconds <= left).also { if (it) left -= c.clip.seconds } }.ifEmpty { drawn.take(1) }
    }
}

/** Plays recordings with [clips], and what is [Clip.spoken] with the phone's [voice], as if both were one player. */
class Voiced(private val clips: Playing, private val voice: Speaking) : Playing {
    /** What the voice was last given, or null if a recording was played since. */
    private var read by mutableStateOf<Clip?>(null)
    private var from by mutableFloatStateOf(0f)
    /** The line being read. It is kept when the voice stops, to carry on from. */
    private var line by mutableIntStateOf(0)
    private var fault by mutableStateOf(false)
    private var barred = false
    override val playing get() = if (read != null) voice.reading else clips.playing
    /** For the voice, where its line begins. */
    override val position get() = read?.let { it.segments.getOrNull(line)?.start ?: it.seconds } ?: clips.position
    override val failed get() = if (read != null) fault else clips.failed
    override val refused get() = if (read != null) barred else clips.refused
    override var onFail: () -> Unit = {}
        set(value) { field = value; clips.onFail = value }
    override fun on(clip: Clip) = read?.let { it.id == clip.id } ?: clips.on(clip)
    override fun on(clip: Clip, from: Float) = if (read != null) on(clip) && this.from == from else clips.on(clip, from)

    override fun play(clip: Clip, from: Float, to: Float, slow: Boolean, onEnd: () -> Unit) {
        stop()
        if (!clip.spoken) { read = null; clips.play(clip, from, to, slow, onEnd); return }
        read = clip; this.from = from; fault = false; barred = false
        val first = clip.segments.indexOfLast { it.start <= from }.coerceAtLeast(0)
        line = first
        if (!voice.available || clip.segments.isEmpty()) { fault = true; return }
        barred = !voice.read(clip.segments.drop(first).map { it.line }, step = { if (read === clip) line = first + it }) { whole ->
            if (read !== clip) return@read
            if (whole) { line = clip.segments.size; onEnd() } else { fault = true; onFail() }
        }
    }

    override fun stop() = if (read != null) voice.stop() else clips.stop()
}

/** New listening for as long as the learner likes: whole recordings at their level, one after another. */
object Flow {
    /** The name it goes by, on the screen and outside the app. */
    const val NAME = "Keep listening"
    /** Real recordings start at this level; before it there's nothing to follow without pictures. */
    const val LEVEL = 2
    /** Minutes of real speech a day that Today asks for. */
    const val GOAL = 10
    /** Days before Today offers a recording a second time. */
    const val REST = 3
    /** The most videos Today offers to make up the minutes. */
    const val VIDEOS = 3
    /** The key of Today's item, and what is finished once [GOAL] minutes have been heard. */
    const val ITEM = "flow"
    /** Marks a recording played through here. It isn't "finished": nothing was asked about it, so it stays off the shelf. */
    fun key(clip: Clip) = "on:${clip.id}"

    /** All that suits [level], in the order to play it: what's new before what has been heard, and the learner's own level before the easier ones, and then a step above it, so as not to run out. */
    fun queue(clips: List<Clip>, content: Content, store: Store, level: Int = store.settings.effectivePhase): List<Clip> {
        if (level < LEVEL) return emptyList()
        val at = clips.filter { !it.held && it.id !in store.away && it.seconds >= Content.SHORT && store.heard[it.id]?.felt != Felt.HARD }
            .distinctBy { it.id }.map { it to Curriculum.clipPhase(it, content.common, content.pace) }.filter { it.second <= level + 1 }
        val twins = Cuts.heard(clips, store.finished)
        fun last(c: Clip) = listOfNotNull(store.finished[key(c)], store.finished["clip:${c.id}"], twins[c.id]).maxOrNull()
        val dice = Random(store.day())
        // Someone who leans to Urdu hears Urdu and shared voices before the Hindi-only ones.
        val urdu = store.settings.effectiveSpectrum >= 3
        fun hindi(c: Clip) = urdu && Curriculum.clipRegister(c, content.metadata) <= 1
        // Shuffled first, so that one speaker or pack doesn't come all in a row; then the longest unheard leads.
        val order = at.sortedBy { it.first.id }.shuffled(dice).sortedWith(compareBy({ hindi(it.first) }, { last(it.first) ?: Long.MIN_VALUE }, { it.second > level }, { -it.second })).map { it.first }
        // A new stretch of a new recording in the queue will have been heard by the time it comes, so it waits at the end.
        val new = order.filter { last(it) == null }.map { it.id }.toSet()
        val (later, first) = order.partition { it.id in new && it.cutFrom in new }
        return first + later
    }
}

/** Plays a mix through, one recording after another. It needs no screen, so a phone can keep it going when it's locked. [heard] gets the seconds listened to. */
class ShelfRun(private val player: Playing, private val heard: (Int) -> Unit) {
    var list by mutableStateOf(emptyList<Clip>()); private set
    var at by mutableIntStateOf(0); private set
    /** Whether it's meant to be playing now. */
    var on by mutableStateOf(false); private set
    /** Whether the whole mix has been played. */
    var over by mutableStateOf(false); private set
    val clip get() = list.getOrNull(at)
    /** Whether anything can be heard now. Something else may have stopped the sound while this is [on]. */
    val sounding get() = player.playing
    /** What is being played, as the phone names it outside the app. */
    var name = Shelf.NAME; private set
    /** Told each recording that has played to its end. */
    private var ended: (Clip) -> Unit = {}
    /** Seconds into [clip]. */
    val position get() = clip.let { if (on && it != null && player.on(it)) player.position else from }
    /** Called after each change, for what the phone shows outside the app. */
    var changed: () -> Unit = {}
    private var from = 0f
    private var began = 0f
    private var owed = 0f
    init { player.onFail = { if (on) go(at + 1) } }

    fun start(mix: List<Clip>, first: Int = 0, name: String = Shelf.NAME, ended: (Clip) -> Unit = {}) { halt(); this.name = name; this.ended = ended; list = mix; over = mix.isEmpty(); go(first) }

    fun play() {
        val c = clip ?: return
        if (over) { over = false; at = 0; from = 0f; return play() }
        on = true; began = from
        player.play(c, from) { from = c.seconds; ended(c); go(at + 1) }
        when {
            // The phone won't allow sound now: it waits here, to be carried on later.
            player.refused -> { on = false; player.stop(); changed() }
            // A recording that can't be played is passed over.
            player.failed -> { from = 0f; began = 0f; if (at < list.lastIndex) { at++; play() } else end() }
            else -> changed()
        }
    }

    fun pause() { if (on) { halt(); changed() } }
    fun toggle() = if (on) pause() else play()
    fun next() = go(at + 1)
    /** To the start of this one, or the one before if it has only just begun. */
    fun back() = go(if (position > 4 || at == 0) at else at - 1)

    /** Plays the one at [n], or ends after the last. */
    fun go(n: Int) { halt(); if (n in list.indices) { over = false; at = n; from = 0f; play() } else end() }

    fun stop() { halt(); if (list.isNotEmpty()) { list = emptyList(); at = 0; from = 0f; over = false; changed() } }

    private fun end() { on = false; over = true; from = 0f; changed() }
    private fun halt() {
        if (!on) return
        val c = clip; val to = if (from > began) from else if (c != null && player.on(c)) player.position else from
        owed += (to - began).coerceAtLeast(0f); owed.toInt().let { if (it > 0) { heard(it); owed -= it } }
        // A little is said again on coming back, to pick up the thread.
        on = false; from = maxOf(0f, to - 2); player.stop()
    }
}
