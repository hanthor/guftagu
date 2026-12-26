package app.guftagu

import kotlin.random.Random

/** Three deterministic two-screen information-gap games for Phase 1B+. */
enum class BarrierKind(val wire: String, val title: String, val sub: String) {
    GRID16("grid16", "Sixteen pictures, secret path", "Describe four pictures in order without showing your screen"),
    BAZAAR("bazaar", "Two stalls in the bazaar", "Compare prices by talking and find the cheaper stall for four items"),
    TRAIN("train", "At the railway station", "Ask your partner for platforms and departure times"),
    ;
    companion object {
        fun of(wire: String): BarrierKind? = entries.find { it.wire == wire }
    }
}

/** Asymmetric (helper/learner) or symmetric two-way (peerA/peerB, 50/50 split) roles. */
enum class BarrierRole(val wire: String) {
    HELPER("helper"),
    LEARNER("learner"),
    PEER_A("peerA"),
    PEER_B("peerB"),
    ;
    val isSymmetric: Boolean get() = this == PEER_A || this == PEER_B
    companion object {
        fun of(wire: String): BarrierRole? = entries.find { it.wire == wire }
    }
}

/** Human-readable check badge shared by both screens to prevent offline round desync. */
data class CheckBadge(val roundNumber: Int, val pic: String, val word: Line)

/** One slot on a barrier board: known by one side, asked by the other. */
data class BarrierSlot(
    val index: Int,
    val label: Line,
    val pic: String?,
    val answer: String,
    val answerLine: Line,
    val detailLine: Line,
    val choices: List<Pair<String, Line>>,
)

data class BarrierBoard(
    val kind: BarrierKind,
    val seed: Int,
    val round: Int,
    val badge: CheckBadge,
    val tiles: List<String>,
    val slots: List<BarrierSlot>,
    val helperCue: Line,
    val learnerCue: Line,
) {
    fun knowsSlot(role: BarrierRole, slotIndex: Int): Boolean = when (role) {
        BarrierRole.HELPER -> true
        BarrierRole.LEARNER -> false
        BarrierRole.PEER_A -> slotIndex % 2 == 0
        BarrierRole.PEER_B -> slotIndex % 2 == 1
    }

    fun asksSlot(role: BarrierRole, slotIndex: Int): Boolean = !knowsSlot(role, slotIndex)
}

/** Stateless URL fragment payload encoded into QR codes for zero-install browser helpers. */
data class PartnerLink(
    val game: BarrierKind,
    val seed: Int,
    val role: BarrierRole,
    val script: String,
    val byEar: Boolean,
    val round: Int = 0,
)

/** Live synchronized state for two-phone Iroh barrier sessions. */
data class LiveBarrierState(
    val sessionId: String,
    val localRole: BarrierRole,
    val kind: BarrierKind,
    val seed: Int,
    val round: Int,
    val symmetric: Boolean,
    val myPicks: Map<Int, String> = emptyMap(),
    val peerPicks: Map<Int, String> = emptyMap(),
    val revealed: Boolean = false,
    val ended: Boolean = false,
    val voiceHints: List<PanelClip> = emptyList(),
)

object Barrier {
    const val WEB_SITE = "https://guftagu-web.trogdor30001.workers.dev"

    private val BAZAAR_ITEMS = listOf(
        "chai" to Line("چائے", "चाय", "chaai", "Tea"),
        "food" to Line("کھانا", "खाना", "khaana", "Meal"),
        "poetry" to Line("پھول", "फूल", "phool", "Flowers"),
        "health" to Line("دوا", "दवा", "dawa", "Medicine"),
        "stories" to Line("کتاب", "किताब", "kitaab", "Book"),
        "words" to Line("کاپی", "कॉपी", "kaapi", "Notebook"),
        "other" to Line("پتنگ", "पतंग", "patang", "Kite"),
        "calls" to Line("فون", "फ़ोन", "fon", "Phone cover"),
    )

    private val CITIES = listOf(
        Line("لکھنؤ ایکسپریس", "लखनऊ एक्सप्रेस", "Lucknow Express", "Lucknow Express"),
        Line("دہلی میل", "दिल्ली मेल", "Dilli Mail", "Delhi Mail"),
        Line("بنارس ایکسپریس", "बनारस एक्सप्रेस", "Banaras Express", "Varanasi Express"),
        Line("جے پور سپر", "जयपुर सुपर", "Jaipur Super", "Jaipur Super"),
        Line("ممبئی ایکسپریس", "मुंबई एक्सप्रेस", "Mumbai Express", "Mumbai Express"),
        Line("لاہور ایکسپریس", "लाहौर एक्सप्रेस", "Lahore Express", "Lahore Express"),
        Line("کراچی میل", "कराची मेल", "Karachi Mail", "Karachi Mail"),
    )

    private val TIMES = listOf("7:15", "9:30", "11:00", "2:45", "5:20", "8:10")
    private val STALL_A = Line("دکان ا", "दुकान अ", "dukaan A", "Stall A")
    private val STALL_B = Line("دکان ب", "दुकान ब", "dukaan B", "Stall B")

    fun effectiveSeed(seed: Int, round: Int): Int = ((seed and 0x7FFFFFFF) + round * 7919) and 0x7FFFFFFF

    fun build(kind: BarrierKind, seed: Int, round: Int = 0): BarrierBoard {
        val eff = effectiveSeed(seed, round)
        val rng = Random(eff)
        val badgePair = Together.THINGS[eff % Together.THINGS.size]
        val badge = CheckBadge(round + 1, badgePair.first, badgePair.second)

        return when (kind) {
            BarrierKind.GRID16 -> {
                val deck = Together.THINGS.shuffled(rng).take(16)
                val pathIndices = deck.indices.shuffled(rng).take(4)
                val tiles = deck.map { it.first }
                val tileChoices = deck.map { it.first to it.second }
                val slots = pathIndices.mapIndexed { step, idx ->
                    val (pic, word) = deck[idx]
                    val row = idx / 4 + 1
                    val col = idx % 4 + 1
                    BarrierSlot(
                        index = step,
                        label = Line("قدم ${step + 1}", "क़दम ${step + 1}", "qadam ${step + 1}", "Step ${step + 1}"),
                        pic = pic,
                        answer = pic,
                        answerLine = word,
                        detailLine = Line(
                            "قطار $row، خانہ $col: ${word.ur}",
                            "पंक्ति $row, खाना $col: ${word.hi}",
                            "row $row, column $col: ${word.ro}",
                            "Row $row, column $col: ${word.en}",
                        ),
                        choices = tileChoices,
                    )
                }
                BarrierBoard(
                    kind, seed, round, badge, tiles, slots,
                    helperCue = Line("اپنے ساتھی کو چار تصویریں ترتیب سے بتائیے۔ اسکرین مت دکھائیے۔", "अपने साथी को चार तस्वीरें क्रम से बताइए। स्क्रीन मत दिखाइए।", "apne saathi ko chaar tasveeren kram se bataaiye.", "Describe these four pictures in order. Don't show your screen."),
                    learnerCue = Line("اپنے ساتھی سے پوچھیے اور صحیح چار تصویریں ترتیب سے دبائیے۔", "अपने साथी से पूछिए और सही चार तस्वीरें क्रम से दबाइए।", "apne saathi se poochhiye aur chaar tasveeren dabaiye.", "Ask your partner and tap the four pictures in order."),
                )
            }
            BarrierKind.BAZAAR -> {
                val items = BAZAAR_ITEMS.shuffled(rng).take(4)
                val slots = items.mapIndexed { i, (pic, name) ->
                    val base = (rng.nextInt(9) + 2) * 10
                    val diff = (rng.nextInt(3) + 1) * 10
                    val aCheaper = rng.nextBoolean()
                    val priceA = if (aCheaper) base else base + diff
                    val priceB = if (aCheaper) base + diff else base
                    val ans = if (aCheaper) "A" else "B"
                    val ansLine = if (aCheaper) STALL_A else STALL_B
                    BarrierSlot(
                        index = i,
                        label = name,
                        pic = pic,
                        answer = ans,
                        answerLine = ansLine,
                        detailLine = Line(
                            "${name.ur}: دکان ا $priceA روپے، دکان ب $priceB روپے۔ سستی: ${ansLine.ur}۔",
                            "${name.hi}: दुकान अ $priceA रुपये, दुकान ब $priceB रुपये। सस्ती: ${ansLine.hi}।",
                            "${name.ro}: dukaan A $priceA, dukaan B $priceB. cheaper: ${ansLine.ro}.",
                            "${name.en}: Stall A Rs $priceA, Stall B Rs $priceB. Cheaper: ${ansLine.en}.",
                        ),
                        choices = listOf("A" to STALL_A, "B" to STALL_B),
                    )
                }
                BarrierBoard(
                    kind, seed, round, badge, emptyList(), slots,
                    helperCue = Line("باتوں میں دونوں دکانوں کے دام بتائیے، تاکہ ساتھی سستی دکان چن سکیں۔", "बातों में दोनों दुकानों के दाम बताइए, ताकि साथी सस्ती दुकान चुन सकें।", "donon dukaano ke daam bataaiye.", "Tell your partner the prices at both stalls so they can pick the cheaper one."),
                    learnerCue = Line("دونوں دکانوں کے دام پوچھیے اور سستی دکان چنیے۔", "दोनों दुकानों के दाम पूछिए और सस्ती दुकान चुनिए।", "donon dukaano ke daam poochhiye.", "Ask for prices at both stalls and pick the cheaper one."),
                )
            }
            BarrierKind.TRAIN -> {
                val chosen = CITIES.shuffled(rng).take(3)
                val platforms = (1..6).shuffled(rng).take(3)
                val times = TIMES.shuffled(rng).take(3)
                val platformChoices = (1..6).map { p -> "$p" to Line("پلیٹ فارم $p", "प्लेटफ़ॉर्म $p", "platform $p", "Platform $p") }
                val slots = chosen.mapIndexed { i, city ->
                    val pf = platforms[i]
                    val time = times[i]
                    BarrierSlot(
                        index = i,
                        label = Line("${city.ur} ($time)", "${city.hi} ($time)", "${city.ro} ($time)", "${city.en} ($time)"),
                        pic = "farewell",
                        answer = "$pf",
                        answerLine = Line("پلیٹ فارم $pf", "प्लेटफ़ॉर्म $pf", "platform $pf", "Platform $pf"),
                        detailLine = Line(
                            "${city.ur}، وقت $time، پلیٹ فارم $pf پر۔",
                            "${city.hi}, समय $time, प्लेटफ़ॉर्म $pf पर।",
                            "${city.ro}, $time, platform $pf.",
                            "${city.en}, $time, platform $pf.",
                        ),
                        choices = platformChoices,
                    )
                }
                BarrierBoard(
                    kind, seed, round, badge, emptyList(), slots,
                    helperCue = Line("ساتھی کو ہر ٹرین کا پلیٹ فارم اور وقت بتائیے۔", "साथी को हर ट्रेन का प्लेटफ़ॉर्म और समय बताइए।", "har train ka platform aur samay bataaiye.", "Tell your partner the platform and time for each train."),
                    learnerCue = Line("اپنے ٹکٹ کے لیے صحیح پلیٹ فارم پوچھیے۔", "अपने टिकट के लिए सही प्लेटफ़ॉर्म पूछिए।", "sahi platform poochhiye.", "Ask your partner which platform each train leaves from."),
                )
            }
        }
    }

    fun encodeHash(link: PartnerLink): String {
        val cleanSeed = link.seed and 0x7FFFFFFF
        val cleanRound = link.round.coerceAtLeast(0)
        val lang = if (link.script == "ur") "ur" else "hi"
        return "#g=${link.game.wire}&s=$cleanSeed&r=${link.role.wire}&l=$lang&e=${if (link.byEar) 1 else 0}&n=$cleanRound"
    }

    fun partnerUrl(baseSite: String = WEB_SITE, link: PartnerLink): String =
        "${baseSite.trimEnd('/')}/partner${encodeHash(link)}"

    fun decodeHash(rawHash: String): PartnerLink? {
        val cleaned = rawHash.trim().removePrefix("#").trim()
        if (cleaned.isEmpty()) return null
        val params = HashMap<String, String>()
        cleaned.split('&').forEach { part ->
            if ('=' !in part) return@forEach
            val k = part.substringBefore('=').trim()
            val v = part.substringAfter('=').trim()
            params[k] = v
        }
        val game = BarrierKind.of(params["g"].orEmpty()) ?: return null
        val seed = params["s"]?.toIntOrNull()?.let { it and 0x7FFFFFFF } ?: return null
        val role = BarrierRole.of(params["r"].orEmpty()) ?: return null
        val script = if (params["l"] == "ur") "ur" else "hi"
        val byEar = params["e"] == "1"
        val round = params["n"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        return PartnerLink(game, seed, role, script, byEar, round)
    }

    fun keep(store: Store, kind: BarrierKind) {
        store.finish("barrier:${kind.wire}")
        store.finish(TOGETHER)
    }
}

/** Pure reducer for live bidirectional Iroh barrier sessions. */
object BarrierSync {
    fun start(frame: PairProtocol.ControlFrame.BarrierStart, localRole: BarrierRole): LiveBarrierState {
        val kind = BarrierKind.of(frame.game) ?: BarrierKind.GRID16
        return LiveBarrierState(
            sessionId = frame.sessionId,
            localRole = localRole,
            kind = kind,
            seed = frame.seed and 0x7FFFFFFF,
            round = frame.round.coerceAtLeast(0),
            symmetric = frame.symmetric,
        )
    }

    fun apply(state: LiveBarrierState, frame: PairProtocol.ControlFrame): LiveBarrierState {
        if (state.ended) return state
        return when (frame) {
            is PairProtocol.ControlFrame.BarrierPick -> {
                if (frame.sessionId != state.sessionId || frame.round != state.round) return state
                if (frame.fromRole == state.localRole.wire) {
                    state.copy(myPicks = state.myPicks + (frame.slotIndex to frame.choice))
                } else {
                    state.copy(peerPicks = state.peerPicks + (frame.slotIndex to frame.choice))
                }
            }
            is PairProtocol.ControlFrame.BarrierRound -> {
                if (frame.sessionId != state.sessionId) return state
                if (frame.reveal) state.copy(revealed = true)
                else if (frame.round != state.round && frame.round >= 0) {
                    state.copy(
                        round = frame.round,
                        myPicks = emptyMap(),
                        peerPicks = emptyMap(),
                        revealed = false,
                        voiceHints = emptyList(),
                    )
                } else state
            }
            is PairProtocol.ControlFrame.SessionEnd -> {
                if (frame.sessionId == state.sessionId) state.copy(ended = true) else state
            }
            else -> state
        }
    }
}
