package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** Library entry card leading into the Phase 1B daily phonemic acuity suite. */
@Composable fun PhonemesEntry(env: Env, open: (String) -> Unit) {
    val all = env.content.phonemes
    if (all.isEmpty()) return
    val seen = all.count { "phonemes:${it.id}" in env.store.finished }
    val sub = if (seen == 0) tr("Tell tricky Hindi and Urdu sounds apart by ear") else tr("Finished: %d of %d", seen, all.size)
    Entry("Train your ear", null, sub, seen == all.size, Pic(env, "voices")) { open("phonemes") }
}

/** List of all minimal-pair contrast packs, sorted with register-matched packs first. */
@Composable fun PhonemesListScreen(env: Env, open: (String) -> Unit) = Page("Train your ear", env) {
    val spec = env.settings.effectiveSpectrum
    val packs = env.content.phonemes.sortedBy { if (spec in Curriculum.phonemeRegister(it, env.content.metadata)) 0 else 1 }
    LaunchedEffect(Unit) { env.told = null }
    Quiet("Listen closely before seeing any spelling. Pick each contrast pack to train your ear.")
    packs.forEach { p ->
        val done = "phonemes:${p.id}" in env.store.finished
        Entry(p.title, null, tr(p.cue), done, Pic(env, "voices")) { open("phonemes:${p.id}") }
    }
}

/** Interactive 12-step phonemic acuity session: SAME_DIFF (4), SORT (4), and PICK (4). */
@OptIn(ExperimentalComposeUiApi::class)
@Composable fun PhonemesScreen(env: Env, pack: PhonemePack) {
    val s = env.store
    val seed = rememberSaveable(pack.id) { Random.nextInt() }
    val earOnly = s.settings.noReading
    val steps = remember(pack.id, seed, earOnly) { pack.session(seed, earOnly) }
    var at by rememberSaveable(pack.id) { mutableIntStateOf(0) }
    var pick by rememberSaveable(pack.id, at) { mutableStateOf(-1) }
    var results by rememberSaveable(pack.id) { mutableStateOf("") }
    val step = steps.getOrNull(at)

    fun speak(line: Line) {
        env.clips.stop()
        env.speaker.say(line)
    }

    fun speakBoth(a: Line, b: Line) {
        env.clips.stop()
        env.speaker.sayAll(listOf(a, b))
    }

    LaunchedEffect(pack.id) { env.told = null }
    LaunchedEffect(pack.id, at) {
        if (!env.speaker.audible || step == null) return@LaunchedEffect
        val second = step.second
        if (step.kind == PhonemeKind.SAME_DIFF && second != null) speakBoth(step.first, second)
        else speak(step.first)
    }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, at, 90)
    BackHandler(at > 0 && step != null) { env.speaker.stop(); at-- }

    Page(
        pack.title,
        env,
        if (steps.isEmpty()) 1f else at.coerceAtMost(steps.size) / steps.size.toFloat(),
        bottom = {
            if (step != null) {
                Primary(if (at < steps.size - 1) "Next" else "Finish", enabled = pick >= 0) {
                    env.speaker.stop()
                    results = if (results.isEmpty()) "$pick" else "$results $pick"
                    at++
                }
            } else {
                Primary("Finish") {
                    val picks = results.split(" ").mapNotNull { it.toIntOrNull() }
                    val pairs = steps.zip(picks)
                    val right = pairs.filter { (st, ans) -> ans == st.answerIndex }.map { it.first.first }
                    val wrong = pairs.filter { (st, ans) -> ans != st.answerIndex }.map { it.first.first }
                    pack.keep(s, env.content.common, env.aim.words, right, wrong)
                    env.back()
                }
            }
        },
    ) {
        if (step == null) {
            val picks = results.split(" ").mapNotNull { it.toIntOrNull() }
            val rightCount = steps.zip(picks).count { (st, ans) -> ans == st.answerIndex }
            Text(tr("Ear training complete"), style = MaterialTheme.typography.headlineSmall)
            Text(tr("You heard %d of %d right", rightCount, steps.size), style = MaterialTheme.typography.titleLarge)
            Quiet(pack.cue)
        } else {
            val prompt = when (step.kind) {
                PhonemeKind.SAME_DIFF -> "Are these two the same sound or different?"
                PhonemeKind.SORT -> "Which sound did you hear?"
                PhonemeKind.PICK -> "Which word did you hear?"
            }
            Text(tr(prompt), style = MaterialTheme.typography.titleLarge)
            Text(tr("%d of %d", at + 1, steps.size), style = MaterialTheme.typography.titleMedium)

            val second = step.second
            if (step.kind == PhonemeKind.SAME_DIFF && second != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton({ speakBoth(step.first, second) }) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Text(tr("Play both"))
                    }
                    OutlinedButton({ speak(step.first) }) { Text(tr("Play first")) }
                    OutlinedButton({ speak(second) }) { Text(tr("Play second")) }
                }
            } else {
                FilledTonalButton({ speak(step.first) }) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Text(tr("Listen"))
                }
            }

            if (step.kind == PhonemeKind.SAME_DIFF) {
                val options = listOf("Same", "Different")
                options.forEachIndexed { idx, label ->
                    val chosen = pick == idx
                    val isRight = idx == step.answerIndex
                    val border = if (pick >= 0 && isRight) BorderStroke(3.dp, MaterialTheme.colorScheme.secondary) else null
                    val color = if (pick >= 0 && chosen && !isRight) MaterialTheme.colorScheme.errorContainer
                    else if (pick >= 0 && isRight) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow
                    Surface(
                        onClick = { pick = idx },
                        enabled = pick < 0,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = color,
                        border = border,
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(tr(label), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            if (pick >= 0 && isRight) Icon(Icons.Filled.Check, tr("Correct"), tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            } else {
                val sides = if (step.kind == PhonemeKind.SORT) listOf(pack.sideA, pack.sideB) else listOf(step.pair.a, step.pair.b)
                val showEn = step.kind == PhonemeKind.PICK && !s.settings.urduOnly
                sides.forEachIndexed { idx, line ->
                    val chosen = pick == idx
                    val isRight = idx == step.answerIndex
                    val border = if (pick >= 0 && isRight) BorderStroke(3.dp, MaterialTheme.colorScheme.secondary) else null
                    val color = if (pick >= 0 && chosen && !isRight) MaterialTheme.colorScheme.errorContainer
                    else if (pick >= 0 && isRight) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow
                    Surface(
                        onClick = { pick = idx },
                        enabled = pick < 0,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = color,
                        border = border,
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { Scripts(line, s.settings, big = false, english = showEn) }
                            if (pick >= 0 && isRight) Icon(Icons.Filled.Check, tr("Correct"), tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }

            if (pick >= 0) {
                val ok = pick == step.answerIndex
                Text(tr(if (ok) "Correct" else "Not quite"), style = MaterialTheme.typography.titleMedium)
                Quiet(pack.cue)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Panel(Modifier.weight(1f), onClick = { speak(step.pair.a) }) {
                        Scripts(step.pair.a, s.settings, big = false, english = !s.settings.urduOnly)
                    }
                    Panel(Modifier.weight(1f), onClick = { speak(step.pair.b) }) {
                        Scripts(step.pair.b, s.settings, big = false, english = !s.settings.urduOnly)
                    }
                }
            }
        }
    }
}
