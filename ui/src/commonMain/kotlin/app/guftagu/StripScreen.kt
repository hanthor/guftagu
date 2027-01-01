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
    Listing(env, env.content.strips.map { st -> Listed("strip:${st.id}", st.cover, st.title, null, "", Curriculum.stripPhase(st.id, env.content.metadata)) }, open)
    OutlinedButton({ open(TOGETHER) }, Modifier.fillMaxWidth()) {
        Text(tr("Practise with someone"))
    }
}

/**
 * Three ways through a strip. By ear: listen unseen (0..3), sequence re-worded cues (4..7), then read along (8). Then say what each person says, a picture at a time,
 * and last tell all of it as a story. Someone who has done it before can go straight to either; with listening only, there is nothing to say.
 */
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
    val saying = if (s.settings.listenOnly) emptyList() else strip.spoken
    val sayFrom = allSteps + 1
    val tellAt = sayFrom + saying.size
    val sayPanel = if (step >= sayFrom) saying.getOrNull(step - sayFrom) else null
    var shown by rememberSaveable(strip.id, step) { mutableStateOf(false) }
    var jumped by rememberSaveable(strip.id) { mutableIntStateOf(-1) }
    val done = remember(strip.id) { "strip:${strip.id}" in s.finished }
    var kept by rememberSaveable(strip.id) { mutableStateOf(false) }

    /** What was followed by ear counts once, and as soon as the pictures are done. */
    fun keep() {
        if (kept) return
        kept = true
        val pairs = strip.panels.zip(picked)
        val right = pairs.filter { (p, idx) -> p.index == idx }.map { it.first.cue }
        val wrong = pairs.filter { (p, idx) -> p.index != idx }.map { it.first.cue }
        strip.keep(s, env.content.common, env.aim.words, right, wrong)
    }
    fun jump(to: Int) { env.speaker.stop(); jumped = to; step = to }

    fun speak(line: Line) {
        env.clips.stop()
        env.speaker.say(line)
    }
    fun speak(lines: List<Line>) = lines.forEachIndexed { i, l -> if (i == 0) speak(l) else env.speaker.say(l, after = true) }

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
    BackHandler(step > 0) { env.speaker.stop(); if (step == jumped) { jumped = -1; step = 0 } else step-- }

    Page(
        strip.title,
        env,
        step / (if (saying.isEmpty()) allSteps else tellAt).toFloat(),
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
                step == allSteps && saying.isNotEmpty() -> {
                    Primary("What would they say?") { env.speaker.stop(); keep(); step++ }
                    TextButton({ keep(); env.back() }, Modifier.fillMaxWidth()) { Text(tr("Finish")) }
                }
                step == allSteps -> Primary("Finish") { keep(); env.back() }
                sayPanel != null && !shown -> Primary("Show me one way to say it") { shown = true; if (env.speaker.audible) speak(sayPanel.says) }
                sayPanel != null -> Primary(if (step < tellAt - 1) "Next" else "Tell it as a story") { env.speaker.stop(); step++ }
                !shown -> Primary("Hear it told") { shown = true; if (env.speaker.audible) speak(strip.panels.map { it.line }) }
                else -> Primary("Finish") { env.back() }
            }
        },
    ) {
        when {
            listenPanel != null -> {
                if (step == 0) Text(tr("Look at the picture and listen. You needn't know the words yet."), style = MaterialTheme.typography.bodyLarge)
                Text(tr("%d of %d", step + 1, count), style = MaterialTheme.typography.titleMedium)
                Look(1f) { Photo(env, listenPanel.image, Modifier.widthIn(max = pictureWidth()).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)), tr("Picture %d", step + 1)) }
                Listen(env, listenPanel.line)
                if (words || !env.speaker.audible) Panel { Scripts(listenPanel.line, s.settings, big = false, english = true) }
                if (env.speaker.audible) TextButton({ words = !words }) {
                    Text(tr(if (words) "Hide the words" else "Show the words"))
                }
                if (step == 0 && done && saying.isNotEmpty()) {
                    Quiet("You've done this one. Go straight to:")
                    OutlinedButton({ jump(sayFrom) }, Modifier.fillMaxWidth()) { Text(tr("What would they say?")) }
                    OutlinedButton({ jump(tellAt) }, Modifier.fillMaxWidth()) { Text(tr("Tell it as a story")) }
                }
            }
            quizPanel != null -> {
                Text(tr("Listen to what happens, then tap the matching picture."), style = MaterialTheme.typography.titleLarge)
                Text(tr("%d of %d", step - count + 1, count), style = MaterialTheme.typography.titleMedium)
                Listen(env, quizPanel.cue)
                if (!env.speaker.audible) Panel { Scripts(quizPanel.cue, s.settings, big = false, english = true) }
                Looks(order, 1f) { gridPos, panelIdx ->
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
                if (pick != null) Panel { Scripts(quizPanel.cue, s.settings, big = false, english = true) }
            }
            sayPanel != null -> {
                Text(tr("What would they say?"), style = MaterialTheme.typography.titleLarge)
                Text(tr("%d of %d", step - sayFrom + 1, saying.size), style = MaterialTheme.typography.titleMedium)
                Look(1f) { Photo(env, sayPanel.image, Modifier.widthIn(max = pictureWidth()).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)), tr("Picture %d", sayPanel.index + 1)) }
                if (!shown) Quiet("Look at the picture and say it aloud. Then compare.") else {
                    Text(tr("One way to say it"), style = MaterialTheme.typography.titleMedium)
                    sayPanel.says.forEach { l -> Panel(color = MaterialTheme.colorScheme.primaryContainer) { Scripts(l, s.settings, big = false, english = true); Listen(env, l) } }
                }
                SayIt(env, sayPanel.says.reduce { a, b -> Line("${a.ur} ${b.ur}", "${a.hi} ${b.hi}", "${a.ro} ${b.ro}", "${a.en} ${b.en}") }, shown)
            }
            step >= tellAt && saying.isNotEmpty() -> {
                Text(tr("Tell it as a story"), style = MaterialTheme.typography.titleLarge)
                Quiet("Look at the four pictures and tell what happened, in your own words.")
                Looks(strip.panels, 1f) { i, p -> Photo(env, p.image, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(18.dp)), tr("Picture %d", i + 1)) }
                if (shown) strip.panels.forEach { p -> Panel(onClick = { speak(p.line) }) { Scripts(p.line, s.settings, big = false, english = true) } }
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
