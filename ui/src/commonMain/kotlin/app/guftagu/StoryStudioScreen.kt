package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** Shared record/import/review/edit studio for nurturer life stories and learner-imported audio. */
@Composable fun StoryStudioScreen(env: Env, arg: String, open: (String) -> Unit) {
    val lib = env.privateLibrary
    val transport = env.peerTransport
    val transcriber = env.transcriber
    val recorder = env.storyRecorder
    val book = env.book()

    val isImport = arg == "import"
    val isEdit = arg.startsWith("edit:")
    val editId = arg.removePrefix("edit:")
    val promptIdx = if (arg.startsWith("record:")) arg.removePrefix("record:").toIntOrNull() else null
    val existing = remember(editId, isEdit) { if (isEdit) lib.story(editId) else null }
    val source = if (isImport) StorySource.IMPORT else existing?.source ?: StorySource.NURTURER

    var staged by remember {
        mutableStateOf(
            when {
                isImport -> env.pendingImport
                existing != null -> AudioImport(existing.audioFile, existing.audioExt, existing.title, 0L, existing.seconds)
                else -> null
            }
        )
    }
    var title by rememberSaveable {
        mutableStateOf(
            existing?.title
                ?: promptIdx?.let { NurturerPrompts.PROMPTS.getOrNull(it) }?.let { p ->
                    when (env.nurturerScript) { "ur" -> p.ur; "ro" -> p.ro; else -> p.hi }.take(40)
                }
                ?: staged?.displayName?.substringBeforeLast('.').orEmpty()
        )
    }
    var speaker by rememberSaveable {
        mutableStateOf(
            existing?.speaker
                ?: if (source == StorySource.NURTURER) lib.profile.alias.ifBlank { "Guide" } else ""
        )
    }
    var asrLang by rememberSaveable {
        mutableStateOf(
            existing?.script
                ?: lib.profile.script.takeIf { source == StorySource.NURTURER && (it == "hi" || it == "ur") }
                ?: if (env.settings.effectiveSpectrum <= 2) "hi" else "ur"
        )
    }
    val segments = remember {
        mutableStateListOf<StoryDraftSegment>().apply {
            existing?.segments?.let { addAll(it) }
        }
    }
    val clarifications = remember(editId, isEdit) {
        mutableStateListOf<WordClarification>().apply {
            existing?.clarifications?.let { addAll(it) }
        }
    }
    var clarWord by rememberSaveable { mutableStateOf("") }
    var clarStartMs by remember { mutableLongStateOf(0L) }
    var clarEndMs by remember { mutableLongStateOf(0L) }
    var recordingClar by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var statusNote by remember { mutableStateOf<String?>(null) }

    val modelState = transcriber.state(asrLang)
    val previewClip = remember(staged, existing, title, speaker, segments.toList()) {
        staged?.let { st ->
            PrivateStory(
                id = existing?.id ?: "preview",
                title = title.ifBlank { "Story" },
                speaker = speaker.ifBlank { "Personal" },
                source = source,
                audioFile = st.stagedPath,
                audioExt = st.ext,
                seconds = st.seconds.coerceAtLeast(1f),
                script = asrLang,
                segments = segments.toList(),
            ).toClip()
        }
    }
    val linked = remember(segments.toList(), book) {
        ScriptLink.analyze(segments.toList(), book, env.content.common, env.aim.words)
    }

    DisposableEffect(Unit) {
        onDispose {
            env.clips.stop()
            if (recorder.recording) recorder.cancel()
        }
    }

    fun persistStory(sendNow: Boolean) {
        val audio = staged ?: return
        val randHex = List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")
        val id = existing?.id ?: PrivateStory.newId(now(), randHex)
        val finalSegs = if (segments.isEmpty()) {
            listOf(StoryDraftSegment(0f, audio.seconds.coerceAtLeast(1f), "", "", ""))
        } else segments.toList()
        val draft = PrivateStory(
            id = id,
            title = title.ifBlank { if (source == StorySource.IMPORT) "Imported recording" else "Life story" },
            speaker = speaker.ifBlank { if (source == StorySource.IMPORT) "Personal" else "Guide" },
            source = source,
            audioFile = audio.stagedPath,
            audioExt = audio.ext,
            seconds = audio.seconds.coerceAtLeast(1f),
            createdAt = existing?.createdAt ?: now(),
            script = asrLang,
            segments = finalSegs,
            linkedWords = linked,
            sent = if (isEdit) (existing?.sent ?: true) else source == StorySource.IMPORT,
            clarifications = clarifications.toList(),
            sketch = existing?.sketch,
            discussion = existing?.discussion,
            friend = existing?.friend.orEmpty(),
        )
        val saved = lib.saveStory(draft)
        if (isImport) env.pendingImport = null
        if (source == StorySource.IMPORT) {
            env.back()
        } else if (sendNow && transport.state == PeerConnectionState.CONNECTED) {
            busy = true
            transport.sendStory(saved) { ok, err ->
                busy = false
                if (ok) { lib.markSent(saved.id); env.back() }
                else statusNote = err ?: "Could not send right now."
            }
        } else {
            env.back()
        }
    }

    val heading = when {
        isImport -> "Import a recording"
        isEdit -> "Edit story"
        else -> "Record a story"
    }
    val canSave = staged != null && !recorder.recording && !busy

    Page(heading, env, bottom = {
        val connected = transport.state == PeerConnectionState.CONNECTED
        val label = when {
            source == StorySource.IMPORT -> "Save to Personal recordings"
            connected -> "Save & send"
            else -> "Save to outbox"
        }
        Primary(label, enabled = canSave) { persistStory(sendNow = connected) }
    }) {
        promptIdx?.let { NurturerPrompts.PROMPTS.getOrNull(it) }?.let { prompt ->
            Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                Text(if (asrLang == "ur") prompt.ur else prompt.hi, style = MaterialTheme.typography.titleMedium)
            }
        }

        // Recorder panel (only when creating a new live recording)
        if (!isImport && !isEdit) Panel {
            if (recorder.recording && !recordingClar) {
                Text(tr("Recording…") + " " + clock(recorder.elapsedSeconds), style = MaterialTheme.typography.titleLarge)
                Button({
                    recorder.stop { res ->
                        res.onSuccess { staged = it; statusNote = null }
                            .onFailure { statusNote = it.message ?: "Recording failed." }
                    }
                }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Stop, null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Stop recording"))
                }
            } else {
                Button({
                    env.withMic {
                        recorder.start { err -> statusNote = err }
                    }
                }, Modifier.fillMaxWidth(), enabled = recorder.available && !recorder.recording) {
                    Icon(Icons.Filled.FiberManualRecord, null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr(if (staged == null) "Record story" else "Record again"))
                }
                if (!recorder.available) Quiet("Recording isn't available on this device.")
            }
        }

        val curStaged = staged
        if (curStaged != null) {
            Quiet(curStaged.displayName + " · " + clock(curStaged.seconds))
            previewClip?.let { pc -> PlayBar(env, pc, label = "Play") }
        } else if (isImport) {
            Quiet("No audio file selected.")
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(80) },
            label = { Text(tr("Title")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = speaker,
            onValueChange = { speaker = it.take(40) },
            label = { Text(tr("Speaker")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        // Offline ASR section
        Panel {
            Text(tr("Offline transcription"), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(asrLang == "hi", { asrLang = "hi" }, { Text("हिन्दी") })
                FilterChip(asrLang == "ur", { asrLang = "ur" }, { Text("اردو") })
            }
            when {
                !transcriber.available -> Quiet("Offline transcription isn't available on this device. You can type lines below.")
                modelState.downloading -> {
                    LinearProgressIndicator({ modelState.progress }, Modifier.fillMaxWidth(), drawStopIndicator = {})
                    Quiet(tr("Downloading offline model…"))
                }
                !modelState.downloaded -> {
                    Quiet("Runs completely on this phone after a one-time download over Wi-Fi (~190 MB).")
                    OutlinedButton({
                        transcriber.download(asrLang) { ok, err ->
                            statusNote = if (ok) null else (err ?: "Download failed.")
                        }
                    }, Modifier.fillMaxWidth()) { Text(tr("Download offline model (~190 MB)")) }
                }
                else -> {
                    Button({
                        val audio = staged ?: return@Button
                        busy = true
                        statusNote = null
                        transcriber.transcribe(audio.stagedPath, asrLang) { res ->
                            busy = false
                            res.onSuccess { list ->
                                segments.clear()
                                list.forEach { ts ->
                                    segments += ScriptLink.buildSegment(ts.start, ts.end, ts.text, asrLang, ts.wordStarts, book)
                                }
                            }.onFailure {
                                statusNote = it.message ?: "Transcription failed."
                            }
                        }
                    }, Modifier.fillMaxWidth(), enabled = staged != null && !busy) {
                        Text(tr(if (busy) "Transcribing…" else "Transcribe offline"))
                    }
                }
            }
            modelState.error?.let { Quiet(it) }
        }

        statusNote?.let { Quiet(it) }

        // Segment editor (always available, even without ASR model)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Transcript"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton({
                val lastEnd = segments.lastOrNull()?.end ?: 0f
                val totalSec = staged?.seconds?.coerceAtLeast(lastEnd + 1f) ?: (lastEnd + 5f)
                segments += StoryDraftSegment(lastEnd, totalSec, "", "", "")
            }) {
                Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(tr("Add line"))
            }
        }
        segments.forEachIndexed { idx, seg ->
            val shownText = if (asrLang == "ur") seg.ur else seg.hi
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(clock(seg.start) + " – " + clock(seg.end), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    previewClip?.let { pc ->
                        IconButton({ env.clips.play(pc, seg.start, seg.end) }) {
                            Icon(Icons.Filled.PlayArrow, tr("Play"))
                        }
                    }
                    IconButton({ segments.removeAt(idx) }) {
                        Icon(Icons.Filled.Delete, tr("Delete"))
                    }
                }
                OutlinedTextField(
                    value = shownText,
                    onValueChange = { edited ->
                        segments[idx] = ScriptLink.buildSegment(seg.start, seg.end, edited, asrLang, emptyList(), book)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (curStaged != null) Panel {
            Text(tr("Clarify hard words (Word · Sentence · Word)"), style = MaterialTheme.typography.titleMedium)
            Quiet("Record a short 5–10 second clip: say the word, explain it in one simple sentence, and say the word again.")
            OutlinedTextField(
                value = clarWord,
                onValueChange = { clarWord = it.take(40) },
                label = { Text(tr("Word to clarify")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (linked.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    linked.take(12).forEach { w ->
                        val label = if (asrLang == "ur") w.ur else w.hi
                        FilterChip(
                            selected = clarWord == label,
                            onClick = {
                                clarWord = label
                                val seg = segments.firstOrNull { (if (asrLang == "ur") it.ur else it.hi).contains(label) }
                                clarStartMs = ((seg?.start ?: 0f) * 1000f).toLong()
                                clarEndMs = ((seg?.end ?: curStaged.seconds) * 1000f).toLong()
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }
            if (recordingClar) {
                Text(tr("Recording…") + " " + clock(recorder.elapsedSeconds), style = MaterialTheme.typography.titleMedium)
                Button({
                    recorder.stop { res ->
                        recordingClar = false
                        res.onSuccess { audio ->
                            val cleanWord = clarWord.trim()
                            if (cleanWord.isNotEmpty()) {
                                val randHex = List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")
                                val clarId = "wsw_${now()}_$randHex"
                                val item = WordClarification(
                                    id = clarId,
                                    word = cleanWord,
                                    startMs = clarStartMs,
                                    endMs = clarEndMs.coerceAtLeast(clarStartMs),
                                    audioFile = audio.stagedPath,
                                    audioExt = audio.ext,
                                    seconds = audio.seconds.coerceAtLeast(1f),
                                )
                                clarifications += item
                                clarWord = ""
                                statusNote = null
                            }
                        }.onFailure {
                            statusNote = it.message ?: "Recording failed."
                        }
                    }
                }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Stop, null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Stop word clip"))
                }
            } else {
                OutlinedButton({
                    env.withMic {
                        recordingClar = true
                        if (!recorder.start { err -> recordingClar = false; statusNote = err }) {
                            recordingClar = false
                        }
                    }
                }, Modifier.fillMaxWidth(), enabled = recorder.available && !recorder.recording && clarWord.isNotBlank()) {
                    Icon(Icons.Filled.FiberManualRecord, null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Record word clip (W · S · W)"))
                }
            }
            clarifications.forEachIndexed { idx, clar ->
                val clarClip = remember(clar.id, clar.audioFile) {
                    PrivateStory(
                        id = "clar_${clar.id}",
                        title = clar.word,
                        speaker = "",
                        source = StorySource.NURTURER,
                        audioFile = clar.audioFile,
                        audioExt = clar.audioExt,
                        seconds = clar.seconds.coerceAtLeast(1f),
                        segments = emptyList(),
                    ).toClip()
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("● ${clar.word} · ${clock(clar.seconds)}", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    IconButton({ env.speaker.stop(); env.clips.play(clarClip) }) {
                        Icon(Icons.Filled.PlayArrow, tr("Play"))
                    }
                    IconButton({ clarifications.removeAt(idx) }) {
                        Icon(Icons.Filled.Delete, tr("Delete"))
                    }
                }
            }
        }

        if (linked.isNotEmpty()) Panel {
            Text(tr("Words in this story"), style = MaterialTheme.typography.titleMedium)
            val newWords = linked.filter { it.isNew }
            Quiet(tr("New words: %d", newWords.size))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                linked.take(18).forEach { w ->
                    val label = if (asrLang == "ur") w.ur else w.hi
                    AssistChip(onClick = {
                        clarWord = label
                        val seg = segments.firstOrNull { (if (asrLang == "ur") it.ur else it.hi).contains(label) }
                        clarStartMs = ((seg?.start ?: 0f) * 1000f).toLong()
                        clarEndMs = ((seg?.end ?: (staged?.seconds ?: 1f)) * 1000f).toLong()
                    }, label = { Text(if (w.isNew) "$label ★" else label) })
                }
            }
        }
    }
}
