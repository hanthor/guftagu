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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.random.Random

private const val TITLE = "Days, the clock and the weather"

/** The way in to days, dates, the clock and the weather. */
@Composable fun WhenEntry(env: Env, open: (String) -> Unit) {
    val done = When.done(env.store).size
    if (env.content.numbers.isNotEmpty()) Entry(TITLE, null, if (done == 0) tr("Hear a day, a time or the weather, and find it on a calendar or a clock.") else tr("Finished: %d of %d", done, When.SETS.size), done == When.SETS.size, Pic(env, "clock")) { open(When.KIND) }
}

/** Today, and every set in order. None is locked: the order is advice. */
@Composable fun WhenListScreen(env: Env, open: (String) -> Unit) = Page(TITLE, env) {
    LaunchedEffect(Unit) { env.told = null }
    Quiet("Listen, and tap what you hear. There's nothing to read or say.")
    Entry("Today", null, tr("The date, the time and what it's like outside"), false, Pic(env, "wx_sunny")) { open("${When.KIND}:${When.TODAY}") }
    When.SETS.forEach { Entry(it.title, null, tr(it.sub), it.key in env.store.finished, Pic(env, it.cover)) { open(it.key) } }
}

/** A calendar. Only what is in [active] can be tapped, [marked] is the one being named, and today has a ring round it. */
@Composable private fun CalendarPage(env: Env, face: Face, today: Long, active: Set<String>, marked: String?, tap: (String) -> Unit) = Look(if (face == Face.YEAR) 1.2f else if (face == Face.WEEK) 5f else 1.1f, 6.dp) {
    val colours = MaterialTheme.colorScheme
    if (face == Face.AROUND || face == Face.MONTH) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
        When.SHORT.forEach { Text(tr(it), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1, softWrap = false) }
    }
    When.rows(face, today).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) { row.forEach { c ->
        val on = c.id in active; val mark = c.id.isNotEmpty() && c.id == marked
        val said = (if (face == Face.WEEK) tr(c.label) else if (face == Face.YEAR && !env.settings.urduOnly) c.name else c.label) + if (c.today) ", " + tr("Today") else ""
        if (c.label.isEmpty()) Spacer(Modifier.weight(1f)) else Surface(
            { tap(c.id) }, Modifier.weight(1f).heightIn(min = 52.dp).semantics { contentDescription = said }, enabled = on, shape = RoundedCornerShape(12.dp),
            color = if (c.today && (on || active.isEmpty())) colours.primaryContainer else if (on) colours.surfaceContainerHigh else colours.surface,
            border = if (mark) BorderStroke(3.dp, colours.secondary) else if (c.today) BorderStroke(2.dp, colours.primary) else if (on) BorderStroke(1.dp, colours.outline) else null,
        ) { Box(contentAlignment = Alignment.Center) {
            Column(Modifier.padding(vertical = 6.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                Text(if (face == Face.WEEK) tr(c.label) else c.label, color = if (on || c.today) colours.onSurface else colours.onSurfaceVariant.copy(alpha = .6f), fontWeight = if (on) FontWeight.Bold else null, maxLines = 1, softWrap = false,
                    style = if (face == Face.WEEK) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium)
                // Someone who has no English on the screen goes by the number of the month.
                if (face == Face.YEAR && !env.settings.urduOnly) Text(c.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
            }
            // Over the corner, so that nothing moves when it comes.
            if (mark) Icon(Icons.Filled.Check, null, Modifier.align(Alignment.TopEnd).padding(3.dp).size(14.dp), colours.secondary)
        } }
    } } }
}

/** A drawing or a clock to tap. */
@Composable private fun FaceTile(env: Env, set: WhenSet?, i: PointItem, label: String, marked: Boolean, modifier: Modifier, tap: () -> Unit) {
    val clock = remember(set, i) { set?.let { When.picture(it, i) } } ?: return Tile(env, i, label, marked, modifier, tap = tap)
    Surface(tap, modifier.semantics { contentDescription = label }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = if (marked) BorderStroke(3.dp, MaterialTheme.colorScheme.secondary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Box {
            Drawn(clock, remember(clock) { env.paths(clock) }, Modifier.fillMaxWidth().aspectRatio(1.5f))
            if (marked) Icon(Icons.Filled.Check, null, Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp), MaterialTheme.colorScheme.secondary)
        }
    }
}

/** A session with one set: [PointRun] decides what comes, and this page says it and shows where it can be. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun WhenScreen(env: Env, set: WhenSet) {
    val s = env.store
    val seed = rememberSaveable(set.id) { Random.nextInt() }; val today = rememberSaveable(set.id) { s.day() }
    val order = remember(set.id, seed) { set.items(env.content.numbers, env.settings.hindiFirst, today, seed) }
    var taps by rememberSaveable(set.id) { mutableStateOf("") }
    val run = remember(order, taps) { PointRun.replay(order, seed, taps.split(' ').filter { it.isNotEmpty() }) }
    val step = run.step
    var guide by rememberSaveable(set.id) { mutableStateOf(false) }
    // Without a voice there is nothing to hear, so the words have to be seen.
    val mute = !env.speaker.audible && !guide

    fun speak(line: Line) { env.clips.stop(); env.speaker.say(line) }

    LaunchedEffect(set.id) { env.told = null }
    LaunchedEffect(set.id, taps, guide) { if (step != null && !guide && env.speaker.audible) speak(step.say) }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, taps, 90)

    Page(set.title, env, run.progress, bottom = {
        if (step == null) Primary("Finish") { env.speaker.stop(); set.keep(s, env.content.common, env.aim.words, run); env.back() }
    }) {
        if (step == null) {
            Text(tr("You found %d of %d by ear", run.known.size, order.size), style = MaterialTheme.typography.headlineSmall)
            Quiet("Tap one to hear it again.")
            var last by remember { mutableStateOf<PointItem?>(null) }
            fun again(i: PointItem) { last = i; speak(i.name()) }
            if (set.face.calendar) CalendarPage(env, set.face, today, order.map { it.picture }.toSet(), last?.picture) { id -> again(order.first { it.picture == id }) }
            else Looks(order, 1.5f) { n, i -> FaceTile(env, set, i, tr("Picture %d", n + 1), i == last, Modifier.weight(1f)) { again(i) } }
            last?.let { Scripts(it.name(), env.settings, english = true) }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!guide, { guide = false }, { Text(tr("Solo")) })
                FilterChip(guide, { guide = true; env.speaker.stop() }, { Text(tr("With a helper")) })
            }
            Text(tr(if (step.naming) "Listen, then tap this one" else "Which one is it?"), style = MaterialTheme.typography.titleLarge)
            if (guide) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Quiet("Say this aloud, then let them tap it.")
                Text(step.say.read(if (env.settings.hindiFirst) "hi" else "ur"), style = MaterialTheme.typography.titleLarge)
            }
            if (mute) Scripts(step.say, env.settings)
            if (!mute) FilledTonalButton({ speak(step.say) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) }
            fun tap(id: String) { if (!step.naming || id == step.item.picture) taps = "$taps $id".trim() }
            if (set.face.calendar) CalendarPage(env, set.face, today, step.board.map { it.picture }.toSet(), step.item.picture.takeIf { step.naming }, ::tap)
            else Looks(step.board, 1.5f) { n, i -> FaceTile(env, set, i, tr("Picture %d", n + 1), step.naming && i == step.item, Modifier.weight(1f)) { tap(i.picture) } }
        }
    }
}

/** This month with today in it, the time on a clock, and what it can be like outside. Whoever is there says which: nothing is looked up. */
@Composable private fun ColumnScope.TodayPictures(env: Env, day: Long, minute: Int, outside: String, choose: (String) -> Unit) {
    CalendarPage(env, Face.MONTH, day, emptySet(), null) {}
    val clock = remember(minute) { ClockFace.of(minute, sky = true) }
    val hour = "${minute / 60}".padStart(2, '0') + ":" + "${minute % 60}".padStart(2, '0')
    Drawn(clock, remember(clock) { env.paths(clock) }, Modifier.widthIn(max = 260.dp).fillMaxWidth().aspectRatio(1.5f).align(Alignment.CenterHorizontally).clip(RoundedCornerShape(16.dp)).semantics { contentDescription = hour })
    Text(tr("What's it like outside?"), style = MaterialTheme.typography.titleMedium)
    val across = if (tablet()) 5 else 3
    When.outside.chunked(across).forEachIndexed { row, some -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        some.forEachIndexed { i, w -> val label = if (env.settings.urduOnly) tr("Picture %d", row * across + i + 1) else w.line.en
            FaceTile(env, null, w, label, w.picture == outside, Modifier.weight(1f).semantics { selected = w.picture == outside }) { choose(if (outside == w.picture) "" else w.picture) } }
        repeat(across - some.size) { Spacer(Modifier.weight(1f)) }
    } }
}

/** Today by itself: heard first, and seen in words only when asked for. */
@Composable fun TodayScreen(env: Env) {
    val day = rememberSaveable { env.store.day() }; val minute = rememberSaveable { deviceMinute() }
    var outside by rememberSaveable { mutableStateOf("") }; var shown by rememberSaveable { mutableStateOf(false) }
    val opening = When.Opening(day, minute, outside, env.settings.hindiFirst); val lines = remember(opening) { opening.facts(env.content.numbers) }
    fun say(l: List<Line>) { env.clips.stop(); env.speaker.sayAll(l) }
    LaunchedEffect(Unit) { env.told = null; if (env.speaker.audible) say(lines) }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(env.store, outside, 90)
    Page("Today", env) {
        if (env.speaker.audible) FilledTonalButton({ say(lines) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) }
        if (shown || !env.speaker.audible) lines.forEach { Scripts(it, env.settings, big = false, english = true) } else TextButton({ shown = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show the words")) }
        TodayPictures(env, day, minute, outside) { outside = it; if (it.isNotEmpty() && env.speaker.audible) say(listOf(When.Opening(day, minute, it, env.settings.hindiFirst).facts(env.content.numbers).last())) }
        Quiet("You say what it's like outside. The app never asks where you are.")
    }
}

/**
 * How a session with someone else opens: the date, the time and the weather, on a calendar and a clock between the two.
 * [reads] is how the guide reads, or null when they have a phone of their own, which [changed] tells what is true today.
 */
@Composable internal fun TodayOpening(env: Env, title: String, reads: String?, audioFirst: Boolean, listenOnly: Boolean, changed: (String) -> Unit, done: () -> Unit) {
    val s = env.store; val numbers = env.content.numbers
    val day = rememberSaveable { s.day() }; val minute = rememberSaveable { deviceMinute() }; var outside by rememberSaveable { mutableStateOf("") }
    // The days have the names that the learner is learning.
    val opening = When.Opening(day, minute, outside, env.settings.hindiFirst); val line = remember(opening, listenOnly) { opening.guide(numbers, listenOnly) }
    CountTime(s, When.TODAY, 300)
    LaunchedEffect(opening.id) { changed(opening.id) }
    LaunchedEffect(audioFirst) { if (audioFirst && env.speaker.available) env.speaker.say(line) }
    Page(title, env, bottom = { Primary("Next") { env.speaker.stop(); done() } }) {
        if (reads != null) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(Say.HELPER.read(reads), style = MaterialTheme.typography.labelLarge)
            Helper(line, reads, true)
            Hear(env, line, reads)
        }
        Panel {
            Text(tr("You"), style = MaterialTheme.typography.labelLarge); Text(env.gist(When.learner(listenOnly)), style = MaterialTheme.typography.titleMedium)
            var meaning by rememberSaveable { mutableStateOf(false) }
            if (meaning) opening.facts(numbers).forEach { Scripts(it, env.settings, big = false, english = true); Listen(env, it) }
            else TextButton({ meaning = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show the words")) }
        }
        TodayPictures(env, day, minute, outside) { outside = it; if (it.isNotEmpty() && audioFirst && env.speaker.available) env.speaker.say(When.Opening(day, minute, it, env.settings.hindiFirst).facts(numbers).last()) }
    }
}
