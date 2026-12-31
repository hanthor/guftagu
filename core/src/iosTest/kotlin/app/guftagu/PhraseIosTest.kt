package app.guftagu

import platform.UserNotifications.*
import kotlin.test.*

/**
 * A phrase card in an iPhone notification. Tests have no app around them, so nothing here may ask for the phone's notification centre.
 * iOS alone can make the response [PhraseNotice.answered] takes, so [CardAnswersTest] tries the form of it that takes the request and the button.
 */
class PhraseIosTest {
    private val content = Content { testFiles.getValue(it) }
    private val words = Words(testFiles.getValue("urdu.txt"))
    private val urduOnly = listOf(Settings(urduOnly = true), Settings(urduOnly = true, showHi = false, readsUr = true))
    private val latin = Regex("[A-Za-z]")
    private var today = 50L
    private var writes = 0
    private val good = PhraseNotice.action(Grade.GOOD)

    private fun tongue(s: Settings) = Tongue(words, s.urduOnly, s.appInHi)
    private fun store(new: Int = 2) = Store(null, { today }) { writes++ }.apply { update { it.copy(newPerDay = new) } }
    /** A store on the day a speaking card opens, and that card. */
    private fun speaking(): Pair<Store, Card> {
        val s = store(1)
        s.grade(PhraseCards.waiting(content, s).single(), Grade.GOOD)
        today++
        return s to PhraseCards.waiting(content, s).first { it.mode == Mode.SPEAK }
    }
    private fun card(c: Card, s: Settings, revealed: Boolean = false) = PhraseNotice.card(c, s, tongue(s), revealed)
    private fun Store.next(info: Map<Any?, *>, action: String) = PhraseNotice.next(info, action, content, this, tongue(settings))
    private fun info(key: Any?) = mapOf<Any?, Any?>(PhraseNotice.CARD to key)
    /** Any of these may be null: iOS leaves out texts that were never set, though its headers promise them. Using one as a String would crash. */
    private fun UNNotificationContent.shown() = listOf<Any?>(title, subtitle, body, categoryIdentifier, userInfo)
    private fun UNNotificationContent.category() = listOf<Any?>(categoryIdentifier).single()
    /** Gets nothing for [action], and leaves the learner's record as it was. */
    private fun Store.refuses(info: Map<Any?, *>, action: String) {
        val before = export(); val saved = writes
        assertNull(next(info, action), "$info $action")
        assertEquals(before, export()); assertEquals(saved, writes)
    }

    @Test fun aCardSaysWhatItDoesOnAndroidAndCarriesOnlyItsKey() {
        for (s in listOf(Settings(), Settings(feminine = true), Settings(showUr = false)) + urduOnly) for (p in content.phrases.values)
            for (mode in listOf(Mode.LISTEN, Mode.SPEAK)) for (revealed in listOf(false, true)) {
                val c = Card(p, mode, false); val note = PhraseNote.of(c, s, tongue(s), revealed); val n = card(c, s, revealed)
                assertEquals(listOf(note.title, note.expanded), listOf(n.title, n.body))
                assertEquals(if (revealed) PhraseNotice.REVEALED else if (mode == Mode.LISTEN) PhraseNotice.LISTEN else PhraseNotice.SPEAK, n.categoryIdentifier)
                assertEquals(info("${p.id}:${mode.tag}"), n.userInfo)
                if (s.urduOnly) assertFalse(latin.containsMatchIn(n.title + n.body), "${c.key}: ${n.title} ${n.body}")
            }
    }

    @Test fun aSpeakingCardKeepsItsAnswerBack() {
        for (s in listOf(Settings()) + urduOnly) for (p in content.phrases.values) {
            val l = p.line.forSpeaker(false)
            val shown = card(Card(p, Mode.SPEAK, false), s).shown()
            for (script in listOf(l.ur, l.hi, l.ro)) assertFalse(shown.any { script in it.toString() }, "${p.id}: $shown")
        }
    }

    @Test fun aCardIsRevealedThenMarkedOnce() {
        val listening = store().let { it to PhraseCards.waiting(content, it).first { c -> c.mode == Mode.LISTEN } }
        for ((s, c) in listOf(listening, speaking())) {
            val asked = card(c, s.settings)
            val reviews = s.log().reviews; val saved = writes
            val open = assertNotNull(s.next(asked.userInfo, PhraseNotice.REVEAL))
            assertEquals(card(c, s.settings, true).shown(), open.shown())
            assertEquals(reviews, s.log().reviews); assertEquals(saved, writes)

            val expected = Fsrs.review(s.memory[c.key], Grade.GOOD, today)
            val marked = assertNotNull(s.next(open.userInfo, good))
            assertEquals(expected, s.memory[c.key]); assertEquals(reviews + 1, s.log().reviews)
            val note = MarkedNote.of(content, s, c.key, tongue(s.settings))
            assertEquals(listOf(note.title, note.text), listOf(marked.title, marked.body))
            assertEquals(asked.userInfo, marked.userInfo)

            // The phone may still show the old buttons for a moment.
            for (a in Grade.entries.map(PhraseNotice::action) + PhraseNotice.REVEAL) s.refuses(open.userInfo, a)
            assertEquals(expected, s.memory[c.key]); assertEquals(reviews + 1, s.log().reviews)
        }
    }

    @Test fun eachButtonGivesItsOwnMark() {
        for (g in listOf(Grade.AGAIN, Grade.HARD, Grade.GOOD)) {
            val s = store(); val c = PhraseCards.waiting(content, s).first()
            assertNotNull(s.next(info(c.key), PhraseNotice.action(g)))
            assertEquals(Fsrs.review(null, g, today), s.memory[c.key]); assertEquals(1, s.log().reviews)
        }
    }

    @Test fun aCardAnsweredInTheAppIsRefused() {
        val s = store(); val c = PhraseCards.waiting(content, s).first()
        val shown = card(c, s.settings, true)
        s.grade(c, Grade.HARD)
        for (a in listOf(PhraseNotice.REVEAL, PhraseNotice.action(Grade.AGAIN), PhraseNotice.action(Grade.HARD), good)) s.refuses(shown.userInfo, a)
        assertEquals(1, s.log().reviews)
    }

    @Test fun nextShowsTheCardsStillWaiting() {
        val s = store(2)
        val first = PhraseCards.waiting(content, s).first()
        val marked = s.next(info(first.key), good)!!
        assertEquals(PhraseNotice.MARKED, marked.category())
        val second = PhraseCards.waiting(content, s).single(); val saved = writes
        val n = assertNotNull(s.next(marked.userInfo, PhraseNotice.NEXT))
        assertEquals(card(second, s.settings).shown(), n.shown()); assertEquals(saved, writes)

        val last = s.next(n.userInfo, good)!!
        assertFalse(last.category() in PhraseNotice.categories(tongue(s.settings)).map { it.identifier })
        // An earlier notification may still offer another card.
        s.refuses(marked.userInfo, PhraseNotice.NEXT)
    }

    @Test fun whatCannotBeReadGetsNothing() {
        val s = store(); val key = PhraseCards.waiting(content, s).first().key
        val actions = listOf(PhraseNotice.REVEAL, PhraseNotice.NEXT, PhraseNotice.action(Grade.AGAIN), PhraseNotice.action(Grade.HARD), good)
        for (i in listOf(emptyMap<Any?, Any?>(), info(null), info(7), info(listOf(key)), info(""), info("gone"), info("gone:L"), info(key.substringBefore(':')), info("$key:L"), mapOf<Any?, Any?>("other" to key)))
            for (a in actions) s.refuses(i, a)
        // Easy has no button here. The last two are what iOS calls a tap and a dismissal.
        for (a in listOf("", "good", "Good", PhraseNotice.action(Grade.EASY), LineNotice.REPLY, UNNotificationDefaultActionIdentifier, UNNotificationDismissActionIdentifier)) s.refuses(info(key), a)
    }

    @Test fun theButtonsAreAndroidsAndNoneOpensTheApp() {
        val ids = mutableSetOf<List<List<String>>>()
        for (s in listOf(Settings()) + urduOnly) {
            val t = tongue(s)
            val all = PhraseNotice.categories(t).associate { c -> c.identifier to c.actions.map { it as UNNotificationAction } }
            val p = content.phrases.values.first()
            fun labels(mode: Mode, revealed: Boolean) = PhraseNote.of(Card(p, mode, false), s, t, revealed).buttons.map { it.label }
            assertEquals(mapOf(PhraseNotice.LISTEN to labels(Mode.LISTEN, false), PhraseNotice.SPEAK to labels(Mode.SPEAK, false),
                PhraseNotice.REVEALED to labels(Mode.SPEAK, true), PhraseNotice.MARKED to listOf(MarkedNote.of(1, 1, t).next!!)), all.mapValues { (_, b) -> b.map { it.title } })
            assertEquals(listOf("Again", "Hard", "Good").map { t.say(it) }, all.getValue(PhraseNotice.REVEALED).map { it.title })
            assertEquals(listOf(Grade.AGAIN, Grade.HARD, Grade.GOOD).map(PhraseNotice::action), all.getValue(PhraseNotice.REVEALED).map { it.identifier })
            for (b in all.values.flatten()) {
                assertEquals(0uL, b.options and UNNotificationActionOptionForeground, b.identifier)
                if (s.urduOnly) assertFalse(latin.containsMatchIn(b.title), b.title)
            }
            ids += all.values.map { b -> b.map { it.identifier } }
        }
        assertEquals(1, ids.size, "The same buttons in every language: $ids")
    }

    @Test fun nothingInLatinAfterAMarkInUrduOnly() {
        for (set in urduOnly) for (new in listOf(1, 2)) {
            val s = store(new).apply { update { set.copy(newPerDay = new) } }
            val n = s.next(info(PhraseCards.waiting(content, s).first().key), good)!!
            assertFalse(latin.containsMatchIn(n.title + n.body), "${n.title} ${n.body}")
        }
    }

    /** Stands in for the picture maker: writes down the lines it is given, and makes no picture. */
    private class Asked : (String) -> UNNotificationAttachment? {
        val lines = mutableListOf<String>()
        override fun invoke(line: String): UNNotificationAttachment? { lines += line; return null }
    }

    @Test fun aPictureIsMadeOnlyOfALineThatMayShow() {
        for (s in listOf(Settings(), Settings(feminine = true), Settings(showUr = false)) + urduOnly) for (p in content.phrases.values)
            for (mode in listOf(Mode.LISTEN, Mode.SPEAK)) for (revealed in listOf(false, true)) {
                val asked = Asked()
                val n = PhraseNotice.card(Card(p, mode, false), s, tongue(s), revealed, asked)
                val shows = s.showUr && (revealed || mode == Mode.LISTEN)
                assertEquals(if (shows) listOf(p.line.forSpeaker(s.feminine).ur) else emptyList(), asked.lines, "${p.id} $mode $revealed")
                // No picture came of it, so the text has to say everything.
                assertEquals(card(Card(p, mode, false), s, revealed).shown(), n.shown())
            }
    }

    /** With a stand-in for the attachment, because a real one may need an app around it. */
    @Test fun theTextGivesWayToThePicture() {
        for (s in listOf(Settings(), Settings(showUr = false)) + urduOnly) for (p in content.phrases.values) for (revealed in listOf(false, true)) for (mode in listOf(Mode.LISTEN, Mode.SPEAK)) {
            val note = PhraseNote.of(Card(p, mode, false), s, tongue(s), revealed)
            assertEquals(note.expanded to null, PhraseNotice.illustrated<String>(note) { null })
            assertEquals(if (note.urdu == null) note.expanded to null else note.caption to "picture of ${note.urdu}", PhraseNotice.illustrated(note) { "picture of $it" })
        }
    }

    @Test fun everyStepHasThePictureOfItsOwnCard() {
        fun ur(c: Card, s: Store) = c.phrase.line.forSpeaker(s.settings.feminine).ur
        val (s, c) = speaking(); val asked = Asked()
        PhraseNotice.next(info(c.key), PhraseNotice.REVEAL, content, s, tongue(s.settings), asked)
        assertEquals(listOf(ur(c, s)), asked.lines)

        val two = store(2); val first = PhraseCards.waiting(content, two).first(); val after = Asked()
        PhraseNotice.next(info(first.key), good, content, two, tongue(two.settings), after)
        assertEquals(emptyList(), after.lines, "A marked card shows no line")
        // Looked up only now: a mark can bring a new phrase to the front.
        val second = PhraseCards.waiting(content, two).single()
        assertNotEquals(ur(first, two), ur(second, two))
        PhraseNotice.next(info(first.key), PhraseNotice.NEXT, content, two, tongue(two.settings), after)
        assertEquals(listOf(ur(second, two)), after.lines)
    }
}
