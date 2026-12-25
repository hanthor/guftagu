package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.SYSTEM
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** The queue of packs being downloaded, as the screens see it. */
interface Downloading {
    /** Whether there is anywhere to download from. */
    val online: Boolean
    val running: Boolean
    /** Ids of the packs asked for and not yet here. */
    val wanted: List<String>
    val current: Offer?
    /** What went wrong last, as a text from urdu.txt. */
    val problem: String?
    /** Whether a download now would use mobile data. */
    val metered: Boolean
    val places: List<Place>
    val left: List<Offer>
    /** The places with enough recordings to choose from, the fullest first. */
    val towns: List<Pair<String, Int>>
    val queued: List<Offer>
    /** How far the whole queue has come. */
    val progress: Float
    fun progress(p: Place): Float
    /** The packs with anyone from [place] in them. */
    fun from(place: String): List<Offer>
    fun look()
    fun get(list: List<Offer>)
    /** Asks for [list] without using mobile data for it: what can't come now comes once there is Wi-Fi. */
    fun later(list: List<Offer>)
    fun stop(list: List<Offer>)
    fun go()
    /** What to tell the learner about [e], as a text from urdu.txt. */
    fun said(e: Throwable): String
}

/** Everything from one place: what is on the phone, and what is still to get, corrected versions included. */
data class Place(val title: String, val have: List<Pack>, val offers: List<Offer>, val left: List<Offer>) {
    val clips get() = have.sumOf { it.clips.size }
    /** Whether all that is left is newer versions of packs already here. */
    val onlyUpdates get() = left.isNotEmpty() && left.all { o -> have.any { it.id == o.id } }
}

/**
 * The queue of packs being downloaded. It belongs to the app rather than a screen, so practice can go on meanwhile. What is still wanted
 * is kept in [file], so a queue cut short can be continued later. [bundled] is the catalogue the app was built with and [titles] the recordings' titles, for use before going online.
 */
@OptIn(ExperimentalTime::class)
class Downloads(private val packs: Packs, private val catalog: String, private val file: Path, private val bundled: String? = null,
                private val unmetered: () -> Boolean = { true }, private val mobile: () -> Boolean = { false }, private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
                private val titles: String? = null, private val background: (() -> Unit) -> Unit = ::inBackground) : Downloading {
    private val fs = FileSystem.SYSTEM
    private val lock = lock()
    override val online get() = catalog.isNotEmpty()
    var offers by mutableStateOf<List<Offer>>(emptyList()); private set
    /** Ids of the packs asked for and not yet here. */
    override var wanted by mutableStateOf<List<String>>(emptyList()); private set
    override var running by mutableStateOf(false); private set
    var checking by mutableStateOf(false); private set
    override var current by mutableStateOf<Offer?>(null); private set
    var part by mutableFloatStateOf(0f); private set
    /** What went wrong last, as a text from urdu.txt. */
    override var problem by mutableStateOf<String?>(null); private set
    private var batch by mutableStateOf(0L)
    private var checkedAt = 0L
    private var live = false
    private var loaded = false
    /** Ids of the packs the learner asked for while on mobile data, having been told so. Only these may use it, and only until this run ends. */
    private val allowed = mutableSetOf<String>()
    /** Whether the app came to the front during this run. */
    private var cameBack = false
    /** Whether a download now would use mobile data. */
    override val metered get() = mobile()

    override val places: List<Place> get() {
        val here = packs.installed
        return (offers.map { it.title } + here.map { it.title }).distinct().map { t ->
            val of = offers.filter { it.title == t }
            Place(t, here.filter { it.title == t }, of, of.filter { !has(it) })
        // Lucknow leads; it's what the app teaches.
        }.sortedWith(compareBy({ it.title != "Lucknow" }, { p -> -maxOf(p.offers.sumOf { it.clips }, p.clips) }))
    }
    override val left get() = offers.filter { !has(it) }
    /** The places with enough recordings to choose from, the fullest first. */
    override val towns: List<Pair<String, Int>> get() = (offers.filter { it.from.isNotEmpty() }.flatMap { it.from.entries.map { e -> e.key to e.value } } + packs.installed.filter { p -> offers.none { it.id == p.id && it.from.isNotEmpty() } }.flatMap { p -> p.clips.map { Places.of(it.sub) to 1 } })
        .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }.filter { it.value >= Places.FEW }.toList().sortedByDescending { it.second }
    /** The packs with anyone from [place] in them. */
    override fun from(place: String) = offers.filter { place in it.from }
    override val queued get() = offers.filter { it.id in wanted }
    /** How far the whole queue has come. */
    override val progress get() = if (batch <= 0) 0f else (1f - (queued.sumOf { it.bytes } - part * (current?.bytes ?: 0)) / batch).coerceIn(0f, 1f)
    override fun progress(p: Place): Float {
        val total = p.offers.sumOf { it.bytes }.coerceAtLeast(1)
        val now = current   // Read once: the download changes it on another thread.
        return (1f - (p.left.sumOf { it.bytes } - if (now != null && now in p.left) part * now.bytes else 0f) / total).coerceIn(0f, 1f)
    }
    private fun has(o: Offer) = packs.installed.any { it.id == o.id && it.version >= o.version }

    /** Reads what was known last time. Call it once the packs are loaded, off the main thread. */
    fun load() = lock.hold { if (!loaded) { loaded = true; read() } }

    private fun read() {
        listOfNotNull(titles, runCatching { fs.read(named) { readUtf8() } }.getOrNull()).forEach(packs::label)
        val saved = runCatching { Json.parseToJsonElement(fs.read(file) { readUtf8() }).jsonObject }.getOrNull()
        text = (saved?.get("catalog") as? JsonPrimitive)?.contentOrNull
        val known = listOfNotNull(bundled, text).flatMap { runCatching { packs.offers(catalog, it) }.getOrDefault(emptyList()) }
        offers = known.groupBy { it.id }.map { (_, v) -> v.maxBy { it.version } }
        checkedAt = (saved?.get("checked") as? JsonPrimitive)?.longOrNull ?: 0
        wanted = (saved?.get("wanted") as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.filter { id -> left.any { it.id == id } }
        batch = queued.sumOf { it.bytes }
    }

    private var text: String? = null
    private val named = "$file.titles".toPath()
    private fun save() { runCatching {
        val o = buildJsonObject { put("checked", checkedAt); put("catalog", text ?: ""); putJsonArray("wanted") { wanted.forEach { add(JsonPrimitive(it)) } } }
        fs.write(file) { writeUtf8(o.toString()) }
    } }

    private fun check() {
        checking = true
        try {
            val t = packs.catalog(catalog); val o = packs.offers(catalog, t)
            lock.hold { text = t; offers = o; checkedAt = now(); live = true; save() }
            // Better names are nice to have; nothing waits for them.
            runCatching { packs.titles(catalog, t)?.takeIf { it.version > packs.labels.version }?.let { val new = packs.fetch(it); if (packs.label(new)) fs.write(named) { writeUtf8(new) } } }
        } finally { checking = false }
    }

    /** Looks for new recordings, when the learner opens the page about them. */
    override fun look() {
        if (checking || running || live && now() - checkedAt < 600_000) return
        background { problem = try { load(); check(); null } catch (e: Exception) { said(e).let { if (it == Packs.FAILED) "The library can't be reached right now." else it } } }
    }

    override fun get(list: List<Offer>) { add(list); start(if (mobile()) list.map { it.id } else emptyList()) }

    override fun later(list: List<Offer>) { add(list); if (unmetered()) start(emptyList()) }

    private fun add(list: List<Offer>) {
        lock.hold {
            val fresh = list.filter { it.id !in wanted && !has(it) }
            if (wanted.isEmpty()) batch = 0
            batch += fresh.sumOf { it.bytes }
            wanted = wanted + fresh.map { it.id }
            save()
        }
    }

    /** Leaves the rest of [list] undownloaded. What has already arrived stays. */
    override fun stop(list: List<Offer>) = lock.hold {
        val gone = list.filter { it.id in wanted }
        val ids = gone.map { it.id }.toSet()
        batch -= gone.sumOf { it.bytes }; wanted = wanted - ids; allowed -= ids
        if (wanted.isEmpty()) problem = null
        save()
    }

    /** Works through the queue; also picks it up again after a failure. This is the learner asking for all of it, so on mobile data all of it may use that. */
    override fun go() = start(if (mobile()) wanted else emptyList())

    /** [asked] are the packs the learner has just asked for on mobile data. */
    private fun start(asked: List<String>) {
        val start = lock.hold {
            if (!running) allowed.clear()
            allowed += asked
            (!running && wanted.isNotEmpty()).also { if (it) { running = true; problem = null; cameBack = false } }
        }
        if (start) background { work() }
    }

    private fun work() {
        val tried = mutableSetOf<String>()
        var missed = 0
        // Ends the run, or starts it over: a phone may cut the connection of an app that was left, and this may hear of it only
        // after the app is back. Call it holding the lock.
        fun over(): Boolean {
            val again = cameBack && wanted.isNotEmpty() && (unmetered() || wanted.any { it in allowed })
            cameBack = false
            if (again) { tried.clear(); missed = 0; problem = null } else running = false
            return !again
        }
        while (true) {
            if (!live) try { check() } catch (e: Exception) { if (lock.hold { problem = said(e); over() }) return else continue }
            var done = false
            val o = lock.hold {
                wanted = wanted.filter { id -> left.any { it.id == id } }
                save()
                allowed.retainAll(wanted.toSet())
                // Mobile data is only for what the learner asked for while on it.
                val onMobile = mobile()
                // Two failures in a row mean the connection is gone, not that a pack is bad.
                val id = if (missed < 2) wanted.firstOrNull { it !in tried && (!onMobile || it in allowed) } else null
                part = 0f
                current = left.find { it.id == id }
                if (current == null) { if (wanted.isEmpty() || onMobile && allowed.isEmpty()) problem = null; done = over() }
                current
            }
            if (done) return
            if (o == null) continue
            tried += o.id
            try { packs.download(o) { if (o.id !in wanted) throw Stopped(); part = it.coerceAtMost(1f) }; missed = 0 }
            catch (e: Stopped) { tried -= o.id }
            catch (e: Exception) { missed++; problem = said(e) }
        }
    }

    /**
     * When the app comes to the front: continues a queue cut short and, with [keepUp], looks once a day for more from places the learner has. Only on Wi-Fi or the like,
     * and what it starts goes no further on mobile data. If the queue is still running, it goes through it once more should anything be left, on Wi-Fi or
     * if the learner asked for it on mobile data.
     */
    fun wake(keepUp: Boolean, off: Set<String>) {
        if (catalog.isEmpty() || lock.hold { running.also { if (it) cameBack = true } }) return
        background {
            packs.load(); load()
            if (!unmetered()) return@background
            if (wanted.isNotEmpty()) start(emptyList())
            else if (keepUp && now() - checkedAt > 20 * 3_600_000L) runCatching {
                check()
                add(places.filter { it.have.isNotEmpty() && it.title !in off }.flatMap { it.left })
                start(emptyList())
            }
        }
    }

    override fun said(e: Throwable) = Packs.said(e)

    private class Stopped : RuntimeException()
}
