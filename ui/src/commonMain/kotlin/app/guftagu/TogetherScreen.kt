package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

internal fun Line.read(script: String) = when (script) { "ur" -> ur; "hi" -> hi; else -> ro }

/** A session with somebody who speaks the language: the phone lies between the two, and tells each what to do. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun TogetherScreen(env: Env, open: (String) -> Unit) {
    val s = env.store; val set = s.settings
    // Which letters the helper reads: often not the ones the learner does.
    var reads by rememberSaveable { mutableStateOf(if (set.hindiFirst) "hi" else "ur") }
    var audioFirst by rememberSaveable { mutableStateOf(false) }
    var round by rememberSaveable { mutableIntStateOf(0) }; var taps by rememberSaveable { mutableStateOf("") }; var begun by rememberSaveable { mutableStateOf(false) }; var kept by rememberSaveable { mutableStateOf(false) }
    // Someone who only just began may not know a single word.
    var none by rememberSaveable { mutableStateOf(set.effectivePhase == 1 && TOGETHER !in s.finished) }; var meaning by remember(taps, round) { mutableStateOf(false) }
    /** The story or strip ("strip:<id>") they build from pictures, or empty for pointing, doing and naming. */
    var tale by rememberSaveable { mutableStateOf("") }; var look by remember(taps, round) { mutableStateOf(false) }
    val isStrip = tale.startsWith("strip:")
    val stripId = tale.removePrefix("strip:")
    // Flat cache key (no '/') so optional helper audio stays on-device and outside backups.
    val noteKey = if (tale.isNotEmpty()) "together-${tale.replace(':', '-')}" else ""
    var hasNote by remember(noteKey, round) { mutableStateOf(noteKey.isNotEmpty() && env.voiceNote.has(noteKey)) }
    var savedRecapId by rememberSaveable(round) { mutableStateOf<String?>(null) }
    var recapError by remember(round) { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            env.voiceNote.stop()
            if (env.storyRecorder.recording) env.storyRecorder.cancel()
        }
    }
    // Kept as it was, past midnight, a turn of the phone and what it teaches.
    val seed = rememberSaveable(round) { s.day().toInt() * 31 + round }; val about = rememberSaveable(round) { Together.choose(s, seed).joinToString(" ") }
    val plan = remember(about, none, tale, set.listenOnly) {
        when {
            tale.isEmpty() -> Together.plan(about.split(" "), seed, none, listenOnly = set.listenOnly)
            tale.startsWith("strip:") -> Together.situation(tale.removePrefix("strip:"), listenOnly = set.listenOnly)
            else -> Together.story(tale)
        }
    }
    val now = remember(plan, taps) { taps.fold(plan) { t, c -> t.tap(c == '1') } }; val step = now.step
    var chosen by remember(taps, round) { mutableStateOf<String?>(null) }
    fun tap(known: Boolean) { env.speaker.stop(); env.voiceNote.stop(); taps += if (known) '1' else '0' }
    CountTime(s, taps.length, 300)
    LaunchedEffect(begun, taps, round, audioFirst) {
        if (begun && audioFirst && env.speaker.available) {
            env.speaker.say(step?.helper ?: if (tale.isEmpty()) Say.THANKS else Say.TOLD)
        }
    }
    if (step == null) LaunchedEffect(round) { if (!kept) { kept = true; now.keep(s, env.content.common) } }

    if (!begun) { Page("Practise with someone", env, bottom = { Primary("Start") { begun = true } }) {
        Text(tr("Sit down with someone who speaks it: a teacher, a friend, a relative. The app tells each of you what to do."), style = MaterialTheme.typography.bodyLarge)
        Panel { Text(tr("How much do you know?"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(true to "Nothing yet", false to "Some words").forEach { (v, l) -> FilterChip(none == v, { none = v; if (v) tale = "" }, { Text(tr(l)) }) } } }
        // A story or situation asks for a few words to begin with.
        if (!none) Panel { Text(tr("What shall we do?"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(tale.isEmpty(), { tale = "" }, { Text(tr("Point, do and name")) })
                FilterChip(tale.isNotEmpty() && !isStrip, { tale = Together.nextTale(s.finished) }, { Text(tr("Make up a story from pictures")) })
                FilterChip(isStrip, { tale = "strip:" + Together.nextStrip(s.finished) }, { Text(tr("Everyday situations")) })
            } }
        Panel { Text(tr("Your helper reads"), style = MaterialTheme.typography.titleMedium)
            val scriptChips = if (set.hindiFirst) listOf("hi" to "हिन्दी", "ur" to "اردو", "ro" to "Roman") else listOf("ur" to "اردو", "hi" to "हिन्दी", "ro" to "Roman")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                scriptChips.filter { !set.urduOnly || it.first != "ro" }.forEach { (k, l) -> FilterChip(reads == k && !audioFirst, { reads = k; audioFirst = false }, { Text(l) }) }
                FilterChip(
                    audioFirst,
                    {
                        audioFirst = !audioFirst
                        if (audioFirst && env.speaker.available) env.speaker.say(Say.HELLO)
                    },
                    { Text(tr("By ear (no reading)")) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(18.dp)) },
                )
            } }
        Panel(color = MaterialTheme.colorScheme.primaryContainer) { Quiet("Show them this, or let them hear it:"); Helper(Say.HELLO, reads, false); if (env.speaker.voice == Voice.HINDI || env.speaker.voice == Voice.URDU) Helper(Say.HEAR, reads, false); Hear(env, Say.HELLO, reads) }
        if (env.phone.canPair) Panel {
            Text(tr("Two phones"), style = MaterialTheme.typography.titleMedium)
            val live = env.liveSession
            if (live != null && !live.ended) {
                Button({ open("paired:learner") }, Modifier.fillMaxWidth()) { Text(tr("Join live session")) }
            } else if (env.peerTransport.state == PeerConnectionState.CONNECTED) {
                Button({ open("paired:learner") }, Modifier.fillMaxWidth()) { Text(tr("Start 2-phone session")) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ open("pair:learner") }, Modifier.weight(1f)) { Text(tr("Pair with a nurturer")) }
                TextButton({ open("nurturer") }) { Text(tr("I'm helping someone learn")) }
            }
            OutlinedButton({ open("partner") }, Modifier.fillMaxWidth()) { Text(tr("Half the facts each")) }
        }
        Quiet("Put the phone between you. It takes about 10 minutes, and your helper needs no English.")
        Quiet("Nothing is recorded unless you tap Record, and any recording stays only on this phone.")
    }; return }

    if (step == null) { Page("Practise with someone", env, bottom = { Primary("Finish", onClick = env.back); TextButton({ taps = ""; kept = false; if (isStrip) tale = "strip:" + Together.nextStrip(s.finished) else if (tale.isNotEmpty()) tale = Together.nextTale(s.finished); round++ }, Modifier.fillMaxWidth()) { Text(tr("Another round")) } }) {
        Text(tr("Well done, both of you."), style = MaterialTheme.typography.headlineSmall)
        Panel(color = MaterialTheme.colorScheme.primaryContainer) { val thanks = if (tale.isEmpty()) Say.THANKS else Say.TOLD; Helper(thanks, reads, false); Hear(env, thanks, reads) }
        if (noteKey.isNotEmpty()) Panel { HelperVoiceNote(env, noteKey, hasNote) { hasNote = it } }
        if (env.storyRecorder.available || savedRecapId != null) Panel {
            val recapLabel = when {
                isStrip -> Together.STRIPS.find { it.id == stripId }?.let { tr(it.title) } ?: tr("Session recap")
                tale.isNotEmpty() -> env.content.books.find { it.id == tale }?.title
                    ?: env.content.tales.find { it.id == tale }?.title
                    ?: tr("Session recap")
                else -> tr("Session recap")
            }
            val speakerName = env.privateLibrary.profile.alias.ifBlank { tr("Your helper") }
            Text(tr("Save a recap to Personal recordings"), style = MaterialTheme.typography.titleMedium)
            Helper(Say.RECAP, reads, false)
            Hear(env, Say.RECAP, reads)
            if (env.storyRecorder.recording) {
                Text(clock(env.storyRecorder.elapsedSeconds), style = MaterialTheme.typography.titleMedium)
                Button({
                    env.storyRecorder.stop { res ->
                        res.onSuccess { imp ->
                            val randHex = List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")
                            val story = PrivateStory(
                                id = "private_recap_${now()}_$randHex",
                                title = recapLabel,
                                speaker = speakerName,
                                source = StorySource.NURTURER,
                                audioFile = imp.stagedPath,
                                audioExt = imp.ext,
                                seconds = imp.seconds,
                                createdAt = now(),
                                script = reads,
                                segments = emptyList(),
                                sent = true,
                            )
                            savedRecapId = env.privateLibrary.saveStory(story).id
                            recapError = null
                        }.onFailure { err ->
                            recapError = err.message
                        }
                    }
                }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Stop, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Stop recording"))
                }
            } else {
                OutlinedButton({
                    env.withMic {
                        env.speaker.stop(); env.clips.stop(); env.voiceNote.stop()
                        recapError = null
                        env.storyRecorder.start { recapError = it }
                    }
                }, Modifier.fillMaxWidth(), enabled = env.storyRecorder.available) {
                    Icon(Icons.Filled.FiberManualRecord, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr("Record session recap"))
                }
            }
            savedRecapId?.let { id ->
                Quiet("Saved to Personal recordings")
                FilledTonalButton({ open("clip:$id") }, Modifier.fillMaxWidth()) {
                    Text(tr("Open in Personal recordings"))
                }
            }
            recapError?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        if (now.notYet.isNotEmpty()) Panel { Text(tr("To practise again"), style = MaterialTheme.typography.titleMedium); now.notYet.forEach { w -> Scripts(w, set, big = false); Listen(env, w) } }
        if (now.knew.isNotEmpty()) Panel { Text(tr("You knew these"), style = MaterialTheme.typography.titleMedium); now.knew.forEach { Scripts(it, set, big = false) } }
        if (isStrip) {
            Together.STRIPS.find { it.id == stripId }?.let { st ->
                Text(tr(st.title), style = MaterialTheme.typography.titleMedium)
            }
            Quiet("You walked through an everyday situation together. Try it again another day, or pick another one.")
        } else env.content.books.find { it.id == tale }?.let { b ->
            Text(tr("The pictures come from a book. See how it tells the story."), style = MaterialTheme.typography.bodyLarge)
            Entry(b.title, if (set.showUr) b.ur else null, tr(b.sub), "book:$tale" in s.finished, Pic(env, "book:$tale")) { open("book:$tale") }
            BookCredit(env, b)
        } ?: env.content.tales.find { it.id == tale }?.let { t ->
            Text(tr("The picture comes from an old tale. See how it goes."), style = MaterialTheme.typography.bodyLarge)
            Entry(t.title, if (set.showUr) t.ur else null, tr(t.sub), "story:$tale" in s.finished, Pic(env, "story:$tale")) { open("story:$tale") }
            StoryCredit(env, t.credit!!)
        } ?: Quiet("The app remembers which words you knew, and brings the others back.")
    }; return }

    val total = now.done + now.left
    val activeFeedback = when {
        isStrip -> FeedbackTarget("strip", stripId)
        tale.isNotEmpty() -> FeedbackTarget("together", tale)
        else -> FeedbackTarget("together", "point")
    }
    Page("Practise with someone", env, now.done.toFloat() / total, bottom = {
        if (!step.part.checked) Button({ tap(true) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Helper(Say.NEXT, reads, false, false) } else {
            Helper(Say.TAP, reads, false)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ tap(false) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Helper(Say.NO, reads, false, false) }
                Button({ tap(true) }, Modifier.weight(1f).heightIn(min = 50.dp)) { Helper(Say.YES, reads, false, false) }
            }
        }
    }, feedback = activeFeedback) {
        Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(Say.HELPER.read(reads), style = MaterialTheme.typography.labelLarge)
            Helper(step.helper, reads, true)
            if (now.done == 0 || plan.let { p -> taps.dropLast(1).fold(p) { t, c -> t.tap(c == '1') }.step?.part != step.part }) Helper(TIPS.getValue(step.part), reads, false)
            Hear(env, step.helper, reads)
        }
        Panel {
            Text(tr("You"), style = MaterialTheme.typography.labelLarge); Text(env.gist(step.learner), style = MaterialTheme.typography.titleMedium)
            // What they are to say themselves, and for a new word its meaning too. Elsewhere the meaning waits until they ask, so that they listen first.
            if (step.part == Doing.MEET || none && step.part == Doing.TALK) { Scripts(step.word, set, english = true); Listen(env, step.word) }
            else if (step.part != Doing.TELL && step.part != Doing.RECALL) { if (meaning) Scripts(if (step.part == Doing.DO) Together.COMMANDS.first { "do:${it.first}" == step.id }.second.second else step.word, set, big = false) else TextButton({ meaning = true }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (!step.part.checked) "What did they ask?" else "I'm lost: what does it mean?")) } }
            if (step.part == Doing.POINT) step.among.chunked(2).forEachIndexed { row, two -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { two.forEachIndexed { i, pic ->
                val shape = RoundedCornerShape(14.dp); val label = tr("Picture %d", row * 2 + i + 1); val right = pic == step.picture
                // Once they have pointed, the right one is shown, whichever they chose.
                val edge = if (chosen == null) null else if (right) MaterialTheme.colorScheme.primary else if (pic == chosen) MaterialTheme.colorScheme.error else null
                Surface(Modifier.weight(1f).aspectRatio(1.5f).clip(shape).clickable(enabled = chosen == null) { chosen = pic }.semantics { contentDescription = label; selected = pic == chosen }, shape, border = edge?.let { BorderStroke(4.dp, it) }) { Picture(env, pic, Modifier.fillMaxSize()) }
            } } } else if (step.picture != null) Banner(env, step.picture!!)
            if (step.part == Doing.RECALL && !look) TextButton({ look = true }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (step.pages.size == 1) "Show the picture" else "Show the pictures")) }
            else if (step.pages.singleOrNull()?.startsWith("covers/") == true) Whole(env, step.pages[0], tr("Picture %d", 1))
            else step.pages.chunked(2).forEachIndexed { row, two -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                two.forEachIndexed { i, p -> Photo(env, p, Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(14.dp)), tr("Picture %d", row * 2 + i + 1)) }
                if (two.size == 1 && step.pages.size > 1) Spacer(Modifier.weight(1f)) } }
            if (step.part == Doing.SEE) {
                Quiet("To ask for a word:"); Scripts(Together.ASK, set, big = false, english = true); Listen(env, Together.ASK)
                if (noteKey.isNotEmpty()) HelperVoiceNote(env, noteKey, hasNote) { hasNote = it }
            }
        }
        if (none) Panel { Text(tr("You can always say"), style = MaterialTheme.typography.titleMedium); if (set.urduOnly) Together.RESCUE.forEach { Scripts(it, set, big = false) } else Together.RESCUE.forEach { l -> Row { Text(l.ro, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall); Text(l.en, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium) } } }
    }
}

/** Optional on-device recording of the helper's wording for a story or everyday situation. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun HelperVoiceNote(env: Env, noteKey: String, hasNote: Boolean, setHasNote: (Boolean) -> Unit) {
    val v = env.voiceNote
    val playing = v.playing == noteKey
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        OutlinedButton({
            if (v.recording) {
                val ok = v.stopRecording()
                setHasNote(ok && v.has(noteKey))
            } else env.withMic {
                env.speaker.stop(); env.clips.stop(); v.stop()
                if (v.record(noteKey)) setHasNote(false)
            }
        }) {
            Icon(if (v.recording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(tr(if (v.recording) "Stop recording" else "Record helper"))
        }
        if (hasNote && !v.recording) {
            FilledTonalButton({ if (playing) v.stop() else { env.speaker.stop(); env.clips.stop(); v.play(noteKey) } }) {
                Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(tr(if (playing) "Stop" else "Play helper's voice"))
            }
            IconButton({ v.delete(noteKey); setHasNote(false) }) {
                Icon(Icons.Filled.Delete, tr("Delete recording"))
            }
        }
    }
}

/** [Listen] for the helper, in their own language. */
@Composable internal fun Hear(env: Env, l: Line, reads: String) { if (env.speaker.available) FilledTonalButton({ env.speaker.say(l) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Helper(Say.LISTEN, reads, false, false) } }

@Composable internal fun Helper(l: Line, reads: String, big: Boolean, wide: Boolean = true) = when (reads) {
    "ur" -> Urdu(l.ur, if (big) 24 else 18, if (wide) Modifier.fillMaxWidth() else Modifier)
    else -> Text(if (reads == "hi") l.hi else l.ro, style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium)
}
