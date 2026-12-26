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
import kotlinx.coroutines.withContext

/** The dictionary, or null while it is still being read, which happens the first time something asks. */
@Composable fun Env.book(): Dictionary? = produceState(if (dictionary.isInitialized()) dictionary.value else null) { value = withContext(slowly) { dictionary.value } }.value

/** What of a word's meaning the learner has opened. */
class Steps(simple: Boolean = false, english: Boolean = false) { var simple by mutableStateOf(simple); var english by mutableStateOf(english) }

/** A part of speech in plain words. */
@Composable fun kind(p: Part) = tr(p.called)

/** The meanings in English: the main ones, unless something better has been said [first], and the rest at a tap. */
@Composable fun Senses(f: Found, first: Boolean = true) {
    var all by remember(f) { mutableStateOf(false) }
    val parts = if (all) f.parts else if (first) f.parts.take(2) else emptyList()
    parts.forEachIndexed { i, p ->
        if (f.parts.size > 1) Text(kind(p), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        p.senses.take(if (all) 9 else if (i == 0) 3 else 1).forEachIndexed { n, s ->
            Text((if (p.senses.size > 1) "${n + 1}. " else "") + s.shown, style = if (i == 0 && n == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
        }
    }
    if (!all && (!first || f.parts.size > 2 || f.parts[0].senses.size > 3 || (f.parts.getOrNull(1)?.senses?.size ?: 0) > 1)) TextButton({ all = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("More meanings")) }
}

/** Other words, each of which opens its own page. */
@Composable fun Others(env: Env, words: List<Headword>) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val s = env.settings
    words.forEach { h -> Surface({ env.ask(Asked(h.line, h.line, found = Found(h, 0))) }, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 6.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            if (s.hindiFirst) {
                if (s.showHi) Text(h.line.hi, style = MaterialTheme.typography.bodyLarge)
                if (s.own(h.line)) Urdu(h.line.ur, 18)
            } else {
                if (s.own(h.line)) Urdu(h.line.ur, 18)
                if (s.showHi) Text(h.line.hi, style = MaterialTheme.typography.bodyLarge)
            }
            if (s.roman) Text(h.line.ro, style = MaterialTheme.typography.bodyMedium)
        }
    } }
}

/** Cross-register Hindi–Urdu spectrum twins with register band labels, each opening its own page. */
@Composable fun TwinChips(env: Env, twins: List<Twin>) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    val s = env.settings
    twins.forEach { t -> Surface({ env.ask(Asked(t.line, t.line, found = t.head?.let { Found(it, 0) })) }, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Column(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 6.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Text(tr(t.band), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            if (s.hindiFirst) {
                if (s.showHi) Text(t.line.hi, style = MaterialTheme.typography.bodyLarge)
                if (s.own(t.line)) Urdu(t.line.ur, 18)
            } else {
                if (s.own(t.line)) Urdu(t.line.ur, 18)
                if (s.showHi) Text(t.line.hi, style = MaterialTheme.typography.bodyLarge)
            }
            if (s.roman) Text(t.line.ro, style = MaterialTheme.typography.bodyMedium)
        }
    } }
}

/** All about one word, over whatever the learner was doing: guess it from a line, check what it means, and hear real people say it. */
@Composable fun WordPage(env: Env, asked: Asked, seeAll: () -> Unit) { val way = LocalLayoutDirection.current; Dialog(env::answered, wholeScreen()) { CompositionLocalProvider(LocalLayoutDirection provides way) { key(asked) {
    val s = env.store; val word = asked.word; val steps = asked.steps
    val book = env.book()
    val found = remember(book) { asked.found ?: book?.find(word) }
    val forms = remember(found) { found?.let { book?.forms(it) } ?: Forms(word) }
    LaunchedEffect(found) { found?.let { s.look(it.head.id) } }
    // Looking up a word met in a line says it isn't known; browsing the dictionary says little.
    LaunchedEffect(word.ur) { Lexicon.shown(s, env.content.common, word, if (Content.words(asked.line.ur) != Content.words(word.ur)) -1.5f else -0.3f) }
    // Asked again once the downloaded recordings are in, for a word opened as soon as the app starts.
    val people by produceState<List<Example>?>(null, book, env.packs.loaded, env.privateLibrary.clips.size) {
        val clips = env.clipsBuiltIn + env.library + env.privateLibrary.clips; val aim = Ladder.aim(env.content, env.library, s)
        if (book != null) value = withContext(slowly) { Examples.of(forms, word, clips, env.content.common, aim.words) }
    }
    val own = remember(forms) { if (book == null) emptyList() else Examples.own(forms, env.content, s.settings.feminine) }
    // The line to guess from: the one it was met in, or else the first that a real person says.
    val met = Content.words(asked.line.ur) != Content.words(word.ur)
    val first = if (met) asked.from else people?.firstOrNull()
    val line = if (met) asked.line else first?.segment?.line ?: own.firstOrNull()
    val others = people?.filter { it.segment.line.ur != line?.ur }
    var from by remember { mutableIntStateOf(0) }
    Page(
        "A word",
        env,
        back = env::answered,
        bottom = { KeepButton(env, if (met || line == null) asked else Asked(word, line, first), found?.head, seeAll) },
        feedback = FeedbackTarget("word", (found?.head?.id ?: word.ur.ifBlank { word.hi }).take(120)),
    ) {
        Panel {
            Scripts(word, s.settings, english = false)
            if (found != null) {
                Quiet(kind(found.part))
                val head = found.head.line
                // Without Devanagari, the first script is all there is to tell a form from its headword by.
                val form = if (head.hi.isBlank()) Dictionary.urKey(word.ur) != Dictionary.urKey(head.ur) else Dictionary.hiKey(word.hi).ifEmpty { word.ur } != Dictionary.hiKey(head.hi)
                if (form) { Quiet("It's a form of this word:"); Scripts(found.head.line, s.settings, big = false, english = false) }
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
        val twins = remember(found, s.settings.effectiveSpectrum) { found?.let { book?.twinsOf(it.head, s.settings.effectiveSpectrum) }.orEmpty() }
        val twinIds = remember(twins) { twins.mapNotNull { it.head?.id }.toSet() }
        val same = remember(found, steps.simple, twinIds) {
            found?.let { f ->
                book?.same(f.head)
                    ?.minus((if (steps.simple) book.simpler(f.head).ifEmpty { book.same(f.head).take(3) } else emptyList()).toSet())
                    ?.filter { it.id !in twinIds }
            }.orEmpty()
        }
        if ((twins.isNotEmpty() || same.isNotEmpty()) && (steps.simple || steps.english)) Panel {
            Text(tr("Also said"), style = MaterialTheme.typography.titleMedium)
            if (twins.isNotEmpty()) { Quiet("Across Hindi and Urdu"); TwinChips(env, twins) }
            if (same.isNotEmpty()) Others(env, same)
        }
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
            // A head without Devanagari may have its other forms in the first script alone, which then shows whatever is chosen.
            val others = hi.isNotEmpty() || found.head.line.hi.isBlank() && ur.isNotEmpty()
            if (others || near.isNotEmpty()) Panel {
                if (others) {
                    Text(tr("Its other forms"), style = MaterialTheme.typography.titleMedium)
                    @Composable fun urForms() { if ((s.settings.showUr || hi.isEmpty()) && ur.isNotEmpty()) Urdu(ur.joinToString(if (ur.any { it.any(Bengali::has) }) ", " else "، "), 19, Modifier.fillMaxWidth()) }
                    @Composable fun hiForms() { if (s.settings.showHi && hi.isNotEmpty()) Text(hi.joinToString(", "), style = MaterialTheme.typography.bodyLarge) }
                    if (s.settings.hindiFirst) { hiForms(); urForms() } else { urForms(); hiForms() }
                    if (s.settings.roman && hi.isNotEmpty()) Text(hi.joinToString(", ") { Roman.of(it) }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (near.isNotEmpty()) { Text(tr("Words near it"), style = MaterialTheme.typography.titleMedium); Others(env, near) }
            }
        }
        Panel {
            LookUp(env, found?.head?.line ?: word)
            // Only the course's language is known to take its meanings from the Hindi Wiktionary.
            if (found != null) if (found.head.ours) Quiet("This entry was written for the app and nobody has checked it yet.") else if (env.course) { if (s.settings.urduOnly) Quiet("The meanings come from Wiktionary.") else FromWiktionary() }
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
