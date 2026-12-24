package app.guftagu

import kotlin.test.*

class RoundsTest {
    private val content = Content { testFiles.getValue(it) }
    private val chai = content.prompts.first { it.id == "chai" }
    private fun clip(id: String, place: String, who: String, seconds: Float = 20f, ask: String = chai.asked.first(), roles: List<String> = emptyList(), held: Boolean = false, said: String = "چائے میں ادرک ڈالتے ہیں") =
        Clip(id, 1, "Cooking", place, who, seconds, roles, listOf(Segment(0f, seconds, -1, Line(said, "चाय में अदरक डालते हैं", "", ""))), emptyList(), emptyList(), ask = Line(ask, "", "", ""), held = held)

    @Test fun everyQuestionIsWhole() {
        assertTrue(content.prompts.size > 50); assertEquals(content.prompts.size, content.prompts.map { it.id }.toSet().size)
        val asked = content.prompts.flatMap { it.asked }; assertEquals(asked.size, asked.toSet().size, "one question can't belong to two")
        content.prompts.forEach { p -> for (f in listOf(true, false)) p.line.forSpeaker(f).run { listOf(ur, hi, ro, en).forEach { assertTrue(it.isNotBlank() && it.none { c -> c in "{}/|" }, p.id) } }; assertTrue(p.asked.all { it.length > 10 }, p.id) }
    }

    @Test fun onlyPeopleWhoAreSurelyDifferent() {
        val three = listOf(clip("a", "Lucknow", "Woman, 18-30"), clip("b", "Lucknow", "Man, 30-45"), clip("c", "Agra", "Woman, 18-30"))
        val aim = Aim(20f); fun rounds(l: List<Clip>) = Rounds.all(content, l, aim)
        assertEquals(setOf("a", "b", "c"), rounds(three + clip("d", "Lucknow", "Woman, 18-30", 24f)).single().clips.map { it.id }.toSet())
        assertTrue(rounds(three.take(2) + clip("d", "Lucknow", "Woman, 18-30")).isEmpty()); assertTrue(rounds(three.take(2) + clip("e", "Mau", "Man, 18-30", held = true)).isEmpty())
        assertTrue(rounds(three.take(2) + clip("e", "Mau", "Man, 18-30", 200f)).isEmpty(), "too long for them"); assertTrue(rounds(three.take(2) + clip("e", "Mau", "Two people", roles = listOf("A", "B"))).isEmpty())
        assertEquals(Rounds.MOST, rounds(three + (1..9).map { clip("m$it", "Town $it", "Man, 18-30") }).single().clips.size)
    }

    @Test fun sharedWords() {
        val common = (List(400) { "x$it" } + listOf("ادرک", "ڈالتے")).mapIndexed { i, w -> w to i }.toMap()
        val r = Round(chai, listOf(clip("a", "Lucknow", "Woman, 18-30"), clip("b", "Agra", "Man, 18-30"), clip("c", "Mau", "Man, 18-30", said = "ادرک اچھی ہے")))
        assertEquals(listOf("ادرک", "ڈالتے"), r.shared(common).map { it.ur }); assertEquals("अदरक", r.shared(common)[0].hi); assertEquals(1, r.shared(common, 1).size)
    }

    @Test fun everyOtherDayAndNotTheSameAgain() {
        var day = 20000L; val s = Store(null, { day }) {}
        fun round(id: String, tag: String) = Round(content.prompts.first { it.id == id }, List(3) { clip("$id$it", "T$it", "Man").copy(tags = setOf(tag)) })
        val all = listOf(round("chai", "food"), round("happy", "people")); assertNull(Rounds.today(all, s), "the first day is full enough")
        s.finish("clip:x"); assertNull(Rounds.today(all, s)); day++
        assertEquals("chai", Rounds.today(all, s)!!.prompt.id); s.update { it.copy(interests = setOf("Food")) }; assertEquals("chai", Rounds.today(all.reversed(), s)!!.prompt.id, "what they like first")
        s.finish("round:chai"); assertEquals("chai", Rounds.today(all, s)!!.prompt.id); day++; assertNull(Rounds.today(all, s)); day++
        assertEquals("happy", Rounds.today(all, s)!!.prompt.id); s.finish("round:happy"); day += 3; assertNull(Rounds.today(all, s)); day += Rounds.REST; assertNotNull(Rounds.today(all, s))
    }
}
