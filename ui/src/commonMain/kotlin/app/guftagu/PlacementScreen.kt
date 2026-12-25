package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Interactive 2–3 minute offline adaptive ear placement check (Rule R2: audio first, text hidden).
 * Places gently one step below ceiling (Phases 1..5) without writing fake entries to finished or heard.
 */
@Composable fun PlacementScreen(env: Env, done: () -> Unit = env.back) {
    val s = env.store
    val session = remember { PlacementSession(s.settings.effectivePhase) }
    var probe by remember { mutableStateOf(session.current) }
    var stepKey by remember { mutableIntStateOf(0) }
    var bookRoundIdx by remember(stepKey) { mutableIntStateOf(0) }
    var bookRight by remember(stepKey) { mutableIntStateOf(0) }
    var bookPick by remember(stepKey, bookRoundIdx) { mutableStateOf<String?>(null) }
    var clipAnswer by remember(stepKey) { mutableStateOf<String?>(null) }
    var clipFelt by remember(stepKey) { mutableStateOf<Felt?>(null) }

    DisposableEffect(Unit) { onDispose { env.clips.stop() } }

    fun finishProbe(passed: Boolean, comfortable: Boolean) {
        env.clips.stop()
        probe = session.record(passed, comfortable)
        stepKey++
    }

    val current = probe
    if (current == null) {
        val rec = session.placedPhase()
        val ph = Phase.of(rec)
        Page("Check by ear (2–3 min)", env, progress = 1f, bottom = {
            Primary(tr("Start at Phase %d", rec)) {
                PlacementCheck.apply(s, rec)
                done()
            }
            TextButton(done, Modifier.fillMaxWidth()) { Text(tr("Skip — start here")) }
        }) {
            Text(tr("Here's a good starting place for you."), style = MaterialTheme.typography.headlineSmall)
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Text(tr("We recommend Phase %d: %s", ph.number, tr(ph.title)), style = MaterialTheme.typography.titleLarge)
                Quiet(ph.summary)
            }
            Quiet("We won't mark any lessons or recordings as done.")
        }
        return
    }

    val progress = (session.history.size / 3f).coerceIn(0f, 0.95f)
    if (current.kind == ProbeKind.BOOK) {
        val book = remember(current.id) { PlacementCheck.book(env.content, current) }
        val rounds = remember(current.id) { PlacementCheck.bookRounds(book) }
        val round = rounds[bookRoundIdx]
        Page("Check by ear (2–3 min)", env, progress = progress, bottom = {
            if (bookPick != null) {
                Primary(if (bookRoundIdx + 1 < rounds.size) "Next" else "Continue") {
                    if (bookRoundIdx + 1 < rounds.size) {
                        env.clips.stop()
                        bookRoundIdx++
                    } else {
                        val (passed, comfy) = PlacementCheck.scoreBook(bookRight, rounds.size)
                        finishProbe(passed, comfy)
                    }
                }
            }
            TextButton({ s.update { it.copy(placed = true) }; env.clips.stop(); done() }, Modifier.fillMaxWidth()) { Text(tr("Skip — start here")) }
        }) {
            Text(tr("Which picture is this about?"), style = MaterialTheme.typography.titleLarge)
            PlayBar(env, book.clip, round.leaf.start, round.leaf.end, "Hear it again", alone = false)
            round.among.withIndex().chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { (i, l) ->
                        val right = l == round.leaf
                        val mine = bookPick == l.picture
                        Surface(
                            onClick = {
                                bookPick = l.picture
                                if (right) bookRight++
                            },
                            modifier = Modifier.weight(1f).aspectRatio(1f),
                            enabled = bookPick == null,
                            shape = RoundedCornerShape(18.dp),
                            border = if (bookPick != null && right) BorderStroke(5.dp, MaterialTheme.colorScheme.secondary) else null,
                        ) {
                            Box {
                                Photo(env, book.picture(l), Modifier.fillMaxSize(), tr("Picture %d", i + 1))
                                if (bookPick != null && (right || mine)) {
                                    Surface(
                                        Modifier.align(Alignment.TopEnd).padding(10.dp),
                                        RoundedCornerShape(50),
                                        if (right) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                                    ) {
                                        Icon(if (right) Icons.Filled.Check else Icons.Filled.Close, tr(if (right) "Correct" else "Not this one"), Modifier.padding(6.dp))
                                    }
                                }
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    } else {
        val clip = remember(current.id) { PlacementCheck.clip(env.content, current) }
        val q = clip.questions.first()
        val options = remember(current.id) { q.options.shuffled() }
        Page("Check by ear (2–3 min)", env, progress = progress, bottom = {
            if (clipAnswer != null && clipFelt != null) {
                Primary("Next") {
                    val (passed, comfy) = PlacementCheck.scoreClip(clipAnswer == q.options[0], clipFelt!!)
                    finishProbe(passed, comfy)
                }
            }
            TextButton({ s.update { it.copy(placed = true) }; env.clips.stop(); done() }, Modifier.fillMaxWidth()) { Text(tr("Skip — start here")) }
        }) {
            Text(tr("Listen first, without the text. Catch the gist; don't stop for every word."), style = MaterialTheme.typography.bodyLarge)
            PlayBar(env, clip, 0f, clip.seconds, "Play", alone = false)
            Panel {
                Scripts(q.line, s.settings, english = clipAnswer != null)
                options.forEach { o ->
                    Choice(clipAnswer, o, q.options[0]) { clipAnswer = o }
                }
            }
            if (clipAnswer != null) {
                Text(tr("How was it?"), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Felt.EASY to "Too easy", Felt.RIGHT to "Just right", Felt.HARD to "Too hard").forEach { (f, label) ->
                        FilterChip(clipFelt == f, { clipFelt = f }, { Text(tr(label)) })
                    }
                }
            }
        }
    }
}
