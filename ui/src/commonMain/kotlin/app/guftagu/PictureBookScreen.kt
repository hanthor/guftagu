package app.guftagu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The way in to the learner's own picture dictionary, once there is something in it. */
@Composable fun PictureBookEntry(env: Env, open: (String) -> Unit) {
    val items = remember(env.store.pictures) { PictureBook.items(env.content, env.store) }
    if (items.isNotEmpty()) Entry("Your picture words", null, tr("Pictures: %d", items.size), false, Pic(env, items.last().picture)) { open(PointPack.BOOK) }
}

/** What stands above the pictures. */
private const val ABOVE = 1

/** Every picture met so far, numbered in the order it was met, to listen through and point along with. No word is shown until it is asked for. */
@Composable fun PictureBookScreen(env: Env, open: (String) -> Unit) {
    val items = remember(env.store.pictures) { PictureBook.items(env.content, env.store) }
    LaunchedEffect(Unit) { env.told = null }
    if (items.isEmpty()) return Page("Your picture words", env, bottom = { Primary("First words, one at a time") { open(PointPack.KIND) } }) { Quiet("Every picture you meet will be here, in the order you met it.") }

    val lines = remember(items) { items.map { it.name() } }
    val across = if (tablet()) 3 else 2; val list = rememberLazyListState()
    var shown by rememberSaveable { mutableStateOf(false) }
    /** The picture tapped or heard last, from which the listening can go on. */
    var last by rememberSaveable { mutableIntStateOf(-1) }
    /** Where in the set the voice began, or -1 when it isn't going through them. */
    var from by remember { mutableIntStateOf(-1) }
    val playing = env.speaker.playing; val now = if (from >= 0 && playing >= 0) from + playing else -1
    val mute = !env.speaker.audible
    fun play(n: Int) { env.clips.stop(); from = n; env.speaker.sayAll(lines.drop(n)) }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    // The page keeps up with the voice, but only when the picture has gone out of sight.
    LaunchedEffect(now) { if (now >= 0) { last = now; val row = ABOVE + now / across; val seen = list.layoutInfo
        if (seen.visibleItemsInfo.none { it.index == row && it.offset >= 0 && it.offset + it.size <= seen.viewportEndOffset }) list.animateScrollToItem(row) } }

    Page("Your picture words", env, at = list, bottom = if (mute) null else { {
        if (now >= 0) Primary("Stop", Icons.Filled.Stop) { from = -1; env.speaker.stop() }
        else {
            Primary("Play all", Icons.Filled.PlayArrow) { play(0) }
            if (last in 1..items.lastIndex) TextButton({ play(last) }, Modifier.fillMaxWidth()) { Text(tr("Go on from picture %d", last + 1)) }
        }
    } }, list = {
        item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Quiet(if (mute) "Tap a picture to see what it's called." else "Listen, and point at each picture as you hear it.")
            FilterChip(shown, { shown = !shown }, { Text(tr("Show the words")) })
        } }
        items(items.withIndex().chunked(across)) { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { (n, i) -> Column(Modifier.weight(1f)) {
                Tile(env, i, tr("Picture %d", n + 1), now == n, Modifier.fillMaxWidth(), n + 1) { env.clips.stop(); from = -1; last = n; env.speaker.say(lines[n]) }
                if (shown || mute && last == n) Scripts(i.line, env.settings, big = false)
            } }
            repeat(across - row.size) { Spacer(Modifier.weight(1f)) }
        } }
    }) {}
}
