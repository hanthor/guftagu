package app.guftagu

import kotlin.test.*

/** P5-06: questions to talk over after a recording, and what is kept to ask a friend. */
class BehindTest {
    private var today = 100L
    private var saved = ""
    private val content = Content { testFiles.getValue(it) }
    private val store = Store(null, { today }) { saved = it }.apply { update { it.copy(phase = 5) } }
    private fun due() = Behind.today(store)?.id

    @Test fun everyKindOfTalkHasItsQuestionsFromEverySide() {
        for (k in BehindKind.entries) for (s in BehindSide.entries) assertTrue(Behind.asks(k, s).size in 2..4, "$k $s")
        val all = BehindKind.entries.flatMap(Behind::asks); assertEquals(all.size, all.map { it.id }.toSet().size); assertEquals(all.size, all.map { it.line.hi }.toSet().size)
        for (l in all.map { it.line }) { whole(l); assertTrue(l.ur.last() == '؟' && l.hi.last() == '?' && l.ro.last() == '?' && l.en.last() == '?', l.en) }
        assertTrue(Behind.asking.size >= 3); Behind.asking.forEach(::whole)
        for (q in all) assertSame(q, Behind.find(q.id)); assertNull(Behind.find("gone")); assertNull(Behind.find(""))
    }

    @Test fun twoVoicesAreAConversation() {
        assertEquals(BehindKind.TALK, Behind.kind(content.clips.first { it.roles.size > 1 })); assertEquals(BehindKind.STORY, Behind.kind(content.clips.first().copy(roles = emptyList())))
        for (k in BehindKind.entries) assertEquals(k, Behind.kind(k.wire)); assertNull(Behind.kind("xa"))
    }

    @Test fun whatIsKeptComesUpAnotherDay() {
        val a = Behind.keep(store, "xa", "t_who")!!; assertNull(Behind.keep(store, "xa", "t_who"), "once is enough"); assertNotNull(Behind.keep(store, "xb", "t_who")); assertNull(due(), "nobody new to ask yet today")
        today++; assertEquals(a.id, due()); Behind.later(store, a.id); assertEquals(2, due()); Behind.later(store, 2); assertNull(due())
        today += Behind.REST; assertEquals(a.id, due())
    }

    @Test fun itComesUpUntilItIsClear() {
        val id = Behind.keep(store, "xa", at = 42f)!!.id; val b = Behind.keep(store, "xa", note = "why so cross?")!!.id; today++
        Behind.told(store, id, "  "); assertEquals(id, due()); Behind.told(store, id, " They're cousins. "); assertEquals(listOf(FriendSaid(101, "They're cousins.")), store.toAsk.getValue(id).said); assertEquals(b, due())
        today += Behind.REST; assertEquals(listOf(b, id), Behind.due(store.toAsk.values, today).map { it.id }, "what nobody has explained comes first")
        Behind.clear(store, b, true); assertEquals(id, due()); Behind.clear(store, id, true); assertNull(due()); assertEquals(listOf(id, b), Behind.order(store.toAsk.values).map { it.id })
        Behind.clear(store, id, false); assertNull(due()); today++; assertEquals(id, due())
        assertNull(Behind.keep(store, "xa", note = "  ")); assertEquals(0f, store.toAsk.getValue(id).copy(at = 3f).from); assertEquals(43f, store.toAsk.getValue(id).to(43f))
    }

    @Test fun twoFilmsAreNotOne() {
        assertNotNull(Behind.keep(store, "", "s_teller", "Piku")); assertNotNull(Behind.keep(store, "", "s_teller", "Masaan")); assertNull(Behind.keep(store, "", "s_teller", " Piku "))
    }

    @Test fun aGuideIsAskedWhatWasKept() {
        fun offers() = AfterChat.offers(emptyList(), Tally(content, emptyList(), store))
        assertTrue(offers().none { it.id == Behind.ASK })
        val id = Behind.keep(store, "xa", "t_who")!!.id; today++; assertEquals("${Behind.ASK}:$id", offers().first().page); assertEquals("/askfriend?n=$id", offers().first().web)
        val words = Words(testFiles.getValue("urdu.txt")); offers().first().let { assertNotNull(words.find(it.title, false)); assertNotNull(words.find(it.sub, false)) }
    }

    @Test fun recordingsHeardLatelyAreOffered() {
        store.finish("clip:a"); today++; store.finish("clip:b"); store.finish("book:x"); today++; store.finish("clip:c"); store.finish("clip:gone")
        fun recent() = Behind.recent(store.finished) { it != "gone" }
        assertEquals(listOf("c", "b", "a"), recent()); store.finish(Behind.key("c")); assertEquals(listOf("b", "a", "c"), recent())
        assertEquals(1, Road.of(5, Tally(content, emptyList(), store)).single { it.step.entry == "P5-06" }.n)
    }

    @Test fun itIsKeptInABackup() {
        store.finish("clip:x"); assertFalse("toAsk" in saved)
        val a = Behind.keep(store, "xa", "t_who", "the \"uncle\"")!!.id; val b = Behind.keep(store, "", note = "ایک بات")!!.id; Behind.told(store, a, "ماموں"); Behind.clear(store, b, true)
        val again = Store(saved, { today }) {}; assertEquals(store.toAsk.toMap(), again.toAsk.toMap())
        again.merge(saved); assertEquals(2, again.toAsk.size, "the same things, once")
        val other = Store(null, { today }) {}; Behind.keep(other, "xz", "t_say"); other.merge(saved); assertEquals(listOf("xz", "", "xa").sorted(), other.toAsk.values.map { it.recording }.sorted()); assertTrue(other.toAsk.all { it.key == it.value.id })
        again.unask(a); assertEquals(setOf(b), again.toAsk.keys.toSet())
    }

    @Test fun whatTheyNoteGoesToNobody() { for (r in listOf(Behind.PAGE, "${Behind.PAGE}:xa", Behind.ASK, "${Behind.ASK}:1")) assertNull(FeedbackNote.targetForRoute(r), r) }

    private fun whole(l: Line) { listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), l.en) }; assertFalse(Regex("[A-Za-z]").containsMatchIn(l.ur + l.hi), l.en) }
}
