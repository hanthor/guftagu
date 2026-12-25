package app.guftagu

import kotlin.random.Random

enum class ProbeKind { BOOK, CLIP }

/**
 * One offline adaptive placement probe backed by bundled assets (Rule R2: audio first, text hidden).
 * [boundary] is the phase being tested (e.g. 2 means "can this learner handle Phase 2?").
 */
data class PlacementProbe(
    val id: String,
    val boundary: Int,
    val kind: ProbeKind,
    val assetId: String,
    val fallbackId: String,
)

/** Outcome of one placement probe. */
data class ProbeResult(
    val probe: PlacementProbe,
    val passed: Boolean,
    val comfortable: Boolean,
)

/**
 * Four-probe offline adaptive staircase using already-bundled books and voices.
 * Places learners gently one step below their ceiling (clamped to Phases 1..5; Phase 6 is earned or manual).
 * Never writes fake entries to [Store.finished] or [Store.heard].
 */
object PlacementCheck {
    val PROBES: List<PlacementProbe> = listOf(
        PlacementProbe("probe-a", 2, ProbeKind.BOOK, "read", "tall"),
        PlacementProbe("probe-b", 3, ProbeKind.CLIP, "order", "machhli"),
        PlacementProbe("probe-c", 4, ProbeKind.CLIP, "khana", "chulha"),
        PlacementProbe("probe-d", 5, ProbeKind.CLIP, "mol", "salan"),
    )

    fun probeById(id: String): PlacementProbe = PROBES.first { it.id == id }

    /** Resolves the picture book for a [ProbeKind.BOOK] probe. */
    fun book(content: Content, probe: PlacementProbe): Book =
        content.books.find { it.id == probe.assetId }
            ?: content.books.first { it.id == probe.fallbackId }

    /** Resolves the voice clip for a [ProbeKind.CLIP] probe. */
    fun clip(content: Content, probe: PlacementProbe): Clip =
        content.clips.find { it.id == probe.assetId && it.questions.isNotEmpty() }
            ?: content.clips.first { it.id == probe.fallbackId && it.questions.isNotEmpty() }

    /** Two ear-to-picture rounds for Probe A. */
    fun bookRounds(book: Book, seed: Int = 7): List<Book.Round> =
        book.rounds(Random(seed)).take(2)

    fun scoreBook(rightCount: Int, total: Int = 2): Pair<Boolean, Boolean> =
        (rightCount >= 1) to (rightCount >= total)

    fun scoreClip(answeredRight: Boolean, felt: Felt): Pair<Boolean, Boolean> {
        val passed = answeredRight && felt != Felt.HARD
        val comfortable = passed && felt == Felt.EASY
        return passed to comfortable
    }

    /** Applies the recommended phase without touching [Store.finished] or [Store.heard]. */
    fun apply(store: Store, placedPhase: Int) {
        val target = placedPhase.coerceIn(1, 5)
        store.update { it.withPhase(target, pinned = false).copy(placed = true) }
    }
}

/**
 * Stateful adaptive staircase (3 probes max) starting at the probe matching the learner's can-do pick.
 */
class PlacementSession(startCanDo: Int) {
    private val results = mutableListOf<ProbeResult>()
    val history: List<ProbeResult> get() = results

    val startCanDo: Int = startCanDo.coerceIn(1, 6)
    var current: PlacementProbe? = initialProbe(this.startCanDo)
        private set

    val done: Boolean get() = current == null

    fun record(passed: Boolean, comfortable: Boolean): PlacementProbe? {
        val probe = current ?: return null
        results += ProbeResult(probe, passed, comfortable)
        current = nextProbe(probe, passed)
        return current
    }

    private fun initialProbe(canDo: Int): PlacementProbe = when (canDo) {
        1, 2 -> PlacementCheck.PROBES[0] // A
        3 -> PlacementCheck.PROBES[1]    // B
        4 -> PlacementCheck.PROBES[2]    // C
        else -> PlacementCheck.PROBES[3] // D
    }

    private fun nextProbe(justDone: PlacementProbe, passed: Boolean): PlacementProbe? {
        val a = PlacementCheck.PROBES[0]
        val b = PlacementCheck.PROBES[1]
        val c = PlacementCheck.PROBES[2]
        val d = PlacementCheck.PROBES[3]
        if (results.size >= 3) return null
        return when (startCanDo) {
            1, 2 -> when (justDone.id) {
                a.id -> if (passed) b else null
                b.id -> if (passed) c else null
                else -> null
            }
            3 -> when (justDone.id) {
                b.id -> if (passed) c else a
                else -> null
            }
            4 -> when (justDone.id) {
                c.id -> if (passed) d else b
                else -> null
            }
            else -> when (justDone.id) {
                d.id -> if (passed) null else c
                c.id -> if (passed) null else b
                else -> null
            }
        }
    }

    /**
     * Gentle placement: one step below the learner's ceiling, clamped to 1..5.
     * Phase 6 is always earned or manually chosen on the Roadmap.
     */
    fun placedPhase(): Int {
        if (results.isEmpty()) return startCanDo.coerceIn(1, 5)
        val highestPassed = results.filter { it.passed }.maxByOrNull { it.probe.boundary }
            ?: return 1
        val ceiling = if (highestPassed.comfortable) highestPassed.probe.boundary else highestPassed.probe.boundary - 1
        return ceiling.coerceIn(1, 5)
    }
}
