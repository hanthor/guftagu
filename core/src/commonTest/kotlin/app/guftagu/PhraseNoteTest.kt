package app.guftagu

import kotlin.test.*

/** What a phrase card says in a notification, on either phone. */
class PhraseNoteTest {
    private val content = Content { testFiles.getValue(it) }
    private val words = Words(testFiles.getValue("urdu.txt"))
    private val phrases = content.phrases.values
    private fun tongue(s: Settings) = Tongue(words, s.urduOnly, s.appInHi)
    private fun note(p: Phrase, mode: Mode, revealed: Boolean, s: Settings = Settings()) = PhraseNote.of(Card(p, mode, false), s, tongue(s), revealed)
    /** Everything a learner could read on it. */
    private fun PhraseNote.seen() = listOfNotNull(title, text, expanded, urdu, caption) + buttons.map { it.label }
    private fun Line.scripts() = listOf(ur, hi, ro)

    @Test fun aListeningCardShowsTheLineButNotItsMeaning() {
        for (p in phrases) {
            val l = p.line.forSpeaker(false)
            val n = note(p, Mode.LISTEN, false)
            assertEquals("${p.id}:L", n.key)
            assertEquals("What does this mean?", n.title)
            assertEquals(l.ur, n.urdu); assertEquals("${l.hi} · ${l.ro}".replace("\n", " "), n.text); assertEquals(n.text, n.caption)
            assertEquals(l.scripts().joinToString("\n"), n.expanded)
            assertEquals(listOf(PhraseNote.Button("Show meaning", null)), n.buttons)
            assertTrue(n.seen().none { l.en in it }, p.id)
        }
    }

    @Test fun aSpeakingCardKeepsItsAnswerBack() {
        for (p in phrases) {
            val l = p.line.forSpeaker(false)
            val n = note(p, Mode.SPEAK, false)
            assertEquals(PhraseNote("${p.id}:P", "Say this aloud", l.en, l.en, null, listOf(PhraseNote.Button("Show the answer", null))), n)
            assertNull(n.caption)
            for (s in listOf(Settings(), Settings(urduOnly = true), Settings(urduOnly = true, showHi = false)))
                note(p, Mode.SPEAK, false, s).run { assertNull(urdu); assertTrue(seen().none { t -> l.scripts().any { it in t } }, "${p.id}: ${seen()}") }
        }
    }

    @Test fun theAnswerComesWithThreeMarks() {
        for (p in phrases) for (mode in listOf(Mode.LISTEN, Mode.SPEAK)) {
            val l = p.line.forSpeaker(false)
            val n = note(p, mode, true)
            assertEquals(l.en, n.title); assertEquals(l.ur, n.urdu); assertEquals(l.scripts().joinToString("\n"), n.expanded)
            assertEquals(listOf("Again" to Grade.AGAIN, "Hard" to Grade.HARD, "Good" to Grade.GOOD), n.buttons.map { it.label to it.grade })
        }
    }

    @Test fun noPictureWithoutUrduScript() {
        val p = content.phrases.getValue("t01"); val l = p.line.forSpeaker(false)
        val s = Settings(showUr = false)
        for ((mode, revealed) in listOf(Mode.LISTEN to false, Mode.LISTEN to true, Mode.SPEAK to true)) {
            val n = note(p, mode, revealed, s)
            assertNull(n.urdu); assertNull(n.caption); assertEquals("${l.hi}\n${l.ro}", n.expanded)
            assertTrue(n.seen().none { l.ur in it })
        }
    }

    @Test fun nothingInLatinWhenUrduOnly() {
        for (hi in listOf(true, false)) {
            val s = Settings(urduOnly = true, showHi = hi)
            val seen = phrases.flatMap { p -> listOf(Mode.LISTEN, Mode.SPEAK).flatMap { m -> listOf(false, true).flatMap { note(p, m, it, s).seen() } } } +
                listOf(1L to 0, 1L to 3, 9L to 0, 9L to 3).flatMap { (days, left) -> MarkedNote.of(days, left, tongue(s)).run { listOfNotNull(title, text, next) } }
            seen.forEach { assertFalse(Regex("[A-Za-z]").containsMatchIn(it), it) }
        }
    }

    @Test fun theLineIsInTheSpeakersGender() {
        val p = phrases.first { it.line.forSpeaker(true).ur != it.line.forSpeaker(false).ur }
        for (f in listOf(true, false)) {
            val l = p.line.forSpeaker(f)
            for (n in listOf(note(p, Mode.LISTEN, false, Settings(feminine = f)), note(p, Mode.SPEAK, true, Settings(feminine = f)))) {
                assertEquals(l.ur, n.urdu); assertEquals(l.scripts().joinToString("\n"), n.expanded); assertTrue(n.seen().none { '{' in it })
            }
        }
        val q = phrases.first { words.plain(it.id)!!.run { forSpeaker(true).hi != forSpeaker(false).hi } }
        for (f in listOf(true, false)) assertEquals(words.plain(q.id)!!.forSpeaker(f).hi, note(q, Mode.LISTEN, true, Settings(urduOnly = true, feminine = f)).title)
    }

    @Test fun afterAMarkItSaysWhenAndHowManyAreLeft() {
        val t = tongue(Settings())
        assertEquals(MarkedNote("It comes back tomorrow", "2 more ready", "Next"), MarkedNote.of(1, 2, t))
        assertEquals(MarkedNote("It comes back in 9 days", "That's all for now", null), MarkedNote.of(9, 0, t))

        val store = Store(null, { 50L }) {}
        store.update { it.copy(newPerDay = 2) }
        val first = PhraseCards.waiting(content, store).first()
        PhraseCards.mark(content, store, first.key, Grade.GOOD)
        assertEquals(MarkedNote("It comes back in 2 days", "1 more ready", "Next"), MarkedNote.of(content, store, first.key, t))
        val second = PhraseCards.waiting(content, store).single()
        PhraseCards.mark(content, store, second.key, Grade.AGAIN)
        assertEquals(MarkedNote("It comes back tomorrow", "That's all for now", null), MarkedNote.of(content, store, second.key, t))
    }
}
