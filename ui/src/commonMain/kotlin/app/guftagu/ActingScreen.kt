package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** The way in to the charades. */
@Composable fun ActingEntry(env: Env, open: (String) -> Unit) {
    if (env.content.pointing.isEmpty()) return
    Entry("Act it out", null, tr("One of you acts without a word, and the other says what's happening."), Acting.KEY in env.store.finished, Pic(env, "feel_surprised")) { open(Acting.KEY) }
}

/** Charades for two with one phone: [ActGame] has the rules. What only the guide sees is in the guide's script, with no English. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ActingScreen(env: Env, open: (String) -> Unit) {
    val s = env.store
    var script by rememberSaveable { mutableStateOf(if (env.nurturerScript == "ur") "ur" else "hi") }
    /** Whether the guide is a woman, which changes what is said of them. */
    var woman by rememberSaveable { mutableStateOf(false) }
    var seed by rememberSaveable { mutableIntStateOf(0) }
    var begun by rememberSaveable { mutableStateOf(false) }
    var moves by rememberSaveable { mutableStateOf("") }
    // What they had met when the game began, so that nothing changes on the way.
    val met = remember(seed) { PictureBook.items(env.content, s).map { it.picture }.toSet() }
    val game = remember(seed, moves) { ActGame.replay(seed, met, moves) }
    val card = game.card
    val learner = game.learnerActs
    val feminine = if (learner) s.settings.feminine else woman
    fun say(l: Line) { env.clips.stop(); env.speaker.say(l) }
    fun start() { seed = Random.nextInt(); moves = ""; begun = true }
    fun move(m: Char) { env.speaker.stop(); moves += m }

    LaunchedEffect(Unit) { env.told = null }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, moves, 180)
    if (begun && card == null) LaunchedEffect(seed) { game.keep(s, env.content.common, env.aim.words, woman) }
    @Composable fun said(l: Line) { Scripts(l, env.settings); if (env.speaker.audible) FilledTonalButton({ say(l) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) } }

    val theirs = begun && card != null && game.step == ActStep.CARD && !learner
    Page(if (theirs) Acting.guide("show").read(script) else "Act it out", env, if (begun) game.progress else null, bottom = {
        when {
            !begun -> Primary("Start") { start() }
            card == null -> { Primary("Finish") { env.back() }; TextButton({ start() }, Modifier.fillMaxWidth()) { Text(tr("Another game")) } }
            game.step == ActStep.PASS -> if (learner) Primary("Show my card") { move('+') } else HelperButton(Acting.guide("show"), script) { move('+') }
            game.step == ActStep.CARD -> if (learner) Primary("Hide it and act") { move('+') } else HelperButton(Acting.guide("hide"), script) { move('+') }
            game.step == ActStep.ACT -> {
                Primary("Guessed") { move('2') }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ move('1') }, Modifier.weight(1f).heightIn(min = 54.dp)) { Text(tr("Guessed, with a thing to help")) }
                    OutlinedButton({ move('0') }, Modifier.weight(1f).heightIn(min = 54.dp)) { Text(tr("Not guessed")) }
                }
            }
            else -> Primary("Next") { move('+') }
        }
    }) {
        if (!begun) {
            Look(1.5f) { Banner(env, "feel_surprised") }
            Text(tr("One of you gets a secret card and acts it out without a word. The other says what's happening. Then it's the other one's turn."), style = MaterialTheme.typography.bodyLarge)
            Quiet("You play together: two points for each card that's guessed, and one if you needed a thing to help.")
            HelperScript(script) { script = it }
            Text(tr("Your guide is"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(!woman, { woman = false }, { Text(tr("A man")) }); FilterChip(woman, { woman = true }, { Text(tr("A woman")) }) }
            Text(tr("Hear the words first"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            Quiet("Words you know are for you to say. New ones are for you to act, so you hear your guide say them first.")
            Acting.PACKS.mapNotNull { id -> env.content.pointing.find { it.id == id } }.forEach { p -> Entry(p.title, null, tr(p.sub), p.key in s.finished, Pic(env, p.cover)) { open(p.key) } }
            return@Page
        }
        if (card == null) {
            Text(tr("Together: %d of %d points", game.points, game.most), style = MaterialTheme.typography.headlineSmall)
            if (game.missed.isNotEmpty()) Text(tr("Hear these once more"), style = MaterialTheme.typography.titleMedium)
            game.missed.forEach { (c, mine) -> Panel { Look(1.5f) { Picture(env, c.picture, Modifier.fillMaxWidth().aspectRatio(1.5f)) }; said(c.you(if (mine) s.settings.feminine else woman)) } }
            return@Page
        }
        when (game.step) {
            ActStep.PASS -> {
                Text(tr(if (learner) "Your turn to act" else "Your guide acts. Give them the phone."), style = MaterialTheme.typography.titleLarge)
                Quiet(if (learner) "Your guide looks away while you see the card." else "Look away while they see the card.")
            }
            ActStep.CARD -> {
                if (learner) Quiet("This card is only for you.") else Text(Acting.guide("look").read(script), style = MaterialTheme.typography.bodyMedium)
                Look(1.5f) { Banner(env, card.picture) }
                // Nothing is said aloud here, or the other one would hear it.
                Text(if (learner) env.gist(card.me(feminine)) else card.me(feminine).read(script), style = MaterialTheme.typography.headlineSmall)
                if (learner) Quiet("Act it out without speaking. You can use something nearby too, for fewer points.") else Text(Acting.guide("how").read(script), style = MaterialTheme.typography.bodyLarge)
            }
            ActStep.ACT -> {
                Text(tr(if (learner) "Act it out. Your guide says what's happening." else "Watch, and say what's happening."), style = MaterialTheme.typography.titleLarge)
                said(Acting.asked)
                Quiet(if (learner) "If it's something else, shake your head and go on." else "Any words will do. Your guide says it back to you the way it's usually said.")
                TextButton({ move('c') }, contentPadding = PaddingValues(0.dp)) { Text(tr("Look at the card again")) }
            }
            ActStep.AFTER -> {
                Look(1.5f) { Banner(env, card.picture) }
                Text(tr(if (learner) "Your guide says:" else "You can say:"), style = MaterialTheme.typography.titleMedium)
                said(card.you(feminine))
                Text(tr(if (learner) "And you answer:" else "And your guide answers:"), style = MaterialTheme.typography.titleMedium)
                said(card.me(feminine))
            }
        }
    }
}
