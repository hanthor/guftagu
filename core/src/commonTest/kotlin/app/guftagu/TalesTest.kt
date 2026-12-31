package app.guftagu

import kotlin.test.*

class TalesTest {
    private val content = Content { testFiles.getValue(it) }
    private val stories = mutableListOf<PrivateStory>()
    private fun story(id: String) = PrivateStory(id, "Bus", "Dadi", StorySource.NURTURER, "/tmp/a.m4a", seconds = 30f, segments = emptyList()).also { stories += it }
    private fun Store.new(kind: TaleKind, text: String = "x", at: Long = 1L) = Tales.new(kind, text, "", at, tales.values)!!.also(::tale).id
    private fun Store.next(id: String) = Tales.next(tales.getValue(id), stories)
    /** Goes through the whole of the part it is at. */
    private fun Store.through(id: String, note: String = "", day: Long = 1L) { val st = story("private_$id-${tales.getValue(id).parts.size}").id; part(id) { TalePart(true, note, st, true, day) } }

    @Test fun thereAreFiveThingsToTell() {
        assertEquals(5, TaleKind.entries.count { !it.stretch }); assertEquals(listOf(TaleKind.PARTS, TaleKind.NEWS), TaleKind.entries.filter { it.more && !it.stretch })
        val s = Store(null, { 1L }) {}
        assertEquals(TaleKind.entries.size, TaleKind.entries.map { s.new(it) }.distinct().size, "begun in one moment, and still apart")
        assertNull(Tales.new(TaleKind.LIFE, "  ", "", 1L, emptyList()))
        for (k in TaleKind.entries) for ((id, line) in Tales.ideas(k)) {
            val t = Tales.new(k, "", id, 1L, emptyList())!!; assertEquals(line, Tales.title(t, content)); assertTrue(Tales.prompt(t, content)!!.line.ur.startsWith(line.ur))
        }
        assertEquals(TaleKind.entries.size, TaleKind.entries.map { Tales.ask(it, 0) }.distinct().size)
        assertNull(FeedbackNote.targetForRoute("${Tales.ONE}:1")); assertNull(FeedbackNote.targetForRoute(Tales.PAGE)); assertNull(FeedbackNote.targetForRoute(Tales.STRETCH_PAGE))
    }

    @Test fun eachEndsWithTheHelpersOwnTelling() {
        val s = Store(null, { 1L }) {}
        for (k in TaleKind.entries) {
            val id = s.new(k); assertEquals(TaleStep.TELL, s.next(id))
            s.part(id) { it.copy(told = true) }; assertEquals(TaleStep.RECORD, s.next(id)); assertFalse(Tales.goesOn(s.tales.getValue(id), stories), "not before the helper has told it"); assertFalse(Tales.done(s.tales.getValue(id), stories))
            s.part(id) { it.copy(story = "private_$id") }; assertEquals(TaleStep.RECORD, s.next(id), "it isn't there"); story("private_$id"); assertEquals(TaleStep.CLEAR, s.next(id))
            s.part(id) { it.copy(clear = true) }; assertNull(s.next(id)); assertEquals(!k.more, Tales.done(s.tales.getValue(id), stories))
        }
    }

    @Test fun aLongStoryRemembersWhereItHadGotTo() {
        var saved = ""; val a = Store(null, { 1L }) { saved = it }; val id = a.new(TaleKind.PARTS, "Umrao")
        assertEquals("", a.tales.getValue(id).stopped); assertNull(Tales.before(a.tales.getValue(id), stories))
        a.through(id, "she leaves home"); a.tale(Tales.goOn(a.tales.getValue(id)))
        val b = Store(saved, { 9L }) {}; val t = b.tales.getValue(id); assertEquals(a.tales.toMap(), b.tales.toMap())
        assertEquals(2, t.parts.size); assertEquals("she leaves home", t.stopped); assertEquals("private_$id-1", Tales.before(t, stories)!!.id); assertEquals(TaleStep.TELL, b.next(id))
        assertNotEquals(Tales.prompt(t, content, 0)!!.line, Tales.prompt(t, content)!!.line)
        b.through(id); assertEquals("she leaves home", b.tales.getValue(id).stopped, "the last that was put down")
        b.tale(b.tales.getValue(id).copy(over = true)); assertTrue(Tales.done(b.tales.getValue(id), stories))
        // The copy that got further wins, whichever way round.
        var later = ""; Store(saved, { 9L }) { later = it }.apply { through(id); }; val c = Store(saved, { 9L }) {}; c.merge(later); assertTrue(c.tales.getValue(id).part.clear); c.merge(saved); assertTrue(c.tales.getValue(id).part.clear)
        b.untale(id); assertTrue(b.tales.isEmpty())
    }

    @Test fun whatIsHalfDoneComesFirst() {
        val s = Store(null, { 1L }) {}
        val long = s.new(TaleKind.PARTS, at = 1); val news = s.new(TaleKind.NEWS, at = 2); val life = s.new(TaleKind.LIFE, at = 3); val done = s.new(TaleKind.WEEKEND, at = 4)
        s.through(long, day = 5); s.through(news, day = 7); s.through(done, day = 9); s.part(life) { it.copy(told = true, day = 2) }
        assertEquals(listOf(life, news, long), Tales.open(s.tales.values, stories).map { it.id })
    }

    @Test fun aStoryFromTheAppIsToldBackOnce() {
        val s = Store(null, { 4L }) {}; val first = content.allStories[0]
        assertTrue(Tales.heard(content, s).isEmpty()); s.finish("story:${first.id}")
        val (about, st) = Tales.heard(content, s).single(); assertEquals(first, st)
        val t = Tales.new(TaleKind.BACK, "", about, 1L, emptyList())!!; s.tale(t)
        assertEquals(first.title, Tales.title(t, content)!!.en); assertTrue(Tales.heard(content, s).isEmpty()); assertEquals(Tales.ask(TaleKind.BACK, 0), Tales.prompt(t, content)!!.line)
        assertNull(Tales.title(t.copy(about = "story:gone"), content)); assertNull(Tales.prompt(t.copy(about = "story:gone"), content))
    }

    @Test fun aRecordingOfOneselfBelongsToItsPart() {
        val s = Store(null, { 1L }) {}; val id = s.new(TaleKind.PARTS, "Umrao"); s.through(id); s.tale(Tales.goOn(s.tales.getValue(id))); val t = s.tales.getValue(id)
        s.tell(Telling(1, 1L, 60f, round = Tales.round(t, 0))); s.tell(Telling(2, 1L, 60f, round = Tales.round(t)))
        assertEquals(1, Tales.mine(t, 0, s.told.values)!!.id); assertEquals(2, Tales.mine(t, 1, s.told.values)!!.id)
        assertEquals(Tales.prompt(t, content), Tales.asked(Tales.round(t), s, content)); assertNull(Tales.asked("tale-9-0", s, content)); assertNull(Tales.asked("tale-", s, content)); assertNull(Tales.asked("event-x", s, content))
        assertEquals(TaleStep.TELL, s.next(id), "they may record themselves and still have more to say")
    }
}
