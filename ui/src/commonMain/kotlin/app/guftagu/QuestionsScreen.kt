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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** The ways in to the question words: by ear, and then the game in which the learner asks. */
@Composable fun QuestionsEntry(env: Env, open: (String) -> Unit) {
    if (env.content.pointing.isEmpty()) return
    Entry("Who, where, when, why?", null, tr("Somebody is going somewhere. Hear a question, and tap its answer."), Questions.KEY in env.store.finished, Pic(env, "school")) { open(Questions.KEY) }
    Entry("Now you ask", null, tr("Six journeys, and one of them is meant. Ask until you know which."), Questions.GAME in env.store.finished, Pic(env, "on_foot")) { open(Questions.GAME) }
}

/** The picture that answers a question, with whatever belongs to somebody in the corner. */
@Composable private fun Answer(env: Env, t: AskTile, modifier: Modifier) = Box(modifier) {
    Picture(env, t.picture, Modifier.fillMaxWidth().aspectRatio(1.5f))
    t.small?.let { Picture(env, it, Modifier.align(Alignment.BottomEnd).fillMaxWidth(.44f).aspectRatio(1.5f).padding(3.dp).clip(RoundedCornerShape(8.dp))) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Company(guide: Boolean, choose: (Boolean) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    FilterChip(!guide, { choose(false) }, { Text(tr("Solo")) })
    FilterChip(guide, { choose(true) }, { Text(tr("With a guide")) })
}

/** Question words by ear. [QuestionRun] decides what comes, and this page shows and says it. */
@Composable fun QuestionsScreen(env: Env, open: (String) -> Unit) {
    val s = env.store
    var seed by rememberSaveable { mutableIntStateOf(Random.nextInt()) }
    var moves by rememberSaveable { mutableStateOf("") }
    var guide by rememberSaveable { mutableStateOf(false) }
    val run = remember(seed, moves) { QuestionRun.replay(seed, moves) }
    val step = run.step
    var shown by rememberSaveable(seed, moves) { mutableStateOf(false) }
    // Without a voice there is nothing to hear, so the words have to be seen.
    val mute = !env.speaker.audible && !guide
    fun speak(lines: List<Line>) { env.clips.stop(); env.speaker.sayAll(lines) }

    LaunchedEffect(Unit) { env.told = null }
    LaunchedEffect(seed, step, guide) { if (step != null && !guide && env.speaker.audible) speak(step.say) }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, moves, 90)
    // Kept as soon as it's over, so that another round doesn't lose it.
    if (step == null) LaunchedEffect(seed) { env.speaker.stop(); run.keep(s, env.content.common, env.aim.words) }

    Page("Who, where, when, why?", env, run.progress, bottom = {
        when {
            step == null -> { Primary("Now you ask") { open(Questions.GAME) }; TextButton({ seed = Random.nextInt(); moves = "" }, Modifier.fillMaxWidth()) { Text(tr("Another round")) } }
            step.showing -> Primary("Next") { moves += QuestionRun.ON }
        }
    }) {
        if (step == null) {
            Text(tr("You understood %d of %d", run.right, run.total), style = MaterialTheme.typography.headlineSmall)
            if (run.hard.isNotEmpty()) { Text(tr("Hear these once more"), style = MaterialTheme.typography.titleMedium); run.hard.forEach { a -> Panel { Scripts(Questions.words.getValue(a), env.settings); Listen(env, Questions.words.getValue(a)) } } }
            return@Page
        }
        Company(guide) { guide = it; env.speaker.stop() }
        Looks(step.tiles, 1.5f) { n, t ->
            val lit = step.showing && t.ask == step.ask; val name = tr("Picture %d", n + 1)
            Surface({ moves += t.ask.ordinal.digitToChar() }, Modifier.weight(1f).semantics { contentDescription = name }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = if (lit) BorderStroke(3.dp, MaterialTheme.colorScheme.secondary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Box { Answer(env, t, Modifier.fillMaxWidth().alpha(if (step.showing && !lit) .45f else 1f)); if (lit) Icon(Icons.Filled.Check, null, Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp), MaterialTheme.colorScheme.secondary) }
            }
        }
        Text(tr(if (run.telling) "Not quite. This is the answer:" else if (step.showing) "A question, and its answer" else "Which picture is the answer?"), style = MaterialTheme.typography.titleLarge)
        if (guide) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Quiet(if (step.showing) "Say this aloud, and point at the pictures as you go." else "Say this aloud, then let them tap the picture.")
            step.say.forEach { Text(it.read(if (env.settings.hindiFirst) "hi" else "ur"), style = MaterialTheme.typography.titleLarge) }
        } else if (!mute) FilledTonalButton({ speak(step.say) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) }
        // The words wait until there is nothing left to guess.
        if (mute || shown) step.say.forEach { Scripts(it, env.settings) }
        else if (step.showing && !guide) TextButton({ shown = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show the words")) }
    }
}

/** The game in which the learner asks. [AskGame] has the rules. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun AskGameScreen(env: Env) {
    val s = env.store
    var seed by rememberSaveable { mutableIntStateOf(Random.nextInt()) }
    var moves by rememberSaveable { mutableStateOf("") }
    var guide by rememberSaveable { mutableStateOf(false) }
    var words by rememberSaveable { mutableStateOf(false) }
    val game = remember(seed, guide, moves) { AskGame.replay(seed, guide, moves) }
    val mute = !env.speaker.audible
    fun hear(ask: Ask) { env.clips.stop(); env.speaker.sayAll(listOfNotNull(game.question(ask), if (guide) null else game.answer(ask))) }
    fun again(with: Boolean = guide) { env.speaker.stop(); seed = Random.nextInt(); moves = ""; guide = with }

    LaunchedEffect(Unit) { env.told = null }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, moves, 90)
    if (game.over) LaunchedEffect(seed) { env.speaker.stop(); game.keep(s) }

    Page("Now you ask", env, game.progress, bottom = {
        when {
            game.over -> { Primary("Finish") { env.back() }; TextButton({ again() }, Modifier.fillMaxWidth()) { Text(tr("Another game")) } }
            game.found != null -> Primary("Next") { moves += '+' }
            game.pointed != null -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("No" to 'n', "Yes" to 'y').forEach { (label, a) -> Button({ moves += a }, Modifier.weight(1f).heightIn(min = 56.dp)) { Text(tr(label), style = MaterialTheme.typography.titleMedium) } }
            }
        }
    }) {
        if (game.over) {
            Text(tr("You found all %d by asking.", AskGame.ROUNDS), style = MaterialTheme.typography.headlineSmall)
            if (!guide) Quiet(tr("Questions it took: %s", game.counts.joinToString(" · ")))
            Text(tr("Hear the questions again"), style = MaterialTheme.typography.titleMedium)
            Ask.entries.forEach { a -> Panel { Scripts(game.question(a), env.settings); Listen(env, game.question(a)) } }
            return@Page
        }
        Company(guide) { again(it) }
        Looks(game.cards.indices.toList(), 1.5f) { n, card ->
            val found = game.found == card; val out = card in game.out; val name = tr("Journey %d", n + 1); val edge = found || game.pointed == card
            Surface({ moves += 'a' + card }, Modifier.weight(1f).semantics { contentDescription = name }, enabled = game.open && !out, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = if (edge) BorderStroke(3.dp, MaterialTheme.colorScheme.secondary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Box {
                    Column(Modifier.alpha(if (out || game.found != null && !found) .35f else 1f), Arrangement.spacedBy(2.dp)) {
                        game.tiles(card).chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { row.forEach { Answer(env, it, Modifier.weight(1f)) } } }
                    }
                    if (found || out) Icon(if (found) Icons.Filled.Check else Icons.Filled.Close, null, Modifier.align(Alignment.Center).size(40.dp), if (found) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
                }
            }
        }
        Text(tr(when { game.found != null -> "That's the one!"; game.pointed != null -> "Is it this one?"; guide -> "Ask your guide"; else -> "Which journey is it? Ask." }), style = MaterialTheme.typography.titleLarge)
        // How it goes is said until they have begun, so that the questions stay near the pictures.
        if (game.pointed != null || moves.isEmpty()) Quiet(when {
            game.pointed != null -> "Your guide says whether it's the one."
            guide -> "Your guide picks a journey and tells nobody. Ask in your own voice, and tap the picture once you're sure. Tap a question to hear how it's said."
            s.settings.listenOnly -> "Tap a question to hear it asked and answered. Once you're sure, tap the picture."
            else -> "Say the question aloud, then tap it to hear the answer. Once you're sure, tap the picture."
        })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 2) {
            game.asks.forEach { a -> val done = a in game.asked && !guide
                Surface({ if (game.found == null) moves += a.ordinal.digitToChar(); hear(a) }, Modifier.weight(1f).heightIn(min = 56.dp), shape = RoundedCornerShape(16.dp), color = if (done) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) { Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) { Scripts(Questions.words.getValue(a), env.settings, big = false) } }
            }
        }
        // The answers are heard, and can be read by those who ask to.
        if (!guide && game.asked.isNotEmpty()) {
            if (mute || words) game.asked.asReversed().forEach { a -> Panel { Scripts(game.question(a), env.settings, big = false); Scripts(game.answer(a), env.settings) } }
            else TextButton({ words = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show the words")) }
        }
    }
}
