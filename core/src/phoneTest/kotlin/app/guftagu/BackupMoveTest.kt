package app.guftagu

import okio.FileSystem
import okio.Path
import okio.SYSTEM
import kotlin.random.Random
import kotlin.test.*

/** A move from one phone to another and back, through backup files. The iPhone keeps its progress with [storeIn]. Neither app's buttons or file pickers are covered. */
class BackupMoveTest {
    private val fs = FileSystem.SYSTEM
    private val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "guftagu-move-${Random.nextLong().toULong()}"
    /** Wednesday 24 December 2025. */
    private val today = 20446L
    private fun android() = Store(null, { today }) {}
    private fun iPhone(file: Path) = storeIn(file) { today }

    private fun save(from: Store, name: String): Path = (dir / name).also { fs.write(it) { writeUtf8(from.export()) } }
    private fun open(backup: Path, into: Store) = into.restore(fs.read(backup) { readUtf8() })

    private fun assertMoved(original: Store, moved: Store) {
        assertEquals(original.memory.toMap(), moved.memory.toMap(), "card dates")
        assertEquals(original.days.toMap(), moved.days.toMap())
        assertEquals(original.finished.toMap(), moved.finished.toMap())
        assertEquals(original.settings, moved.settings, "reminders too")
        assertEquals(4, moved.streak())
        assertEquals(original.streak(), moved.streak())
        assertEquals("مجھے ڈر لگتا ہے", moved.kept["w-ڈر"]?.line?.ur)
        assertEquals("मुझे डर लगता है", moved.kept["w-ڈر"]?.line?.hi)
    }

    @BeforeTest fun make() = fs.createDirectories(dir)
    @AfterTest fun tidy() = fs.deleteRecursively(dir)

    @Test fun aBackupMovesToTheIPhoneAndBack() {
        val original = android().apply { restore(testFiles.getValue("backup-1.11.json")) }
        assertEquals(20444L to 20449L, original.memory.getValue("mehmaan0:P").let { it.last to it.due })
        assertNotNull(original.settings.nudges)

        val progress = dir / "progress.json"
        open(save(original, "from-android.json"), iPhone(progress))
        val reopened = iPhone(progress)
        assertMoved(original, reopened)

        val back = android()
        open(save(reopened, "from-iphone.json"), back)
        assertMoved(original, back)
    }
}
