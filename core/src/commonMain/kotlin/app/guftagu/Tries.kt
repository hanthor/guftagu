package app.guftagu

import kotlin.random.Random

/** How a word came out, as the helper heard it: the rungs of a ladder from not yet understood to just as a speaker says it. [label] is the helper's button, so it is never in the app's language. */
enum class Rung(val label: Line) {
    NOT_YET(Line("ابھی نہیں", "अभी नहीं", "abhi nahin", "Not yet")),
    UNDERSTOOD(Line("سمجھ میں آیا", "समझ में आया", "samajh mein aaya", "I understood")),
    CLEAR(Line("صاف تھا", "साफ़ था", "saaf tha", "It was clear")),
    NATIVE(Line("بالکل ہماری طرح", "बिल्कुल हमारी तरह", "bilkul hamaari tarah", "Just as we say it"));

    /** For the taps of a session, kept as text: see [Together.take]. */
    val mark get() = 'a' + ordinal
}

/** The tries at saying one word. There are [MOST] at the most, and none after one that was just right. Then the helper says it once more, and that's enough for today. */
data class Tries(val rungs: List<Rung> = emptyList()) {
    val over get() = rungs.size >= MOST || rungs.lastOrNull() == Rung.NATIVE
    val best get() = rungs.maxOrNull() ?: Rung.NOT_YET
    val left get() = MOST - rungs.size
    fun tried(r: Rung) = if (over) this else Tries(rungs + r)

    /** What the helper is to do after a try, with [said] to say themselves; null before the first. */
    fun helper(said: Line): Line? {
        val last = rungs.lastOrNull() ?: return null
        fun say(ur: String, hi: String, ro: String, en: String) = Line(ur.replace("@", "«${said.ur}»"), hi.replace("@", "“${said.hi}”"), ro.replace("@", "\"${said.ro}\""), en.replace("@", "\"${said.en}\""))
        return if (over) say("آخر میں ایک بار آپ کہیے: @ انھیں دہرانا نہیں ہے۔ اتنا کافی ہے۔", "अंत में एक बार आप कहिए: @ उन्हें दोहराना नहीं है। इतना काफ़ी है।", "aakhir mein ek baar aap kahiye: @ unhen dohraana nahin hai. itna kaafi hai.", "To end with, say it once yourself: @ They needn't repeat it. That's enough.")
        else when (last) {
            Rung.NOT_YET -> say("آرام سے کہیے: @ پھر انھیں ایک بار اور کہنے دیجیے۔", "आराम से कहिए: @ फिर उन्हें एक बार और कहने दीजिए।", "aaraam se kahiye: @ phir unhen ek baar aur kahne deejiye.", "Say it calmly: @ Then let them say it once more.")
            Rung.UNDERSTOOD -> say("بات سمجھ میں آ گئی۔ اب ذرا اور صاف۔ آپ کہیے: @ پھر ان سے سنیے۔", "बात समझ में आ गई। अब ज़रा और साफ़। आप कहिए: @ फिर उनसे सुनिए।", "baat samajh mein aa gayi. ab zara aur saaf. aap kahiye: @ phir un se suniye.", "You understood. Now a little clearer. You say: @ Then hear it from them.")
            else -> say("صاف تھا۔ اب بالکل آپ کی طرح۔ آپ کہیے: @ پھر ان سے سنیے۔", "साफ़ था। अब बिल्कुल आपकी तरह। आप कहिए: @ फिर उनसे सुनिए।", "saaf tha. ab bilkul aap ki tarah. aap kahiye: @ phir un se suniye.", "It was clear. Now just as you say it. You say: @ Then hear it from them.")
        }
    }
    /** What the learner is told after a try; null before the first. */
    val learner: Line? get() {
        val last = rungs.lastOrNull() ?: return null
        return if (over) Line("بس، اتنا کافی ہے۔ ایک بار اور سنیے۔", "बस, इतना काफ़ी है। एक बार और सुनिए।", "bas, itna kaafi hai. ek baar aur suniye.", "That's enough for today. Just listen once more.")
        else when (last) {
            Rung.NOT_YET -> Line("سنیے، پھر ایک بار اور کہیے۔", "सुनिए, फिर एक बार और कहिए।", "suniye, phir ek baar aur kahiye.", "Listen, then say it once more.")
            Rung.UNDERSTOOD -> Line("وہ سمجھ گئے۔ سنیے، پھر ذرا اور صاف کہیے۔", "वे समझ गए। सुनिए, फिर ज़रा और साफ़ कहिए।", "vo samajh gaye. suniye, phir zara aur saaf kahiye.", "They understood you. Listen, then say it more clearly.")
            else -> Line("صاف تھا۔ سنیے، پھر بالکل ان کی طرح کہیے۔", "साफ़ था। सुनिए, फिर बिल्कुल उनकी तरह कहिए।", "saaf tha. suniye, phir bilkul un ki tarah kahiye.", "That was clear. Listen, then say it just as they do.")
        }
    }

    companion object { const val MOST = 3 }
}

/** The words a learner can be asked to say: those they know by ear, and not only since today. */
object Sayable {
    /** The page for saying them alone. */
    const val PAGE = "say"
    /** How many come in one sitting alone. */
    const val MANY = 6
    /** What [Lexicon.sure] has to be for a word to count as known by ear: more than having met it once inside a line. */
    private const val HEARD = 0.3f

    /** A pack finished before today counts for its pictures too, since not every word of theirs is in common.txt. A word missed since then has to be heard again first. */
    private fun known(line: Line, store: Store, met: Set<String>): Boolean {
        val today = store.day(); val words = Content.words(line.ur).map { store.words[it] }
        return words.isNotEmpty() && (words.all { it != null && it.last < today && Lexicon.sure(it, today) >= HEARD } || line.ur in met && words.none { it != null && it.sure < 0 })
    }
    private fun met(packs: List<PointPack>, store: Store) = packs.filter { p -> store.finished[p.key]?.let { it < store.day() } == true }.flatMap { it.items }.filter { !it.doing }

    /** Which of [Together.THINGS] the learner can be asked to name in a session with a helper. */
    fun things(store: Store, packs: List<PointPack>, seed: Int): List<String> { val met = met(packs, store).map { it.line.ur }.toSet()
        return Together.THINGS.filter { known(it.second, store, met) }.shuffled(Random(seed)).take(Together.NAMES).map { it.first } }

    /** Which of [items] the learner can be asked to name, in the order given. */
    fun of(items: List<PointItem>, store: Store, packs: List<PointPack>): List<PointItem> { val met = met(packs, store).map { it.line.ur }.toSet(); return items.filter { !it.doing && known(it.line, store, met) } }

    /** What to say alone: pictures from the packs and from the helper sessions, no word twice. */
    fun alone(store: Store, packs: List<PointPack>, seed: Int): List<PointItem> { val items = met(packs, store); val met = items.map { it.line.ur }.toSet()
        return (items + Together.THINGS.map { Together.item(it.first) }).distinctBy { it.line.ur }.filter { known(it.line, store, met) }.shuffled(Random(seed)).take(MANY) }
}
