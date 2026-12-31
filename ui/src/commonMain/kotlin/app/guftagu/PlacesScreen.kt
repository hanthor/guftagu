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
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** The way in to the boards. */
@Composable fun PlacesEntry(env: Env, open: (String) -> Unit) {
    val all = env.content.boards
    if (all.isEmpty()) return
    val done = all.count { it.key in env.store.finished }
    Entry("Put it there", null, if (done == 0) tr("A room, a market and a town: hear where things go, and put them there.") else tr("Finished: %d of %d", done, all.size), done == all.size, Pic(env, all.first().cover)) { open(Board.KIND) }
}

/** Every board, in order. None is locked: the order is advice. */
@Composable fun PlacesListScreen(env: Env, open: (String) -> Unit) = Page("Put it there", env) {
    LaunchedEffect(Unit) { env.told = null }
    Quiet("Listen, and put things where the voice says. There's nothing to read or say.")
    env.content.boards.forEach { b -> Entry(b.title, null, tr(b.sub), b.key in env.store.finished, Pic(env, b.cover)) { open(b.key) } }
}

/** A drawing made for this moment only, so that it isn't kept with those that are used again. */
@Composable internal fun Passing(art: ArtPicture, modifier: Modifier) =
    Drawn(art, remember(art) { art.shapes.map { it to PathParser().parsePathString(it.path).toPath() } }, modifier)

/** The board with things [at] their places. Each of [open] is a ring to tap, and [marked] stands out. */
@Composable private fun BoardView(env: Env, board: Board, at: Map<Site, Movable>, open: List<Site>, marked: Site? = null, tap: (Site) -> Unit = {}) =
    Look(Art.WIDTH / Art.HEIGHT) { BoardRings(env, board, at, open, setOfNotNull(marked), tap = tap) }

/** The same without a place of its own on the page. Those [amiss] are marked as wrong. */
@Composable internal fun BoardRings(env: Env, board: Board, at: Map<Site, Movable>, open: List<Site>, marked: Set<Site> = emptySet(), amiss: Set<Site> = emptySet(), tap: ((Site) -> Unit)? = null) =
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(Art.WIDTH / Art.HEIGHT).clip(RoundedCornerShape(16.dp))) {
        val unit = maxWidth / Art.WIDTH
        Passing(remember(board, at) { board.picture(env.content.art.drawings, at) }, Modifier.fillMaxSize())
        open.forEach { p ->
            val label = tr("Place %d", board.places.indexOf(p) + 1); val size = unit * RING
            // On the drawing, which has the same colours in the dark.
            val ring = if (p in amiss) BorderStroke(4.dp, Color(0xFFB3261E)) else if (p in marked) BorderStroke(4.dp, Color(0xFF2F6B5E)) else BorderStroke(2.dp, Color(0xFF1F3A4D).copy(alpha = if (p in at) 0f else .55f))
            Box(Modifier.offset(unit * p.spot.x - size / 2, unit * p.spot.y - size / 2).size(size).clip(CircleShape)
                .background(Color.White.copy(alpha = if (p in at) 0f else .35f)).border(ring, CircleShape).then(if (tap == null) Modifier else Modifier.clickable(role = Role.Button) { tap(p) }.semantics { contentDescription = label; selected = p in marked }))
        }
    }

/** How wide a ring is, on a board 120 wide. Places stand at least this far apart. */
private const val RING = 15f

/** What there is to put somewhere, with the one in hand marked. */
@Composable internal fun Tray(env: Env, things: List<Movable>, held: Movable?, pick: (Movable) -> Unit) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    things.forEachIndexed { n, t ->
        val label = tr("Picture %d", n + 1)
        Surface(onClick = { pick(t) }, modifier = Modifier.weight(1f).semantics { contentDescription = label; selected = t == held }, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = if (t == held) BorderStroke(4.dp, MaterialTheme.colorScheme.secondary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Passing(remember(t) { env.content.art.drawings.picture(t.drawn) }, Modifier.fillMaxWidth().aspectRatio(1.25f))
        }
    }
    repeat((4 - things.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
}

/** A session with one board: [MoveRun] decides what comes, and this page shows and says it. With a helper, real things are moved, and the screen is for the helper. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun PlacesScreen(env: Env, board: Board) {
    val s = env.store
    val seed = rememberSaveable(board.id) { Random.nextInt() }
    var answers by rememberSaveable(board.id) { mutableStateOf("") }
    val run = remember(board, seed, answers) { MoveRun.replay(board, seed, answers) }
    val step = run.step
    var helper by rememberSaveable(board.id) { mutableStateOf(false) }
    var held by remember(answers) { mutableStateOf<Movable?>(null) }
    // Without a voice there is nothing to hear, so the words have to be seen.
    val mute = !env.speaker.audible && !helper

    fun speak(line: Line) { env.clips.stop(); env.speaker.say(line) }
    fun answer(a: String) { env.speaker.stop(); answers = "$answers $a".trim() }

    LaunchedEffect(board.id) { env.told = null }
    LaunchedEffect(board.id, answers) { step?.let { s.meet(PictureBook.of(it, env.content)) } }
    LaunchedEffect(board.id, answers, helper) { if (step != null && !helper && env.speaker.audible) speak(step.say) }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, answers, 90)

    Page(board.title, env, run.progress, bottom = {
        if (step == null) Primary("Finish") { env.speaker.stop(); board.keep(s, env.content.common, env.aim.words, run.knownLines, run.missedLines); env.back() }
    }) {
        if (step == null) {
            Text(tr("You found %d of %d by ear", run.known, board.places.size), style = MaterialTheme.typography.headlineSmall)
            Quiet("Everything is in its place."); Quiet("Tap a picture to hear it again.")
            val now = run.now; val lines = remember(now) { now.map { (p, t) -> board.isAt(t, p) } }
            BoardView(env, board, now, now.keys.toList()) { p -> speak(board.isAt(now.getValue(p), p)) }
            FilledTonalButton({ env.clips.stop(); env.speaker.sayAll(lines) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Play all")) }
            var words by rememberSaveable { mutableStateOf(false) }
            FilterChip(words, { words = !words }, { Text(tr("Show the words")) })
            if (words || !env.speaker.audible) lines.forEach { Scripts(it, env.settings, big = false) }
            return@Page
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!helper, { helper = false }, { Text(tr("Solo")) })
            FilterChip(helper, { helper = true; env.speaker.stop() }, { Text(tr("With a helper")) })
        }
        if (helper) {
            if (answers.isEmpty()) Panel { Text(tr("Have ready"), style = MaterialTheme.typography.titleMedium); Text(tr(board.needs)); Quiet("Use real things. Only you look at the screen: it shows how it should be.") }
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Quiet(when (step.part) { Moving.LOOK -> "Put it there yourself, and say this."; Moving.WHERE -> "Say this. They point to the place."; Moving.PUT -> "Say this. They put it there." })
                Text(step.say.read(if (env.settings.hindiFirst) "hi" else "ur"), style = MaterialTheme.typography.titleLarge)
            }
            BoardView(env, board, step.after, listOf(step.place), step.place)
            if (step.part == Moving.LOOK) Primary("Next") { answer("+") }
            else { Primary("They got it right") { answer("+") }; OutlinedButton({ answer("-") }, Modifier.fillMaxWidth()) { Text(tr("Not yet")) } }
        } else {
            Text(tr(when (step.part) { Moving.LOOK -> "Listen, then tap where it is"; Moving.WHERE -> "Listen, and tap the right place"; Moving.PUT -> "Tap the thing, then its place" }), style = MaterialTheme.typography.titleLarge)
            if (mute) Scripts(step.say, env.settings) else FilledTonalButton({ speak(step.say) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) }
            BoardView(env, board, step.at, step.places, step.place.takeIf { step.part == Moving.LOOK }) { p ->
                when {
                    step.part == Moving.LOOK -> if (p == step.place) answer(p.id)
                    step.part == Moving.WHERE -> answer(p.id)
                    // Something that stands there already is picked up.
                    p in step.at -> held = step.at[p]
                    else -> held?.let { answer("${it.id}>${p.id}") }
                }
            }
            if (step.part == Moving.PUT) Tray(env, step.things, held) { held = it }
        }
    }
}
