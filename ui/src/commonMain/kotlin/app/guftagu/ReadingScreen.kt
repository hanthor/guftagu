package app.guftagu

import kotlin.time.TimeSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.guftagu.Reading.plain
import app.guftagu.ReadTask.Kind

/** A letter as it can stand alone: signs need something to sit on. */
fun shown(l: Letter) = if (l.sign) "◌${l.glyph}" else l.glyph

/** Text in the script being learnt. */
@Composable private fun Written(text: String, script: Script, size: Int, modifier: Modifier = Modifier, color: Color = Color.Unspecified, align: TextAlign = TextAlign.Start) =
    if (script == Script.NASTALIQ) Urdu(text, size, modifier, color, align)
    // Left to right even when the app runs right to left, or a row that opens with a sign is shuffled.
    else Text(text, modifier, color, style = TextStyle(fontFamily = Mukta, fontWeight = FontWeight.Bold, fontSize = (size * 0.9f).sp, lineHeight = (size * 1.4f).sp, textDirection = TextDirection.Ltr,
        textAlign = if (align == TextAlign.Start && LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Right else align))

/** What it says, in letters the learner already reads. */
@Composable private fun Plain(text: String, nastaliq: Boolean, modifier: Modifier = Modifier) =
    if (nastaliq) Urdu(text, 20, modifier) else Text(text, modifier, style = MaterialTheme.typography.bodyLarge)

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ReadingTab(env: Env, modifier: Modifier, open: (String) -> Unit) = Tab(modifier) {
    val s = env.store
    val script = env.script
    Teach(env, "reading")
    val lessons = env.content.lessons.getValue(script)
    Text(tr("Learn to read"), style = MaterialTheme.typography.headlineMedium)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        Script.entries.forEachIndexed { i, x -> SegmentedButton(script == x, { env.script = x }, SegmentedButtonDefaults.itemShape(i, Script.entries.size), Modifier.heightIn(min = 56.dp)) {
            if (x == Script.NASTALIQ) Urdu("نستعلیق", 17) else Text("देवनागरी", fontFamily = Mukta, fontSize = 17.sp) } }
    }
    Quiet("You already know these words by ear. Learn to recognise them on the page, a few letters at a time.")
    // Until it has been answered, or a lesson shows there's no need. Afterwards it's in Settings.
    if (!env.settings.readsHi && !env.settings.readsUr && env.content.lessons.values.flatten().none { it.id in s.finished }) Panel(color = MaterialTheme.colorScheme.primaryContainer) { ReadsPicker(env) }
    key(script) {
        val letters = lessons.flatMap { l -> l.letters.map { it to (l.id in s.finished) } }
        Entry("All the letters", null, tr("Met %d of %d. Tap one to hear it in a word.", letters.count { it.second }, letters.size), false) { open("letters:$script") }
        val hard = lessons.flatMap { it.words }.map { it.written(script) }.distinct().count { it in s.scriptMisses }
        val due = Reading.due(lessons, s.memory, s.day()).size
        if (hard > 0 || lessons.any { it.id in s.finished }) Entry("Mixed practice", null, if (due > 0) tr("%d words are due again", due) else if (hard > 0) tr("%d tricky words come first", hard) else tr("Words from the lessons you've finished"), false) { open("${script.id}:-1") }
        val ready = Reading.readable(env.content.phrases.values, script, Reading.met(lessons, s.finished)).size >= Reading.LINES
        Entry("Read whole lines", null, tr(if (ready) "Four lines made only of letters you've met" else "Four short lines. After more lessons they'll use only letters you've met."), s.finished["lines:${script.id}"] == s.day()) { open("lines:$script") }
        lessons.forEach { l -> Panel(onClick = { open(l.id) }) { Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${l.index + 1}. ${tr(l.title)}", style = MaterialTheme.typography.titleMedium)
                // Whole words first, since letters on their own don't show how they join.
                Written(l.sample(), script, 24, color = MaterialTheme.colorScheme.primary)
                if (l.letters.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Quiet("New letters:"); Written(l.letters.joinToString("  ") { shown(it) }, script, 16, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (l.id in s.finished) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(start = 12.dp).size(20.dp), MaterialTheme.colorScheme.secondary)
        } } }
    }
}

/** A letter, its sound, the shapes it takes and a word it lives in. A tap says the word. */
@Composable private fun LetterPanel(env: Env, l: Letter, lesson: ScriptLesson) {
    val script = lesson.script
    val roman = env.settings.romanFor(script)
    val word = lesson.words.firstOrNull { l.glyph in it.written(script) }
    Panel(onClick = { word?.let { env.speaker.say(it.line) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(76.dp), Alignment.Center) { Written(shown(l), script, 34, color = MaterialTheme.colorScheme.primary) }
            Column(Modifier.weight(1f)) {
                if (l.desc.isEmpty()) Plain(l.plain(roman), !roman && script == Script.DEVANAGARI)
                else Text(tr(l.desc).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyLarge)
            }
            if (word != null) Column(horizontalAlignment = Alignment.End) {
                Written(word.written(script), script, 24)
                Plain(word.plain(script, roman), !roman && script == Script.DEVANAGARI)
            }
        }
        Reading.shapes(l, script)?.let { shapes ->
            Quiet(if (shapes.size == 3) "At the start, in the middle, at the end" else "Alone, and after another letter")
            Urdu(shapes.joinToString("      "), 28, Modifier.fillMaxWidth(), align = TextAlign.Center)
        }
    }
}

/** A lesson, or with index -1 a mix of missed words and words from finished lessons. */
@Composable fun LessonScreen(env: Env, script: Script, index: Int) {
    val s = env.store
    val roman = env.settings.romanFor(script)
    // Whether the answers are in Nastaliq: only when that's the script the learner already reads.
    val plainUr = !roman && script == Script.DEVANAGARI
    val lessons = env.content.lessons.getValue(script)
    val lesson = lessons.getOrNull(index)
    val all = remember { lessons.flatMap { it.words } }
    val due = remember { Reading.due(lessons, s.memory, s.day()) }
    val words = remember { lesson?.words ?: Reading.mixed(lessons, s.finished, s.scriptMisses, due) }
    val tasks = remember { mutableStateListOf<ReadTask>().apply { addAll(Reading.tasks(lesson?.letters.orEmpty(), words, if (lesson == null) emptyList() else due.filter { it !in words }.take(4))) } }
    var started by remember { mutableStateOf(lesson == null) }
    var count by remember { mutableIntStateOf(0) }
    var wrong by remember { mutableIntStateOf(0) }
    val title = lesson?.title ?: "Mixed practice"
    CountTime(s, count to started)
    if (!started) {
        Teach(env, if (lesson!!.letters.isEmpty()) "words" else "letters")
        Page(title, env, 0f, bottom = { Primary("Start reading") { started = true } }) {
            if (lesson.tip.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.primaryContainer) { Text(tr(lesson.tip), style = MaterialTheme.typography.bodyLarge) }
            lesson.letters.forEach { LetterPanel(env, it, lesson) }
            if (lesson.letters.isNotEmpty()) {
                Text(tr("Run the sounds together"), style = MaterialTheme.typography.titleMedium)
                lesson.words.take(3).forEach { w -> Panel(onClick = { env.speaker.say(w.line) }) { SoundOut(w, lessons, script, roman) } }
            }
            if (lesson.letters.isEmpty()) lesson.words.forEach { WordRow(it, script, roman) }
        }
        return
    }
    val task = tasks.firstOrNull()
    if (task == null) {
        LaunchedEffect(Unit) { s.finish(lesson?.id ?: "${script.id}:-1") }
        Teach(env, "lesson-end")
        Page(title, env, 1f, bottom = { Primary("Finish", onClick = env.back) }) {
            Text(if (wrong == 0) tr("Everything right first time") else tr("Finished, with %d to look at again", wrong), style = MaterialTheme.typography.titleLarge)
            if (wrong > 0) Quiet("Missed words come first in Mixed practice.")
            words.forEach { WordRow(it, script, roman) }
        }
        return
    }
    if (task.kind == Kind.WRITE) { key(count) { WritePage(env, title, task.letter!!, script, count / (count + tasks.size).toFloat(), skip = { tasks.removeAll { it.kind == Kind.WRITE }; count++ }) { tasks.removeAt(0); count++ } }; return }
    if (task.kind == Kind.SPELL) {
        key(count) { SpellPage(env, title, task.word!!, script, lessons, lesson?.index ?: lessons.lastIndex, count / (count + tasks.size).toFloat()) { right ->
            if (!right) wrong++
            s.scriptAnswer(task.word!!.written(script), right)
            tasks.removeAt(0); if (!right) tasks.add(minOf(3, tasks.size), task)
            count++
        } }
        return
    }
    key(count) {
        var picked by remember { mutableStateOf<String?>(null) }
        val options = remember { if (task.kind == Kind.LETTER) Reading.sounds(task.letter!!, lessons.flatMap { it.letters }).map { it.plain(roman) }
            else Reading.lookAlikes(task.word!!, script, all).map { if (task.kind == Kind.READ) it.plain(script, roman) else it.written(script) } }
        val right = when (task.kind) { Kind.LETTER -> task.letter!!.plain(roman); Kind.READ -> task.word!!.plain(script, roman); else -> task.word!!.written(script) }
        val ear = task.kind == Kind.HEAR && env.speaker.audible
        LaunchedEffect(Unit) {
            env.teach(when { task.kind == Kind.LETTER -> "letter"; ear -> "hear"; else -> "read" }.let { if (task.kind == Kind.HEAR && !ear) "hear" else it })
            if (ear) env.speaker.say(task.word!!.line, after = true)
        }
        Page(title, env, count / (count + tasks.size).toFloat(), bottom = {
            Primary("Next", enabled = picked != null) {
                tasks.removeAt(0)
                if (picked != right) tasks.add(minOf(3, tasks.size), task)
                count++
            }
        }) {
            Panel {
                Quiet(when { task.kind == Kind.LETTER -> "Which sound is this?"; task.kind == Kind.READ -> "What does this say?"; ear -> "Which one did you hear?"; else -> "Which one is this?" })
                when {
                    task.kind != Kind.HEAR -> Written(task.letter?.let(::shown) ?: task.word!!.written(script), script, 46, Modifier.fillMaxWidth(), align = TextAlign.Center)
                    ear && picked == null -> Listen(env, task.word!!.line)
                    else -> task.word!!.plain(script, roman).let { if (plainUr) Urdu(it, 38, Modifier.fillMaxWidth(), align = TextAlign.Center)
                        else Text(it, Modifier.fillMaxWidth().padding(vertical = 16.dp), fontSize = 34.sp, lineHeight = 46.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold) }
                }
            }
            options.forEach { o -> Choice(picked, o, right, urdu = if (task.kind == Kind.HEAR) script == Script.NASTALIQ else plainUr, large = task.kind == Kind.HEAR) {
                picked = o
                if (o != right) wrong++
                env.speaker.stop()
                task.word?.let { s.scriptAnswer(it.written(script), o == right); env.speaker.say(it.line, after = true) }
            } }
            if (picked != null && picked != right) task.word?.let { Panel { SoundOut(it, lessons, script, roman) } }
        }
    }
}

/** A word taken apart, each piece over its sound, and put back together. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun SoundOut(w: ScriptWord, lessons: List<ScriptLesson>, script: Script, roman: Boolean) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val way = if (script == Script.NASTALIQ) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides way) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Reading.soundOut(w, lessons).forEach { (p, l) -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Written(piece(p), script, 26, color = MaterialTheme.colorScheme.primary)
                if (l != null) Plain(l.plain(roman), !roman && script == Script.DEVANAGARI)
            } }
        }
    }
    HorizontalDivider()
    WordRow(w, script, roman)
}

private fun piece(p: String) = p.trim().let { if (it[0] in '\u093E'..'\u094C' || it[0] in '\u0900'..'\u0903') "◌$it" else it }

/** Writing a letter by hand: over the model first, then from memory. The learner compares; nothing is marked. */
@Composable private fun WritePage(env: Env, title: String, l: Letter, script: Script, progress: Float, skip: () -> Unit, next: () -> Unit) {
    val roman = env.settings.romanFor(script)
    /** 0 traces, 1 writes from memory, 2 compares. */
    var stage by remember { mutableIntStateOf(0) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    Teach(env, listOf("trace", "trace-memory", "trace-compare")[stage])
    Page(title, env, progress, bottom = {
        when (stage) {
            0 -> Primary("Now from memory", enabled = strokes.isNotEmpty()) { strokes.clear(); stage = 1 }
            1 -> Primary("Compare", enabled = strokes.isNotEmpty()) { stage = 2 }
            else -> Primary("Next", onClick = next)
        }
        if (stage == 2) TextButton({ strokes.clear(); stage = 0 }, Modifier.fillMaxWidth()) { Text(tr("Write it again")) }
        else TextButton(skip, Modifier.fillMaxWidth()) { Text(tr("Skip writing")) }
    }) {
        Text(tr(when (stage) { 0 -> "Trace it with your finger, saying its sound"; 1 -> "Write it from memory"; else -> "How close is it?" }), style = MaterialTheme.typography.titleMedium)
        if (l.desc.isEmpty()) Plain(l.plain(roman), !roman && script == Script.DEVANAGARI)
        else Text(tr(l.desc).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyLarge)
        val ink = MaterialTheme.colorScheme.primary; val pad = tr("Writing area")
        Surface(Modifier.fillMaxWidth().height(300.dp), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Box(contentAlignment = Alignment.Center) {
                // Nastaliq hangs low in its line.
                if (stage != 1) Written(shown(l), script, if (script == Script.NASTALIQ) 96 else 130, if (script == Script.NASTALIQ) Modifier.offset(y = (-38).dp) else Modifier, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f), align = TextAlign.Center)
                Canvas(Modifier.fillMaxSize().semantics { contentDescription = pad }.then(if (stage == 2) Modifier else Modifier.pointerInput(stage) {
                    awaitEachGesture {
                        val down = awaitFirstDown(); down.consume()
                        strokes += listOf(down.position)
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            c.consume(); strokes[strokes.lastIndex] = strokes.last() + c.position
                        }
                    }
                })) {
                    strokes.forEach { drawPoints(it, if (it.size == 1) PointMode.Points else PointMode.Polygon, ink, 9.dp.toPx(), StrokeCap.Round) }
                }
            }
        }
        if (strokes.isNotEmpty() && stage != 2) TextButton({ strokes.clear() }) { Text(tr("Clear")) }
        Quiet(if (script == Script.NASTALIQ) "Write from right to left, and add the dots last." else "Write from left to right, and draw the line on top last.")
    }
}

/** Spelling a word heard, piece by piece. Each right piece joins on, so the word can be seen taking shape. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun SpellPage(env: Env, title: String, w: ScriptWord, script: Script, lessons: List<ScriptLesson>, upTo: Int, progress: Float, next: (Boolean) -> Unit) {
    val roman = env.settings.romanFor(script)
    val pieces = remember { Reading.pieces(w.written(script)) }
    val tiles = remember { Reading.tiles(w, lessons, upTo) }
    val used = remember { mutableStateListOf<Int>() }
    var slips by remember { mutableIntStateOf(0) }
    var miss by remember { mutableIntStateOf(-1) }
    val done = used.size == pieces.size
    LaunchedEffect(done) { if (!done) env.teach("spell"); env.speaker.say(w.line, after = true) }
    Page(title, env, progress, bottom = { Primary("Next", enabled = done) { next(slips == 0) } }) {
        Panel {
            Quiet("Spell the word")
            Plain(w.plain(script, roman), !roman && script == Script.DEVANAGARI)
            if (env.speaker.audible) Listen(env, w.line)
            Written(pieces.take(used.size).joinToString("").ifEmpty { "…" }, script, 46, Modifier.fillMaxWidth(), align = TextAlign.Center)
        }
        CompositionLocalProvider(LocalLayoutDirection provides if (script == Script.NASTALIQ) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.forEachIndexed { i, t -> if (i !in used) Surface({
                    if (done) return@Surface
                    // Two tiles can look the same when one has a space on it. The word is built from [pieces], which keep it.
                    if (t.trim() == pieces[used.size].trim()) { used += i; miss = -1 } else { slips++; miss = i }
                }, Modifier.widthIn(min = 64.dp), shape = RoundedCornerShape(14.dp), color = if (miss == i) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Written(piece(t), script, 28, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), align = TextAlign.Center)
                } }
            }
        }
        if (miss >= 0) Quiet("Not that one yet. Listen for the next sound.")
        if (done && slips > 0) Panel { SoundOut(w, lessons, script, roman) }
    }
}

@Composable private fun WordRow(w: ScriptWord, script: Script, roman: Boolean) = Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    // Nastaliq always stands on the right.
    if (script == Script.NASTALIQ) { Plain(w.plain(script, roman), false, Modifier.weight(1f)); Written(w.ur, script, 24) }
    else { Written(w.hi, script, 24, Modifier.weight(1f)); Plain(w.plain(script, roman), !roman) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun LettersScreen(env: Env, script: Script) {
    val roman = env.settings.romanFor(script)
    val lessons = env.content.lessons.getValue(script)
    var open by remember { mutableStateOf<Pair<Letter, ScriptLesson>?>(null) }
    Teach(env, "chart")
    Page("All the letters", env, bottom = open?.let { (l, lesson) -> { LetterPanel(env, l, lesson) } }) {
        lessons.filter { it.letters.isNotEmpty() }.forEach { lesson ->
            val met = lesson.id in env.store.finished
            Text(tr(lesson.title), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lesson.letters.forEach { l ->
                    Surface({ open = l to lesson; lesson.words.firstOrNull { l.glyph in it.written(script) }?.let { env.speaker.say(it.line) } }, Modifier.widthIn(min = 72.dp), shape = RoundedCornerShape(14.dp),
                        color = if (met) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(10.dp).widthIn(max = 120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Written(shown(l), script, 28)
                            if (roman || script == Script.NASTALIQ) Text(l.plain(roman), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center) else Urdu(l.other, 15)
                        }
                    }
                }
            }
        }
    }
}

/** Whole lines in one script, each read aloud three times: once slowly, with the answer to check against, and then for flow. */
@Composable fun LinesScreen(env: Env, script: Script) {
    val s = env.store
    val lessons = env.content.lessons.getValue(script)
    val lines = remember { Reading.lines(env.content.phrases.values, script, Reading.met(lessons, s.finished)).map { env.you(it.line) } }
    var at by remember { mutableIntStateOf(0) }
    var round by remember(at) { mutableIntStateOf(1) }
    var checked by remember(at, round) { mutableStateOf(false) }
    val since = remember(at, round) { TimeSource.Monotonic.markNow() }
    val times = remember { mutableStateMapOf<Pair<Int, Int>, Float>() }
    CountTime(s, at to round)
    val line = lines.getOrNull(at)
    if (line == null) {
        LaunchedEffect(Unit) { s.finish("lines:${script.id}"); env.teach("lesson-end") }
        // Only lines read all the way through can be compared.
        val whole = lines.indices.filter { (it to Reading.ROUNDS) in times }
        Page("Read whole lines", env, 1f, bottom = { Primary("Finish", onClick = env.back) }) {
            Text(tr("Lines read: %d", lines.size), style = MaterialTheme.typography.titleLarge)
            if (whole.isNotEmpty()) Text(tr("First reading %s, last reading %s", clock(whole.sumOf { times.getValue(it to 1).toDouble() }.toFloat()), clock(whole.sumOf { times.getValue(it to Reading.ROUNDS).toDouble() }.toFloat())), style = MaterialTheme.typography.bodyLarge)
            Quiet("Reading the same lines again is what makes reading quick.")
        }
        return
    }
    LaunchedEffect(at, round) { env.teach(listOf("line", "line-2", "line-3")[round - 1]) }
    Page("Read whole lines", env, (at + (round - 1f) / Reading.ROUNDS) / lines.size, bottom = {
        if (!checked) Primary(if (round == 1) "Check" else "I've read it") { times[at to round] = since.elapsedNow().inWholeMilliseconds / 1000f; checked = true; env.speaker.say(line) }
        else if (round < Reading.ROUNDS) { Primary("Read it again") { round++ }; TextButton({ at++ }, Modifier.fillMaxWidth()) { Text(tr("Next line")) } }
        else Primary("Next line") { at++ }
    }) {
        Quiet(when (round) { 1 -> "Read it aloud, then check yourself."; 2 -> "Once more, a little smoother."; else -> "Last time, the way you'd say it to a friend." })
        Panel { Written(if (script == Script.NASTALIQ) line.ur else line.hi, script, 32, Modifier.fillMaxWidth()) }
        if (checked) {
            Quiet((1..round).mapNotNull { times[at to it] }.joinToString(" → ") { clock(it) })
            Listen(env, line)
            Panel { Scripts(line, Settings(showUr = script == Script.DEVANAGARI && !env.settings.romanFor(script), showHi = script == Script.NASTALIQ && !env.settings.romanFor(script), urduOnly = env.settings.urduOnly)) }
        }
    }
}
