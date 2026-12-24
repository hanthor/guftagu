package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import javax.net.ssl.HttpsURLConnection

/** A set of recordings installed after the app: a folder with pack.json, clips.txt and one .ogg per clip. */
data class Pack(val id: String, val title: String, val version: Int, val credit: String, val source: String, val licence: String, val licenceUrl: String,
                val changes: String, val clips: List<Clip>)
/** A pack that can be downloaded. */
data class Offer(val id: String, val title: String, val version: Int, val clips: Int, val minutes: Int, val bytes: Long, val url: String, val sha256: String,
                 /** How many recordings it has from each place, as in [Places]. */ val from: Map<String, Int> = emptyMap())
/** The current file of titles and tags. */
data class Titles(val version: Int, val url: String, val sha256: String)

/** The recordings library. File and network calls block, so call them off the main thread. */
class Packs(private val dir: File, private val open: (String) -> InputStream = ::https) {
    var loaded by mutableStateOf(false); private set
    var installed by mutableStateOf<List<Pack>>(emptyList()); private set
    /** Titles and tags, laid over the recordings as they're read. */
    var labels by mutableStateOf(Labels()); private set
    val clips get() = installed.flatMap { it.clips }
    val places get() = installed.map { it.title }.distinct()
    /** Recordings from the places the learner wants to hear, less the [hidden] ones and those too short to be worth a listen. */
    fun heard(s: Settings, hidden: Set<String> = emptySet()) = installed.filter { it.title !in s.placesOff }.flatMap { it.clips }.filter { it.id !in hidden && it.seconds >= Content.SHORT }

    /** At start-up: clears what an interrupted install or download left behind, then reads the packs. */
    @Synchronized fun load() {
        if (loaded) return
        dir.listFiles().orEmpty().filter { it.name.startsWith(".") }.forEach { it.deleteRecursively() }
        refresh()
        loaded = true
    }

    /** Takes [text] as the titles and tags if it's newer than what is here. */
    @Synchronized fun label(text: String): Boolean {
        val new = Labels(text)
        if (new.all.isEmpty() || new.version <= labels.version) return false
        labels = new; installed = installed.map { p -> p.copy(clips = p.clips.map(new::on)) }
        return true
    }

    private fun refresh() {
        installed = dir.listFiles().orEmpty().filter { !it.name.startsWith(".") }.sorted().mapNotNull { runCatching { read(it) }.getOrNull() }
    }

    private fun read(folder: File): Pack {
        val o = JSONObject(File(folder, "pack.json").readText())
        if (o.getInt("format") > FORMAT) throw IOException("This pack needs a newer version of the app.")
        val clips = Content.clips(File(folder, "clips.txt").readText()).map { labels.on(it.copy(file = File(folder, "${it.id}.ogg").path, fromHindi = "Urdu script made by machine" in o.optString("changes"))) }
        if (clips.isEmpty() || clips.any { !File(it.file!!).exists() }) throw IOException("This pack is damaged.")
        return Pack(o.getString("id"), o.getString("title"), o.getInt("version"), o.getString("credit"), o.getString("source"), o.getString("licence"),
            o.optString("licenceUrl"), o.optString("changes"), clips)
    }

    /** Unpacks a pack beside the others and swaps it in only once it has proved readable. */
    @Synchronized fun install(zip: InputStream): Pack {
        dir.mkdirs()
        val fresh = File(dir, ".new-${System.nanoTime()}").apply { mkdirs() }
        try {
            var total = 0L
            ZipInputStream(zip.buffered()).use { z ->
                generateSequence { z.nextEntry }.forEach { e ->
                    if (!NAME.matches(e.name)) throw IOException("This isn't a Guftagu pack.")
                    File(fresh, e.name).outputStream().use { out ->
                        val buffer = ByteArray(1 shl 16)
                        while (true) {
                            val n = z.read(buffer); if (n < 0) break
                            total += n; if (total > MAX_BYTES) throw IOException("This pack is too big.")
                            out.write(buffer, 0, n)
                        }
                    }
                }
            }
            if (!File(fresh, "pack.json").exists() || !File(fresh, "clips.txt").exists()) throw IOException("This isn't a Guftagu pack.")
            val pack = read(fresh)
            if (!ID.matches(pack.id)) throw IOException("This isn't a Guftagu pack.")
            val home = File(dir, pack.id)
            home.deleteRecursively()
            if (!fresh.renameTo(home)) throw IOException("There isn't room for this pack.")
            refresh()
            return installed.first { it.id == pack.id }
        } finally { fresh.deleteRecursively() }
    }

    fun remove(id: String) = remove(listOf(id))
    @Synchronized fun remove(ids: List<String>) { ids.filter { ID.matches(it) }.forEach { File(dir, it).deleteRecursively() }; refresh() }

    fun catalog(url: String) = open(url).use { it.readBytes().decodeToString() }
    /** The packs listed in a catalogue; [text] is its content, fetched if not given. */
    fun offers(catalog: String, text: String = catalog(catalog)): List<Offer> {
        val list = JSONObject(text).getJSONArray("packs")
        return (0 until list.length()).map { list.getJSONObject(it) }.map {
            Offer(it.getString("id"), it.getString("title"), it.getInt("version"), it.getInt("clips"), it.getInt("minutes"), it.getLong("bytes"),
                // Packs may sit beside the catalogue.
                URL(URL(catalog), it.getString("url")).toString(), it.getString("sha256"),
                it.optJSONObject("from")?.let { f -> f.keys().asSequence().toList().groupBy(Places::of) { k -> f.getInt(k) }.mapValues { (_, n) -> n.sum() } }.orEmpty())
        }
    }

    /** Where a catalogue says its titles are; null in one from before there were any. */
    fun titles(catalog: String, text: String): Titles? = JSONObject(text).optJSONObject("titles")?.let { Titles(it.getInt("version"), URL(URL(catalog), it.getString("url")).toString(), it.getString("sha256")) }
    fun fetch(t: Titles): String {
        val b = open(t.url).use { it.readBytes() }
        if (sum(MessageDigest.getInstance("SHA-256").digest(b)) != t.sha256) throw IOException("The download was damaged. Try again.")
        return b.decodeToString()
    }
    private fun sum(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    fun download(o: Offer, progress: (Float) -> Unit = {}): Pack {
        dir.mkdirs()
        // The zip and what comes out of it are both on the phone for a moment.
        if (dir.usableSpace < o.bytes * 2) throw IOException("There isn't room for this pack.")
        val file = File(dir, ".download-${System.nanoTime()}")
        try {
            val sum = MessageDigest.getInstance("SHA-256")
            var done = 0L
            open(o.url).use { input -> file.outputStream().use { out ->
                val buffer = ByteArray(1 shl 16)
                while (true) {
                    val n = input.read(buffer); if (n < 0) break
                    done += n; if (done > MAX_BYTES) throw IOException("This pack is too big.")
                    out.write(buffer, 0, n); sum.update(buffer, 0, n); progress(done.toFloat() / o.bytes)
                }
            } }
            if (sum(sum.digest()) != o.sha256) throw IOException("The download was damaged. Try again.")
            return file.inputStream().use(::install)
        } finally { file.delete() }
    }

    companion object {
        const val FORMAT = 1
        private const val MAX_BYTES = 500_000_000L
        private val NAME = Regex("pack\\.json|clips\\.txt|[A-Za-z0-9_-]{1,64}\\.ogg")
        private val ID = Regex("[a-z0-9][a-z0-9-]{0,63}")

        fun https(url: String): InputStream {
            val c = URL(url).openConnection() as? HttpsURLConnection ?: throw IOException("Only secure downloads are allowed.")
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            if (c.responseCode != 200) throw IOException("The library can't be reached right now.")
            return c.inputStream
        }
    }
}
