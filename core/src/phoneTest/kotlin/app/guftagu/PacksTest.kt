package app.guftagu

import okio.Buffer
import okio.ByteString.Companion.encodeUtf8
import okio.Deflater
import okio.DeflaterSink
import okio.FileSystem
import okio.ForwardingSource
import okio.IOException
import okio.Path
import okio.SYSTEM
import okio.Source
import okio.buffer
import okio.use
import kotlin.random.Random
import kotlin.test.*

/** The recordings library as both phones use it. */
class PacksTest {
    private val fs = FileSystem.SYSTEM
    private val top = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "guftagu-packs-${Random.nextLong().toULong()}"
    private val dir = top / "packs"
    private fun offline(url: String): Nothing = throw IOException(url)
    private fun packs(at: Path = dir) = Packs(at, open = ::offline)
    private fun Packs.add(zip: ByteArray) = install(Buffer().write(zip))
    private fun names() = fs.list(dir).map { it.name }

    @AfterTest fun tidy() = fs.deleteRecursively(top)

    @Test fun packsOutliveARestartAndCanBeRemoved() {
        packs().add(testPack())
        fs.write(dir / ".download-1") { writeUtf8("cut short") }
        val again = packs(); assertFalse(again.loaded); again.load()
        assertEquals(listOf("test"), names(), "leftovers are cleared")
        val pack = again.installed.single()
        assertEquals("Lucknow", pack.title); assertEquals("CC BY 4.0", pack.licence); assertEquals("", pack.changes)
        assertEquals(listOf("xa", "xb"), again.clips.map { it.id }); assertEquals("sound xa", fs.read(dir / "test" / "xa.ogg") { readUtf8() })
        assertEquals((dir / "test" / "xa.ogg").toString(), again.clips[0].file)
        again.add(testPack(version = 2)); assertEquals(listOf(2), again.installed.map { it.version }); assertEquals(listOf("test"), names())
        again.remove("../packs"); assertEquals(listOf("test"), names())
        again.remove("test"); assertTrue(again.installed.isEmpty()); assertTrue(names().isEmpty())
        assertTrue(packs().apply { load() }.installed.isEmpty())
    }

    /** A stretch is in a pack of its own, and hiding it must not lose what it was cut from. */
    @Test fun aLongRecordingKnowsItsStretchesInOtherPacks() {
        val p = packs().apply { add(testPack()); add(testPack(id = "cut", clips = CLIPS.replace("# xa ", "# ya ").replace("# xb ", "# yb ").replaceFirst("\n", "\n< xa\n"), sounds = listOf("ya", "yb"))) }
        for (again in listOf(p, packs().apply { load() })) {
            assertEquals(listOf("ya"), again.clips.single { it.id == "xa" }.cutInto)
            assertEquals(listOf("ya"), again.heard(Settings(), setOf("ya")).single { it.id == "xa" }.cutInto)
        }
        p.remove("cut"); assertTrue(p.clips.all { it.cutInto.isEmpty() })
    }

    @Test fun compressedPacksInstallToo() = assertEquals(2, packs().add(testPack(squeeze = true)).clips.size)

    /** Which script a person wrote decides which one the learner is told to doubt. */
    @Test fun hindiRecordingsSayWhichScriptIsMachineMade() {
        for ((made, hindi) in listOf("Urdu script" to true, "Devanagari" to false)) {
            val pack = packs().add(testPack(more = ""","changes":"Shortened. $made made by machine.""""))
            assertTrue(pack.clips.isNotEmpty() && pack.clips.all { it.fromHindi == hindi }, made)
        }
    }

    @Test fun badPacksChangeNothing() {
        val p = packs().apply { add(testPack()) }
        val good = testPack(version = 2)
        val sound = good.indexOf("sound xb")
        val bad = mapOf(
            "escapes its folder" to testPack(extra = "../evil.ogg"), "starts at the root" to testPack(extra = "/evil.ogg"), "another file type" to testPack(extra = "run.sh"),
            "missing sound" to testPack(drop = "xa.ogg"), "no list" to testPack(drop = "clips.txt"), "from the future" to testPack(format = 99), "bad id" to testPack(id = "../x"),
            "not a zip" to "hello".encodeToByteArray(), "empty" to ByteArray(0), "cut short" to good.copyOf(good.size / 2), "altered" to good.copyOf().also { it[sound] = 'S'.code.toByte() },
        )
        for ((why, b) in bad) {
            assertFailsWith<IOException>(why) { p.add(b) }
            assertEquals(listOf("test"), names(), why); assertEquals(1, p.installed.single().version, why)
        }
        assertFalse(fs.exists(top / "evil.ogg"))
    }

    @Test fun downloadsAreCheckedAgainstTheCatalogue() {
        val zip = testPack(); val url = "https://example.org/lib/catalog.json"
        val list = """{"packs":[{"id":"test","title":"Lucknow","version":1,"clips":2,"minutes":1,"bytes":${zip.size},"url":"test.zip","sha256":"${Buffer().write(zip).sha256().hex()}"}]}"""
        fun served(b: ByteArray) = Packs(dir, open = { u -> when (u) { url -> Buffer().writeUtf8(list); "https://example.org/lib/test.zip" -> Buffer().write(b); else -> offline(u) } })
        // The altered file is itself a sound pack, so only the sum can tell.
        val altered = served(testPack(version = 2)); val offer = altered.offers(url).single()
        assertEquals("The download was damaged. Try again.", assertFailsWith<IOException> { altered.download(offer) }.message)
        assertTrue(altered.installed.isEmpty()); assertTrue(names().isEmpty())
        var last = 0f; val good = served(zip)
        assertEquals(2, good.download(offer) { last = it }.clips.size); assertEquals(1f, last); assertEquals(listOf("test"), names())
        assertFailsWith<IOException> { good.download(offer.copy(bytes = Long.MAX_VALUE / 4)) }
    }

    /** [zip], during whose first read the app gets round to starting up. */
    private fun starting(zip: ByteArray, load: () -> Unit): Source = object : ForwardingSource(Buffer().write(zip)) {
        private var begun = false
        override fun read(sink: Buffer, byteCount: Long): Long { if (!begun) { begun = true; load() }; return super.read(sink, byteCount) }
    }

    @Test fun startingUpLeavesAPackBeingAddedAlone() {
        fs.createDirectories(dir); fs.write(dir / ".file-1") { writeUtf8("cut short") }
        val p = packs(); assertFalse(p.loaded)
        assertEquals("test", p.install(starting(testPack()) { p.load() }).id)
        assertEquals(listOf("test"), p.installed.map { it.id }); assertEquals(listOf("test"), names(), "leftovers are cleared")
    }

    @Test fun startingUpLeavesADownloadAlone() {
        fs.createDirectories(dir); fs.write(dir / ".download-1") { writeUtf8("cut short") }
        val zip = testPack(); lateinit var p: Packs
        p = Packs(dir) { starting(zip) { p.load() } }; assertFalse(p.loaded)
        assertEquals("test", p.download(Offer("test", "Lucknow", 1, 2, 1, zip.size.toLong(), "", Buffer().write(zip).sha256().hex())).id)
        assertEquals(listOf("test"), p.installed.map { it.id }); assertEquals(listOf("test"), names(), "leftovers are cleared")
    }

    @Test fun addressesInTheCatalogue() {
        fun at(url: String) = packs().offers("https://example.org/lib/catalog.json", """{"packs":[{"id":"a","title":"A","version":1,"clips":1,"minutes":1,"bytes":1,"url":"$url","sha256":""}]}""").single().url
        assertEquals("https://example.org/lib/a.zip", at("a.zip")); assertEquals("https://example.org/a.zip", at("/a.zip")); assertEquals("https://else.org/a.zip", at("https://else.org/a.zip"))
    }
}

private fun ByteArray.indexOf(s: String) = Buffer().write(this).indexOf(s.encodeUtf8()).toInt()

private const val CLIPS = """# xa | 1 | Cooking | Lucknow | Woman, 18-30 | 12.0
= 0.25 | 6.00 | مجھے بریانی پکانا بہت پسند ہے | मुझे बिरयानी पकाना बहुत पसंद है | | 
# xb | 4 | Phone call | Mau | Two people | 80.0 | First speaker | Second speaker
= 0.20 | 2.00 | A: ہیلو جی آپ کون بول رہے ہیں | A: हैलो जी आप कौन बोल रहे हैं | | 
"""

/** A small pack, built by hand because there is no zip writer on an iPhone. */
fun testPack(id: String = "test", version: Int = 1, format: Int = 1, extra: String? = null, drop: String = "", more: String = "", squeeze: Boolean = false, clips: String = CLIPS, sounds: List<String> = listOf("xa", "xb")): ByteArray {
    val files = linkedMapOf("pack.json" to """{"format":$format,"id":"$id","version":$version,"title":"Lucknow","credit":"Someone","source":"https://example.org","licence":"CC BY 4.0"$more}""",
        "clips.txt" to clips)
    sounds.forEach { files["$it.ogg"] = "sound $it" }
    if (extra != null) files[extra] = "x"
    val out = Buffer(); val index = Buffer()
    val kept = files - drop
    for ((name, text) in kept) {
        val raw = text.encodeToByteArray(); val packed = Buffer()
        if (squeeze) DeflaterSink(packed, Deflater(9, true)).buffer().use { it.write(raw) } else packed.write(raw)
        val at = out.size.toInt(); val data = packed.readByteArray()
        fun Buffer.about() = apply {
            writeShortLe(20); writeShortLe(0); writeShortLe(if (squeeze) 8 else 0); writeIntLe(0); writeIntLe(crc(raw)); writeIntLe(data.size); writeIntLe(raw.size)
            writeShortLe(name.length); writeShortLe(0)
        }
        out.writeIntLe(0x04034b50).about().writeUtf8(name).write(data)
        index.writeIntLe(0x02014b50).writeShortLe(20).about().writeShortLe(0).writeShortLe(0).writeShortLe(0).writeIntLe(0).writeIntLe(at).writeUtf8(name)
    }
    val start = out.size.toInt(); val length = index.size.toInt()
    out.writeAll(index)
    out.writeIntLe(0x06054b50).writeShortLe(0).writeShortLe(0).writeShortLe(kept.size).writeShortLe(kept.size).writeIntLe(length).writeIntLe(start).writeShortLe(0)
    return out.readByteArray()
}

private fun crc(b: ByteArray): Int {
    var c = -1
    for (x in b) { c = c xor (x.toInt() and 0xff); repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 } }
    return c.inv()
}
