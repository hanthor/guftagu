package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The dictionary, or null while it is still being read, which happens the first time something asks. */
@Composable fun Env.book(): Dictionary? = produceState(if (dictionary.isInitialized()) dictionary.value else null) { value = withContext(Dispatchers.Default) { dictionary.value } }.value

/** What of a word's meaning the learner has opened. */
class Steps(simple: Boolean = false, english: Boolean = false) { var simple by mutableStateOf(simple); var english by mutableStateOf(english) }

/** A part of speech in plain words. */
@Composable fun kind(p: Part) = when (p.kind) {
    "n" -> tr(when (p.gender) { "m" -> "Noun, masculine"; "f" -> "Noun, feminine"; "mf" -> "Noun, masculine or feminine"; else -> "Noun" })
    "v" -> tr("Verb"); "adj" -> tr("Adjective"); "adv" -> tr("Adverb"); "pron" -> tr("Pronoun"); "post" -> tr("Comes after a noun"); "conj" -> tr("Joining word"); "num" -> tr("Number")
    "intj" -> tr("Exclamation"); "name" -> tr("Name"); "phrase" -> tr("Set phrase"); "suf" -> tr("Word ending"); "loan" -> tr("English word"); else -> tr("Small word")
}
private val LABELS = mapOf("vulgar" to "vulgar", "slur" to "a slur", "insult" to "an insult", "old" to "old", "rare" to "rare", "slang" to "slang", "bookish" to "bookish", "casual" to "casual", "local" to "in some places", "image" to "not literally", "polite" to "polite")

/** The meanings in English: the main ones, unless something better has been said [first], and the rest at a tap. */
@Composable fun Senses(f: Found, first: Boolean = true) {
    var all by remember(f) { mutableStateOf(false) }
    val parts = if (all) f.parts else if (first) f.parts.take(2) else emptyList()
    parts.forEachIndexed { i, p ->
        if (f.parts.size > 1) Text(kind(p), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        p.senses.take(if (all) 9 else if (i == 0) 3 else 1).forEachIndexed { n, s ->
            Text((if (p.senses.size > 1) "${n + 1}. " else "") + s.text + (LABELS[s.label]?.let { " ($it)" } ?: ""), style = if (i == 0 && n == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
        }
    }
    if (!all && (!first || f.parts.size > 2 || f.parts[0].senses.size > 3 || (f.parts.getOrNull(1)?.senses?.size ?: 0) > 1)) TextButton({ all = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("More meanings")) }
}

/** Other words, each of which opens its own page. */
@Composable fun Others(env: Env, words: List<Headword>) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val s = env.settings
    words.forEach { h -> Surface({ env.ask(Asked(h.line, h.line, found = Found(h, 0))) }, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 6.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            if (s.showUr) Urdu(h.line.ur, 18)
            if (s.showHi) Text(h.line.hi, style = MaterialTheme.typography.bodyLarge)
            if (s.roman) Text(h.line.ro, style = MaterialTheme.typography.bodyMedium)
        }
    } }
}

/** All about one word, over whatever the learner was doing: guess it from a line, check what it means, and hear real people say it. */
@Composable fun WordPage(env: Env, asked: Asked, seeAll: () -> Unit) { val way = LocalLayoutDirection.current; Dialog(env::answered, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) { CompositionLocalProvider(LocalLayoutDirection provides way) { key(asked) {
    val s = env.store; val word = asked.word; val steps = asked.steps
    val book = env.book()
    val found = remember(book) { asked.found ?: book?.find(word) }
    val forms = remember(found) { found?.let { book?.forms(it) } ?: Forms(word) }
    LaunchedEffect(found) { found?.let { s.look(it.head.id) } }
    val people by produceState<List<Example>?>(null, book) {
        val clips = env.clipsBuiltIn + env.library; val aim = Ladder.aim(env.content, env.library, s)
        if (book != null) value = withContext(Dispatchers.Default) { Examples.of(forms, word, clips, env.content.common, aim.words) }
    }
    val own = remember(forms) { if (book == null) emptyList() else Examples.own(forms, env.content, s.settings.feminine) }
    // The line to guess from: the one it was met in, or else the first that a real person says.
    val met = Content.words(asked.line.ur) != Content.words(word.ur)
    val first = if (met) asked.from else people?.firstOrNull()
    val line = if (met) asked.line else first?.segment?.line ?: own.firstOrNull()
    val others = people?.filter { it.segment.line.ur != line?.ur }
    var from by remember { mutableIntStateOf(0) }
    Page("A word", env, back = env::answered, bottom = { KeepButton(env, if (met || line == null) asked else Asked(word, line, first), found?.head, seeAll) }) {
        Panel {
            Scripts(word, s.settings, english = false)
            if (found != null) {
                Quiet(kind(found.part))
                if (Dictionary.hiKey(word.hi).ifEmpty { word.ur } != Dictionary.hiKey(found.head.line.hi)) { Quiet("It's a form of this word:"); Scripts(found.head.line, s.settings, big = false, english = false) }
                if (found.head.parts.any { p -> p.senses.any { it.rude } }) Quiet(if (found.part.senses.all { it.rude }) "This word is rude. Know it, but don't say it." else "This word has a rude meaning too.")
            }
            Listen(env, word)
        }
        Panel {
            Text(tr("What it means"), style = MaterialTheme.typography.titleMedium)
            if (line != null) Heard(env, word, line, first, true, forms.spot(line))
            else if (people == null) Quiet("One moment…")
            MeaningSteps(env, word, line ?: word, steps = steps)
        }
        val same = remember(found, steps.simple) { found?.let { f -> book?.same(f.head)?.minus((if (steps.simple) book.simpler(f.head).ifEmpty { book.same(f.head).take(3) } else emptyList()).toSet()) }.orEmpty() }
        if (same.isNotEmpty() && (steps.simple || steps.english)) Panel { Text(tr("Also said"), style = MaterialTheme.typography.titleMedium); Others(env, same) }
        when {
            others == null -> Quiet("One moment…")
            others.isEmpty() -> if (first == null) Quiet(if (env.library.isEmpty()) "Nobody says this in the recordings on your phone. Download more in the Library to hear more words." else "Nobody says this in the recordings on your phone.")
            else -> {
                Text(tr("Real people saying it"), style = MaterialTheme.typography.titleMedium)
                others.drop(from).take(3).forEach { e -> key(e.clip.id, e.segment.start) { Panel { Heard(env, word, e.segment.line, e, true, forms.spot(e.segment.line)) } } }
                if (others.size > 3) OutlinedButton({ env.clips.stop(); from = if (from + 3 < others.size) from + 3 else 0 }) { Text(tr("Other examples")) }
            }
        }
        val lines = own.filter { it.ur != line?.ur }.take(3)
        if (lines.isNotEmpty()) Panel {
            Text(tr("In the app's phrases and stories"), style = MaterialTheme.typography.titleMedium)
            lines.forEachIndexed { i, l -> if (i > 0) HorizontalDivider(); Scripts(l, s.settings, big = false, english = steps.english, mark = forms.spot(l)); Listen(env, l) }
        }
        if (found != null && book != null) {
            val hi = found.part.shown(found.head.line); val ur = found.part.ur.take(6)
            val near = remember(found) { book.near(found.head) }
            if (hi.isNotEmpty() || near.isNotEmpty()) Panel {
                if (hi.isNotEmpty()) {
                    Text(tr("Its other forms"), style = MaterialTheme.typography.titleMedium)
                    if (s.settings.showUr && ur.isNotEmpty()) Urdu(ur.joinToString("، "), 19, Modifier.fillMaxWidth())
                    if (s.settings.showHi) Text(hi.joinToString(", "), style = MaterialTheme.typography.bodyLarge)
                    if (s.settings.roman) Text(hi.joinToString(", ") { Roman.of(it) }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (near.isNotEmpty()) { Text(tr("Words near it"), style = MaterialTheme.typography.titleMedium); Others(env, near) }
            }
        }
        Panel {
            LookUp(env, found?.head?.line ?: word)
            if (found != null) if (found.head.ours) Quiet("This entry was written for the app and nobody has checked it yet.") else if (s.settings.urduOnly) Quiet("The meanings come from Wiktionary.") else FromWiktionary()
        }
        ScriptPicker(s)
    }
    DisposableEffect(Unit) { onDispose { env.speaker.stop(); env.clips.stop() } }
} } } }

/** The credit that the dictionary's licence asks for. */
@Composable fun FromWiktionary() = Text(buildAnnotatedString {
    append("Meanings from "); withLink(LinkAnnotation.Url("https://en.wiktionary.org/wiki/Category:Hindi_lemmas")) { append("Wiktionary's contributors") }
    append(", shortened, under "); withLink(LinkAnnotation.Url("https://creativecommons.org/licenses/by-sa/4.0/")) { append("CC BY-SA 4.0") }; append(".")
}, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** The way to the dictionary, at the top of the Library. */
@Composable fun LookUpBar(open: () -> Unit) = Surface(open, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 18.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Icon(Icons.Filled.Search, null); Text(tr("Look up a word"), style = MaterialTheme.typography.bodyLarge) }
}

/** Finds words as they are typed, and lists the ones looked up lately. */
@Composable fun LookUpScreen(env: Env) {
    var q by rememberSaveable { mutableStateOf("") }
    val book = env.book(); val s = env.store
    val hits by produceState<Pair<String, List<Hit>>?>(null, q, book) { if (book != null) value = withContext(Dispatchers.Default) { q to book.search(q) } }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (q.isEmpty()) runCatching { focus.requestFocus() } }
    Page("Look up a word", env) {
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().focusRequester(focus), textStyle = freeText(), singleLine = true, label = { Text(tr("In any script, or in English")) }, leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = { if (q.isNotEmpty()) IconButton({ q = "" }) { Icon(Icons.Filled.Close, tr("Clear")) } })
        val got = hits
        if (q.isBlank()) {
            val last = remember(book, s.looked) { s.looked.mapNotNull { book?.named(it) } }
            if (last.isEmpty()) Quiet("Spell it the way it sounds. You can also press and hold any word in the app.")
            else {
                Text(tr("Looked up lately"), style = MaterialTheme.typography.titleMedium)
                last.forEach { h -> Result(env, Found(h, 0), null) }
                TextButton({ s.forgetLooked() }) { Text(tr("Clear the list")) }
            }
        } else if (got == null) Quiet("One moment…")
        else if (got.second.isEmpty()) { if (got.first == q) Quiet("Nothing found. Try another spelling, or only the start of the word.") }
        else got.second.forEach { Result(env, it.found, it.gloss) }
    }
}
@Composable private fun Result(env: Env, f: Found, gloss: String?) = Panel(onClick = { env.ask(Asked(f.head.line, f.head.line, found = f, steps = Steps(english = gloss != null))) }) {
    val s = env.settings; val l = f.head.line
    // Side by side, so that a few results fit above the keyboard.
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (s.showHi) Text(l.hi, style = MaterialTheme.typography.titleMedium)
            if (s.roman) Text(l.ro, style = MaterialTheme.typography.bodyLarge)
            Quiet(kind(f.part))
        }
        if (s.showUr) Urdu(l.ur, 21)
    }
    if (gloss != null && !env.settings.urduOnly) Text(gloss, style = MaterialTheme.typography.bodyLarge)
}
