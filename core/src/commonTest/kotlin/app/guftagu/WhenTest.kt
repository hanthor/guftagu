package app.guftagu

import kotlinx.datetime.LocalDate
import kotlin.test.*

class WhenTest {
    private val numbers = Numbers.read(testFiles.getValue("numbers.txt"))
    private val art = Art(testFiles.getValue("art.txt"), testFiles.getValue("drawings.txt"))
    /** Thursday, 31 December 2026. */
    private val day = LocalDate(2026, 12, 31).toEpochDays()
    private fun items(id: String, hindi: Boolean = true, today: Long = day, seed: Int = 1) = When.find(id)!!.items(numbers, hindi, today, seed)
    private fun clock(h: Int, m: Int) = When.clock(h * 60 + m, numbers)

    @Test fun clockTimesAreSaidAsPeopleSayThem() {
        for ((at, said) in listOf((1 to 0) to "ek baja hai", (15 to 0) to "teen baje hain", (0 to 0) to "baarah baje hain", (1 to 15) to "sawa baja hai", (2 to 15) to "sawa do baje hain", (1 to 30) to "derh baja hai", (2 to 30) to "dhaai baje hain", (3 to 30) to "saarhe teen baje hain",
            (12 to 30) to "saarhe baarah baje hain", (3 to 45) to "paune chaar baje hain", (12 to 45) to "baarah baj kar paintaalees minute hue hain", (10 to 5) to "das baj kar paanch minute hue hain", (9 to 50) to "das bajne mein das minute hain", (12 to 50) to "ek bajne mein das minute hain", (3 to 1) to "teen baj kar ek minute hua hai", (2 to 59) to "teen bajne mein ek minute hai"))
            assertEquals(said, clock(at.first, at.second).ro)
        assertEquals("half past three", clock(3, 30).en); assertEquals("a quarter to four", clock(15, 45).en); assertEquals("ten minutes to ten", clock(9, 50).en); assertEquals("साढ़े तीन बजे हैं", clock(3, 30).hi); assertEquals("ڈیڑھ بجا ہے", clock(13, 30).ur)
        val all = (0 until 720).map { When.clock(it, numbers) }; assertEquals(720, all.map { it.hi }.toSet().size, "each minute is said in its own way")
        assertEquals("subah ke saat baje hain", When.daytime(7 * 60, numbers).ro); assertEquals("shaam ke saat baje hain", When.daytime(19 * 60, numbers).ro); assertEquals("raat ke baarah baje hain", When.daytime(0, numbers).ro); assertEquals("dopahar ke baarah baje hain", When.daytime(720, numbers).ro)
    }

    @Test fun everyThingHasItsPlaceAndItsWords() = listOf(true, false).forEach { hindi -> When.SETS.forEach { set ->
        val all = set.items(numbers, hindi, day, 5); assertTrue(all.size >= 4, set.id); assertEquals(all.size, all.map { it.picture }.toSet().size, set.id); assertTrue(all.none { ' ' in it.picture })
        assertTrue(set.cover in art.pictures, set.cover)
        val places = When.rows(set.face, day).flatten().map { it.id }.filter { it.isNotEmpty() }; assertEquals(places.size, places.toSet().size)
        all.forEach { i ->
            if (set.face.calendar) assertTrue(i.picture in places, i.picture) else assertTrue(i.picture in art.pictures || When.picture(set, i) != null, i.picture)
            val said = (0..1).map(i::name) + (0..3).map(i::ask) + i.line
            said.forEach { l -> listOf(l.ur, l.hi, l.ro, l.en).forEach { t -> assertTrue(t.isNotBlank() && t.none { it in "@#{}" }, "$t in ${set.id}") } }
        }
        // Nothing is asked for in words that fit another of them too.
        for (way in 0..3) assertEquals(all.size, all.map { it.ask(way).hi }.toSet().size, "${set.id} $way")
    } }

    @Test fun everySetCanBeHeardToTheEnd() = When.SETS.forEach { set -> repeat(5) { seed ->
        val run = PointRun(items(set.id, seed = seed), seed); var n = 0
        while (true) { val s = run.step ?: break; assertTrue(s.board.size <= PointRun.WIDEST); assertTrue(s.item in s.board); run.tap(s.item.picture); assertTrue(++n < 400) }
        assertEquals(run.order.size, run.known.size, set.id)
    } }

    @Test fun halvesAreHeardBesideTheirOwnHours() {
        val run = PointRun(items("halves"), 3); var both = 0
        while (true) { val s = run.step ?: break; if (!s.naming && s.board.size == PointRun.WIDEST) both++; run.tap(s.item.picture) }
        assertTrue(both > 0); assertFalse(items("hours")[0].clashes(items("halves")[0]), "teen baje and saarhe teen baje can stand side by side")
    }

    @Test fun kalIsYesterdayOrTomorrow() {
        val near = items("near").associateBy { it.picture }
        assertEquals("कल बुधवार था।", near.getValue("near:-1").name().hi); assertEquals("कल शुक्रवार होगा।", near.getValue("near:1").name().hi); assertEquals("आज गुरुवार है।", near.getValue("near:0").name().hi)
        assertEquals("kal kaun sa din tha?", near.getValue("near:-1").ask().ro); assertEquals("kal kaun sa din hoga?", near.getValue("near:1").ask().ro); assertEquals("Tomorrow will be Friday.", near.getValue("near:1").name().en)
        // A day that is feminine in Urdu, the day after.
        val friday = items("near", hindi = false, today = day + 1).associateBy { it.picture }
        assertEquals("کل جمعرات تھی۔", friday.getValue("near:-1").name().ur); assertEquals("kal hafta hoga.", friday.getValue("near:1").name().ro)
        // Around the turn of a month and a year.
        val rows = When.rows(Face.AROUND, day); assertEquals(3, rows.size); assertEquals(listOf("28", "29", "30", "31", "1", "2", "3"), rows[1].map { it.label }); assertEquals(3, rows[1].indexOfFirst { it.today })
        // The five days are always there, whatever day it is.
        repeat(7) { d -> assertEquals(5, When.rows(Face.AROUND, day + d).flatten().count { it.id.isNotEmpty() }) }
    }

    @Test fun theMonthIsTheOneItIs() {
        val rows = When.rows(Face.MONTH, day); assertTrue(rows.all { it.size == 7 }); assertEquals("", rows[0][0].id); assertEquals("date_1", rows[0][1].id, "1 December 2026 is a Tuesday"); assertTrue(rows.flatten().single { it.today }.label == "31")
        assertEquals("pehli disambar", items("dates").first().line.ro); assertEquals("1 December", items("dates").first().line.en); assertEquals(9, items("dates").size)
        val february = LocalDate(2027, 2, 10).toEpochDays(); assertEquals(28, When.rows(Face.MONTH, february).flatten().count { it.id.isNotEmpty() }); repeat(30) { s -> assertTrue(items("dates", today = february, seed = s).all { it.picture.substringAfter('_').toInt() <= 28 }) }
        assertEquals("ikattees disambar", When.date(CalendarDay(2026, 12, 31), numbers.mapValues { (n, l) -> if (n == 31) l.copy(ro = "ikattees") else l }).ro)
    }

    @Test fun aSessionOpensWithToday() {
        val o = When.Opening(day, 17 * 60 + 5, "rain", hindi = false); assertEquals(o, When.Opening.of(o.id))
        assertEquals(listOf("Today is Thursday, 31 December.", "It's five minutes past five in the evening.", "Outside, it's raining."), o.facts(numbers).map { it.en })
        assertEquals("آج جمعرات ہے، اکتیس دسمبر۔", o.facts(numbers)[0].ur); assertEquals(2, o.copy(outside = "").facts(numbers).size)
        assertTrue("बाहर बारिश हो रही है।" in o.guide(numbers, false).hi); assertTrue("पूछिए" in o.guide(numbers, false).hi); assertFalse("पूछिए" in o.guide(numbers, true).hi)
        for (bad in listOf("tea", "today", "today:x:5::h", "today:20818:1440::h", "today:20818:5:volcano:h", "today:-4:5::h")) assertNull(When.Opening.of(bad), bad)
        val store = Store(null, { day }) {}; store.update { it.withPhase(1, pinned = true) }; assertFalse(When.opens(store)); store.finish("when:days"); assertTrue(When.opens(store))
        assertTrue(When.opens(Store(null, { day }) {}.apply { update { it.withPhase(2, pinned = true) } }))
    }

    @Test fun theNextSetIsTheFirstNotDone() {
        var today = 100L; val store = Store(null, { today }) {}; assertEquals("parts", When.next(store, today)?.id)
        store.finish("when:parts"); assertEquals("days", When.next(store, today)?.id); When.SETS.forEach { store.finish(it.key) }; assertNull(When.next(store, today)); today = 103; assertEquals("parts", When.next(store, today)?.id)
    }

    @Test fun clocksAreDrawn() = (0 until 1440 step 7).forEach { t -> listOf(true, false).forEach { sky -> val p = ClockFace.of(t, sky); assertTrue(p.svg().startsWith("<svg")); p.shapes.forEach { assertTrue(ArtPath(it.path).box.width >= 0) } } }
}
