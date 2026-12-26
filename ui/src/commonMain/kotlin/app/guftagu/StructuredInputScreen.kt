package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** Library entry card leading into the Phase 1B-2A structured input sets ("Listen and point"). */
@Composable fun StructuredInputEntry(env: Env, open: (String) -> Unit) {
    val all = env.content.structuredInput
    if (all.isEmpty()) return
    val seen = all.count { "si:${it.id}" in env.store.finished }
    val sub = if (seen == 0) tr("Hear a sentence and tap the matching picture before seeing the words") else tr("Finished: %d of %d", seen, all.size)
    Entry("Listen and point", null, sub, seen == all.size, Pic(env, "si_on_table")) { open("si") }
}

/** Shelf listing all structured input sets, ordered with the learner's current phase first. */
@Composable fun StructuredInputListScreen(env: Env, open: (String) -> Unit) = Page("Listen and point", env) {
    val phase = env.settings.effectivePhase
    val sets = env.content.structuredInput.sortedBy { if (Curriculum.siPhase(it, env.content.metadata) <= phase) 0 else 1 }
    LaunchedEffect(Unit) { env.told = null }
    Quiet("Listen and tap the matching picture.")
    sets.forEach { st ->
        val done = "si:${st.id}" in env.store.finished
        Entry(st.title, null, tr(st.sub), done, Pic(env, st.cover)) { open("si:${st.id}") }
    }
}

/** Comprehension-first 8-round structured input session with Solo and 1-phone With a helper modes. */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable fun StructuredInputScreen(env: Env, set: StructuredInputSet) {
    val s = env.store
    val seed = rememberSaveable(set.id) { Random.nextInt() }
    val rounds = remember(set.id, seed) { set.session(seed) }
    var at by rememberSaveable(set.id) { mutableIntStateOf(0) }
    var pick by rememberSaveable(set.id, at) { mutableStateOf(-1) }
    var helperMode by rememberSaveable(set.id) { mutableStateOf(false) }
    var results by rememberSaveable(set.id) { mutableStateOf("") }
    val round = rounds.getOrNull(at)
    val helperScript = if (env.settings.hindiFirst) "hi" else "ur"

    fun speak(line: Line) {
        env.clips.stop()
        env.speaker.say(line)
    }

    LaunchedEffect(set.id) { env.told = null }
    LaunchedEffect(set.id, at, helperMode) {
        if (!env.speaker.audible || round == null || helperMode || pick >= 0) return@LaunchedEffect
        speak(round.promptLine)
    }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, at, 90)
    BackHandler(at > 0 && round != null) { env.speaker.stop(); at-- }

    Page(
        set.title,
        env,
        if (rounds.isEmpty()) 1f else at.coerceAtMost(rounds.size) / rounds.size.toFloat(),
        bottom = {
            if (round != null) {
                Primary(if (at < rounds.size - 1) "Next" else "Finish", enabled = pick >= 0) {
                    env.speaker.stop()
                    results = if (results.isEmpty()) "$pick" else "$results $pick"
                    at++
                }
            } else {
                Primary("Finish") {
                    val picks = results.split(" ").mapNotNull { it.toIntOrNull() }
                    val pairs = rounds.zip(picks)
                    val right = pairs.filter { (r, ans) -> ans == r.answerIndex }.map { it.first.promptLine }
                    val wrong = pairs.filter { (r, ans) -> ans != r.answerIndex }.map { it.first.promptLine }
                    set.keep(s, env.content.common, env.aim.words, right, wrong)
                    env.back()
                }
            }
        },
    ) {
        if (round == null) {
            val picks = results.split(" ").mapNotNull { it.toIntOrNull() }
            val rightCount = rounds.zip(picks).count { (r, ans) -> ans == r.answerIndex }
            Text(tr("You found %d of %d by ear", rightCount, rounds.size), style = MaterialTheme.typography.headlineSmall)
            Quiet(set.sub)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!helperMode, { helperMode = false }, { Text(tr("Solo")) })
                FilterChip(helperMode, { helperMode = true; env.speaker.stop() }, { Text(tr("With a helper")) })
            }
            Text(tr("Tap the picture that matches what you hear"), style = MaterialTheme.typography.titleLarge)
            Text(tr("%d of %d", at + 1, rounds.size), style = MaterialTheme.typography.titleMedium)

            if (helperMode) {
                Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                    Quiet("Say this aloud, then let them tap the picture.")
                    Text(round.promptLine.read(helperScript), style = MaterialTheme.typography.titleLarge)
                    FilledTonalButton({ speak(round.promptLine) }) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Text(tr("Listen"))
                    }
                }
            } else {
                FilledTonalButton({ speak(round.promptLine) }) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Text(tr("Listen"))
                }
            }

            round.choices.chunked(2).forEachIndexed { rowIdx, pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEachIndexed { colIdx, tileId ->
                        val idx = rowIdx * 2 + colIdx
                        val chosen = pick == idx
                        val isRight = idx == round.answerIndex
                        val border = when {
                            pick >= 0 && isRight -> BorderStroke(3.dp, MaterialTheme.colorScheme.secondary)
                            pick >= 0 && chosen -> BorderStroke(3.dp, MaterialTheme.colorScheme.error)
                            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        }
                        val label = tr("Picture %d", idx + 1)
                        Surface(
                            onClick = {
                                if (pick < 0) {
                                    pick = idx
                                    if (!isRight && env.speaker.audible) speak(round.promptLine)
                                }
                            },
                            modifier = Modifier.weight(1f).semantics { contentDescription = label },
                            shape = RoundedCornerShape(16.dp),
                            border = border,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Box {
                                Picture(env, tileId, Modifier.fillMaxWidth().aspectRatio(1.5f))
                                if (pick >= 0 && (isRight || chosen)) {
                                    Icon(
                                        if (isRight) Icons.Filled.Check else Icons.Filled.Close,
                                        null,
                                        Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp),
                                        if (isRight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (pick >= 0) {
                Panel {
                    Text(
                        tr(if (pick == round.answerIndex) "Correct" else "Not quite"),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Scripts(round.promptLine, env.settings)
                    OutlinedButton({ speak(round.promptLine) }) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Text(tr("Hear it again"))
                    }
                }
            }
        }
    }
}
