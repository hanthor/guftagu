package app.guftagu

import kotlin.test.*

class PrivatePrivacyTest {
    @Test fun excludesPrivateClipsFromVotesQualityAndReport() {
        val store = Store(null, { 10L }) {}
        val votes = Votes(null) {}
        votes.yes()

        // Seed 3 finished public clips so Quality.ask would normally trigger on the next one.
        listOf("order", "pahaad", "machhli").forEach { id ->
            store.finish("clip:$id")
            store.rate(id, Felt.RIGHT, 1, 1)
        }

        val privateId = "${PRIVATE_PREFIX}12345_abc"
        store.finish("clip:$privateId")
        store.rate(privateId, Felt.HARD, 0, 1)
        store.flag(privateId, Fault.SOUND)

        // Quality never asks on private clips.
        assertFalse(Quality.ask(store, privateId, setOf(privateId)))

        // Votes ignores private clips while still queueing public clips.
        votes.add(store, privateId)
        assertEquals(0, votes.left)
        votes.add(store, "order")
        assertEquals(1, votes.left)

        // Store.report excludes private clips while keeping public clips.
        val report = store.report()
        assertFalse(privateId in report, "report leaked private clip: $report")
        assertTrue("order" in report, "report omitted public clip: $report")
    }
}
