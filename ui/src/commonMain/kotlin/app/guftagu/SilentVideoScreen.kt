package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** Library entry card opening the Phase 3A wordless animated shorts hub. */
@Composable fun SilentVideosEntry(env: Env, open: (String) -> Unit) {
    val all = env.content.silentVideos
    if (all.isEmpty()) return
    val done = all.count { "silent:${it.id}" in env.store.finished }
    val sub = if (done == 0) tr("Wordless CC-BY shorts to narrate live or retell smoothly") else tr("Narrated: %d of %d", done, all.size)
    Entry("Wordless shorts to narrate", null, sub, done == all.size, Pic(env, "stories")) { open("silents") }
}

/** Hub listing the 7 CC-BY Blender Studio wordless animated shorts. */
@Composable fun SilentVideosListScreen(env: Env, open: (String) -> Unit) {
    val done = env.store.finished
    Page("Wordless shorts to narrate", env) {
        Quiet("Watch a short with no dialogue, pause at each moment, and describe what is happening — live with a helper or recorded for yourself.")
        env.content.silentVideos.forEach { v ->
            Entry(
                v.title,
                null,
                if (env.settings.urduOnly) "\u2066${v.length}\u2069" else "\u2066${v.length} · ${v.credit}\u2069",
                "silent:${v.id}" in done,
                Pic(env, "stories"),
            ) { open("silent:${v.id}") }
        }
    }
}

/** One wordless short: explicit YouTube consent, pause-cue prompts, connector starters, and local narration + optional Iroh send. */
@Composable fun SilentVideoScreen(env: Env, v: SilentVideo) {
    val s = env.store
    val set = s.settings
    val rec = env.storyRecorder
    val transport = env.peerTransport
    val lib = env.privateLibrary
    var w by remember { mutableStateOf<Watching?>(null) }
    var staged by remember { mutableStateOf<AudioImport?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { env.told = null }
    CountTime(s, w?.told?.playing, 1200)
    DisposableEffect(Unit) {
        onDispose {
            env.speaker.stop()
            if (rec.recording) rec.cancel()
        }
    }

    fun saveNarration(sendNow: Boolean) {
        val audio = staged ?: return
        saving = true
        val randHex = List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")
        val id = PrivateStory.newId(now(), randHex)
        val draft = PrivateStory(
            id = id,
            title = v.title,
            speaker = lib.profile.alias.ifBlank { "Personal" },
            source = StorySource.NURTURER,
            audioFile = audio.stagedPath,
            audioExt = audio.ext,
            seconds = audio.seconds.coerceAtLeast(1f),
            createdAt = now(),
            script = if (set.hindiFirst) "hi" else "ur",
            segments = listOf(StoryDraftSegment(0f, audio.seconds.coerceAtLeast(1f), "", "", "")),
            linkedWords = emptyList(),
            sent = !sendNow,
        )
        val saved = lib.saveStory(draft)
        s.finish("silent:${v.id}")
        if (sendNow && transport.state == PeerConnectionState.CONNECTED) {
            transport.sendStory(saved) { ok, err ->
                saving = false
                if (ok) { lib.markSent(saved.id); note = "Sent." }
                else note = err ?: "Could not send right now."
            }
        } else {
            saving = false
            note = "Saved to your listening library."
        }
    }

    Page(
        v.title,
        env,
        top = w?.let { { Player(env, it) } },
        bottom = {
            Primary("I've narrated it") {
                s.finish("silent:${v.id}")
                env.back()
            }
        },
    ) {
        Quiet(if (s.settings.urduOnly) "\u2066${v.length}\u2069" else "\u2066${v.length} · ${v.credit}\u2069")
        Offer(env, v.video, 0f, w) { w = Watching(v.video, 0f) }

        Text(tr("Pause moments"), style = MaterialTheme.typography.titleMedium)
        Quiet("Pause here to narrate what you saw, then keep watching.")
        v.cues.forEach { cue ->
            val mm = cue.atSeconds / 60
            val ss = (cue.atSeconds % 60).toString().padStart(2, '0')
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Movie, null, tint = MaterialTheme.colorScheme.primary)
                    Text("$mm:$ss", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    IconButton({ env.speaker.say(cue.label) }) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, tr("Listen"))
                    }
                }
                Scripts(cue.label, set, big = false)
            }
        }

        if (v.connectors.isNotEmpty()) {
            Text(tr("Handy starters"), style = MaterialTheme.typography.titleMedium)
            Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                v.connectors.forEach { conn ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { Scripts(conn, set, big = false) }
                        IconButton({ env.speaker.say(conn) }) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, tr("Listen"))
                        }
                    }
                }
            }
        }

        if (rec.available) {
            Text(tr("Record your narration"), style = MaterialTheme.typography.titleMedium)
            Panel {
                Quiet("Stays on this phone unless you choose to send it to a paired device.")
                if (rec.recording) {
                    Button({
                        rec.stop { res ->
                            res.onSuccess { staged = it; note = "Ready to save." }
                                .onFailure { note = it.message ?: "Could not save recording." }
                        }
                    }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Stop, null)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Stop"))
                    }
                } else {
                    OutlinedButton({
                        env.withMic { rec.start { err -> note = err } }
                    }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.FiberManualRecord, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Record narration"))
                    }
                }
                if (staged != null && !rec.recording) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button({ saveNarration(sendNow = false) }, enabled = !saving, modifier = Modifier.weight(1f)) {
                            Text(tr("Save privately"))
                        }
                        if (transport.state == PeerConnectionState.CONNECTED) {
                            OutlinedButton({ saveNarration(sendNow = true) }, enabled = !saving, modifier = Modifier.weight(1f)) {
                                Text(tr("Send to partner"))
                            }
                        }
                    }
                }
                note?.let { Quiet(it) }
            }
        }
    }
}
