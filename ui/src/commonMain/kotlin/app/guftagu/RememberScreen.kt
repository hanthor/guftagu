package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private const val REMEMBER = "Remember when we…"
private val CORNER = RoundedCornerShape(14.dp)

/** Forgets the photos of [day] and deletes the app's copies of them. */
internal fun Env.dropPhotos(day: String) = phone.dropPhotos(photos.forget(day))

@Composable fun RememberEntry(env: Env, open: (String) -> Unit) =
    Entry(REMEMBER, null, tr("Do something together, and next time tell each other what happened"), false, Pic(env, "friends")) { open(Shared.PAGE) }

/** The days a pair shared, or means to, and ideas for one more. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun RememberScreen(env: Env, open: (String) -> Unit) {
    val s = env.store
    val days = Shared.days(Lists.all(env.content, s, env.privateLibrary.stories, env.storyRecorder.available), s)
    fun add(text: String) { Lists.idea(ListKind.DAYS, text, now(), s.ideas.values)?.let { s.list(it); open("${Events.STEP}:${it.id}") } }
    Page(REMEMBER, env) {
        Quiet("Do something with your guide, and take a few photos. The next time you meet, go back over the day together. You were there, so you know the story before you hear it.")
        AddField(ListKind.DAYS.hint, "idea", Lists.LETTERS, ::add)
        days.forEach { l -> Panel(onClick = { open("${Events.STEP}:${l.id}") }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                env.photos.of(l.id).firstOrNull()?.let { Photo(env, it, Modifier.size(64.dp).clip(CORNER)) }
                Column(Modifier.weight(1f)) { Name(env, l); Quiet(if (l.told) tr("Finished") else tr("Next: %s", tr(Shared.next(l, s.event(l.id))))) }
            }
        } }
        val had = days.map { env.gist(it.guide.line) }.toSet()
        val ideas = Shared.ideas.map(env::gist).filter { it !in had }
        if (ideas.isNotEmpty()) {
            Text(tr("Things to do together"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { ideas.forEach { AssistChip({ add(it) }, { Text(it) }) } }
        }
        env.content.interviews.find { it.id == "old_photo" }?.let { g ->
            Text(tr("From before you knew each other"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
            Entry(env.gist(g.line), null, tr("Ask your guide to bring a photo, and hear what is behind it."), Events.key(g.id) in s.finished) { open("interview:${g.id}") }
        }
        val lost = env.photos.lost(s.ideas.keys)
        if (lost.isNotEmpty()) Panel {
            Text(tr("Photos of days that aren't on your list any more: %d", lost.sumOf { env.photos.of(it).size }))
            TextButton({ lost.forEach(env::dropPhotos) }) { Text(tr("Delete these photos")) }
        }
    }
}

/** What is particular to a day the two shared: doing it in the first place, and its photos. [before] is whether it is still to come. */
@Composable internal fun SharedDay(env: Env, g: InterviewGuide, before: Boolean, open: (String) -> Unit) {
    Panel(color = if (before) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("1", Modifier.padding(end = 16.dp), style = MaterialTheme.typography.titleLarge, color = if (before) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) { Text(tr(Shared.DO), style = MaterialTheme.typography.titleMedium); Quiet(Shared.DO_SUB) }
            if (!before) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(start = 12.dp).size(20.dp), MaterialTheme.colorScheme.secondary)
        }
    }
    if (before) {
        Quiet("Take a photo whenever something happens. Don't tell the story of the day yet: leave that for the next time you meet, when it's a memory.")
        Text(tr("To say while you're at it"), style = MaterialTheme.typography.titleMedium)
        OneOf(env, Shared.during, "Something else to say")
    }
    val photos = env.photos.of(g.id)
    if (photos.isNotEmpty()) PhotoStrip(env, photos)
    if (env.phone.canAddPhotos) OutlinedButton({ open("${Shared.ALBUM}:${g.id}") }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(tr(if (photos.isEmpty()) "Add photos of the day" else "Change the photos")) }
    val story = env.privateLibrary.story(env.store.event(g.id).story)
    if (story != null && Shared.still(story.photos, photos).isNotEmpty()) Entry("Hear it with the photos", null, tr("The photos follow your guide's voice."), false) { open("${Shared.HEAR}:${g.id}") }
}

/** All the photos in a row, in order. A tap on one that [starts] somewhere goes there. */
@Composable private fun PhotoStrip(env: Env, photos: List<String>, now: Int = -1, starts: (Int) -> Boolean = { false }, go: (Int) -> Unit = {}) =
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.forEachIndexed { i, p -> key(p) {
            val label = tr("Photo %d", i + 1)
            Surface(Modifier.size(84.dp).clip(CORNER).then(if (starts(i)) Modifier.clickable { go(i) } else Modifier).semantics { contentDescription = label; selected = i == now }, CORNER, border = if (i == now) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null) { Photo(env, p, Modifier.fillMaxSize()) }
        } }
    }

/** The photos of the day one at a time, for the two to look at while they talk, with something to [ask] about each. */
@Composable internal fun DayPictures(env: Env, g: InterviewGuide, ask: Boolean = true) {
    if (!Shared.day(g)) return
    val photos = env.photos.of(g.id)
    if (photos.isEmpty()) return
    var at by rememberSaveable { mutableIntStateOf(0) }
    val n = at.coerceIn(photos.indices)
    Look(1f) {
        MarkedPage(env, photos[n], emptyList(), tr("Photo %d", n + 1))
        if (photos.size > 1) PhotoStrip(env, photos, n, { true }) { at = it }
    }
    if (ask) OneOf(env, Shared.asks)
}

/** Choosing the photos of a day and putting them in order. */
@Composable fun PhotosScreen(env: Env, g: InterviewGuide) {
    val all = env.photos.of(g.id)
    var failed by rememberSaveable { mutableStateOf(false) }
    val choose = env.phone.photoPicker(env.photos.room(g.id)) { new, some -> failed = some; env.phone.dropPhotos(env.photos.add(g.id, new)) }
    Page("Photos of the day", env, bottom = {
        if (env.phone.canAddPhotos && env.photos.room(g.id) > 0) { if (all.isEmpty()) Primary("Add photos", Icons.Filled.Add, onClick = choose) else OutlinedButton(choose, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(tr("Add more")) } }
        if (all.isNotEmpty()) Primary("They're in order") { env.back() }
    }) {
        Quiet(tr("Choose up to %d that show what happened. Put them in order together, and talk about which came first.", Shared.PHOTOS))
        if (failed) Quiet("Some of the photos couldn't be read.")
        all.forEachIndexed { i, p -> key(p) { Panel {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Photo(env, p, Modifier.size(104.dp).clip(CORNER), tr("Photo %d", i + 1))
                Text("${i + 1}", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton({ env.photos.move(g.id, i, i - 1) }, enabled = i > 0) { Icon(Icons.Filled.ArrowUpward, tr("Move photo %d earlier", i + 1)) }
                IconButton({ env.photos.move(g.id, i, i + 1) }, enabled = i < all.lastIndex) { Icon(Icons.Filled.ArrowDownward, tr("Move photo %d later", i + 1)) }
                IconButton({ env.photos.drop(g.id, p); env.phone.dropPhotos(listOf(p)) }) { Icon(Icons.Filled.Close, tr("Take out photo %d", i + 1)) }
            }
        } } }
        Quiet("The app keeps small copies on this phone, without the place where they were taken. They aren't in any backup, and nothing sends them. Ask the people in them if they mind.")
    }
}

/** The guide's recording of the day, with its photos following their voice. */
@Composable fun RememberedScreen(env: Env, g: InterviewGuide, open: (String) -> Unit) {
    val p = env.clips
    val story = env.privateLibrary.story(env.store.event(g.id).story)
    val shown = story?.let { Shared.still(it.photos, env.photos.of(g.id)) }.orEmpty()
    if (story == null || shown.isEmpty()) { EventScreen(env, g, open); return }
    val clip = remember(story) { story.toClip() }
    val now = if (p.on(clip)) Shared.at(shown, p.position) else 0
    val next = env.next(g)
    DisposableEffect(Unit) { onDispose { p.stop() } }
    CountTime(env.store, Unit, 300)
    env.phone.StayAwake(p.on(clip) && p.playing)
    Page(env.gist(g.line), env, bottom = {
        // While they only listen, nobody asks them to speak.
        if (next == EventStep.TELL && !env.settings.listenOnly) Primary("Now tell it yourself") { p.stop(); open("${Events.STEP}:${g.id}:${EventStep.TELL.ordinal}") }
        else Primary("Finish") { p.stop(); env.back() }
    }) {
        PlayBar(env, clip)
        Look(1f) {
            MarkedPage(env, shown[now].photo, emptyList(), tr("Photo %d", now + 1))
            if (shown.size > 1) PhotoStrip(env, shown.map { it.photo }, now, { shown[it].at >= 0 }) { n -> env.speaker.stop(); p.play(clip, shown[n].at) }
        }
        if (shown.count { it.at >= 0 } > 1) Quiet("Tap a photo to hear its part.")
    }
}
