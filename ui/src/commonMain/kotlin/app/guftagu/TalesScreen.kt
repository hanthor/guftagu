package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** What [t] is called: in the pair's own words, or in the language of the app. */
@Composable internal fun titled(env: Env, t: Tale): String = Tales.story(t, env.content)?.let { tr(it.title) } ?: Tales.title(t, env.content)?.let { env.gist(env.you(it)) } ?: tr(t.kind.label)
/** What to do next with it, or how it stands when there is nothing. */
@Composable private fun standing(env: Env, t: Tale): String {
    val stories = env.privateLibrary.stories
    val next = Tales.next(t, stories)
    val at = if (t.kind.more && t.parts.size > 1) tr(if (t.kind.stretch) "Day %d" else "Part %d", t.parts.size) + " · " else ""
    val stopped = if (t.stopped.isNotEmpty()) tr("It stopped at: %s", t.stopped) else ""
    return at + if (next == TaleStep.TELL && stopped.isNotEmpty()) stopped else if (next != null) tr("Next: %s", tr(Tales.label(t.kind, next))) else if (Tales.goesOn(t, stories)) stopped.ifEmpty { tr("Ready to go on") } else tr("Done")
}

@Composable fun TalesEntry(env: Env, open: (String) -> Unit) {
    val now = Tales.open(env.store.tales.values, env.privateLibrary.stories).firstOrNull()
    Entry("Tell it to your guide", null, if (now != null) titled(env, now) + " · " + standing(env, now) else tr("Your stories, your weekend, a long story in parts"), false, Pic(env, "stories")) { open(Tales.PAGE) }
}

@Composable private fun OneTale(env: Env, t: Tale, open: (String) -> Unit) {
    val name = titled(env, t)
    Entry(name, null, standing(env, t), Tales.done(t, env.privateLibrary.stories)) { open("${Tales.ONE}:${t.id}") }
}

/** The things to tell, and above them whatever was begun and can be gone on with. */
@Composable fun TalesScreen(env: Env, open: (String) -> Unit) {
    val all = env.store.tales.values.filter { !it.kind.stretch }
    val going = Tales.open(all, env.privateLibrary.stories)
    Page("Tell it to your guide", env) {
        Quiet("You do the talking. When you've got it all across, your guide tells the same thing their own way, and you keep the recording.")
        if (going.isNotEmpty()) {
            Text(tr("Go on with"), style = MaterialTheme.typography.titleLarge)
            going.take(3).forEach { OneTale(env, it, open) }
            Text(tr("Something new"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        }
        TaleKind.entries.filter { !it.stretch }.forEach { OneKind(env, it, open) }
    }
}
@Composable private fun OneKind(env: Env, k: TaleKind, open: (String) -> Unit) {
    val n = env.store.tales.values.count { it.kind == k }
    Entry(k.label, null, if (n > 0) tr(if (k.stretch) "Subjects so far: %d" else "Told so far: %d", n) else tr(k.sub), false, Pic(env, k.picture)) { open("${Tales.PAGE}:${k.wire}") }
}

/** What is on the page of talking that stretches: arguing, explaining, giving a talk, and the long story, which is also among the things to tell. */
private fun Env.stretching() = store.tales.values.filter { it.kind.stretch || it.kind == TaleKind.PARTS }

@Composable fun StretchEntry(env: Env, open: (String) -> Unit) {
    val now = Tales.open(env.stretching(), env.privateLibrary.stories).firstOrNull()
    Entry("Talks that stretch you", null, if (now != null) titled(env, now) + " · " + standing(env, now) else tr("Argue for a view, explain your work, give a short talk"), false, Pic(env, "opinion")) { open(Tales.STRETCH_PAGE) }
}

/** Longer talk about the same subjects for days on end. */
@Composable fun StretchScreen(env: Env, open: (String) -> Unit) {
    val going = Tales.open(env.stretching(), env.privateLibrary.stories)
    Page("Talks that stretch you", env) {
        Quiet("Give this twenty or thirty minutes each time you meet. Keep two or three subjects going, and come back to them for days: each day has a new question about them.")
        if (going.isNotEmpty()) {
            Text(tr("Go on with"), style = MaterialTheme.typography.titleLarge)
            going.take(3).forEach { OneTale(env, it, open) }
            Text(tr("Something new"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        }
        (TaleKind.entries.filter { it.stretch } + TaleKind.PARTS).forEach { OneKind(env, it, open) }
    }
}

/** One of them: what there is already, and ways to begin something. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun TaleKindScreen(env: Env, kind: TaleKind, open: (String) -> Unit) {
    val s = env.store
    val all = s.tales.values.filter { it.kind == kind }.sortedByDescending { it.at }
    fun begin(text: String, about: String = "") { Tales.new(kind, text, about, now(), s.tales.values)?.let { s.tale(it); open("${Tales.ONE}:${it.id}") } }
    Page(kind.label, env) {
        Quiet(kind.sub)
        AddField(kind.hint, "tale", Tales.LETTERS) { begin(it) }
        val heard = if (kind == TaleKind.BACK) Tales.heard(env.content, s).take(6) else emptyList()
        val ideas = Tales.ideas(kind)
        if (heard.isNotEmpty()) Text(tr("Stories you've heard here"), style = MaterialTheme.typography.titleMedium)
        else if (ideas.isNotEmpty()) Text(tr("Or begin with one of these"), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            heard.forEach { (about, st) -> AssistChip({ begin("", about) }, { Text(tr(st.title)) }) }
            ideas.forEach { (id, line) -> AssistChip({ begin("", id) }, { Text(env.gist(env.you(line))) }) }
        }
        if (all.isNotEmpty()) Text(tr("Begun already"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
        all.forEach { OneTale(env, it, open) }
        Quiet("What you put down stays with your progress on this phone and in your backups. Leave out names and anything private.")
    }
}

/** One thing to tell, with its parts, or the [step] of it that is asked for. */
@Composable fun TaleScreen(env: Env, id: String, step: TaleStep?, open: (String) -> Unit) {
    val s = env.store
    val t = s.tales[id]
    if (t == null) { TalesScreen(env, open); return }
    val next = Tales.next(t, env.privateLibrary.stories)
    val story = env.privateLibrary.story(t.part.story)
    when {
        // Only as far as they have got.
        step == null || next != null && step > next || step == TaleStep.CLEAR && story == null -> TaleParts(env, t, next, open)
        step == TaleStep.TELL -> if (t.kind == TaleKind.TURNS) TurnsPart(env, t) else TellPart(env, t, open)
        step == TaleStep.RECORD -> RecordHelper(env, step.label, recordingName(env, t), Tales.retell(t.kind), "Let them say it the way they'd say it to anyone. Don't stop them. You can ask about it afterwards.", turnCues(env, t),
            { s.part(id) { it.copy(clear = true) }; env.back() }) { kept -> s.part(id) { it.copy(story = kept.id, clear = false) }; env.back() }
        else -> ClearPart(env, t, story!!)
    }
}

/** What the helper's recording is called on the shelf. */
@Composable private fun recordingName(env: Env, t: Tale): String {
    val l = Tales.title(t, env.content)?.let(env::you)
    val name = l?.let { if (env.settings.showUr && !env.settings.hindiFirst) it.ur else it.hi }.orEmpty().ifEmpty { titled(env, t) }
    return if (t.parts.size > 1) "$name · ${t.parts.size}" else name
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun TaleParts(env: Env, t: Tale, next: TaleStep?, open: (String) -> Unit) {
    val s = env.store
    val stories = env.privateLibrary.stories
    val goesOn = Tales.goesOn(t, stories)
    var going by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { env.clips.stop() } }
    val news = t.kind == TaleKind.NEWS
    Page(titled(env, t), env, bottom = if (next == null && !goesOn) null else { {
        if (next != null) Primary(Tales.label(t.kind, next)) { open("${Tales.ONE}:${t.id}:${next.ordinal}") }
        else Primary(if (news) "What's new about it?" else if (t.kind.stretch) "Go on with the next question" else "Tell the next part") { env.clips.stop(); s.tale(Tales.goOn(t)); open("${Tales.ONE}:${t.id}:${TaleStep.TELL.ordinal}") }
    } }) {
        Quiet(t.kind.label)
        if (t.over) Quiet(if (t.kind.stretch) "You've finished with this subject." else "This story is finished.")
        // The one they are at comes first.
        t.parts.withIndex().reversed().forEach { (i, p) -> Panel(color = if (i == t.parts.lastIndex && next != null) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
            val whole = p.told && (i < t.parts.lastIndex || next == null)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (t.kind.stretch) tr("Day %d", i + 1) else if (t.kind.more) tr("Part %d", i + 1) else titled(env, t), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (whole) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.size(20.dp), MaterialTheme.colorScheme.secondary)
            }
            if (t.kind.stretch) Quiet(env.gist(env.you(Tales.question(t, i))))
            if (p.told) (s.day() - p.day).let { Quiet(if (it <= 0) tr("Today") else tr("%d days ago", it)) }
            if (p.note.isNotEmpty()) { Quiet("It stopped here:"); Written(p.note) }
            if (p.told && t.kind == TaleKind.TURNS) TurnList(t)
            stories.find { it.id == p.story }?.let { st -> val c = remember(st) { st.toClip() }; Quiet(tr("Your guide's telling") + " · " + c.who); PlayBar(env, c) }
            Tales.mine(t, i, s.told.values)?.let { m ->
                TextButton({ open("told:${m.id}") }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (t.kind.stretch) "Listen to yourself and mark it" else "Your own telling") + " · " + clock(m.seconds)) }
                if (t.kind.stretch) OutlinedButton({ env.clips.stop(); open("tell:${m.id}") }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Icon(Icons.Filled.Mic, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Give it again")) }
            }
            if (!p.told) Quiet("Not told yet")
            else if (i == t.parts.lastIndex) FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (t.kind == TaleKind.PARTS) TextButton({ open("${Tales.ONE}:${t.id}:${TaleStep.TELL.ordinal}") }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (p.note.isEmpty()) "Write down where it stopped" else "Change where it stopped")) }
                if (stories.any { it.id == p.story }) TextButton({ open("${Tales.ONE}:${t.id}:${TaleStep.RECORD.ordinal}") }, contentPadding = PaddingValues(0.dp)) { Text(tr("Record your guide again")) }
            }
        } }
        // A guide who would rather not be recorded holds nothing up.
        if ((t.kind.stretch || t.kind == TaleKind.TURNS) && next == TaleStep.RECORD) TextButton({ s.part(t.id) { it.copy(clear = true) } }) { Text(tr("Go on without a recording")) }
        if (goesOn) OutlinedButton({ s.tale(t.copy(over = true)) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr(if (news) "Nobody talks about it any more" else if (t.kind.stretch) "We've finished with this subject" else "That was the end of the story")) }
        if (t.over) OutlinedButton({ s.tale(t.copy(over = false)) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr("There's more to it after all")) }
        // Once they've heard all of it from the guide, they can tell all of it too.
        if (t.kind == TaleKind.TURNS && next == null) OutlinedButton({ env.clips.stop(); open("${Tales.ONE}:${t.id}:${Tales.SELF}") }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Icon(Icons.Filled.Mic, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Tell all of it yourself")) }
        if (Tales.done(t, stories) || goesOn) Entry("Now tell it to someone else too. It gets better every time.", null, "", false) { open("${PassOn.PAGE}:${PassOn.key(t)}") }
        TextButton({ going = true }) { Text(tr("Remove")) }
    }
    if (going) AlertDialog({ going = false }, title = { Text(tr("Remove this?")) }, text = { Text(tr("What you put down about it goes. The recordings stay.")) },
        confirmButton = { TextButton({ going = false; s.untale(t.id); env.passed.forget(PassOn.key(t)); env.back() }) { Text(tr("Remove")) } },
        dismissButton = { TextButton({ going = false }) { Text(tr("Cancel")) } })
}

/** The learner tells it, face to face. Recording themselves is up to them. */
@Composable private fun TellPart(env: Env, t: Tale, open: (String) -> Unit) {
    val s = env.store
    val news = t.kind == TaleKind.NEWS
    val before = Tales.before(t, env.privateLibrary.stories)
    val prompt = Tales.prompt(t, env.content)
    val mine = Tales.mine(t, t.parts.lastIndex, s.told.values)
    var note by rememberSaveable { mutableStateOf(t.part.note) }
    DisposableEffect(Unit) { onDispose { env.clips.stop() } }
    CountTime(s, t.parts.size, 300)
    // What is typed is kept even if they leave without saying that they're done.
    fun put() { if (note.trim() != s.tales[t.id]?.part?.note) s.part(t.id) { it.copy(note = note.trim()) } }
    DisposableEffect(Unit) { onDispose { if (s.tales[t.id] != null) put() } }
    Page(if (t.kind.stretch) t.kind.label else if (news) "Talk it over" else TaleStep.TELL.label, env, bottom = {
        Primary(if (news || t.kind == TaleKind.VIEW) "We've talked it over" else "I've told it") { env.clips.stop(); s.part(t.id) { it.copy(told = true, note = note.trim(), day = if (it.told) it.day else s.day()) }; env.back() }
    }) {
        if (t.parts.size > 1 && (t.stopped.isNotEmpty() || before != null)) Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
            Text(tr("Where you had got to"), style = MaterialTheme.typography.titleMedium)
            if (t.stopped.isNotEmpty()) Written(t.stopped)
            if (before != null) { Quiet("Hear the last part again before you go on."); PlayBar(env, remember(before) { before.toClip() }) }
        }
        prompt?.let { Say(env, env.you(it.line)) }
        Quiet(Tales.how(t.kind))
        val ways = Tales.ways(t.kind)
        if (ways.isNotEmpty()) { Text(tr("Useful along the way"), style = MaterialTheme.typography.titleMedium); Chips(ways.map { env.face(env.you(it)) }) }
        Text(tr("For your guide"), style = MaterialTheme.typography.titleMedium)
        Say(env, Tales.help(t.kind))
        if (t.kind == TaleKind.PARTS) OutlinedTextField(note, { note = it.take(Tales.LETTERS) }, Modifier.fillMaxWidth().testTag("note"), textStyle = freeText(), label = { Text(tr("Where did it stop today? A few words")) })
        if (prompt != null) OutlinedButton({ put(); open("${Tales.ONE}:${t.id}:${Tales.SELF}") }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Icon(Icons.Filled.Mic, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr(if (mine != null) "Record myself again" else if (t.kind.stretch) "Record myself talking" else "Record myself telling it")) }
        if (mine != null) Entry(if (t.kind.stretch) "Listen to yourself and mark it" else "Your own telling", null, clock(mine.seconds), true) { open("told:${mine.id}") }
    }
}

/** Hearing the helper's telling right through, and asking about what isn't clear. */
@Composable private fun ClearPart(env: Env, t: Tale, story: PrivateStory) {
    val s = env.store
    val clip = remember(story) { story.toClip() }
    DisposableEffect(Unit) { onDispose { env.clips.stop() } }
    Page(TaleStep.CLEAR.label, env, bottom = { Primary("It's all clear now") { env.clips.stop(); s.finish(Shelf.key(clip)); s.part(t.id) { it.copy(clear = true) }; env.back() } }) {
        Quiet("You know what it's about: it's your own story, or one you've just talked over. Listen for how your guide says the things that were hard for you.")
        Panel { Text(tr("The whole recording"), style = MaterialTheme.typography.titleMedium); PlayBar(env, clip) }
        // Piece by piece, where the guide told it that way.
        val cues = turnCues(env, t)
        if (cues.size > 1 && cues.size == clip.segments.size) clip.segments.forEachIndexed { i, seg -> Panel { Written("${i + 1}. ${cues[i]}"); PlayBar(env, clip, seg.start, seg.end, alone = false) } }
        OneOf(env, Events.UNCLEAR)
        Quiet("When it's clear, it goes on your listening shelf.")
    }
}
