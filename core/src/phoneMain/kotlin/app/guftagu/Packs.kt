package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okio.Buffer
import okio.FileSystem
import okio.HashingSource
import okio.IOException
import okio.Path
import okio.SYSTEM
import okio.Source
import okio.buffer
import okio.use
import kotlin.random.Random

/** A set of recordings installed after the app: a folder with pack.json, clips.txt and one .ogg per clip. */
data class Pack(val id: String, val title: String, val version: Int, val credit: String, val source: String, val licence: String, val licenceUrl: String,
                val changes: String, val clips: List<Clip>)
/** A pack that can be downloaded. */
data class Offer(val id: String, val title: String, val version: Int, val clips: Int, val minutes: Int, val bytes: Long, val url: String, val sha256: String,
                 /** How many recordings it has from each place, as in [Places]. */ val from: Map<String, Int> = emptyMap())
/** The current file of titles and tags. */
data class Titles(val version: Int, val url: String, val sha256: String)

/** The recordings library in [dir]; [open] fetches an address. File and network calls block, so call them off the main thread. */
class Packs(private val dir: Path, /** The word times that came with the app for a pack, by its id. */ private val times: (String) -> String? = { null }, private val open: (String) -> Source) {
    private val fs = FileSystem.SYSTEM
    private val lock = lock()
    var loaded by mutableStateOf(false); private set
    var installed by mutableStateOf<List<Pack>>(emptyList()); private set
    /** Titles and tags, laid over the recordings as they're read. */
    var labels by mutableStateOf(Labels()); private set
    val clips get() = installed.flatMap { it.clips }
    val places get() = installed.map { it.title }.distinct()
    /** Recordings from the places the learner wants to hear, less the [hidden] ones and those too short to be worth a listen. */
    fun heard(s: Settings, hidden: Set<String> = emptySet()) = installed.filter { it.title !in s.placesOff }.flatMap { it.clips }.filter { it.id !in hidden && it.seconds >= Content.SHORT }

    private fun folders() = fs.listOrNull(dir).orEmpty()

    /** At start-up: clears what an interrupted install or download left behind, then reads the packs. */
    fun load() = lock.hold {
        if (!loaded) {
            folders().filter { it.name.startsWith(".") }.forEach(::clear)
            refresh()
            loaded = true
        }
    }

    /** Takes [text] as the titles and tags if it's newer than what is here. */
    fun label(text: String): Boolean = lock.hold {
        val new = Labels(text)
        (new.all.isNotEmpty() && new.version > labels.version).also { if (it) { labels = new; installed = installed.map { p -> p.copy(clips = p.clips.map(new::on)) } } }
    }

    private fun clear(p: Path) { runCatching { fs.deleteRecursively(p) } }
    private fun refresh() { installed = linked(folders().filter { !it.name.startsWith(".") }.sorted().mapNotNull { runCatching { read(it) }.getOrNull() }) }
    /** A stretch and what it was cut from may be in different packs. */
    private fun linked(packs: List<Pack>): List<Pack> {
        val clips = Cuts.link(packs.flatMap { it.clips }).associateBy { it.id }
        return packs.map { p -> p.copy(clips = p.clips.map { clips.getValue(it.id) }) }
    }

    private fun read(folder: Path): Pack {
        val o = Json.parseToJsonElement(fs.read(folder / "pack.json") { readUtf8() }).jsonObject
        fun text(key: String) = o.getValue(key).jsonPrimitive.content
        if (o.getValue("format").jsonPrimitive.int > FORMAT) throw IOException("This pack needs a newer version of the app.")
        val changes = o["changes"]?.jsonPrimitive?.content ?: ""
        val clips = Content.clips(fs.read(folder / "clips.txt") { readUtf8() }).map { labels.on(it.copy(file = (folder / "${it.id}.ogg").toString(), fromHindi = "Urdu script made by machine" in changes)) }
        if (clips.isEmpty() || clips.any { !fs.exists(folder / "${it.id}.ogg") }) throw IOException("This pack is damaged.")
        val own = folder / "times.txt"
        val timed = Times.add(clips, if (fs.exists(own)) fs.read(own) { readUtf8() } else times(text("id")))
        return Pack(text("id"), text("title"), o.getValue("version").jsonPrimitive.int, text("credit"), text("source"), text("licence"),
            o["licenceUrl"]?.jsonPrimitive?.content ?: "", changes, timed)
    }

    private fun temporary(what: String) = dir / ".$what-${Random.nextLong().toULong()}"

    /** Adds a pack from a file the learner chose. */
    fun install(zip: Source): Pack {
        load()   // It clears temporary files, so it mustn't run for the first time once ours is there.
        fs.createDirectories(dir)
        val file = temporary("file")
        try { copy(zip, file) {}; return unpack(file) } finally { clear(file) }
    }

    private fun copy(from: Source, to: Path, progress: (Long) -> Unit) = from.use { fs.sink(to).use { out ->
        val buffer = Buffer(); var done = 0L
        while (true) {
            val n = from.read(buffer, 1 shl 16); if (n < 0) break
            done += n; if (done > MAX_BYTES) throw IOException("This pack is too big.")
            out.write(buffer, n); progress(done)
        }
    } }

    /** Unpacks a pack beside the others and swaps it in only once it has proved readable. */
    private fun unpack(zip: Path): Pack = lock.hold {
        val fresh = temporary("new")
        fs.createDirectories(fresh)
        try {
            var total = 0L
            fs.openReadOnly(zip).use { z ->
                if (z.size() < 22) throw IOException("This isn't a Guftagu pack.")
                unzip(z) { name, content ->
                    if (!NAME.matches(name)) throw IOException("This isn't a Guftagu pack.")
                    fs.sink(fresh / name).use { out ->
                        val buffer = Buffer()
                        while (true) {
                            val n = content.read(buffer, 1 shl 16); if (n < 0) break
                            total += n; if (total > MAX_BYTES) throw IOException("This pack is too big.")
                            out.write(buffer, n)
                        }
                    }
                }
            }
            if (!fs.exists(fresh / "pack.json") || !fs.exists(fresh / "clips.txt")) throw IOException("This isn't a Guftagu pack.")
            val pack = read(fresh)
            if (!ID.matches(pack.id)) throw IOException("This isn't a Guftagu pack.")
            val home = dir / pack.id
            fs.deleteRecursively(home)
            fs.atomicMove(fresh, home)
            refresh()
            installed.first { it.id == pack.id }
        } finally { clear(fresh) }
    }

    fun remove(id: String) = remove(listOf(id))
    fun remove(ids: List<String>) = lock.hold { ids.filter { ID.matches(it) }.forEach { clear(dir / it) }; refresh() }

    fun catalog(url: String) = open(url).buffer().use { it.readUtf8() }
    /** The packs listed in a catalogue; [text] is its content, fetched if not given. */
    fun offers(catalog: String, text: String = catalog(catalog)): List<Offer> =
        Json.parseToJsonElement(text).jsonObject.getValue("packs").jsonArray.map { it.jsonObject }.map { o ->
            fun of(key: String) = o.getValue(key).jsonPrimitive
            // Packs may sit beside the catalogue.
            Offer(of("id").content, of("title").content, of("version").int, of("clips").int, of("minutes").int, of("bytes").long, address(catalog, of("url").content), of("sha256").content,
                o["from"]?.jsonObject?.entries.orEmpty().groupBy({ Places.of(it.key) }) { it.value.jsonPrimitive.int }.mapValues { (_, n) -> n.sum() })
        }

    /** Where a catalogue says its titles are; null in one from before there were any. */
    fun titles(catalog: String, text: String): Titles? = Json.parseToJsonElement(text).jsonObject["titles"]?.jsonObject?.let { t ->
        fun of(key: String) = t.getValue(key).jsonPrimitive
        Titles(of("version").int, address(catalog, of("url").content), of("sha256").content) }
    fun fetch(t: Titles): String {
        val b = open(t.url).buffer().use { it.readByteString() }
        if (b.sha256().hex() != t.sha256) throw IOException("The download was damaged. Try again.")
        return b.utf8()
    }

    fun download(o: Offer, progress: (Float) -> Unit = {}): Pack {
        load()   // As in install.
        fs.createDirectories(dir)
        // The zip and what comes out of it are both on the phone for a moment.
        if (freeSpace(dir) < o.bytes * 2) throw IOException("There isn't room for this pack.")
        val file = temporary("download")
        try {
            val sum = HashingSource.sha256(open(o.url))
            copy(sum, file) { progress(it.toFloat() / o.bytes) }
            if (sum.hash.hex() != o.sha256) throw IOException("The download was damaged. Try again.")
            return unpack(file)
        } finally { clear(file) }
    }

    companion object {
        const val FORMAT = 1
        private const val MAX_BYTES = 500_000_000L
        private val NAME = Regex("pack\\.json|clips\\.txt|times\\.txt|[A-Za-z0-9_-]{1,64}\\.ogg")
        const val FAILED = "That didn't work. Check the connection or the file, and try again."
        /** What this class says when it refuses something; all of it is in urdu.txt. */
        private val SAID = setOf("This pack needs a newer version of the app.", "This pack is damaged.", "This isn't a Guftagu pack.", "This pack is too big.", "There isn't room for this pack.",
            "The download was damaged. Try again.", "Only secure downloads are allowed.", "The library can't be reached right now.")
        /** What to tell the learner about [e], as a text from urdu.txt. */
        fun said(e: Throwable) = e.message?.takeIf { e is IOException && it in SAID } ?: FAILED
        private val ID = Regex("[a-z0-9][a-z0-9-]{0,63}")
    }
}

internal interface Lock { fun <T> hold(job: () -> T): T }
/** Lets one thread at a time through; the same thread may enter again. */
internal expect fun lock(): Lock
/** Runs [job] on another thread. */
internal expect fun inBackground(job: () -> Unit)
/** Bytes free where [dir] is. */
internal expect fun freeSpace(dir: Path): Long
/** [link] as found in the file at [base]. */
internal expect fun address(base: String, link: String): String
