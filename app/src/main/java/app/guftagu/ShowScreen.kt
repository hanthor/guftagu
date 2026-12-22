package app.guftagu

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** A podcast or programme outside the app: listen there, come back, answer the teacher's questions aloud and retell it. */
@Composable fun ShowScreen(env: Env, show: Show) {
    val s = env.store
    val context = LocalContext.current
    val asked = remember { show.questions(s.day()) }
    // Kept if Android closes the app while the learner is away listening.
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val v = env.voiceNote
    DisposableEffect(Unit) { onDispose { v.stop() } }
    CountTime(s, stage, 300)
    LaunchedEffect(stage) {
        when (stage) {
            0 -> env.teach("show")
            in 1..asked.size -> { env.teach("show-ask"); if (env.teaching) env.speaker.say(asked[stage - 1], after = true) }
            else -> env.teach("show-retell")
        }
    }
    fun go(n: Int) { v.stop(); env.speaker.stop(); stage = n }
    val last = asked.size + 1
    Page(show.title, env, stage / (last + 1f), bottom = {
        when (stage) {
            0 -> {
                Primary("Open it") { env.speaker.stop(); failed = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(show.url))) }.isFailure }
                OutlinedButton({ go(1) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("I've listened. Ask me about it")) }
            }
            last -> Primary("Finish") { s.finish("show:${show.id}"); env.back() }
            else -> Primary("Next") { go(stage + 1) }
        }
    }) {
        when (stage) {
            0 -> {
                Text(tr(show.sub), style = MaterialTheme.typography.titleMedium)
                Text(tr(if (show.single) "Watch about ten minutes, from the start or wherever you left off. Notice who is speaking, what they tell you about themselves, and one word you didn't know." else "Pick any episode and listen for about ten minutes. Notice who is speaking, what they want to say, and one word you didn't know."), style = MaterialTheme.typography.bodyLarge)
                Quiet(if (show.single) "It opens outside Guftagu, in your browser or another app. It isn't ours, and it may be taken down one day." else "It opens outside Guftagu, in your browser or another app. It isn't ours, and we haven't checked every episode.")
                if (failed) Quiet("Nothing on this phone could open that link.")
            }
            last -> Text(tr("Tell the whole thing again in one minute"), style = MaterialTheme.typography.titleLarge)
            else -> {
                Quiet(tr("Question %d of %d", stage, asked.size))
                Panel { Scripts(asked[stage - 1], s.settings); Listen(env, asked[stage - 1]) }
                Quiet("Answer aloud, in two or three sentences.")
            }
        }
        if (stage > 0) key(stage) {
            var kept by remember { mutableStateOf(false) }
            OutlinedButton({ if (v.recording) kept = v.stopRecording() else env.withMic { env.speaker.stop(); v.record("show") } }, Modifier.fillMaxWidth()) {
                Icon(if (v.recording) Icons.Filled.Stop else Icons.Filled.Mic, null); Spacer(Modifier.width(8.dp)); Text(tr(if (v.recording) "Stop" else "Record my answer"))
            }
            if (kept && !v.recording) OutlinedButton({ if (v.playing == "show") v.stop() else v.play("show") }, Modifier.fillMaxWidth()) {
                Icon(if (v.playing == "show") Icons.Filled.Stop else Icons.Filled.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(tr("Hear my answer"))
            }
        }
    }
}
