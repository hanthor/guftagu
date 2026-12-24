package app.guftagu

import kotlin.test.*

class SearchTest {
    private val content = Content { testFiles.getValue(it) }
    private fun line(ur: String, hi: String) = Line(ur, hi, Roman.of(hi), "")
    private fun search(vararg all: Pair<String, List<Line>>) = Search(all.map { (id, l) -> Doc(id, listOf(id), l) })
    private fun Search.ids(q: String, also: List<Forms> = emptyList()) = find(q, also).map { it.doc.id }
    private val rain = line("کل بہت اچھی بارش ہوئی تھی", "कल बहुत अच्छी बारिश हुई थी")

    @Test fun howeverRomanIsSpelled() {
        val s = search("a" to listOf(rain))
        for (q in listOf("bahut achhi", "bahut acchi", "bahut achhii", "baarish", "barish", "Baarish hui", "baa")) assertEquals(listOf("a"), s.ids(q), q)
    }
    @Test fun wordsMayStandApartButTogetherIsBetter() {
        val s = search("apart" to listOf(line("بارش کل ہوئی", "बारिश कल हुई")), "together" to listOf(line("کل بارش ہوئی", "कल बारिश हुई")), "other" to listOf(line("کل آنا", "कल आना")))
        assertEquals(listOf("together", "apart"), s.ids("kal baarish"))
    }
    @Test fun titlesThenWholeWordsThenStarts() {
        val s = search("starts" to listOf(line("شہریار آئے", "शहरयार आए")), "whole" to listOf(line("شہر بڑا ہے", "शहर बड़ा है")), "शहर" to listOf(line("اچھا", "अच्छा")))
        assertEquals(listOf("शहर", "whole", "starts"), s.ids("शहर")); assertEquals(-1, s.find("शहर")[0].at)
        assertEquals(0, Search(listOf(Doc("a", listOf("Rain", "बारिश"), listOf(rain)))).find("baarish").single().at, "a title, with the line to hear it in")
    }
    @Test fun whatWasMeantBeforeWhatSoundsLikeIt() {
        val s = search("sari" to listOf(line("ساڑی لال ہے", "साड़ी लाल है")), "wedding" to listOf(line("ایک ساڑی", "एक साड़ी"), line("شادی کل ہے", "शादी कल है")))
        s.find("shaadi", listOf(Forms(setOf("شادی"), setOf("शादी")))).let { f -> assertEquals(listOf("wedding", "sari"), f.map { it.doc.id }); assertEquals(1, f[0].at); assertEquals("شادی", f[0].line!!.ur.substring(f[0].mark!!)) }
    }
    @Test fun aShortWholeWordIsNotAStart() { val s = search("tea" to listOf(line("چائے لو", "चाय लो")), "face" to listOf(line("چہرہ", "चेहरा"))); assertEquals(listOf("tea"), s.ids("chai")); assertEquals(listOf("face"), s.ids("chehr")) }
    @Test fun theBestLineIsShownAndTheWordMarked() {
        val s = search("a" to listOf(line("شہریار آئے", "शहरयार आए"), rain, line("یہ شہر ہے", "यह शहर है")))
        val hit = s.find("शहर").single(); assertEquals(2, hit.at); assertEquals("شہر", hit.line!!.ur.substring(hit.mark!!))
        for ((q, want) in listOf("baarish" to "بارش", "बारिश" to "بارش", "بارش" to "بارش", "achchhi barish" to "اچھی بارش")) s.find(q).single().let { assertEquals(want, it.line!!.ur.substring(it.mark!!), q) }
    }
    @Test fun anEnglishWordFindsWhatIsSaid() {
        val s = search("a" to listOf(rain)); assertTrue(s.ids("rain").isEmpty())
        val f = Forms(setOf("بارش"), setOf("बारिश")); assertEquals(listOf("a"), s.ids("rain", listOf(f))); assertEquals("بارش", s.find("rain", listOf(f))[0].let { it.line!!.ur.substring(it.mark!!) })
        assertTrue(s.ids("rain", listOf(Forms(setOf("بارش"), setOf("पारस")))).isEmpty(), "spelled alike in one script only")
    }
    @Test fun aSlipOfTheFinger() {
        val s = search("a" to listOf(rain)); val hit = s.find("bqrish").single(); assertTrue(hit.near); assertEquals("بارش", hit.line!!.ur.substring(hit.mark!!))
        assertFalse(s.find("barish").single().near); assertTrue(s.ids("zzzz").isEmpty()); assertTrue(s.ids("???").isEmpty()); assertTrue(s.ids("xy").isEmpty())
        assertTrue(Search.slip("kitab", "ktiab") && Search.slip("kitab", "kitaab") && Search.slip("kitab", "kitob") && !Search.slip("kitab", "tikab"))
    }
    @Test fun theAppsOwn() {
        val s = Search.own(content, false)
        content.decks.forEach { d -> assertTrue("deck:${d.id}" in s.ids(d.title), d.title) }; content.allStories.forEach { d -> assertTrue("story:${d.id}" in s.ids(d.title), d.title) }
        content.dialogues.forEach { d -> assertTrue("talk:${d.id}" in s.ids(d.ur), d.ur) }
        assertTrue(s.docs.all { d -> d.lines.none { '{' in it.ur } })
    }
}
