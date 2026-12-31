package app.guftagu

import kotlin.test.*

class FilmsTest {
    private fun Film.lines() = listOfNotNull(title, by, about, care, place) + scenes.flatMap { listOf(it.title, it.look, it.hear, it.why) } + whole
    private val questions = Films.all.flatMap { f -> f.whole + f.scenes.flatMap { listOf(it.look, it.hear, it.why) } }

    @Test fun thereAreFilmsAndSerialsInBothLanguages() {
        assertTrue(Films.all.size >= 10); assertEquals(Films.all.size, Films.all.map { it.id }.toSet().size)
        assertTrue(Films.all.count { it.urdu } >= 5 && Films.all.count { !it.urdu } >= 5)
        FilmKind.entries.forEach { k -> assertTrue(Films.all.any { it.kind == k }, k.name) }
        for (f in Films.all) { assertTrue(f.scenes.size >= 3, f.id); assertTrue(f.whole.size >= 2, f.id); assertTrue(f.year in 1930..2026, f.id); assertTrue(f.url.startsWith("https://") && ' ' !in f.url, f.id); assertTrue(Regex("[a-z_]+").matches(f.id)) }
    }

    @Test fun everyLineIsWholeInEachScript() {
        for (l in Films.all.flatMap { it.lines() } + FilmStep.entries.flatMap { Films.say(it) }) {
            listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), l.en); assertFalse(Regex("[{}]").containsMatchIn(it), l.en) }
            assertFalse(Regex("[A-Za-z\\u0900-\\u097F]").containsMatchIn(l.ur), l.en); assertFalse(Regex("[A-Za-z\\u0600-\\u06FF]").containsMatchIn(l.hi), l.en); assertTrue(l.ro.all { it.code < 128 }, l.en)
        }
        for (l in questions + Films.all.map { it.about } + Films.all.mapNotNull { it.care } + FilmStep.entries.flatMap { Films.say(it) }) assertTrue(l.ur.last() in "۔؟" && l.hi.last() in "।?" && l.ro.last() in ".?" && l.en.last() in ".?", l.en)
        assertEquals(questions.size, questions.map { it.en }.toSet().size, "no question twice")
    }

    @Test fun everyStepHasSomethingToSayAndSceneToAskAbout() {
        for (step in FilmStep.entries) assertTrue(Films.say(step).size >= 2, step.name)
        for (f in Films.all) for (s in f.scenes) assertEquals(listOf(FilmStep.CLEAR), FilmStep.entries.filter { s.ask(it) == null })
    }

    @Test fun onlyTheNextSceneIsNamed() {
        val f = Films.find("piku")!!
        assertEquals(listOf(true, false, false, false), f.scenes.indices.map { f.named(it, emptySet()) })
        val some = setOf(f.key(0), f.key(2)); assertEquals(1, f.next(some)); assertEquals(listOf(true, true, true, false), f.scenes.indices.map { f.named(it, some) })
        assertNull(f.next(f.scenes.indices.map { f.key(it) }.toSet())); assertNull(Films.find("nothing"))
    }

    @Test fun theirOwnSideComesFirst() {
        assertEquals(listOf("In Hindi", "In Urdu"), Films.shelves(Settings(spectrum = 0)).map { it.first }); assertEquals("In Urdu", Films.shelves(Settings(spectrum = 4)).first().first)
        assertEquals("Episodes in the first season: %d" to 5, Films.find("gullak")!!.length); assertNull(Films.find("tanhaiyaan")!!.length)
    }
}
