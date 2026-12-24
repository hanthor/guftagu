@file:OptIn(ExperimentalForeignApi::class)

package app.guftagu

import kotlinx.cinterop.ExperimentalForeignApi
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import platform.Foundation.*
import kotlin.random.Random
import kotlin.test.*

/** The iPhone's own part in sending votes. No test here goes near the network. */
class PostIosTest {
    private val fs = FileSystem.SYSTEM
    private val top = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "guftagu-votes-${Random.nextLong().toULong()}"
    private val folder: Path = outOfBackup("votes")
    @BeforeTest fun start() { fs.createDirectories(top); fs.deleteRecursively(folder) }
    @AfterTest fun tidy() { fs.deleteRecursively(top); fs.deleteRecursively(folder) }

    @Test fun votesAreKeptOutOfTheBackup() {
        val first = phoneVotes(); assertFalse(first.on); assertFalse(fs.exists(folder / "votes.json"), "nothing is kept before yes")
        first.yes(); val store = Store(null, { 1 }) {}; store.rate("a", Felt.HARD, 1, 2); first.add(store, "a")
        val again = phoneVotes(); assertTrue(again.on); assertEquals(1, again.left); assertEquals(first.next(0), again.next(0), "the same number")
        assertEquals(listOf("votes.json"), fs.list(folder).map { it.name })
        val out = NSURL.fileURLWithPath(folder.toString()).resourceValuesForKeys(listOf(NSURLIsExcludedFromBackupKey), null)?.get(NSURLIsExcludedFromBackupKey)
        // Kotlin may hand an Apple yes over as one of its own.
        assertTrue(out == true || (out as? NSNumber)?.boolValue == true, "$out")
    }

    @Test fun onlySecureAddressesAreAsked() {
        for (url in listOf("http://votes.test/votes", "file:///etc/hosts", "", "votes")) { assertEquals(0 to "", sendVotes(url, null), url); assertEquals(0 to "", sendVotes(url, "{}"), url) }
    }

    /** From a file: address, so that no network is needed. */
    @Test fun anAnswerArrivesWholeUnlessItIsTooBig() {
        val file = top / "answer"; val url = NSURL.fileURLWithPath(file.toString())
        val text = "آواز".repeat(100_000); fs.write(file) { writeUtf8(text) }; assertEquals(200 to text, exchange(url, null))
        fs.write(file) { writeUtf8("x".repeat(1_000_001)) }; assertEquals(0 to "", exchange(url, null))
        assertEquals(0 to "", exchange(NSURL.fileURLWithPath((top / "none").toString()), null))
    }
}
