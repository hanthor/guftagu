package app.guftagu

import kotlin.test.*

/** A line to answer in a notification, on either phone. */
class AskedTest {
    private val content = Content { testFiles.getValue(it) }
    private val asked = content.dialogues.flatMap { d -> d.turns.indices.map { AskedLine(d, it) } }
    private val quality = mapOf('+' to "Lucknow style", '~' to "Natural", '-' to "Misses the mark")
    private val english = Tongue(Words(testFiles.getValue("urdu.txt")), urduOnly = false, devanagari = false)
    private fun Line.scripts() = listOf(ur, hi, ro)

    @Test fun everyReplyIsJudgedAlikeInAllThreeScripts() {
        for (a in asked) for (f in listOf(false, true)) for (r in a.turn.replies) {
            val best = a.turn.best.line.forSpeaker(f)
            for (typed in r.line.forSpeaker(f).scripts())
                assertEquals(Judged(quality.getValue(r.quality), best), a.judge(typed, Settings(feminine = f)), "${a.dialogue.id} ${a.index}: $typed")
        }
    }

    @Test fun anUnknownWordingGetsAGoodAnswerButNoVerdict() {
        for (typed in listOf("kela neela samundar", "केला नीला समुंदर", "کیلا نیلا سمندر", "?"))
            assertEquals(Judged(null, asked[0].turn.best.line.forSpeaker(false)), asked[0].judge(typed, Settings()), typed)
    }

    @Test fun nothingTypedIsNotJudged() { for (typed in listOf("", "  \n")) assertNull(asked[0].judge(typed, Settings())) }

    @Test fun whatWasTypedIsNotKept() {
        var writes = 0
        val s = Store(null, { 20446L }) { writes++ }
        val before = s.export()
        val shown = asked[0].judge("kela neela samundar", s.settings)!!.text(english, s.settings)
        assertFalse("kela" in shown); assertEquals(before, s.export()); assertEquals(0, writes)
    }

    @Test fun theAnswerIsShownInTheScriptsTheLearnerReads() {
        val a = asked[0]; val best = a.turn.best.line.forSpeaker(false)
        fun text(s: Settings) = a.judge(best.hi, s)!!.text(Tongue(english.words, s.urduOnly, s.appInHi), s).lines()
        assertEquals(listOf("Lucknow style", best.ur, best.hi, best.ro, best.note), text(Settings()))
        assertEquals(listOf("Lucknow style", best.hi, best.note), text(Settings(showUr = false, showRo = false)))
        assertEquals(listOf(english.words.find("Lucknow style", true), best.ur, best.hi), text(Settings(urduOnly = true)), "no English or roman")
    }

    @Test fun aLineIsFoundAgainFromItsNotification() {
        for (day in 20446L..20460L) AskedLine.on(day, content).let { assertEquals(it, AskedLine.find(content, it.dialogue.id, it.index)) }
        assertNotEquals(AskedLine.on(20446L, content), AskedLine.on(20447L, content))
        assertNull(AskedLine.find(content, "gone", 0)); assertNull(AskedLine.find(content, asked[0].dialogue.id, 99))
    }
}
