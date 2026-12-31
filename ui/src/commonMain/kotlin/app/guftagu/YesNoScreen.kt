package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** The way in to true and false. */
@Composable fun YesNoEntry(env: Env, open: (String) -> Unit) {
    if (env.content.pointing.isEmpty()) return
    Entry("Yes or no?", null, tr("Hear a sentence about a picture you know. Is it true?"), YesNo.KEY in env.store.finished, Pic(env, "cat")) { open(YesNo.KEY) }
}

/** Sentences about pictures from the packs that are done, some true and some not. [YesNoRun] decides what comes, and this page shows and says it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun YesNoScreen(env: Env, open: (String) -> Unit) {
    val s = env.store
    var seed by rememberSaveable { mutableIntStateOf(Random.nextInt()) }
    var answers by rememberSaveable { mutableStateOf("") }
    var helper by rememberSaveable { mutableStateOf(false) }
    // What is known is taken once for each round, since finishing it changes the store.
    val known = remember(seed) { PointPack.met(env.content.pointing, s) }
    val rules = remember { YesNo(env.content.pointing) }
    val run = remember(seed, answers) { YesNoRun.replay(rules, known, seed, answers) }
    val step = run.step; val say = step?.let { if (run.telling) it.truth else it.say }
    var shown by rememberSaveable(seed, answers) { mutableStateOf(false) }
    // Without a voice there is nothing to hear, so the words have to be seen.
    val mute = !env.speaker.audible && !helper

    fun speak(line: Line) { env.clips.stop(); env.speaker.say(line) }

    LaunchedEffect(Unit) { env.told = null }
    LaunchedEffect(seed, answers, helper) { if (say != null && !helper && env.speaker.audible) speak(say) }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, answers, 90)

    if (run.total == 0) { Page("Yes or no?", env) {
        Text(tr("This is about pictures you already know. Learn a few first."), style = MaterialTheme.typography.bodyLarge)
        PointEntry(env, open)
    }; return }
    // Kept as soon as it's over, so that another round doesn't lose it.
    if (step == null) LaunchedEffect(seed) { env.speaker.stop(); run.keep(s, env.content.common, env.aim.words) }

    Page("Yes or no?", env, run.progress, bottom = {
        when {
            step == null -> { Primary("Finish") { env.back() }; TextButton({ seed = Random.nextInt(); answers = "" }, Modifier.fillMaxWidth()) { Text(tr("Another round")) } }
            run.telling -> Primary("Next") { answers += '+' }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("No" to 'n', "Yes" to 'y').forEach { (label, a) -> Button({ answers += a }, Modifier.weight(1f).heightIn(min = 56.dp)) { Text(tr(label), style = MaterialTheme.typography.titleMedium) } }
            }
        }
    }) {
        if (step == null) {
            Text(tr("You understood %d of %d", run.right, run.total), style = MaterialTheme.typography.headlineSmall)
            Quiet("Tap a picture to hear it again.")
            PictureWords(env, run.items)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!helper, { helper = false }, { Text(tr("Solo")) })
                FilterChip(helper, { helper = true; env.speaker.stop() }, { Text(tr("With a helper")) })
            }
            Look(1.5f) {
                val label = tr("Picture %d", 1)
                Surface(Modifier.fillMaxWidth().semantics { contentDescription = label }, RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Picture(env, step.item.picture, Modifier.fillMaxWidth().aspectRatio(1.5f))
                }
            }
            Text(tr(if (run.telling) "Not quite. This is how it is:" else "Is that true?"), style = MaterialTheme.typography.titleLarge)
            if (helper) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Quiet(if (run.telling) "Tell them how it is." else "Say this aloud. They answer, and you tap what they said.")
                Text(say!!.read(if (env.settings.hindiFirst) "hi" else "ur"), style = MaterialTheme.typography.titleLarge)
            } else if (!mute) FilledTonalButton({ speak(say!!) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) }
            // The words wait until the answer is given. After a miss they may help.
            if (mute || shown) Scripts(say!!, env.settings)
            else if (run.telling && !helper) TextButton({ shown = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show the words")) }
        }
    }
}
