package app.guftagu

/** A picture with a lot going on in it. [asks] goes from "where is…", which a finger can answer, by way of who, what and how many, to "why…". */
data class BusyPicture(val id: String, val asks: List<Line>) {
    val page get() = "busy/$id.jpg"
    /** The questions to be answered by pointing, and the rest. */
    val finds get() = asks.takeWhile { "کہاں" in it.ur }
    val talks get() = asks.drop(finds.size)
}

/**
 * Our own crowded pictures for a learner and a helper to talk about (docs/spec/phase-1.md, P1-20). tools/art/busy draws them, and says beside each what has to be seen in it: that is what the questions ask about.
 * A native speaker hasn't checked the questions yet.
 */
object Busy {
    const val KIND = "busy"
    val PICTURES by lazy { SITTINGS.all("busy").map { (id, lines) -> BusyPicture(id, lines.map { it.line(0) }) } }

    private fun find(p: BusyPicture, l: Line) = TogetherStep("$KIND:${p.id}:${p.asks.indexOf(l)}", Doing.POINT,
        Line("پوچھیے: «${l.ur}» پھر انتظار کیجیے۔ وہ تصویر پر انگلی رکھیں گے۔", "पूछिए: “${l.hi}” फिर इंतज़ार कीजिए। वे तस्वीर पर उँगली रखेंगे।", "poochhiye: \"${l.ro}\" phir intezaar keejiye. vo tasveer par ungli rakhenge.", "Ask: \"${l.en}\" Then wait. They will put a finger on the picture."),
        Line("سنیے اور تصویر میں ڈھونڈیے۔ انگلی رکھنا کافی ہے۔", "सुनिए और तस्वीर में ढूँढिए। उँगली रखना काफ़ी है।", "suniye aur tasveer mein dhoondiye. ungli rakhna kaafi hai.", "Listen, and find it in the picture. Pointing is enough."), l, pages = listOf(p.page))
    private fun talk(p: BusyPicture, l: Line) = TogetherStep("$KIND:${p.id}:${p.asks.indexOf(l)}", Doing.TALK,
        Line("پوچھیے: «${l.ur}» جو وہ کہیں، اسی پر آگے بات کیجیے۔", "पूछिए: “${l.hi}” जो वे कहें, उसी पर आगे बात कीजिए।", "poochhiye: \"${l.ro}\" jo vo kahen, usi par aage baat keejiye.", "Ask: \"${l.en}\" Then talk about whatever they say."),
        Line("جتنا کہہ سکیں کہیے۔ ایک لفظ بھی کافی ہے۔", "जितना कह सकें कहिए। एक शब्द भी काफ़ी है।", "jitna keh saken kahiye. ek lafz bhi kaafi hai.", "Say as much as you can. One word is enough."), l, pages = listOf(p.page))
    /** The same for somebody who only listens so far: the helper asks, and answers too. */
    private fun told(p: BusyPicture, l: Line) = talk(p, l).copy(
        helper = Line("پوچھیے: «${l.ur}» پھر تصویر دکھاتے ہوئے خود ہی جواب دیجیے۔", "पूछिए: “${l.hi}” फिर तस्वीर दिखाते हुए ख़ुद ही जवाब दीजिए।", "poochhiye: \"${l.ro}\" phir tasveer dikhaate hue khud hi jawaab deejiye.", "Ask: \"${l.en}\" Then answer it yourself, pointing at the picture."),
        learner = Line("سنیے اور دیکھیے۔ بولنا ضروری نہیں۔", "सुनिए और देखिए। बोलना ज़रूरी नहीं।", "suniye aur dekhiye. bolna zaroori nahin.", "Listen and look. You needn't speak."))

    /** All the questions about one picture, from "where is…" to "why…". */
    fun session(id: String, listenOnly: Boolean = false): Together {
        val p = PICTURES.first { it.id == id }
        return Together(p.finds.map { find(p, it) } + p.talks.map { if (listenOnly) told(p, it) else talk(p, it) }, tale = "$KIND:$id")
    }
    /** For the end of a session about words: something to find in [p], and something to say about it. */
    fun taste(p: BusyPicture, luck: kotlin.random.Random) = listOf(talk(p, p.finds.random(luck)), talk(p, p.talks.random(luck)))

    /** The picture to go on with: the first not yet talked about, or else the one from longest ago. */
    fun next(finished: Map<String, Long>): String {
        fun day(p: BusyPicture) = finished["$TOGETHER:$KIND:${p.id}"]
        return (PICTURES.firstOrNull { day(it) == null } ?: PICTURES.minBy { day(it)!! }).id
    }
}
