package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.random.Random

private const val UNSEEN = "Heard first, seen later"

/** The way in to the stories that are heard before they are seen. */
@Composable fun UnseenEntry(env: Env, open: (String) -> Unit) {
    val n = Unseen.stories.count { it.key in env.store.finished }
    Entry(UNSEEN, null, if (n == 0) tr("A story for your ears. The pictures come afterwards.") else tr("Finished: %d of %d", n, Unseen.stories.size), n == Unseen.stories.size, Pic(env, "ear")) { open(Unseen.KIND) }
}

/** All the stories. One whose pictures haven't been found yet shows none of them. */
@Composable fun UnseenListScreen(env: Env, open: (String) -> Unit) = Page(UNSEEN, env) {
    val s = env.store
    LaunchedEffect(Unit) { env.told = null }
    Quiet("Listen without seeing anything. Then find the picture each part belongs to.")
    // Settled on opening, so that nothing moves under the learner.
    remember { Unseen.order(s) }.forEach { st ->
        val done = st.key in s.finished; val begun = st.first in s.finished
        Entry(st.title, null, if (begun && !done) tr("Now the whole story, told in the past") else if (done) tr("Finished") else "", done, Pic(env, if (begun || done) st.pages[0] else "ear")) { open(st.key) }
    }
}

/** One story, heard, then seen, and told at last. [UnseenRun] decides what comes, and this page says it and shows it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun UnseenScreen(env: Env, story: UnseenStory, open: (String) -> Unit) {
    val s = env.store; val rec = env.storyRecorder
    var seed by rememberSaveable(story.id) { mutableIntStateOf(Random.nextInt()) }
    var moves by rememberSaveable(story.id) { mutableStateOf("") }
    var guide by rememberSaveable(story.id) { mutableStateOf(false) }
    // Someone who has found the pictures goes on with the whole story.
    var whole by rememberSaveable(story.id) { mutableStateOf(story.first in s.finished) }
    val run = remember(story.id, seed, guide, whole, moves) { UnseenRun.replay(story, seed, guide, whole, moves) }
    val stage = run.stage; val part = run.part
    // Without a voice there is nothing to hear, so the words have to be seen.
    val mute = !env.speaker.audible && !guide
    var words by rememberSaveable(story.id, stage, run.n) { mutableStateOf(false) }
    val reads = if (env.settings.hindiFirst) "hi" else "ur"
    val set = rememberSaveable(story.id, seed) { "unseen_${now()}_${Random.nextInt(0x100000, 0x1000000).toString(16)}" }
    var way by remember { mutableStateOf<Way?>(null) }

    fun speak(lines: List<Line>) { env.clips.stop(); env.speaker.sayAll(lines) }
    fun start(from: Boolean, with: Boolean) { env.speaker.stop(); env.clips.stop(); whole = from; guide = with; seed = Random.nextInt(); moves = "" }
    fun go(c: Char) { env.speaker.stop(); env.clips.stop(); moves += c }

    LaunchedEffect(story.id) { env.told = null }
    LaunchedEffect(seed, guide, moves) { if (run.say.isNotEmpty() && env.speaker.audible) speak(run.say) }
    DisposableEffect(Unit) { onDispose { env.speaker.stop(); if (rec.recording) rec.cancel() } }
    CountTime(s, moves, 90)
    // Kept at once, so that the rest of the story can wait for another day.
    if (stage == Unseen.Stage.SEEN || stage == Unseen.Stage.END) LaunchedEffect(seed, stage) { run.keep(s, env.content.common, env.aim.words) }
    val top = rememberLazyListState()
    LaunchedEffect(stage) { top.scrollToItem(0) }

    Page(story.title, env, run.progress, at = top, bottom = {
        when (stage) {
            Unseen.Stage.LOOK -> Primary("Begin the story") { go('+') }
            Unseen.Stage.NOW -> Primary(if (run.n < story.pages.lastIndex) "Next part" else "Now the pictures") { go('+') }
            Unseen.Stage.SEEN -> { Primary("Hear the whole story") { go('+') }; TextButton(env.back, Modifier.fillMaxWidth()) { Text(tr("Go on another day")) } }
            Unseen.Stage.WHOLE -> Primary("Now find each part", enabled = way == null) { go('+') }
            Unseen.Stage.END -> {
                if (!s.settings.listenOnly) Primary("Now tell it yourself") { open("${Retellings.TELL}:${story.pages[0]}") }
                if (s.settings.listenOnly) Primary("Finish", onClick = env.back) else TextButton(env.back, Modifier.fillMaxWidth()) { Text(tr("Finish")) }
            }
            else -> if (run.pointed != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("No" to 'n', "Yes" to 'y').forEach { (label, a) -> Button({ go(a) }, Modifier.weight(1f).heightIn(min = 56.dp)) { Text(tr(label), style = MaterialTheme.typography.titleMedium) } }
            }
        }
    }) {
        if (moves.isEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!guide, { start(whole, false) }, { Text(tr("Solo")) }, enabled = way == null)
                FilterChip(guide, { start(whole, true) }, { Text(tr("With a guide")) }, enabled = way == null)
            }
            if (whole) TextButton({ start(false, guide) }, enabled = way == null, contentPadding = PaddingValues(0.dp)) { Text(tr("Hear it from the beginning")) }
        }
        Text(tr(when (stage) {
            Unseen.Stage.LOOK -> "For your guide only"
            Unseen.Stage.NOW -> if (guide) "For your guide only" else "Only listen. There's nothing to see yet."
            Unseen.Stage.FIND, Unseen.Stage.THEN -> if (run.pointed != null) "Is it this one?" else if (run.out.isNotEmpty()) "Not that one. Listen again." else "Which picture is it?"
            Unseen.Stage.SEEN -> "This is the story you heard"
            Unseen.Stage.WHOLE -> "Now the whole story, told in the past"
            Unseen.Stage.END -> "The story is yours now"
        }), style = MaterialTheme.typography.titleLarge)
        if (stage == Unseen.Stage.NOW || run.finding) Text(tr("%d of %d", run.n + 1, story.pages.size), style = MaterialTheme.typography.titleMedium)

        // A recorder says all this itself.
        if (guide && !(stage == Unseen.Stage.WHOLE && rec.available)) Unseen.guide(stage)?.let { l -> Panel(color = MaterialTheme.colorScheme.primaryContainer) { Helper(l, reads, false); Hear(env, l, reads) } }
        if (run.say.isNotEmpty() && !mute) FilledTonalButton({ speak(run.say) }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) }

        when (stage) {
            Unseen.Stage.LOOK -> Pictures(env, run) { _, _ -> }
            Unseen.Stage.NOW -> if (guide) Look(1f) { Photo(env, story.pages[part!!], Modifier.widthIn(max = pictureWidth()).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)), tr("Picture %d", part + 1)) }
                else if (run.n == 0) Quiet("You needn't understand every word. Try to see it in your mind.")
            Unseen.Stage.FIND, Unseen.Stage.THEN -> Pictures(env, run) { _, page -> go(page.digitToChar()) }
            Unseen.Stage.SEEN -> {
                Text(tr("You found %d of %d by ear", run.right, run.total), style = MaterialTheme.typography.titleMedium)
                if (!guide) Quiet("Tap a picture to hear its part.")
                var last by remember { mutableStateOf<Int?>(null) }
                Pictures(env, run, last) { _, page -> if (!guide) { last = page; speak(listOf(story.now[page])) } }
                last?.let { Scripts(story.now[it], env.settings) }
            }
            Unseen.Stage.WHOLE -> {
                if (!guide) { Quiet("You know what happens. Listen to how it's said now that it's over."); Pictures(env, run) { _, _ -> } }
                else if (rec.available) {
                    val told = Retellings.of(env.privateLibrary.stories, set); val name = tr(RETOLD); val names = Way.entries.associateWith { "$name · " + tr(it.label) }; val speaker = env.privateLibrary.profile.alias.ifBlank { tr("Your guide") }
                    Quiet("Record it if you like, to hear it again later. It stays on this phone.")
                    RecordRetelling(env, story.pages, reads, told.associate { it.retold!!.way to it.toClip() }, way, { way = it }, busy = false) { w, turns, imp ->
                        env.privateLibrary.saveStory(PrivateStory(Retellings.id(set, w), names.getValue(w), speaker, StorySource.NURTURER, imp.stagedPath, imp.ext, imp.seconds, now(), reads, emptyList(), retold = Retold(set, story.pages.first(), w, turns)))
                    }
                } else Pictures(env, run) { _, _ -> }
            }
            Unseen.Stage.END -> {
                Text(tr("You found %d of %d by ear", run.right, run.total), style = MaterialTheme.typography.titleMedium)
                if (!s.settings.listenOnly) Quiet("Look at the pictures and tell what happened, in your own words.")
                var last by remember { mutableStateOf<Int?>(null) }
                Pictures(env, run, last) { _, page -> if (!guide) { last = page; speak(listOf(story.then[page])) } }
                // The same picture as it happened, and once it was over.
                last?.let { Scripts(story.now[it], env.settings, big = false); Scripts(story.then[it], env.settings) }
                if (Retellings.of(env.privateLibrary.stories, set).isNotEmpty()) OutlinedButton({ open("${Retellings.PAGE}:$set") }, Modifier.fillMaxWidth()) { Text(tr("Hear the story, then tell it")) }
            }
        }
        // The words wait for whoever asks to see them.
        if (run.say.isNotEmpty()) { if (mute || words) run.say.forEach { Scripts(it, env.settings) } else TextButton({ words = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show the words")) } }
    }
}

/** The pictures of a story as they lie now, with what was found and what was not the one. */
@Composable private fun Pictures(env: Env, run: UnseenRun, lit: Int? = null, tap: (Int, Int) -> Unit) = Looks(run.board, 1f) { n, page ->
    val good = page == run.hit || page in run.told; val bad = page in run.out; val name = tr("Picture %d", n + 1); val colours = MaterialTheme.colorScheme
    val edge = if (page == run.hit) colours.secondary else if (bad) colours.error else if (page == run.pointed || page == lit) colours.primary else null
    Surface({ tap(n, page) }, Modifier.weight(1f).aspectRatio(1f).semantics { contentDescription = name }, enabled = !bad && page !in run.told, shape = RoundedCornerShape(16.dp), border = edge?.let { BorderStroke(4.dp, it) }) {
        Box {
            Photo(env, run.story.pages[page], Modifier.fillMaxSize().alpha(if (bad || page in run.told) .45f else 1f))
            if (good || bad) Surface(Modifier.align(Alignment.TopEnd).padding(8.dp), RoundedCornerShape(50), if (good) colours.secondaryContainer else colours.errorContainer) { Icon(if (good) Icons.Filled.Check else Icons.Filled.Close, null, Modifier.padding(5.dp).size(20.dp)) }
        }
    }
}
