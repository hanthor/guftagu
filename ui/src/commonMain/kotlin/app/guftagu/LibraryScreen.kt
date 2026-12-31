package app.guftagu

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val LENGTHS = listOf("Under 20 s" to 0f..20f, "20–45 s" to 20f..45f, "45–90 s" to 45f..90f, "Over 90 s" to 90f..1e6f)
private fun band(c: Clip) = LENGTHS.indexOfFirst { c.seconds < it.second.endInclusive }
/** A theme's recordings, or all of them if [theme] is blank. */
internal fun about(env: Env, theme: String) = Course.about(env.content, env.clipsBuiltIn, env.library, theme)

@Composable internal fun count(clips: Int) = if (clips == 1) tr("1 recording") else tr("%d recordings", clips)
@Composable private fun amount(clips: Int, minutes: Int) = count(clips) + " · " + if (minutes == 1) tr("1 minute") else if (minutes < 120) tr("%d minutes", minutes) else tr("%d hours", minutes / 60)
@Composable internal fun size(list: List<Offer>) = tr("%d MB", (list.sumOf { it.bytes } / 1_000_000).toInt().coerceAtLeast(1))
private fun minutes(clips: List<Clip>) = (clips.sumOf { it.seconds.toDouble() } / 60).toInt()

private val FITS = mapOf(Fit.EASY to "Easy for you", Fit.RIGHT to "Your level", Fit.STRETCH to "A stretch", Fit.HARD to "Hard for now")

/** How [c] is spoken, where that stands out. */
fun manner(env: Env, c: Clip): String? = env.content.pace[c.id]?.let { if (it.clear < Pace.DIM) "Hard to make out" else if (it.rate >= Pace.FAST) "Fast speech" else if (it.rate <= Pace.SLOW) "Slow speech" else null }

/** One recording in a list: its title, who speaks, and whether it suits the learner, with a new word or two. [found] is the line a search turned up. */
@Composable fun Voice(env: Env, c: Clip, open: (String) -> Unit, aim: Aim = env.aim, found: Line? = null, /** Whether to show what it's about, where the list mixes themes. */ pictured: Boolean = false) = Panel(onClick = { open("clip:${c.id}") }) {
    val s = env.settings
    fun face(l: Line) = env.short(l)
    val new = remember(c.id, aim.words) { aim.news(c) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (pictured) Thumb(env, "theme:" + Course.theme(env.content, c))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(called(c), style = MaterialTheme.typography.titleMedium)
            Quiet(listOf(clock(c.seconds), who(c), tr(c.sub)).joinToString(" · "))
            Text(tr(FITS.getValue(aim.fit(c))) + (manner(env, c)?.let { " · " + tr(it) } ?: "") + if (new.isEmpty()) "" else " · " + tr("New: %s", new.joinToString(if (s.urduOnly && !s.appInHi) "، " else ", ", transform = ::face)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
            found?.let { Text("“" + face(it) + "”", style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        if ("clip:${c.id}" in env.store.finished) Icon(Icons.Filled.CheckCircle, tr("Done"), Modifier.padding(start = 12.dp).size(20.dp), MaterialTheme.colorScheme.secondary)
    }
}

/** Why today's recording was chosen, in one sentence. */
/** A word of common.txt in the letters the learner reads. */
@Composable fun written(env: Env, ur: String): String { val s = env.settings; if (s.showUr) return ur
    val l = env.book()?.find(Line(ur, "", "", "")) ?: return ur; val h = l.head.line.takeIf { l.at == 0 && Content.words(it.ur) == listOf(ur) } ?: return ur
    return if (h.hi.isBlank()) h.one(!s.showHi && s.roman, true) else if (s.showHi) h.hi else Roman.of(h.hi) }

@Composable fun reason(env: Env, p: Pick) = when (p.why) {
    Why.PLACE -> tr("Someone from %s, the place you chose.", tr(Places.shown(env.settings.place)))
    Why.INTEREST -> tr("It's about something you like: %s.", tr(p.interest))
    Why.WORDS -> tr("It has words you're learning: %s.", p.interest.split(" ").map { written(env, it) }.joinToString("، "))
    Why.UNIT -> tr("It goes with the unit you're on.")
    Why.LEVEL -> tr("Its length and its words suit your level.")
    Why.STRETCH -> tr("It's a little harder than usual, on purpose.")
    Why.AGAIN -> tr("It was too hard last time, and you've had a rest from it.")
    Why.REST -> tr("You've heard the ones that suit your level, so here is an earlier one again.")
    Why.NEAREST -> tr("Nothing new suits your level exactly. This comes closest.")
}

/** Offers the recordings from the place the learner chose, if they aren't on the phone, and shows them coming. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun PlaceOffer(env: Env, later: (() -> Unit)? = null) {
    val place = env.settings.place; val d = env.downloads
    val left = missing(env).ifEmpty { return }
    Panel(color = MaterialTheme.colorScheme.primaryContainer) {
        if (left.any { it.id in d.wanted }) {
            Text(tr(if (d.running) "Downloading recordings" else "The download stopped partway."), style = MaterialTheme.typography.titleMedium)
            if (d.running) { LinearProgressIndicator({ d.progress }, Modifier.fillMaxWidth(), drawStopIndicator = {}); Text(tr("You can carry on meanwhile."), style = MaterialTheme.typography.bodyMedium) }
            else {
                if (d.metered) Text(tr("You're on mobile data."), style = MaterialTheme.typography.bodyMedium)
                FilledTonalButton({ d.go() }) { Text(tr("Continue")) }
            }
        } else {
            val n = left.sumOf { it.from.getValue(place) }; val all = left.sumOf { it.clips }
            Text(tr("Voices from %s", tr(Places.shown(place))), style = MaterialTheme.typography.titleMedium)
            Text(tr("%d recordings, not on your phone yet.", n) + if (all > n) " " + tr("They come together with %d from other places nearby.", all - n) else "", style = MaterialTheme.typography.bodyMedium)
            if (d.metered) Text(tr("You're on mobile data."), style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalButton({ d.get(left) }) { Text(tr("Download") + " · " + size(left)) }
                if (d.left.size > left.size) {
                    OutlinedButton({ d.later(gather(env)); env.store.update { it.copy(askedMore = true, keepUp = true) } }) {
                        Text(tr("Download everything") + " · " + size(d.left))
                    }
                }
                later?.let { TextButton(it) { Text(tr("Not now")) } }
            }
        }
        d.problem?.let { Text(tr(it), style = MaterialTheme.typography.bodyMedium) }
    }
}
/** The packs with recordings from the learner's place that aren't on the phone at all. */
fun missing(env: Env) = if (env.settings.place.isEmpty()) emptyList() else env.downloads.from(env.settings.place).filter { o -> env.packs.installed.none { it.id == o.id } }

/** Chooses the place to hear most. A new one brings back its recordings, if they were turned off, and the offer to download them. */
fun choosePlace(env: Env, p: String) {
    env.store.update { it.withPlace(p).copy(askedMore = it.askedMore && p == it.place, placesOff = if (p.isEmpty()) it.placesOff else it.placesOff - env.downloads.from(p).map { o -> o.title }.toSet()) }
    env.speaker.choose()
}

/** What choosing Pakistan changes, with the voice and slider as they are. */
@Composable fun PakistanNote(env: Env) {
    val set = env.settings
    if (!set.pakistani) return
    Quiet("There are no recordings from Pakistan yet.")
    Quiet(if (set.voice == "ur") "Reading aloud uses Pakistani Urdu where the phone has it."
        else "Reading aloud uses Hindi first. Moving the slider towards Urdu, and Voice to “Urdu first”, gives Pakistani Urdu.")
    Quiet(if (set.hindiFirst) "Speech check listens in Hindi first." else "Speech check listens in Pakistani Urdu where the phone has it.")
}

/** The place to hear most, or anywhere. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun PlacePicker(env: Env, showOffer: Boolean = true) {
    val d = env.downloads; val set = env.settings
    if (d.towns.isEmpty()) return
    Text(tr("Which place do you want to hear most?"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    Quiet("You'll hear more from there, but other places too. The numbers are how many recordings there are.")
    // The list is long, so the offer that follows a choice may be out of sight.
    val see = remember { BringIntoViewRequester() }; var chose by remember { mutableIntStateOf(0) }
    if (showOffer) LaunchedEffect(chose) { if (chose > 0) see.bringIntoView() }
    var all by rememberSaveable { mutableStateOf(false) }
    val towns = if (all || d.towns.size <= FIRST_PLACES + 2) d.towns else d.towns.filterIndexed { i, (p, _) -> i < FIRST_PLACES || p == set.place }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Pakistan is a course's Urdu; a Bengali language has no use for it.
        val abroad = if (Voice.bengali(env.content.language.voices)) emptyList() else listOf(Places.PAKISTAN to 0)
        (listOf("" to 0) + towns + abroad).forEach { (p, n) -> FilterChip(set.place == p, { choosePlace(env, p); chose++ }, { Text(if (p.isEmpty()) tr("Anywhere") else tr(Places.shown(p)) + if (n > 0) " · $n" else "", Modifier.padding(vertical = 10.dp)) }) }
    }
    if (towns.size < d.towns.size) TextButton({ all = true }) { Text(tr("More places")) }
    PakistanNote(env)
    d.towns.firstOrNull { it.first == set.place && it.second in 1 until 100 }?.let { (p, n) ->
        Quiet(tr("%s has %d recordings so far, so nearby and other places will fill in the rest.", tr(Places.shown(p)), n))
    }
    if (showOffer) Box(Modifier.bringIntoViewRequester(see)) { PlaceOffer(env) }
}

private const val FIRST_PLACES = 8

/** Up to three recordings from [all] to hear next, reusing [aim] instead of rebuilding it. */
internal fun upNext(env: Env, all: List<Clip>, aim: Aim): List<Clip> = if (env.course) {
    val offeredId = env.store.offer?.takeIf { it.day == env.store.day() }?.items?.find { it.kind == Act.HEAR }?.key?.substringAfter(':')
    val first = offeredId?.let { id -> all.find { it.id == id } } ?: run {
        val unit = if (env.settings.unit.isNotEmpty()) Course.now(env.content, env.library, env.store) else null
        Course.pick(env.content, env.library, unit, env.store.past(), env.store.day(), env.store.heard, aim, env.settings.interests, env.store.passed).clip
    }
    Course.ahead(first, all, aim, env.store)
} else Course.unheard(all, aim, env.store)

/** Computes [upNext] synchronously for small libraries and off the main thread for large downloaded libraries, caching the latest result on [Env]. */
@Composable internal fun rememberUpNext(env: Env, library: List<Clip>, built: List<Clip>, aim: Aim): List<Clip> {
    val key = listOf(library, built, aim, env.store.day(), env.store.offer?.items?.firstOrNull { it.kind == Act.HEAR }?.key, env.settings.interests, env.settings.unit)
    val cached = env.lastUpNext
    if (cached != null && env.lastUpNextKey == key) return cached
    if (library.size <= 30) {
        return remember(key) {
            upNext(env, Course.about(env.content, built, library, ""), aim).also {
                env.lastUpNextKey = key
                env.lastUpNext = it
            }
        }
    }
    return produceState(initialValue = cached.orEmpty(), key) {
        val computed = withContext(slowly) { upNext(env, Course.about(env.content, built, library, ""), aim) }
        env.lastUpNextKey = key
        env.lastUpNext = computed
        value = computed
    }.value
}

/** The way in to every recording: what to hear next, the themes, and getting more. */
@Composable fun Voices(env: Env, open: (String) -> Unit) {
    val s = env.store; val d = env.downloads
    val library = env.library
    val built = env.clipsBuiltIn
    val totalClips = built.size + library.size
    val totalMinutes = remember(library, built) { minutes(built) + minutes(library) }
    fun heard(c: Clip) = "clip:${c.id}" in s.finished
    if (d.running) DownloadBar(env, open)
    else Panel(color = MaterialTheme.colorScheme.primaryContainer, onClick = { open("places") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Get more recordings"), style = MaterialTheme.typography.titleMedium)
                val left = d.left.sumOf { it.clips }
                Quiet(if (d.wanted.isNotEmpty()) "The download stopped partway." else if (left > 0) tr("%d more to download", left) else if (!d.online && env.packs.installed.isEmpty()) "Add a pack from a file" else "Places and downloads")
            }
            Icon(Icons.Filled.Download, null)
        }
    }
    val aim = env.aim
    val next = rememberUpNext(env, library, built, aim)
    if (next.isNotEmpty()) Text(tr("Next for you"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
    next.forEach { Voice(env, it, open, aim, pictured = true) }
    if (env.course && env.packs.installed.isNotEmpty()) Entry("One question, several voices", null, tr("Hear how different people answer it, then answer it yourself"), false) { open("rounds") }
    FlowEntry(env, open)
    ShelfEntry(env, open)
    val personal = env.privateLibrary.clips
    if (env.phone.canImportAudio || personal.isNotEmpty()) {
        var importError by remember { mutableStateOf<String?>(null) }
        val pickAudio = env.phone.audioPicker { imp, err ->
            if (imp != null) {
                importError = null
                env.pendingImport = imp
                open("studio:import")
            } else if (!err.isNullOrBlank()) {
                importError = err
            }
        }
        Text(tr("Personal recordings"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        Quiet("Kept privately on this phone only.")
        NewWords.sets(env.privateLibrary.stories).forEach { NewWordsEntry(env, it, open) }
        Retellings.sets(env.privateLibrary.stories).forEach { RetoldEntry(env, it, open) }
        personal.filterNot { NewWords.mine(it.id) || Retellings.mine(it.id) }.forEach { c ->
            Entry(c.title, null, c.sub, "clip:${c.id}" in s.finished, Pic(env, "voices")) { open("clip:${c.id}") }
        }
        if (env.phone.canImportAudio) {
            OutlinedButton(pickAudio, Modifier.fillMaxWidth()) { Text(tr("Import a recording")) }
        }
        importError?.let { Quiet(it) }
    }
    // Themes are the course's units. Group once instead of sorting per unit.
    if (env.course) {
        val byTheme = remember(library, built, env.content.course) {
            val units = env.content.course
            val map = HashMap<String, MutableList<Clip>>()
            units.forEach { u -> map[u.id] = ArrayList() }
            val other = ArrayList<Clip>()
            val clipUnits = HashMap<String, MutableList<String>>()
            val topicUnits = HashMap<String, MutableList<String>>()
            val knownTopics = HashSet<String>()
            units.forEach { u ->
                u.clips.forEach { cid -> clipUnits.getOrPut(cid) { ArrayList() }.add(u.id) }
                u.topics.forEach { t -> knownTopics.add(t); topicUnits.getOrPut(t) { ArrayList() }.add(u.id) }
            }
            built.forEach { c -> clipUnits[c.id]?.forEach { uid -> map.getValue(uid).add(c) } }
            library.forEach { c ->
                val matched = topicUnits[c.title]
                if (matched != null) matched.forEach { uid -> map.getValue(uid).add(c) }
                if (c.title !in knownTopics) other.add(c)
            }
            map[Course.OTHER] = other
            map
        }
        Text(tr("By theme"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        Tiles((env.content.course.map { it.id to it.title } + (Course.OTHER to "Everything else")).map { (id, title) -> Triple(id, title, byTheme[id].orEmpty()) }.filter { it.third.isNotEmpty() }) { (id, title, list), m ->
            Tile(env, "theme:$id", title, null, count(list.size) + list.count(::heard).let { if (it == 0) "" else " · " + tr("%d heard", it) }, list.all(::heard), m) { open("library:$id") }
        }
    }
    Entry("All recordings", null, amount(totalClips, totalMinutes), false) { open("library") }
    val hidden = (env.content.clips + env.packs.clips).filter { it.id in s.hidden }
    if (hidden.isNotEmpty()) Panel {
        Text(tr("Recordings you've hidden"), style = MaterialTheme.typography.titleMedium)
        hidden.forEach { c ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(called(c), style = MaterialTheme.typography.bodyLarge); Quiet(clock(c.seconds) + " · " + tr(FAULTS.toMap().getValue(s.heard.getValue(c.id).fault!!))) }
                TextButton({ s.flag(c.id, null) }) { Text(tr("Bring back")) }
            }
        }
    }
}

/** Every recording on one theme, or on any, the shortest first, in groups by length. A search and chips narrow it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun LibraryScreen(env: Env, theme: String, open: (String) -> Unit) {
    var length by rememberSaveable { mutableIntStateOf(-1) }
    var place by rememberSaveable { mutableStateOf("") }
    var fresh by rememberSaveable { mutableStateOf(false) }
    var level by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val unit = env.content.course.find { it.id == theme }
    val library = env.library; val built = env.clipsBuiltIn
    val all = remember(library, built, theme) { about(env, theme) }
    val home = remember(env.packs.installed) { env.packs.installed.flatMap { p -> p.clips.map { it.id to p.title } }.toMap() }
    // The app's own recordings are all from Lucknow; another language's are from the first place in its settings.
    fun from(c: Clip) = home[c.id] ?: if (env.course) "Lucknow" else env.content.language.places.first()
    val finished = env.store.finished.keys.toSet()
    val aim = env.aim
    // Nothing is read through until somebody searches. It's all read once, whichever theme is open.
    val asked = query.isNotBlank()
    val every = remember(library, built) { built + library }; val search = env.finding(every, asked)
    val found by produceState<List<Finding>?>(null, search, all, query) { value = if (query.isBlank()) null else search?.let { withContext(slowly) { val here = all.mapTo(HashSet()) { it.id }; it.find(query).filter { f -> f.clip.id in here } } } }
    val lines = if (asked) found?.associate { it.clip.id to it.line } else null
    val levels = remember(all) { all.associate { it.id to Curriculum.clipPhase(it, env.content.common, env.content.pace) } }
    val base = remember(all, found, asked, length, level, fresh, finished) {
        (if (asked) found.orEmpty().map { it.clip } else all)
            .filter { (level == 0 || levels[it.id] == level) && (length < 0 || band(it) == length) && (!fresh || "clip:${it.id}" !in finished) }
    }
    val placeCounts = remember(base) { base.groupingBy(::from).eachCount() }
    val shown = remember(base, place) { if (place.isEmpty()) base else base.filter { from(it) == place } }
    // Settled here with [shown]: the list below reads state late, and would say "nothing found" for a moment when results arrive.
    val looking = asked && found == null
    val places = remember(all, placeCounts, place) {
        (all.map(::from).distinct() + listOfNotNull(place.takeIf { it.isNotEmpty() }))
            .distinct()
            .sortedWith(compareByDescending<String> { placeCounts[it] ?: 0 }.thenBy { it })
    }
    val hasFilter = place.isNotEmpty() || length >= 0 || level > 0 || fresh
    Page(if (theme.isEmpty()) "All recordings" else unit?.title ?: "Everything else", env, list = {
        item {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(tr("Search by word or title")) }, singleLine = true,
                trailingIcon = { if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Filled.Close, tr("Clear")) } })
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(fresh, { fresh = !fresh }, { Text(tr("Not heard yet")) })
                LENGTHS.forEachIndexed { i, (l, _) -> if (all.any { band(it) == i }) FilterChip(length == i, { length = if (length == i) -1 else i }, { Text(tr(l)) }) }
                // In the same row, so the recordings stay near the top of a small screen.
                levels.values.distinct().sorted().takeIf { env.course && it.size > 1 }?.forEach { n -> FilterChip(level == n, { level = if (level == n) 0 else n }, { Text(tr("Level %d", n)) }) }
            }
        }
        if (places.size > 1) item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                places.forEach { p ->
                    val n = placeCounts[p] ?: 0
                    FilterChip(place == p, { place = if (place == p) "" else p }, { Text(tr(p) + " · $n") })
                }
            }
        }
        if (looking) item { Quiet("One moment…") }
        else if (shown.isEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Quiet(if (asked) "Nothing found. Try another spelling, or fewer letters." else "Nothing here with these choices.")
                if (!asked && hasFilter) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (place.isNotEmpty() && base.isNotEmpty()) {
                            FilledTonalButton({ place = "" }) { Text(tr("Show all places") + " · ${base.size}") }
                        }
                        TextButton({ place = ""; length = -1; level = 0; fresh = false }) { Text(tr("Clear filters")) }
                    }
                }
            }
        }
        else if (asked) {
            item { Text(count(shown.size), style = MaterialTheme.typography.titleMedium) }
            items(shown, key = { it.id }) { Voice(env, it, open, aim, lines?.get(it.id), pictured = theme.isEmpty()) }
        } else {
            item { Quiet(amount(shown.size, minutes(shown))) }
            shown.groupBy(::band).forEach { (b, list) ->
                item(key = "band:$b") { Text(tr(LENGTHS[b].first) + " · " + count(list.size), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium) }
                items(list, key = { it.id }) { Voice(env, it, open, aim, pictured = theme.isEmpty()) }
            }
            if (shown.size in 1..4 && place.isNotEmpty() && base.size > shown.size) {
                item(key = "show-all-places") {
                    Panel {
                        Quiet(tr("Only %d recordings are turned on right now.", shown.size))
                        OutlinedButton({ place = "" }) { Text(tr("Show all places") + " · ${base.size}") }
                    }
                }
            }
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
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun work(job: () -> String?) {
        if (busy) return
        busy = true; message = null
        scope.launch {
            message = withContext(slowly) { try { job() } catch (e: Exception) { d.said(e) } }
            busy = false
        }
    }
    val pick = env.phone.packer { install -> work { install(); "Pack added." } }
    val online = d.online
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
        if (d.places.isNotEmpty()) {
            Text(tr("Whose voices do you want to hear?"), style = MaterialTheme.typography.titleLarge)
            Quiet(if (env.course) "Each place has its own way of speaking. One you turn off stays on your phone, but leaves Today, the course and your lists." else "Each place has its own way of speaking. One you turn off stays on your phone, but leaves Today and your lists.")
        }
        if (env.settings.placesOff.isNotEmpty() && env.library.size < 100 && env.packs.clips.size > env.library.size) {
            Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
                Quiet(tr("Only %d recordings are turned on right now.", env.library.size))
                TextButton({ env.store.update { it.copy(placesOff = emptySet()) } }) { Text(tr("Turn all places on")) }
            }
        }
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
        OutlinedButton({ pick() }, Modifier.fillMaxWidth(), enabled = !busy) { Text(tr("Add a pack from a file")) }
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
