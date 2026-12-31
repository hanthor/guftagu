package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** What the helper reads about new words. They may know no English. */
internal object NewWordSay {
    val MARK = Line("کوئی نیا لفظ آئے تو تصویر میں اسی جگہ چھو دیجیے۔", "कोई नया शब्द आए तो तस्वीर में उसी जगह छू दीजिए।", "koi naya lafz aae to tasveer mein usi jagah chhoo deejiye.", "When a new word comes up, tap that place in the picture.")
    val ADD = Line("نیا لفظ", "नया शब्द", "naya lafz", "New word")
    val TITLE = Line("آج کے نئے لفظ", "आज के नए शब्द", "aaj ke nae lafz", "Today's new words")
    val SAY = Line("یہ نیا لفظ بولیے، پھر ایک ایسا جملہ جس سے اس کا مطلب سمجھ آ جائے، اور پھر وہی لفظ ایک بار اور۔", "यह नया शब्द बोलिए, फिर एक ऐसा वाक्य जिससे उसका मतलब समझ आ जाए, और फिर वही शब्द एक बार और।",
        "yeh naya lafz boliye, phir ek aisa jumla jis se us ka matlab samajh aa jaae, aur phir vahi lafz ek baar aur.", "Say this new word, then a sentence that shows what it means, and then the word once more.")
    val RECORD = Line("ریکارڈ کیجیے", "रिकॉर्ड कीजिए", "record keejiye", "Record")
    val AGAIN = Line("پھر سے ریکارڈ کیجیے", "फिर से रिकॉर्ड कीजिए", "phir se record keejiye", "Record again")
    val STOP = Line("ریکارڈنگ روکیے", "रिकॉर्डिंग रोकिए", "recording rokiye", "Stop recording")
    val DONE = Line("سب لفظ ریکارڈ ہو گئے۔ شکریہ!", "सब शब्द रिकॉर्ड हो गए। धन्यवाद!", "sab lafz record ho gae. shukriya!", "All the words are recorded. Thank you!")
    val TROUBLE = Line("ریکارڈنگ نہیں ہو سکی۔ پھر سے کوشش کیجیے۔", "रिकॉर्डिंग नहीं हो सकी। फिर से कोशिश कीजिए।", "recording nahin ho saki. phir se koshish keejiye.", "It couldn't be recorded. Please try again.")
}

/** One picture of a story with the numbers of its new words on it, each where it was tapped. */
@Composable internal fun MarkedPage(env: Env, page: String, marks: List<Pair<Int, WordMark>>, says: String, modifier: Modifier = Modifier, onSpot: ((Float, Float) -> Unit)? = null) {
    val spot by rememberUpdatedState(onSpot)
    val over: @Composable BoxScope.() -> Unit = {
        // Measured from the left in every language: a picture doesn't turn round.
        BoxWithConstraints(Modifier.matchParentSize().testTag(page).then(if (onSpot == null) Modifier else Modifier.pointerInput(page) { detectTapGestures { spot?.invoke((it.x / size.width).coerceIn(0f, 1f), (it.y / size.height).coerceIn(0f, 1f)) } }), AbsoluteAlignment.TopLeft) {
            marks.filter { it.second.spotted }.forEach { (n, m) ->
                Dot(n, Modifier.absoluteOffset((maxWidth * m.x - DOT / 2).coerceIn(0.dp, maxWidth - DOT), (maxHeight * m.y - DOT / 2).coerceIn(0.dp, maxHeight - DOT)))
            }
        }
    }
    if (page.startsWith("covers/")) Whole(env, page, says, over)
    else Box(modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp))) { Photo(env, page, Modifier.matchParentSize(), says); over() }
}

private val DOT = 30.dp
@Composable private fun Dot(n: Int, modifier: Modifier = Modifier) = Box(modifier.size(DOT).background(MaterialTheme.colorScheme.secondary, CircleShape), Alignment.Center) {
    Text("$n", color = MaterialTheme.colorScheme.onSecondary, style = MaterialTheme.typography.labelLarge)
}

/** The picture being talked about: a tap on it numbers a new word there. [reads] is the helper's script on the helper's own phone, or null for the learner's words. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun NewWordPicture(env: Env, page: String, marks: List<WordMark>, reads: String?, change: (List<WordMark>) -> Unit) {
    val here = NewWords.on(page, marks); val room = marks.size < NewWords.MOST
    fun add(x: Float, y: Float) = change(NewWords.add(marks, WordMark(page, x, y)))
    MarkedPage(env, page, here, if (reads == null) tr("Picture %d", 1) else "1", onSpot = if (room) ::add else null)
    if (reads == null) Quiet("A new word? Tap where it is in the picture, and it gets a number.") else Helper(NewWordSay.MARK, reads, false)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        here.forEach { (n, _) ->
            val label = if (reads == null) tr("Take away new word %d", n) else "✕ $n"
            InputChip(true, { change(NewWords.remove(marks, n)) }, { Text("$n") }, Modifier.semantics { contentDescription = label }, trailingIcon = { Icon(Icons.Filled.Close, null, Modifier.size(18.dp)) })
        }
        // For a word that is nowhere to be seen, such as "yesterday", and for whoever can't tap a place.
        if (room) AssistChip({ add(-1f, -1f) }, { if (reads == null) Text(tr("Add a word you can't point at")) else Helper(NewWordSay.ADD, reads, false, false) })
    }
}

/** The end of a session: the helper goes through the numbers and records each. [saved] are those done, to play back, and [keep] takes a new one.
 * [on] is the number being recorded, or 0: the page has other things to record with the same microphone, and must know whose turn it is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun RecordNewWords(env: Env, marks: List<WordMark>, reads: String, saved: Map<Int, Clip>, on: Int, turn: (Int) -> Unit, busy: Boolean = false, keep: (Int, AudioImport) -> Unit) {
    val rec = env.storyRecorder
    var at by rememberSaveable(marks.size) { mutableIntStateOf(1) }
    var trouble by remember { mutableStateOf(false) }
    val mark = marks.getOrNull(at - 1) ?: return
    Text(NewWordSay.TITLE.read(reads), style = MaterialTheme.typography.titleMedium)
    if (marks.size > 1) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        marks.indices.forEach { i -> FilterChip(at == i + 1, { at = i + 1; trouble = false }, { Text(if (i + 1 in saved) "${i + 1} ✓" else "${i + 1}") }, enabled = !rec.recording) }
    }
    if (!mark.spotted) Dot(at)
    MarkedPage(env, mark.page, listOf(at to mark), "$at")
    Helper(NewWordSay.SAY, reads, false)
    Hear(env, NewWordSay.SAY, reads)
    if (rec.recording && on == at) {
        Text(clock(rec.elapsedSeconds), style = MaterialTheme.typography.titleMedium)
        Button({
            val n = at
            rec.stop { r ->
                turn(0); trouble = r.isFailure
                // On to the next that has none yet.
                r.onSuccess { keep(n, it); at = (n + 1..marks.size).firstOrNull { it !in saved } ?: (1..<n).firstOrNull { it !in saved } ?: n }
            }
        }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Icon(Icons.Filled.Stop, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Helper(NewWordSay.STOP, reads, false, false) }
    } else if (rec.available) {
        OutlinedButton({
            env.withMic {
                env.speaker.stop(); env.clips.stop(); env.voiceNote.stop(); trouble = false; turn(at)
                if (!rec.start { trouble = true; turn(0) }) turn(0)
            }
        }, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = !rec.recording && !busy) {
            Icon(Icons.Filled.FiberManualRecord, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Helper(if (at in saved) NewWordSay.AGAIN else NewWordSay.RECORD, reads, false, false)
        }
        saved[at]?.let { c -> FilledTonalButton({ env.speaker.stop(); env.clips.play(c) }) { Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Helper(Say.LISTEN, reads, false, false) } }
    }
    if (trouble) Helper(NewWordSay.TROUBLE, reads, false)
    if (marks.indices.all { it + 1 in saved }) Helper(NewWordSay.DONE, reads, false)
}

/** The way in to the new words of one session, for the learner. */
@Composable internal fun NewWordsEntry(env: Env, words: List<PrivateStory>, open: (String) -> Unit) {
    val first = words.firstOrNull()?.newWord ?: return
    Entry("New words from a picture story", null, tr("Words: %d", words.size), words.all { NewWords.key(it.id) in env.store.finished }, Pic(env, "voices")) { open("${NewWords.PAGE}:${first.set}") }
}

/** The learner hears each new word in its sentence and points at the page it came from. */
@Composable fun NewWordsScreen(env: Env, set: String) {
    val s = env.store; val p = env.clips
    // Settled on opening, so that nothing changes under the learner.
    val words = remember(set) { NewWords.of(env.privateLibrary.stories, set) }
    if (words.isEmpty()) { Page("New words from a picture story", env) { Quiet("These recordings aren't on this phone any more.") }; return }
    val clips = remember(words) { words.associate { it.newWord!!.number to it.toClip() } }
    val marks = remember(words) { words.map { it.newWord!!.number to it.newWord!!.mark } }
    val seed = rememberSaveable(set) { Random.nextInt() }
    var taps by rememberSaveable(set) { mutableStateOf("") }
    val hunt = remember(words, seed, taps) { taps.lines().filter { it.isNotEmpty() }.fold(WordHunt.of(words.map { it.newWord!! }, seed)) { h, t -> h.answer(t) } }
    var chosen by rememberSaveable(taps) { mutableStateOf<String?>(null) }
    var sure by remember { mutableStateOf(false) }
    val word = hunt.word
    fun play(n: Int) { env.speaker.stop(); p.play(clips.getValue(n)) }
    LaunchedEffect(taps) { if (word != null && chosen == null) play(word.number) }
    DisposableEffect(Unit) { onDispose { p.stop() } }
    CountTime(s, taps, 90)
    // Each question, and the end, from the top: the last answer may have been far down.
    val top = rememberLazyListState()
    LaunchedEffect(taps) { top.scrollToItem(0) }

    Page("New words from a picture story", env, hunt.done.toFloat() / (hunt.done + hunt.left), bottom = {
        if (word == null) Primary("Finish") { p.stop(); words.forEach { s.finish(NewWords.key(it.id)) }; env.back() }
        else Primary("Next", enabled = chosen != null) { p.stop(); taps = "$taps\n${chosen!!}".trim() }
    }, at = top) {
        if (word == null) {
            Text(tr("You found %d of %d by ear", hunt.found.size, words.size), style = MaterialTheme.typography.headlineSmall)
            Quiet("Here they are in the order they came up. Tap a picture to hear its word again.")
            marks.chunked(2).forEach { two -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                two.forEach { (n, m) -> PageTile(env, m.page, listOf(n to m), tr("New word %d", n), Modifier.weight(1f), n) { play(n) } }
                if (two.size == 1) Spacer(Modifier.weight(1f))
            } }
            TextButton({ sure = true }) { Text(tr("Delete these recordings")) }
        } else {
            val right = hunt.right(word); val clip = clips.getValue(word.number)
            Text(tr(if (hunt.byPage) "Listen. Which picture is it from?" else "Listen. Which number is it?"), style = MaterialTheme.typography.titleLarge)
            key(taps) { PlayBar(env, clip, label = "Play again") }
            chosen?.let { Quiet(if (it == right) "Yes, that's the one." else "It was the marked one. Listen once more.") }
            fun choose(c: String) { if (chosen == null) { chosen = c; if (c != right) play(word.number) } }
            // The numbers would give it away, so they wait for the answer.
            if (hunt.byPage) hunt.pages.chunked(2).forEachIndexed { row, two -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                two.forEachIndexed { i, page ->
                    val edge = if (chosen == null) null else if (page == right) MaterialTheme.colorScheme.primary else if (page == chosen) MaterialTheme.colorScheme.error else null
                    PageTile(env, page, if (chosen != null && page == right) listOf(word.number to word.mark) else emptyList(), tr("Picture %d", row * 2 + i + 1), Modifier.weight(1f), edge = edge, picked = page == chosen) { choose(page) }
                }
                if (two.size == 1) Spacer(Modifier.weight(1f))
            } } else {
                MarkedPage(env, word.mark.page, marks, tr("Picture %d", 1))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { marks.forEach { (n, _) ->
                    val label = tr("New word %d", n)
                    FilterChip(chosen == "$n" || chosen != null && "$n" == right, { choose("$n") }, { Text("$n") }, Modifier.semantics { contentDescription = label })
                } }
            }
        }
    }
    if (sure) AlertDialog({ sure = false }, title = { Text(tr("Delete these recordings")) }, text = { Text(tr("They will be removed from this phone.")) },
        confirmButton = { TextButton({ sure = false; p.stop(); words.forEach { env.privateLibrary.delete(it.id) }; env.back() }) { Text(tr("Delete")) } },
        dismissButton = { TextButton({ sure = false }) { Text(tr("Cancel")) } })
}

/** A page to tap. [number] stands under it where the word has no place in the picture. */
@Composable private fun PageTile(env: Env, page: String, marks: List<Pair<Int, WordMark>>, label: String, modifier: Modifier, number: Int? = null, edge: androidx.compose.ui.graphics.Color? = null, picked: Boolean = false, tap: () -> Unit) =
    Surface(modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = tap).semantics { contentDescription = label; selected = picked }, RoundedCornerShape(16.dp), MaterialTheme.colorScheme.surfaceContainerLow, border = edge?.let { BorderStroke(4.dp, it) }) {
        Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) { MarkedPage(env, page, marks, label); if (number != null && marks.none { it.second.spotted }) Dot(number) }
    }
