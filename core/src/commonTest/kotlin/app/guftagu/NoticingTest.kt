package app.guftagu

import kotlin.test.*

class NoticingTest {
    private var day = 100L
    private var saved = ""
    private val store = Store(null, { day }) {}.apply { update { it.copy(welcomed = true, level = 4) } }
    private val sights = Sights { saved = it }
    private fun seen(place: String = "A tea stall") = sights.begin(place, day)!!.id.also { sights.note(it, NoteSort.SEEN, "A man poured tea from high up") }
    private val due get() = Noticing.due(sights.all, day).map { it.id }
    private fun explained(id: Int, who: String, story: String = "") = Noticing.explained(id, who, story, sights, store)

    @Test fun notesOfEverySortAreKeptAndReadBack() {
        assertNull(sights.begin("  ", day)); val id = seen(" A tea stall "); val photo = Shared.name("aaaaaa")
        val drawn = SketchData.encode(SketchData(strokes = listOf(SketchStroke(points = listOf(SketchPoint(.1f, .2f), SketchPoint(.3f, .4f))))))
        assertEquals(2, sights.next(id)); assertNotNull(sights.note(id, NoteSort.VOICE, Noticing.sound(id, 2), 4f)); assertNotNull(sights.note(id, NoteSort.DRAWING, drawn)); assertNotNull(sights.note(id, NoteSort.PHOTO, photo)); assertNotNull(sights.note(id, NoteSort.WONDER, " Why so high? "))
        assertNull(sights.note(id, NoteSort.SEEN, " ")); assertNull(sights.note(id, NoteSort.PHOTO, "../secret")); assertNull(sights.note(99, NoteSort.SEEN, "x"))
        val s = sights.of(id)!!; assertEquals("A tea stall", s.place); assertEquals("Why so high?", s.of(NoteSort.WONDER).single().what); assertEquals(1, SketchData.decode(s.of(NoteSort.DRAWING).single().what)!!.strokes.size)
        explained(id, "Nida", "private_1"); sights.compare(id, "Both said it cools the tea"); assertEquals(sights.all, Sights(saved).all)
        assertEquals(setOf("noticing/1-2"), sights.sounds()); assertEquals(setOf("private_1"), sights.stories())
        for (x in listOf("tea stall", "poured", "Nida", "mine/", "private_1")) assertFalse(x in store.export(), "$x is in no backup")
        sights.drop(id, 2); assertTrue(sights.sounds().isEmpty()); assertEquals(6, sights.next(id), "a number isn't used again while later ones are there"); assertEquals(photo, sights.forget(id)!!.of(NoteSort.PHOTO).single().what); assertEquals("[]", saved)
    }

    @Test fun whatCannotBeReadIsLeftOut() {
        assertTrue(Sights("nonsense").all.isEmpty())
        assertEquals(listOf("a"), Sights("""[{"id":1,"day":2,"place":"x","notes":[{"n":1,"sort":"seen","what":"a"},{"n":2,"sort":"smell","what":"b"},{"n":3,"sort":"photo","what":"../c"}]}]""").all.single().notes.map { it.what })
    }

    @Test fun thereIsRoomForSoMany() {
        val id = sights.begin("x", day)!!.id; repeat(20) { sights.note(id, NoteSort.PHOTO, Shared.name("photo$it" + "aaaaaa")) }
        assertEquals(Shared.PHOTOS, sights.of(id)!!.notes.size); assertEquals(0, Noticing.room(sights.of(id)!!, NoteSort.PHOTO)); assertNotNull(sights.note(id, NoteSort.SEEN, "still"))
    }

    @Test fun aSecondAndAThirdPersonAreRemindedOf() {
        val id = seen(); fun next() = Noticing.next(sights.of(id)!!)
        assertEquals("Tell someone what you saw", next()); assertTrue(due.isEmpty(), "not on the same day"); day++; assertEquals(listOf(id), due)
        assertFalse(explained(id, " ")); assertTrue(explained(id, "Nida")); assertEquals("Ask a second person too", next()); assertTrue(due.isEmpty()); day += 2; assertEquals(id, Noticing.today(sights.all, store)?.id)
        explained(id, "nida"); assertEquals("Ask a second person too", next(), "the same person counts once"); day += 2; explained(id, "Ravi"); assertEquals("Ask a third person too", next())
        day += 2; store.pass(Noticing.PAGE); assertNull(Noticing.today(sights.all, store), "left for today"); day++; assertNotNull(Noticing.today(sights.all, store))
        store.update { it.copy(listenOnly = true) }; assertNull(Noticing.today(sights.all, store)); store.update { it.copy(listenOnly = false) }
        explained(id, "Salma"); assertNull(next()); day += 5; assertTrue(due.isEmpty(), "three have been asked"); sights.unexplained(id, 3); assertEquals(listOf(id), due)
        day += 60; assertTrue(due.isEmpty(), "after so long it's let go"); assertEquals(4, store.days.values.count { Noticing.PAGE in it.done })
    }

    @Test fun wonderingAloneIsNothingToDescribe() { val id = sights.begin("x", day)!!.id; sights.note(id, NoteSort.WONDER, "Why?"); assertFalse(sights.of(id)!!.seen); day++; assertTrue(due.isEmpty()); assertNull(Noticing.next(sights.of(id)!!)) }

    @Test fun peopleNotAskedAboutThisYet() {
        val a = seen(); val b = seen("B"); val people = People(); listOf("Nida", "Amina").forEach { people.keep(Met(0, 1, it)) }; explained(a, "Ravi"); explained(b, "nida")
        assertEquals(setOf("Ravi", "Amina"), Noticing.others(sights.of(b)!!, sights, people).toSet())
    }

    @Test fun thereIsSomethingToSayAtEveryStep() {
        for (l in listOf(Noticing.places, Noticing.watch, Noticing.describe, Noticing.more)) { assertTrue(l.size >= 5); assertEquals(l.size, l.map { it.en }.toSet().size); l.forEach { assertTrue(it.ur.isNotBlank() && it.hi.isNotBlank() && it.ro.isNotBlank()) } }
        for (l in Noticing.describe) assertFalse(Regex("because|why|probably|must be").containsMatchIn(l.en.lowercase()), l.en)
    }
}
