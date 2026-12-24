package app.guftagu

import platform.UserNotifications.*
import kotlin.test.*

/**
 * A line answered in an iPhone notification. Tests have no app around them, so nothing here may ask for the phone's notification centre.
 * That leaves [LineNotice.answered] untested: iOS alone can make the response it takes.
 */
class ReplyIosTest {
    private val content = Content { testFiles.getValue(it) }
    private val words = Words(testFiles.getValue("urdu.txt"))
    private val asked = content.dialogues.flatMap { d -> d.turns.indices.map { AskedLine(d, it) } }
    private val a = asked[0]
    private val set = Settings()
    private fun tongue(s: Settings) = Tongue(words, s.urduOnly, s.appInHi)
    private fun question(a: AskedLine, s: Settings = set) = LineNotice.question(a, s, tongue(s))
    private fun next(info: Map<Any?, *>, said: String, s: Settings = set) = LineNotice.next(info, said, content, s, tongue(s))
    /** Any of these may be null: iOS leaves out texts that were never set, such as an answer's subtitle, though its headers promise them. Using one as a String would crash. */
    private fun UNNotificationContent.shown() = listOf<Any?>(title, subtitle, body, categoryIdentifier, userInfo)
    private val latin = Regex("[A-Za-z]")

    @Test fun theQuestionShowsTheLineAndCarriesOnlyItsPlace() {
        for (s in listOf(set, Settings(feminine = true), Settings(urduOnly = true), Settings(urduOnly = true, readsUr = true))) for (a in asked) {
            val q = question(a, s); val t = tongue(s)
            assertEquals(listOf(t.say(a.dialogue.title), t.say(a.turn.goal), s.face(a.turn.partner.forSpeaker(s.feminine))), listOf(q.title, q.subtitle, q.body))
            assertEquals(LineNotice.CATEGORY, q.categoryIdentifier)
            assertEquals(mapOf<Any?, Any?>(LineNotice.DIALOGUE to a.dialogue.id, LineNotice.TURN to "${a.index}"), q.userInfo)
            if (s.urduOnly) assertFalse(latin.containsMatchIn(q.title + q.subtitle + q.body), "${a.dialogue.id} ${a.index}")
        }
    }

    @Test fun knownRepliesAreJudgedAsOnAndroidInAllThreeScripts() {
        for (s in listOf(set, Settings(feminine = true), Settings(urduOnly = true))) for (a in asked) for (r in a.turn.replies)
            for (typed in r.line.forSpeaker(s.feminine).let { listOf(it.ur, it.hi, it.ro) }) {
                val n = assertNotNull(next(question(a, s).userInfo, typed, s))
                assertEquals(tongue(s).say("A good answer"), n.title)
                assertEquals(a.judge(typed, s)!!.text(tongue(s), s), n.body, "${a.dialogue.id} ${a.index}: $typed")
            }
    }

    @Test fun anUnknownWordingGetsAGoodAnswerButNoVerdict() {
        for (typed in listOf("kela neela samundar", "केला नीला समुंदर", "کیلا نیلا سمندر"))
            assertEquals(Judged(null, a.turn.best.line.forSpeaker(false)).text(tongue(set), set), next(question(a).userInfo, typed)!!.body, typed)
    }

    @Test fun nothingTypedAsksAgain() {
        for (typed in listOf("", "  \n")) assertEquals(question(a).shown(), next(question(a).userInfo, typed)!!.shown())
    }

    @Test fun aLineThatIsGoneOrUnreadableGetsNothing() {
        val id = a.dialogue.id
        for (info in listOf<Map<Any?, *>>(emptyMap<Any?, Any?>(), mapOf(LineNotice.DIALOGUE to id), mapOf(LineNotice.TURN to "0"),
            mapOf(LineNotice.DIALOGUE to "gone", LineNotice.TURN to "0"), mapOf(LineNotice.DIALOGUE to id, LineNotice.TURN to "99"), mapOf(LineNotice.DIALOGUE to id, LineNotice.TURN to "-1"),
            mapOf(LineNotice.DIALOGUE to id, LineNotice.TURN to "first"), mapOf(LineNotice.DIALOGUE to 7, LineNotice.TURN to listOf("0"))))
            for (typed in listOf("kela", "")) assertNull(next(info, typed), "$info")
    }

    @Test fun whatWasTypedIsNotKept() {
        var writes = 0
        val s = Store(null, { 20446L }) { writes++ }
        val before = s.export()
        val n = next(question(a).userInfo, "kela neela samundar", s.settings)!!
        for (word in listOf("kela", "neela", "samundar")) assertFalse(n.shown().any { word in it.toString() }, word)
        assertEquals(question(a).userInfo, n.userInfo)
        assertEquals(before, s.export()); assertEquals(0, writes)
    }

    @Test fun theReplyIsTypedInTheNotificationAndTheConversationOpensTheApp() {
        for (s in listOf(set, Settings(urduOnly = true), Settings(urduOnly = true, readsUr = true))) {
            val t = tongue(s); val c = LineNotice.category(t)
            assertEquals(LineNotice.CATEGORY, c.identifier)
            val (reply, whole) = c.actions.map { it as UNNotificationAction }
            assertEquals(2, c.actions.size)
            assertTrue(reply is UNTextInputNotificationAction)
            assertEquals(LineNotice.REPLY, reply.identifier); assertEquals(0uL, reply.options and UNNotificationActionOptionForeground)
            assertFalse(whole is UNTextInputNotificationAction)
            assertEquals(LineNotice.WHOLE, whole.identifier); assertEquals(UNNotificationActionOptionForeground, whole.options and UNNotificationActionOptionForeground)
            assertEquals(listOf(t.say("Reply"), t.say("Whole conversation")), listOf(reply.title, whole.title))
            val wording = listOf<String?>(reply.title, reply.textInputButtonTitle, reply.textInputPlaceholder, whole.title)
            if (s.urduOnly) assertFalse(wording.any { latin.containsMatchIn(it.orEmpty()) }, "$wording")
        }
    }
}
