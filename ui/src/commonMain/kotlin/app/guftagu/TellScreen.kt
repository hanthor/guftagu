package app.guftagu

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private fun Env.asked(id: String?) = content.prompts.find { it.id == id } ?: Life.STORIES.find { it.id == id } ?: LookBack.ASK.takeIf { it.id == id } ?: content.real.prompts.find { it.id == id } ?: Telling.PROMPTS.find { it.id == id }
    ?: Events.of(id.orEmpty())?.let { e -> Lists.guide(e, store, content) }?.let(Events::prompt) ?: Retellings.asked(id) ?: GuideStories.asked(id) ?: TenSteps.asked(id) ?: Tales.asked(id.orEmpty(), store, content) ?: Weeks.asked(id, store, content)
internal fun Env.about(t: Telling?) = you(asked(t?.round)?.line ?: (content.topics.getOrNull(t?.topic ?: -1) ?: Telling.DAY).line)
/** "Mon · 1:20" for the past week, and how long ago for older ones. */
@Composable internal fun whenSaid(env: Env, t: Telling): String {
    val ago = env.store.day() - t.day
    val day = if (ago == 0L) tr("Today") else if (ago < 7) tr(weekday(t.day)) else tr("%d days ago", ago)
    return day + " · " + clock(t.seconds)
}
/** The learner's recording as a clip, so that the same player can play it. */
internal fun Env.clip(t: Telling) = Clip("mine-${t.id}", 0, "", "", "", t.seconds, emptyList(), emptyList(), emptyList(), emptyList(), file = voiceNote.path(t.file))

@Composable internal fun Mine(env: Env, t: Telling) =
    if (env.voiceNote.has(t.file)) PlayBar(env, remember(t.id, t.seconds) { env.clip(t) }) else Quiet("This recording isn't on the phone any more.")

/** The card for this in the Library, with what has been recorded so far. */
@Composable fun TellCard(env: Env, open: (String) -> Unit) {
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr("Tell me about your day"), style = MaterialTheme.typography.titleLarge)
        Text(tr("Talk for a minute or two, listen back, and get help from any AI assistant if you like."), style = MaterialTheme.typography.bodyMedium)
        Button({ open("tell") }) { Text(tr("Start talking")) }
        if (env.store.told.isNotEmpty()) TextButton({ open("tellings") }, contentPadding = PaddingValues(0.dp)) { Text(tr("Recordings of you")) }
    }
}

/** Talking against no clock but one's own. [again] is an earlier telling to repeat, and [round] a question to answer that others have, with the [words] they used. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun TellScreen(env: Env, again: Telling?, open: (String) -> Unit, round: Prompt? = env.asked(again?.round), words: List<Line> = emptyList()) {
    val s = env.store
    val v = env.voiceNote
    // A picture story keeps its pictures in sight.
    val pages = remember(round) { Retellings.pages(round?.id).ifEmpty { Events.of(round?.id.orEmpty())?.let(env.photos::of).orEmpty() } }
    // And so does a story that the guide drew.
    val drawn = remember(round) { GuideStories.of(round?.id, env.privateLibrary.stories)?.sketch }; val back = pages.isNotEmpty() || GuideStories.holds(round?.id.orEmpty())
    val topic = round?.let { Topic(it.line, if (back) Retellings.HELPERS else ANSWER) } ?: env.content.topics.getOrNull(again?.topic ?: -1) ?: Telling.DAY
    val line = env.you(topic.line)
    val most = remember(round) { Tales.most(round?.id.orEmpty(), s) }; val long = most > Telling.MOST
    // What holds such talk together, for one of the longer subjects.
    val ways = if (long) Tales.ways(s.tales[round!!.id.split('-')[1]]!!.kind) else emptyList()
    var since by remember { mutableLongStateOf(0L) }
    var seconds by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val running = since > 0
    val meant = remember { again?.let { Sentences.meant(s.told.values, it) } }
    CountTime(s, running, 300)
    env.phone.StayAwake(running)
    DisposableEffect(Unit) { onDispose { v.stop() } }
    LaunchedEffect(Unit) { if (round == null) env.teach("tell"); if (env.teaching) env.speaker.say(line, after = true) }
    fun stop() {
        val took = (now() - since) / 1000f; since = 0
        v.stopRecording()
        val id = (s.told.keys.maxOrNull() ?: 0) + 1
        val t = Telling(id, s.day(), took.coerceIn(1f, most.toFloat()), again?.topic ?: -1, first = again?.let { if (it.first > 0) it.first else it.id } ?: 0, round = round?.id ?: "")
        if (!v.keep(TELL, t.file)) { failed = true; return }
        s.tell(t); s.finish("tell"); env.back(); open("told:$id")
    }
    // Another app may take over the screen, which ends the recording but doesn't lose it.
    if (running) LaunchedEffect(Unit) { while (v.recording && seconds < most) { delay(200); seconds = ((now() - since) / 1000).toInt() }; stop() }
    Page(if (round in Life.STORIES) "Three stories from your life" else if (back) "Now tell it yourself" else if (round != null) "Now you" else if (topic === Telling.DAY) "Tell me about your day" else "Speak at length", env, bottom = {
        if (running) Primary("I've finished", Icons.Filled.Stop) { stop() }
        else Primary("Start talking", Icons.Filled.Mic) { env.withMic { env.speaker.stop(); v.delete(TELL); failed = !v.record(TELL); if (!failed) { seconds = 0; since = now() } } }
    }) {
        // While they talk, the clock stays in sight on a small screen.
        if (!running) Panel { Scripts(line, s.settings); Listen(env, line) }
        Text(clock(seconds.toFloat()), Modifier.fillMaxWidth(), fontSize = 64.sp, lineHeight = 72.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontFamily = Mukta,
            color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        if (failed) Quiet("Nothing was recorded. Try again, and check that no other app is using the microphone.")
        if (running) Panel { Scripts(line, s.settings, big = false) }
        if (pages.isNotEmpty()) StoryPages(env, pages)
        if (drawn != null) { Look(4f / 3) { SketchCanvas(drawn, interactive = false) }; Quiet("It happened to your guide, so say “they”, not “I”.") }
        Quiet(if (back && again == null) "Tell it your own way, with the words you have. It needn't sound like your guide's." else if (again != null) tr("Last time you talked for %s. Tell it again, as if to someone new.", clock(again.seconds)) else if (long) "Take five or ten minutes, or up to fifteen. If you don't know a word, say it another way, or say it in English and go on." else "A minute or two is enough. If you don't know a word, say it another way, or say it in English and go on.")
        if (meant != null) Meant(env, meant, "This time, say it like this", hear = !running)
        if (words.isNotEmpty()) { Text(tr("Words the others used"), style = MaterialTheme.typography.titleMedium); Chips(words.map(env::face)) }
        val mine = s.kept.values.sortedWith(compareBy({ -it.day }, { it.id })).take(3)
        if (mine.isNotEmpty()) { Text(tr("Your words, if they fit"), style = MaterialTheme.typography.titleMedium); Chips(mine.map { env.face(it.word) }) }
        Text(tr("Useful along the way"), style = MaterialTheme.typography.titleMedium)
        Chips(if (long) ways.map { env.face(env.you(it)) } else topic.helpers.map { tr(it) })
        Quiet("The recording stays on this phone until you delete it.")
    }
}
/** What the learner means to say better after [t]: what they wrote, and how a speaker put their sentences. Without [hear] it can only be read, as while they talk. */
@Composable private fun Meant(env: Env, t: Telling, title: String, hear: Boolean = true) {
    val said = t.said.filter { it.next && (hear || it.theirs.isNotEmpty()) }
    if (t.fixes.isNotEmpty() || said.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        Text(tr(title), style = MaterialTheme.typography.titleMedium); t.fixes.forEach { Written(it) }
        said.forEach { if (hear) Theirs(env, t, it) else Written(it.theirs) }
    }
}
/** Ways into an answer. */
private val ANSWER = listOf("hamaare yahaan to", "mere khayaal se", "ek baar yeh hua ki", "zyaada tar")
/** A word as the learner reads it. */
internal fun Env.face(w: Line) = if (settings.roman) w.ro.ifEmpty { w.hi } else if (settings.appInHi) w.hi else w.ur
/** Where talk is recorded until it's kept. */
private const val TELL = "tell"

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun Chips(all: List<String>) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    all.forEach { Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) { Text(it, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.bodyMedium) } }
}

/** One telling: hear it and mark it, write it down, and make a report. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable fun ToldScreen(env: Env, id: Int, open: (String) -> Unit) {
    val s = env.store
    val t = s.told[id]
    if (t == null) { LaunchedEffect(Unit) { env.back() }; return }
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var text by rememberSaveable { mutableStateOf(t.text) }
    var byPhone by rememberSaveable { mutableStateOf(t.byPhone) }
    fun save() { s.told[id]?.let { if (it.text != text.trim() || it.byPhone != byPhone) s.tell(it.copy(text = text.trim(), byPhone = byPhone && text.isNotBlank())) } }
    DisposableEffect(Unit) { onDispose { save(); env.clips.stop(); env.listener.cancel() } }
    CountTime(s, stage, 300)
    fun go(n: Int) { env.clips.stop(); env.listener.cancel(); save(); stage = n }
    BackHandler(stage > 0) { go(stage - 1) }
    when (stage) {
        0 -> HearIt(env, t, open) { go(1) }
        1 -> WriteIt(env, t, text, { text = it }, { text = (text.trimEnd() + " " + it).trim(); byPhone = true }) { go(2) }
        else -> ReportPage(env, t)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun HearIt(env: Env, t: Telling, open: (String) -> Unit, next: () -> Unit) {
    val s = env.store
    val p = env.clips
    val clip = remember(t.id) { env.clip(t) }
    val there = env.voiceNote.has(t.file)
    var sure by remember { mutableStateOf(false) }
    val first = s.told[t.first]
    val later = s.told.values.filter { it.first == t.id }.maxByOrNull { it.id }
    val latest = Telling.chain(s.told.values, t).last().id == t.id
    val meant = Sentences.meant(s.told.values, t, before = true)
    fun again() { p.stop(); open("tell:${t.id}") }
    Page("Listen back", env, 0.33f, bottom = {
        if (latest && Sentences.ready(t)) { Primary("Tell it again", Icons.Filled.Mic) { again() }; TextButton(next, Modifier.fillMaxWidth()) { Text(tr("Write down what I said")) } }
        else Primary("Write down what I said", onClick = next)
    }) {
        Text(env.gist(env.about(t)), style = MaterialTheme.typography.titleMedium)
        if (meant != null) { Meant(env, meant, "What you meant to say better"); Quiet("Listen for it below, the first time and this time.") }
        if (first != null) Panel { Text(tr("The first time"), style = MaterialTheme.typography.titleMedium); Quiet(whenSaid(env, first)); Mine(env, first) }
        Panel {
            Text(tr(if (first != null) "This time" else "What you said"), style = MaterialTheme.typography.titleMedium); Quiet(whenSaid(env, t)); Mine(env, t)
            if (there) {
                Quiet("Tap one of these as you hear it.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Slip.entries.forEach { k -> OutlinedButton({ s.tell(t.copy(marks = (t.marks + Mark(p.position, k)).sortedBy { it.at })) }, enabled = p.on(clip) && p.position > 0) { Text(tr(k.label)) } }
                }
            }
            t.marks.forEach { m -> Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ env.speaker.stop(); p.play(clip, maxOf(0f, m.at - 3)) }, Modifier.weight(1f, fill = false), enabled = there) { Icon(Icons.Filled.PlayArrow, null, Modifier.size(20.dp)); Spacer(Modifier.width(6.dp)); Text(clock(m.at) + " · " + tr(m.slip.label)) }
                IconButton({ s.tell(t.copy(marks = t.marks - m)) }) { Icon(Icons.Filled.Close, tr("Remove")) }
            } }
        }
        if (there) Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
            Text(tr(SENTENCES), style = MaterialTheme.typography.titleMedium)
            Quiet(if (t.said.isEmpty()) "Listen with someone who speaks the language, stop after each sentence, and hear how they'd say it." else "How your guide says it is kept beside what you said.")
            Button({ p.stop(); open("${Sentences.PAGE}:${t.id}") }) { Text(tr(if (Sentences.over(t)) "Look at it again" else if (t.far > 0) "Go on" else "Go through it")) }
        }
        if (first != null) Quiet("Listen for what came more easily this time, and for one thing you'd still say better.")
        if (later != null) Panel { Text(tr("When you said it again"), style = MaterialTheme.typography.titleMedium); Quiet(whenSaid(env, later)); Mine(env, later) }
        else if (first == null && !Sentences.ready(t)) Quiet(if (LookBack.holds(t)) "After a few more sessions there's another, and you can hear both." else if (Life.holds(t)) "In three months you can tell it again, and hear both." else if (t.day == s.day()) "Tomorrow you can tell it again from the Today page, and hear both." else "Tell it again to hear both.")
        if (latest) Mend(env, t.fixes, t.id, { s.tell(t.copy(fixes = it)) }, Telling.FIXES - t.said.count { it.next }) { env.clips.stop(); open("look") }
        if (latest && t.day < s.day() && !Sentences.ready(t) && !Life.holds(t) && !LookBack.holds(t)) OutlinedButton({ again() }) { Text(tr("Tell it again")) }
        TextButton({ sure = true }) { Text(tr("Delete this recording")) }
    }
    if (sure) AlertDialog({ sure = false }, title = { Text(tr("Delete this recording?")) }, text = { Text(tr("What you wrote down for it goes too.")) },
        confirmButton = { TextButton({ sure = false; p.stop(); Sentences.files(t).forEach(env.voiceNote::delete); s.untell(t.id) }) { Text(tr("Delete")) } },
        dismissButton = { TextButton({ sure = false }) { Text(tr("Cancel")) } })
}

/** One or two things to say better, between one telling and the next. */
@Composable internal fun Mend(env: Env, fixes: List<String>, of: Any, save: (List<String>) -> Unit, most: Int = Telling.FIXES, look: () -> Unit) = Panel {
    var text by rememberSaveable(of) { mutableStateOf("") }
    Text(tr("Say one thing better"), style = MaterialTheme.typography.titleMedium)
    Quiet(if (fixes.isEmpty()) "Pick a place where you got stuck or used English, and write how you'd say it now. One or two is enough. Then tell it all again." else "Now tell it all again. You'll see this while you talk.")
    fixes.forEach { f -> Row(verticalAlignment = Alignment.CenterVertically) {
        Written(f, Modifier.weight(1f))
        IconButton({ save(fixes - f) }) { Icon(Icons.Filled.Close, tr("Remove")) }
    } }
    if (fixes.size < most) {
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr(if (fixes.isEmpty()) "How I'd say it now" else "One more, if you like")) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ save((fixes + text.trim()).distinct()); text = "" }, enabled = text.isNotBlank()) { Text(tr("Save it")) }
            TextButton(look) { Text(tr("Look up a word")) }
        }
    }
}

@Composable private fun WriteIt(env: Env, t: Telling, text: String, change: (String) -> Unit, heard: (String) -> Unit, next: () -> Unit) {
    val l = env.listener
    // The recogniser answers later, so it must reach the text as it is then.
    val add by rememberUpdatedState(heard)
    Page("Write down what I said", env, 0.66f, bottom = {
        Primary("Make a report", enabled = text.isNotBlank()) { next() }
        TextButton(env.back, Modifier.fillMaxWidth()) { Text(tr("Finish without a report")) }
    }) {
        Mine(env, t)
        Text(tr("Write it the way you said it, mistakes and all, in any script."), style = MaterialTheme.typography.bodyLarge)
        OutlinedTextField(text, change, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("What I said")) }, minLines = 5)
        if (l.available) {
            OutlinedButton({ if (l.listening) l.stop() else env.withMic { env.speaker.stop(); env.clips.stop(); l.start { add(it) } } }) {
                Icon(if (l.listening) Icons.Filled.Stop else Icons.Filled.Mic, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(tr(if (l.listening) "Listening…" else "Say a sentence, and the phone writes it"))
            }
            l.problem?.let { Quiet(if ("microphone" in it) it else "The phone didn't catch that. Try again, or type it.") }
            Quiet("It can't listen to the recording, so say it again a sentence at a time. It may tidy up your mistakes: put them back. The phone's speech service may send your voice to the company that makes it.")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun ReportPage(env: Env, t: Telling) {
    val tongue = LocalTongue.current
    val s = env.store
    var lens by rememberSaveable(t.id) { mutableStateOf(Report.lensFor(t.day, s.settings, t.text)) }
    val report = Report.of(t, env.about(t), s.settings, s.kept.values, { en, args -> tongue.say(en, *args) }, lens)
    var copied by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    Page("Your report", env, 1f, bottom = {
        if (copied) Quiet("Copied. Paste it into the assistant you use.")
        if (failed) Quiet("Nothing on this phone could take it. Copy it instead.")
        Primary("Share") { failed = !env.phone.share(report) }
        OutlinedButton({ env.phone.copy(report); copied = true }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Copy")) }
        TextButton(env.back, Modifier.fillMaxWidth()) { Text(tr("Finish")) }
    }) {
        Text(tr("This is all of it. Give it to any AI assistant you like."), style = MaterialTheme.typography.titleMedium)
        Quiet("Focus lens")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Report.FeedbackLens.entries.forEach { l ->
                FilterChip(lens == l, { lens = l }, { Text(tr(l.label)) })
            }
        }
        Quiet("Nothing has been sent. Whoever you give it to can read it, so go back and take out anything private first. Your voice isn't in it. Assistants make mistakes too, so don't take every correction as right.")
        Panel { SelectionContainer { Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            report.lines().forEach { l -> if (l.isEmpty()) Spacer(Modifier.height(8.dp))
                else if (l.firstOrNull { it.isLetter() }?.let { it in '\u0600'..'\u06FF' } == true && l.none { it in '\u0900'..'\u097F' }) Urdu(l, 18, Modifier.fillMaxWidth()) else Text(l, style = MaterialTheme.typography.bodyMedium) }
        } } }
    }
}

/** Everything the learner has recorded about their days, newest first. */
@Composable fun TellingsScreen(env: Env, open: (String) -> Unit) = Page("Recordings of you", env) {
    val all = env.store.told.values.sortedByDescending { it.id }
    if (all.any(LookBack::holds)) MinutesEntry(env, open)
    if (all.isEmpty()) Quiet("Nothing here yet.")
    else Quiet("They stay on this phone until you delete them, and phone backups leave them out.")
    all.forEach { t -> Entry(env.gist(env.about(t)), null, whenSaid(env, t) + if (t.first > 0) " · " + tr("told again") else "", false) { open("told:${t.id}") } }
}

/** Every question there is to answer aloud: the topics to tell three times, and the short prompts. */
@Composable fun ThingsScreen(env: Env, open: (String) -> Unit) = Page("Things to talk about", env) {
    Quiet("Tell the same story three times, each time with less time. Fluency comes from the repetition.")
    env.content.topics.forEachIndexed { i, t -> Entry(env.gist(env.you(t.line)), null, if (env.settings.urduOnly) "" else t.line.ro, "topic:$i" in env.store.finished, Pic(env, Art.of("topic:$i"))) { open("topic:$i") } }
    if (env.content.subjects.isNotEmpty()) {
        Text(tr("Subjects you know well"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        Quiet("Hear people explain each one, then talk about it yourself.")
        env.content.subjects.forEach { s -> Entry(env.gist(env.you(s.title)), null, if (env.settings.urduOnly) "" else s.title.ro, false, Pic(env, "voices")) { open("subject:${s.id}") } }
    }
    Text(tr("A minute about something"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    Telling.PROMPTS.forEach { p -> Entry(env.gist(env.you(p.line)), null, "", "tell-prompt:${p.id}" in env.store.finished, Pic(env, "speaking")) { open("tell-prompt:${p.id}") } }
}
