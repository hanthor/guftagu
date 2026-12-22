package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// ---------------------------------------------------------------- Recall

@Composable fun ReviewScreen(env: Env) {
    val s = env.store
    val queue = remember {
        mutableStateListOf<Card>().apply { addAll(Queue.build(env.content, s.memory, s.playedDialogues(), s.log().fresh, s.settings.newPerDay, s.day())) }
    }
    var answered by remember { mutableIntStateOf(0) }
    val card = queue.firstOrNull()
    val total = answered + queue.size
    if (card == null) {
        Page("Recall", env, bottom = { Primary("Back to today", onClick = env.back) }) {
            Text(tr(if (answered == 0) "Nothing is due" else "That's all for now"), style = MaterialTheme.typography.headlineMedium)
            Quiet(if (answered == 0) "Cards come back just before you'd forget them. Try a conversation or a story meanwhile."
                else tr("You answered %d cards. What you found hard returns tomorrow; the rest is spaced further out.", answered))
        }
        return
    }
    CountTime(s, answered)
    key(card.key, answered) {
        var open by remember { mutableStateOf(false) }
        var text by remember { mutableStateOf(false) }
        var hint by remember { mutableStateOf(false) }
        val line = env.you(card.phrase.line)
        val listen = card.mode == Mode.LISTEN
        val only = s.settings.urduOnly
        val plain = LocalTongue.current.words.plain(card.phrase.id)?.let(env::you)
        val voice = env.speaker.audible
        LaunchedEffect(open) { if (listen != open) env.speaker.say(line) }
        fun grade(g: Grade) {
            env.speaker.stop()
            s.grade(card, g)
            queue.removeAt(0)
            // A miss comes round again within the session until it sticks.
            if (g == Grade.AGAIN) queue.add(minOf(4, queue.size), card.copy(isNew = false))
            answered++
        }
        Page(if (card.isNew) "New phrase" else "Recall", env, if (total == 0) 0f else answered / total.toFloat(), bottom = {
            if (!open) Primary(if (listen) "Show meaning" else "Show the Urdu") { open = true }
            else {
                Quiet(if (listen) "Did you understand it?" else "Could you say it, or something as good?")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            }
        }) {
            Panel {
                if (listen) {
                    Quiet(if (voice) "Listen. What does it mean?" else "Read it aloud. What does it mean?")
                    Listen(env, line)
                    if (open || text || !voice) Scripts(line, s.settings, english = open)
                    if (open && only && plain != null) { Quiet("In simpler words"); Scripts(plain, s.settings, big = false) }
                    else TextButton({ text = true }) { Text(tr("Show the text")) }
                } else {
                    if (only && plain != null) { Quiet("Say this more beautifully"); Scripts(plain, s.settings) }
                    else { Quiet("Say this aloud in Urdu"); Text(line.en, style = MaterialTheme.typography.titleLarge) }
                    if (open) { Scripts(line, s.settings, english = false); Listen(env, line) }
                    else if (hint) Quiet(tr("Starts: %s …", (if (!only) line.ro else if (s.settings.showHi) line.hi else line.ur).split(" ").take(2).joinToString(" ")))
                    else TextButton({ hint = true }) { Text(tr("Give me a hint")) }
                }
            }
            if (open && !only && line.note.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Text(line.note, style = MaterialTheme.typography.bodyMedium) }
            if (!listen || open) {
                if (open && listen) Quiet(if (voice) "Now say it yourself, in time with the voice" else "Now say it yourself")
                SayIt(env, line, open)
            }
            if (open) ScriptPicker(s)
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
    Page(d.title, env, 1f, bottom = {
        Primary("Finish", onClick = env.back)
        TextButton(again, Modifier.fillMaxWidth()) { Text(tr("Play it again")) }
    }) {
        Text(tr("%d of %d replies in full Lucknow style", ideal, d.turns.size), style = MaterialTheme.typography.titleLarge)
        Quiet("The best replies will turn up in Recall, so they're there when you need them.")
        if (env.speaker.available) FilledTonalButton({ env.speaker.sayAll(d.turns.flatMap { listOf(env.you(it.partner), env.you(it.best.line)) }) }) { Text(tr("Hear the whole conversation")) }
        d.turns.forEach { t -> Bubble(env, t.partner, false); Bubble(env, t.best.line, true) }
    }
}

/** Hear the partner, answer aloud, then weigh three replies. [onDone] gets the first pick. */
@Composable private fun DialogueTurn(env: Env, d: Dialogue, at: Int, onDone: (Reply) -> Unit) {
    val s = env.store
    val turn = d.turns[at]
    var shown by remember { mutableStateOf(false) }
    var pick by remember { mutableStateOf<Reply?>(null) }
    var first by remember { mutableStateOf<Reply?>(null) }
    val options = remember { turn.replies.shuffled() }
    LaunchedEffect(Unit) { env.speaker.say(env.you(turn.partner)) }
    val ok = pick?.let { it.quality != '-' } == true
    Page(d.title, env, at / d.turns.size.toFloat(), bottom = {
        if (!shown) Primary("I've said it. Show replies") { shown = true }
        else Primary(if (at == d.turns.lastIndex) "End the conversation" else "Continue", enabled = ok) { first?.let(onDone) }
    }) {
        if (at == 0) Quiet(d.sub)
        Bubble(env, turn.partner, false, startHidden = env.speaker.audible)
        Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            Text(tr("Your turn"), style = MaterialTheme.typography.titleMedium)
            Text(tr(turn.goal), style = MaterialTheme.typography.bodyLarge)
            if (!shown) { Quiet("Say your own reply aloud first. Then compare."); SayIt(env, env.you(turn.best.line), false) }
        }
        if (shown) {
            Text(tr(if (pick == null) "Which is the best thing to say?" else if (ok) "Compare them all" else "Try another"), style = MaterialTheme.typography.titleMedium)
            options.forEach { r ->
                val line = env.you(r.line)
                val judged = pick == r || ok
                Panel(color = if (!judged) MaterialTheme.colorScheme.surfaceContainerLow else when (r.quality) {
                    '+' -> MaterialTheme.colorScheme.secondaryContainer
                    '-' -> MaterialTheme.colorScheme.errorContainer
                    else -> MaterialTheme.colorScheme.surfaceContainer
                }, onClick = if (ok) null else ({ pick = r; if (first == null) first = r; env.speaker.say(line) })) {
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
    val line = env.you(raw)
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

@Composable fun StoryScreen(env: Env, st: Story) {
    val s = env.store
    val voice = env.speaker.available
    var stage by remember { mutableIntStateOf(if (voice) 0 else 1) }
    val opened = remember { mutableStateListOf<Int>() }
    val answers = remember { mutableStateMapOf<Int, String>() }
    val options = remember { st.questions.map { it.options.shuffled() } }
    CountTime(s, stage, 400)
    val done = answers.size == st.questions.size
    Page(st.title, env, stage / 3f, bottom = {
        when (stage) {
            0 -> Primary("Now read it") { env.speaker.stop(); stage = 1 }
            1 -> Primary("Check my understanding") { env.speaker.stop(); stage = 2 }
            else -> Primary("Finish", enabled = done) { s.finish("story:${st.id}"); env.back() }
        }
    }) {
        when (stage) {
            0 -> {
                Urdu(st.ur, 34, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primary, TextAlign.Center)
                Text(tr("Listen first, without the text. Catch the gist; don't stop for every word."), style = MaterialTheme.typography.bodyLarge)
                Primary("Play the story", Icons.Filled.PlayArrow) { env.speaker.sayAll(st.lines) }
                OutlinedButton({ env.speaker.sayAll(st.lines, slow = true) }, Modifier.fillMaxWidth()) { Text(tr("Play slowly")) }
                Quiet(if (env.speaker.silent) "The voice didn't play. It may still be downloading. You can read the story instead." else if (env.speaker.playing >= 0) tr("Sentence %d of %d", env.speaker.playing + 1, st.lines.size) else st.sub)
            }
            1 -> {
                ScriptPicker(s)
                if (!s.settings.urduOnly) Quiet("Tap a sentence for its English.")
                if (voice) FilledTonalButton({ env.speaker.sayAll(st.lines) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Read along")) }
                st.lines.forEachIndexed { i, l ->
                    Panel(color = if (env.speaker.playing == i) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        onClick = { if (i in opened) opened.remove(i) else opened.add(i) }) {
                        Scripts(l, s.settings, big = false, english = i in opened)
                    }
                }
                Text(tr("Words to keep"), style = MaterialTheme.typography.titleMedium)
                st.vocab.forEach { WordCard(env, it) }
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

/** A word to keep, with its meaning in English or, in Urdu-only mode, in simpler Urdu. */
@Composable fun WordCard(env: Env, v: Line) = Panel {
    Scripts(v, env.settings, big = false)
    if (env.settings.urduOnly) LocalTongue.current.words.plain(v.en)?.let { HorizontalDivider(); Scripts(it, env.settings, big = false) }
}

@Composable fun Choice(picked: String?, option: String, right: String, urdu: Boolean = false, onPick: () -> Unit) {
    val color = when {
        picked == null -> MaterialTheme.colorScheme.surfaceContainer
        option == right -> MaterialTheme.colorScheme.secondaryContainer
        option == picked -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    Surface(onPick, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = picked == null, shape = RoundedCornerShape(14.dp), color = color) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { if (urdu) Urdu(option, 24, Modifier.fillMaxWidth()) else Text(tr(option), style = MaterialTheme.typography.bodyLarge) }
            if (picked != null && option == right) Icon(Icons.Filled.Check, tr("Correct"))
            else if (picked == option) Icon(Icons.Filled.Close, tr("Not this one"))
        }
    }
}

// ---------------------------------------------------------------- Script

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ScriptScreen(env: Env, lesson: ScriptLesson?) {
    val s = env.store
    val all = remember { env.content.script.flatMap { it.words } }
    val words = remember { (lesson?.words ?: all.filter { it.ur in s.scriptMisses }.sortedByDescending { s.scriptMisses[it.ur] }.take(12)).shuffled() }
    // Each word is first read, then picked out from look-alikes.
    val tasks = remember { mutableStateListOf<Pair<ScriptWord, Boolean>>().apply { words.forEach { add(it to true) }; words.shuffled().take(6).forEach { add(it to false) } } }
    var quiz by remember { mutableStateOf(lesson == null || lesson.letters.isEmpty()) }
    var count by remember { mutableIntStateOf(0) }
    var wrong by remember { mutableIntStateOf(0) }
    val title = lesson?.title ?: "Tricky words"
    CountTime(s, count to quiz)
    if (!quiz) {
        Page(title, env, 0f, bottom = { Primary("Start reading") { quiz = true } }) {
            lesson!!.letters.forEach { l ->
                Panel { Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(72.dp), Alignment.Center) { Urdu(if (l.glyph in "ًِّ" || l.glyph == "ُ") "ـ${l.glyph}" else l.glyph, 34, color = MaterialTheme.colorScheme.primary) }
                    Text(tr(l.desc).replaceFirstChar { it.uppercase() }, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                } }
            }
            Text(tr("Seen in words"), style = MaterialTheme.typography.titleMedium)
            lesson.words.take(5).forEach { w -> Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(w.hi, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge); Urdu(w.ur, 26) } }
        }
        return
    }
    val task = tasks.firstOrNull()
    if (task == null) {
        LaunchedEffect(Unit) { if (lesson != null) s.finish("script:${lesson.index}") }
        Page(title, env, 1f, bottom = { Primary("Finish", onClick = env.back) }) {
            Text(if (wrong == 0) tr("Every word right first time") else tr("Finished, with %d to look at again", wrong), style = MaterialTheme.typography.titleLarge)
            if (wrong > 0) Quiet("They're waiting under Tricky words in the Library.")
            words.forEach { w -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(w.hi, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge); Urdu(w.ur, 24) } }
        }
        return
    }
    key(count) {
        val (word, read) = task
        var picked by remember { mutableStateOf<String?>(null) }
        fun face(w: ScriptWord) = if (read) w.hi else w.ur
        val options = remember {
            // Look-alikes: words sharing the most letters with this one.
            val near = all.filter { it.ur != word.ur && it.hi != word.hi }.distinctBy { it.ur }.shuffled().sortedByDescending { o -> o.ur.toSet().intersect(word.ur.toSet()).size - kotlin.math.abs(o.ur.length - word.ur.length) }
            (near.take(3) + word).shuffled()
        }
        val line = Line(word.ur, word.hi, "", "")
        Page(title, env, count / (count + tasks.size).toFloat(), bottom = {
            Primary("Next", enabled = picked != null) {
                val right = picked == face(word)
                tasks.removeAt(0)
                if (!right) tasks.add(minOf(3, tasks.size), task)
                count++
            }
        }) {
            Panel {
                Quiet(if (read) "What does this say?" else "Which one is this?")
                if (read) Urdu(word.ur, 46, Modifier.fillMaxWidth(), align = TextAlign.Center)
                else Text(word.hi, Modifier.fillMaxWidth().padding(vertical = 20.dp), fontSize = 38.sp, lineHeight = 50.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            }
            options.forEach { o -> Choice(picked, face(o), face(word), urdu = !read) {
                picked = face(o)
                val right = o == word
                if (!right) wrong++
                s.scriptAnswer(word.ur, right)
                env.speaker.say(line)
            } }
        }
    }
}

// ---------------------------------------------------------------- Speaking at length (4/3/2, shortened)

@OptIn(ExperimentalLayoutApi::class)
@Composable fun TopicScreen(env: Env, index: Int) {
    val s = env.store
    val t = env.content.topics[index]
    val rounds = listOf(120, 90, 60)
    var round by remember { mutableIntStateOf(0) }
    var left by remember { mutableIntStateOf(rounds[0]) }
    var running by remember { mutableStateOf(false) }
    val recorded = remember { mutableStateListOf<Int>() }
    val v = env.voiceNote
    CountTime(s, round, 300)
    DisposableEffect(Unit) { onDispose { v.stop() } }
    fun stop() { running = false; if (v.stopRecording()) recorded += round; round++; if (round < 3) left = rounds[round] }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val end = System.currentTimeMillis() + left * 1000L
        while (left > 0) { delay(200); left = ((end - System.currentTimeMillis() + 999) / 1000).toInt().coerceAtLeast(0) }
        stop()
    }
    Page("Speak at length", env, round / 3f, bottom = {
        when {
            round == 3 -> Primary("Finish") { s.finish("topic:$index"); env.back() }
            running -> Primary("I've finished", Icons.Filled.Stop) { stop() }
            else -> Primary(tr("Start round %d", round + 1), Icons.Filled.Mic) { env.withMic { env.speaker.stop(); v.record("round$round"); running = true } }
        }
    }) {
        Panel { Scripts(env.you(t.line), s.settings); if (!running) Listen(env, env.you(t.line)) }
        if (round < 3) {
            Text(tr("%d:%02d").format(left / 60, left % 60), Modifier.fillMaxWidth(), fontSize = 64.sp, lineHeight = 72.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontFamily = Mukta,
                color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
            Quiet(when (round) { 0 -> "Round 1. Think for a moment, then talk until the clock runs out. Don't stop to fix mistakes."
                1 -> "Round 2. The same story in less time. Notice what comes more easily."
                else -> "Round 3. Once more, in one minute. Keep it flowing." })
            Text(tr("Useful along the way"), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                t.helpers.forEach { Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) { Text(tr(it), Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.bodyMedium) } }
            }
        } else {
            Text(tr("Hear the difference"), style = MaterialTheme.typography.titleLarge)
            Quiet(if (recorded.isEmpty()) "Nothing was recorded this time." else "Compare the first round with the last. Listen for hesitations, and for one phrase you'd say better.")
        }
        if (!running) recorded.forEach { r ->
            OutlinedButton({ if (v.playing == "round$r") v.stop() else v.play("round$r") }, Modifier.fillMaxWidth()) {
                Icon(if (v.playing == "round$r") Icons.Filled.Stop else Icons.Filled.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(tr("Round %d", r + 1))
            }
        }
    }
}

// ---------------------------------------------------------------- Browsing a deck

@Composable fun DeckScreen(env: Env, deck: Deck) = Page(deck.title, env) {
    ScriptPicker(env.store)
    val tongue = LocalTongue.current
    deck.phrases.forEach { p ->
        val line = env.you(p.line)
        Panel {
            Scripts(line, env.store.settings, big = false)
            if (env.settings.urduOnly) tongue.words.plain(p.id)?.let { Quiet("In simpler words"); Scripts(env.you(it), env.settings, big = false) }
            else if (line.note.isNotEmpty()) Quiet(line.note)
            if (env.speaker.available) IconButton({ env.speaker.say(line) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, tr("Listen")) }
        }
    }
}
