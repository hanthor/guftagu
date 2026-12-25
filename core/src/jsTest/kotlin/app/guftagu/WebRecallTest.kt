package app.guftagu

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebRecallTest {
    private var today = 100.0
    private var saved: String? = null
    private fun web() = Web({ testFiles[it] ?: "" }, "", "", saved, { today }, { saved = it })

    private fun Web.keys() = recall().map { it.asDynamic().key as String }

    @Test fun phrasesComeBackAndTheirOtherSideOpens() {
        val web = web()
        assertEquals(0, web.recallDue(), "nothing to show a first-time visitor")
        val first = web.recall().first().asDynamic()
        val key = first.key as String
        assertTrue(key.endsWith(":L") && first.isNew as Boolean)
        web.grade(key, Grade.GOOD.ordinal)
        assertTrue(key !in web.keys())
        today += 1
        assertTrue(key.dropLast(1) + "P" in web.keys(), "the other side, a day later")
        assertTrue(web.recallDue() > 0, "memory of a phrase is enough to be offered Recall")
        today += 10
        assertTrue(key in web.keys(), "due again")
    }

    @Test fun formsMatchTheLearnerAndTheOtherPerson() {
        val web = web()
        // t21 is what the learner says of themselves: "I am interrupting you".
        assertEquals(true, web.recallCard("t21:P").line.man)
        web.woman(true)
        val card = web.recallCard("t21:P")
        assertEquals(false, card.line.man)
        assertTrue("رہی" in card.line.ur as String)
        assertNull(web.recallCard("t16:L").line.man)
        assertNull(web.recallCard("nothing:L"))
        assertNotNull(card.start)
    }
}
