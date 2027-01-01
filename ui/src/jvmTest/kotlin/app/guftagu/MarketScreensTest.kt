package app.guftagu

import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.font.FontFamily
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import java.io.File
import kotlin.test.*

/** Buying and selling, alone and for two. */
class MarketScreensTest {
    @get:Rule val ui = createComposeRule()

    private val assets = File(System.getProperty("app")!!).resolve("assets/languages/ur")
    private val content = Content { assets.resolve(it).readText() }
    private val store = Store(null, { 100L }) {}.apply { update { it.copy(welcomed = true, teacher = false) } }
    private val market = Market(content.numbers)
    private val goods = market.stalls.flatMap { it.goods }
    private val heard = mutableListOf<List<Line>>()
    private val voice = object : Speaking by Mute { override val available = true; override val audible = true
        override fun say(line: Line, slow: Boolean, after: Boolean) { heard += listOf(line) }
        override fun sayAll(lines: List<Line>, slow: Boolean, after: Boolean) { heard += lines } }
    private var asked by mutableStateOf<String?>(null)

    private fun open(route: String) {
        slowly = kotlinx.coroutines.Dispatchers.Unconfined
        val phone = object : Phone {
            @Composable override fun saver(text: () -> String, done: (Boolean) -> Unit): (String) -> Unit = { {} }
            @Composable override fun opener(done: (String?) -> Unit): () -> Unit = { {} }
            @Composable override fun packer(picked: (install: () -> Unit) -> Unit): () -> Unit = { {} }
            @Composable override fun StayAwake(on: Boolean) {}
            override fun share(text: String) = true
            override fun copy(text: String) {}
            override fun lookUp(word: String) = null
            override fun installVoice() {}
            override fun remind() {}
        }
        ui.setContent {
            Practice(Words(assets.resolve("urdu.txt").readText(), assets.resolve("hindi.txt").readText()), Fonts(FontFamily.Default, FontFamily.Default), asked, { asked = null }, null) { back ->
                Env(content, store, voice, Deaf, NoTape, NoClips, NoDownloads, Packs(File("build/no-packs-market").toOkioPath()) { throw okio.IOException("offline") }, NoPost, phone,
                    lazy { Dictionary(assets.resolve("dictionary/words.tsv").readText()) }, { it() }, back)
            }
        }
        go(route)
    }
    private fun go(route: String) { asked = route; ui.waitForIdle() }
    private fun all(text: String) = ui.onAllNodes((hasText(text) or hasContentDescription(text)) and hasClickAction() and isEnabled())
    private fun can(text: String) = all(text).fetchSemanticsNodes().isNotEmpty()
    private fun tap(text: String, n: Int = 0) { all(text)[n].performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun shows(text: String, part: Boolean = false) = ui.onAllNodesWithText(text, substring = part).fetchSemanticsNodes().isNotEmpty()
    private fun text(start: String) = ui.onAllNodesWithText(start, substring = true).fetchSemanticsNodes().first().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString("") { it.text }
    private fun numbers(s: String) = Regex("\\d+").findAll(s).map { it.value.toInt() }.toList()

    /** Pays or gives [sum] with the pieces there are, going from the largest. */
    private fun count(sum: Int) { Money.of(sum).forEach { tap("$it") } }
    /** Pays at least [price] out of a purse, with nothing that isn't needed. */
    private fun pay(price: Int) {
        val purse = Money.PIECES.flatMap { p -> List(all("$p").fetchSemanticsNodes().size) { i -> p to i } }; val down = purse.toMutableList()
        purse.forEach { x -> if (down.sumOf { it.first } - x.first >= price) down -= x }
        down.forEach { (p, i) -> tap("$p", i) }
    }
    private fun visit(kind: TradeKind) {
        open("market:${kind.id}"); var steps = 0
        while (!shows("You understood", part = true)) { assertTrue(steps++ < 60)
            val last = heard.flatten()
            when {
                shows(TradeAsk.SAY.label) -> { val n = heard.size; assertFalse(can("Listen"), "the words aren't given away"); tap("I've said it"); assertEquals(n + 1, heard.size); tap("Next") }
                shows(TradeAsk.HEAR.label) -> tap("Next")
                shows(TradeAsk.THING.label) -> { val pictures = (1..4).filter { can("Picture $it") }; assertEquals(4, pictures.size); var k = 1; while (shows(TradeAsk.THING.label)) tap("Picture ${k++}") }
                shows(TradeAsk.PAY.label) -> { pay(numbers(text("Price: ")).single()); tap("Hand it over") }
                shows(TradeAsk.GIVE.label) -> { val (given, price) = numbers(text("They give you")); count(given - price); tap("Hand it over") }
                shows(TradeAsk.COUNT.label) -> { val (given, price) = numbers(text("You gave")); val back = Money.PIECES.sumOf { p -> p * ui.onAllNodes(hasContentDescription("$p")).fetchSemanticsNodes().size }; tap(if (back == given - price) "Yes" else "No"); assertFalse(shows("So it was right.")) }
                // The number that was said last, or if none was, the one agreed to.
                else -> { val prices = (5..1000 step 5).filter { can("$it") }; assertEquals(4, prices.size)
                    val said = last.reversed().firstNotNullOfOrNull { l -> prices.filter { market.number(it).hi in l.hi }.maxByOrNull { market.number(it).hi.length } }; assertNotNull(said, "$last"); tap("$said") }
            }
        }
        assertTrue(shows("You understood", part = true)); assertTrue(Market.done(store, kind.id)); tap("Finish")
    }

    @Test fun buyingByEar() = visit(TradeKind.BUY_EAR)
    @Test fun sellingByEar() = visit(TradeKind.SELL_EAR)
    @Test fun buyingAloud() = visit(TradeKind.BUY_SAY)
    @Test fun sellingAloud() = visit(TradeKind.SELL_SAY)

    @Test fun theNextWayLeadsAndASlipCanBePutRight() {
        store.finish("market:buy:ear"); open("part:ear"); go(Market.KEY); assertEquals(2, ui.onAllNodesWithText("Sell, by ear").fetchSemanticsNodes().size)
        tap("Sell, by ear", 1); var slips = 0
        for (i in 1..4) if (shows(TradeAsk.THING.label)) { val n = heard.size; tap("Picture $i"); if (shows(TradeAsk.THING.label)) { slips++; assertTrue(shows("Not that one. Listen once more.")); assertEquals(n + 1, heard.size); assertFalse(can("Picture $i")) } }
        assertTrue(shows(TradeAsk.OFFER.label)); assertTrue(slips in 0..3)
    }

    @Test fun twoPeopleTakeBothParts() {
        open("market:two"); tap("The customer")
        for (time in 0..1) {
            val buys = time == 0; assertEquals(buys, shows("Don't pay more than", part = true)); assertEquals(!buys, shows("The large sum is your price", part = true))
            tap("Hide it and pass the phone"); assertFalse(shows("Don't pay more than", part = true)); tap(RolePlay.READY.hi)
            assertTrue(shows((if (buys) market.seller else market.buyer)[0].hi)); assertTrue(goods.none { shows(it.name.en) }); tap(RolePlay.BEGIN.hi)
            for (k in 1..2) {
                assertTrue(shows(market.table(AtTable.PICK).hi)); tap("Picture $k"); tap("Not this one after all"); tap("Picture $k")
                val price = (5..1000 step 5).filter { can("$it") }.let { it[it.size / 2] }; tap("$price"); pay(price); tap("Hand it over")
                if (shows("They give you", part = true)) { count(5); if (numbers(text("They give you")).let { (a, b) -> a - b } != 5) { tap("Hand it over"); assertTrue(shows(market.table(AtTable.COUNT).en)); tap("5", 1); val (a, b) = numbers(text("They give you")); count(a - b) }; tap("Hand it over") }
                assertFalse(can("Picture $k")); assertTrue(shows("$price"))
            }
            tap("We've finished shopping"); assertTrue(shows("Sold for", part = true)); assertFalse(Market.done(store, Market.TWO)); if (time == 0) tap("Swap parts")
        }
        tap("Finish"); assertTrue(Market.done(store, Market.TWO))
    }

    /** About one game in four comes to this when everything goes at its highest price, so it's played until one does. */
    @Test fun aPriceTheCustomerCannotPayIsFadedAndSaysWhy() {
        open("part:ear"); val line = market.table(AtTable.SHORT); var short = false; var games = 0
        while (!short) { assertTrue(games++ < 60); go("part:ear"); go("market:two"); tap("The customer"); tap("Hide it and pass the phone"); tap(RolePlay.READY.hi); tap(RolePlay.BEGIN.hi)
            for (k in 1..4) { tap("Picture $k"); short = shows(line.en); if (short) break
                val price = (5..1000 step 5).last { can("$it") }; tap("$price"); pay(price); tap("Hand it over")
                if (shows("They give you", part = true)) { val (a, b) = numbers(text("They give you")); count(a - b); tap("Hand it over") } } }
        assertTrue(shows(line.hi), "the guide can read it too"); val seen = (5..1000 step 5).filter { shows("$it") }; val able = seen.filter { can("$it") }
        assertTrue(able.size < seen.size); assertTrue(able.all { a -> (seen - able.toSet()).all { it > a } })
        tap("Not this one after all"); assertFalse(shows(line.en)); assertTrue(shows(market.table(AtTable.PICK).hi))
    }
}
