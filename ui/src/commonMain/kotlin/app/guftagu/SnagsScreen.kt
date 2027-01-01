package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import kotlin.random.Random

private const val TITLE = "What you missed comes back"

/** The way in, once something has been missed. */
@Composable fun SnagsEntry(env: Env, open: (String) -> Unit) {
    val due = Snags.due(env.store)
    if (env.store.snags.isNotEmpty()) Entry(TITLE, null, if (due > 0) tr("Waiting to come back: %d", due) else tr("The sounds and sentences you miss most, until you have them"), false, Pic(env, "ear")) { open(Snags.KEY) }
}

/** The sounds, sentences and forms missed most in other games, mixed. [SnagRun] has the rules, and each first answer is kept at once. */
@Composable fun SnagsScreen(env: Env, open: (String) -> Unit) {
    val s = env.store
    var seed by rememberSaveable { mutableIntStateOf(Random.nextInt()) }
    // Taken once and kept, since every answer changes what was missed.
    var keys by rememberSaveable { mutableStateOf(Snags.order(env.content, s, seed).joinToString("\n")) }
    var moves by rememberSaveable { mutableStateOf("") }
    val run = remember(keys, seed, moves) { Snags.run(env.content, s, keys.split("\n"), seed, moves) }
    val step = run.step; val picked = run.picked ?: -1
    fun move(m: String) { moves = "$moves $m".trim() }
    fun choose(n: Int) { if (step == null || picked >= 0) return; run.pick(n); if (run.fresh) Snags.keep(s, env.content.common, env.aim.words, step, n == step.answer); move("$n") }
    val at = moves.count { it == '+' }

    LaunchedEffect(Unit) { env.told = null }
    LaunchedEffect(seed, at) {
        if (step == null || picked >= 0 || !env.speaker.audible) return@LaunchedEffect
        if (step is SnagStep.Sound) step.ask.say(env) else { env.clips.stop(); env.speaker.say(step.line) }
    }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, moves, 90)

    if (run.size == 0) return Page(TITLE, env) {
        Text(tr("Nothing has to come back yet. What you miss in these games will wait for you here."), style = MaterialTheme.typography.bodyLarge)
        PhonemesEntry(env, open); StructuredInputEntry(env, open)
    }
    if (step == null) LaunchedEffect(seed) { env.speaker.stop(); s.finish(Snags.KEY) }

    Page(TITLE, env, run.progress, bottom = {
        if (step != null) Primary("Next", enabled = picked >= 0) { env.speaker.stop(); move(SnagRun.ON) }
        else {
            Primary("Finish") { env.back() }
            if (Snags.due(s) > 0) TextButton({ seed = Random.nextInt(); keys = Snags.order(env.content, s, seed).joinToString("\n"); moves = "" }, Modifier.fillMaxWidth()) { Text(tr("Another round")) }
        }
    }) {
        if (step == null) {
            Text(tr("You found %d of %d by ear", run.right.size, run.size), style = MaterialTheme.typography.headlineSmall)
            if (s.snags.isEmpty()) Text(tr("All of them are settled."), style = MaterialTheme.typography.bodyLarge) else Quiet(tr("Not settled yet: %d. They come back by themselves over the next days.", s.snags.size))
            if (run.missed.isNotEmpty()) Text(tr("Hear these once more"), style = MaterialTheme.typography.titleMedium)
            run.missed.forEach { m -> Panel { if (m is SnagStep.Sound) listOf(m.ask.pair.a, m.ask.pair.b).forEach { Scripts(it, s.settings, big = false); Listen(env, it) } else { Scripts(m.line, s.settings, big = false); Listen(env, m.line) } } }
            return@Page
        }
        if (moves.isEmpty()) Quiet("A few at a time, mixed together. Three good days, and each one is settled.")
        when (step) {
            is SnagStep.Sound -> SoundAsk(env, step.pack, step.ask, picked, {}, ::choose)
            is SnagStep.Scene -> SceneAsk(env, step.round, picked, false, {}, ::choose)
            is SnagStep.Meaning -> {
                Text(env.gist(step.item.prompt), style = MaterialTheme.typography.titleLarge)
                Listen(env, step.line)
                step.options.forEachIndexed { n, o -> Choice(step.options.getOrNull(picked)?.let(env::gist), env.gist(o), env.gist(step.item.rightOption)) { choose(n) } }
                if (picked >= 0) Scripts(step.line, s.settings, big = false)
            }
        }
    }
}
