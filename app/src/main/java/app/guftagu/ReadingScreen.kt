package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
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
    val lessons = env.content.lessons.getValue(script)
    Text(tr("Learn to read"), style = MaterialTheme.typography.headlineMedium)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        Script.entries.forEachIndexed { i, x -> SegmentedButton(script == x, { env.script = x }, SegmentedButtonDefaults.itemShape(i, Script.entries.size), Modifier.heightIn(min = 56.dp)) {
            if (x == Script.NASTALIQ) Urdu("نستعلیق", 17) else Text("देवनागरी", fontFamily = Mukta, fontSize = 17.sp) } }
    }
    Quiet("You already know these words by ear. Learn to recognise them on the page, a few letters at a time.")
    // Until it has been answered, or a lesson shows there's no need. Afterwards it's in Settings.
    if (env.settings.learning.size == 2 && env.content.lessons.values.flatten().none { it.id in s.finished }) Panel(color = MaterialTheme.colorScheme.primaryContainer) { ReadsPicker(env) }
    key(script) {
        val letters = lessons.flatMap { l -> l.letters.map { it to (l.id in s.finished) } }
        Entry("All the letters", null, tr("Met %d of %d. Tap one to hear it in a word.", letters.count { it.second }, letters.size), false) { open("letters:$script") }
        val hard = lessons.flatMap { it.words }.map { it.written(script) }.distinct().count { it in s.scriptMisses }
        if (hard > 0 || lessons.any { it.id in s.finished }) Entry("Mixed practice", null, if (hard > 0) tr("%d tricky words come first", hard) else tr("Words from the lessons you've finished"), false) { open("${script.id}:-1") }
        val ready = Reading.readable(env.content.phrases.values, script, Reading.met(lessons, s.finished)).size >= Reading.LINES
        Entry("Read whole lines", null, tr(if (ready) "Six lines made only of letters you've met" else "Six short lines. After more lessons they'll use only letters you've met."), s.finished["lines:${script.id}"] == s.day()) { open("lines:$script") }
        lessons.forEach { l -> Panel(onClick = { open(l.id) }) { Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${l.index + 1}. ${tr(l.title)}", style = MaterialTheme.typography.titleMedium)
                Written(l.letters.joinToString("  ") { shown(it) }.ifEmpty { l.words[0].written(script) }, script, 20, color = MaterialTheme.colorScheme.primary)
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
    val words = remember { lesson?.words ?: Reading.mixed(lessons, s.finished, s.scriptMisses) }
    val tasks = remember { mutableStateListOf<ReadTask>().apply { addAll(Reading.tasks(lesson?.letters.orEmpty(), words)) } }
    var started by remember { mutableStateOf(lesson == null) }
    var count by remember { mutableIntStateOf(0) }
    var wrong by remember { mutableIntStateOf(0) }
    val title = lesson?.title ?: "Mixed practice"
    CountTime(s, count to started)
    if (!started) {
        Page(title, env, 0f, bottom = { Primary("Start reading") { started = true } }) {
            if (lesson!!.tip.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.primaryContainer) { Text(tr(lesson.tip), style = MaterialTheme.typography.bodyLarge) }
            lesson.letters.forEach { LetterPanel(env, it, lesson) }
            if (lesson.letters.isEmpty()) lesson.words.forEach { WordRow(it, script, roman) }
        }
        return
    }
    val task = tasks.firstOrNull()
    if (task == null) {
        LaunchedEffect(Unit) { if (lesson != null) s.finish(lesson.id) }
        Page(title, env, 1f, bottom = { Primary("Finish", onClick = env.back) }) {
            Text(if (wrong == 0) tr("Everything right first time") else tr("Finished, with %d to look at again", wrong), style = MaterialTheme.typography.titleLarge)
            if (wrong > 0) Quiet("Missed words come first in Mixed practice.")
            words.forEach { WordRow(it, script, roman) }
        }
        return
    }
    key(count) {
        var picked by remember { mutableStateOf<String?>(null) }
        val options = remember { if (task.kind == Kind.LETTER) Reading.sounds(task.letter!!, lessons.flatMap { it.letters }).map { it.plain(roman) }
            else Reading.lookAlikes(task.word!!, script, all).map { if (task.kind == Kind.READ) it.plain(script, roman) else it.written(script) } }
        val right = when (task.kind) { Kind.LETTER -> task.letter!!.plain(roman); Kind.READ -> task.word!!.plain(script, roman); Kind.HEAR -> task.word!!.written(script) }
        val ear = task.kind == Kind.HEAR && env.speaker.audible
        LaunchedEffect(Unit) { if (ear) env.speaker.say(task.word!!.line) }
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
                task.word?.let { s.scriptAnswer(it.written(script), o == right); env.speaker.say(it.line) }
            } }
        }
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

/** Whole lines in one script, read aloud and checked by the learner. */
@Composable fun LinesScreen(env: Env, script: Script) {
    val s = env.store
    val lessons = env.content.lessons.getValue(script)
    val lines = remember { Reading.lines(env.content.phrases.values, script, Reading.met(lessons, s.finished)).map { env.you(it.line) } }
    var at by remember { mutableIntStateOf(0) }
    var good by remember { mutableIntStateOf(0) }
    var checked by remember(at) { mutableStateOf(false) }
    CountTime(s, at)
    val line = lines.getOrNull(at)
    if (line == null) {
        LaunchedEffect(Unit) { s.finish("lines:${script.id}") }
        Page("Read whole lines", env, 1f, bottom = { Primary("Finish", onClick = env.back) }) { Text(tr("You read %d of %d lines", good, lines.size), style = MaterialTheme.typography.titleLarge) }
        return
    }
    Page("Read whole lines", env, at / lines.size.toFloat(), bottom = {
        if (!checked) Primary("Check") { checked = true; env.speaker.say(line) }
        else { Primary("I read it") { good++; at++ }; TextButton({ at++ }, Modifier.fillMaxWidth()) { Text(tr("Not quite")) } }
    }) {
        Quiet("Read it aloud, then check yourself.")
        Panel { Written(if (script == Script.NASTALIQ) line.ur else line.hi, script, 32, Modifier.fillMaxWidth()) }
        if (checked) {
            Listen(env, line)
            Panel { Scripts(line, Settings(showUr = script == Script.DEVANAGARI && !env.settings.romanFor(script), showHi = script == Script.NASTALIQ && !env.settings.romanFor(script), urduOnly = env.settings.urduOnly)) }
        }
    }
}
