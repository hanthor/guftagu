package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** The way in to saying words alone. */
@Composable fun SayEntry(env: Env, open: (String) -> Unit) =
    Entry("Say what you know by ear", null, tr("Up to three tries at a word, beside a speaker"), Sayable.PAGE in env.store.finished, Pic(env, "calls")) { open(Sayable.PAGE) }

/** Where the learner's tries are recorded. They are gone when they leave the page. */
private fun take(n: Int) = "say-try-$n"

/** Words known by ear from another day, said alone: the learner records one, hears it beside the speaker's, and has another go or moves on. Nobody marks it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun SayScreen(env: Env, open: (String) -> Unit) {
    val s = env.store; val v = env.voiceNote
    // Settled on opening, so that nothing changes under the learner.
    val seed = rememberSaveable { Random.nextInt() }
    val items = remember(seed) { Sayable.alone(s, env.content.pointing, seed) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    var tries by rememberSaveable { mutableIntStateOf(0) }
    var failed by remember(at) { mutableStateOf(false) }
    /** Their own voice is playing, and the speaker's comes next. */
    var follow by remember { mutableStateOf(false) }
    var shown by rememberSaveable(at) { mutableStateOf(false) }
    val item = items.getOrNull(at)

    fun hush() { follow = false; env.speaker.stop(); env.clips.stop(); v.stop() }
    fun both() { hush(); v.play(take(tries)); follow = true }
    fun speaker() { hush(); item?.let { env.speaker.say(it.line) } }
    fun stop() { if (v.stopRecording()) { tries++; both() } else failed = true }
    fun record() = env.withMic { hush(); failed = !v.record(take(tries + 1)) }

    LaunchedEffect(Unit) { env.told = null }
    LaunchedEffect(v.playing, follow) { if (follow && v.playing == null) { follow = false; item?.let { env.speaker.say(it.line) } } }
    DisposableEffect(Unit) { onDispose { env.speaker.stop(); v.stop(); (1..Tries.MOST).forEach { v.delete(take(it)) } } }
    CountTime(s, at to tries, 60)

    if (items.isEmpty()) return Page("Say what you know by ear", env, bottom = { Primary("First words, one at a time") { open(PointPack.KIND) } }) {
        Text(tr("Words you know by ear come here from the next day on."), style = MaterialTheme.typography.titleLarge)
        Quiet("Learn a few by ear first. Speaking is easier once you know how a word sounds.")
    }

    Page("Say what you know by ear", env, at.toFloat() / items.size, bottom = {
        when {
            item == null -> Primary("Finish") { s.finish(Sayable.PAGE); env.back() }
            v.recording -> Primary("Stop", Icons.Filled.Stop) { stop() }
            else -> {
                if (tries == 0) Primary("Record", Icons.Filled.Mic) { record() }
                else {
                    if (tries < Tries.MOST) OutlinedButton({ record() }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Icon(Icons.Filled.Mic, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Say it again")) }
                    Primary("Next") { hush(); tries = 0; at++ }
                }
                if (tries == 0) TextButton({ hush(); at++ }, Modifier.fillMaxWidth()) { Text(tr("Skip this one")) }
            }
        }
    }) {
        if (item == null) {
            Text(tr("That's enough speaking for now"), style = MaterialTheme.typography.headlineSmall)
            Quiet("Tap a picture to hear it again.")
            PictureWords(env, items)
        } else {
            Look(1.5f) { Banner(env, item.picture) }
            Text(tr("What is this? Say it aloud."), style = MaterialTheme.typography.titleLarge)
            Quiet(if (tries == Tries.MOST) tr("That was the third try. On to the next one.") else tr("Try %d of %d", minOf(tries + 1, Tries.MOST), Tries.MOST))
            if (failed) Quiet("Nothing was recorded. Try again, and check that no other app is using the microphone.")
            if (v.recording) Text(tr("Recording…"), style = MaterialTheme.typography.titleMedium)
            else if (tries > 0) Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(tr("You, and then a speaker"), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    if (env.speaker.available) FilledTonalButton({ both() }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Hear both")) }
                    OutlinedButton({ hush(); v.play(take(tries)) }) { Text(tr("Only you")) }
                    if (env.speaker.available) OutlinedButton({ speaker() }) { Text(tr("Only the speaker")) }
                }
                if (shown || !env.speaker.audible) Scripts(item.line, s.settings, big = false)
                else TextButton({ shown = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show the words")) }
            } else if (env.speaker.available) TextButton({ speaker() }, contentPadding = PaddingValues(0.dp)) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr("I've forgotten it. Let me hear it."))
            }
            Quiet("Your tries are deleted when you leave this page.")
        }
    }
}
