package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** The way in to the maps. */
@Composable fun WayEntry(env: Env, open: (String) -> Unit) {
    val all = env.content.maps
    if (all.isEmpty()) return
    val done = all.count { it.key in env.store.finished }
    Entry("Find the way", null, if (done == 0) tr("Turn right, go past the bank: drive a car where the voice says.") else tr("Finished: %d of %d", done, all.size), done == all.size, Pic(env, "crossing")) { open(TownMap.KIND) }
}

/** Every map, in order. None is locked: the order is advice. */
@Composable fun WayListScreen(env: Env, open: (String) -> Unit) = Page("Find the way", env) {
    LaunchedEffect(Unit) { env.told = null }
    Quiet("Listen, and take the car where the voice says. There's nothing to read or say.")
    env.content.maps.forEach { m -> Entry(m.title, null, tr(m.sub), m.key in env.store.finished, Pic(env, m.cover)) { open(m.key) } }
}

/** How wide a ring is, on a map 120 wide. Stops stand at least this far apart. */
private const val RING = 15f

/** The map with the [car] on it, and a ring to tap for each of [open]. */
@Composable private fun MapView(env: Env, map: TownMap, car: Parked, trail: List<Halt>, open: List<Halt>, marked: Halt? = null, tap: (Halt) -> Unit = {}) = Look(Art.WIDTH / Art.HEIGHT) {
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(Art.WIDTH / Art.HEIGHT).clip(RoundedCornerShape(16.dp))) {
        val unit = maxWidth / Art.WIDTH; val size = unit * RING
        Passing(remember(map, car, trail) { map.picture(env.content.art.drawings, car, trail) }, Modifier.fillMaxSize())
        open.forEach { h ->
            val label = tr("Place %d", map.halts.indexOf(h) + 1)
            // On the drawing, which has the same colours in the dark. The ring that can be seen is smaller than the one that can be tapped, so that the road shows between them.
            Box(Modifier.offset(unit * h.x - size / 2, unit * h.y - size / 2).size(size).clip(CircleShape).clickable(role = Role.Button) { tap(h) }.semantics { contentDescription = label; selected = h == marked }.padding(if (h == marked) 0.dp else unit * 3.5f)
                .then(if (h == marked) Modifier.border(BorderStroke(4.dp, Color(0xFFFFD54A)), CircleShape) else Modifier.background(Color.White.copy(alpha = .8f), CircleShape).border(BorderStroke(2.dp, Color(0xFF1F3A4D)), CircleShape)))
        }
    }
}

/** A session on one map: [WayRun] decides what comes, and this page shows and says it. With a guide, a toy car is driven over a map on paper, and the screen is for the guide. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun WayScreen(env: Env, map: TownMap) {
    val s = env.store
    val seed = rememberSaveable(map.id) { Random.nextInt() }
    var answers by rememberSaveable(map.id) { mutableStateOf("") }
    val run = remember(map, seed, answers) { WayRun.replay(map, seed, answers) }
    val step = run.step
    var guided by rememberSaveable(map.id) { mutableStateOf(false) }
    // Without a voice there is nothing to hear, so the words have to be seen.
    val mute = !env.speaker.audible && !guided

    fun speak(line: Line) { env.clips.stop(); env.speaker.say(line) }
    fun answer(a: String) { env.speaker.stop(); answers = "$answers $a".trim() }

    LaunchedEffect(map.id) { env.told = null }
    LaunchedEffect(map.id, answers, guided) { if (step != null && !guided && env.speaker.audible) speak(step.say) }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, answers, 90)

    Page(map.title, env, run.progress, bottom = {
        if (step == null) Primary("Finish") { env.speaker.stop(); map.keep(s, env.content.common, env.aim.words, run.knownLines, run.missedLines); env.back() }
    }) {
        if (step == null) {
            Text(tr("You found %d of %d by ear", run.known, map.ways.size), style = MaterialTheme.typography.headlineSmall)
            MapView(env, map, run.car, emptyList(), emptyList())
            Quiet("This is everything the voice said. Hear it again whenever you like.")
            FilledTonalButton({ env.clips.stop(); env.speaker.sayAll(map.lines) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Play all")) }
            var words by rememberSaveable { mutableStateOf(false) }
            FilterChip(words, { words = !words }, { Text(tr("Show the words")) })
            if (words || !env.speaker.audible) map.lines.forEach { Scripts(it, env.settings, big = false) }
            return@Page
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!guided, { guided = false }, { Text(tr("Solo")) })
            FilterChip(guided, { guided = true; env.speaker.stop() }, { Text(tr("With a guide")) })
        }
        if (guided) {
            if (answers.isEmpty()) Panel { Text(tr("Have ready"), style = MaterialTheme.typography.titleMedium); Text(tr(map.needs)); Quiet("Only you look at the screen: it shows where the car goes.") }
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Quiet(if (step.showing) "Drive there yourself, and say this." else "Say this. They drive the car.")
                Text(step.say.read(if (env.settings.hindiFirst) "hi" else "ur"), style = MaterialTheme.typography.titleLarge)
                if (!step.showing && step.goals.size > 1) Quiet("Further along the same road is right too.")
            }
            MapView(env, map, step.goals[0].to, listOf(step.from.at) + step.goals[0].via + step.goals[0].to.at, listOf(step.goals[0].to.at), step.goals[0].to.at)
            if (step.showing) Primary("Next") { answer("+") }
            else { Primary("They got it right") { answer("+") }; OutlinedButton({ answer("-") }, Modifier.fillMaxWidth()) { Text(tr("Not yet")) } }
        } else {
            Text(tr(if (step.showing) "Listen, then tap the car" else "Listen, and tap where the car goes"), style = MaterialTheme.typography.titleLarge)
            // Words in several scripts would push the map off a small screen, so they come after it.
            if (!mute) FilledTonalButton({ speak(step.say) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) }
            val goal = step.goals[0].to.at
            MapView(env, map, step.car, if (step.showing) step.trail else emptyList(), if (step.showing) listOf(goal) else map.halts.filter { it != step.from.at }, goal.takeIf { step.showing }) { h -> if (!step.showing || h == goal) answer(h.id) }
            if (mute) Scripts(step.say, env.settings)
            Quiet("The yellow lights are the front of the car. Right and left are the driver's.")
        }
    }
}
