package app.guftagu

import kotlin.test.*

/** Today's list asks the same of the same text many times over, so each phrase and story is split into words once. */
class ScoringTest {
    /** Places for words, counting how often one is looked up. */
    private class Counted(val places: Map<String, Int> = mapOf("घर" to 1, "گھر" to 1)) : Map<String, Int> by places {
        var asked = 0
        override fun get(key: String): Int? { asked++; return places[key] }
    }
    private val line = Line("گھر چلو", "घर चलो", "ghar chalo", "let's go home")

    @Test fun aPhraseIsScoredOnce() {
        val common = Counted(); val p = Phrase("p", "shehar", line)
        assertEquals(2, Curriculum.phraseMaxRank(p, common))
        val once = common.asked
        assertEquals(2, Curriculum.phraseMaxRank(p, common)); assertEquals(2, Curriculum.phrasePhase(p, common))
        assertEquals(once, common.asked)
        // Another list of words is another answer.
        assertEquals(7, Curriculum.phraseMaxRank(p, Counted(mapOf("گھر" to 7, "چلو" to 3))))
    }

    @Test fun aStoryIsScoredOnce() {
        val common = Counted(); val s = Story("s", "", "", "", listOf(line), emptyList(), emptyList())
        val load = s.load(common); val once = common.asked
        assertEquals(load, s.load(common)); assertEquals(once, common.asked)
    }
}
