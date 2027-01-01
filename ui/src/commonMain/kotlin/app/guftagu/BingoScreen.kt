package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

/** The way in to the number game. */
@Composable fun BingoEntry(env: Env, open: (String) -> Unit) {
    if (env.content.numbers.isEmpty()) return
    Entry("Number bingo", null, tr("Two or more people, a card each, and numbers to listen for"), Bingo.KEY in env.store.finished, Pic(env, "number_47")) { open(Bingo.KEY) }
}

/** A game for two to four on one phone, or for any number of people who write their own cards. [Bingo] has the rules. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun BingoScreen(env: Env) {
    var top by rememberSaveable { mutableIntStateOf(20) }
    /** How many cards are on the screen, or none for cards on paper. */
    var players by rememberSaveable { mutableIntStateOf(2) }
    /** Whether one of the people reads the numbers out. That needs cards on paper, or everyone would see the number. */
    var person by rememberSaveable { mutableStateOf(false) }
    var seed by rememberSaveable { mutableIntStateOf(0) }
    var begun by rememberSaveable { mutableStateOf(false) }
    var moves by rememberSaveable { mutableStateOf("") }
    val game = remember(top, players, seed, moves) { Bingo.replay(top, players, seed, moves) }
    val caller = person && players == 0
    val called = game.called; val line = called?.let(env.content.numbers::getValue)
    var shown by rememberSaveable(seed, game.past.size, called) { mutableStateOf(false) }
    var all by rememberSaveable(seed) { mutableStateOf(false) }

    fun say() { line?.let { env.clips.stop(); env.speaker.say(it) } }
    fun start() { seed = Random.nextInt(); moves = ""; begun = true }
    fun move(m: String) { moves = "$moves $m".trim() }

    LaunchedEffect(begun, seed, called, game.past.size) { if (begun && !caller && game.winner == null && env.speaker.audible) say() }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(env.store, moves, 90)

    val figure = MaterialTheme.typography.headlineSmall.copy(fontSize = 44.sp, lineHeight = 54.sp)
    val over = begun && (game.winner != null || called == null)
    LaunchedEffect(over) { if (over) { env.speaker.stop(); game.keep(env.store) } }

    Page("Number bingo", env, bottom = {
        when {
            !begun -> Primary("Start") { start() }
            over -> { Primary("Another game") { start() }; TextButton({ env.back() }, Modifier.fillMaxWidth()) { Text(tr("Finish")) } }
            else -> Primary("Next number") { move("+") }
        }
    }) {
        if (!begun) {
            Quiet("A number is called. Whoever has it marks it, and the first to fill a card wins.")
            Text(tr("Numbers up to"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Bingo.TOPS.forEach { n -> FilterChip(top == n, { top = n }, { Text("$n") }) } }
            Text(tr("Cards"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (2..Bingo.MOST_PLAYERS).forEach { n -> FilterChip(players == n, { players = n }, { Text(tr("%d on this screen", n)) }) }
                FilterChip(players == 0, { players = 0 }, { Text(tr("On paper")) })
            }
            if (players > 0) Quiet("Put the phone where everyone can reach it. Each of you has a card.") else {
                Quiet("For as many people as you like. Everyone writes a card of their own.")
                Text(tr("Who calls the numbers?"), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!person, { person = false }, { Text(tr("The phone")) })
                    FilterChip(person, { person = true }, { Text(tr("One of us")) })
                }
            }
        } else if (over) {
            game.winner?.let { Text(tr("Player %d has a full card!", it + 1), style = MaterialTheme.typography.headlineSmall) } ?: Text(tr("Every number has been called"), style = MaterialTheme.typography.headlineSmall)
            Quiet("Tap a number to hear it again.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { game.pool.forEach { n -> AssistChip({ env.clips.stop(); env.speaker.say(env.content.numbers.getValue(n)) }, { Text("$n") }) } }
        } else if (line != null) {
            if (caller) {
                Quiet("Only the caller looks at the screen. Read the number out.")
                Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                    Text("$called", Modifier.fillMaxWidth(), style = figure, textAlign = TextAlign.Center)
                    Scripts(line, env.settings)
                }
            } else {
                Text(tr("Listen. Who has it?"), style = MaterialTheme.typography.titleLarge)
                if (env.speaker.audible) FilledTonalButton({ say() }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) } else Scripts(line, env.settings)
            }
            if (players == 0) {
                if (game.past.isEmpty()) Panel {
                    Text(tr("Everyone writes down %d of these numbers", game.size), style = MaterialTheme.typography.titleMedium)
                    Text(game.pool.joinToString("   "), style = MaterialTheme.typography.titleLarge)
                }
                if (!caller) { if (shown) Text("$called", style = figure) else OutlinedButton({ shown = true }) { Text(tr("Show the number")) } }
                Quiet("The first with every number marked wins.")
                if (game.past.isNotEmpty()) {
                    FilterChip(all, { all = !all }, { Text(tr("What has been called")) })
                    if (all) Text(game.past.joinToString("   "), style = MaterialTheme.typography.titleLarge)
                }
            } else {
                // What was called before is said again in figures, so that whoever missed it learns it.
                game.past.firstOrNull()?.let { Quiet(tr("The last one was %d", it)) }
                Look(1.5f) { game.cards.indices.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { pair.forEach { i -> BingoCard(game, i, Modifier.weight(1f)) { n -> move("$i-$n") } }; if (pair.size == 1) Spacer(Modifier.weight(1f)) }
                } }
            }
        }
    }
}

/** One player's card. */
@Composable private fun BingoCard(game: Bingo, player: Int, modifier: Modifier, tap: (Int) -> Unit) = Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(tr("Player %d", player + 1), style = MaterialTheme.typography.titleMedium)
    game.cards[player].chunked(if (game.size == 4) 2 else 3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            row.forEach { n ->
                val on = n in game.marks[player]; val c = MaterialTheme.colorScheme
                Surface({ tap(n) }, Modifier.weight(1f).height(54.dp).semantics { selected = on }, shape = RoundedCornerShape(10.dp), color = if (on) c.secondary else c.surfaceContainerLow, border = BorderStroke(1.dp, c.outlineVariant)) {
                    Box(contentAlignment = Alignment.Center) { Text("$n", style = MaterialTheme.typography.titleLarge) }
                }
            }
        }
    }
}
