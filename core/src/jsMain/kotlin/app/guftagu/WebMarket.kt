@file:OptIn(ExperimentalJsExport::class)
package app.guftagu

import kotlin.js.json

/** What the web version sees of buying and selling. Like [Web], it has no rules of its own. It needs numbers.txt, and market.txt from core/src/texts. */
@JsExport
class WebMarket internal constructor(private val store: Store, private val content: Content, private val words: () -> Int, private val say: (String, Array<Any>) -> String) {
    private val set get() = store.settings
    private val market by lazy { Market(content.numbers) }
    private fun tr(en: String, vararg args: Any) = say(en, arrayOf(*args))
    private fun gist(l: Line) = if (!set.urduOnly) l.en else if (set.appInHi) l.hi else l.ur
    private fun Line.data(): dynamic = json("ur" to ur, "hi" to hi, "ro" to ro, "en" to en, "man" to man)
    private fun <T> Collection<T>.data(f: (T) -> Any?): Array<Any?> = map(f).toTypedArray()
    private fun money(all: List<Int>) = all.data { json("n" to it, "pic" to Money.picture(it)) }

    /** The ways of being there alone, and with somebody, and which comes next. */
    fun list(): dynamic = json("kinds" to TradeKind.of(store).data { json("id" to it.id, "label" to tr(it.label), "sub" to tr(it.sub), "pic" to (if (it.buys) "note_50" else "bazaar"), "done" to Market.done(store, it.id)) }, "next" to TradeKind.next(store).id, "two" to Market.done(store, Market.TWO))

    /** One visit alone, or null when there is no such way: step() is the moment they are at, or null at the end, and move() goes on from it as [MarketRun.take] does. */
    fun visit(id: String, seed: Int): dynamic {
        val kind = TradeKind.entries.find { it.id == id } ?: return null; val r = MarketRun(market, kind, seed)
        return json("label" to tr(kind.label), "progress" to { r.progress }, "right" to { r.right }, "total" to { r.total }, "lines" to { r.lines.data { it.data() } }, "move" to { m: String -> r.take(m) }, "keep" to { r.keep(store, content.common, words()) },
            "step" to { r.beat?.let { b -> json("ask" to b.ask.name, "label" to tr(b.ask.label), "cue" to b.cue?.let { if ("%d" in it.text) tr(it.text, b.due) else tr(it.text) }, "pic" to b.good.picture, "said" to b.said.data { it.data() }, "prices" to b.prices.toTypedArray(), "things" to b.things.data { it.picture },
                "money" to money(b.money), "sum" to b.money.sum(), "due" to b.due, "price" to b.price, "fair" to (b.answer == 1), "missed" to r.missed.toTypedArray(), "down" to r.down.toTypedArray(), "laid" to r.laid, "wrong" to r.wrong?.name, "telling" to r.telling) } })
    }
    /** What is in a till. */
    fun till() = money(Money.PIECES)
    fun picture(piece: Int) = Money.picture(piece)

    /** Where two people are with their cards, as [RoleRun] has it: [state] is empty at the start. */
    fun turn(state: String): dynamic { val run = RoleRun.of(state)
        return json("step" to run.step.name, "last" to run.last, "time" to run.time, "learnerBuys" to ((run.first + run.time) % 2 == 0), "next" to run.next().text(), "parts" to listOf(market.buyer[0], market.seller[0]).mapIndexed { i, l -> json("who" to gist(l), "go" to run.choose(i).text()) }.toTypedArray()) }
    /** The stall between them, the first or the second [time]: move() is as [MarketTable.replay] has it. The cards are for the learner in the app's language, and for the guide in both scripts. */
    fun table(seed: Int, time: Int): dynamic {
        var moves = ""; var t = MarketTable.replay(market, seed, time, moves)
        fun card(buys: Boolean): dynamic { val c = if (buys) market.buyer else market.seller; val last = if (buys) market.sum(c[2], t.limit) else c[2]
            return json("who" to c[0].data(), "gist" to gist(c[0]), "need" to c[1].data(), "needGist" to gist(c[1]), "rule" to last.data(), "ruleGist" to gist(last),
                "rows" to (if (buys) t.wants else t.offers).data { json("pic" to it.good.picture, "name" to it.good.name.data(), "gist" to gist(it.good.name), "ask" to it.ask, "least" to it.least) }) }
        return json("name" to gist(t.stall.name), "nameLine" to t.stall.name.data(), "pic" to t.stall.picture, "card" to ::card, "move" to { m: String -> moves = "$moves $m".trim(); t = MarketTable.replay(market, seed, time, moves) },
            "now" to { val l = market.table(t.problem ?: t.at); json("at" to t.at.name, "tell" to l.data(), "gist" to gist(l), "offers" to t.offers.data { o -> json("pic" to o.good.picture, "sold" to t.sold.find { it.offer == o }?.price) }, "pic" to t.now?.good?.picture, "prices" to t.now?.prices?.toTypedArray(), "beyond" to t.beyond.toTypedArray(), "short" to market.table(AtTable.SHORT).let { json("line" to it.data(), "gist" to gist(it)) },
                "price" to t.price, "purse" to money(t.purse), "paid" to money(t.paid), "given" to t.paid.sum(), "down" to t.down.toTypedArray(), "laid" to t.laid) },
            "end" to { json("sold" to t.sold.data { json("pic" to it.offer.good.picture, "price" to it.price, "ask" to it.offer.ask, "least" to it.offer.least) }, "enough" to t.enough, "sum" to t.sold.filter { it.offer in t.wants }.sumOf { it.price }, "limit" to t.limit) })
    }
    fun together() { store.finish("${Market.KEY}:${Market.TWO}") }
}
