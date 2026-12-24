package app.guftagu

import kotlin.test.*

class ArtTest {
    private val content = Content { testFiles.getValue(it) }

    @Test fun everythingInTheLibraryHasAPicture() {
        val c = content; val have = c.art.pictures.keys
        (c.course.map { it.id } + Course.OTHER + listOf("voices", "talks", "stories", "speaking", "phrases", "words", "world")).forEach { assertTrue(it in have, it) }
        val items = c.dialogues.map { "talk:${it.id}" } + c.stories.map { "story:${it.id}" } + c.decks.map { "deck:${it.id}" } + c.shows.map { "show:${it.id}" } + c.topics.indices.map { "topic:$it" }
        // Only growing up in Karachi and childhood have the kites on purpose.
        items.forEach { assertTrue(Art.of(it) in have, it); if (it !in setOf("show:karachi", "topic:11")) assertNotEquals(Course.OTHER, Art.of(it), "$it has no picture of its own") }
        assertTrue(c.tales.all { it.credit!!.cover.isNotBlank() })
    }

    @Test fun aRecordingKnowsItsTheme() {
        for (u in content.course) for (id in u.clips) assertEquals(content.course.first { id in it.clips }.id, Course.theme(content, content.clips.first { it.id == id }))
        val some = content.clips[0]
        assertEquals(content.course.first { "Travel" in it.topics }.id, Course.theme(content, some.copy(id = "x", title = "Travel"))); assertEquals(Course.OTHER, Course.theme(content, some.copy(id = "x", title = "Nothing known")))
    }
}
