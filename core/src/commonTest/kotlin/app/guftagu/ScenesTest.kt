package app.guftagu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScenesTest {
    @Test fun parsesCommentsBlanksAndSortsBeats() {
        val art = SceneArt.read(
            """
            # comment line

            story:chaay | 5 | scenes/story-chaay-3.jpg
            story:chaay | 0 | scenes/story-chaay-1.jpg
            story:chaay | 3 | scenes/story-chaay-2.jpg
            talk:bazaar | 0 | scenes/talk-bazaar.jpg
            topic:food | 0 | https://guftagu-web.trogdor30001.workers.dev/a/scenes/topic-food.jpg
            clip:evil | 0 | https://example.com/tracker.jpg
            clip:insecure | 0 | http://guftagu-web.trogdor30001.workers.dev/a/scenes/x.jpg
            badline
            story:skip | notanint | scenes/x.jpg
            """.trimIndent(),
        )
        val beats = art.forItem("story", "chaay")
        assertEquals(listOf(0, 3, 5), beats.map { it.from })
        assertEquals(0, art.beatIndexAt("story", "chaay", 0))
        assertEquals(0, art.beatIndexAt("story", "chaay", 2))
        assertEquals(1, art.beatIndexAt("story", "chaay", 3))
        assertEquals(1, art.beatIndexAt("story", "chaay", 4))
        assertEquals(2, art.beatIndexAt("story", "chaay", 5))
        assertEquals(2, art.beatIndexAt("story", "chaay", 9))
        assertEquals("scenes/story-chaay-2.jpg", art.startingAt("story", "chaay", 3)?.file)
        assertNull(art.startingAt("story", "chaay", 2))
        assertEquals(1, art.forItem("talk", "bazaar").size)
        assertTrue(art.forItem("story", "missing").isEmpty())
        assertTrue(art.forItem("clip", "evil").isEmpty())
        assertTrue(art.forItem("clip", "insecure").isEmpty())
        assertTrue(art.forItem("topic", "food").first().isRemote)

        val clip = Clip("other", 1, "Cooking", "sub", "Woman, 18-30", 10f, emptyList(), emptyList(), emptyList(), emptyList())
        assertEquals("https://guftagu-web.trogdor30001.workers.dev/a/scenes/topic-food.jpg", art.forClip(clip)?.file)
    }

    @Test fun allowsOnlyGuftaguHttpsOrigins() {
        assertTrue(SceneArt.isAllowedUrl("https://guftagu-web.trogdor30001.workers.dev/a/scenes/x.jpg"))
        assertTrue(SceneArt.isAllowedUrl("https://raw.githubusercontent.com/hanthor/guftagu/main/scenes/x.jpg"))
        assertFalse(SceneArt.isAllowedUrl("http://guftagu-web.trogdor30001.workers.dev/a/scenes/x.jpg"))
        assertFalse(SceneArt.isAllowedUrl("https://example.com/a.jpg"))
        assertFalse(SceneArt.isAllowedUrl("https://raw.githubusercontent.com/other/repo/main/a.jpg"))
        assertFalse(SceneArt.isAllowedUrl("https://guftagu-web.trogdor30001.workers.dev/../secret"))
    }

    @Test fun scenePicsDefaultsTrueAndOmitsKeyWhenDefault() {
        val store = Store(null, { 100L }) {}
        assertTrue(store.settings.scenePics)
        assertFalse(store.export().contains("scenePics"), "default true must be omitted for backup compatibility")

        store.update { it.copy(scenePics = false) }
        val exported = store.export()
        assertTrue(exported.contains("\"scenePics\":false"))

        val reloaded = Store(exported, { 100L }) {}
        assertFalse(reloaded.settings.scenePics)

        val legacy = Store(null, { 100L }) {}
        legacy.restore(exported.replace(",\"scenePics\":false", ""))
        assertTrue(legacy.settings.scenePics)
    }

    @Test fun bundledScenesManifestReferencesAllPilotItemsAndSpeakerPhotos() {
        val content = Content { testFiles.getValue(it) }
        for (id in listOf("nawab", "barish", "chaay")) {
            val beats = content.sceneArt.forItem("story", id)
            assertEquals(3, beats.size, "story:$id should have 3 beats")
            assertTrue(beats.all { it.file.startsWith("scenes/") && it.file.endsWith(".jpg") })
        }
        for (id in listOf("chai_shop", "bazaar", "mehmaan")) {
            assertEquals(1, content.sceneArt.forItem("talk", id).size, "talk:$id should have 1 scene")
        }
        for (id in listOf("order", "pahaad", "khana", "chulha", "cinema", "sehat")) {
            assertEquals(1, content.sceneArt.forItem("clip", id).size, "clip:$id should have 1 speaker photo")
        }
    }
}
