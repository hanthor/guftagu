package app.guftagu

import kotlin.random.Random
import kotlin.test.*

class MarketTest {
    private val content = Content { testFiles.getValue(it) }
    private val market = Market(content.numbers)
    private fun store() = Store(null, { 100L }) {}
    private val runs = TradeKind.entries.flatMap { k -> (0 until 60).map { k to it } }

    @Test fun stallsHaveDrawingsAndPricesThatCanBeSaid() {
        assertEquals(3, market.stalls.size); val art = content.art.pictures
        Money.PIECES.forEach { assertTrue(Money.picture(it) in art, "$it") }
        for (s in market.stalls) { assertTrue(s.picture in art, s.id); assertTrue(s.goods.size > Market.SHOWN, s.id)
            for (g in s.goods) { assertTrue(g.picture in art, g.picture); assertTrue(g.low % g.step == 0 && g.high % g.step == 0 && g.low / g.step >= 4 && g.high < 1000, g.picture) } }
    }

    @Test fun everyLineIsWholeInEachScript() {
        val lines = listOf("want", "ask", "offer", "agree", "settle", "pay", "short", "price", "counter", "accept", "back", "sorry").flatMap { w -> market.stalls.flatMap { it.goods }.flatMap { g -> (0 until market.ways(w)).map { market.line(w, g, 350, it) } } } +
            AtTable.entries.map(market::table) + (market.buyer + market.seller).map { market.sum(it, 200) } + market.stalls.map { it.name } + (5..995 step 5).map(market::number)
        for (l in lines) { listOf(l.ur, l.hi, l.ro, l.en).forEach { assertTrue(it.isNotBlank(), l.en); assertFalse(Regex("[@*#/\\[\\]{}]").containsMatchIn(it), it) }
            assertFalse(Regex("[A-Za-z\\u0900-\\u097F]").containsMatchIn(l.ur), l.ur); assertFalse(Regex("[A-Za-z\\u0600-\\u06FF]").containsMatchIn(l.hi), l.hi); assertTrue(l.ro.all { it.code < 128 }, l.ro) }
        assertEquals("saarhe teen sau", market.number(350).ro); assertEquals("dhaai sau", market.number(250).ro); assertEquals("ek sau bees", market.number(120).ro); assertEquals("chaar sau", market.number(400).ro)
        fun ask(p: String) = market.line("ask", market.stalls.flatMap { it.goods }.first { it.picture == p }).ro
        assertEquals("kurta kitne ka hai?", ask("kurta")); assertEquals("topi kitne ki hai?", ask("hat")); assertEquals("ek kilo aam kitne ke hain?", ask("mango"))
    }

    /** Plays [run] to its end without a mistake, and gives every moment of it. */
    private fun play(run: MarketRun): List<Beat> = buildList<Beat> { while (true) { val b = run.beat ?: break; add(b); assertTrue(size < 60)
        when (b.ask) {
            TradeAsk.PAY -> { pay(b).forEach(run::money); assertTrue(run.hand()) }
            TradeAsk.GIVE -> { Money.of(b.due).forEach(run::money); assertTrue(run.hand()) }
            TradeAsk.SAY, TradeAsk.HEAR -> run.goOn()
            else -> assertTrue(run.answer(b.answer))
        } } }
    private fun pay(b: Beat): List<Int> { val down = mutableListOf<Int>(); b.money.indices.forEach { if (down.sumOf { i -> b.money[i] } < b.price) down += it }
        for (i in down.toList()) if (down.sumOf { b.money[it] } - b.money[i] >= b.price) down -= i
        return down }

    @Test fun aVisitCanAlwaysBePlayedToItsEnd() {
        for ((k, seed) in runs) { val run = MarketRun(market, k, seed); val beats = play(run); val name = "$k $seed"
            assertEquals(run.total, run.right, name); assertEquals(1f, run.progress); assertEquals(MarketRun.DEALS, beats.map { it.good }.distinct().size, name)
            assertEquals(k.aloud, beats.any { it.ask == TradeAsk.SAY }, name)
            for (b in beats) {
                if (b.prices.isNotEmpty()) { assertEquals(4, b.prices.distinct().size, name); assertTrue(b.answer in b.prices && b.prices.all { it > 0 }, name); assertEquals(b.prices.sorted(), b.prices)
                    // Only the price that was said last is right, and it is said.
                    assertTrue(b.said.any { market.number(b.answer).hi in it.hi } || b.ask == TradeAsk.LAST, name) }
                if (b.ask == TradeAsk.THING) { assertTrue(b.good === b.things[b.answer]); assertTrue(b.good.name.hi in b.said.single().hi) }
                if (b.ask == TradeAsk.COUNT) assertEquals(b.answer == 1, b.money.sum() == b.due, name)
                if (b.ask == TradeAsk.GIVE) { assertEquals(b.money.sum() - b.price, b.due); assertTrue(b.due > 0, name) }
                if (b.ask == TradeAsk.PAY) assertTrue(b.money.sum() >= b.price, name)
                assertEquals(b.ask == TradeAsk.SAY, b.cue != null)
            } }
    }

    @Test fun thereIsChangeToCountAndSometimesTooLittle() {
        val counts = (0 until 60).flatMap { play(MarketRun(market, TradeKind.BUY_EAR, it)) }.filter { it.ask == TradeAsk.COUNT }
        assertTrue(counts.size > 150); assertTrue(counts.count { it.answer == 0 } in 20..80); assertTrue(counts.filter { it.answer == 0 }.all { it.money.sum() < it.due })
    }

    @Test fun bothSidesAreHeardFirstAndThenSaid() {
        val s = store(); assertEquals(TradeKind.BUY_EAR, TradeKind.next(s)); val order = mutableListOf<TradeKind>()
        repeat(4) { val k = TradeKind.next(s); order += k; MarketRun(market, k, it).also { r -> play(r); r.keep(s, content.common, 100) } }
        assertEquals<List<TradeKind>>(TradeKind.entries, order); assertTrue(TradeKind.entries.all { Market.done(s, it.id) })
        s.update { it.copy(listenOnly = true) }; assertTrue(TradeKind.of(s).none { it.aloud })
        // By ear the learner's side is spoken for them; aloud it isn't given away in what they hear next.
        val ear = play(MarketRun(market, TradeKind.BUY_EAR, 3)).first(); val say = play(MarketRun(market, TradeKind.BUY_SAY, 3))
        assertEquals(2, ear.said.size); assertEquals(TradeAsk.SAY, say[0].ask); assertEquals(1, say[1].said.size)
    }

    @Test fun mistakesAreShownAndPutRight() {
        val run = MarketRun(market, TradeKind.BUY_EAR, 5); val b = run.beat!!; val no = b.prices.first { it != b.answer }
        assertFalse(run.answer(no)); assertEquals(setOf(no), run.missed); assertSame(b, run.beat); assertTrue(run.answer(b.answer)); assertEquals(0, run.right); assertEquals(1, run.total); assertTrue(run.missed.isEmpty())
        run.answer(run.beat!!.answer); val pay = run.beat!!; assertEquals(TradeAsk.PAY, pay.ask)
        assertFalse(run.hand()); assertEquals(Paid.LITTLE, run.wrong)
        pay.money.indices.forEach(run::money); assertEquals(pay.money.sum(), run.laid); assertFalse(run.hand()); assertEquals(Paid.MUCH, run.wrong)
        run.money(0); assertEquals(pay.money.sum() - pay.money[0], run.laid)
        val count = (0..40).firstNotNullOf { s -> MarketRun(market, TradeKind.BUY_EAR, s).takeIf { r -> r.answer(r.beat!!.answer); r.answer(r.beat!!.answer); pay(r.beat!!).forEach(r::money); r.hand(); r.beat!!.ask == TradeAsk.COUNT } }
        assertFalse(count.answer(1 - count.beat!!.answer)); assertTrue(count.telling); count.goOn(); assertFalse(count.telling)
    }

    @Test fun movesGiveTheSameVisitAgain() {
        val a = MarketRun(market, TradeKind.SELL_EAR, 9); val first = a.beat!!; val moves = "a${(first.answer + 1) % 4} a${first.answer}"
        val b = MarketRun.replay(market, TradeKind.SELL_EAR, 9, moves); assertEquals(TradeAsk.OFFER, b.beat!!.ask); assertEquals(0, b.right)
        a.take("a${first.answer}"); assertEquals(a.beat!!.said, b.beat!!.said)
    }

    @Test fun twoPeopleCanStrikeEveryBargain() {
        for (seed in 0 until 60) for (time in 0..1) {
            val t = MarketTable(market, seed, time); val money = t.purse.sum(); val luck = Random(seed)
            assertTrue(t.wants.all { it in t.offers }); assertTrue(t.limit in t.wants.sumOf { it.least }..t.wants.sumOf { it.ask })
            for (w in t.wants) {
                assertTrue(w.least < w.ask && w.prices.last() == w.ask && w.prices.first() < w.least && w.prices.size in 3..13, "$w ${w.prices}")
                t.pick(t.offers.indexOf(w)); assertEquals(AtTable.PRICE, t.at); t.leave(); assertEquals(AtTable.PICK, t.at); t.pick(t.offers.indexOf(w)); t.agree(w.prices.random(luck)); assertEquals(AtTable.PAY, t.at)
                val price = t.price; assertTrue(price in w.prices); t.hand(); assertEquals(AtTable.COUNT, t.problem)
                pay(Beat(TradeAsk.PAY, w.good, emptyList(), money = t.purse, price = price)).forEach(t::money); t.hand()
                if (t.at == AtTable.CHANGE) { val due = t.paid.sum() - price; t.hand(); assertEquals(AtTable.COUNT, t.problem); Money.of(due).forEach(t::money); t.hand() }
                assertEquals(price, t.sold.last().price)
            }
            assertTrue(t.enough); assertEquals(money - t.sold.sumOf { it.price }, t.purse.sum())
        }
        assertNotEquals(MarketTable(market, 1, 0).stall, MarketTable(market, 1, 1).stall)
    }

    /** Buys the first two things, or as many as it takes, at the highest price that can be paid, until a price is out of reach. */
    private fun untilShort(t: MarketTable): Boolean {
        for (i in t.offers.indices) { t.pick(i); if (t.beyond.isNotEmpty()) return true
            t.agree(t.now!!.prices.last()); val price = t.price; pay(Beat(TradeAsk.PAY, t.now!!.good, emptyList(), money = t.purse, price = price)).forEach(t::money); t.hand()
            if (t.at == AtTable.CHANGE) { Money.of(t.paid.sum() - price).forEach(t::money); t.hand() } }
        return false
    }

    @Test fun aPriceBeyondThePurseIsNamedAndCannotBeAgreed() {
        val short = (0 until 400).map { MarketTable(market, it, 0) }.filter(::untilShort); assertTrue(short.isNotEmpty())
        for (t in short) { val left = t.purse.sum(); assertEquals(t.now!!.prices.filter { it > left }.toSet(), t.beyond)
            t.beyond.forEach(t::agree); assertEquals(AtTable.PRICE, t.at, "nothing out of reach is agreed on")
            t.now!!.prices.firstOrNull { it <= left }?.let { t.agree(it); assertEquals(it, t.price); assertTrue(t.beyond.isEmpty()) } }
        assertTrue(MarketTable(market, 1, 0).let { t -> t.offers.indices.all { t.pick(it); t.beyond.isEmpty().also { t.leave() } } }, "a full purse reaches every price")
    }
}
