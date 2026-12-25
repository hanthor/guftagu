package app.guftagu

import okio.IOException
import kotlin.test.*

/** Sending votes as both phones do it, with a service that is only pretended. */
class PostTest {
    private val asked = mutableListOf<Pair<String, String?>>()
    private var code = 200
    private var down = false
    private var at = "https://votes.test/"
    private var clock = 1_000_000_000L
    /** What waits to be done on the other thread, and then on the main one. */
    private val away = ArrayDeque<() -> Unit>(); private val home = ArrayDeque<() -> Unit>()
    private val store = Store(null, { 1 }) {}
    private var saved: String? = null
    private fun post() = Post(Votes(saved) { saved = it }, store, { at }, { url, body ->
        asked += url to body
        if (down) throw IOException("down")
        code to if (url.endsWith("summary")) """{"format":1,"hidden":["bad"],"said":{}}""" else "{}"
    }, { away += it }, { home += it }).also { it.now = { clock } }
    private val post = post()
    private val paths get() = asked.map { it.first.substringAfterLast('/') }
    private fun settle() { while (true) (away.removeFirstOrNull() ?: home.removeFirstOrNull() ?: return)() }
    private fun hear(id: String) = store.rate(id, Felt.HARD, 1, 2)

    @Test fun nothingIsSentBeforeYes() {
        post.go(); hear("a"); post.no(); post.forget(); post.go()
        assertTrue(away.isEmpty()); settle(); assertTrue(asked.isEmpty()); assertFalse(store.crowd.on)
    }

    @Test fun anAnswerIsSentAfterYes() {
        hear("before"); post.yes(); settle()
        assertEquals(listOf<Pair<String, String?>>("https://votes.test/summary" to null), asked); assertEquals(setOf("bad"), store.crowd.hidden)
        hear("a"); settle()
        assertEquals("https://votes.test/votes", asked.last().first); val sent = asked.last().second!!
        assertTrue("\"id\":\"a\"" in sent && "before" !in sent, sent); assertEquals(0, post.votes.left)
        post.no(); hear("b"); settle(); assertEquals(2, asked.size); assertFalse(store.crowd.on)
    }

    @Test fun whatFailedIsTriedAgainLater() {
        post.yes(); settle(); asked.clear()
        down = true; hear("a"); settle(); assertEquals(listOf("votes"), paths); assertEquals(1, post.votes.left)
        down = false; post.go(); settle(); assertEquals(1, asked.size, "not at once")
        code = 0; clock += 3_600_000; post.go(); settle(); assertEquals(2, asked.size); assertEquals(1, post.votes.left)
        // As after a restart.
        code = 200; clock += 3_600_000; val again = post(); again.go(); settle()
        assertEquals(listOf("votes", "votes", "votes"), paths); assertEquals(asked[0].second, asked[2].second); assertEquals(0, again.votes.left)
    }

    @Test fun forgettingSendsTheDeletion() {
        post.yes(); settle(); hear("a"); settle(); val phone = Regex("[0-9a-f]{32}").find(asked.last().second!!)!!.value; asked.clear()
        code = 0; post.forget(); settle(); assertFalse(post.votes.on || store.crowd.on); assertTrue(post.votes.erasing)
        code = 200; clock += 3_600_000; post.go(); settle(); assertFalse(post.votes.erasing)
        assertEquals(listOf("delete", "delete"), paths); assertEquals("""{"phone":"$phone"}""", asked.last().second)
    }

    @Test fun oneErrandAtATime() {
        post.yes(); hear("a"); hear("b"); post.go(); assertEquals(1, away.size)
        // Sent, but the main thread hasn't heard yet.
        away.removeFirst()(); post.go(); assertTrue(away.isEmpty()); assertEquals(1, asked.size)
        home.removeFirst()(); assertEquals(1, away.size); settle()
        assertEquals(asked.distinct(), asked); assertEquals(0, post.votes.left)
    }

    @Test fun withoutAnAddressNothingHappens() { at = ""; assertFalse(post.open); post.yes(); hear("a"); settle(); assertTrue(asked.isEmpty()); assertEquals(0, post.votes.left) }

    @Test fun feedbackSendsWithoutEnablingVotesAndRetries() {
        val note = FeedbackNote("book", "croc", listOf("wrong_word"), "Check page 3", 2, 1, "en", "android")
        down = true
        assertTrue(post.sendFeedback(note))
        settle()
        assertFalse(post.votes.on)
        assertEquals(listOf("feedback"), paths)
        assertEquals(1, post.votes.notesLeft)

        down = false; code = 200; clock += 3_600_000; post.go(); settle()
        assertEquals(listOf("feedback", "feedback"), paths)
        assertEquals(0, post.votes.notesLeft)
        assertTrue(asked.last().second!!.contains("Check page 3"))

        post.forget(); settle()
        assertEquals("delete", paths.last())
    }
}
