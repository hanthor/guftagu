package app.guftagu

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val LENGTHS = listOf("Under 20 s" to 0f..20f, "20–45 s" to 20f..45f, "45–90 s" to 45f..90f, "Over 90 s" to 90f..1e6f)
private fun band(c: Clip) = LENGTHS.indexOfFirst { c.seconds < it.second.endInclusive }
/** The theme for recordings that no unit of the course covers. */
private const val OTHER = "other"

/** A theme's recordings, or all of them if [theme] is blank: the app's own and the downloaded ones together. */
private fun about(env: Env, theme: String): List<Clip> {
    val course = env.content.course
    val unit = course.find { it.id == theme }
    return when {
        theme.isEmpty() -> env.clipsBuiltIn + env.library
        unit != null -> env.clipsBuiltIn.filter { it.id in unit.clips } + unit.recordings(env.library)
        else -> { val known = course.flatMap { it.topics }.toSet(); env.library.filter { it.title !in known } }
    }.sortedBy { it.seconds }
}

@Composable private fun count(clips: Int) = if (clips == 1) tr("1 recording") else tr("%d recordings", clips)
@Composable private fun amount(clips: Int, minutes: Int) = count(clips) + " · " + if (minutes == 1) tr("1 minute") else if (minutes < 120) tr("%d minutes", minutes) else tr("%d hours", minutes / 60)
@Composable private fun size(list: List<Offer>) = tr("%d MB", (list.sumOf { it.bytes } / 1_000_000).toInt().coerceAtLeast(1))
private fun minutes(clips: List<Clip>) = (clips.sumOf { it.seconds.toDouble() } / 60).toInt()

/** One recording in a list. Downloaded ones are told apart by the question they answer, since many share a topic. */
@Composable fun Voice(env: Env, c: Clip, open: (String) -> Unit) = Panel(onClick = { open("clip:${c.id}") }) {
    val s = env.settings
    val ask = c.ask?.takeIf { s.showHi || s.showUr }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (ask == null) Text(tr(c.title), style = MaterialTheme.typography.titleMedium)
            else if (s.showHi) Text(ask.hi, fontFamily = Mukta, fontSize = 18.sp, lineHeight = 26.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            else Urdu(ask.ur, 18, Modifier.fillMaxWidth())
            Quiet(listOfNotNull(clock(c.seconds), ask?.let { tr(c.title) }, who(c), tr(c.sub)).joinToString(" · "))
        }
        if ("clip:${c.id}" in env.store.finished) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(start = 12.dp).size(20.dp), MaterialTheme.colorScheme.secondary)
    }
}

/** The way in to every recording: what to hear next, the themes, and getting more. */
@Composable fun Voices(env: Env, open: (String) -> Unit) {
    val s = env.store; val d = env.downloads
    val all = about(env, "")
    fun heard(c: Clip) = "clip:${c.id}" in s.finished
    if (d.running) DownloadBar(env, open)
    else if (BuildConfig.CATALOG.isNotEmpty() || env.packs.installed.isNotEmpty()) Panel(color = MaterialTheme.colorScheme.primaryContainer, onClick = { open("places") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Get more recordings"), style = MaterialTheme.typography.titleMedium)
                val left = d.left.sumOf { it.clips }
                Quiet(if (d.wanted.isNotEmpty()) "The download stopped partway." else if (left > 0) tr("%d more to download", left) else "Places and downloads")
            }
            Icon(Icons.Filled.Download, null)
        }
    }
    val next = (listOf(Course.plan(env.content, env.library, s).clip) + Course.next(all.filter { !heard(it) }, Ladder.aim(env.content, env.library, s))).filter { !heard(it) }.distinctBy { it.id }.take(3)
    if (next.isNotEmpty()) Text(tr("Next for you"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    next.forEach { Voice(env, it, open) }
    Text(tr("By theme"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    (env.content.course.map { it.id to it.title } + (OTHER to "Everything else")).forEach { (id, title) ->
        val list = about(env, id)
        if (list.isNotEmpty()) Entry(title, null, count(list.size) + list.count(::heard).let { if (it == 0) "" else " · " + tr("%d heard", it) }, list.all(::heard)) { open("library:$id") }
    }
    Entry("All recordings", null, amount(all.size, minutes(all)), false) { open("library") }
    val hidden = (env.content.clips + env.packs.clips).filter { it.id in s.hidden }
    if (hidden.isNotEmpty()) Panel {
        Text(tr("Recordings you've hidden"), style = MaterialTheme.typography.titleMedium)
        hidden.forEach { c ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(tr(c.title), style = MaterialTheme.typography.bodyLarge); Quiet(clock(c.seconds) + " · " + tr(FAULTS.toMap().getValue(s.heard.getValue(c.id).fault!!))) }
                TextButton({ s.flag(c.id, null) }) { Text(tr("Bring back")) }
            }
        }
    }
}

/** The recordings on one theme, or all of them, grouped by length and narrowed with chips. */
@Composable fun LibraryScreen(env: Env, theme: String, open: (String) -> Unit) {
    var length by rememberSaveable { mutableIntStateOf(-1) }
    var place by rememberSaveable { mutableStateOf("") }
    var fresh by rememberSaveable { mutableStateOf(false) }
    val unit = env.content.course.find { it.id == theme }
    val library = env.library; val built = env.clipsBuiltIn
    val all = remember(library, built, theme) { about(env, theme) }
    val home = remember(env.packs.installed) { env.packs.installed.flatMap { p -> p.clips.map { it.id to p.title } }.toMap() }
    // The app's own recordings are all from Lucknow.
    fun from(c: Clip) = home[c.id] ?: "Lucknow"
    val finished = env.store.finished.keys.toSet()
    val shown = remember(all, length, place, fresh, finished) { all.filter { (length < 0 || band(it) == length) && (place.isEmpty() || from(it) == place) && (!fresh || "clip:${it.id}" !in finished) } }
    val places = remember(all) { all.map(::from).distinct() }
    Page(if (theme.isEmpty()) "All recordings" else unit?.title ?: "Everything else", env, list = {
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(fresh, { fresh = !fresh }, { Text(tr("Not heard yet")) })
                LENGTHS.forEachIndexed { i, (l, _) -> if (all.any { band(it) == i }) FilterChip(length == i, { length = if (length == i) -1 else i }, { Text(tr(l)) }) }
            }
        }
        if (places.size > 1) item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                places.forEach { p -> FilterChip(place == p, { place = if (place == p) "" else p }, { Text(tr(p)) }) }
            }
        }
        if (shown.isEmpty()) item { Quiet("Nothing here with these choices.") }
        shown.groupBy(::band).forEach { (b, list) ->
            item(key = "band:$b") { Text(tr(LENGTHS[b].first) + " · " + count(list.size), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium) }
            items(list, key = { it.id }) { Voice(env, it, open) }
        }
    })
}

/** The queue at a glance, wherever the learner is. */
@Composable fun DownloadBar(env: Env, open: (String) -> Unit) = Panel(color = MaterialTheme.colorScheme.primaryContainer, onClick = { open("places") }) {
    Text(tr("Downloading recordings"), style = MaterialTheme.typography.titleMedium)
    LinearProgressIndicator({ env.downloads.progress }, Modifier.fillMaxWidth(), drawStopIndicator = {})
    Quiet(tr("%d to go", env.downloads.queued.sumOf { it.clips }))
}

/** Which places the learner hears, and downloading them. */
@Composable fun PlacesScreen(env: Env) {
    val packs = env.packs; val d = env.downloads
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun work(job: () -> String?) {
        if (busy) return
        busy = true; message = null
        scope.launch {
            message = withContext(Dispatchers.IO) { try { job() } catch (e: Exception) { Downloads.said(e) } }
            busy = false
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) work { context.contentResolver.openInputStream(uri)!!.use { packs.install(it) }; "Pack added." }
    }
    val online = BuildConfig.CATALOG.isNotEmpty()
    LaunchedEffect(Unit) { if (online) d.look() }
    Page("Get more recordings", env) {
        val left = d.left
        if (online) Panel(color = MaterialTheme.colorScheme.primaryContainer) {
            if (d.running) {
                Text(tr("Downloading recordings"), style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator({ d.progress }, Modifier.fillMaxWidth(), drawStopIndicator = {})
                Text(tr("%d to go", d.queued.sumOf { it.clips }) + " · " + size(d.queued), style = MaterialTheme.typography.bodyMedium)
                Text(tr("Carry on practising. Each part joins your library as it arrives. If you leave the app, it continues when you come back."), style = MaterialTheme.typography.bodyMedium)
                TextButton({ d.stop(d.queued) }) { Text(tr("Stop")) }
            } else if (d.wanted.isNotEmpty()) {
                Text(tr("The download stopped partway."), style = MaterialTheme.typography.titleMedium)
                Text(tr("%d to go", d.queued.sumOf { it.clips }), style = MaterialTheme.typography.bodyMedium)
                Primary(tr("Continue") + " · " + size(d.queued), Icons.Filled.Download) { d.go() }
                TextButton({ d.stop(d.queued) }) { Text(tr("Leave the rest")) }
            } else if (left.isNotEmpty()) {
                Text(amount(left.sumOf { it.clips }, left.sumOf { it.minutes }), style = MaterialTheme.typography.titleMedium)
                Text(tr("Real people, talking unscripted. Take everything at once, or choose places below."), style = MaterialTheme.typography.bodyMedium)
                Primary(tr("Download everything") + " · " + size(left), Icons.Filled.Download) { d.get(left) }
            } else Text(tr(if (packs.installed.isEmpty()) "Nothing to download yet." else "You have every recording there is so far."), style = MaterialTheme.typography.titleMedium)
            if (d.metered && (left.isNotEmpty())) Text(tr("You're on mobile data."), style = MaterialTheme.typography.bodyMedium)
            d.problem?.let { Text(tr(it), style = MaterialTheme.typography.bodyMedium) }
        }
        Text(tr("Whose voices do you want to hear?"), style = MaterialTheme.typography.titleLarge)
        Quiet("Each place has its own way of speaking. One you turn off stays on your phone, but leaves Today, the course and your lists.")
        d.places.forEach { p -> key(p.title) { PlaceCard(env, p) { work { packs.remove(p.have.map { it.id }); "Recordings removed. Your progress is kept." } } } }
        if (online) Panel {
            Row(Modifier.fillMaxWidth().toggleable(env.settings.keepUp, role = Role.Switch) { on -> env.store.update { it.copy(keepUp = on) } }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Get new recordings by themselves"), style = MaterialTheme.typography.titleMedium)
                    Quiet("Once a day at most, on Wi-Fi, for the places you already have")
                }
                Switch(env.settings.keepUp, null, Modifier.padding(start = 12.dp))
            }
        }
        OutlinedButton({ pick.launch(arrayOf("application/zip", "application/octet-stream")) }, Modifier.fillMaxWidth(), enabled = !busy) { Text(tr("Add a pack from a file")) }
        message?.let { Quiet(it) }
        if (packs.installed.isNotEmpty()) Credits(env)
    }
}

@Composable private fun PlaceCard(env: Env, p: Place, remove: () -> Unit) = Panel {
    val d = env.downloads
    var sure by remember { mutableStateOf(false) }
    val on = p.title !in env.settings.placesOff
    val name: @Composable () -> Unit = {
        Text(tr(p.title), style = MaterialTheme.typography.titleLarge)
        Quiet(if (p.have.isEmpty()) amount(p.offers.sumOf { it.clips }, p.offers.sumOf { it.minutes }) else amount(p.clips, minutes(p.have.flatMap { it.clips })))
    }
    if (p.have.isEmpty()) Column { name() }
    else Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch) { yes -> env.store.update { it.copy(placesOff = if (yes) it.placesOff - p.title else it.placesOff + p.title) } }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { name() }
        Switch(on, null)
    }
    val coming = p.left.filter { it.id in d.wanted }
    if (coming.isNotEmpty()) {
        LinearProgressIndicator({ d.progress(p) }, Modifier.fillMaxWidth(), drawStopIndicator = {})
        Quiet(if (!d.running) "The download stopped partway." else if (d.current in coming) "Downloading…" else "Waiting its turn")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (coming.isNotEmpty()) TextButton({ d.stop(coming) }) { Text(tr("Cancel")) }
        else if (p.left.isNotEmpty()) FilledTonalButton({ d.get(p.left) }) {
            Text(tr(if (p.have.isEmpty()) "Download" else if (p.onlyUpdates) "Get corrections" else "Get the rest") + " · " + size(p.left))
        }
        if (p.have.isNotEmpty() && coming.isEmpty()) TextButton({ if (sure) { sure = false; remove() } else sure = true }) { Text(tr(if (sure) "Tap again to remove" else "Remove")) }
    }
}

/** Who made the downloaded recordings, once for each source. */
@Composable private fun Credits(env: Env) = Panel {
    val links = LocalUriHandler.current
    Text(tr("About the recordings"), style = MaterialTheme.typography.titleMedium)
    if (env.settings.urduOnly) Quiet("Credits and licences appear here in English when No English is off.")
    else env.packs.installed.groupBy { listOf(it.credit, it.source, it.licence, it.licenceUrl) }.values.forEach { same ->
        val p = same[0]
        Quiet("${same.map { it.title }.distinct().joinToString(", ")}: ${p.credit}, ${p.licence}. ${same.map { it.changes }.distinct().joinToString(" ")}")
        Row {
            TextButton({ runCatching { links.openUri(p.source) } }) { Text("Source") }
            if (p.licenceUrl.isNotEmpty()) TextButton({ runCatching { links.openUri(p.licenceUrl) } }) { Text("Licence") }
        }
    }
}
