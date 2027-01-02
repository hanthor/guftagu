package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.random.Random

internal fun Env.next(g: InterviewGuide) = Events.next(g.id, store, privateLibrary.stories, storyRecorder.available)

@Composable fun EventsEntry(env: Env, open: (String) -> Unit) {
    val all = Events.all(env.content)
    if (all.isEmpty()) return
    val done = all.count { Events.key(it.id) in env.store.finished }
    Entry("How a day goes", null, if (done > 0) tr("Finished: %d of %d", done, all.size) else tr("Buying bread, catching a bus: told step by step by someone who does it"), done == all.size, Pic(env, "speaking")) { open(Events.PAGE) }
}

/** Every everyday event there is, by where it happens. What the pair is in the middle of leads, then what the learner has been through. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun EventsScreen(env: Env, open: (String) -> Unit) {
    val s = env.store
    val all = Events.all(env.content)
    var marking by rememberSaveable { mutableStateOf(false) }
    Page("How a day goes", env) {
        Quiet(if (marking) "Tap everything you've done yourself, here or anywhere else." else "Choose something you've done yourself. Then sit down with someone who speaks the language, and let them tell you how it goes.")
        OutlinedButton({ marking = !marking }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr(if (marking) "Back to the list" else "Mark what you've done yourself")) }
        EventArea.entries.forEach { area ->
            val here = all.filter { it.area == area }
            if (here.isEmpty()) return@forEach
            Text(tr(area.label), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            if (marking) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                here.forEach { g -> val lived = s.event(g.id).lived; FilterChip(lived, { s.event(g.id) { it.copy(lived = !lived) } }, { Text(env.gist(g.line)) }) }
            } else here.sortedBy { g -> s.event(g.id).let { if (it.done > 0 && Events.key(g.id) !in s.finished) 0 else if (it.lived) 1 else 2 } }.forEach { g ->
                val run = s.event(g.id); val next = env.next(g)
                Entry(env.gist(g.line), null, if (run.done > 0 && next != null) tr("Next: %s", tr(next.label)) else if (run.lived) tr("You've done this yourself") else "", Events.key(g.id) in s.finished) { open("interview:${g.id}") }
            }
        }
    }
}

@Composable fun FamiliarEntry(env: Env, open: (String) -> Unit) {
    val all = Familiar.all(env.content)
    if (all.isEmpty()) return
    val done = all.count { Events.key(it.id) in env.store.finished }
    Entry("Places and things we both know", null, if (done > 0) tr("Finished: %d of %d", done, all.size) else tr("Your street, the market, a lock and key: talked through by someone who knows them"), done == all.size, Pic(env, "lamp")) { open(Familiar.PAGE) }
}

/** Every place and thing there is, by where it's found. */
@Composable fun FamiliarScreen(env: Env, open: (String) -> Unit) {
    val s = env.store
    Page("Places and things we both know", env) {
        Quiet("Choose a place you've both been to, or something you can both hold. You know it already, so you'll follow more of what your guide says about it.")
        FamiliarSpot.entries.forEach { spot ->
            Text(tr(spot.label), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            Familiar.at(spot, env.content, s).forEach { g ->
                val run = s.event(g.id); val next = env.next(g)
                Entry(env.gist(g.line), null, if (run.done > 0 && next != null) tr("Next: %s", tr(Lists.step(g.list!!, next).label)) else if (run.lived) tr(Familiar.lived(g.list!!)) else "", Events.key(g.id) in s.finished, Pic(env, g.picture)) { open("interview:${g.id}") }
            }
        }
        Text(tr("Somewhere or something else"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        Quiet("Put a place or a thing of your own on your lists, and go through it in the same way.")
        listOf(ListKind.PLACES, ListKind.THINGS).forEach { k -> OutlinedButton({ open("${Lists.PAGE}:${k.wire}") }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr(k.hint)) } }
    }
}

/** One event and its six steps. A step opens once the one before it is done, and one that is done can be gone back to. */
@Composable fun EventScreen(env: Env, g: InterviewGuide, open: (String) -> Unit) {
    val s = env.store
    val run = s.event(g.id)
    val next = env.next(g)
    val there = env.privateLibrary.story(run.story) != null
    // A day together has to happen first.
    val before = g.list == ListKind.DAYS && !Shared.over(run)
    val go: (@Composable ColumnScope.() -> Unit)? = if (next == null) null else if (before) { { Primary("We've done it") { s.event(g.id) { it.copy(lived = true) } } } } else { { Primary(Lists.step(g.list ?: ListKind.EVENTS, next).label) { open("${Events.STEP}:${g.id}:${next.ordinal}") } } }
    Page(env.gist(g.line), env, bottom = go) {
        val kind = g.list ?: ListKind.EVENTS
        if (!Lists.plain(g.line)) Panel(color = MaterialTheme.colorScheme.primaryContainer) { Scripts(g.line, s.settings); Listen(env, g.line) }
        Lists.cards(s.ideas[g.id]).takeIf { it.isNotEmpty() }?.let { play -> OutlinedButton({ open("${RolePlay.KIND}:$play") }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Act it out with the cards first")) } }
        if (kind == ListKind.EVENTS) FilterChip(run.lived, { s.event(g.id) { it.copy(lived = !run.lived) } }, { Text(tr("I've done this myself")) })
        if (kind == ListKind.EVENTS && !run.lived) Quiet("It's much easier to follow when you've been through it. If you haven't yet, go and do it first, or choose another.")
        if (g.spot != null) {
            FilterChip(run.lived, { s.event(g.id) { it.copy(lived = !run.lived) } }, { Text(tr(Familiar.lived(kind))) })
            if (!run.lived) Quiet(Familiar.notYet(kind))
        }
        if (kind == ListKind.DAYS) SharedDay(env, g, before, open)
        EventStep.entries.filter { it >= kind.first }.forEach { st ->
            val over = st.ordinal < (next?.ordinal ?: EventStep.entries.size)
            // Without a recording there's nothing to go back to in the steps that work on it.
            val empty = !there && (st == EventStep.CLEAR || st == EventStep.WORDS)
            Panel(onClick = if (!before && (st == next || over && !empty)) ({ open("${Events.STEP}:${g.id}:${st.ordinal}") }) else null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${st.ordinal - kind.first.ordinal + if (kind == ListKind.DAYS) 2 else 1}", Modifier.padding(end = 16.dp), style = MaterialTheme.typography.titleLarge, color = if (st == next && !before) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(Modifier.weight(1f)) { val say = Lists.step(kind, st); Text(tr(say.label), style = MaterialTheme.typography.titleMedium); Quiet(say.sub) }
                    if (over && !empty) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(start = 12.dp).size(20.dp), MaterialTheme.colorScheme.secondary)
                }
            }
        }
        if (kind == ListKind.PLACES) OutlinedButton({ open("sketch:${Sketches.PLACE}") }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("Draw a map of it together")) }
        if (before) return@Page
        if (there && (next == null || next > EventStep.CLEAR)) Quiet("The recording is on your listening shelf now.")
        else Quiet("You can stop after any step and go on another day.")
    }
}

/** One step of an event. */
@Composable fun EventStepScreen(env: Env, g: InterviewGuide, step: EventStep, open: (String) -> Unit) {
    val s = env.store
    val next = env.next(g)
    val story = env.privateLibrary.story(s.event(g.id).story)
    // Only as far as they have got.
    val early = next != null && step > next || g.list == ListKind.DAYS && !Shared.over(s.event(g.id))
    val over: () -> Unit = { s.event(g.id) { it.copy(done = maxOf(it.done, step.ordinal + 1)) }; env.back() }
    when {
        early || story == null && (step == EventStep.CLEAR || step == EventStep.WORDS) -> EventScreen(env, g, open)
        step == EventStep.LIST -> ListSteps(env, g, over)
        step == EventStep.EXPAND -> FillIn(env, g, over)
        step == EventStep.RECORD -> RecordEvent(env, g)
        step == EventStep.CLEAR -> ClearUp(env, g, story!!, over = over)
        step == EventStep.WORDS -> EventWords(env, g, story!!, over)
        else -> TellScreen(env, null, open, Events.prompt(g))
    }
}

/** A line to say to the helper, or for them to read. */
@Composable internal fun Say(env: Env, line: Line) = Panel(color = MaterialTheme.colorScheme.primaryContainer) { Scripts(line, env.settings, big = false); Listen(env, line) }

/** One question at a time, so that the page stays short. */
@Composable internal fun OneOf(env: Env, questions: List<Line>, another: String = "Another question", aloud: Boolean = true) {
    var at by rememberSaveable { mutableIntStateOf(0) }
    val q = questions.getOrNull(at % questions.size.coerceAtLeast(1)) ?: return
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Scripts(q, env.settings, big = false); if (aloud) Listen(env, q)
        if (questions.size > 1) TextButton({ env.speaker.stop(); at++ }) { Text(tr(another)) }
    }
}

@Composable internal fun AddField(label: String, tag: String, most: Int = Events.LETTERS, add: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(text, { text = it.take(most) }, Modifier.weight(1f).testTag(tag), textStyle = freeText(), label = { Text(tr(label)) }, singleLine = true)
        FilledTonalIconButton({ add(text); text = "" }, enabled = text.isNotBlank()) { Icon(Icons.Filled.Add, tr("Add")) }
    }
}

@Composable private fun Cue(number: Int, text: String, remove: (() -> Unit)? = null) = Row(verticalAlignment = Alignment.CenterVertically) {
    Text("$number", Modifier.widthIn(min = 32.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Written(text, Modifier.weight(1f))
    if (remove != null) IconButton(remove) { Icon(Icons.Filled.Close, tr("Remove")) }
}

@Composable private fun ListSteps(env: Env, g: InterviewGuide, over: () -> Unit) {
    val s = env.store
    val cues = s.event(g.id).cues
    val kind = g.list ?: ListKind.EVENTS; val words = Lists.words(kind)
    Page(Lists.step(kind, EventStep.LIST).label, env, bottom = { Primary("That's the short version", enabled = cues.size >= Events.FEWEST, onClick = over) }) {
        Say(env, Events.ask(g))
        DayPictures(env, g)
        Quiet(words.put)
        cues.forEachIndexed { i, c -> Cue(i + 1, c) { s.event(g.id) { it.copy(cues = it.cues.filterIndexed { n, _ -> n != i }) } } }
        AddField(words.next, "cue") { t -> s.event(g.id) { it.copy(cues = Events.put(it.cues, it.cues.size, t)) } }
        if (cues.size < Events.FEWEST) Quiet(tr(words.fewest, Events.FEWEST))
    }
}

@Composable private fun FillIn(env: Env, g: InterviewGuide, over: () -> Unit) {
    val s = env.store
    val cues = s.event(g.id).cues
    val kind = g.list ?: ListKind.EVENTS; val words = Lists.words(kind)
    // Where the next one goes in.
    var at by rememberSaveable { mutableIntStateOf(cues.size) }
    Page(Lists.step(kind, EventStep.EXPAND).label, env, bottom = { Primary("Nothing is missing now", enabled = cues.size >= Events.FEWEST, onClick = over) }) {
        Quiet(words.gaps)
        // Beside the list on a tablet, where they stay in sight as it grows.
        Look(1f) { Doing(env, g); DayPictures(env, g, ask = false); OneOf(env, (if (env.photos.of(g.id).isEmpty()) emptyList() else Shared.asks) + Lists.between(g)) }
        for (i in 0..cues.size) {
            if (cues.size < Events.MOST) {
                if (at.coerceAtMost(cues.size) == i) key("add") { AddField(words.missing, "cue") { t -> s.event(g.id) { it.copy(cues = Events.put(it.cues, i, t)) }; at = i + 1 } }
                else TextButton({ at = i }, Modifier.testTag("add_$i")) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr(words.here)) }
            }
            cues.getOrNull(i)?.let { c -> Cue(i + 1, c) { s.event(g.id) { it.copy(cues = it.cues.filterIndexed { n, _ -> n != i }) }; if (at > i) at-- } }
        }
    }
}

/** Things to do with what the pair is holding, one at a time. Either of them may say it, and the other does it. */
@Composable private fun Doing(env: Env, g: InterviewGuide) {
    if (g.kind != InterviewKind.THING) return
    Text(tr("One of you says it, the other does it"), style = MaterialTheme.typography.titleMedium)
    // The phone would talk over what is being recorded.
    OneOf(env, g.probes, "Something else to do", aloud = !env.storyRecorder.recording)
}

private fun hex() = List(6) { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")

@Composable private fun RecordEvent(env: Env, g: InterviewGuide) {
    val s = env.store
    RecordHelper(env, EventStep.RECORD.label, if (env.settings.showUr && !env.settings.hindiFirst) g.line.ur else g.line.hi, Lists.whole(g.list ?: ListKind.EVENTS),
        Lists.words(g.list ?: ListKind.EVENTS).record,
        s.event(g.id).cues, { s.event(g.id) { it.copy(done = maxOf(it.done, EventStep.TELL.ordinal)) }; env.back() }, more = { Doing(env, g) }, photos = if (Shared.day(g)) env.photos.of(g.id) else emptyList()) { kept ->
        // A new recording has to be cleared up from the start.
        s.event(g.id) { it.copy(story = kept.id, done = EventStep.RECORD.ordinal + 1) }; env.back()
    }
}

/** A helper tells something from beginning to end, and it is kept as [title] on this phone. [ask] is what to say to them, [cues] are the steps they go through, if any. [without] is for a phone that can't record. [more] is shown below that, while recording too. With [photos] of it, they go from one to the next instead, and the recording knows when. [mark] puts anything else on it before it is kept. [who] is the one telling it, if that is known already. */
@Composable internal fun RecordHelper(env: Env, page: String, title: String, ask: Line, how: String, cues: List<String>, without: () -> Unit, more: @Composable () -> Unit = {}, photos: List<String> = emptyList(), mark: (PrivateStory) -> PrivateStory = { it }, who: String? = null, keep: (PrivateStory) -> Unit) {
    val lib = env.privateLibrary
    val recorder = env.storyRecorder
    var staged by remember { mutableStateOf<AudioImport?>(null) }
    // When each step after the first began, in seconds.
    val starts = remember { mutableStateListOf<Float>() }
    var speaker by rememberSaveable { mutableStateOf(who ?: lib.profile.alias) }
    var problem by remember { mutableStateOf<String?>(null) }
    val script = if (env.settings.showUr && !env.settings.hindiFirst) "ur" else "hi"
    env.phone.StayAwake(recorder.recording)
    DisposableEffect(Unit) { onDispose { env.clips.stop(); if (recorder.recording) recorder.cancel() } }
    fun story(a: AudioImport) = PrivateStory(PrivateStory.newId(now(), hex()), title, speaker.trim().ifEmpty { "Guide" }, StorySource.NURTURER, a.stagedPath, a.ext, a.seconds.coerceAtLeast(1f), now(), script, Events.pieces(starts, a.seconds), photos = Shared.shown(photos, starts))
    val preview = remember(staged) { staged?.let { story(it).toClip() } }

    Page(page, env, bottom = {
        val a = staged
        when {
            !recorder.available -> Primary("Go on without a recording") { without() }
            recorder.recording -> {
                if (starts.size < (if (photos.isEmpty()) cues else photos).lastIndex) OutlinedButton({ starts += recorder.elapsedSeconds }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr(if (photos.isEmpty()) "Next step" else "Next photo")) }
                Primary("Stop recording", Icons.Filled.Stop) { recorder.stop { r -> r.onSuccess { staged = it; problem = null }.onFailure { problem = "Nothing was recorded. Try again, and check that no other app is using the microphone." } } }
            }
            else -> {
                if (a != null) Primary("Keep this recording") { keep(lib.saveStory(mark(story(a)))) }
                val again = { env.withMic { env.clips.stop(); env.speaker.stop(); starts.clear(); staged = null; problem = null; recorder.start { problem = "Nothing was recorded. Try again, and check that no other app is using the microphone." } } }
                if (a == null) Primary("Start recording", Icons.Filled.FiberManualRecord, onClick = again)
                else OutlinedButton(again, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Record again")) }
            }
        }
    }) {
        if (!recorder.available) Quiet("Recording isn't available on this device.")
        if (recorder.recording) {
            Text(tr("Recording…") + " " + clock(recorder.elapsedSeconds), style = MaterialTheme.typography.titleLarge)
            if (photos.size > 1) Quiet("Tap Next photo when your guide goes on to it. Then the photos can follow their voice.")
            else if (photos.isEmpty() && cues.size > 1) Quiet("Tap Next step as your guide goes on to it. Then you can listen a piece at a time.")
        } else {
            Say(env, ask)
            Quiet(how)
        }
        problem?.let { Quiet(it) }
        if (photos.isNotEmpty() && (recorder.recording || staged == null)) Look(1f) {
            val n = if (recorder.recording) starts.size else 0
            MarkedPage(env, photos[n], emptyList(), tr("Photo %d", n + 1))
            if (photos.size > 1) Text(tr("Photo %d of %d", n + 1, photos.size), style = MaterialTheme.typography.titleMedium)
        }
        if (preview != null && !recorder.recording) {
            PlayBar(env, preview)
            OutlinedTextField(speaker, { speaker = it.take(40) }, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("Who is speaking?")) }, singleLine = true)
        }
        more()
        cues.forEachIndexed { i, c ->
            if (recorder.recording && photos.isEmpty() && i == starts.size) Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Cue(i + 1, c) } else Cue(i + 1, c)
        }
        Quiet("The recording stays on this phone until you delete it.")
    }
}

/** Listening to [story] a piece at a time and putting down new words. [how] and [ask] say what to listen for. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun ClearUp(env: Env, g: InterviewGuide, story: PrivateStory, how: String = "Listen right through first. Then go piece by piece with your guide, and stop wherever something isn't clear.", ask: List<Line> = Events.UNCLEAR, over: () -> Unit) {
    val s = env.store
    val run = s.event(g.id)
    var pace by rememberSaveable(g.id) { mutableIntStateOf(run.clearPace) }
    val clip = remember(story) { story.toClip() }
    DisposableEffect(Unit) { onDispose { env.clips.stop() } }
    Page(EventStep.CLEAR.label, env, bottom = { Primary("It's all clear now") {
        if (g.list == ListKind.PLOTS && pace != run.clearPace) s.event(g.id) { it.copy(clearPace = pace) }
        s.finish(Shelf.key(clip)); over()
    } }) {
        Quiet(how)
        Panel { Text(tr("The whole recording"), style = MaterialTheme.typography.titleMedium); PlayBar(env, clip, alone = false) }
        OneOf(env, ask)
        // The cues say what a piece is about only if there is one for each.
        val named = story.photos.isEmpty() && run.cues.size == clip.segments.size
        val shown = Shared.still(story.photos, env.photos.of(g.id))
        if (clip.segments.size > 1) clip.segments.forEachIndexed { i, seg -> Panel {
            Shared.of(shown, seg.start)?.let { Photo(env, it, Modifier.fillMaxWidth().widthIn(max = 420.dp).aspectRatio(1.5f).clip(RoundedCornerShape(14.dp)), tr("Photo %d", i + 1)) }
            if (named) Cue(i + 1, run.cues[i]) else Text(tr("Part %d of %d", i + 1, clip.segments.size), style = MaterialTheme.typography.titleMedium)
            PlayBar(env, clip, seg.start, seg.end, alone = false)
        } }
        if (g.list == ListKind.PLOTS) Panel {
            Text(tr("How long did clearing up take?"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(pace == Events.CLEAR_UNDER_30, { pace = if (pace == Events.CLEAR_UNDER_30) 0 else Events.CLEAR_UNDER_30 }, { Text(tr("Under thirty minutes")) })
                FilterChip(pace == Events.CLEAR_OVER_30, { pace = if (pace == Events.CLEAR_OVER_30) 0 else Events.CLEAR_OVER_30 }, { Text(tr("More than thirty minutes")) })
            }
        }
        Text(tr("New words"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        Quiet("Put down the ones you want to keep. Your guide explains them in the next step.")
        run.words.forEachIndexed { i, w -> Cue(i + 1, w) { s.event(g.id) { it.copy(words = it.words - w) } } }
        if (run.words.size < Events.WORDS) AddField("A new word", "word") { t -> s.event(g.id) { it.copy(words = Events.word(it.words, t)) } }
    }
}

@Composable internal fun EventWords(env: Env, g: InterviewGuide, story: PrivateStory, over: () -> Unit) {
    val s = env.store
    val lib = env.privateLibrary
    val recorder = env.storyRecorder
    val words = s.event(g.id).words
    // The word being explained now.
    var saying by remember { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) { onDispose { env.clips.stop(); if (recorder.recording) recorder.cancel() } }
    fun keep(word: String, a: AudioImport) {
        // As it is by now, not as it was when the recording began.
        val st = lib.story(story.id) ?: return
        lib.saveStory(st.copy(clarifications = st.clarifications.filter { it.word != word } + WordClarification("wsw_${now()}_${hex()}", word, audioFile = a.stagedPath, audioExt = a.ext, seconds = a.seconds.coerceAtLeast(1f))))
    }
    Page(EventStep.WORDS.label, env, bottom = { Primary("That's all of them", enabled = !recorder.recording, onClick = over) }) {
        if (words.isEmpty()) Quiet("No new words this time. If one comes to mind, add it here.")
        else { Say(env, Events.EXPLAIN); Quiet("Record a short explanation of each. They will come up on your listening shelf.") }
        problem?.let { Quiet(it) }
        words.forEachIndexed { i, w ->
            val said = story.clarifications.find { it.word == w }
            Panel(color = if (saying == w) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
                Cue(i + 1, w)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (saying == w) Button({ recorder.stop { r -> saying = null; r.onSuccess { keep(w, it); problem = null }.onFailure { problem = "Nothing was recorded. Try again, and check that no other app is using the microphone." } } }) {
                        Icon(Icons.Filled.Stop, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Stop recording"))
                    } else OutlinedButton({ env.withMic { env.clips.stop(); env.speaker.stop(); problem = null; saying = w; if (!recorder.start { saying = null; problem = "Nothing was recorded. Try again, and check that no other app is using the microphone." }) saying = null } }, enabled = recorder.available && !recorder.recording) {
                        Icon(Icons.Filled.FiberManualRecord, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr(if (said == null) "Record the explanation" else "Record again"))
                    }
                    if (said != null && saying != w) {
                        val clip = remember(said) { PrivateStory("clar_${said.id}", said.word, "", StorySource.NURTURER, said.audioFile, said.audioExt, said.seconds.coerceAtLeast(1f), segments = emptyList()).toClip() }
                        FilledTonalIconButton({ env.speaker.stop(); env.clips.play(clip) }) { Icon(Icons.Filled.PlayArrow, tr("Play")) }
                    }
                }
            }
        }
        if (words.size < Events.WORDS && !recorder.recording) AddField("A new word", "word") { t -> s.event(g.id) { it.copy(words = Events.word(it.words, t)) } }
    }
}
