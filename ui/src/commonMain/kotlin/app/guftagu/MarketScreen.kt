package app.guftagu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** The way in to buying and selling. */
@Composable fun MarketEntry(env: Env, open: (String) -> Unit) {
    if (env.content.numbers.isEmpty()) return
    Entry("At the market", null, tr("Ask the price, bargain, pay, and count your change"), TradeKind.of(env.store).all { Market.done(env.store, it.id) }, Pic(env, "bazaar")) { open(Market.KEY) }
}

/** The page they are all on, or the one that [arg] names. */
@Composable fun MarketScreen(env: Env, arg: String, open: (String) -> Unit) {
    val market = remember { Market(env.content.numbers) }
    val kind = TradeKind.entries.find { it.id == arg }
    if (kind != null) return MarketVisit(env, market, kind)
    if (arg == Market.TWO) return MarketForTwo(env, market)
    val s = env.store; val next = TradeKind.next(s)
    Page("At the market", env, bottom = { Primary(next.label) { open("${Market.KEY}:${next.id}") } }) {
        Look(1.5f) { Banner(env, "bazaar") }
        Text(tr("Hear both sides first. Then take each side in your own voice."), style = MaterialTheme.typography.bodyLarge)
        TradeKind.of(s).forEach { k -> Entry(k.label, null, tr(k.sub), Market.done(s, k.id), Pic(env, if (k.buys) "note_50" else "bazaar")) { open("${Market.KEY}:${k.id}") } }
        Text(tr("With somebody beside you"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleLarge)
        Entry("Buy and sell together", null, tr("A secret card each, and money on the table. Then you swap."), Market.done(s, Market.TWO), Pic(env, "friends")) { open("${Market.KEY}:${Market.TWO}") }
    }
}

/** A thing on the stall, to tap. */
@Composable private fun Ware(env: Env, good: Good, label: String, modifier: Modifier, on: Boolean = true, under: String = "", tap: () -> Unit) = Surface(tap, modifier.alpha(if (on) 1f else 0.45f).semantics { contentDescription = label }, on, RoundedCornerShape(16.dp), MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
    Column { Picture(env, good.picture, Modifier.fillMaxWidth().aspectRatio(1.5f)); if (under.isNotEmpty()) Text(under, Modifier.fillMaxWidth().padding(6.dp), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }
}

/** A note or a coin. */
@Composable private fun Piece(env: Env, value: Int, on: Boolean, tap: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme; val shape = RoundedCornerShape(12.dp); val edge = BorderStroke(if (on) 3.dp else 1.dp, if (on) c.secondary else c.outlineVariant)
    val look = @Composable { Box { Picture(env, Money.picture(value), Modifier.fillMaxSize()); if (on) Icon(Icons.Filled.Check, null, Modifier.align(Alignment.TopEnd).padding(2.dp).size(20.dp), c.secondary) } }
    val size = Modifier.size(96.dp, 64.dp).semantics { contentDescription = "$value"; if (tap != null) selected = on }
    if (tap == null) Surface(size, shape, border = edge, content = look) else Surface(tap, size, shape = shape, border = edge, content = look)
}
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Pieces(env: Env, title: String, all: List<Int>, on: (Int) -> Boolean = { false }, tap: ((Int) -> Unit)? = null) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { all.forEachIndexed { i, v -> Piece(env, v, on(i), tap?.let { { it(i) } }) } }
}
/** Change is counted out from the till: a tap on a piece puts one down, and a tap on one that is down takes it back. */
@Composable private fun Till(env: Env, down: List<Int>, move: (String) -> Unit) {
    Pieces(env, tr("Your till"), Money.PIECES) { move("m${Money.PIECES[it]}") }
    if (down.isNotEmpty()) Pieces(env, tr("On the counter: %d", down.sum()), down, { true }) { move("m-${down[it]}") }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Prices(prices: List<Int>, missed: Set<Int>, tap: (Int) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    prices.forEach { p -> OutlinedButton({ tap(p) }, Modifier.widthIn(min = 96.dp).heightIn(min = 60.dp), enabled = p !in missed) { Text("$p", style = MaterialTheme.typography.titleLarge) } }
}

/** One visit to a stall alone. [MarketRun] decides what comes, and this page shows and says it. */
@Composable private fun MarketVisit(env: Env, market: Market, kind: TradeKind) {
    val s = env.store
    var seed by rememberSaveable { mutableIntStateOf(Random.nextInt()) }
    var moves by rememberSaveable { mutableStateOf("") }
    val run = remember(seed, moves) { MarketRun.replay(market, kind, seed, moves) }
    val b = run.beat
    /** The moment they are at, whatever has been tapped in it. */
    val at = run.progress to run.total
    var shown by rememberSaveable(seed, at.toString()) { mutableStateOf(false) }
    val mute = !env.speaker.audible
    val slip = run.missed.isNotEmpty()

    fun hear() { if (b != null && b.said.isNotEmpty()) { env.clips.stop(); env.speaker.sayAll(b.said) } }
    fun move(m: String) { moves = "$moves $m".trim() }

    LaunchedEffect(Unit) { env.told = null }
    // Heard again after a slip. What they are to say themselves waits until they've said it.
    LaunchedEffect(seed, at, run.missed) { env.speaker.stop(); if (b != null && b.ask != TradeAsk.SAY) hear() }
    DisposableEffect(Unit) { onDispose { env.speaker.stop() } }
    CountTime(s, moves, 90)
    if (b == null) LaunchedEffect(seed) { run.keep(s, env.content.common, env.aim.words) }

    Page(kind.label, env, run.progress, bottom = {
        when {
            b == null -> { Primary("Finish") { env.back() }; TextButton({ seed = Random.nextInt(); moves = "" }, Modifier.fillMaxWidth()) { Text(tr("Another stall")) } }
            b.ask == TradeAsk.SAY && !shown -> Primary("I've said it") { shown = true; hear() }
            b.ask == TradeAsk.SAY || b.ask == TradeAsk.HEAR || run.telling -> Primary("Next") { move("+") }
            b.ask == TradeAsk.COUNT -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("No" to 0, "Yes" to 1).forEach { (label, a) -> Button({ move("a$a") }, Modifier.weight(1f).heightIn(min = 56.dp)) { Text(tr(label), style = MaterialTheme.typography.titleMedium) } }
            }
            b.ask == TradeAsk.PAY || b.ask == TradeAsk.GIVE -> Primary("Hand it over", enabled = run.down.isNotEmpty()) { move("k") }
        }
    }) {
        if (b == null) {
            Text(tr("You understood %d of %d", run.right, run.total), style = MaterialTheme.typography.headlineSmall)
            Quiet("This is what was said. Tap a line to hear it again.")
            run.lines.forEach { l -> Panel(onClick = { env.clips.stop(); env.speaker.say(l) }) { Scripts(l, env.settings, big = false) } }
            return@Page
        }
        if (b.ask != TradeAsk.THING) Look(1.5f) { Banner(env, b.good.picture) }
        Text(tr(b.ask.label), style = MaterialTheme.typography.titleLarge)
        b.cue?.let { Text(tr(it.text, *(if ("%d" in it.text) arrayOf<Any>(b.due) else emptyArray())), style = MaterialTheme.typography.bodyLarge) }
        if (b.ask == TradeAsk.SAY && !shown) Quiet("Say it aloud in your own way. Then hear how it can be said.")
        if (slip) Quiet("Not that one. Listen once more.")
        val hears = b.said.isNotEmpty() && (b.ask != TradeAsk.SAY || shown)
        if (hears && !mute) FilledTonalButton({ hear() }) { Icon(Icons.Filled.PlayArrow, null); Text(tr("Listen")) }
        when (b.ask) {
            TradeAsk.THING -> Looks(b.things, 1.5f) { i, g -> Ware(env, g, tr("Picture %d", i + 1), Modifier.weight(1f), i !in run.missed) { move("a$i") } }
            TradeAsk.PRICE, TradeAsk.OFFER, TradeAsk.LAST -> Prices(b.prices, run.missed) { move("a$it") }
            TradeAsk.PAY -> {
                Text(tr("Price: %d", b.price), style = MaterialTheme.typography.titleMedium)
                Pieces(env, tr("Your purse"), b.money, { it in run.down }) { move("m$it") }
                if (run.down.isNotEmpty()) Text(tr("On the counter: %d", run.laid), style = MaterialTheme.typography.titleMedium)
            }
            TradeAsk.COUNT -> {
                Text(tr("You gave %d. The price was %d.", b.price + b.due, b.price), style = MaterialTheme.typography.titleMedium)
                Pieces(env, tr("Your change"), b.money)
                if (run.telling) Panel(color = MaterialTheme.colorScheme.secondaryContainer) { Text(sum(b), style = MaterialTheme.typography.titleLarge); Text(tr(if (b.answer == 1) "So it was right." else "You got only %d.", *(if (b.answer == 1) emptyArray() else arrayOf<Any>(b.money.sum())))) }
            }
            TradeAsk.GIVE -> {
                Pieces(env, tr("They give you %d. The price is %d.", b.money.sum(), b.price), b.money)
                Till(env, run.down, ::move)
            }
            TradeAsk.HEAR -> Text(sum(b), style = MaterialTheme.typography.titleLarge)
            TradeAsk.SAY -> {}
        }
        run.wrong?.let { Quiet(if (b.ask == TradeAsk.PAY && it == Paid.MUCH) "One of these isn't needed. Take it back." else if (it == Paid.MUCH) "That's too much. Count again." else "That's too little. Count again.") }
        // The words wait until they're needed.
        if (hears) { if (mute || b.ask == TradeAsk.SAY || b.ask == TradeAsk.HEAR || shown) b.said.forEach { Scripts(it, env.settings, big = false) } else if (slip || run.telling) TextButton({ shown = true }, contentPadding = PaddingValues(0.dp)) { Text(tr("Show the words")) } }
    }
}
private fun sum(b: Beat) = "${b.price + b.due} − ${b.price} = ${b.due}"

/** A stall with two people at it: a card each, then the bargaining in their own words, with the money on the phone between them. Then they swap. */
@Composable private fun MarketForTwo(env: Env, market: Market) {
    val s = env.store
    val seed = rememberSaveable { Random.nextInt() }
    var at by rememberSaveable { mutableStateOf(RoleRun().text()) }
    var moves by rememberSaveable { mutableStateOf("") }
    var script by rememberSaveable { mutableStateOf(if (env.nurturerScript == "ur") "ur" else "hi") }
    /** Whose card is open while they talk: "learner", "helper" or nobody's. */
    var again by rememberSaveable { mutableStateOf("") }
    val run = RoleRun.of(at)
    val t = remember(run.time, moves) { MarketTable.replay(market, seed, run.time, moves) }
    val learnerBuys = (run.first + run.time) % 2 == 0
    val theirs = { l: Line -> l.read(script) }
    fun go(to: RoleRun) { again = ""; if (to.time != run.time) moves = ""; at = to.text() }
    fun move(m: String) { moves = "$moves $m".trim() }
    @Composable fun learner() = StallCard(env, market, t, learnerBuys, env::gist)
    @Composable fun guide() = StallCard(env, market, t, !learnerBuys, theirs)
    CountTime(s, at to moves, 300)

    Page(if (run.step == RoleStep.HELPER) t.stall.name.read(script) else env.gist(t.stall.name), env, bottom = {
        when (run.step) {
            RoleStep.CHOOSE -> {}
            RoleStep.LEARNER -> Primary("Hide it and pass the phone") { go(run.next()) }
            RoleStep.PASS -> HelperButton(RolePlay.READY, script) { go(run.next()) }
            RoleStep.HELPER -> HelperButton(RolePlay.BEGIN, script) { go(run.next()) }
            RoleStep.TALK -> when (t.at) {
                AtTable.PICK -> if (t.sold.isNotEmpty()) Primary("We've finished shopping") { go(run.next()) }
                AtTable.PRICE -> TextButton({ move("x") }, Modifier.fillMaxWidth()) { Text(tr("Not this one after all")) }
                AtTable.PAY -> { Primary("Hand it over", enabled = t.down.isNotEmpty()) { move("k") }; TextButton({ move("x") }, Modifier.fillMaxWidth()) { Text(tr("Not this one after all")) } }
                else -> Primary("Hand it over", enabled = t.down.isNotEmpty()) { move("k") }
            }
            RoleStep.AFTER -> if (run.last) Primary("Finish") { s.finish("${Market.KEY}:${Market.TWO}"); env.back() } else { Primary("Swap parts") { go(run.next()) }; TextButton({ env.back() }, Modifier.fillMaxWidth()) { Text(tr("Finish")) } }
        }
    }) {
        when (run.step) {
            RoleStep.CHOOSE -> {
                Look(1.5f) { Banner(env, t.stall.picture) }
                Text(tr("One of you has a stall, and the other has come to buy. Bargain in your own words. The money is on the phone."), style = MaterialTheme.typography.bodyLarge)
                HelperScript(script) { script = it }
                Text(tr("Who does the learner play first?"), style = MaterialTheme.typography.titleMedium)
                listOf(market.buyer[0], market.seller[0]).forEachIndexed { i, who -> Panel(onClick = { go(run.choose(i)) }) { Text(env.gist(who), style = MaterialTheme.typography.titleMedium) } }
                Quiet("You swap parts afterwards.")
            }
            RoleStep.LEARNER -> { if (run.time > 0) Quiet("Now the other part, at another stall."); Quiet("This card is only for you."); learner() }
            RoleStep.PASS -> Text(tr("Give the phone to your guide."), style = MaterialTheme.typography.titleLarge)
            // The guide's card stands alone, so that nothing on it is in English.
            RoleStep.HELPER -> { Text(RolePlay.SECRET.read(script), style = MaterialTheme.typography.bodyMedium); guide() }
            RoleStep.TALK -> {
                // Either of them may be at the phone, so it speaks to both.
                Panel(color = MaterialTheme.colorScheme.primaryContainer) { market.table(t.problem ?: t.at).let { l -> Text(env.gist(l), style = MaterialTheme.typography.titleMedium); if (env.gist(l) != theirs(l)) Text(theirs(l), style = MaterialTheme.typography.titleMedium) } }
                val now = t.now
                if (now == null) Looks(t.offers, 1.5f) { i, o -> val sold = t.sold.find { it.offer == o }; Ware(env, o.good, tr("Picture %d", i + 1), Modifier.weight(1f), sold == null, sold?.price?.toString() ?: "") { move("t$i") } }
                else { Look(1.5f) { Banner(env, now.good.picture) }
                    when (t.at) {
                        AtTable.PRICE -> { Prices(now.prices, t.beyond) { move("p$it") }; if (t.beyond.isNotEmpty()) market.table(AtTable.SHORT).let { l -> Text(env.gist(l), style = MaterialTheme.typography.bodyLarge); if (env.gist(l) != theirs(l)) Text(theirs(l), style = MaterialTheme.typography.bodyLarge) } }
                        AtTable.PAY -> { Text(tr("Price: %d", t.price), style = MaterialTheme.typography.titleMedium); Pieces(env, tr("The customer's purse"), t.purse, { it in t.down }) { move("m$it") }; if (t.down.isNotEmpty()) Text(tr("On the counter: %d", t.laid), style = MaterialTheme.typography.titleMedium) }
                        else -> { Pieces(env, tr("They give you %d. The price is %d.", t.paid.sum(), t.price), t.paid); Till(env, t.down, ::move) }
                    } }
                if (now == null) {
                    if (again == "learner") learner(); if (again == "helper") guide()
                    OutlinedButton({ again = if (again == "learner") "" else "learner" }, Modifier.fillMaxWidth()) { Text(tr(if (again == "learner") "Hide" else "The learner's card")) }
                    OutlinedButton({ again = if (again == "helper") "" else "helper" }, Modifier.fillMaxWidth()) { Text((if (again == "helper") RolePlay.HIDE else RolePlay.AGAIN).read(script)) }
                }
            }
            RoleStep.AFTER -> {
                Text(tr("How did it go?"), style = MaterialTheme.typography.titleLarge)
                t.sold.forEach { d -> Panel { Row(verticalAlignment = Alignment.CenterVertically) { Thumb(env, d.offer.good.picture); Column { Text(tr("Sold for %d", d.price), style = MaterialTheme.typography.titleMedium); Quiet(tr("First price %d, lowest %d", d.offer.ask, d.offer.least)) } } } }
                if (t.enough) Text(tr("The two things came to %d. The customer wanted to pay %d at most.", t.sold.filter { it.offer in t.wants }.sumOf { it.price }, t.limit), style = MaterialTheme.typography.bodyLarge)
                Quiet("Talk about what was hard to say.")
            }
        }
    }
}

/** What only the buyer or only the seller knows. [read] gives a line as its reader needs it. */
@Composable private fun StallCard(env: Env, market: Market, t: MarketTable, buys: Boolean, read: (Line) -> String) = Panel(color = MaterialTheme.colorScheme.secondaryContainer) {
    val card = if (buys) market.buyer else market.seller
    Text(read(card[0]), style = MaterialTheme.typography.titleLarge); Text(read(card[1]), style = MaterialTheme.typography.bodyLarge)
    if (!buys) Text(read(card[2]), style = MaterialTheme.typography.bodyLarge)
    (if (buys) t.wants else t.offers).forEach { o -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Thumb(env, o.good.picture); Text(read(o.good.name), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (!buys) Column(horizontalAlignment = Alignment.End) { Text("${o.ask}", style = MaterialTheme.typography.titleLarge); Text("${o.least}", style = MaterialTheme.typography.bodyMedium) }
    } }
    if (buys) Text(read(market.sum(card[2], t.limit)), style = MaterialTheme.typography.bodyLarge)
}
