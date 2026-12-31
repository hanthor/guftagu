package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** The way in to the big review, once there is enough to review. */
@Composable fun RefreshEntry(env: Env, open: (String) -> Unit) {
    if (env.store.pictures.isNotEmpty()) Entry("The big review", null, tr("Everything you've met so far, by ear"), Refresh.KEY in env.store.finished, Pic(env, "eye")) { open(Refresh.KEY) }
}
/** The same review as a game. */
@Composable fun RefreshGameEntry(env: Env, open: (String) -> Unit) {
    if (env.content.pointing.isNotEmpty()) Entry("Who finds it first?", null, tr("Two players, the same pictures, and one voice"), "${Refresh.KEY}:${Refresh.TWO}" in env.store.finished, Pic(env, "ear")) { open("${Refresh.KEY}:${Refresh.TWO}") }
}

/** Everything the learner has met comes back by ear: alone, with a helper who says it, or as a game for [two]. [RefreshRun] has the rules, and what is heard is kept as it goes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun RefreshScreen(env: Env, two: Boolean, open: (String) -> Unit) {
    val s = env.store; val players = if (two) 2 else 1; val title = if (two) "Who finds it first?" else "The big review"
    var seed by rememberSaveable { mutableIntStateOf(Random.nextInt()) }
    // The order is taken once and kept, since every answer changes what has been unheard for longest.
    var names by rememberSaveable { mutableStateOf(Refresh.order(env.content, s, seed).joinToString(" ") { it.picture }) }
    var moves by rememberSaveable { mutableStateOf("") }
    var enough by rememberSaveable { mutableStateOf(false) }
    var helper by rememberSaveable { mutableStateOf(false) }
    val rules = remember { Refresh(env.content) }
    val order = remember(names) { val all = PictureBook.items(env.content, s).associateBy { it.picture }; names.split(' ').mapNotNull { all[it] } }
    val run = remember(order, seed, moves) { RefreshRun.replay(rules, order, seed, players, moves) }
    val step = if (enough) null else run.step; val say = step?.say
    // Without a voice there is nothing to hear, so the words have to be seen.
    val mute = !env.speaker.audible && !helper

    fun speak(line: Line) { env.clips.stop(); env.speaker.say(line) }
    fun move(m: String) {
        val now = "$moves $m".trim(); RefreshRun.replay(rules, order, seed, players, now).answered?.let { Refresh.keep(s, env.content.common, env.aim.words, it, !two) }; moves = now
    }
    fun start() { seed = Random.nextInt(); names = Refresh.order(env.content, s, seed).joinToString(" ") { it.picture }; moves = "" }

    LaunchedEffect(Unit) { env.told = null }
    // Said again only when there is something new to say: a wrong tap in a game leaves the other player listening.
    LaunchedEffect(seed, say, helper) { if (say != null && !helper && env.speaker.audible) speak(say) }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, moves, 90)

    if (order.size < Refresh.FEWEST) return Page(title, env) {
        Text(tr("This is about pictures you already know. Learn a few first."), style = MaterialTheme.typography.bodyLarge)
        PointEntry(env, open)
    }
    if (step == null) LaunchedEffect(seed, enough) { env.speaker.stop(); s.finish(if (two) "${Refresh.KEY}:${Refresh.TWO}" else Refresh.KEY); if (two) s.finish(TOGETHER) }

    Page(title, env, run.progress, bottom = {
        when {
            step == null && two -> { Primary("Another game") { start() }; TextButton({ env.back() }, Modifier.fillMaxWidth()) { Text(tr("Finish")) } }
            step == null -> { Primary("Finish") { env.back() }; if (run.step != null) TextButton({ enough = false }, Modifier.fillMaxWidth()) { Text(tr("Go on with the review")) } }
            two && (run.telling || run.finder != null) -> Primary("Next") { move(RefreshRun.ON) }
            two -> OutlinedButton({ move(RefreshRun.GIVE_UP) }, Modifier.fillMaxWidth()) { Text(tr("Nobody knows")) }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton({ enough = true }, Modifier.weight(1f)) { Text(tr("Enough for now")) }
                if (!run.telling) OutlinedButton({ move(RefreshRun.GIVE_UP) }, Modifier.weight(1f)) { Text(tr("I don't know")) }
            }
        }
    }) {
        if (step == null) {
            if (two) {
                Text(run.winner?.let { tr("Player %d wins!", it + 1) } ?: tr("It's a draw!"), style = MaterialTheme.typography.headlineSmall)
                run.scores.forEachIndexed { p, n -> Text(tr("Player %d", p + 1) + ": $n", style = MaterialTheme.typography.titleMedium) }
            } else {
                Text(tr("You found %d of %d by ear", run.known.size, run.known.size + run.missed.size), style = MaterialTheme.typography.headlineSmall)
                if (run.left > 0) Quiet(tr("Still to come: %d. They will be the first ones next time.", run.left))
            }
            if (run.missed.isNotEmpty()) { Text(tr("Hear these once more"), style = MaterialTheme.typography.titleMedium); PictureWords(env, run.missed) }
            return@Page
        }
        if (two) { if (moves.isEmpty()) Quiet(tr("Put the phone between you. The first to tap the right picture wins it, and %d pictures win the game.", RefreshRun.WIN)) }
        else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!helper, { helper = false }, { Text(tr("Solo")) })
            FilterChip(helper, { helper = true; env.speaker.stop() }, { Text(tr("With a helper")) })
        }
        val found = run.finder
        Text(if (found != null) tr("Player %d found it", found + 1) else tr(if (!run.telling) "Which one is it?" else if (two) "This is the one" else "Listen, then tap this picture"), style = MaterialTheme.typography.titleLarge)
        if (helper) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Quiet("Say this aloud, then let them tap the picture.")
            Text(say!!.read(if (env.settings.hindiFirst) "hi" else "ur"), style = MaterialTheme.typography.titleLarge)
        } else if (mute) Scripts(say!!, env.settings)
        else FilledTonalButton({ speak(say!!) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) }
        val shown = run.telling || found != null
        if (!two) Looks(step.board, 1.5f) { n, i -> Tile(env, i, tr("Picture %d", n + 1), shown && i == step.item, Modifier.weight(1f)) { move("0-${i.picture}") } }
        else Look(.95f, 16.dp) { repeat(2) { p -> Side(env, p, run, step, shown) { move("$p-$it") } } }
    }
}

/** One player's own copy of the pictures. It fades while they have to wait for the next one. */
@Composable private fun Side(env: Env, player: Int, run: RefreshRun, step: RefreshStep, shown: Boolean, tap: (String) -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
    Text(tr("Player %d", player + 1) + ": ${run.scores[player]}", style = MaterialTheme.typography.titleMedium)
    val waits = player in run.waiting && !shown
    Column(Modifier.alpha(if (waits) 0.4f else 1f), Arrangement.spacedBy(6.dp)) {
        step.board.withIndex().chunked(3).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
            row.forEach { (n, i) -> Tile(env, i, tr("Player %d", player + 1) + ", " + tr("Picture %d", n + 1), shown && i == step.item, Modifier.weight(1f)) { tap(i.picture) } }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        } }
    }
}
