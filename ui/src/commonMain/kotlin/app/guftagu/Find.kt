package app.guftagu

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The searches through the recordings and through the app's own things, each made once and kept until what's there changes. */
class Finder {
    private val lock = Mutex(); private var clips: List<Clip>? = null; private var heard: Search? = null
    private var own: Search? = null; private var she = false
    suspend fun clips(all: List<Clip>): Search = withContext(slowly) { lock.withLock { heard?.takeIf { clips == all } ?: Search.clips(all).also { clips = all; heard = it } } }
    suspend fun own(c: Content, feminine: Boolean): Search = withContext(slowly) { lock.withLock { own?.takeIf { she == feminine } ?: Search.own(c, feminine).also { she = feminine; own = it } } }
}

/** The recordings' search, or null until it's ready. */
@Composable fun Env.finding(clips: List<Clip>, wanted: Boolean = true): Search? { val s by produceState<Search?>(null, clips, wanted) { if (wanted) value = finder.clips(clips) }; return s }

/** What a search found. [voices] is null until the recordings have been read through. */
private class Got(val q: String, val words: List<Hit>, val close: Boolean, val voices: List<Finding>?, val own: List<Finding>) {
    val phrases = own.filter { it.doc.id.startsWith("deck:") }; val seen = own.filter { it.doc.id.substringBefore(':') in PICTURED }; val stories = own - phrases.toSet() - seen.toSet()
    val none get() = words.isEmpty() && own.isEmpty() && voices.isNullOrEmpty()
    fun count(kind: Int) = when (kind) { WORDS -> words.size; VOICES -> voices.orEmpty().size; STORIES -> stories.size; SEEN -> seen.size; else -> phrases.size }
}
private const val ALL = 0; private const val WORDS = 1; private const val VOICES = 2; private const val STORIES = 3; private const val PHRASES = 4; private const val SEEN = 5
private val PICTURED = setOf("book", "strip", "watch", "silent")
private val KINDS = listOf(WORDS to "Words", VOICES to "Real voices", STORIES to "Stories and talks", PHRASES to "Phrases", SEEN to "Books and videos")

/** Words worth a search, that people in the recordings say often. A few are offered each day. */
val TRIES = "चाय बारिश शादी सफ़र बाज़ार दोस्त खाना गर्मी बचपन गाँव शहर मौसम किताब गाना फ़िल्म क्रिकेट डॉक्टर पैसा नौकरी कपड़ा घर सड़क नदी मेला".split(' ')

/** The way to search, at the top of the Library. */
@Composable fun SearchBar(label: String, open: () -> Unit) = Surface(open, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
    Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 18.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Icon(Icons.Filled.Search, null); Text(tr(label), style = MaterialTheme.typography.bodyLarge) }
}

/** One search through everything: what a word means, who says it, and where the app's own stories and phrases have it. */
@Composable fun FindScreen(env: Env, open: (String) -> Unit) {
    val s = env.store; val set = env.settings
    var q by rememberSaveable { mutableStateOf("") }; var kind by rememberSaveable { mutableIntStateOf(ALL) }
    val book = env.book(); val clips = env.clipsBuiltIn + env.library; val voices = env.finding(clips)
    val own by produceState<Search?>(null, set.feminine) { value = env.finder.own(env.content, set.feminine) }
    LaunchedEffect(book) { if (book != null) withContext(slowly) { book.ready() } }
    // What was found last stays on screen until there's something newer.
    val found by produceState<Got?>(null, q, book, voices, own) { val o = own
        if (q.isBlank()) value = null else if (book != null && o != null) value = withContext(slowly) {
            val hits = book.search(q, 60); val words = hits.ifEmpty { book.close(q) }
            // The words that an English one stands for, or every form of the one typed.
            val sure = hits.filter { it.sure }; val also = (sure.filter { it.gloss != null }.take(3).ifEmpty { sure.take(1) }).map { book.forms(it.found) }
            Got(q, words, hits.isEmpty(), voices?.find(q, also), o.find(q, also))
        }
    }
    val focus = remember { FocusRequester() }; val keys = LocalFocusManager.current
    LaunchedEffect(Unit) { if (q.isEmpty()) runCatching { focus.requestFocus() } }
    // New results are read from the top, but coming back from one keeps the place.
    val at = rememberLazyListState(); var read by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(found?.q, kind) { val now = "$kind ${found?.q}"; if (now != read) { if (read.isNotEmpty()) at.scrollToItem(0); if (found != null) read = now } }
    fun ask(text: String) { q = text; kind = ALL; keys.clearFocus() }
    fun go(route: String) { s.seek(q); env.clips.stop(); open(route) }
    val got = found
    // A kind that the new words have none of shows everything instead.
    val now = if (got != null && kind != ALL && got.count(kind) == 0) ALL else kind
    Page("Search", env, at = at, top = { Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().focusRequester(focus), textStyle = freeText(), singleLine = true, shape = RoundedCornerShape(28.dp), placeholder = { Text(tr("In any script, or in English"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Filled.Search, null) }, trailingIcon = { if (q.isNotEmpty()) IconButton({ q = ""; kind = ALL; runCatching { focus.requestFocus() } }) { Icon(Icons.Filled.Close, tr("Clear")) } })
        if (got != null && !got.none) Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            FilterChip(now == ALL, { kind = ALL }, { Text(tr("Everything")) })
            KINDS.forEach { (k, name) -> if (got.count(k) > 0) FilterChip(now == k, { kind = k }, { Text(tr(name) + " · " + got.count(k)) }) }
        }
    } }, list = {
        if (q.isBlank()) before(env, book, ::ask)
        else if (got == null) item { Quiet("One moment…") }
        else if (got.none && got.voices != null) item { Quiet("Nothing found. Try another spelling, or only the start of the word.") }
        else {
            fun <T : Any> part(k: Int, few: Int, all: List<T>, key: (T) -> String, row: @Composable (T) -> Unit) {
                if (all.isEmpty() || now != ALL && now != k) return
                if (now == ALL) item("head:$k") { Text(tr(KINDS.first { it.first == k }.second), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleMedium) }
                items(if (now == ALL) all.take(few) else all, key = { "$k:" + key(it) }) { row(it) }
                if (now == ALL && all.size > few) item("more:$k") { TextButton({ kind = k }) { Text(tr("See all %d", all.size)) } }
            }
            val near = got.close && (got.voices.orEmpty() + got.own).all { it.near }
            if (near) item("near") { Quiet("Nothing is spelled quite like that. These come close.") }
            part(WORDS, 3, got.words, { it.found.head.id }) { WordFound(env, it.found, it.gloss) { s.seek(got.q) } }
            if (got.voices == null) item("wait") { Quiet("Looking through the recordings…") }
            part(VOICES, 4, got.voices.orEmpty(), { it.doc.id }) { VoiceFound(env, it, ::go) }
            part(STORIES, 3, got.stories, { it.doc.id }) { OwnFound(env, it, ::go) }
            part(PHRASES, 3, got.phrases, { it.doc.id }) { OwnFound(env, it, ::go) }
        }
    })
}

/** What to do before a word is typed: search again, try a word, or go back to one looked up. */
@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.before(env: Env, book: Dictionary?, ask: (String) -> Unit) {
    val s = env.store
    if (s.sought.isNotEmpty()) {
        item("lately") { Text(tr("Searched lately"), style = MaterialTheme.typography.titleMedium) }
        item("sought") { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { s.sought.forEach { AssistChip({ ask(it) }, { Text(it) }, leadingIcon = { Icon(Icons.Filled.Search, null, Modifier.size(18.dp)) }) } } }
    }
    if (book != null) {
        // The words offered are Hindi ones.
        if (env.course) {
        item("try") { Text(tr("Hear how people say"), style = MaterialTheme.typography.titleMedium) }
        item("tries") {
            val words = remember(book, s.day()) { List(8) { TRIES[((s.day() * 8 + it) % TRIES.size).toInt()] }.map { book.find(Line("", it, "", ""))?.head?.line ?: Line(it, it, it, "") } }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { words.forEach { w -> SuggestionChip({ ask(env.short(w)) }, { Text(env.short(w), style = MaterialTheme.typography.bodyLarge) }) } }
        }
        }
        val last = s.looked.mapNotNull { book.named(it) }
        if (last.isEmpty()) item("hint") { Quiet("Spell it the way it sounds. You can also press and hold any word in the app.") }
        else {
            item("looked") { Text(tr("Looked up lately"), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleMedium) }
            items(last, key = { "last:" + it.id }) { WordFound(env, Found(it, 0), null) {} }
        }
        if (last.isNotEmpty() || s.sought.isNotEmpty()) item("clear") { TextButton({ s.forgetLooked() }) { Text(tr("Clear the list")) } }
    }
}

/** [l] in the one script that suits a short place. */
fun Env.short(l: Line) = settings.let { s -> l.one(s.roman && !s.readsHi && !s.readsUr, s.showHi || s.urduOnly && s.appInHi) }
/** The same choice, for a line shown with its words marked. */
private fun Env.oneScript() = settings.let { s -> val ro = s.roman && !s.readsHi && !s.readsUr; val hi = !ro && (s.showHi || s.urduOnly && s.appInHi); s.copy(showUr = !ro && !hi, showHi = hi, showRo = ro) }

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun WordFound(env: Env, f: Found, gloss: String?, then: () -> Unit) = Panel(onClick = { then(); env.ask(Asked(f.head.line, f.head.line, found = f, steps = Steps(english = gloss != null))) }) {
    val s = env.settings; val l = f.head.line
    // Kept low, so that a few results fit above the keyboard.
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                if (s.showHi) Text(l.hi, style = MaterialTheme.typography.titleMedium)
                if (s.roman) Text(l.ro, style = MaterialTheme.typography.bodyLarge)
            }
            if (gloss != null && !s.urduOnly) Text(gloss, style = MaterialTheme.typography.bodyMedium)
            Quiet(kind(f.part))
        }
        if (s.own(l)) Urdu(l.ur, 21)
    }
}

/** A recording that has the words, with the line they're in, which plays from here. */
@Composable private fun VoiceFound(env: Env, f: Finding, go: (String) -> Unit) = Panel(onClick = { go(f.doc.id) }) {
    val c = f.clip; val seg = f.segment; val p = env.clips
    Row(verticalAlignment = Alignment.CenterVertically) {
        Thumb(env, "theme:" + Course.theme(env.content, c))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(called(c), style = MaterialTheme.typography.titleMedium)
            Quiet(listOf(clock(c.seconds), tr(c.sub)).joinToString(" · "))
        }
        val from = seg?.start ?: 0f; val on = p.on(c, from) && p.playing
        FilledTonalIconButton({ env.speaker.stop(); if (on) p.stop() else p.play(c, from, seg?.end ?: c.seconds) }, Modifier.padding(start = 8.dp).size(48.dp)) { Icon(if (on) Icons.Filled.Stop else Icons.Filled.PlayArrow, tr(if (on) "Stop" else "Play")) }
    }
    if (seg != null) CompositionLocalProvider(LocalSaid provides Example(c, seg)) { Scripts(seg.line, env.oneScript(), big = false, english = false, mark = f.mark) }
}

/** A story, a talk or a set of phrases that has the words. */
@Composable private fun OwnFound(env: Env, f: Finding, go: (String) -> Unit) = Panel(onClick = { go(f.doc.id) }) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val id = f.doc.id
        Thumb(env, if (id.startsWith("story:") || id.startsWith("book:")) id else Art.of(id))
        Text(if (id.startsWith("topic:")) env.gist(env.you(env.content.topics[id.substringAfter(':').toInt()].line)) else tr(f.doc.titles[0]), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        if (id in env.store.finished) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(start = 12.dp).size(20.dp), MaterialTheme.colorScheme.secondary)
    }
    f.line?.let { Scripts(it, env.oneScript(), big = false, english = false, mark = f.mark) }
}
