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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** Library entry card leading into the solo four-panel everyday situation strips. */
@Composable fun StripsEntry(env: Env, open: (String) -> Unit) {
    val all = env.content.strips
    if (all.isEmpty()) return
    val seen = all.count { "strip:${it.id}" in env.store.finished }
    val sub = if (seen == 0) tr("Four pictures, listened to by ear before seeing the words") else tr("Finished: %d of %d", seen, all.size)
    Entry("Everyday situations", null, sub, seen == all.size, Pic(env, "bazaar")) { open("strips") }
}

/** Shelf listing all solo everyday situation strips, with a shortcut to nurturer mode. */
@Composable fun StripsListScreen(env: Env, open: (String) -> Unit) = Page("Everyday situations", env) {
    LaunchedEffect(Unit) { env.told = null }
    Quiet("Listen first, put the four pictures in order, then read along.")
    Tiles(env.content.strips) { st, m ->
        val done = "strip:${st.id}" in env.store.finished
        Surface(
            onClick = { open("strip:${st.id}") },
            modifier = m,
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column {
                Box {
                    Photo(env, st.cover, Modifier.fillMaxWidth().aspectRatio(1f))
                    if (done) Icon(
                        Icons.Filled.Check,
                        tr("Done"),
                        Modifier.align(Alignment.TopEnd).padding(8.dp).size(22.dp),
                        MaterialTheme.colorScheme.secondary,
                    )
                }
                Text(tr(st.title), Modifier.padding(12.dp), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    OutlinedButton({ open(TOGETHER) }, Modifier.fillMaxWidth()) {
        Text(tr("Practise with someone"))
    }
}

/** Three-stage ALG solo strip flow: listen unseen (0..3), sequence re-worded cues (4..7), then read along (8). */
@OptIn(ExperimentalComposeUiApi::class)
@Composable fun StripScreen(env: Env, strip: SoloStrip) {
    val s = env.store
    val count = strip.panels.size
    val seed = rememberSaveable(strip.id) { Random.nextInt() }
    val order = remember(strip.id, seed) { strip.shuffledOrder(Random(seed)) }
    var step by rememberSaveable(strip.id) { mutableIntStateOf(0) }
    var words by rememberSaveable(strip.id, step) { mutableStateOf(false) }
    var picks by rememberSaveable(strip.id) { mutableStateOf("") }
    val picked = picks.split(" ").mapNotNull { it.toIntOrNull() }
    val allSteps = count * 2
    val listenPanel = strip.panels.getOrNull(step)
    val quizPanel = strip.panels.getOrNull(step - count)
    val pick = picked.getOrNull(step - count)

    fun speak(line: Line) {
        env.clips.stop()
        env.speaker.say(line)
    }

    LaunchedEffect(strip.id) { env.told = null }
    LaunchedEffect(strip.id, step) {
        if (!env.speaker.audible) return@LaunchedEffect
        when {
            listenPanel != null -> speak(listenPanel.line)
            quizPanel != null && pick == null -> speak(quizPanel.cue)
        }
    }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, step, 90)
    BackHandler(step > 0) { env.speaker.stop(); step-- }

    Page(
        strip.title,
        env,
        step / allSteps.toFloat(),
        bottom = {
            when {
                listenPanel != null -> Primary(if (step < count - 1) "Next picture" else "Put them in order") {
                    env.speaker.stop()
                    step++
                }
                quizPanel != null -> Primary(if (step < allSteps - 1) "Next" else "Now see the story", enabled = pick != null) {
                    env.speaker.stop()
                    step++
                }
                else -> Primary("Finish") {
                    val pairs = strip.panels.zip(picked)
                    val right = pairs.filter { (p, idx) -> p.index == idx }.map { it.first.cue }
                    val wrong = pairs.filter { (p, idx) -> p.index != idx }.map { it.first.cue }
                    strip.keep(s, env.content.common, env.aim.words, right, wrong)
                    env.back()
                }
            }
        },
    ) {
        when {
            listenPanel != null -> {
                if (step == 0) Text(tr("Look at the picture and listen. You needn't know the words yet."), style = MaterialTheme.typography.bodyLarge)
                Text(tr("%d of %d", step + 1, count), style = MaterialTheme.typography.titleMedium)
                Photo(
                    env,
                    listenPanel.image,
                    Modifier.align(Alignment.CenterHorizontally).widthIn(max = 480.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)),
                    tr("Picture %d", step + 1),
                )
                Listen(env, listenPanel.line)
                if (words || !env.speaker.audible) Panel { Scripts(listenPanel.line, s.settings, big = false, english = true) }
                if (env.speaker.audible) TextButton({ words = !words }) {
                    Text(tr(if (words) "Hide the words" else "Show the words"))
                }
            }
            quizPanel != null -> {
                Text(tr("Listen to what happens, then tap the matching picture."), style = MaterialTheme.typography.titleLarge)
                Text(tr("%d of %d", step - count + 1, count), style = MaterialTheme.typography.titleMedium)
                Listen(env, quizPanel.cue)
                if (!env.speaker.audible) Panel { Scripts(quizPanel.cue, s.settings, big = false, english = true) }
                order.withIndex().chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { (gridPos, panelIdx) ->
                            val candidate = strip.panels[panelIdx]
                            val right = panelIdx == quizPanel.index
                            val mine = pick == panelIdx
                            val desc = tr("Picture %d", gridPos + 1)
                            Surface(
                                onClick = {
                                    picks = (picked + panelIdx).joinToString(" ")
                                    if (!right && env.speaker.audible) speak(quizPanel.cue)
                                },
                                modifier = Modifier.weight(1f).aspectRatio(1f).semantics { contentDescription = desc },
                                enabled = pick == null,
                                shape = RoundedCornerShape(18.dp),
                                border = if (pick != null && right) BorderStroke(5.dp, MaterialTheme.colorScheme.secondary) else null,
                            ) {
                                Box {
                                    Photo(env, candidate.image, Modifier.fillMaxSize(), null)
                                    if (pick != null && (right || mine)) {
                                        Surface(
                                            Modifier.align(Alignment.TopEnd).padding(10.dp),
                                            RoundedCornerShape(50),
                                            if (right) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                                        ) {
                                            Icon(
                                                if (right) Icons.Filled.Check else Icons.Filled.Close,
                                                tr(if (right) "Correct" else "Not this one"),
                                                Modifier.padding(6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (pick != null) Panel { Scripts(quizPanel.cue, s.settings, big = false, english = true) }
            }
            else -> {
                val matched = strip.panels.zip(picked).count { (p, idx) -> p.index == idx }
                Text(tr("You matched %d of %d by ear", matched, count), style = MaterialTheme.typography.titleLarge)
                Quiet("Here is the whole situation. Tap a line to hear it, and hold a word for its meaning.")
                strip.panels.forEachIndexed { i, p ->
                    Panel(onClick = { speak(p.line) }) {
                        Photo(
                            env,
                            p.image,
                            Modifier.fillMaxWidth().aspectRatio(1.4f).clip(RoundedCornerShape(14.dp)),
                            tr("Picture %d", i + 1),
                        )
                        Scripts(p.line, s.settings, big = false, english = true)
                        Listen(env, p.line)
                    }
                }
            }
        }
    }
}
