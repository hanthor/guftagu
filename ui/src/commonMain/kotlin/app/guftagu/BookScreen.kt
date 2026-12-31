package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** The picture books, as covers, the easiest first. */
@Composable fun Books(env: Env, open: (String) -> Unit) {
    Quiet("Read by a person. You can follow them before you know much, because the pictures tell you what the words mean.")
    Listing(env, env.content.books.map { b -> "book:${b.id}".let { Listed(it, it, b.title, b.ur, tr(b.sub), Curriculum.bookPhase(b.id, env.content.metadata)) } }, open)
}

/** A picture book: first its pictures and its voice, then "Which picture?" by ear, and only then its words. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable fun BookScreen(env: Env, b: Book, open: (String) -> Unit) {
    val s = env.store
    val seed = rememberSaveable { Random.nextInt() }
    val rounds = remember(seed) { b.rounds(Random(seed)) }
    /** How far they are: the pages, then the questions, then the words. */
    var step by rememberSaveable { mutableIntStateOf(0) }
    /** The pictures picked, one to a question. */
    var picks by rememberSaveable { mutableStateOf("") }
    val picked = picks.split(" ").filter { it.isNotEmpty() }
    var words by rememberSaveable { mutableStateOf(false) }
    /** Whether the whole book has been asked for, where it isn't put up unasked. */
    var whole by rememberSaveable { mutableStateOf(false) }
    val earFirst = env.settings.earFirst
    val pages = b.leaves.size; val all = pages + rounds.size
    val leaf = b.leaves.getOrNull(step); val round = rounds.getOrNull(step - pages); val pick = picked.getOrNull(step - pages)
    val spec = env.settings.effectiveSpectrum; val place = env.settings.place
    fun lineOf(l: Leaf) = l.lineFor(spec, place)
    fun segOf(i: Int, l: Leaf) = b.clip.segments[i].copy(line = lineOf(l))
    fun hear(l: Leaf) {
        val active = lineOf(l)
        if (active !== l.line && l.hiLine != null) {
            env.clips.stop(); env.speaker.say(active)
        } else {
            env.speaker.stop(); env.clips.play(b.clip, l.start, l.end)
        }
    }
    fun on() { env.clips.stop(); env.speaker.stop(); step++ }
    CountTime(s, step, 90)
    LaunchedEffect(Unit) { env.told = null }
    LaunchedEffect(step) { (leaf ?: round?.leaf?.takeIf { pick == null })?.let(::hear) }
    DisposableEffect(Unit) { onDispose { env.clips.stop(); env.speaker.stop() } }
    BackHandler(step > 0) { env.clips.stop(); env.speaker.stop(); step-- }
    Page(b.title, env, step / all.toFloat(), bottom = {
        if (leaf != null) Primary(if (step < pages - 1) "Next page" else "Now find the pictures", onClick = ::on)
        else if (round != null) Primary(if (step < all - 1 || earFirst) "Next" else "Now see the words", enabled = pick != null, onClick = ::on)
        else Primary("Finish") { val (right, wrong) = rounds.zip(picked).partition { (r, p) -> r.leaf.picture == p }
            b.keep(s, env.content.common, env.aim.words, right.map { lineOf(it.first.leaf) }, wrong.map { lineOf(it.first.leaf) }); env.back() }
    }) {
        if (leaf != null) {
            if (step == 0) Text(tr("Look at the picture and listen. You needn't know the words yet."), style = MaterialTheme.typography.bodyLarge)
            Photo(env, b.picture(leaf), Modifier.align(Alignment.CenterHorizontally).widthIn(max = 480.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)), tr("Picture"))
            PlayBar(env, b.clip, leaf.start, leaf.end, "Hear it again", alone = false)
            if (words) SegmentText(env, b.clip, segOf(step, leaf), english = true)
            TextButton({ words = !words }) { Text(tr(if (words) "Hide the words" else "Show the words")) }
        } else if (round != null) {
            Text(tr("Which picture is this about?"), style = MaterialTheme.typography.titleLarge)
            PlayBar(env, b.clip, round.leaf.start, round.leaf.end, "Hear it again", alone = false)
            round.among.withIndex().chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (i, l) -> val right = l == round.leaf; val mine = pick == l.picture
                    Surface({ picks = (picked + l.picture).joinToString(" "); if (!right) hear(round.leaf) }, Modifier.weight(1f).aspectRatio(1f), enabled = pick == null, shape = RoundedCornerShape(18.dp),
                        border = if (pick != null && right) BorderStroke(5.dp, MaterialTheme.colorScheme.secondary) else null) {
                        Box { Photo(env, b.picture(l), Modifier.fillMaxSize(), tr("Picture %d", i + 1))
                            if (pick != null && (right || mine)) Surface(Modifier.align(Alignment.TopEnd).padding(10.dp), RoundedCornerShape(50), if (right) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer) {
                                Icon(if (right) Icons.Filled.Check else Icons.Filled.Close, tr(if (right) "Correct" else "Not this one"), Modifier.padding(6.dp)) } }
                    } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            } }
            if (pick != null && !earFirst) SegmentText(env, b.clip, segOf(b.leaves.indexOf(round.leaf), round.leaf), english = true)
        } else {
            Text(tr("You found %d of %d by ear", rounds.zip(picked).count { (r, p) -> r.leaf.picture == p }, rounds.size), style = MaterialTheme.typography.titleLarge)
            val read = !earFirst || whole
            if (read) Quiet("Here is the whole book. Tap a line to hear it, and hold a word for its meaning.")
            PlayBar(env, b.clip, 0f, b.clip.seconds, "Hear the whole book", alone = false)
            if (read) b.leaves.forEachIndexed { i, l -> SegmentText(env, b.clip, segOf(i, l), english = true) { hear(l) } }
            else TextButton({ whole = true }) { Text(tr("Show the words")) }
            WatchEntry(env, open)
            BookCredit(env, b)
        }
    }
}

/** The credit a book's licence asks for, with what was changed. */
@Composable internal fun BookCredit(env: Env, b: Book) = if (env.settings.urduOnly) Quiet("Credits and licences appear here in English when No English is off.") else Text(buildAnnotatedString {
    append("Written by ${b.writer}. Pictures by ${b.artist}. From "); withLink(LinkAnnotation.Url(b.url)) { append("the African Storybook") }
    append(" and "); withLink(LinkAnnotation.Url("https://global-asp.github.io/storybooks-pakistan")) { append("Storybooks Pakistan") }
    append(", under "); withLink(LinkAnnotation.Url("https://creativecommons.org/licenses/by/${b.licence.substringAfterLast(' ')}/")) { append(b.licence) }
    append(". Urdu by Samrina Sana, read aloud by Sadia Shad. Changed for this app: Devanagari and roman added, the text and the English fitted to what is read, the recording joined into one and compressed, and the pictures made smaller.")
}, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

// ---------------------------------------------------------------- Videos for beginners

/** The way in to the videos for beginners, with the one to go on with. */
@Composable fun WatchEntry(env: Env, open: (String) -> Unit) { val all = env.content.watch; val seen = all.count { "watch:${it.video}" in env.store.finished }
    Entry("Videos for beginners", null, if (seen == 0) tr("Slow talk about what you can see, almost without English") else tr("Watched: %d of %d", seen, all.size), seen == all.size, Pic(env, "world")) { open("watching") } }

/** Videos other people made for beginners, on YouTube, in the order to watch them. */
@Composable fun WatchingScreen(env: Env, open: (String) -> Unit) = Page("Videos for beginners", env) {
    LaunchedEffect(Unit) { env.told = null }
    val all = env.content.watch; val done = env.store.finished; val spec = env.settings.effectiveSpectrum
    val next = Watch.next(all, done, env.settings.level, env.settings.effectivePhase, spec, env.content.metadata)
    Quiet("People on YouTube made these for learners. They talk slowly about what they show or draw. Don't look words up: watch the pictures, and let the rest go by.")
    Text(tr("Next for you"), style = MaterialTheme.typography.titleLarge)
    Entry(next.title, null, "\u2066${next.length}\u2069 · " + tr(next.by), false, Pic(env, "world")) { open("watch:${next.video}") }
    // Those in the learner's own way of speaking come first within each level.
    Listing(env, all.sortedBy { if (spec in Curriculum.watchRegister(it, env.content.metadata)) 0 else 1 }
        .map { w -> Listed("watch:${w.video}", "world", w.title, null, "\u2066${w.length}\u2069 · " + tr(w.by), Curriculum.watchPhase(w, env.content.metadata)) }, open)
}

/** One of them. YouTube is asked for nothing until the learner taps. */
@Composable fun WatchScreen(env: Env, v: Watch) {
    var w by remember { mutableStateOf<Watching?>(null) }
    LaunchedEffect(Unit) { env.told = null }
    CountTime(env.store, w?.told?.playing, 1200)
    Page(v.title, env, top = w?.let { { Player(env, it) } }, bottom = { Primary("I've watched it") { env.store.watched(v); env.back() } }) {
        Offer(env, v.video, 0f, w) { w = Watching(v.video, 0f) }
        Quiet("If you followed most of it, it's right for you. If not, watch it again another day: the second time is much easier.")
        w?.takeIf { it.problem == null }?.let { Quizzes(env, it); Marking(env, it, v.title) }
    }
}
