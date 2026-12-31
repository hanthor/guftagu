package app.guftagu

import kotlin.test.*

/** The talk about a recording, and the stories told inside it. */
class DiscussionsTest {
    private fun story(id: String, of: String? = null, at: Long = 0) = PrivateStory(id, id, "Naani", StorySource.IMPORT, "/tmp/$id.m4a", seconds = 60f, createdAt = at, segments = emptyList(), discussion = of?.let { Discussion(it) })

    @Test fun aStoryIsMarkedWhileItIsTold() {
        val d = Discussion("private_1").begin(20f); assertTrue(d.telling); assertEquals(15f, d.open, "it began before anyone tapped"); assertEquals(d, d.begin(30f), "one at a time")
        assertEquals(listOf(Inner(15f, 80f)), d.end(80f).stories); assertFalse(d.end(80f).telling)
        assertEquals(0f, Discussion("x").begin(2f).open); assertTrue(d.end(18f).stories.isEmpty(), "a slip of the finger"); assertTrue(d.end(3f).stories.isEmpty(), "going back to before it")
        assertEquals(Discussion("x"), Discussion("x").end(9f))
    }

    @Test fun noTwoOverlap() {
        val d = Discussion("x").begin(105f).end(200f); assertFalse(d.free(150f)); assertEquals(d, d.begin(150f))
        val two = d.begin(202f).end(300f); assertEquals(listOf(Inner(100f, 200f), Inner(200f, 300f)), two.stories)
        assertEquals(listOf(Inner(45f, 100f), Inner(100f, 200f)), d.begin(50f).end(130f).stories, "one marked later that runs into the next stops there")
    }

    @Test fun marksCanBePutRight() {
        val d = Discussion("x", listOf(Inner(10f, 20f), Inner(23f, 50f, "the mela")))
        assertEquals(5f, d.earlier(0).stories[0].from); assertEquals(0f, d.earlier(0).earlier(0).earlier(0).stories[0].from); assertEquals(20f, d.earlier(1).stories[1].from, "as far as the one before")
        assertEquals(23f, d.later(0, 60f).stories[0].to, "as far as the next one"); assertEquals(55f, d.later(1, 60f).stories[1].to); assertEquals(52f, d.later(1, 52f).stories[1].to, "as far as the talk goes"); assertEquals(50f, d.later(1, 49f).stories[1].to)
        assertEquals(listOf("the mela"), d.drop(0).stories.map { it.name }); assertEquals("a well", d.name(0, "a well").stories[0].name); assertEquals(Discussion.LETTERS, d.name(0, "x".repeat(500)).stories[0].name.length)
    }

    @Test fun keptWithTheRecordingAndNowhereElse() {
        val st = story("private_2").copy(discussion = Discussion("private_1", listOf(Inner(1.5f, 20f, "\"میلہ\""), Inner(30f, 50f)))); assertEquals(st, PrivateStory.decode(PrivateStory.encode(st)))
        assertFalse("discussion" in PrivateStory.encode(story("private_1"))); assertNull(PrivateStory.decode(PrivateStory.encode(story("private_1"))).discussion)
        listOf(Discussions.PAGE, Discussions.ONE).forEach { assertNull(FeedbackNote.targetForRoute("$it:private_1"), it) }
    }

    @Test fun talksAboutTalks() {
        val all = listOf(story("a"), story("d", "b", 4), story("c", "a", 3), story("b", "a", 2), story("e", "z", 5))
        assertEquals(listOf("b", "c"), Discussions.of(all, "a").map { it.id }); assertEquals(listOf("b", "c", "d"), Discussions.all(all, "a").map { it.id }, "all that has pieces of it"); assertTrue(Discussions.all(all, "d").isEmpty())
        assertEquals(listOf("y"), Discussions.all(listOf(story("x", "y"), story("y", "x")), "x").map { it.id }, "never in circles")
    }
}
