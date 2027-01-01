package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

private val Env.holdsClip: (String) -> Boolean get() = { clip(it) != null }
/** Where [w] stands, for a list. */
@Composable private fun standing(env: Env, w: Worked) = if (w.over) tr("Finished") else listOfNotNull(
    if (w.long && w.step.parted) tr("Part %d of %d", w.part + 1, w.parts) else null, tr("Step %d of %d", w.step.n, TenStep.entries.size), if (TenSteps.rests(w, env.store.day())) tr("More tomorrow") else null).joinToString(" · ")

/** The way in, and to a recording that waits to be gone on with. */
@Composable internal fun TenStepsEntry(env: Env, open: (String) -> Unit) {
    val now = TenSteps.going(env.store, env.holdsClip).firstOrNull()
    Entry(TenSteps.TITLE, null, if (now != null) called(env.clip(now.id)!!) + " · " + standing(env, now) else tr(TenSteps.SUB), false, Pic(env, "voices")) { open(TenSteps.PAGE) }
}

/** Today's reminder of a recording that was left on another day. */
@Composable internal fun TenStepsCard(env: Env, open: (String) -> Unit) {
    val w = TenSteps.waiting(env.store, env.holdsClip) ?: return
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr("Go on with this recording"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Written(called(env.clip(w.id)!!)); Quiet(standing(env, w))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ open(TenSteps.key(w.id)) }) { Text(tr("Open it")) }
            TextButton({ env.store.pass(TenSteps.key(w.id)) }) { Text(tr("Not now")) }
        }
    }
}

/** From a recording to its ten steps. */
@Composable internal fun InTenSteps(env: Env, clip: Clip, open: (String) -> Unit) {
    val w = env.store.worked[clip.id]?.takeIf { !it.over }
    if (w == null && (if (clip.private) env.privateLibrary.story(clip.id)?.let(TenSteps::fits) != true else clip.seconds < TenSteps.LEAST || env.settings.effectivePhase < 4)) return
    OutlinedButton({ env.clips.stop(); TenSteps.begin(clip.id, clip.seconds, env.store); open(TenSteps.key(clip.id)) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr(if (w == null) "Take it in ten steps" else "Go on with the ten steps")) }
}

/** The first of the ten steps: the recordings being gone through, and those to choose from. */
@Composable fun TenStepsScreen(env: Env, open: (String) -> Unit) {
    val s = env.store
    val going = TenSteps.going(s, env.holdsClip); val done = TenSteps.done(s, env.holdsClip)
    val apart = env.sights.stories()
    val own = env.privateLibrary.stories.filter { TenSteps.fits(it) && it.id !in s.worked && it.id !in apart }.sortedByDescending { it.createdAt }
    val aim = env.aim; val library = env.library; val hardness = listOf(Fit.RIGHT, Fit.STRETCH, Fit.EASY, Fit.HARD)
    // Settled on opening, so that nothing moves under the learner.
    val offers = remember(library, s.worked.size) { TenSteps.offers(env.clipsBuiltIn + library, s) { hardness.indexOf(aim.fit(it)) } }
    var all by rememberSaveable { mutableStateOf(false) }
    @Composable fun heading(text: String) = Text(tr(text), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    @Composable fun offer(c: Clip) = Entry(called(c), null, listOf(clock(c.seconds), who(c)).joinToString(" · "), false) { TenSteps.begin(c.id, c.seconds, s); open(TenSteps.key(c.id)) }
    Page(TenSteps.TITLE, env, feedback = null) {
        Text(tr("Recordings of people talking to each other are hard at first. Ten small steps take you from a first hearing to telling it back. A long one is spread over several days."), style = MaterialTheme.typography.bodyLarge)
        if (going.isNotEmpty()) { heading("Go on with"); going.forEach { w -> env.clip(w.id)?.let { c -> Entry(called(c), null, standing(env, w), false) { open(TenSteps.key(w.id)) } } } }
        heading(TenStep.CHOOSE.label)
        val help = TenSteps.help(TenStep.CHOOSE, s.settings.alone)
        help.todo.forEach { Quiet(env.gist(it)) }
        if (env.gathers) { help.say.forEach { Say(env, it) }; Entry("Recordings and stories", null, tr("Record someone you know, or bring in what you have"), false, Pic(env, "friends")) { open(RECORDINGS) } }
        if (own.isNotEmpty()) { Text(tr("Your own recordings"), style = MaterialTheme.typography.titleMedium); own.take(if (all) own.size else FEW).forEach { offer(it.toClip()) } }
        if (offers.isNotEmpty()) { Text(tr("From the library"), style = MaterialTheme.typography.titleMedium); offers.take(if (all) MANY else FEW).forEach { offer(it) } }
        if (!all && (own.size > FEW || offers.size > FEW)) OutlinedButton({ all = true }, Modifier.fillMaxWidth()) { Text(tr("Show more")) }
        if (done.isNotEmpty()) { heading("Finished"); done.forEach { w -> env.clip(w.id)?.let { c -> Entry(called(c), null, clock(c.seconds), true) { open(TenSteps.key(w.id)) } } } }
    }
}
private const val FEW = 5
private const val MANY = 30

/** One recording, at the step it has reached. Whatever is done is kept at once, so that it can be left anywhere. */
@Composable fun TenStepScreen(env: Env, id: String, open: (String) -> Unit) {
    val s = env.store; val w = s.worked[id]; val clip = env.clip(id)
    if (w == null) { LaunchedEffect(Unit) { env.back() }; return }
    if (clip == null) { Page(TenSteps.TITLE, env, feedback = null) { Quiet("This recording isn't on this phone any more."); Forget(env, id) }; return }
    val step = w.step; val rests = TenSteps.rests(w, s.day())
    /** Someone who doesn't wait for tomorrow. */
    var on by rememberSaveable(w.part, step) { mutableStateOf(false) }
    var heard by rememberSaveable(step) { mutableStateOf(false) }
    val cuts = remember(clip.seconds, w.parts, clip.segments) { TenSteps.cuts(clip.seconds, w.parts, clip.segments) }
    val n = w.part.coerceAtMost(w.parts - 1); val part = if (step.parted) cuts[n] else 0f to clip.seconds
    DisposableEffect(step, n) { onDispose { env.clips.stop(); env.speaker.stop() } }
    CountTime(s, step to n, 1800)
    fun change(f: (Worked) -> Worked) { s.worked[id]?.let { s.work(f(it)) } }
    fun next() { env.clips.stop(); env.speaker.stop(); TenSteps.next(id, s) }
    val speaks = !s.settings.listenOnly
    val pause = rests && !on
    Page(called(clip), env, (w.reach.coerceAtMost(w.parts * 10 + 9) + 1f) / (w.parts * 10 + 10), feedback = null, bottom = {
        if (w.over) Primary("Close", onClick = env.back)
        else if (pause) { Primary("Finish", onClick = env.back); TextButton({ on = true }, Modifier.fillMaxWidth()) { Text(tr("Go on now")) } }
        else Primary(if (step == TenStep.TELL) "Finish" else "Next step", enabled = step != TenStep.LISTEN || heard || env.clips.failed) { next() }
    }) {
        if (w.over) { Over(env, w, clip, open); TextButton({ TenSteps.back(id, s) }, contentPadding = PaddingValues(0.dp)) { Text(tr("Step before")) }; Forget(env, id); return@Page }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Step %d of %d", step.n, TenStep.entries.size) + if (w.long && step.parted) " · " + tr("Part %d of %d", n + 1, w.parts) else "", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (step > TenStep.LISTEN) TextButton({ env.clips.stop(); TenSteps.back(id, s) }) { Text(tr("Step before")) }
        }
        if (pause) {
            Text(tr(if (step == TenStep.ASK) "You've been through all of it" else if (w.part == 0) "You've heard all of it" else "That part is done"), style = MaterialTheme.typography.titleLarge)
            Text(tr(if (step == TenStep.ASK) "Tomorrow you tell it back." else if (w.part == 0) "Tomorrow you go through the first part of it, bit by bit." else "The next part is for tomorrow. Tonight, hear this one again."), style = MaterialTheme.typography.bodyLarge)
            if (w.part > 0) { val last = cuts[w.part - 1]; Panel { PlayBar(env, clip, last.first, last.second) } } else Panel { PlayBar(env, clip) }
            return@Page
        }
        Text(tr(step.label), style = MaterialTheme.typography.titleLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!w.alone, { change { it.copy(alone = false) } }, { Text(tr("With my guide")) }); FilterChip(w.alone, { change { it.copy(alone = true) } }, { Text(tr("On my own")) })
        }
        val help = TenSteps.help(step, w.alone)
        help.todo.forEach { Text(env.gist(it), style = MaterialTheme.typography.bodyLarge) }
        @Composable fun marking(label: String, hint: String, more: @Composable (Moment) -> Unit) {
            Player(env, clip, label, part = part, onEnd = {}) { at -> change { TenSteps.mark(it, step, at) } }
            TenSteps.here(w, step, part, n == w.parts - 1).forEach { m -> Spot(env, clip, m, { c -> change { TenSteps.change(it, step, c) } }) { more(m); IconButton({ change { TenSteps.drop(it, step, m.n) } }) { Icon(Icons.Filled.Close, tr("Delete")) } } }
            Words(hint) { t -> change { TenSteps.mark(it, step, note = t) } }
        }
        @Composable fun tick(m: Moment, label: String) = FilterChip(m.done, { change { TenSteps.change(it, step, m.copy(done = !m.done)) } }, { Text(tr(label)) })
        when (step) {
            TenStep.CHOOSE, TenStep.LISTEN -> {
                Look(1.6f) { Panel { PlayBar(env, clip, slower = false) { heard = true } } }
                if (!heard) TextButton({ heard = true }) { Text(tr("I've heard it")) }
            }
            TenStep.SAY -> {
                if (speaks) Aloud(env, TenSteps.first(id), "Record what you say", open)
                Note(w.sum, "What did you understand?", "steps-sum") { v -> change { it.copy(sum = v) } }
            }
            TenStep.ANSWER -> {
                if (w.sum.isNotBlank()) Panel { Quiet("What you understood at first"); Text(w.sum, style = freeText()) }
                Own(env, TenSteps.first(id), "What you said at first", open)
                Panel { Text(tr("The recording"), style = MaterialTheme.typography.titleMedium); PlayBar(env, clip) }
                if (w.alone) Note(w.found, "What looks different to you now?", "steps-found") { v -> change { it.copy(found = v) } }
                else Answer(env, w, open)
                Read(env, clip, part, !w.alone)
            }
            TenStep.CLEAR -> {
                if (w.part > 0) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(tr("First, the part before this"), style = MaterialTheme.typography.titleMedium)
                    Text(env.gist(TenSteps.PART_ASK), style = MaterialTheme.typography.bodyLarge)
                    if (speaks) Aloud(env, TenSteps.round(w), "Record what you say", open)
                }
                marking("Not clear here", "Something that wasn't clear") { m -> tick(m, "Clear now") }
                Read(env, clip, part, !w.alone)
            }
            TenStep.WORDS -> {
                marking("A new word", "A new word or saying") { m -> tick(m, "I have it") }
                if (!w.alone && clip.private && env.storyRecorder.available) OutlinedButton({ env.clips.stop(); open("studio:edit:$id") }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Record the talk about a word")) }
                OutlinedButton({ env.clips.stop(); open("look") }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Look up a word")) }
                Read(env, clip, part, false, keep = true)
            }
            TenStep.NOTICE -> marking("I don't know about this", "Something you didn't know about") {}
            TenStep.EXPAND -> {
                val here = TenSteps.here(w, step, part, n == w.parts - 1)
                if (here.isEmpty()) Quiet("You marked nothing here, so there's nothing to look into. Go on, or go back a step and listen once more.")
                here.forEach { m -> Spot(env, clip, m, { c -> change { TenSteps.change(it, step, c) } }) { tick(m, "I know now") } }
                if (here.any { !it.done }) Quiet(tr("Still open: %d. They can wait until you meet someone who knows.", here.count { !it.done }))
            }
            // The people in it, and why they say what they say.
            TenStep.ASK -> { Entry(BEHIND, null, tr("Who they are, why they say it like that, and what you'd have done"), Behind.key(id) in s.finished, Pic(env, "voices")) { env.clips.stop(); open(Behind.key(id)) }
                TenSteps.open(w).let { if (it > 0) Quiet(tr("Still open: %d. They can wait until you meet someone who knows.", it)) } }
            TenStep.TELL -> {
                if (speaks) Aloud(env, TenSteps.end(id), "Record your telling", open)
                Own(env, TenSteps.first(id), "What you said at first", open)
                Panel { Text(tr("The recording"), style = MaterialTheme.typography.titleMedium); PlayBar(env, clip) }
            }
        }
        if (help.say.isNotEmpty()) { Text(tr("You could say"), style = MaterialTheme.typography.titleMedium); OneOf(env, help.say.map(env::mine), "Another sentence") }
        if (!w.alone && step in TenStep.CLEAR..TenStep.ASK) TalkAbout(env, id, open)
        Quiet("What you put down stays with your progress on this phone and in your backups. Leave out names and anything private.")
        Forget(env, id)
    }
}

/** All ten steps behind them: both tellings, and what is still open. */
@Composable private fun ColumnScope.Over(env: Env, w: Worked, clip: Clip, open: (String) -> Unit) {
    Text(tr("You went all the way through it"), style = MaterialTheme.typography.titleLarge)
    Quiet("Hear it again now and then. Each time a little more of it is easy.")
    Panel { Text(tr("The recording"), style = MaterialTheme.typography.titleMedium); PlayBar(env, clip) }
    Own(env, TenSteps.first(w.id), "What you said at first", open); Own(env, TenSteps.end(w.id), "What you said at the end", open)
    Reply(env, w)
    val open = w.life.filter { !it.done }
    if (open.isNotEmpty()) { Text(tr("To ask someone who knows"), style = MaterialTheme.typography.titleMedium); open.forEach { m -> if (m.note.isNotBlank()) Written(m.note) else Quiet(tr("Something they said at %s", clock(m.at))) } }
}

/** Says it aloud and is recorded, or opens what was said. */
@Composable private fun Aloud(env: Env, round: String, label: String, open: (String) -> Unit) {
    Button({ env.clips.stop(); open("${TenSteps.SPEAK}:$round") }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Icon(Icons.Filled.Mic, null); Spacer(Modifier.width(8.dp)); Text(tr(label)) }
    Own(env, round, "What you said", open)
}
@Composable private fun Own(env: Env, round: String, label: String, open: (String) -> Unit) {
    TenSteps.last(env.store.told.values, round)?.let { t -> Panel { Text(tr(label), style = MaterialTheme.typography.titleMedium); Mine(env, t); TextButton({ env.clips.stop(); open("told:${t.id}") }, contentPadding = PaddingValues(0.dp)) { Text(tr("Listen back")) } } }
}
@Composable private fun Note(text: String, label: String, tag: String, keep: (String) -> Unit) {
    var words by rememberSaveable { mutableStateOf(text) }
    OutlinedTextField(words, { words = it.take(Meeting.LETTERS); keep(words) }, Modifier.fillMaxWidth().testTag(tag), textStyle = freeText(), label = { Text(tr(label)) }, minLines = 3)
}
/** The guide's answer to what the learner understood, once it's here. */
@Composable private fun Reply(env: Env, w: Worked) { env.privateLibrary.story(w.answer)?.let { st -> Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Text(tr("What your guide said"), style = MaterialTheme.typography.titleMedium); PlayBar(env, remember(st) { st.toClip() }) } } }
@Composable private fun Answer(env: Env, w: Worked, open: (String) -> Unit) {
    Reply(env, w)
    if (env.storyRecorder.available) OutlinedButton({ env.clips.stop(); open("${TenSteps.REPLY}:${w.id}") }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr(if (env.privateLibrary.story(w.answer) == null) "Record your guide's answer" else "Record again")) }
}
/** What is said in [part], where somebody wrote it down. It is the last thing to look at, and with a guide there the [later] choice. */
@Composable private fun Read(env: Env, clip: Clip, part: Pair<Float, Float>, later: Boolean, keep: Boolean = false) {
    val lines = clip.segments.filter { (it.line.ur + it.line.hi + it.line.ro).isNotBlank() && it.start < part.second && it.end > part.first }
    if (lines.isEmpty()) return
    var shown by rememberSaveable(part.first) { mutableStateOf(false) }
    if (later && !shown) Quiet("Ask your guide first. The words are here if you need them.")
    OutlinedButton({ shown = !shown }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr(if (shown) "Hide the words" else "Show me the words")) }
    if (!shown) return
    if (keep) Quiet("Tap any word to hear from there. Press and hold a word to keep it, or to hear other people say it.")
    ScriptPicker(env.store); lines.forEach { seg -> SegmentText(env, clip, seg, english = true) { env.speaker.stop(); env.clips.play(clip, seg.start, seg.end) } }
}
@Composable private fun Forget(env: Env, id: String) {
    var sure by remember { mutableStateOf(false) }
    TextButton({ if (sure) { env.clips.stop(); env.back(); env.store.unwork(id) } else sure = true }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (sure) "Tap again to remove them. The recording stays." else "Remove these steps")) }
}

/** The guide says in easy words what is in the recording, and what the learner got right. It is kept as a talk about that recording. */
@Composable fun TenStepsReply(env: Env, id: String) {
    val clip = env.clip(id); val w = env.store.worked[id]
    if (clip == null || w == null) { LaunchedEffect(Unit) { env.back() }; return }
    RecordHelper(env, TenStep.ANSWER.label, tr("Talk: %s", called(clip)).take(80), TenSteps.REPLY_ASK, "Play it to them first, and tell them what you understood. Then record what they say.", emptyList(), env.back,
        more = { if (!env.storyRecorder.recording) Panel { Text(tr("The recording"), style = MaterialTheme.typography.titleMedium); PlayBar(env, clip) } },
        mark = { it.copy(discussion = Discussion(id)) }) { st -> env.store.worked[id]?.let { env.store.work(it.copy(answer = st.id)) }; env.back() }
}
