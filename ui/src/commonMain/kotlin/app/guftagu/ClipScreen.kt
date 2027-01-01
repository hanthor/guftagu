package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withContext

/** How long before a word to start, so that its first sound isn't cut off. */
const val LEAD = 0.1f

/** [alone] is false where a screen has several: each then minds only its own part. [word] is a moment inside it that can be started from. */
@Composable fun PlayBar(env: Env, clip: Clip, from: Float = 0f, to: Float = clip.seconds, label: String = "Play", alone: Boolean = true, word: Float? = null, slower: Boolean = true, onEnd: () -> Unit = {}) {
    val p = env.clips
    val mine = if (alone) p.on(clip) else p.on(clip, from) || word != null && p.on(clip, word)
    val playing = mine && p.playing
    LinearProgressIndicator({ if (mine) ((p.position - from) / (to - from)).coerceIn(0f, 1f) else 0f }, Modifier.fillMaxWidth().height(8.dp),
        color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, drawStopIndicator = {})
    // With large text the time goes to a line of its own.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        FilledTonalButton({ env.speaker.stop(); if (playing) p.stop() else p.play(clip, from, to, onEnd = onEnd) }, Modifier.heightIn(min = 48.dp)) {
            Icon(if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow, null); Spacer(Modifier.width(6.dp))
            Text(tr(if (playing) "Stop" else label))
        }
        if (slower) TextButton({ env.speaker.stop(); p.play(clip, from, to, slow = true, onEnd = onEnd) }) { Text(tr("Slower")) }
        if (word != null) TextButton({ env.speaker.stop(); p.play(clip, word, to, onEnd = onEnd) }) { Text(tr("From the word")) }
        Spacer(Modifier.weight(1f))
        Text(clock(to - from), color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false)
    }
    if (mine && p.failed) Quiet("This recording didn't play. Try again, or restart the app.")
}

@Composable fun SegmentText(env: Env, clip: Clip, seg: Segment, english: Boolean, modifier: Modifier = Modifier, onOpen: (() -> Unit)? = null, onClick: (() -> Unit)? = null) {
    val now by remember(seg) { derivedStateOf { env.clips.playing && env.clips.position in seg.start..seg.end } }
    Panel(modifier, if (now) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, onClick) {
        clip.roles.getOrNull(seg.speaker)?.let { Text(tr(it), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary) }
        CompositionLocalProvider(LocalSaid provides Example(clip, seg)) {
            Scripts(seg.line, env.store.settings, big = false, english = english, onWordTap = { startAt ->
                onOpen?.invoke(); env.speaker.stop(); env.clips.play(clip, startAt, seg.end)
            })
        }
    }
}

private val FELT = listOf(Felt.EASY to "Too easy", Felt.RIGHT to "Just right", Felt.HARD to "Too hard")
/** When to hear a recording again, in days. */
private val AGAIN = listOf(2 to "In 2 days", 7 to "Next week", 0 to "No need")
val FAULTS = listOf(Fault.READ to "It sounds read out", Fault.SLOW to "Too slow or too clear", Fault.SOUND to "The sound is bad", Fault.WORDS to "The words don't match", Fault.CUT to "It's cut off", Fault.UNSUITABLE to "It isn't suitable")
private val SOUNDED = listOf(Sounded.TALKING to "Just talking", Sounded.STIFF to "A bit stiff", Sounded.READ to "Reading aloud")

/** What stopped the learner, and what to do about it when the place comes back. */
val STOPS = listOf(Stop.WORD to "A new word", Stop.FAST to "It went too fast", Stop.MEANING to "I'm not sure what they meant", Stop.FRAME to "How the sentence was put")
fun help(s: Stop) = when (s) {
    Stop.WORD -> "Listen for the new word in its line. Then look at the words, and hold it to see what it means or to keep it."
    Stop.FAST -> "Play it slower once, then at full speed. Words run together in real talk, and you often know every one of them."
    Stop.MEANING -> "Hear it together with what came just before. That often settles who or what they mean."
    Stop.FRAME -> "Look at the short note on the form below, then hear the line once more."
}

/** Listen to a real person: whole and unseen, then questions, then piece by piece in growing lengths, then with the text. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ClipScreen(env: Env, clip: Clip, open: (String) -> Unit = {}) {
    val s = env.store
    val p = env.clips
    val passes = remember { buildUp(clip.segments.size) }
    var stage by remember { mutableIntStateOf(0) }
    var heard by remember { mutableStateOf(false) }
    val answers = remember { mutableStateMapOf<Int, String>() }
    val hindi = remember { !(s.settings.showUr && !s.settings.showHi) }
    // Library lines carry no punctuation, so it would give the answer away.
    val roman = remember { s.settings.roman && !s.settings.readsHi && !s.settings.readsUr }
    fun face(l: Line) = l.one(roman, hindi).replace(Regex("[،۔؟!,।?.]"), "")
    // Library recordings have no written questions, so the learner picks out lines they heard.
    val lines = remember { if (clip.questions.isEmpty()) heardLines(clip, env.packs.clips + env.content.clips) else emptyList() }
    val questions = clip.questions.map { it.options } + lines.map { l -> l.map(::face) }
    val options = remember { questions.map { it.shuffled() } }
    var pass by remember { mutableIntStateOf(0) }
    var piece by remember { mutableIntStateOf(0) }
    var shown by remember { mutableStateOf(false) }
    /** The words on the first listen, for someone who is lost, and whether they ever looked: then their answers say nothing about their listening. */
    var words by rememberSaveable { mutableStateOf(false) }; var looked by rememberSaveable { mutableStateOf(false) }
    // Places in the first pass that stopped them, by piece. They come back once, before the longer pieces.
    val stuck = remember { mutableStateMapOf<Int, Stop>() }
    var spot by remember { mutableIntStateOf(0) }
    val spots = stuck.keys.sorted()
    val opened = remember { mutableStateListOf<Int>() }
    var felt by remember { mutableStateOf<Felt?>(null) }
    var later by remember { mutableStateOf<Int?>(null) }
    var fault by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var plays by remember { mutableIntStateOf(0) }
    val ask = remember { Quality.ask(s, clip.id, env.content.doubts) }
    val last = remember { s.heard[clip.id]?.felt }
    val why = remember { if (!env.course || clip.private || "clip:${clip.id}" in s.finished) null else Course.plan(env.content, env.library, s).why.takeIf { it.clip.id == clip.id } }
    DisposableEffect(Unit) { onDispose { p.stop() } }
    CountTime(s, Triple(stage, pass, piece), 400)

    fun playPiece() { val r = passes[pass][piece]; p.play(clip, clip.segments[r.first].start, clip.segments[r.last].end) }
    fun go(n: Int) { p.stop(); env.speaker.stop(); stage = n }
    /** What the first pass and the longer ones show of the words in a piece. One whose words they read says nothing. */
    fun learn() { val lines = passes[pass][piece].map { clip.segments[it].line }; val common = env.content.common
        if (stage == 2 && pass == 0 && stuck[piece] == Stop.WORD) Lexicon.stopped(s, common, lines, env.aim.words) else if (stage == 2 && !shown && !looked && (pass > 0 || stuck[piece] == null)) Lexicon.followed(s, common, lines, if (pass == 0) 0.4f else 0.15f) }
    fun nextPiece() {
        p.stop(); shown = false
        if (stage == 2 && pass == 0 && piece == passes[0].lastIndex && stuck.isNotEmpty()) { spot = 0; go(5); return }
        if (stage == 5) stage = 2
        if (piece < passes[pass].lastIndex) piece++ else if (pass < passes.lastIndex) { pass++; piece = 0 } else { go(3); return }
        if (piece > 0) { env.speaker.stop(); playPiece() }
        else env.teach(if (passes[pass].size == 1) "pieces-whole" else "pieces-longer", ::playPiece)
    }
    // With a teacher the recording starts by itself, straight after the introduction.
    LaunchedEffect(stage) {
        when (stage) {
            0 -> env.teach("clip") { if (env.teaching) p.play(clip) { heard = true; plays++ } }
            1 -> env.teach(if (clip.questions.isEmpty()) "clip-lines" else "questions")
            2 -> if (pass == 0) env.teach(if (passes[0].size == 1) "pieces-whole" else "pieces") { if (env.teaching) playPiece() }
            4 -> env.teach("sounded")
            5 -> env.teach("stuck")
            else -> env.teach("clip-read") { if (env.teaching) p.play(clip) { plays++; if (felt == null) env.teach("felt") } }
        }
    }
    if (stage == 1) LaunchedEffect(answers.size) { clip.questions.indices.firstOrNull { it !in answers }?.let { if (env.teaching) env.speaker.say(clip.questions[it].line, after = true) } }
    val total = passes.sumOf { it.size }
    val at = passes.take(pass).sumOf { it.size } + piece
    val progress = when (stage) { 0 -> 0f; 1 -> 0.15f; 2 -> 0.3f + 0.6f * at / total; 4 -> 1f; 5 -> 0.3f + 0.6f * passes[0].size / total; else -> 0.95f }

    Page(called(clip), env, progress, bottom = {
        when (stage) {
            // A few recordings have no line of a fair length to ask about.
            0 -> Primary(if (questions.isEmpty()) "Build it up" else "Answer the questions", enabled = heard || p.failed) { go(if (questions.isEmpty()) 2 else 1) }
            1 -> Primary("Build it up", enabled = answers.size == questions.size) { go(2) }
            2 -> {
                if (!shown) OutlinedButton({ shown = true }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Show me the words")) }
                Primary(if (shown) "Next" else "I followed that") { learn(); nextPiece() }
            }
            5 -> {
                if (!shown) OutlinedButton({ shown = true }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Show me the words")) }
                Primary(if (spot < spots.lastIndex) "Next place" else "On to longer pieces") { p.stop(); shown = false; if (spot < spots.lastIndex) spot++ else nextPiece() }
            }
            // Optional, so leaving is as easy as answering.
            4 -> TextButton(env.back, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Skip this")) }
            else -> {
                Text(tr("How was it?"), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FELT.forEach { (f, l) -> FilterChip(felt == f, { felt = if (felt == f) null else f }, { Text(tr(l)) }) } }
                // Only a course's list for the day brings a recording back.
                if (env.course) {
                    Text(tr("Hear it again?"), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AGAIN.forEach { (d, l) -> FilterChip(later == d, { later = if (later == d) null else d }, { Text(tr(l)) }) } }
                }
                Primary("Finish") { if (felt == Felt.EASY || felt == Felt.RIGHT) Lexicon.followed(s, env.content.common, clip.segments.map { it.line }, if (felt == Felt.EASY) 0.3f else 0.1f); s.finish("clip:${clip.id}"); s.rate(clip.id, felt, if (looked) 0 else questions.indices.count { answers[it] == questions[it][0] }, if (looked) 0 else questions.size, plays, stuck.values.groupingBy { it }.eachCount(), later); if (ask) go(4) else env.back() }
            }
        }
    }, feedback = if (clip.private) null else FeedbackTarget("clip", clip.id)) {
        when (stage) {
            0 -> {
                val scene = remember(clip.id) { env.content.sceneArt.forClip(clip) }
                if (s.settings.scenePics && scene != null) {
                    val loaded by produceState<Pair<Boolean, androidx.compose.ui.graphics.ImageBitmap?>>(false to null, scene.file) {
                        value = true to withContext(slowly) { env.phone.image(scene.file) }
                    }
                    if (!scene.isRemote || !loaded.first || loaded.second != null) {
                        Look(1.35f) { Photo(env, scene.file, Modifier.widthIn(max = pictureWidth()).fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(18.dp)))
                            if (!scene.isRemote || loaded.second != null) Box(Modifier.fillMaxWidth()) { Quiet("Illustrative photo — not the speaker") } }
                    }
                }
                Text(tr(clip.sub), style = MaterialTheme.typography.titleMedium)
                Quiet(who(clip))
                // Where they are, when the recording itself shows it, and a way to others made in the same place.
                Ways.of(clip)?.let { w -> TextButton({ env.clips.stop(); open(w.key) }, contentPadding = PaddingValues(0.dp)) { Text(tr("Setting: %s", tr(w.label))) } }
                why?.let { Quiet(tr("Why this one?") + " " + reason(env, it)) }
                Quiet(if (clip.private) "Kept privately on this phone only." else "A real recording, not a script, so expect restarts and slips.")
                if (last == Felt.HARD) Quiet("This one was hard last time. See how much more you catch now.")
                clip.ask?.let { Panel { Quiet("The question they were asked"); Scripts(it, s.settings, big = false) } }
                PlayBar(env, clip) { heard = true; plays++ }
                AskHere(env, clip, open)
                if (clip.private) ListHere(env, clip, open)
                TalkAbout(env, clip.id, open)
                InTenSteps(env, clip, open)
                Text(tr("Listen right through before you look at anything. Who is speaking, about what, and how do they feel about it?"), style = MaterialTheme.typography.bodyLarge)
                if (!heard) TextButton({ heard = true }) { Text(tr("Skip ahead")) }
                TextButton({ words = !words; looked = true }) { Text(tr(if (words) "Hide the words" else "Show me the words")) }
                if (words) { ScriptPicker(s); clip.segments.forEach { SegmentText(env, clip, it, english = true) } }
                if (clip.private) TextButton({ confirmDelete = true }) { Text(tr("Delete recording")) }
                else TextButton({ fault = true }) { Text(tr("Something's wrong with this one")) }
            }
            1 -> {
                PlayBar(env, clip, label = "Play again") { plays++ }
                questions.forEachIndexed { i, q ->
                    Panel {
                        val written = clip.questions.getOrNull(i)
                        if (written != null) Scripts(written.line, s.settings, big = false, english = true)
                        else Text(tr("Which of these did you hear?"), style = MaterialTheme.typography.titleMedium)
                        options[i].forEach { o -> Choice(answers[i], o, q[0], urdu = written == null && (!hindi && !roman || o.any(Bengali::has))) { answers[i] = o } }
                    }
                }
            }
            2 -> {
                val r = passes[pass][piece]
                val pieceLines = remember(r) { r.map { clip.segments[it].line } }
                val anchors = remember(r) { Anchors.of(pieceLines, env.content.common) }
                var anchorsShown by remember(pass, piece) { mutableStateOf(false) }
                Text(if (passes[pass].size == 1) tr("The whole recording") else tr("Part %d of %d", piece + 1, passes[pass].size), style = MaterialTheme.typography.titleLarge)
                Quiet(when {
                    passes[pass].size == 1 -> "Now all of it in one go."
                    pass == 0 -> "Short pieces first. Look at the words only if you need them."
                    else -> "Longer pieces now. Hold the thread from start to end."
                })
                PlayBar(env, clip, clip.segments[r.first].start, clip.segments[r.last].end)
                AskHere(env, clip)
                if (!shown && anchors.isNotEmpty()) {
                    if (!anchorsShown) TextButton({ anchorsShown = true }) { Text(tr("Key words first")) }
                    else Panel {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            anchors.forEach { a ->
                                AssistChip(
                                    onClick = { env.ask(Asked(a, a)) },
                                    label = { Text(a.one(roman, hindi)) },
                                )
                            }
                        }
                    }
                }
                if (shown && pass == 0 && passes.size > 1) {
                    Text(tr("What stopped you?"), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        STOPS.forEach { (v, l) ->
                            FilterChip(
                                stuck[piece] == v,
                                {
                                    if (stuck[piece] == v) stuck.remove(piece)
                                    else {
                                        stuck[piece] = v
                                        if (v == Stop.FRAME && s.settings.effectivePhase >= 3) {
                                            Frames.detect(pieceLines).forEach { s.finish("need-frame:${it.id}") }
                                        }
                                    }
                                },
                                { Text(tr(l)) },
                            )
                        }
                    }
                    Quiet("If you say, this place comes back once more before the longer pieces.")
                }
                if (shown) { ScriptPicker(s); r.forEach { SegmentText(env, clip, clip.segments[it], english = true) } }
            }
            5 -> {
                val r = passes[0][spots[spot]]; val stop = stuck.getValue(spots[spot])
                val first = if (stop == Stop.MEANING) maxOf(0, r.first - 1) else r.first; val from = clip.segments[first].start
                val pieceLines = remember(spot) { (first..r.last).map { clip.segments[it].line } }
                val anchors = remember(spot) { Anchors.of(pieceLines, env.content.common) }
                var anchorsShown by remember(spot) { mutableStateOf(false) }
                var showWhy by remember(spot) { mutableStateOf(false) }
                val frame = remember(spot, s.settings.effectivePhase) {
                    if (s.settings.effectivePhase >= 3 && (stop == Stop.FRAME || stop == Stop.MEANING)) Frames.detect(pieceLines).firstOrNull() else null
                }
                Text(tr("Where you got stuck: %d of %d", spot + 1, spots.size), style = MaterialTheme.typography.titleLarge)
                Quiet(STOPS.first { it.first == stop }.second)
                Text(tr(help(stop)), style = MaterialTheme.typography.bodyLarge)
                key(spot) { PlayBar(env, clip, from, clip.segments[r.last].end) }
                if (!shown && anchors.isNotEmpty()) {
                    if (!anchorsShown) TextButton({ anchorsShown = true }) { Text(tr("Key words first")) }
                    else Panel {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            anchors.forEach { a ->
                                AssistChip(
                                    onClick = { env.ask(Asked(a, a)) },
                                    label = { Text(a.one(roman, hindi)) },
                                )
                            }
                        }
                    }
                }
                if (frame != null) {
                    TextButton({ showWhy = !showWhy }) { Text(tr("Why this form?")) }
                    if (showWhy) Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                        Scripts(frame.title, s.settings, big = false)
                        Scripts(frame.why, s.settings, big = false)
                    }
                }
                if (shown) { ScriptPicker(s); (first..r.last).forEach { SegmentText(env, clip, clip.segments[it], english = true) } }
            }
            4 -> {
                Text(tr("How did they sound?"), style = MaterialTheme.typography.headlineSmall)
                Quiet("Think of the voice, not of how hard it was. It helps the app choose better recordings for you.")
                SOUNDED.forEach { (v, l) -> OutlinedButton({ s.rate(clip.id, v); env.back() }, Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(tr(l)) } }
            }
            else -> {
                ScriptPicker(s)
                PlayBar(env, clip, label = "Read along") { plays++ }
                AskHere(env, clip)
                Quiet(if (s.settings.urduOnly || clip.file != null) "Tap a line to hear it again." else "Tap a line to hear it again and see its English.")
                if (clip.file != null) Quiet(if (clip.fromHindi) if (s.settings.roman) "The Urdu script and roman here were made by machine and can be wrong in places." else "The Urdu script here was made by machine and can be wrong in places."
                    else if (s.settings.roman) "The Devanagari and roman here were made by machine and can be wrong in places." else "The Devanagari here was made by machine and can be wrong in places.")
                Quiet("Tap any word to hear from there. Press and hold a word to keep it, or to hear other people say it.")
                clip.segments.forEachIndexed { i, seg ->
                    SegmentText(env, clip, seg, i in opened, onOpen = { if (i !in opened) opened.add(i) }) { if (i !in opened) opened.add(i); env.speaker.stop(); p.play(clip, seg.start, seg.end) }
                }
                BehindHere(env, clip, open)
                if (clip.private) {
                    val savedStory = env.privateLibrary.story(clip.id)
                    savedStory?.sketch?.let { sk ->
                        Panel {
                            Text(tr("Story sketch"), style = MaterialTheme.typography.titleMedium)
                            val playingMs = if (p.playing && p.on(clip)) (p.position * 1000f).toLong() else -1L
                            SketchCanvas(sketch = sk, interactive = false, playingMs = playingMs)
                            if (sk.byGuide && !s.settings.listenOnly) OutlinedButton({ p.stop(); open("${GuideStories.TELL}:${clip.id}") }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Now tell it yourself")) }
                        }
                    }
                    val book = env.book()
                    val draftSegs = remember(clip.id, clip.segments) {
                        clip.segments.map { StoryDraftSegment(it.start, it.end, it.line.ur, it.line.hi, it.line.ro, it.beats) }
                    }
                    val linked = remember(draftSegs, book) {
                        ScriptLink.analyze(draftSegs, book, env.content.common, env.aim.words)
                    }
                    if (linked.isNotEmpty()) Panel {
                        Text(tr("Words in this story"), style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            linked.take(24).forEach { w ->
                                val line = Line(w.ur, w.hi, w.ro, w.gloss)
                                AssistChip(
                                    onClick = { env.ask(Asked(line, line)) },
                                    label = {
                                        val shown = if (s.settings.showHi && s.settings.hindiFirst) w.hi else if (s.settings.showUr) w.ur else w.hi
                                        Text(if (w.isNew) "$shown ★" else shown)
                                    },
                                )
                            }
                        }
                    }
                    val clarifications = env.privateLibrary.story(clip.id)?.clarifications.orEmpty()
                    if (clarifications.isNotEmpty()) Panel {
                        Text(tr("Clarifying words (Word · Sentence · Word)"), style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            clarifications.forEach { clar ->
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
                                AssistChip(
                                    onClick = { env.speaker.stop(); p.play(clarClip) },
                                    label = { Text("● ${clar.word}") },
                                )
                            }
                        }
                    }
                    TextButton({ open("studio:edit:${clip.id}") }) { Text(tr("Clarify a word")) }
                    TextButton({ confirmDelete = true }) { Text(tr("Delete recording")) }
                } else {
                    if (clip.vocab.isNotEmpty()) Text(tr("Words to keep"), style = MaterialTheme.typography.titleMedium)
                    clip.vocab.forEach { WordCard(env, it) }
                    TextButton({ fault = true }) { Text(tr("Something's wrong with this one")) }
                }
            }
        }
    }
    if (fault && !clip.private) AlertDialog({ fault = false }, confirmButton = {}, dismissButton = { TextButton({ fault = false }) { Text(tr("Cancel")) } }, title = { Text(tr("What's wrong with it?")) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(tr("It will be hidden on this phone. You can bring it back at the end of the Library's first page."))
            FAULTS.forEach { (f, l) -> TextButton({ s.flag(clip.id, f); env.back() }) { Text(tr(l)) } }
        }
    })
    if (confirmDelete && clip.private) DeleteRecording(env, clip.id, { confirmDelete = false }) { env.back() }
}

/** Offers to play real people saying the least common word of [line] that someone in the recordings says. Shows nothing if no one does. */
@Composable fun RealPeople(env: Env, line: Line) {
    val clips = env.clipsBuiltIn + env.library
    val word by produceState<Line?>(null, line.ur, env.packs.loaded) {
        value = withContext(slowly) { Examples.key(line, clips, env.content.common)?.let { k -> Examples.spot(line.ur, k)?.let { Follow.cut(line, it) } } }
    }
    val set = env.settings
    word?.let { w -> TextButton({ env.ask(Asked(w, line)) }) {
        Text(tr("Hear “%s” from real people", w.one(set.roman, !(set.showUr && !set.showHi))))
    } }
}
