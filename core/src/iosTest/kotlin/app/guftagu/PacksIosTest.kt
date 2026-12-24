package app.guftagu

import okio.Buffer
import okio.FileSystem
import okio.IOException
import okio.SYSTEM
import okio.buffer
import okio.use
import platform.Foundation.NSURL
import kotlin.random.Random
import kotlin.test.*

/** What only an iPhone does: reading a file picked in Files, and downloading with Apple's own networking. */
class PacksIosTest {
    private val fs = FileSystem.SYSTEM
    private val top = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "guftagu-ios-${Random.nextLong().toULong()}"
    private val file = top / "a pack.zip"
    private val url get() = NSURL.fileURLWithPath(file.toString())
    private fun put(b: ByteArray) { fs.createDirectories(top); fs.write(file) { write(b) } }

    @AfterTest fun tidy() = fs.deleteRecursively(top)

    @Test fun aPackPickedInFilesIsAddedAndKept() {
        put(testPack()); val packs = Packs(top / "packs", open = ::https)
        assertEquals("test", packs.install(url).id); assertTrue(fs.exists(file), "the learner's own file stays")
        assertEquals(2, Packs(top / "packs", open = ::https).apply { load() }.clips.size)
        put("hello".encodeToByteArray()); assertFailsWith<IOException> { packs.install(url) }; assertEquals(1, packs.installed.size)
    }

    /** From a file: address, so that no network is needed. */
    @Test fun aDownloadArrivesWholeAndIsChecked() {
        val big = Random(1).nextBytes(9_000_000); put(big)
        assertEquals(Buffer().write(big).sha256(), fetch(url).buffer().use { it.readByteString() }.sha256())
        val zip = testPack(); put(zip)
        val packs = Packs(top / "packs") { fetch(url) }
        val offer = Offer("test", "Lucknow", 1, 2, 1, zip.size.toLong(), "", Buffer().write(zip).sha256().hex())
        assertFailsWith<IOException> { packs.download(offer.copy(sha256 = "00")) }; assertTrue(packs.installed.isEmpty())
        assertEquals("test", packs.download(offer).id)
    }

    @Test fun whatCantBeFetchedFails() {
        assertFailsWith<IOException> { https("http://example.org/catalog.json") }
        assertFailsWith<IOException> { fetch(NSURL.fileURLWithPath((top / "none").toString())) }
    }

    @Test fun theLibraryHasAPlaceOnThePhone() { val p = phonePacks(); p.load(); assertTrue(p.loaded) }

    @Test fun theQueueHasAPlaceOnThePhone() {
        // An address that is refused at once, so what is asked for stays wanted.
        val list = """{"packs":[{"id":"a","title":"A","version":1,"clips":1,"minutes":1,"bytes":1,"url":"a.zip","sha256":""}]}"""
        fun queue() = phoneDownloads(Packs(top / "packs", open = ::https), "http://example.org/catalog.json", list, null, { false }, { true }).apply { load() }
        val d = queue(); assertTrue(d.metered)
        d.get(d.left); assertEquals(listOf("a"), queue().wanted)
        d.stop(d.queued); assertTrue(queue().wanted.isEmpty())
    }
}
