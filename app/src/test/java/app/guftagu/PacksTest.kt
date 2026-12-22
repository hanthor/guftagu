package app.guftagu

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PacksTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun names(d: File) = d.list().orEmpty().toSet()

    @Test fun installReplaceReloadRemove() {
        val dir = tmp.newFolder(); val packs = Packs(dir)
        packs.install(pack().inputStream())
        assertEquals(2, packs.clips.size); assertTrue(File(packs.clips[0].file!!).exists())
        packs.install(pack(version = 2).inputStream())
        assertEquals(listOf(2), packs.installed.map { it.version }); assertEquals(setOf("test"), names(dir))
        assertEquals(2, Packs(dir).apply { load() }.clips.size)
        packs.remove("../"); packs.remove("test"); assertTrue(names(dir).isEmpty())
    }

    @Test fun badPacksChangeNothing() {
        val dir = tmp.newFolder(); val packs = Packs(dir).apply { install(pack().inputStream()) }
        val bad = mapOf(
            "escapes its folder" to pack(extra = "../evil.ogg"), "another file type" to pack(extra = "run.sh"), "missing sound" to pack(drop = "xa.ogg"),
            "no list" to pack(drop = "clips.txt"), "from the future" to pack(format = 99), "bad id" to pack(id = "../x"), "not a zip" to "hello".toByteArray(), "broken" to pack(clips = "# half | a line\n"),
        )
        for ((why, b) in bad) {
            assertTrue(why, runCatching { packs.install(b.inputStream()) }.isFailure)
            assertEquals(why, setOf("test"), names(dir)); assertEquals(why, 2, packs.clips.size)
        }
        assertFalse(File(dir.parentFile, "evil.ogg").exists())
    }

    @Test fun downloadChecksTheSum() {
        val zip = pack(); val sum = MessageDigest.getInstance("SHA-256").digest(zip).joinToString("") { "%02x".format(it) }
        fun packs(served: ByteArray) = Packs(tmp.newFolder()) { url ->
            when (url) {
                "https://example.org/lib/catalog.json" -> """{"packs":[{"id":"test","title":"T","version":1,"clips":2,"minutes":1,"bytes":${zip.size},"url":"test.zip","sha256":"$sum"}]}""".byteInputStream()
                "https://example.org/lib/test.zip" -> served.inputStream()
                else -> throw IOException(url)
            }
        }
        val good = packs(zip); val offer = good.offers("https://example.org/lib/catalog.json").single()
        var last = 0f; good.download(offer) { last = it }
        assertEquals(1f, last); assertEquals(2, good.clips.size)
        val spoilt = packs(zip.copyOf().also { it[60] = 1 })
        assertTrue(runCatching { spoilt.download(offer) }.isFailure); assertTrue(spoilt.installed.isEmpty())
    }

    /** Downloads the published packs with the app's own code. Slow and online, so only on request: GUFTAGU_LIVE=1 gradle testDebugUnitTest --tests "*published*" */
    @Test fun publishedPacksDownload() {
        org.junit.Assume.assumeTrue(System.getenv("GUFTAGU_LIVE") != null)
        val packs = Packs(tmp.newFolder())
        val offers = packs.offers(BuildConfig.CATALOG)
        assertTrue(offers.isNotEmpty())
        offers.forEach { o -> assertEquals(o.id, o.clips, packs.download(o).clips.size); println("downloaded ${o.id}, ${o.bytes} bytes") }
    }

    @Test fun plainHttpIsRefused() { assertTrue(runCatching { Packs(tmp.newFolder()).offers("http://example.org/catalog.json") }.exceptionOrNull() is IOException) }

    /** With 300 library recordings the suggested length keeps rising after the built-in ones are done. */
    @Test fun theLadderKeepsClimbing() {
        val built = Content { File("src/main/assets/$it").readText() }.clips
        val one = Content.clips(CLIPS).first()
        val library = (0 until 300).map { one.copy(id = "l$it", seconds = 8f + (it * 37 % 300)) }
        val done = HashMap<String, Long>(); val seen = ArrayList<Clip>()
        for (day in 0L until 80) { val c = Ladder.next(built, library, done, day); assertEquals(c, Ladder.next(built, library, done + ("clip:${c.id}" to day), day)); done["clip:${c.id}"] = day; seen += c }
        assertEquals(80, seen.map { it.id }.toSet().size); assertEquals(built.map { it.id }, seen.take(built.size).map { it.id })
        val lib = seen.drop(built.size).map { it.seconds }.chunked(11).filter { it.size == 11 }.map { it.average() }
        assertEquals("average length rises", lib.sorted(), lib); assertTrue(lib.last() > 200)
        assertNotNull(Ladder.next(built, emptyList(), built.associate { "clip:${it.id}" to 1L }, 99))
    }

    /** Packs that have been built on this machine, if any, must install and be complete. */
    @Test fun builtPacksInstall() {
        val zips = File("../dist").listFiles { f -> f.extension == "zip" }.orEmpty()
        val packs = Packs(tmp.newFolder())
        zips.forEach { z -> z.inputStream().use { packs.install(it) } }
        val words = Words(File("src/main/assets/urdu.txt").readText())
        packs.clips.forEach { c ->
            assertTrue(c.id, c.segments.isNotEmpty() && c.segments.all { it.start < it.end && it.end <= c.seconds + 0.01f && it.line.ur.isNotBlank() && it.line.hi.isNotBlank() })
            (listOf(c.title, c.sub) + c.roles + c.who.split(", ").filter { w -> w.any(Char::isLetter) }).forEach { assertTrue("no Urdu for $it", it in words) }
        }
        assertEquals("ids are unique", packs.clips.size, packs.clips.map { it.id }.toSet().size)
        println("${zips.size} packs, ${packs.clips.size} recordings, ${(packs.clips.sumOf { it.seconds.toDouble() } / 3600)} hours")
    }

    @Test fun placesCanBeTurnedOff() {
        val p = Packs(tmp.newFolder())
        p.install(pack().inputStream()); p.install(pack("hyd", title = "Hyderabad", clips = CLIPS.replace("# xa", "# ha").replace("# xb", "# hb"), sounds = "ha" to "hb").inputStream())
        assertEquals(setOf("Lucknow", "Hyderabad"), p.places.toSet()); assertEquals(4, p.heard(Settings()).size)
        val quiet = Settings(placesOff = setOf("Hyderabad"))
        assertEquals(listOf("xa", "xb"), p.heard(quiet).map { it.id }); assertEquals("nothing is deleted", 4, p.clips.size)
        // Kept in backups; an older backup without it hears everything.
        var saved = ""; Store(null, { 1L }) { saved = it }.update { quiet }
        assertEquals(setOf("Hyderabad"), Store(saved, { 1L }) {}.settings.placesOff)
    }

    @Test fun questionsFromTheRecordingItself() {
        val clips = Content.clips(CLIPS); val others = Content { File("src/main/assets/$it").readText() }.clips
        val q = heardLines(clips[0], others)
        assertTrue(q.isNotEmpty())
        q.forEach { o -> assertEquals(3, o.toSet().size); assertTrue(o[0] in clips[0].segments.map { it.line }); assertTrue(o.drop(1).none { it in clips[0].segments.map { s -> s.line } }) }
    }

    companion object {
        private const val CLIPS = """# xa | 1 | Cooking | Lucknow | Woman, 18-30 | 12.0
@ آپ کو کیا پکانا پسند ہے؟ | आपको क्या पकाना पसंद है?
= 0.25 | 6.00 | مجھے بریانی پکانا بہت پسند ہے | मुझे बिरयानी पकाना बहुत पसंद है | | 
= 6.10 | 11.80 | سب سے پہلے پیاز کو اچھی طرح بھونتی ہوں | सबसे पहले प्याज़ को अच्छी तरह भूनती हूँ | | 
# xb | 4 | Phone call | Mau | Two people | 80.0 | First speaker | Second speaker
= 0.20 | 2.00 | A: ہیلو جی آپ کون بول رہے ہیں | A: हैलो जी आप कौन बोल रहे हैं | | 
= 2.10 | 79.00 | B: جی میں دکان سے بول رہا ہوں | B: जी मैं दुकान से बोल रहा हूँ | | 
"""
        fun pack(id: String = "test", version: Int = 1, format: Int = 1, clips: String = CLIPS, extra: String? = null, drop: String = "", title: String = "Lucknow", sounds: Pair<String, String> = "xa" to "xb"): ByteArray {
            val out = ByteArrayOutputStream()
            ZipOutputStream(out).use { z ->
                val files = linkedMapOf("pack.json" to """{"format":$format,"id":"$id","version":$version,"title":"$title","credit":"Someone","source":"https://example.org","licence":"CC BY 4.0"}""", "clips.txt" to clips, "${sounds.first}.ogg" to "sound", "${sounds.second}.ogg" to "sound")
                if (extra != null) files[extra] = "x"
                (files - drop).forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()) }
            }
            return out.toByteArray()
        }
    }
}
