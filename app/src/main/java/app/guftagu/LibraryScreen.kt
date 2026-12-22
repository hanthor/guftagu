package app.guftagu

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private val LENGTHS = listOf("Under 20 s" to 0f..20f, "20–45 s" to 20f..45f, "45–90 s" to 45f..90f, "Over 90 s" to 90f..1e6f)

/** Every installed recording, shortest first, narrowed by length, place and topic; and the packs they come in. */
@Composable fun LibraryScreen(env: Env, open: (String) -> Unit) {
    val packs = env.packs
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var length by rememberSaveable { mutableIntStateOf(-1) }
    var place by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableFloatStateOf(0f) }
    var message by remember { mutableStateOf<String?>(null) }
    var offers by remember { mutableStateOf<List<Offer>>(emptyList()) }

    fun work(job: () -> String?) {
        if (busy) return
        busy = true; done = 0f; message = null
        scope.launch {
            message = withContext(Dispatchers.IO) { try { job() } catch (e: Exception) { if (e is IOException && e.message in SAID) e.message else "That didn't work. Check the connection or the file, and try again." } }
            busy = false
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) work { context.contentResolver.openInputStream(uri)!!.use { packs.install(it) }; "Pack added." }
    }
    val all = env.library
    val on = packs.places.filter { it !in env.settings.placesOff }
    val shown = remember(all, length, place, topic) {
        val home = packs.installed.flatMap { p -> p.clips.map { it.id to p.title } }.toMap()
        all.filter { (length < 0 || it.seconds in LENGTHS[length].second) && (place.isEmpty() || home[it.id] == place) && (topic.isEmpty() || it.title == topic) }.sortedBy { it.seconds }
    }
    Page("More recordings", env, list = {
        if (packs.places.isNotEmpty()) item {
            Panel {
                Text(tr("Whose Urdu do you want to hear?"), style = MaterialTheme.typography.titleMedium)
                Quiet("Each place has its own way of speaking. One you turn off stays on your phone, but leaves Today, the course and this list.")
                packs.places.forEach { p ->
                    Row(Modifier.fillMaxWidth().toggleable(p in on, role = Role.Switch) { yes ->
                        if (!yes && place == p) place = ""
                        env.store.update { it.copy(placesOff = if (yes) it.placesOff - p else it.placesOff + p) }
                    }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr(p), style = MaterialTheme.typography.bodyLarge)
                            Quiet(tr("%d recordings", packs.installed.filter { it.title == p }.sumOf { it.clips.size }))
                        }
                        Switch(p in on, null)
                    }
                }
            }
        }
        if (all.isNotEmpty()) {
            item { Chips(LENGTHS.map { it.first }, LENGTHS.getOrNull(length)?.first ?: "") { length = LENGTHS.indexOfFirst { l -> l.first == it } } }
            if (on.size > 1) item { Chips(on, place) { place = it } }
            item { Chips(all.groupingBy { it.title }.eachCount().entries.sortedByDescending { it.value }.map { it.key }, topic) { topic = it } }
            item { Quiet(tr("%d recordings, shortest first", shown.size)) }
            items(shown, key = { it.id }) { c ->
                Entry(c.title, null, listOfNotNull(clock(c.seconds), who(c), tr(c.sub), c.ask?.let { if (env.settings.showHi || !env.settings.showUr) it.hi else it.ur }).joinToString(" · "), "clip:${c.id}" in env.store.finished) { open("clip:${c.id}") }
            }
        }
        val hidden = (env.content.clips + packs.clips).filter { it.id in env.store.hidden }
        if (hidden.isNotEmpty()) item {
            Panel {
                Text(tr("Recordings you've hidden"), style = MaterialTheme.typography.titleMedium)
                hidden.forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(tr(c.title), style = MaterialTheme.typography.bodyLarge); Quiet(clock(c.seconds) + " · " + tr(FAULTS.toMap().getValue(env.store.heard.getValue(c.id).fault!!))) }
                        TextButton({ env.store.flag(c.id, null) }) { Text(tr("Bring back")) }
                    }
                }
            }
        }
        item { Text(tr("Packs"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge) }
        items(packs.installed, key = { "pack:${it.id}" }) { p -> Installed(env, p, !busy) { work { packs.remove(p.id); "Pack removed. Your progress is kept." } } }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (BuildConfig.CATALOG.isNotEmpty()) Primary("Find packs to download", enabled = !busy) { work { offers = packs.offers(BuildConfig.CATALOG); if (offers.isEmpty()) "Nothing to download yet." else null } }
                OutlinedButton({ pick.launch(arrayOf("application/zip", "application/octet-stream")) }, Modifier.fillMaxWidth(), enabled = !busy) { Text(tr("Add a pack from a file")) }
                if (busy) { if (done > 0) LinearProgressIndicator({ done }, Modifier.fillMaxWidth()) else LinearProgressIndicator(Modifier.fillMaxWidth()) }
                message?.let { Quiet(it) }
            }
        }
        items(offers.filter { o -> packs.installed.none { it.id == o.id && it.version >= o.version } }, key = { "offer:${it.id}" }) { o ->
            Panel {
                Text(tr(o.title), style = MaterialTheme.typography.titleMedium)
                Quiet(tr("%d recordings, %d minutes", o.clips, o.minutes) + " · " + tr("%d MB", (o.bytes / 1_000_000).toInt()))
                FilledTonalButton({ work { packs.download(o) { done = it }; "Pack added." } }, enabled = !busy) { Text(tr("Download")) }
            }
        }
    })
}

/** What [Packs] says when it refuses a file; all of it is in urdu.txt. */
private val SAID = setOf("This pack needs a newer version of the app.", "This pack is damaged.", "This isn't a Guftagu pack.", "This pack is too big.", "There isn't room for this pack.",
    "The download was damaged. Try again.", "Only secure downloads are allowed.", "The library can't be reached right now.")

@Composable private fun Chips(options: List<String>, chosen: String, pick: (String) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o -> FilterChip(o == chosen, { pick(if (o == chosen) "" else o) }, { Text(tr(o)) }) }
    }

@Composable private fun Installed(env: Env, p: Pack, enabled: Boolean, remove: () -> Unit) = Panel {
    val links = LocalUriHandler.current
    var sure by remember { mutableStateOf(false) }
    Text(tr(p.title), style = MaterialTheme.typography.titleMedium)
    Quiet(tr("%d recordings, %d minutes", p.clips.size, (p.clips.sumOf { it.seconds.toDouble() } / 60).toInt()))
    if (!env.settings.urduOnly) {
        Quiet("${p.credit}, ${p.licence}. ${p.changes}")
        Row {
            TextButton({ runCatching { links.openUri(p.source) } }) { Text("Source") }
            if (p.licenceUrl.isNotEmpty()) TextButton({ runCatching { links.openUri(p.licenceUrl) } }) { Text("Licence") }
        }
    }
    TextButton({ if (sure) remove() else sure = true }, enabled = enabled) { Text(tr(if (sure) "Tap again to remove" else "Remove")) }
}
