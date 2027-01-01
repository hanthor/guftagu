package app.guftagu

import kotlin.test.*

class SnagsTest {
    private val content = Content { testFiles.getValue(it) }
    private var day = 100L
    private fun store(json: String? = null, spectrum: Int = 2, phase: Int = 2) = Store(json, { day }) {}.also { s -> if (json == null) s.update { it.withSpectrum(spectrum).withPhase(phase, pinned = true).copy(welcomed = true) } }
    private val dental = content.phonemes.first { it.id == "retro_dental" }
    private val airy = content.phonemes.first { it.id == "voiceless_asp" }
    private val where = content.structuredInput.first { it.id == "to_from_spatial" }
    private val can = content.structuredInput.first { it.id == "can_cannot" }
    private fun SnagRun.right() { pick(step!!.answer); goOn() }
    private fun SnagRun.wrong() { pick(1 - minOf(step!!.answer, 1)); goOn() }

    @Test fun whatIsMissedComesBackUntilItWasRightOnThreeDays() {
        val s = store(); val key = dental.key(dental.pairs[2])
        s.snag(key, true); assertTrue(s.snags.isEmpty(), "what was never missed isn't kept")
        s.snag(key, false); assertEquals(Snag(1, 0, 100), s.snags[key]); assertEquals(0, Snags.due(s))
        s.snag(key, true); assertEquals(Snag(1, 0, 100), s.snags[key], "right a moment later says little")
        day = 101; assertEquals(1, Snags.due(s)); s.snag(key, true); day = 103; assertEquals(0, Snags.due(s)); s.snag(key, true); assertEquals(1, s.snags.getValue(key).right)
        day = 104; s.snag(key, true); assertEquals(2, s.snags.getValue(key).right)
        day = 105; s.snag(key, false); assertEquals(Snag(2, 0, 105), s.snags[key], "missed again, it begins again")
        day = 106; s.snag(key, true); day = 109; s.snag(key, true); day = 115; assertEquals(0, Snags.due(s)); day = 116; s.snag(key, true); assertTrue(s.snags.isEmpty(), "and then it's settled")
    }

    @Test fun everySoundSentenceAndContrastHasANameOfItsOwn() {
        val keys = content.phonemes.flatMap { p -> p.pairs.map(p::key) } + content.structuredInput.flatMap { s -> s.items.map(s::key) } + Frames.ALL.flatMap { f -> f.contrasts.indices.map { Snags.form(f.id, it) } }
        assertEquals(keys.size, keys.distinct().size); assertTrue(keys.size > 290)
        assertTrue(dental.session(3).all { it.key == dental.key(it.pair) }); assertTrue(where.session(3).all { r -> where.items.any { where.key(it) == r.key && it.line == r.promptLine } })
    }

    @Test fun aGameBeginsWithWhatWasMissedInIt() {
        val s = store(); val hard = dental.pairs.takeLast(2); hard.forEach { s.snag(dental.key(it), false) }; s.snag(dental.key(hard[1]), false)
        val first = Snags.first(s, dental); assertEquals(listOf(hard[1], hard[0]).map(dental::key), first)
        for (seed in 1..20) for (ear in listOf(false, true)) { val steps = dental.session(seed, ear, first); assertEquals(12, steps.size)
            steps.chunked(4).forEach { part -> assertTrue(hard.all { h -> part.any { it.pair == h } }, "$seed"); assertEquals(4, part.map { it.pair }.distinct().size) } }
        assertEquals(dental.session(7), dental.session(7, first = emptyList()))
    }

    @Test fun sentencesMissedInOtherSetsAreMixedIn() {
        val s = store(); where.items.take(3).forEach { s.snag(where.key(it), false) }; s.snag(where.key(where.items[2]), false); s.snag(can.key(can.items[0]), false)
        assertTrue(Snags.back(content, s, can).isEmpty(), "not on the same day"); day++
        val back = Snags.back(content, s, can); assertEquals(2, back.size); assertEquals(where.key(where.items[2]), back[0]); assertTrue(back.none { it.startsWith("si:can_cannot") })
        val rounds = can.session(5, back, content.structuredInput); assertEquals(can.items.size + 2, rounds.size); assertEquals(can.session(5).map { it.key }, rounds.map { it.key } - back.toSet())
        rounds.filter { it.key in back }.forEach { r -> assertEquals(SiCategory.SPATIAL, r.category); assertEquals(r.targetTileId, r.choices[r.answerIndex]) }; assertFalse(rounds.first().key in back)
    }

    @Test fun theGameTakesTheWorstOfAllAndSomethingThatGoesWithIt() {
        val s = store(); repeat(2) { dental.pairs.take(4).forEach { s.snag(dental.key(it), false) } }; where.items.take(3).forEach { s.snag(where.key(it), false) }; s.snag(Snags.form("ne", 0), false); repeat(4) { s.snag(Snags.form("if", 1), false) }
        airy.pairs.take(3).forEach { s.snag(airy.key(it), false) }; day++
        val keys = Snags.order(content, s, 4); assertEquals(Snags.SITTING, keys.size); assertEquals(keys.size, keys.distinct().size)
        assertTrue(Snags.form("if", 1) in keys && dental.pairs.take(4).all { dental.key(it) in keys }, "$keys"); assertFalse(Snags.form("ne", 0) in keys, "the ones missed least wait")
        val new = keys.filter { it !in s.snags }; assertEquals(3, new.size); assertTrue(new.any { it.startsWith("phonemes:retro_dental:") })
        keys.take(3).map { it.substringBeforeLast(':') }.let { assertEquals(3, it.distinct().size, "they take turns") }
        val run = Snags.run(content, s, keys, 9); val kinds = mutableSetOf<String>(); while (run.step != null) { kinds += run.step!!::class.simpleName!!; run.right() }; assertEquals(12, run.right.size); assertEquals(3, kinds.size); assertEquals(1f, run.progress)
    }

    @Test fun whatIsNotDueWaitsOnceEnoughIs() {
        val s = store(); dental.pairs.take(3).forEach { s.snag(dental.key(it), false) }; day++; where.items.take(3).forEach { s.snag(where.key(it), false) }
        assertEquals(3, Snags.due(s)); assertTrue(Snags.order(content, s, 1).none { it.startsWith("si:") })
        day--; assertTrue(Snags.order(content, s, 1).any { it.startsWith("si:") }, "with little due, all of it can be practised"); assertTrue(Snags.order(content, store(), 1).isEmpty())
    }

    @Test fun someoneOnlyHearsWhatSuitsHowTheySpeak() {
        val s = store(); val deep = content.phonemes.first { it.id == "urdu_sounds" }; deep.pairs.take(3).forEach { s.snag(deep.key(it), false) }; dental.pairs.take(3).forEach { s.snag(dental.key(it), false) }; day++
        assertTrue(Snags.order(content, s, 1).any { it.startsWith("phonemes:urdu") }); s.update { it.withSpectrum(0) }; val keys = Snags.order(content, s, 1); assertTrue(keys.isNotEmpty() && keys.none { it.startsWith("phonemes:urdu") })
    }

    @Test fun whatIsMissedInTheGameComesAgainALittleLaterAndNoMoreThanTwice() {
        val s = store(); (dental.pairs.take(4).map(dental::key) + where.items.take(4).map(where::key)).forEach { s.snag(it, false) }; day++
        val keys = Snags.order(content, s, 2); val run = Snags.run(content, s, keys, 2); val key = run.step!!.key; val asked = mutableListOf<String>()
        run.pick(run.step!!.answer.let { if (it == 0) 1 else 0 }); assertTrue(run.fresh); val p = run.picked; run.pick(run.step!!.answer); assertEquals(p, run.picked, "only the first tap counts"); run.goOn()
        while (run.step != null) { asked += run.step!!.key; if (run.step!!.key == key) run.wrong() else run.right() }
        assertEquals(2, asked.count { it == key }); assertEquals(3, asked.indexOf(key)); assertEquals(listOf(key), run.missed.map { it.key }); assertEquals(keys.size - 1, run.right.size)
    }

    @Test fun theSameMovesGiveTheSameGame() {
        val s = store(); (dental.pairs.take(4).map(dental::key) + where.items.take(4).map(where::key)).forEach { s.snag(it, false) }; day++
        val keys = Snags.order(content, s, 2); val a = Snags.run(content, s, keys, 5); val moves = mutableListOf<String>()
        repeat(5) { a.pick(0); a.goOn(); moves += listOf("0", SnagRun.ON) }; a.pick(1); moves += "1"
        val b = Snags.run(content, s, keys, 5, moves.joinToString(" ")); assertEquals(a.step!!.key, b.step!!.key); assertEquals(a.step!!.answer, b.step!!.answer); assertEquals(1, b.picked); assertEquals(a.missed.map { it.key }, b.missed.map { it.key })
        s.snags.clear(); assertEquals(a.step!!.key, Snags.run(content, s, keys, 5, moves.joinToString(" ")).step!!.key, "what settles on the way stays in the game")
    }

    @Test fun everyQuestionHasItsAnswer() {
        val s = store(); (content.phonemes.flatMap { p -> p.pairs.map(p::key) } + content.structuredInput.flatMap { x -> x.items.map(x::key) } + Frames.ALL.flatMap { f -> f.contrasts.indices.map { Snags.form(f.id, it) } }).forEach { s.snag(it, false) }
        for (ear in listOf(false, true)) { s.update { it.copy(noReading = ear) }; val run = Snags.run(content, s, s.snags.keys.toList(), 11); var n = 0
            while (run.step != null) { n++; when (val x = run.step!!) {
                is SnagStep.Sound -> { val a = x.ask; if (a.kind == PhonemeKind.SAME_DIFF) assertEquals(a.first == a.second, x.answer == 0) else { assertEquals(a.first, if (x.answer == 0) a.pair.a else a.pair.b); assertEquals(if (ear) PhonemeKind.SORT else PhonemeKind.PICK, a.kind) } }
                is SnagStep.Scene -> assertEquals(x.round.targetTileId, x.round.choices[x.answer])
                is SnagStep.Meaning -> assertEquals(x.item.rightOption, x.options[x.answer])
            }; run.right() }; assertEquals(run.size, n); assertTrue(n > 250) }
    }

    @Test fun itIsKeptInTheBackupAndMergedFromAnotherDevice() {
        val s = store(); val a = dental.key(dental.pairs[0]); val b = where.key(where.items[0]); s.snag(a, false); s.snag(b, false); val old = s.export(); assertEquals(s.snags.toMap(), store(old).snags.toMap())
        val other = store(old); day++; other.snag(a, true); other.snag(Snags.form("ne", 1), false); s.merge(other.export()); assertEquals(Snag(1, 1, 101), s.snags[a]); assertEquals(Snag(1, 0, 100), s.snags[b]); assertEquals(3, s.snags.size)
        assertFalse("snags" in store().export(), "nothing is written for someone who missed nothing")
    }

    @Test fun todayOffersTheGameAtAnyLevelOnceEnoughIsDue() {
        for (phase in listOf(1, 2, 4)) { day = 100; val s = store(phase = phase)
            fun offered(days: Int) = (1..days).any { val a = Guide.today(content, emptyList(), s); s.offer(a); val k = a.items.any { it.kind == Act.SNAGS }; a.items.forEach { s.finish(it.key) }; s.addTime(600); day++; k }
            assertFalse(offered(3), "$phase"); dental.pairs.take(Snags.FEWEST).forEach { s.snag(dental.key(it), false) }; day++; assertTrue(offered(8), "$phase") }
    }

    @Test fun whenAllAreDoneTheMostTroublesomePackIsOfferedFirst() {
        val s = store(phase = 1); content.phonemes.forEach { s.finish("phonemes:${it.id}") }; repeat(2) { s.snag(airy.key(airy.pairs[0]), false) }; day += 5
        val got = (0..9).firstNotNullOfOrNull { val a = Guide.today(content, emptyList(), s); s.offer(a); a.items.filter { it.kind != Act.PHONEMES }.forEach { s.finish(it.key) }; s.addTime(600); day++; a.items.find { it.kind == Act.PHONEMES } }
        assertEquals("phonemes:voiceless_asp", got?.key)
    }
}
