package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// ---------------------------------------------------------------- Recall

@Composable fun ReviewScreen(env: Env) {
    val s = env.store
    val queue = remember {
        mutableStateListOf<Card>().apply { addAll(Queue.build(env.content, s.memory, s.playedDialogues(), s.log().fresh, s.settings.newPerDay, s.day(), unit = s.settings.unit, level = s.settings.level, kept = s.kept, scenes = s.scenes, reviews = Guide.reviews(s), reviewed = s.log().let { it.reviews - it.fresh })) }
    }
    var answered by remember { mutableIntStateOf(0) }
    /** A word now known well enough for a sentence of the learner's own. */
    var ready by remember { mutableStateOf<String?>(null) }
    val asks = ready?.let { s.kept[it] }
    if (asks != null) { OwnSentence(env, asks) { ready = null }; return }
    val card = queue.firstOrNull()
    val total = answered + queue.size
    if (card == null) {
        Teach(env, if (answered == 0) "nothing" else "recalled")
        Page("Recall", env, bottom = { Primary("Back to today", onClick = env.back) }) {
            Text(tr(if (answered == 0) "Nothing is due" else "That's all for now"), style = MaterialTheme.typography.headlineMedium)
            if (answered > 0 || env.course) Quiet(if (answered == 0) "Cards come back just before you'd forget them. Try a conversation or a story meanwhile."
                else tr("You answered %d cards. What you found hard returns tomorrow; the rest is spaced further out.", answered))
        }
        return
    }
    CountTime(s, answered)
    val grade = { g: Grade ->
        env.speaker.stop(); env.clips.stop()
        val k = s.kept[card.phrase.id]
        if (k != null && k.own == null && Kept.ready(s.memory[card.key], g, s.day())) ready = k.id
        s.grade(card, g); Lexicon.recalled(s, env.content.common, card.phrase.line, g, env.aim.words)
        queue.removeAt(0)
        // A miss comes round again within the session until it sticks.
        if (g == Grade.AGAIN) queue.add(minOf(4, queue.size), card.copy(isNew = false))
        answered++
        Unit
    }
    if (card.mode == Mode.WORD) {
        val k = s.kept[card.phrase.id]
        // It may have been removed since the session began.
        key(card.key, answered) { if (k != null) WordRecall(env, k, card, answered / total.toFloat(), grade) else LaunchedEffect(Unit) { queue.removeAt(0) } }
        return
    }
    if (card.mode == Mode.SCENE) {
        val c = s.scenes[card.phrase.id]
        key(card.key, answered) { if (c != null) SceneRecall(env, c, card, answered / total.toFloat(), { queue.removeAt(0) }, grade) else LaunchedEffect(Unit) { queue.removeAt(0) } }
        return
    }
    key(card.key, answered) {
        var open by remember { mutableStateOf(false) }
        var text by remember { mutableStateOf(false) }
        var hint by remember { mutableStateOf(false) }
        // Forms such as raha or rahi need a voice to match.
        val line = card.phrase.line.let { if ('{' in it.ur) env.mine(it) else env.you(it) }
        val listen = card.mode == Mode.LISTEN
        val only = s.settings.urduOnly
        val plain = LocalTongue.current.words.plain(card.phrase.id)?.let(env::you)
        val voice = env.speaker.audible
        LaunchedEffect(open) {
            env.teach(if (open) { if (listen) "repeat" else "answer" } else if (!listen) "say" else if (card.isNew) "new" else "meaning")
            if (listen || open) env.speaker.say(line, after = true)
        }
        Page(if (card.isNew) "New phrase" else "Recall", env, if (total == 0) 0f else answered / total.toFloat(), bottom = {
            if (!open) Primary(if (listen) "Show meaning" else "Show the answer") { open = true }
            else {
                Quiet(if (listen) "Did you understand it?" else "Could you say it, or something as good?")
                Grades(env, card, grade)
            }
        }, feedback = FeedbackTarget("phrase", card.phrase.id)) {
            Panel {
                if (listen) {
                    Quiet(if (voice) "Listen. What does it mean?" else "Read it aloud. What does it mean?")
                    Listen(env, line)
                    if (open || text || !voice) Scripts(line, s.settings, english = open)
                    if (open && only && plain != null) { Quiet("In simpler words"); Scripts(plain, s.settings, big = false) }
                    else if (!open && !text && voice) TextButton({ text = true }) { Text(tr("Show the text")) }
                } else {
                    if (only && plain != null) { Quiet("Say this more beautifully"); Scripts(plain, s.settings) }
                    else { Quiet("Say this aloud"); Text(line.en, style = MaterialTheme.typography.titleLarge) }
                    if (open) { Scripts(line, s.settings, english = false); Listen(env, line) }
                    else if (hint) Quiet(tr("Starts: %s …", (if (!only) line.ro else if (s.settings.showHi) line.hi else line.ur).split(" ").take(2).joinToString(" ")))
                    else TextButton({ hint = true }) { Text(tr("Give me a hint")) }
                }
            }
            if (open && !only && line.note.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Text(line.note, style = MaterialTheme.typography.bodyMedium) }
            if (open) RealPeople(env, line)
            if (!listen || open) {
                if (open && listen) Quiet(if (voice) "Now say it yourself, in time with the voice" else "Now say it yourself")
                SayIt(env, line, open)
            }
            if (open) ScriptPicker(s)
        }
    }
}

/** How well a card was remembered, each with when it would come back. */
@Composable fun Grades(env: Env, card: Card, grade: (Grade) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    val s = env.store
    Grade.entries.forEach { g ->
        val days = Fsrs.review(s.memory[card.key], g, s.day()).due - s.day()
        val strong = g == Grade.GOOD
        Button({ grade(g) }, Modifier.weight(1f).heightIn(min = 60.dp), contentPadding = PaddingValues(2.dp), shape = RoundedCornerShape(14.dp),
            colors = if (strong) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr(g.label)); Text(if (g == Grade.AGAIN) tr("soon") else if (days < 60) tr("%dd", days) else tr("%dmo", days / 30), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

// ---------------------------------------------------------------- Conversations

@Composable fun DialogueScreen(env: Env, d: Dialogue) {
    var run by remember { mutableIntStateOf(0) }
    key(run) {
        var at by remember { mutableIntStateOf(0) }
        var ideal by remember { mutableIntStateOf(0) }
        CountTime(env.store, at)
        if (at == d.turns.size) DialogueEnd(env, d, ideal) { run++ }
        else key(at) { DialogueTurn(env, d, at) { first -> if (first.quality == '+') ideal++; env.speaker.stop(); at++ } }
    }
}

@Composable private fun DialogueEnd(env: Env, d: Dialogue, ideal: Int, again: () -> Unit) {
    LaunchedEffect(Unit) { env.store.finish("talk:${d.id}") }
    Teach(env, "scene-end")
    Page(d.title, env, 1f, bottom = {
        Primary("Finish", onClick = env.back)
        TextButton(again, Modifier.fillMaxWidth()) { Text(tr("Play it again")) }
    }) {
        Text(tr("%d of %d replies in full Lucknow style", ideal, d.turns.size), style = MaterialTheme.typography.titleLarge)
        Quiet("The best replies will turn up in Recall, so they're there when you need them.")
        if (env.speaker.available) FilledTonalButton({ env.speaker.sayAll(d.turns.flatMap { listOf(env.you(it.partner), env.mine(it.best.line)) }) }) { Text(tr("Hear the whole conversation")) }
        d.turns.forEach { t -> Bubble(env, t.partner, false); Bubble(env, t.best.line, true) }
    }
}

/** A 3:2 watercolor scene illustration card, capped cleanly for wide screens. */
@Composable private fun SceneBanner(env: Env, file: String) =
    Photo(env, file, Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = pictureWidth()).fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(18.dp)))

/** Hear the partner, answer aloud, then weigh three replies. [onDone] gets the first pick. */
@Composable private fun DialogueTurn(env: Env, d: Dialogue, at: Int, onDone: (Reply) -> Unit) {
    val s = env.store
    val turn = d.turns[at]
    val scene = remember(d.id) { env.content.sceneArt.forItem("talk", d.id).firstOrNull() }
    var shown by remember { mutableStateOf(false) }
    var pick by remember { mutableStateOf<Reply?>(null) }
    var first by remember { mutableStateOf<Reply?>(null) }
    val options = remember { turn.replies.shuffled() }
    LaunchedEffect(Unit) {
        if (at == 0) env.teach("scene")
        env.speaker.say(env.you(turn.partner), after = true)
    }
    val ok = pick?.let { it.quality != '-' } == true
    Page(d.title, env, at / d.turns.size.toFloat(), bottom = {
        if (!shown) Primary("I've said it. Show replies") { shown = true; env.teach("choose") }
        else Primary(if (at == d.turns.lastIndex) "End the conversation" else "Continue", enabled = ok) { first?.let(onDone) }
    }) {
        if (at == 0) {
            if (s.settings.scenePics && scene != null) Look(1.5f) { SceneBanner(env, scene.file) }
            Quiet(d.sub)
        } else if (roomy() && s.settings.scenePics && scene != null) Look(1.5f) { SceneBanner(env, scene.file) }
        Bubble(env, turn.partner, false, startHidden = env.speaker.audible)
        Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr("Your turn"), style = MaterialTheme.typography.titleMedium)
            Text(tr(turn.goal), style = MaterialTheme.typography.bodyLarge)
            if (!shown) { Quiet("Say your own reply aloud first. Then compare."); SayIt(env, env.mine(turn.best.line), false) }
        }
        if (shown) {
            Text(tr(if (pick == null) "Which is the best thing to say?" else if (ok) "Compare them all" else "Try another"), style = MaterialTheme.typography.titleMedium)
            options.forEach { r ->
                val line = env.mine(r.line)
                val judged = pick == r || ok
                Panel(color = if (!judged) MaterialTheme.colorScheme.surfaceContainerLow else when (r.quality) {
                    '+' -> MaterialTheme.colorScheme.secondaryContainer
                    '-' -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceContainer
                }, onClick = if (ok) null else ({ pick = r; if (first == null) first = r; env.speaker.say(line, after = true) })) {
                    Scripts(line, s.settings, big = false, english = judged)
                    if (judged) {
                        Text(tr(when (r.quality) { '+' -> "Lucknow style"; '~' -> "Natural"; else -> "Misses the mark" }) + if (r == first) " (" + tr("your pick") + ")" else "", style = MaterialTheme.typography.labelLarge)
                        if (!s.settings.urduOnly) Text(line.note, style = MaterialTheme.typography.bodyMedium)
                        Listen(env, line)
                    }
                }
            }
        }
        ScriptPicker(s)
    }
}

@Composable private fun Bubble(env: Env, raw: Line, mine: Boolean, startHidden: Boolean = false) {
    val line = if (mine) env.mine(raw) else env.you(raw)
    var hidden by remember { mutableStateOf(startHidden) }
    var english by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Panel(Modifier.fillMaxWidth(0.94f), if (mine) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
            Listen(env, line)
            if (hidden && env.speaker.audible) TextButton({ hidden = false }) { Text(tr("Show the text")) }
            else {
                Scripts(line, env.store.settings, big = false, english = english)
                if (!english && !env.settings.urduOnly) TextButton({ english = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show English")) }
            }
        }
    }
}

// ---------------------------------------------------------------- Stories

@Composable fun StoryScreen(env: Env, st: Story, open: (String) -> Unit) {
    val s = env.store
    val voice = env.speaker.available
    val beats = remember(st.id) { env.content.sceneArt.forItem("story", st.id) }
    val showPics = s.settings.scenePics && beats.isNotEmpty()
    var manualBeat by remember(st.id) { mutableIntStateOf(0) }
    var stage by remember { mutableIntStateOf(if (voice) 0 else 1) }
    val opened = remember { mutableStateListOf<Int>() }
    val answers = remember { mutableStateMapOf<Int, String>() }
    val options = remember { st.questions.map { it.options.shuffled() } }
    CountTime(s, stage, 400)
    val done = answers.size == st.questions.size
    LaunchedEffect(stage) {
        env.teach(listOf("story", "story-read", "questions")[stage])
        if (stage < 2 && env.teaching) env.speaker.sayAll(st.lines, after = true)
    }
    if (stage == 2) LaunchedEffect(answers.size) { st.questions.indices.firstOrNull { it !in answers }?.let { if (env.teaching) env.speaker.say(st.questions[it].line, after = true) } }
    /** The scene the voice is at, or the story's cover. */
    val picture: @Composable () -> Unit = { Look(1.25f) {
        if (showPics) {
            val activeBeat = if (env.speaker.playing >= 0) env.content.sceneArt.beatIndexAt("story", st.id, env.speaker.playing) else manualBeat.coerceIn(beats.indices)
            SceneBanner(env, beats[activeBeat].file)
            if (beats.size > 1) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                    beats.indices.forEach { idx ->
                        FilterChip(activeBeat == idx, { manualBeat = idx }, { Text("${idx + 1}") })
                    }
                    Quiet(tr("Scene %d of %d", activeBeat + 1, beats.size))
                }
            }
        } else if (st.credit?.old == true) Whole(env, "covers/${st.id}.jpg") else Banner(env, "story:${st.id}")
    } }
    Page(st.title, env, stage / 3f, bottom = {
        when (stage) {
            0 -> Primary("Now read it") { env.speaker.stop(); stage = 1 }
            1 -> Primary("Check my understanding") { env.speaker.stop(); stage = 2 }
            else -> Primary("Finish", enabled = done) { s.finish("story:${st.id}"); env.back() }
        }
    }) {
        when (stage) {
            0 -> {
                picture()
                if (s.settings.showUr) Urdu(st.ur, 34, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primary, TextAlign.Center)
                Text(tr("Listen first, without the text. Catch the gist; don't stop for every word."), style = MaterialTheme.typography.bodyLarge)
                if (!s.settings.urduOnly) {
                    val preview = env.content.previewOf(st)
                    if (preview.isNotBlank()) Panel {
                        Text(tr("Before you listen"), style = MaterialTheme.typography.titleSmall)
                        Text(preview, style = MaterialTheme.typography.bodyMedium)
                        // Where the plot is known already, as in the familiar stories, there is nothing to read first.
                        Plots.find(st.id)?.let { p -> if (Plots.known(st.id, s) || "story:${st.id}" !in s.finished) TextButton({ open(p.key) }, contentPadding = PaddingValues(0.dp)) { Text(tr(if (Plots.known(st.id, s)) "Read the plot again" else "Read the whole plot first, a little each day")) } }
                    }
                }
                Primary("Play the story", Icons.Filled.PlayArrow) { env.speaker.sayAll(st.lines) }
                OutlinedButton({ env.speaker.sayAll(st.lines, slow = true) }, Modifier.fillMaxWidth()) { Text(tr("Play slowly")) }
                Quiet(if (env.speaker.silent) "The voice didn't play. It may still be downloading. You can read the story instead." else if (env.speaker.playing >= 0) tr("Sentence %d of %d", env.speaker.playing + 1, st.lines.size) else st.sub)
                st.credit?.let { StoryCredit(env, it) }
            }
            1 -> {
                // Without a voice this is the first page, and the drawing belongs on it.
                if (roomy()) picture() else if (!voice && st.credit?.old == true) Whole(env, "covers/${st.id}.jpg")
                ScriptPicker(s)
                if (!s.settings.urduOnly) Quiet("Tap a sentence for its English.")
                if (voice) FilledTonalButton({ env.speaker.sayAll(st.lines) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Read along")) }
                st.lines.forEachIndexed { i, l ->
                    if (showPics && !roomy()) beats.firstOrNull { it.from == i }?.let { beat -> SceneBanner(env, beat.file) }
                    Panel(color = if (env.speaker.playing == i) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        onClick = { if (i in opened) opened.remove(i) else opened.add(i) }) {
                        Scripts(l, s.settings, big = false, english = i in opened)
                    }
                }
                Text(tr("Words to keep"), style = MaterialTheme.typography.titleMedium)
                st.vocab.forEach { WordCard(env, it) }
                st.credit?.let { StoryCredit(env, it) }
            }
            else -> st.questions.forEachIndexed { i, q ->
                Panel {
                    Scripts(q.line, s.settings, english = i in answers)
                    options[i].forEach { o -> Choice(answers[i], o, q.options[0]) { answers[i] = o } }
                }
            }
        }
    }
}

/** The credit a story's licence asks for, with a link to the original. An old tale has only its drawing to thank for. */
@Composable internal fun StoryCredit(env: Env, c: Credit) = if (c.old && !env.settings.urduOnly) Text(buildAnnotatedString {
    append("An old tale, told in our own words. Drawing by ${c.cover}, from "); withLink(LinkAnnotation.Url(c.url)) { append("The Tortoise and the Geese") }; append(" (1908), which is out of copyright.")
}, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) else if (env.settings.urduOnly) {
    val links = LocalUriHandler.current; var failed by remember { mutableStateOf(false) }
    TextButton({ failed = runCatching { links.openUri(c.url) }.isFailure }, shape = RoundedCornerShape(4.dp), contentPadding = PaddingValues(0.dp)) { Text(tr(if (c.old) "The drawing is from an old book. See the book" else "A story from Pratham Books. See the original and who made it")) }
    if (failed) Quiet("Nothing on this phone could open that link.") else Unit
} else Text(buildAnnotatedString {
    append("By ${c.author}. "); if (c.hindi.isNotEmpty() && c.hindi != c.author) append("Hindi by ${c.hindi}. "); if (c.english.isNotEmpty() && c.english != c.author) append("English by ${c.english}. ")
    append("Published by Pratham Books on "); withLink(LinkAnnotation.Url(c.url)) { append("StoryWeaver") }
    append(" under "); withLink(LinkAnnotation.Url("https://creativecommons.org/licenses/by/4.0/")) { append("CC BY 4.0") }
    append(". Changed for this app: the Urdu script was made from the Hindi and roman added, some words were made simpler, and the English was fitted to the Hindi. ${c.changed}".trim()); if (c.cover.isNotEmpty()) append(" Cover picture by ${c.cover}, made smaller.")
}, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** A word to keep, with its meaning in English or, in Urdu-only mode, in simpler Urdu. A tap opens its page. */
@Composable fun WordCard(env: Env, v: Line) = Panel(onClick = { env.ask(Asked(v, v)) }) {
    Scripts(v, env.settings, big = false)
    if (env.settings.urduOnly) LocalTongue.current.words.plain(v.en)?.let { HorizontalDivider(); Scripts(it, env.settings, big = false) ; Listen(env, it) }
    val kept = Kept.id(v) in env.store.kept
    TextButton({ env.store.keep(Kept(v, v, env.store.day())) }, enabled = !kept, contentPadding = PaddingValues(0.dp)) { Text(tr(if (kept) "Kept in My words." else "Keep this word")) }
}

@Composable fun Choice(picked: String?, option: String, right: String, urdu: Boolean = false, large: Boolean = false, onPick: () -> Unit) {
    val color = when {
        picked == null -> MaterialTheme.colorScheme.surfaceContainer
        option == right -> MaterialTheme.colorScheme.secondaryContainer
        option == picked -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    Surface(onPick, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = picked == null, shape = RoundedCornerShape(14.dp), color = color) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { if (urdu) Urdu(option, 24, Modifier.fillMaxWidth()) else Text(tr(option), style = MaterialTheme.typography.bodyLarge.let { if (large) it.copy(fontSize = 24.sp, lineHeight = 34.sp) else it }) }
            if (picked != null && option == right) Icon(Icons.Filled.Check, tr("Correct"))
            else if (picked == option) Icon(Icons.Filled.Close, tr("Not this one"))
        }
    }
}

// ---------------------------------------------------------------- Speaking at length (4/3/2, shortened)

@OptIn(ExperimentalLayoutApi::class)
@Composable fun TopicScreen(env: Env, index: Int, open: (String) -> Unit) {
    val s = env.store
    val t = env.content.topics[index]
    val limits = listOf(120, 90, 60)
    // Kept while they look up a word between the rounds.
    var round by rememberSaveable { mutableIntStateOf(0) }
    /** Between the first round and the second: they hear themselves, and say one thing better. */
    var mending by rememberSaveable { mutableStateOf(false) }
    var better by rememberSaveable { mutableStateOf("") }
    var recorded by rememberSaveable { mutableStateOf("") }
    var first by rememberSaveable { mutableFloatStateOf(0f) }
    /** Off until they turn it on: saying it again is what helps, not the hurry. */
    var clocked by rememberSaveable { mutableStateOf(false) }
    val fixes = better.lines().filter { it.isNotEmpty() }
    var since by remember { mutableLongStateOf(0L) }
    var seconds by remember { mutableIntStateOf(0) }
    val running = since > 0
    val v = env.voiceNote
    val most = if (clocked) limits[minOf(round, 2)] else Telling.MOST
    CountTime(s, round to mending, 300)
    env.phone.StayAwake(running)
    DisposableEffect(Unit) { onDispose { v.stop() } }
    fun stop() {
        if (round == 0) first = ((now() - since) / 1000f).coerceIn(1f, Telling.MOST.toFloat())
        since = 0; seconds = 0; if (v.stopRecording()) recorded += round
        // With nothing to hear there is nothing to mend.
        mending = round == 0 && '0' in recorded; round++
    }
    if (running) LaunchedEffect(Unit) { while (seconds < most) { delay(200); seconds = ((now() - since) / 1000).toInt() }; stop() }
    LaunchedEffect(round, mending) {
        env.teach(if (mending) "topic-mend" else listOf("topic", "topic-2", "topic-3", "topic-end")[round])
        if (round == 0 && env.teaching) env.speaker.say(env.you(t.line), after = true)
    }
    @Composable fun Hear(r: Int) = OutlinedButton({ if (v.playing == "round$r") v.stop() else v.play("round$r") }, Modifier.fillMaxWidth()) {
        Icon(if (v.playing == "round$r") Icons.Filled.Stop else Icons.Filled.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(tr("Round %d", r + 1))
    }
    Page("Speak at length", env, (round * 2 - (if (mending) 1 else 0)) / 6f, bottom = {
        when {
            mending -> Primary("Tell it again", Icons.Filled.Mic) { v.stop(); mending = false }
            round == 3 -> Primary("Finish") { s.finish("topic:$index"); env.back() }
            running -> Primary("I've finished", Icons.Filled.Stop) { stop() }
            else -> Primary(tr("Start round %d", round + 1), Icons.Filled.Mic) { env.withMic { env.speaker.stop(); v.record("round$round"); seconds = 0; since = now() } }
        }
    }) {
        Panel { Scripts(env.you(t.line), s.settings); if (!running) Listen(env, env.you(t.line)) }
        if (mending) {
            Text(tr("Listen to yourself"), style = MaterialTheme.typography.titleLarge)
            Quiet("Where did you stop to think, or go round a word? Try to put that right yourself before you look anything up.")
            Hear(0)
            Mend(env, fixes, "topic", { better = it.joinToString("\n") }) { v.stop(); open("look") }
        } else if (round < 3) {
            val shown = if (clocked) most - seconds else seconds
            Text(tr("%d:%02d", shown / 60, shown % 60), Modifier.fillMaxWidth(), fontSize = 64.sp, lineHeight = 72.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontFamily = Mukta,
                color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
            if (!running) FilterChip(clocked, { clocked = !clocked }, { Text(tr("Against the clock")) }, Modifier.align(Alignment.CenterHorizontally))
            Quiet(if (clocked) when (round) { 0 -> "Round 1. Think for a moment, then talk until the clock runs out. Don't stop to fix mistakes."
                1 -> "Round 2. The same story in less time. Notice what comes more easily."
                else -> "Round 3. Once more, in one minute. Keep it flowing." }
                else when (round) { 0 -> "Round 1. Think for a moment, then tell it from start to end. Don't stop to fix mistakes."
                1 -> "Round 2. The same story again. Notice what comes more easily."
                else -> "Round 3. Once more, as if to someone new." })
            if (fixes.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.primaryContainer) { Text(tr("This time, say it like this"), style = MaterialTheme.typography.titleMedium); fixes.forEach { Written(it) } }
            Text(tr("Useful along the way"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                t.helpers.forEach { Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) { Text(tr(it), Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.bodyMedium) } }
            }
        } else {
            Text(tr("Hear the difference"), style = MaterialTheme.typography.titleLarge)
            Quiet(if (recorded.isEmpty()) "Nothing was recorded this time." else "Compare the first round with the last. Listen for hesitations, and for one phrase you'd say better.")
            // Kept only if the learner asks, since rounds are otherwise recorded over.
            if ('0' in recorded && v.has("round0")) OutlinedButton({
                val id = (s.told.keys.maxOrNull() ?: 0) + 1; val t = Telling(id, s.day(), first, index, fixes = fixes)
                if (v.keep("round0", t.file, copy = true)) { s.tell(t); s.finish("topic:$index"); env.back(); open("told:$id") }
            }, Modifier.fillMaxWidth()) { Text(tr("Keep round 1 and look closer")) }
        }
        if (!running && !mending) recorded.forEach { Hear(it.digitToInt()) }
    }
}

// ---------------------------------------------------------------- Browsing a deck

@Composable fun DeckScreen(env: Env, deck: Deck) = Page(deck.title, env) {
    ScriptPicker(env.store)
    val tongue = LocalTongue.current
    deck.phrases.forEach { p ->
        val line = if ('{' in p.line.ur) env.mine(p.line) else env.you(p.line)
        Panel {
            Scripts(line, env.store.settings, big = false)
            if (env.settings.urduOnly) tongue.words.plain(p.id)?.let { Quiet("In simpler words"); Scripts(env.you(it), env.settings, big = false) }
            else if (line.note.isNotEmpty()) Quiet(line.note)
            if (env.speaker.available) IconButton({ env.speaker.say(line) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, tr("Listen")) }
        }
    }
}
