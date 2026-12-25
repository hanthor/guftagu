package app.guftagu

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.withContext

/** For fields the learner writes in: the text runs the way its own script does. */
@Composable fun freeText() = LocalTextStyle.current.copy(textDirection = TextDirection.Content, fontSize = 18.sp, lineHeight = 30.sp)

/** What the learner wrote, in whichever script they chose. */
@Composable fun Written(text: String, modifier: Modifier = Modifier) =
    if (text.any { it in '\u0600'..'\u06FF' }) Urdu(text, 22, modifier.fillMaxWidth()) else Text(text, modifier, style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Content), fontFamily = Mukta, lineHeight = 28.sp)

@Composable private fun meaning(env: Env, word: Line, line: Line): Meaning {
    val words = LocalTongue.current.words; val book = env.book()
    return remember(word, line, book) { Meanings.of(word, line, env.content, words, env.settings.feminine, book) }
}

/** What the app knows about a word. Simple words come first and English after, but the learner can go straight to either. [all] shows everything at once. [here] is whether [line] is the one on the screen. */
@Composable fun MeaningSteps(env: Env, word: Line, line: Line, all: Boolean = false, here: Boolean = true, steps: Steps = remember(word) { Steps(all, all) }) {
    val m = meaning(env, word, line)
    val only = env.settings.urduOnly
    val mine = env.store.kept[Kept.id(word)]
    val simple = steps.simple; val english = steps.english
    val hasEnglish = !only && (m.english.isNotEmpty() || m.found != null || m.part != null || m.phrase != null || m.lineEnglish.isNotEmpty())
    val hasMine = mine != null && mine.meaning.isNotEmpty()
    if (hasMine) { Quiet("You wrote"); Written(mine!!.meaning) }
    if (simple) {
        m.simple?.let { Quiet("In simpler words"); Scripts(it, env.settings, big = false); Listen(env, it) }
        if (m.also.isNotEmpty()) { Quiet("Also said"); Others(env, m.also) }
        m.plainLine?.let { Quiet(if (here) "The whole line, in simpler words" else "The line you met it in, in simpler words"); Scripts(it, env.settings, big = false); Listen(env, it) }
    }
    if (english && hasEnglish) {
        if (m.english.isNotEmpty()) Text(m.english, style = MaterialTheme.typography.titleMedium)
        m.found?.let { f -> Senses(f, first = m.english.isEmpty()) }
        if (m.found == null && m.english.isEmpty() && !hasMine) Quiet("The app has no meaning for this word on its own. This may help:")
        m.part?.let { Quiet("It's part of"); Scripts(it, env.settings, big = false); Listen(env, it) }
        if (m.lineEnglish.isNotEmpty()) { Quiet(if (here) "The whole line means" else "The line you met it in means"); Text(m.lineEnglish, style = MaterialTheme.typography.bodyLarge) }
        if (!m.exact) m.phrase?.let { p -> Quiet("The same word in a phrase"); Scripts(p.line, env.settings, big = false); Listen(env, p.line); if (Meanings.explains(p.line.note, word.ro.lowercase())) Quiet(p.line.note) }
    }
    if (!m.hint && !hasEnglish && !hasMine) Quiet(if (env.book() == null) "One moment…" else if (m.found != null) "Guess from the lines here. The app has no other word for it." else "The app has no meaning for this word yet. Guess from the line, or look it up.")
    // With the English open, another word for it is no longer a hint.
    val more = !simple && (m.simple != null || m.plainLine != null || m.also.isNotEmpty() && !english)
    if (more || !english && hasEnglish) {
        if (!simple && !english && line.ur != word.ur) Quiet("Guess from the line first. Then check.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (more) OutlinedButton({ steps.simple = true }) { Text(tr(if (m.simple != null || m.plainLine != null) "Show it in simple words" else "Show another word for it")) }
            if (!english && hasEnglish) OutlinedButton({ steps.english = true }) { Text(tr("Show the English")) }
        }
    }
}

/** Opens the word in something else on the phone, or on a website. Only ever by a tap, and only the word goes. */
@Composable fun LookUp(env: Env, word: Line) {
    val links = LocalUriHandler.current
    val set = env.settings
    val text = if (set.showUr && !(set.lean == "hi" && set.showHi) || word.hi.isEmpty()) word.ur else word.hi
    val app = remember(text) { env.phone.lookUp(text) }
    var failed by remember { mutableStateOf(false) }
    // With No English on, the dictionary is in the language of the word too.
    val page = "https://" + (if (!set.urduOnly) "en" else if (text != word.ur) "hi" else if (text.any(Bengali::has)) "bn" else "ur") + ".wiktionary.org/wiki/" + encoded(text)
    fun go(open: () -> Unit) { env.speaker.stop(); env.clips.stop(); failed = runCatching(open).isFailure }
    Text(tr("Look it up"), style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (app != null) OutlinedButton({ go(app) }) { Text(tr("In another app")) }
        OutlinedButton({ go { links.openUri(page) } }) { Text(tr("On Wiktionary")) }
    }
    Quiet(if (failed) "Nothing on this phone could open that link." else "This opens outside Guftagu and passes on this one word.")
}

/** The line a word stood in, or one like it from someone else, to be heard. The text waits until asked for. */
@Composable fun Heard(env: Env, word: Line, line: Line, from: Example?, text: Boolean, mark: IntRange? = Examples.spot(line.ur, word.ur)) {
    // A line can be long, so it can be heard from the word itself, unless that's how it starts.
    val then = remember(from, mark) { mark?.let { from?.segment?.whenSaid(it) }?.minus(LEAD)?.takeIf { it > from!!.segment.start + 0.5f } }
    if (from != null) { PlayBar(env, from.clip, from.segment.start, from.segment.end, alone = false, word = then); Quiet(who(from.clip)) } else Listen(env, line)
    if (text) CompositionLocalProvider(LocalSaid provides from) { Scripts(line, env.settings, big = false, english = false, mark = mark) }
}

/** Someone else saying a kept word; the second value is false while still looking. */
@Composable private fun elsewhere(env: Env, k: Kept): Pair<Example?, Boolean> {
    val turn = (env.store.memory[k.card]?.reps ?: 1) - 1
    val found by produceState<Pair<Example?, Boolean>>(null to false, k.id, env.packs.loaded) {
        val clips = env.clipsBuiltIn + env.library; val aim = Ladder.aim(env.content, env.library, env.store)
        value = withContext(slowly) { Examples.elsewhere(k, clips, env.content.common, aim.words, turn) } to true
    }
    return found
}
internal fun Env.source(k: Kept) = Examples.source(k, clip(k.clip)?.takeIf { it.id !in store.hidden })

/** A kept word in Recall. */
@Composable fun WordRecall(env: Env, k: Kept, card: Card, progress: Float, grade: (Grade) -> Unit) {
    val s = env.store
    val cue = remember { k.cue(s.memory[k.card], s.day()) }
    val (other, looked) = elsewhere(env, k)
    val gap = remember { if (cue == Cue.OWN) k.gap() else null }
    // Nobody else may say it in the recordings on this phone.
    val from = if (cue == Cue.ELSEWHERE && other != null) other else env.source(k)
    val line = if (cue == Cue.ELSEWHERE && other != null) other.segment.line else k.line
    var open by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf(false) }
    val m = meaning(env, k.word, k.line)
    val own = k.own
    val p = env.clips
    LaunchedEffect(looked) {
        if (cue == Cue.ELSEWHERE && !looked || open) return@LaunchedEffect
        env.teach("word") { when {
            cue != Cue.OWN -> if (from != null) p.play(from.clip, from.segment.start, from.segment.end) else env.speaker.say(line, after = true)
            // The recording holds the word, so it would give the gap away.
            own!!.voice && gap == null -> env.voiceNote.play(k.file)
        } }
    }
    DisposableEffect(Unit) { onDispose { p.stop(); env.voiceNote.stop() } }
    Page("A word you kept", env, progress, bottom = {
        if (!open) Primary(if (gap != null) "Show the word" else "Show meaning") { open = true; p.stop() }
        else { Quiet(if (gap != null) "Did you remember it?" else "Did you know what it means?"); Grades(env, card, grade) }
    }) {
        // The answer goes first, so that it's in sight on a small screen.
        if (open) Panel { Scripts(k.word, s.settings, english = false); MeaningSteps(env, k.word, k.line, all = true, here = line == k.line && cue != Cue.OWN); if (!m.exact) MyMeaning(env, k); Listen(env, k.word) }
        Panel {
            if (cue == Cue.OWN) {
                Quiet(if (gap != null && !open) "Your own sentence. Which word is missing?" else "Your own sentence")
                if (own!!.text.isNotEmpty()) Written(if (open || gap == null) own.text else gap)
                if (own.voice && (open || gap == null)) PlayMine(env, k.file, "Hear my sentence")
            }
            if (!open && gap == null) { if (cue == Cue.OWN) HorizontalDivider(); Scripts(k.word, s.settings, english = false) }
            if (cue != Cue.OWN) {
                if (!open) HorizontalDivider()
                if (cue == Cue.ELSEWHERE && !looked) Quiet("One moment…")
                else {
                    if (!open) Quiet(if (cue == Cue.LINE) "Listen to the line you met it in. What does it mean there?" else if (other != null) "Now someone else says it. What does it mean?" else "Listen once more. What does it mean?")
                    val shown = open || text || from == null && !env.speaker.audible || p.failed
                    Heard(env, k.word, line, from, shown)
                    if (!shown) TextButton({ text = true }) { Text(tr("Show the text")) }
                }
            } else if (!open && gap == null) Quiet("What does it mean?")
            if (!open) {
                if (gap != null) { // The meaning is the hint, since the word is what's wanted.
                    if (hint) { if (k.meaning.isNotEmpty()) Written(k.meaning) else if (m.simple != null) Scripts(m.simple!!, s.settings, big = false) else if (m.also.isNotEmpty()) Others(env, m.also) else if (!s.settings.urduOnly && m.short.isNotEmpty()) Text(m.short) else Quiet(tr("Starts: %s …", (if (s.settings.roman) k.word.ro else if (s.settings.showHi) k.word.hi else k.word.ur).take(2))) }
                    else TextButton({ hint = true }) { Text(tr("Give me a hint")) }
                } else if (hint) { m.simple?.let { Scripts(it, s.settings, big = false) }; if (m.also.isNotEmpty()) Others(env, m.also); m.plainLine?.let { Scripts(it, s.settings, big = false) } }
                else if (m.hint) TextButton({ hint = true }) { Text(tr("Give me a hint")) }
            }
        }
        if (open) {
            if (cue == Cue.OWN && other != null) Panel { Quiet("And someone else saying it"); Heard(env, k.word, other.segment.line, other, true) }
            ScriptPicker(s)
        }
    }
}

/** The learner's own meaning for a word, to write or change. */
@Composable private fun MyMeaning(env: Env, k: Kept) {
    var edit by rememberSaveable(k.id) { mutableStateOf(false) }
    var text by rememberSaveable(k.id, k.meaning) { mutableStateOf(k.meaning) }
    if (!edit) OutlinedButton({ edit = true }) { Text(tr(if (k.meaning.isEmpty()) "Write a meaning myself" else "Change my meaning")) }
    else {
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("What it means, in any language")) })
        Button({ env.store.mean(k.id, text); edit = false }) { Text(tr("Save it")) }
    }
}

@Composable fun PlayMine(env: Env, name: String, label: String) {
    val v = env.voiceNote
    val on = v.playing == name
    OutlinedButton({ env.speaker.stop(); env.clips.stop(); if (on) v.stop() else v.play(name) }) {
        Icon(if (on) Icons.Filled.Stop else Icons.Filled.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(tr(if (on) "Stop" else label))
    }
    if (v.failed == name) Quiet("This recording isn't on the phone any more.")
}

/** Asks for a sentence about the learner's own life with [k], to write or say. */
@Composable fun OwnSentence(env: Env, k: Kept, done: () -> Unit) {
    val v = env.voiceNote
    var text by rememberSaveable(k.id) { mutableStateOf(k.own?.text ?: "") }
    var fresh by remember { mutableStateOf(false) }
    var old by rememberSaveable { mutableStateOf(k.own?.voice == true) }
    Teach(env, "own")
    DisposableEffect(Unit) { onDispose { v.stop() } }
    fun save() {
        if (v.recording) fresh = v.stopRecording()
        val voice = fresh && v.keep(OWN, k.file)
        if (!old && !voice) v.delete(k.file)
        env.store.own(k.id, text, voice || old); done()
    }
    Page("Your own sentence", env, bottom = {
        Primary("Keep my sentence", enabled = text.isNotBlank() || fresh || old || v.recording) { save() }
        TextButton({ v.stop(); done() }, Modifier.fillMaxWidth()) { Text(tr("Not now")) }
    }) {
        Panel { Scripts(k.word, env.settings, english = false); Listen(env, k.word); if (k.meaning.isNotEmpty()) Written(k.meaning) }
        Text(tr("Use this word to say something true about your own life."), style = MaterialTheme.typography.titleMedium)
        Quiet("Something you did this week, someone you know, or something you like. It comes back tomorrow in place of the line.")
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), textStyle = freeText(), label = { Text(tr("Write it, in any script")) }, minLines = 2)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ if (v.recording) fresh = v.stopRecording() else env.withMic { env.speaker.stop(); fresh = false; v.record(OWN) } }) {
                Icon(if (v.recording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                Text(tr(if (v.recording) "Stop" else if (fresh || old) "Say it again" else "Or say it"))
            }
            if (!v.recording && (fresh || old)) PlayMine(env, if (fresh) OWN else k.file, "Hear my sentence")
            if (!v.recording && (fresh || old)) TextButton({ v.stop(); fresh = false; old = false }) { Text(tr("Leave out the recording")) }
        }
        Quiet("Your recording stays on this phone.")
    }
}
/** Where a sentence is recorded until it's kept. */
private const val OWN = "own"

/** When a kept word comes back. */
@Composable private fun back(env: Env, k: Kept) = back(env, k.card, k.day)
@Composable internal fun back(env: Env, card: String, day: Long): String {
    val m = env.store.memory[card]; val today = env.store.day()
    return when {
        m == null && day >= today -> tr("Comes back tomorrow")
        m == null -> tr(if (env.settings.newPerDay == 0) "Waiting: new cards are turned off in Progress" else "Waiting for its turn in Recall")
        m.due <= today -> tr("Ready in Recall")
        m.due == today + 1 -> tr("Comes back tomorrow")
        else -> tr("Comes back in %d days", m.due - today)
    }
}

/** The words the learner has kept, newest first, for the Library. */
@Composable fun MyWords(env: Env, open: (String) -> Unit) {
    val all = env.store.kept.values.sortedWith(compareBy({ -it.day }, { it.id }))
    if (all.isEmpty()) {
        Text(tr("No words yet"), style = MaterialTheme.typography.titleLarge)
        Quiet(if (env.course) "Press and hold any word, in a recording, a story or a phrase, and choose Keep this word. It will come back in Recall from the next day." else "Press and hold any word in a recording, and choose Keep this word. It will come back in Recall from the next day.")
    } else {
        Quiet(if (all.size == 1) "The word you kept. It comes back in Recall." else tr("%d words you kept. They come back in Recall, a few a day.", all.size))
        TrackEntry(env, open)
        all.forEach { k -> Panel(onClick = { open("word:${k.id}") }) {
            Scripts(k.word, env.settings, big = false, english = false)
            val m = meaning(env, k.word, k.line)
            if (k.meaning.isNotEmpty()) Written(k.meaning) else if (!env.settings.urduOnly && m.short.isNotEmpty()) Text(m.short, style = MaterialTheme.typography.bodyMedium)
            Quiet(back(env, k))
        } }
    }
}

/** One kept word: where it came from, what it means, and the learner's sentence. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable fun WordScreen(env: Env, id: String) {
    val s = env.store
    val k = s.kept[id]
    if (k == null) { LaunchedEffect(Unit) { env.back() }; return }
    var making by rememberSaveable { mutableStateOf(false) }
    var sure by remember { mutableStateOf(false) }
    if (making) { BackHandler { making = false }; OwnSentence(env, k) { making = false }; return }
    DisposableEffect(Unit) { onDispose { env.clips.stop(); env.voiceNote.stop() } }
    Page("A word you kept", env) {
        Panel { Scripts(k.word, s.settings, english = false); Listen(env, k.word); Quiet(back(env, k)) }
        if (Content.words(k.line.ur) != Content.words(k.word.ur)) Panel { Text(tr("Where you met it"), style = MaterialTheme.typography.titleMedium); Heard(env, k.word, k.line, env.source(k), true) }
        Panel { Text(tr("What it means"), style = MaterialTheme.typography.titleMedium); MeaningSteps(env, k.word, k.line); MyMeaning(env, k); TextButton({ env.ask(Asked(k.word, k.line, env.source(k))) }, contentPadding = PaddingValues(0.dp)) { Text(tr("More about this word")) } }
        Panel { LookUp(env, k.word) }
        Panel {
            Text(tr("Your own sentence"), style = MaterialTheme.typography.titleMedium)
            k.own?.let { if (it.text.isNotEmpty()) Written(it.text); if (it.voice) PlayMine(env, k.file, "Hear my sentence") } ?: Quiet("Once you know a word, using it about your own life helps it stay.")
            OutlinedButton({ env.speaker.stop(); making = true }) { Text(tr(if (k.own == null) "Make a sentence" else "Change it")) }
        }
        ScriptPicker(s)
        TextButton({ sure = true }) { Text(tr("Remove this word")) }
    }
    if (sure) AlertDialog({ sure = false }, title = { Text(tr("Remove this word?")) }, text = { Text(tr("Your meaning, your sentence and its recording go too.")) },
        confirmButton = { TextButton({ sure = false; env.voiceNote.delete(k.file); s.drop(id) }) { Text(tr("Remove")) } },
        dismissButton = { TextButton({ sure = false }) { Text(tr("Cancel")) } })
}

/** Keeps a word asked about, or says that it's kept. */
@Composable fun KeepButton(env: Env, a: Asked, head: Headword? = null, seeAll: (() -> Unit)? = null) {
    // One kept in another form counts as kept.
    val book = env.book(); val same = remember(head, book, env.store.kept.size) { if (head == null) null else env.store.kept.values.find { book?.find(it.word)?.head == head }?.id }
    val id = Kept.id(a.word).let { if (it in env.store.kept) it else same ?: it }
    if (id.length <= 2) return
    if (id !in env.store.kept) Primary("Keep this word") { env.store.keep(Kept(a.word, a.line, env.store.day(), a.from?.clip?.id ?: "", a.from?.segment?.start ?: 0f)) }
    else {
        FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
            Column { Text(tr("Kept in My words."), style = MaterialTheme.typography.titleMedium); Quiet(back(env, env.store.kept.getValue(id))) }
            if (seeAll != null) TextButton(seeAll) { Text(tr("See my words")) }
        }
    }
}
