package app.guftagu

import kotlin.random.Random

/** What a step asks of the learner: to meet a word for the first time, to point at one of four pictures, to do something, to name what is shown, or to talk about a picture together.
 * In a story: to say what happens in one picture, to tell it all from the pictures, and to tell it again without them. Only when [checked] does the helper say whether they knew it. */
enum class Doing(val checked: Boolean = false) { MEET, POINT(true), DO(true), NAME(true), TALK, SEE, TELL, RECALL }

/** One thing to do with somebody beside you: what the [helper] reads and hears, what the [learner] is told, the [word] it rests on, and the drawing it is about, or null for a command. [among] are the drawings to point at, and [pages] the pictures of a story.
 * [said] is the whole sentence the word comes in, and [again] the same step in other words, for when it comes back. */
data class TogetherStep(val id: String, val part: Doing, val helper: Line, val learner: Line, val word: Line, val picture: String? = null, val among: List<String> = emptyList(), val pages: List<String> = emptyList(), val said: Line = word, val again: TogetherStep? = null) {
    /** The picture whose name is heard in this step, if any. */
    val named get() = picture.takeIf { part == Doing.MEET || part == Doing.POINT || part == Doing.NAME }?.takeIf { !id.startsWith(Sessions.SHOW) }
}

/**
 * A session for a learner and a helper who share one phone, as set out in docs/practise-with-someone.md. The helper taps whether the learner knew each step;
 * one they didn't comes back once, at the end, in other words. A word to say has its three tries at once instead, see [Tries]. Nothing is kept about the helper.
 * The helper may know no English, and the learner none of the language: all the helper needs is in Hindi and Urdu, and a learner who knows nothing yet meets each word before it is asked for.
 */
data class Together(private val queue: List<TogetherStep>, val knew: List<Line> = emptyList(), val notYet: List<Line> = emptyList(), val done: Int = 0, val tale: String = "", val tries: Tries = Tries(),
    /** The pictures whose names have been heard so far, for [PictureBook]. */
    val met: List<String> = emptyList()) {
    /** What to do now, or null when the session is over. */
    val step get() = queue.firstOrNull()
    val left get() = queue.size
    /** The pictures still to come, each once. */
    val pages get() = queue.flatMap { it.pages }.distinct()
    /** What the helper reads and the learner is told now, which changes with each try at a word. */
    val helper get() = step?.let { tries.helper(it.said) ?: it.helper }
    val learner get() = step?.let { tries.learner ?: it.learner }
    /** Whether the helper is to say how a try at a word sounded. */
    val trying get() = step?.part == Doing.NAME && !tries.over

    /** The helper heard a try at the word to be named. */
    fun tried(r: Rung) = if (trying) copy(tries = tries.tried(r)) else this
    /** Goes on from a word that has had its tries. */
    fun said() = if (step?.part == Doing.NAME && tries.over) tap(tries.best > Rung.NOT_YET) else this
    /** One tap as text: a [Rung.mark], '1' for what was known or is done with, '0' for what was not. */
    fun take(c: Char) = Rung.entries.find { it.mark == c }?.let(::tried) ?: if (tries.over) said() else tap(c == '1')

    fun tap(known: Boolean): Together {
        val s = step ?: return this
        // Meeting a word or talking about a picture is neither right nor wrong.
        if (!s.part.checked) return copy(queue = queue.drop(1), done = done + 1, met = met + listOfNotNull(s.named))
        // Only the first try says whether the word is known.
        val again = s.word in notYet
        return copy(tries = Tries(), queue = queue.drop(1) + if (!known && !again && s.part != Doing.NAME) listOf(s.again ?: s) else emptyList(),
            // One they pointed at and then couldn't say is still to be practised.
            knew = if (!known) knew - s.word else if (!again && s.word !in knew) knew + s.word else knew, notYet = if (!known && !again) notYet + s.word else notYet, done = done + 1, met = met + listOfNotNull(s.named))
    }

    companion object {
        private const val POINTS = 5; private const val DOES = 4; internal const val NAMES = 3

        /** Drawings that show one plain thing, and its name. */
        val THINGS by lazy { SITTINGS.of("things").map { it[0] to it.line(1) } }

        private fun line(ur: String, hi: String, ro: String, en: String) = Line(ur, hi, ro, en)
        /** Things to do on the spot: the word, and what to say. */
        val COMMANDS by lazy { SITTINGS.of("commands").map { it[0] to (it.line(1) to it.line(5)) } }

        /** What a learner can say from the first minute to keep things going, so that nobody has to fall back on another language. */
        val RESCUE = listOf(
            line("پھر سے کہیے", "फिर से कहिए", "phir se kahiye", "Say it again"),
            line("ذرا آہستہ", "ज़रा धीरे", "zara aahista", "A bit slower"),
            line("مجھے نہیں پتا", "मुझे नहीं पता", "mujhe nahin pata", "I don't know"),
            line("ٹھیک ہے", "ठीक है", "theek hai", "Okay"),
            line("اسے کیا کہتے ہیں؟", "इसे क्या कहते हैं?", "ise kya kehte hain?", "What is this called?"),
            line("پھر کیا ہوا؟", "फिर क्या हुआ?", "phir kya hua?", "What happened then?"),
            line("وہ لفظ ایک بار اور کہیے", "वह शब्द एक बार और कहिए", "woh shabd ek baar aur kahiye", "Say that word once more"),
            line("ایک لمحہ رکیے", "एक पल रुकिए", "ek pal rukiye", "Wait a moment"),
            line("میں سمجھ گیا", "मैं समझ गया", "main samajh gaya", "I understood"),
            line("یہ بات سمجھ نہیں آئی", "यह बात समझ नहीं आई", "yeh baat samajh nahin aayi", "I didn't catch that"),
            line("ایک بار پھر دکھائیے", "एक बार फिर दिखाइए", "ek baar phir dikhaaiye", "Show that again"),
            line("اسے کیسے کہتے ہیں؟", "इसे कैसे कहते हैं?", "ise kaise kehte hain?", "How do you say this?"),
            line("اس کا کیا مطلب ہے؟", "इसका क्या मतलब है?", "iska kya matlab hai?", "What does this mean?"),
            line("آسان الفاظ میں بتائیے", "आसान शब्दों में बताइए", "aasaan shabdon mein bataaiye", "Say it in simple words"),
            line("تھوڑا اور بتائیے", "थोड़ा और बताइए", "thoda aur bataaiye", "Tell me a bit more"),
            line("اب اگلا کرتے ہیں", "अब अगला करते हैं", "ab agla karte hain", "Now let's try the next one"),
        )
        /** For someone who knows nothing yet: a first exchange instead of a picture to talk about. */
        val HELLOS = listOf(
            "salaam" to Line("ہیلو! آپ کیسے ہیں؟", "हैलो! आप कैसे हैं?", "hello! aap kaise hain?", "Hello! How are you?") to line("میں ٹھیک ہوں", "मैं ठीक हूँ", "main theek hoon", "I'm fine"),
            "naam" to Line("آپ کا نام کیا ہے؟", "आपका नाम क्या है?", "aap ka naam kya hai?", "What is your name?") to line("میرا نام … ہے", "मेरा नाम … है", "mera naam … hai", "My name is …"))

        internal fun meet(i: PointItem, turn: Int): TogetherStep { val a = i.name(turn); val b = i.name(turn + 1)
            return TogetherStep("meet:${i.picture}", Doing.MEET,
                Line("تصویر پر انگلی رکھیے اور کہیے: «${a.ur}» پھر: «${b.ur}» دو تین بار کہیے۔", "तस्वीर पर उँगली रखिए और कहिए: “${a.hi}” फिर: “${b.hi}” दो-तीन बार कहिए।", "tasveer par ungli rakhiye aur kahiye: \"${a.ro}\" phir: \"${b.ro}\" do teen baar kahiye.", "Point at the picture and say: \"${a.en}\" Then: \"${b.en}\" Say it two or three times."),
                Line("سنیے۔ چاہیں تو ساتھ بولیے۔", "सुनिए। चाहें तो साथ बोलिए।", "suniye. chaahen to saath boliye.", "Just listen. Say it along if you like."), i.line, i.picture, said = a) }
        internal fun hello(id: String, l: Line, answer: Line) = TogetherStep("talk:$id", Doing.TALK,
            Line("پوچھیے: «${l.ur}» وہ جواب دیں گے: «${answer.ur}»۔ پھر وہ آپ سے یہی پوچھیں۔", "पूछिए: “${l.hi}” वे जवाब देंगे: “${answer.hi}”। फिर वे आपसे यही पूछें।", "poochhiye: \"${l.ro}\" vo jawaab denge: \"${answer.ro}\". phir vo aap se yahi poochhen.", "Ask: \"${l.en}\" They will answer: \"${answer.en}\" Then they ask you the same."),
            Line("جواب دیجیے، پھر یہی سوال پوچھیے۔", "जवाब दीजिए, फिर यही सवाल पूछिए।", "jawaab deejiye, phir yahi sawaal poochhiye.", "Answer with the words below. Then ask the same question back."), answer)

        /** Those of [THINGS] that speakers use the plural for, as pointing.txt has it. */
        private val MANY = setOf("friends", "rice")
        internal fun item(id: String) = PointItem(id, THINGS.first { it.first == id }.second, id in MANY)
        /** Which wording each of [ids] gets, and the one for when it comes back. No two in a row are alike.
         * There are four, and a word has two of them in one session and the other two in the next: [turn] goes up by one each time. */
        private fun ways(ids: List<String>, all: List<String>, turn: Int): List<Pair<Int, Int>> = ids.fold(emptyList()) { l, id ->
            val a = (2 * turn + all.indexOf(id)).mod(PointItem.WAYS); val b = (a + 1) % PointItem.WAYS
            l + if (l.lastOrNull()?.first == a) b to a else a to b }
        /** [step] in the first of two wordings, with the second kept for when it comes back. */
        internal fun worded(ways: Pair<Int, Int>, step: (Int) -> TogetherStep) = step(ways.first).copy(again = step(ways.second))

        internal val LISTEN = Line("سنیے اور تصویر پر انگلی رکھیے۔ بولنا ضروری نہیں۔", "सुनिए और तस्वीर पर उँगली रखिए। बोलना ज़रूरी नहीं।", "suniye aur tasveer par ungli rakhiye. bolna zaroori nahin.", "Listen, then tap the picture. You needn't speak.")
        internal fun point(i: PointItem, way: Int, among: List<String>): TogetherStep { val q = i.ask(way)
            return TogetherStep("point:${i.picture}", Doing.POINT,
                Line("کہیے: «${q.ur}» پھر انتظار کیجیے۔", "कहिए: “${q.hi}” फिर इंतज़ार कीजिए।", "kahiye: \"${q.ro}\" phir intezaar keejiye.", "Say: \"${q.en}\" Then wait."),
                LISTEN,
                i.line, i.picture, among, said = q) }
        private fun points(ids: List<String>, turn: Int, luck: Random, from: List<String> = THINGS.map { it.first }) = ids.zip(ways(ids, THINGS.map { it.first }, turn)) { id, w ->
            val among = (from.filter { it != id }.shuffled(luck).take(3) + id).shuffled(luck); worded(w) { point(item(id), it, among) } }
        /** "Stand up", "Now stand up". */
        private fun told(l: Line, way: Int): Line { val en = l.en.replaceFirstChar { it.lowercase() }
            return when (way) {
                0 -> Line("${l.ur}۔", "${l.hi}।", "${l.ro}.", "${l.en}.")
                1 -> Line("اچھا، ${l.ur}۔", "अच्छा, ${l.hi}।", "achchha, ${l.ro}.", "Okay, $en.")
                2 -> Line("اب ${l.ur}۔", "अब ${l.hi}।", "ab ${l.ro}.", "Now $en.")
                else -> Line("اچھا، اب ${l.ur}۔", "अच्छा, अब ${l.hi}।", "achchha, ab ${l.ro}.", "Okay, now $en.")
            } }
        internal fun command(id: String, w: Line, line: Line, way: Int): TogetherStep { val l = told(line, way)
            return TogetherStep("do:$id", Doing.DO,
                Line("کہیے: «${l.ur}» ضرورت ہو تو خود کر کے دکھائیے۔", "कहिए: “${l.hi}” ज़रूरत हो तो ख़ुद करके दिखाइए।", "kahiye: \"${l.ro}\" zaroorat ho to khud kar ke dikhaaiye.", "Say: \"${l.en}\" Show it yourself if you need to."),
                Line("سنیے اور ویسا ہی کیجیے۔ بولنا ضروری نہیں۔", "सुनिए और वैसा ही कीजिए। बोलना ज़रूरी नहीं।", "suniye aur vaisa hi keejiye. bolna zaroori nahin.", "Listen and do it. You needn't speak."), w, said = l) }
        private fun commands(does: List<Pair<String, Pair<Line, Line>>>, turn: Int) = does.zip(ways(does.map { it.first }, COMMANDS.map { it.first }, turn)) { (id, c), w -> worded(w) { command(id, c.first, c.second, it) } }
        internal fun name(i: PointItem, way: Int, who: Boolean): TogetherStep { val q = i.what(way, who); val a = i.name()
            return TogetherStep("name:${i.picture}", Doing.NAME,
                Line("تصویر دکھا کر پوچھیے: «${q.ur}» جواب: «${a.ur}» ایک لفظ بھی کافی ہے۔", "तस्वीर दिखाकर पूछिए: “${q.hi}” जवाब: “${a.hi}” एक शब्द भी काफ़ी है।", "tasveer dikha kar poochhiye: \"${q.ro}\" jawaab: \"${a.ro}\" ek lafz bhi kaafi hai.", "Show the picture and ask: \"${q.en}\" The answer: \"${a.en}\" One word is enough."),
                Line("بتائیے کہ یہ کیا ہے۔", "बताइए कि यह क्या है।", "bataaiye ke yeh kya hai.", "Say what this is."), i.line, i.picture, said = a) }
        private fun names(ids: List<String>, turn: Int) = ids.zip(ways(ids, THINGS.map { it.first }, turn)) { id, w -> worded(w) { name(item(id), it, who = id == "friends") } }

        /** The stories to make up from pictures, each with its pages: first our own ([Wordless]), then picture books whose pictures tell a story by themselves, the plainest first, with the pages that carry it. The book's own words stay out of the session: this story is the pair's. */
        val TALES = listOf("croc" to "02 03 04 05 06", "read" to "02 04 06 08 09", "tall" to "03 04 05 06 08 09 10", "fruit" to "02 03 04 06 11 12 13", "tom" to "02 04 05 08 11 12 13", "hippo" to "02 04 05 07 08 09").map { (id, p) -> id to p.split(" ") }
            // Between them, old tales with one drawing each: what led to it and what follows is for the two of them to say.
            .let { books -> val one = listOf("kachhua", "kuan", "khoonti", "bagla", "mendhak", "gauraiya", "chaal", "oont").map { it to emptyList<String>() }; Wordless.STORIES.map { it.id to it.pages } + books.take(2) + one[0] + books[2] + one[1] + books[3] + one[2] + books[4] + one[3] + books[5] + one.drop(4) }
        /** To ask for a word in the middle of a story. */
        val ASK = line("اسے کیا کہتے ہیں؟", "इसे क्या कहते हैं?", "ise kya kehte hain?", "What is this called?")
        private val NOW = Line("یہاں کیا ہو رہا ہے؟", "यहाँ क्या हो रहा है?", "yahaan kya ho raha hai?", "What is happening here?")
        private val THEN = Line("پھر کیا ہوا؟", "फिर क्या हुआ?", "phir kya hua?", "And then what happened?")
        private val BEFORE = Line("اس سے پہلے کیا ہوا ہوگا؟", "इससे पहले क्या हुआ होगा?", "isse pehle kya hua hoga?", "What do you think happened before this?")
        private val AFTER = Line("اب آگے کیا ہوگا؟", "अब आगे क्या होगा?", "ab aage kya hoga?", "What will happen next?")
        /** The story to go on with: the first not yet told, or else the one told longest ago. */
        fun nextTale(finished: Map<String, Long>): String = (TALES.firstOrNull { "$TOGETHER:${it.first}" !in finished } ?: TALES.minBy { finished.getValue("$TOGETHER:${it.first}") }).first

        /** A four-panel wordless everyday situation comic strip, with an opening helper cue. */
        data class Strip(val id: String, val title: String, val helper: Line)

        /** The original South-Asia-native wordless everyday situations (strips/<id>-01..04.jpg). */
        val STRIPS by lazy { SITTINGS.of("strips").map { Strip(it[0], it[1], it.line(2)) } }

        private val NEXT_PANEL = Line("پھر کیا ہوا؟ یہاں لوگ کیا کہیں گے؟", "फिर क्या हुआ? यहाँ लोग क्या कहेंगे?", "phir kya hua? yahaan log kya kahenge?", "And then what happened? What would someone say here?")

        /** The everyday situation strip to go on with: first unfinished, else oldest. */
        fun nextStrip(finished: Map<String, Long>): String = (STRIPS.firstOrNull { "$TOGETHER:strip:${it.id}" !in finished } ?: STRIPS.minBy { finished.getValue("$TOGETHER:strip:${it.id}") }).id

        /** A few strips to offer at first: the one [chosen], then those not done together yet, then the rest. */
        fun someStrips(finished: Map<String, Long>, chosen: String, many: Int = 8): List<Strip> =
            STRIPS.sortedBy { if (it.id == chosen) -1L else finished["$TOGETHER:strip:${it.id}"] ?: 0L }.take(many)

        /** A four-panel wordless everyday situation: talk through each panel, then optionally retell with and without the pictures. Without [tells] it ends after the last picture. */
        fun situation(id: String, listenOnly: Boolean = false, tells: Boolean = true): Together {
            val strip = STRIPS.first { it.id == id }
            val pages = (1..4).map { "strips/$id-0$it.jpg" }
            val learnerCue = if (listenOnly)
                Line("سنیے کہ رہنما کیا بتا رہے ہیں اور لوگ کیا کہتے ہیں۔ بولنا ضروری نہیں۔", "सुनिए कि रहनुमा क्या बता रहे हैं और लोग क्या कहते हैं। बोलना ज़रूरी नहीं।", "suniye ke rehnuma kya bata rahe hain aur log kya kehte hain. bolna zaroori nahin.", "Listen as your guide tells what happens and what people say. You needn't speak.")
            else
                Line("جو دکھے اور جو لوگ کہیں، وہ کہیے۔ ایک لفظ بھی کافی ہے۔", "जो दिखे और जो लोग कहें, वह कहिए। एक शब्द भी काफ़ी है।", "jo dikhe aur jo log kahen, vo kahiye. ek lafz bhi kaafi hai.", "Say what happens and what someone would say. One word is enough.")
            val seeSteps = pages.mapIndexed { i, p ->
                val q = if (i == 0) strip.helper else NEXT_PANEL
                val helperCue = if (listenOnly)
                    Line("پہلے کہیے: «${q.ur}» پھر خود سنائیے کہ یہاں کیا ہو رہا ہے اور لوگ کیا کہتے ہیں۔", "पहले कहिए: “${q.hi}” फिर ख़ुद सुनाइए कि यहाँ क्या हो रहा है और लोग क्या कहते हैं।", "pehle kahiye: \"${q.ro}\" phir khud sunaaiye ke yahaan kya ho raha hai aur log kya kehte hain.", "Start with: \"${q.en}\" Then narrate what is happening and what people say here.")
                else
                    Line("پوچھیے: «${q.ur}» پھر خود بھی فطری جواب بتائیے۔", "पूछिए: “${q.hi}” फिर ख़ुद भी सीधा जवाब बताइए।", "poochhiye: \"${q.ro}\" phir khud bhi seedha jawaab bataaiye.", "Ask: \"${q.en}\" Then share a natural line too.")
                TogetherStep("see:strip:$id:$i", Doing.SEE, helperCue, learnerCue, q, pages = listOf(p))
            }
            if (listenOnly || !tells) return Together(seeSteps, tale = "strip:$id")
            val retell = listOf(
                TogetherStep("tell:strip:$id", Doing.TELL,
                    Line("اب وہ پوری کہانی سنائیں گے۔ آپ بس سنیے۔", "अब वे पूरी कहानी सुनाएँगे। आप बस सुनिए।", "ab vo poori kahaani sunaayenge. aap bas suniye.", "Now they will tell the whole story. You just listen."),
                    Line("اب پوری کہانی سنائیے، تصویریں دیکھتے ہوئے۔", "अब पूरी कहानी सुनाइए, तस्वीरें देखते हुए।", "ab poori kahaani sunaaiye, tasveeren dekhte hue.", "Now tell the whole story, picture by picture."), THEN, pages = pages),
                TogetherStep("recall:strip:$id", Doing.RECALL,
                    Line("ایک بار اور، تصویروں کے بغیر۔ آخر میں ان کا کوئی ایک جملہ چنیے اور پوچھیے: «اسے اور کیسے کہیں گے؟»", "एक बार और, तस्वीरों के बिना। अंत में उनका कोई एक वाक्य चुनिए और पूछिए: “इसे और कैसे कहेंगे?”", "ek baar aur, tasveeron ke baghair. aakhir mein un ka koi ek jumla chuniye aur poochhiye: \"ise aur kaise kahenge?\"", "Once more, without the pictures. At the end, pick one thing they said and ask: \"How else would you say that?\""),
                    Line("ایک بار اور سنائیے، تصویریں دیکھے بغیر۔", "एक बार और सुनाइए, तस्वीरें देखे बिना।", "ek baar aur sunaaiye, tasveeren dekhe baghair.", "Tell it once more, without looking at the pictures."), THEN, pages = pages),
            )
            return Together(seeSteps + retell, tale = "strip:$id")
        }

        /** A story built by the two of them: first what happens in each picture, then all of it, and then once more without the pictures. */
        fun story(tale: String): Together {
            val asks = Wordless.STORIES.find { it.id == tale }?.asks
            val pages = TALES.first { it.first == tale }.second.map { "${if (asks != null) "wordless" else "books"}/$tale-$it.jpg" }
            if (pages.isEmpty()) return drawn(tale)
            return Together(pages.mapIndexed { i, p -> val q = asks?.get(i) ?: if (i == 0) NOW else THEN
                TogetherStep("see:$tale:$i", Doing.SEE, Line("پوچھیے: «${q.ur}» پھر آپ بھی ایک دو جملوں میں بتائیے۔", "पूछिए: “${q.hi}” फिर आप भी एक-दो वाक्यों में बताइए।", "poochhiye: \"${q.ro}\" phir aap bhi ek do jumlon mein bataaiye.", "Ask: \"${q.en}\" Then say it yourself too, in a line or two."),
                    Line("جو دکھے، وہ کہیے۔ ایک لفظ بھی کافی ہے۔", "जो दिखे, वह कहिए। एक शब्द भी काफ़ी है।", "jo dikhe, vo kahiye. ek lafz bhi kaafi hai.", "Say what you see. One word is enough."), q, pages = listOf(p)) } +
                TogetherStep("tell:$tale", Doing.TELL, Line("اب وہ پوری کہانی سنائیں گے۔ آپ بس سنیے۔", "अब वे पूरी कहानी सुनाएँगे। आप बस सुनिए।", "ab vo poori kahaani sunaayenge. aap bas suniye.", "Now they will tell the whole story. You just listen."),
                    Line("اب پوری کہانی سنائیے، تصویریں دیکھتے ہوئے۔", "अब पूरी कहानी सुनाइए, तस्वीरें देखते हुए।", "ab poori kahaani sunaaiye, tasveeren dekhte hue.", "Now tell the whole story, picture by picture."), THEN, pages = pages) +
                TogetherStep("recall:$tale", Doing.RECALL, Line("ایک بار اور، تصویروں کے بغیر۔ آخر میں ان کا کوئی ایک جملہ چنیے اور پوچھیے: «اسے اور کیسے کہیں گے؟»", "एक बार और, तस्वीरों के बिना। अंत में उनका कोई एक वाक्य चुनिए और पूछिए: “इसे और कैसे कहेंगे?”", "ek baar aur, tasveeron ke baghair. aakhir mein un ka koi ek jumla chuniye aur poochhiye: \"ise aur kaise kahenge?\"", "Once more, without the pictures. At the end, pick one thing they said and ask: \"How else would you say that?\""),
                    Line("ایک بار اور سنائیے، تصویریں دیکھے بغیر۔", "एक बार और सुनाइए, तस्वीरें देखे बिना।", "ek baar aur sunaaiye, tasveeren dekhe baghair.", "Tell it once more, without looking at the pictures."), THEN, pages = pages), tale = tale)
        }

        /** The same from one drawing: what happens in it, what came before, and what comes next. */
        private fun drawn(tale: String): Together {
            val one = listOf("covers/$tale.jpg")
            return Together(listOf(NOW, BEFORE, AFTER).mapIndexed { i, q ->
                TogetherStep("see:$tale:$i", Doing.SEE, Line("پوچھیے: «${q.ur}» پھر آپ بھی ایک دو جملوں میں بتائیے۔", "पूछिए: “${q.hi}” फिर आप भी एक-दो वाक्यों में बताइए।", "poochhiye: \"${q.ro}\" phir aap bhi ek do jumlon mein bataaiye.", "Ask: \"${q.en}\" Then say it yourself too, in a line or two."),
                    if (i == 0) Line("جو دکھے، وہ کہیے۔ ایک لفظ بھی کافی ہے۔", "जो दिखे, वह कहिए। एक शब्द भी काफ़ी है।", "jo dikhe, vo kahiye. ek lafz bhi kaafi hai.", "Say what you see. One word is enough.")
                    else Line("جو آپ کو لگے، وہ کہیے۔ ایک لفظ بھی کافی ہے۔", "जो आपको लगे, वह कहिए। एक शब्द भी काफ़ी है।", "jo aap ko lage, vo kahiye. ek lafz bhi kaafi hai.", "Say what you think. One word is enough."), q, pages = one) } +
                TogetherStep("tell:$tale", Doing.TELL, Line("اب وہ پوری کہانی سنائیں گے۔ آپ بس سنیے۔", "अब वे पूरी कहानी सुनाएँगे। आप बस सुनिए।", "ab vo poori kahaani sunaayenge. aap bas suniye.", "Now they will tell the whole story. You just listen."),
                    Line("اب پوری کہانی سنائیے: پہلے کیا ہوا، پھر یہ، اور آخر میں کیا ہوا۔", "अब पूरी कहानी सुनाइए: पहले क्या हुआ, फिर यह, और अंत में क्या हुआ।", "ab poori kahaani sunaaiye: pehle kya hua, phir yeh, aur aakhir mein kya hua.", "Now tell the whole story: what came first, then this, and how it ended."), THEN, pages = one) +
                TogetherStep("recall:$tale", Doing.RECALL, Line("ایک بار اور، تصویر کے بغیر۔ آخر میں ان کا کوئی ایک جملہ چنیے اور پوچھیے: «اسے اور کیسے کہیں گے؟»", "एक बार और, तस्वीर के बिना। अंत में उनका कोई एक वाक्य चुनिए और पूछिए: “इसे और कैसे कहेंगे?”", "ek baar aur, tasveer ke baghair. aakhir mein un ka koi ek jumla chuniye aur poochhiye: \"ise aur kaise kahenge?\"", "Once more, without the picture. At the end pick one of their sentences and ask: \"How else could you say it?\""),
                    Line("ایک بار اور سنائیے، تصویر دیکھے بغیر۔", "एक बार और सुनाइए, तस्वीर देखे बिना।", "ek baar aur sunaaiye, tasveer dekhe baghair.", "Tell it once more, without looking at the picture."), THEN, pages = one), tale = tale)
        }

        /** What a session is about, most needed first: words that are new or not known yet, then the rest as [seed] has it. Kept for as long as the session lasts, since what it teaches changes the answer. */
        fun choose(store: Store, seed: Int): List<String> {
            val luck = Random(seed); fun known(w: Line) = Content.words(w.ur).minOf { store.words[it]?.sure ?: 0f }
            return THINGS.shuffled(luck).sortedBy { known(it.second) }.take(POINTS).map { it.first } + COMMANDS.shuffled(luck).sortedBy { known(it.second.first) }.take(DOES).map { it.first }
        }

        /** The session about what was [chosen]: pictures to point at, things to do, some of the same pictures to name, and a busy picture with two questions about it.
         * Someone who knows [none] of the language meets four pictures first, is asked only about those, and ends with a greeting.
         * [say] are the things to name, which they know from an earlier session: see [Sayable.things]. What is new today is only listened to.
         * [seed] also turns the wording: with a [seed] one higher, every sentence about a picture or a thing to do is another one.
         * When [listenOnly] is true, speaking steps (NAME, TALK) are left out. */
        fun plan(chosen: List<String>, seed: Int, none: Boolean = false, listenOnly: Boolean = false, say: List<String> = emptyList()): Together {
            val luck = Random(seed); val things = chosen.take(POINTS).filter { id -> THINGS.any { it.first == id } }; val does = chosen.drop(POINTS).map { id -> COMMANDS.first { it.first == id } }
            if (none) { val four = things.take(4)
                val input = four.map { meet(item(it), seed) } + points(four.shuffled(luck), seed, luck, four) + commands(does.take(3), seed)
                val output = if (listenOnly) emptyList() else HELLOS.map { (q, answer) -> hello(q.first, q.second, answer) }
                return Together(input + output).saying(if (listenOnly) emptyList() else say, seed) }
            val input = points(things, seed, luck) + commands(does, seed)
            val output = if (listenOnly) emptyList() else Busy.taste(Busy.PICTURES.random(luck), luck)
            return Together(input + output).saying(if (listenOnly) emptyList() else say, seed)
        }
    }

    /** The same session with [ids] to name, before the talking at the end and in place of any it had. Those that aren't in [THINGS] are left out. */
    fun saying(ids: List<String>, seed: Int): Together {
        val names = names(ids.distinct().filter { id -> THINGS.any { it.first == id } }.take(NAMES), seed); val rest = queue.filter { it.part != Doing.NAME }
        val at = rest.indexOfFirst { it.part == Doing.TALK }.let { if (it < 0) rest.size else it }
        return copy(queue = rest.take(at) + names + rest.drop(at))
    }

    /** Tells [store] what the learner knew, for [Lexicon]. A person beside them saw it, so it counts for more than a guess from a recording. */
    fun keep(store: Store, common: Map<String, Int>) { knew.forEach { Lexicon.shown(store, common, it, 1f) }; notYet.forEach { Lexicon.shown(store, common, it, -1.5f) }; store.finish(TOGETHER); if (tale.isNotEmpty()) store.finish("$TOGETHER:$tale"); LookBack.met(store) }
}
/** What a session is called among the things done. */
const val TOGETHER = "together"
