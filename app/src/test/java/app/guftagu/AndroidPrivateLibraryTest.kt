package app.guftagu

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AndroidPrivateLibraryTest {
    @Test fun savesLoadsOutboxAndDeletesUnderNoBackupDirOnly() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val lib = AndroidPrivateLibrary(ctx)
        val packsDir = File(ctx.filesDir, "packs")
        val audio = File(lib.rootDir, "sample.m4a").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        val draft = PrivateStory(
            id = PrivateStory.newId(2000L, "aa11bb"),
            title = "Home tea",
            speaker = "Nani",
            source = StorySource.NURTURER,
            audioFile = audio.absolutePath,
            audioExt = "m4a",
            seconds = 9.0f,
            createdAt = 2000L,
            script = "hi",
            segments = listOf(StoryDraftSegment(0f, 3f, "چائے", "चाय", "chaay")),
            sent = false,
        )
        val saved = lib.saveStory(draft)
        assertTrue(saved.audioFile.startsWith(ctx.noBackupFilesDir.absolutePath))
        assertFalse(File(packsDir, saved.id).exists())
        assertEquals(1, lib.outbox().size)
        assertTrue(saved.sha256.isNotBlank())

        // Reload picks it back up cleanly from disk.
        val reloaded = AndroidPrivateLibrary(ctx)
        assertEquals(1, reloaded.stories.size)
        assertEquals("Home tea", reloaded.stories.first().title)

        reloaded.markSent(saved.id)
        assertTrue(reloaded.outbox().isEmpty())

        reloaded.delete(saved.id)
        assertTrue(reloaded.stories.isEmpty())
        assertFalse(File(saved.audioFile).exists())
    }

    @Test fun rejectsEmptyAudioImport() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val lib = AndroidPrivateLibrary(ctx)
        val empty = File(ctx.cacheDir, "empty.m4a").apply { writeBytes(ByteArray(0)) }
        val res = lib.stageImport(Uri.fromFile(empty), ctx.contentResolver)
        assertTrue(res.isFailure)
        empty.delete()
    }

    @Test fun rejectsUnsafeOrNonPrivateStoryIds() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val lib = AndroidPrivateLibrary(ctx)
        for (badId in listOf("../escape", "c01", "private_bad/id")) {
            assertThrows(IllegalArgumentException::class.java) { lib.storyDir(badId) }
            val badStory = PrivateStory(
                id = badId,
                title = "Bad",
                speaker = "Test",
                source = StorySource.NURTURER,
                audioFile = "",
                seconds = 1f,
                segments = emptyList(),
            )
            assertThrows(IllegalArgumentException::class.java) { lib.saveStory(badStory) }
        }
    }

    @Test fun keepsEphemeralFilesSandboxedAndClearedWithoutTouchingStories() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val lib = AndroidPrivateLibrary(ctx)
        val audio = File(lib.rootDir, "keep.m4a").apply { writeBytes(byteArrayOf(5, 6, 7)) }
        val saved = lib.saveStory(
            PrivateStory(
                id = PrivateStory.newId(3000L, "cc22dd"),
                title = "Keep me",
                speaker = "Nani",
                source = StorySource.NURTURER,
                audioFile = audio.absolutePath,
                audioExt = "m4a",
                seconds = 2f,
                createdAt = 3000L,
                segments = emptyList(),
            )
        )
        val ephem = lib.ephemeralAudioFile("../evil/../../x", "m4a!")
        val ephemRoot = File(lib.rootDir, "ephemeral").canonicalFile
        assertEquals(ephemRoot, ephem.canonicalFile.parentFile)
        assertTrue(ephem.absolutePath.startsWith(ctx.noBackupFilesDir.absolutePath))
        ephem.writeBytes(byteArrayOf(9, 9))
        assertTrue(ephem.isFile)

        lib.clearEphemeral()
        assertFalse(ephem.exists())
        assertTrue(File(saved.audioFile).isFile)
        assertEquals(1, lib.stories.size)
        lib.delete(saved.id)
    }
}
