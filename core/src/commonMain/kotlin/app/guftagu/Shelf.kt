package app.guftagu

import androidx.compose.runtime.*
import kotlin.math.ln
import kotlin.random.Random

/** Recordings the learner has worked through, to hear again without looking at the phone. */
object Shelf {
    const val NAME = "Your listening shelf"
    /** Fewer than this is no shelf yet. */
    const val FEWEST = 3
    /** Days for which a recording counts as recent, and comes in every mix there's room for. After that it comes less and less. */
    const val RECENT = 14
    /** The lengths of a mix to choose from, in minutes. */
    val LENGTHS = listOf(10, 20, 40)

    /** What may be on it: heard to the end, not found hard, and neither reported nor waiting for a check. It should all feel easy. */
    fun all(clips: List<Clip>, store: Store): List<Clip> =
        clips.filter { "clip:${it.id}" in store.finished && !it.held && it.id !in store.away && it.seconds >= Content.SHORT && store.heard[it.id]?.felt != Felt.HARD }.distinctBy { it.id }

    /** Up to [minutes] of [all], in the order to play them: mostly recent ones, with an older one now and then. The same all day for the same [turn]. */
    fun mix(all: List<Clip>, store: Store, minutes: Int, turn: Int = 0): List<Clip> {
        val dice = Random(store.day() * 1000 + turn)
        // Drawn without putting back, each as likely as it is recent.
        val drawn = all.sortedBy { it.id }.map { c ->
            val ago = (store.day() - store.finished.getValue("clip:${c.id}")).coerceAtLeast(0)
            c to -ln(1 - dice.nextDouble()) * maxOf(1.0, ago / RECENT.toDouble() * 3 - 2)
        }.sortedBy { it.second }.map { it.first }
        var left = minutes * 60f
        return drawn.filter { c -> (c.seconds <= left).also { if (it) left -= c.seconds } }.ifEmpty { drawn.take(1) }
    }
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
        // Shuffled first, so that one speaker or pack doesn't come all in a row; then the longest unheard leads.
        val order = at.sortedBy { it.first.id }.shuffled(dice).sortedWith(compareBy({ last(it.first) ?: Long.MIN_VALUE }, { it.second > level }, { -it.second })).map { it.first }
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
