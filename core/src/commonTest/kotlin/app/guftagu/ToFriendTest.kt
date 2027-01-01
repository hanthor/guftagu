package app.guftagu

import kotlin.test.*

class ToFriendTest {
    private val store = Store(null, { 100L }) {}
    private fun story(n: Int, friend: Int? = null) = PrivateStory("private_$n", "Story $n", "Dadi", StorySource.NURTURER, "/tmp/$n.m4a", seconds = 40f, createdAt = n.toLong(), segments = emptyList(), friend = friend?.let { "private_$it" }.orEmpty())
    private fun List<PrivateStory>.ids() = map { it.createdAt.toInt() }

    @Test fun theSecondTellingStaysBesideTheFirst() {
        val first = story(1); val again = story(5, friend = 1)
        // Kept with the recording, which is also what goes from the guide's phone to the learner's.
        assertEquals(again, PrivateStory.decode(PrivateStory.encode(again))); assertFalse("friend" in PrivateStory.encode(first)); assertEquals("", PrivateStory.decode(PrivateStory.encode(first)).friend)
        val all = listOf(again, first, story(2)); assertEquals(listOf(1), ToFriend.both(all, store).ids()); assertEquals(listOf(5), ToFriend.tellings(all, "private_1").ids()); assertEquals(first, ToFriend.first(all, again))
        assertNull(ToFriend.first(all, first)); assertNull(ToFriend.first(listOf(again), again), "once the first is deleted, it's a recording like any other"); assertTrue(ToFriend.both(listOf(again), store).isEmpty())
        assertNull(ToFriend.first(all, story(7, friend = 7)))
    }

    @Test fun whatStillHasToBeFollowedLeads() {
        val all = listOf(story(1), story(2), story(3), story(5, 1), story(6, 2), story(7, 3)); assertEquals(listOf(3, 2, 1), ToFriend.both(all, store).ids())
        store.finish(ToFriend.key("private_3")); assertEquals(listOf(2, 1, 3), ToFriend.both(all, store).ids())
        assertEquals(1, Road.ALL.single { it.entry == "P3-15" }.count(Tally(Content { testFiles.getValue(it) }, emptyList(), store)))
    }

    @Test fun theOldestStoryTheyKnowIsSuggestedFirst() {
        val word = story(10).copy(newWord = NewWord("s", 1, WordMark("strips/x.jpg"))); val talk = story(11).copy(discussion = Discussion("private_1"))
        val told = Way.entries.map { w -> story(20 + w.ordinal).copy(retold = Retold("s", "strips/x.jpg", w)) }
        val all = listOf(story(4), story(3), story(2), story(1), story(9, friend = 4), word, talk) + told
        assertEquals(listOf(1, 2, 3, 22), ToFriend.old(all, store).ids(), "nothing that isn't a story, nothing told to a friend already, and a picture story once")
        store.finish("clip:private_3"); store.finish("clip:private_2"); assertEquals(listOf(2, 3, 1, 22), ToFriend.old(all, store).ids())
        assertEquals(listOf(3, 2), ToFriend.choices(all, "private_1").ids(), "the latest first, and none that has a place already")
    }

    @Test fun itIsNoStoryOfItsOwnToPassOn() {
        assertEquals(listOf("story:private_1"), PassOn.all(store, listOf(story(1), story(5, 1)), PassedOn()).map { it.key })
    }

    @Test fun itsNameIsInTheScriptOfTheFirst() {
        assertEquals("Story 1 · दोस्त को", ToFriend.title(story(1))); assertEquals("Story 1 · دوست کو", ToFriend.title(story(1).copy(script = "ur")))
        assertTrue(ToFriend.title(story(1).copy(title = "x".repeat(80))).length <= 80); assertEquals("Story 1\n\n${ToFriend.ASK.ur}", ToFriend.message(story(1), true))
    }
}
