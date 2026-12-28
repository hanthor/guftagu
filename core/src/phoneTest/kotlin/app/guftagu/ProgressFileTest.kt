package app.guftagu

import okio.FileSystem
import okio.SYSTEM
import kotlin.random.Random
import kotlin.test.*

/** Progress kept in a file, as on the iPhone. */
class ProgressFileTest {
    private val fs = FileSystem.SYSTEM
    private val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "guftagu-progress-${Random.nextLong().toULong()}"
    private val file = dir / "progress.json"
    private fun store() = storeIn(file) { 20810 }
    private fun names() = fs.list(dir).map { it.name }.sorted()

    @AfterTest fun tidy() = fs.deleteRecursively(dir)

    @Test fun progressOutlivesARestart() {
        store().apply { update { it.copy(welcomed = true, level = 3) }; finish("story:khat") }
        val again = store()
        assertEquals(3, again.settings.level); assertTrue(again.settings.welcomed); assertEquals(20810, again.finished["story:khat"])
        assertEquals(listOf("progress.json"), names(), "nothing is left beside it")
    }

    @Test fun tellsWhenSomethingWasSaved() {
        var told = 0
        val s = storeIn(file, { told++; assertTrue(fs.exists(file), "after the write") }) { 20810 }
        assertEquals(0, told, "not for opening")
        s.update { it.copy(welcomed = true) }; s.finish("story:khat")
        assertEquals(2, told)
    }

    @Test fun aDamagedFileIsKeptBesideTheNewOne() {
        fs.createDirectories(dir)
        listOf("{\"version\":1,\"mem", "not json either").forEachIndexed { i, broken ->
            fs.write(file) { writeUtf8(broken) }
            val s = store()
            assertFalse(s.settings.welcomed)
            assertEquals(broken, fs.read(file) { readUtf8() }, "left alone until there is something to write")
            s.update { it.copy(welcomed = true) }; s.update { it.copy(level = 2) }
            assertEquals(i + 2, names().size)
            assertEquals(2, store().settings.level)
        }
        assertEquals(listOf("not json either", "{\"version\":1,\"mem"), names().filter { it != "progress.json" }.map { fs.read(dir / it) { readUtf8() } }.sorted())
    }

    @Test fun whatCannotBeReadIsNotWrittenOver() {
        // A folder in its place can't be read as a file.
        fs.createDirectories(file / "inside")
        store().update { it.copy(welcomed = true) }
        assertTrue(store().settings.welcomed)
        assertTrue(names().any { it != "progress.json" && fs.exists(dir / it / "inside") })
    }
}
