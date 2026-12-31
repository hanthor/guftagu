package app.guftagu

import kotlin.random.Random

/** What a step asks of the learner: to meet a word for the first time, to point at one of four pictures, to do something, to name what is shown, or to talk about a picture together.
 * In a story: to say what happens in one picture, to tell it all from the pictures, and to tell it again without them. Only when [checked] does the helper say whether they knew it. */
enum class Doing(val checked: Boolean = false) { MEET, POINT(true), DO(true), NAME(true), TALK, SEE, TELL, RECALL }

/** One thing to do with somebody beside you: what the [helper] reads and hears, what the [learner] is told, the [word] it rests on, and the drawing it is about, or null for a command. [among] are the drawings to point at, and [pages] the pictures of a story.
 * [said] is the whole sentence the word comes in, and [again] the same step in other words, for when it comes back. */
data class TogetherStep(val id: String, val part: Doing, val helper: Line, val learner: Line, val word: Line, val picture: String? = null, val among: List<String> = emptyList(), val pages: List<String> = emptyList(), val said: Line = word, val again: TogetherStep? = null)

/**
 * A session for a learner and a helper who share one phone, as set out in docs/practise-with-someone.md. The helper taps whether the learner knew each step;
 * one they didn't comes back once, at the end, in other words. Nothing is kept about the helper.
 * The helper may know no English, and the learner none of the language: all the helper needs is in Hindi and Urdu, and a learner who knows nothing yet meets each word before it is asked for.
 */
data class Together(private val queue: List<TogetherStep>, val knew: List<Line> = emptyList(), val notYet: List<Line> = emptyList(), val done: Int = 0, val tale: String = "") {
    /** What to do now, or null when the session is over. */
    val step get() = queue.firstOrNull()
    val left get() = queue.size
    /** The pictures still to come, each once. */
    val pages get() = queue.flatMap { it.pages }.distinct()

    fun tap(known: Boolean): Together {
        val s = step ?: return this
        // Meeting a word or talking about a picture is neither right nor wrong.
        if (!s.part.checked) return copy(queue = queue.drop(1), done = done + 1)
        // Only the first try says whether the word is known.
        val again = s.word in notYet
        return copy(queue = queue.drop(1) + if (!known && !again) listOf(s.again ?: s) else emptyList(),
            knew = if (known && !again && s.word !in knew) knew + s.word else knew, notYet = if (!known && !again) notYet + s.word else notYet, done = done + 1)
    }

    companion object {
        private const val POINTS = 5; private const val DOES = 4; private const val NAMES = 3; private const val TALKS = 2

        /** Drawings that show one plain thing, and its name. */
        val THINGS = listOf(
            "chai" to Line("چائے", "चाय", "chaai", "tea"), "home" to Line("گھر", "घर", "ghar", "a house"), "rain" to Line("بارش", "बारिश", "baarish", "rain"), "food" to Line("کھانا", "खाना", "khaana", "food"),
            "letter" to Line("خط", "ख़त", "khat", "a letter"), "taxi" to Line("گاڑی", "गाड़ी", "gaari", "a car"), "bazaar" to Line("دکان", "दुकान", "dukaan", "a shop"), "friends" to Line("دوست", "दोस्त", "dost", "friends"),
            "farewell" to Line("ٹرین", "ट्रेन", "tren", "a train"), "calls" to Line("فون", "फ़ोन", "fon", "a phone"), "stories" to Line("کتاب", "किताब", "kitaab", "a book"), "world" to Line("ٹی وی", "टीवी", "tee-vee", "a television"),
            "poetry" to Line("پھول", "फूल", "phool", "a flower"), "leaving" to Line("دروازہ", "दरवाज़ा", "darwaaza", "a door"), "nature" to Line("کشتی", "कश्ती", "kashti", "a boat"), "tale" to Line("پہاڑ", "पहाड़", "pahaar", "a mountain"),
            "health" to Line("دوا", "दवा", "dawa", "medicine"), "other" to Line("پتنگ", "पतंग", "patang", "a kite"), "words" to Line("کاپی", "कॉपी", "kaapi", "a notebook"),
            "water" to Line("پانی", "पानी", "paani", "water"), "milk" to Line("دودھ", "दूध", "doodh", "milk"), "bread" to Line("روٹی", "रोटी", "roti", "bread"),
            "rice" to Line("چاول", "चावल", "chaawal", "rice"), "fruit" to Line("پھل", "फल", "phal", "fruit"), "mango" to Line("آم", "आम", "aam", "a mango"),
            "apple" to Line("سیب", "सेब", "seb", "an apple"), "potato" to Line("آلو", "आलू", "aaloo", "a potato"), "onion" to Line("پیاز", "प्याज़", "pyaaz", "an onion"),
            "egg" to Line("انڈا", "अंडा", "anda", "an egg"), "plate" to Line("پلیٹ", "प्लेट", "plet", "a plate"), "spoon" to Line("چمچ", "चम्मच", "chammach", "a spoon"),
            "pot" to Line("برتن", "बर्तन", "bartan", "a pot"), "table" to Line("میز", "मेज़", "mez", "a table"), "chair" to Line("کرسی", "कुर्सी", "kursi", "a chair"),
            "bed" to Line("بستر", "बिस्तर", "bistar", "a bed"), "bag" to Line("بیگ", "बैग", "baig", "a bag"), "glasses" to Line("چشمہ", "चश्मा", "chashma", "glasses"),
            "pen" to Line("قلم", "क़लम", "qalam", "a pen"), "sun" to Line("سورج", "सूरज", "sooraj", "the sun"), "moon" to Line("چاند", "चाँद", "chaand", "the moon"),
            "bus" to Line("بس", "बस", "bus", "a bus"), "bike" to Line("سائیکل", "साइकिल", "saikil", "a bicycle"), "bird" to Line("چڑیا", "चिड़िया", "chidiya", "a bird"),
            "fish" to Line("مچھلی", "मछली", "machhli", "a fish"), "cat" to Line("بلی", "बिल्ली", "billi", "a cat"), "cow" to Line("گائے", "गाय", "gaay", "a cow"),
            "river" to Line("ندی", "नदी", "nadi", "a river"), "school" to Line("اسکول", "स्कूल", "school", "a school"))

        private fun line(ur: String, hi: String, ro: String, en: String) = Line(ur, hi, ro, en)
        /** Things to do on the spot: the word, and what to say. */
        val COMMANDS = listOf(
            "stand" to (Line("اٹھنا", "उठना", "uthna", "to stand up") to line("اٹھیے", "उठिए", "uthiye", "Stand up")),
            "sit" to (Line("بیٹھنا", "बैठना", "baithna", "to sit down") to line("بیٹھیے", "बैठिए", "baithiye", "Sit down")),
            "hand" to (Line("ہاتھ", "हाथ", "haath", "a hand") to line("اپنا ہاتھ اٹھائیے", "अपना हाथ उठाइए", "apna haath uthaaiye", "Raise your hand")),
            "eyes" to (Line("آنکھیں", "आँखें", "aankhen", "eyes") to line("آنکھیں بند کیجیے", "आँखें बंद कीजिए", "aankhen band keejiye", "Close your eyes")),
            "clap" to (Line("تالی", "ताली", "taali", "a clap") to line("تالی بجائیے", "ताली बजाइए", "taali bajaaiye", "Clap your hands")),
            "door" to (Line("دروازہ", "दरवाज़ा", "darwaaza", "a door") to line("دروازے کی طرف دیکھیے", "दरवाज़े की तरफ़ देखिए", "darwaaze ki taraf dekhiye", "Look at the door")),
            "head" to (Line("سر", "सर", "sar", "a head") to line("اپنے سر پر ہاتھ رکھیے", "अपने सर पर हाथ रखिए", "apne sar par haath rakhiye", "Put your hand on your head")),
            "ear" to (Line("کان", "कान", "kaan", "an ear") to line("اپنا کان پکڑیے", "अपना कान पकड़िए", "apna kaan pakariye", "Hold your ear")),
            "laugh" to (Line("ہنسنا", "हँसना", "hansna", "to laugh") to line("ذرا ہنسیے", "ज़रा हँसिए", "zara hansiye", "Laugh a little")),
            "above" to (Line("اوپر", "ऊपर", "oopar", "up") to line("اوپر دیکھیے", "ऊपर देखिए", "oopar dekhiye", "Look up")),
            "below" to (Line("نیچے", "नीचे", "neeche", "down") to line("نیچے دیکھیے", "नीचे देखिए", "neeche dekhiye", "Look down")),
            "right" to (Line("دائیں", "दाएँ", "daaen", "right") to line("دائیں ہاتھ سے اشارہ کیجیے", "दाएँ हाथ से इशारा कीजिए", "daaen haath se ishaara keejiye", "Point with your right hand")),
            "three" to (Line("تین", "तीन", "teen", "three") to line("تین انگلیاں دکھائیے", "तीन उँगलियाँ दिखाइए", "teen ungliyaan dikhaaiye", "Show three fingers")),
            "phone" to (Line("دینا", "देना", "dena", "to give") to line("مجھے کوئی چیز دیجیے", "मुझे कोई चीज़ दीजिए", "mujhe koi cheez deejiye", "Give me something")),
            "left" to (Line("بائیں", "बाएँ", "baaen", "left") to line("بائیں طرف دیکھیے", "बाएँ तरफ़ देखिए", "baaen taraf dekhiye", "Look to the left")),
            "two" to (Line("دو", "दो", "do", "two") to line("دو انگلیاں دکھائیے اور تالی بجائیے", "दो उँगलियाँ दिखाइए और ताली बजाइए", "do ungliyaan dikhaaiye aur taali bajaaiye", "Show two fingers and clap")),
            "five" to (Line("پانچ", "पाँच", "paanch", "five") to line("پانچ انگلیاں دکھائیے", "पाँच उँगलियाँ दिखाइए", "paanch ungliyaan dikhaaiye", "Show five fingers")),
            "ten" to (Line("دس", "दस", "das", "ten") to line("دس تک گنیے", "दस तक गिनिए", "das tak giniye", "Count to ten")),
            "front" to (Line("سامنے", "सामने", "saamne", "in front") to line("سامنے دیکھیے، پیچھے مت دیکھیے", "सामने देखिए, पीछे मत देखिए", "saamne dekhiye, peechhe mat dekhiye", "Look ahead, don't look back")),
            "back" to (Line("پیچھے", "पीछे", "peechhe", "behind") to line("ذرا پیچھے دیکھیے", "ज़रा पीछे देखिए", "zara peechhe dekhiye", "Look behind you")),
            "inside" to (Line("اندر", "अंदर", "andar", "inside") to line("ہاتھ اندر رکھیے", "हाथ अंदर रखिए", "haath andar rakhiye", "Put your hand inside")),
            "outside" to (Line("باہر", "बाहर", "baahar", "outside") to line("باہر کی طرف اشارہ کیجیے", "बाहर की तरफ़ इशारा कीजिए", "baahar ki taraf ishaara keejiye", "Point toward the outside")),
            "walk" to (Line("چلنا", "चलना", "chalna", "to walk") to line("تھوڑا آگے چلیے اور رکیے", "थोड़ा आगे चलिए और रुकिए", "thoda aage chaliye aur rukiye", "Walk forward a little and stop")),
            "stop" to (Line("رکنا", "रुकना", "rukna", "to stop") to line("وہیں رکیے، ہلیے مت", "वहीं रुकिए, हिलिए मत", "waheen rukiye, hiliye mat", "Stop right there, don't move")),
            "come" to (Line("آنا", "आना", "aana", "to come") to line("ذرا پاس آئیے", "ज़रा पास आइए", "zara paas aaiye", "Come a little closer")),
            "go" to (Line("جانا", "जाना", "jaana", "to go") to line("اٹھیے اور دروازے کے پاس جائیے", "उठिए और दरवाज़े के पास जाइए", "uthiye aur darwaaze ke paas jaaiye", "Stand up and go near the door")),
            "take" to (Line("لینا", "लेना", "lena", "to take") to line("یہ چیز لیجیے", "यह चीज़ लीजिए", "yeh cheez leejiye", "Take this")),
            "keep" to (Line("رکھنا", "रखना", "rakhna", "to put down") to line("اسے نیچے رکھیے", "इसे नीचे रखिए", "ise neeche rakhiye", "Put it down")),
            "drink" to (Line("پینا", "पीना", "peena", "to drink") to line("پانی پینے کا اشارہ کیجیے", "पानी पीने का इशारा कीजिए", "paani peene ka ishaara keejiye", "Pretend to drink water")),
            "eat" to (Line("کھانا", "खाना", "khaana", "to eat") to line("کھانا کھانے کا اشارہ کیجیے", "खाना खाने का इशारा कीजिए", "khaana khaane ka ishaara keejiye", "Pretend to eat food")),
            "write" to (Line("لکھنا", "लिखना", "likhna", "to write") to line("ہوا میں اپنا نام لکھیے", "हवा में अपना नाम लिखिए", "hawa mein apna naam likhiye", "Write your name in the air")),
            "sleep" to (Line("سونا", "सोना", "sona", "to sleep") to line("آنکھیں بند کر کے سونے کا اشارہ کیجیے، ہنسیے مت", "आँखें बंद करके सोने का इशारा कीजिए, हँसिए मत", "aankhen band karke sone ka ishaara keejiye, hansiye mat", "Close your eyes and pretend to sleep, don't laugh")))

        /** Drawings with enough in them to talk about, and what the helper may ask. */
        val SCENES = listOf(
            "bazaar" to Line("یہاں کیا کیا بک رہا ہے؟ آپ کیا خریدیں گے؟", "यहाँ क्या-क्या बिक रहा है? आप क्या ख़रीदेंगे?", "yahaan kya kya bik raha hai? aap kya khareedenge?", "What is being sold here? What will you buy?"),
            "home" to Line("گھر میں کون رہتا ہوگا؟ آپ کا گھر کیسا ہے؟", "घर में कौन रहता होगा? आपका घर कैसा है?", "ghar mein kaun rehta hoga? aap ka ghar kaisa hai?", "Who might live in the house? What is your home like?"),
            "rain" to Line("موسم کیسا ہے؟ بارش میں آپ کیا کرتے ہیں؟", "मौसम कैसा है? बारिश में आप क्या करते हैं?", "mausam kaisa hai? baarish mein aap kya karte hain?", "What is the weather like? What do you do in the rain?"),
            "farewell" to Line("یہ ٹرین کہاں جا رہی ہے؟ آپ کہاں جانا چاہتے ہیں؟", "यह ट्रेन कहाँ जा रही है? आप कहाँ जाना चाहते हैं?", "yeh tren kahaan ja rahi hai? aap kahaan jaana chaahte hain?", "Where is this train going? Where do you want to go?"),
            "food" to Line("پلیٹ میں کیا کیا ہے؟ آپ کو کھانے میں کیا پسند ہے؟", "प्लेट में क्या-क्या है? आपको खाने में क्या पसंद है?", "plet mein kya kya hai? aap ko khaane mein kya pasand hai?", "What is on the plate? What do you like to eat?"),
            "friends" to Line("یہ دونوں کون ہیں؟ آپ کا سب سے اچھا دوست کون ہے؟", "ये दोनों कौन हैं? आपका सबसे अच्छा दोस्त कौन है?", "ye donon kaun hain? aap ka sab se achchha dost kaun hai?", "Who are these two? Who is your best friend?"),
            "leaving" to Line("یہ آدمی کہاں جا رہا ہوگا؟ بیگ میں کیا ہوگا؟", "यह आदमी कहाँ जा रहा होगा? बैग में क्या होगा?", "yeh aadmi kahaan ja raha hoga? baig mein kya hoga?", "Where might this person be going? What might be in the bag?"),
            "city" to Line("یہ جگہ کیسی ہے؟ آپ کے شہر میں کیا دیکھنے لائق ہے؟", "यह जगह कैसी है? आपके शहर में क्या देखने लायक़ है?", "yeh jagah kaisi hai? aap ke shahar mein kya dekhne laayaq hai?", "What is this place like? What is worth seeing in your city?"))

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

        private fun meet(id: String, turn: Int): TogetherStep { val i = item(id); val a = i.name(turn); val b = i.name(turn + 1)
            return TogetherStep("meet:$id", Doing.MEET,
                Line("تصویر پر انگلی رکھیے اور کہیے: «${a.ur}» پھر: «${b.ur}» دو تین بار کہیے۔", "तस्वीर पर उँगली रखिए और कहिए: “${a.hi}” फिर: “${b.hi}” दो-तीन बार कहिए।", "tasveer par ungli rakhiye aur kahiye: \"${a.ro}\" phir: \"${b.ro}\" do teen baar kahiye.", "Point at the picture and say: \"${a.en}\" Then: \"${b.en}\" Say it two or three times."),
                Line("سنیے۔ چاہیں تو ساتھ بولیے۔", "सुनिए। चाहें तो साथ बोलिए।", "suniye. chaahen to saath boliye.", "Just listen. Say it along if you like."), i.line, id, said = a) }
        private fun hello(id: String, l: Line, answer: Line) = TogetherStep("talk:$id", Doing.TALK,
            Line("پوچھیے: «${l.ur}» وہ جواب دیں گے: «${answer.ur}»۔ پھر وہ آپ سے یہی پوچھیں۔", "पूछिए: “${l.hi}” वे जवाब देंगे: “${answer.hi}”। फिर वे आपसे यही पूछें।", "poochhiye: \"${l.ro}\" vo jawaab denge: \"${answer.ro}\". phir vo aap se yahi poochhen.", "Ask: \"${l.en}\" They will answer: \"${answer.en}\" Then they ask you the same."),
            Line("جواب دیجیے، پھر یہی سوال پوچھیے۔", "जवाब दीजिए, फिर यही सवाल पूछिए।", "jawaab deejiye, phir yahi sawaal poochhiye.", "Answer with the words below. Then ask the same question back."), answer)

        /** Those of [THINGS] that speakers use the plural for, as pointing.txt has it. */
        private val MANY = setOf("friends", "rice")
        private fun item(id: String) = PointItem(id, THINGS.first { it.first == id }.second, id in MANY)
        /** Which wording each of [ids] gets, and the one for when it comes back. No two in a row are alike.
         * There are four, and a word has two of them in one session and the other two in the next: [turn] goes up by one each time. */
        private fun ways(ids: List<String>, all: List<String>, turn: Int): List<Pair<Int, Int>> = ids.fold(emptyList()) { l, id ->
            val a = (2 * turn + all.indexOf(id)).mod(PointItem.WAYS); val b = (a + 1) % PointItem.WAYS
            l + if (l.lastOrNull()?.first == a) b to a else a to b }
        /** [step] in the first of two wordings, with the second kept for when it comes back. */
        private fun worded(ways: Pair<Int, Int>, step: (Int) -> TogetherStep) = step(ways.first).copy(again = step(ways.second))

        private fun point(id: String, way: Int, among: List<String>): TogetherStep { val i = item(id); val q = i.ask(way)
            return TogetherStep("point:$id", Doing.POINT,
                Line("کہیے: «${q.ur}» پھر انتظار کیجیے۔", "कहिए: “${q.hi}” फिर इंतज़ार कीजिए।", "kahiye: \"${q.ro}\" phir intezaar keejiye.", "Say: \"${q.en}\" Then wait."),
                Line("سنیے اور تصویر پر انگلی رکھیے۔ بولنا ضروری نہیں۔", "सुनिए और तस्वीर पर उँगली रखिए। बोलना ज़रूरी नहीं।", "suniye aur tasveer par ungli rakhiye. bolna zaroori nahin.", "Listen, then tap the picture. You needn't speak."),
                i.line, id, among, said = q) }
        private fun points(ids: List<String>, turn: Int, luck: Random, from: List<String> = THINGS.map { it.first }) = ids.zip(ways(ids, THINGS.map { it.first }, turn)) { id, w ->
            val among = (from.filter { it != id }.shuffled(luck).take(3) + id).shuffled(luck); worded(w) { point(id, it, among) } }
        /** "Stand up", "Now stand up". */
        private fun told(l: Line, way: Int): Line { val en = l.en.replaceFirstChar { it.lowercase() }
            return when (way) {
                0 -> Line("${l.ur}۔", "${l.hi}।", "${l.ro}.", "${l.en}.")
                1 -> Line("اچھا، ${l.ur}۔", "अच्छा, ${l.hi}।", "achchha, ${l.ro}.", "Okay, $en.")
                2 -> Line("اب ${l.ur}۔", "अब ${l.hi}।", "ab ${l.ro}.", "Now $en.")
                else -> Line("اچھا، اب ${l.ur}۔", "अच्छा, अब ${l.hi}।", "achchha, ab ${l.ro}.", "Okay, now $en.")
            } }
        private fun command(id: String, w: Line, line: Line, way: Int): TogetherStep { val l = told(line, way)
            return TogetherStep("do:$id", Doing.DO,
                Line("کہیے: «${l.ur}» ضرورت ہو تو خود کر کے دکھائیے۔", "कहिए: “${l.hi}” ज़रूरत हो तो ख़ुद करके दिखाइए।", "kahiye: \"${l.ro}\" zaroorat ho to khud kar ke dikhaaiye.", "Say: \"${l.en}\" Show it yourself if you need to."),
                Line("سنیے اور ویسا ہی کیجیے۔ بولنا ضروری نہیں۔", "सुनिए और वैसा ही कीजिए। बोलना ज़रूरी नहीं।", "suniye aur vaisa hi keejiye. bolna zaroori nahin.", "Listen and do it. You needn't speak."), w, said = l) }
        private fun commands(does: List<Pair<String, Pair<Line, Line>>>, turn: Int) = does.zip(ways(does.map { it.first }, COMMANDS.map { it.first }, turn)) { (id, c), w -> worded(w) { command(id, c.first, c.second, it) } }
        private fun name(id: String, way: Int): TogetherStep { val i = item(id); val q = i.what(way, who = id == "friends"); val a = i.name()
            return TogetherStep("name:$id", Doing.NAME,
                Line("تصویر دکھا کر پوچھیے: «${q.ur}» جواب: «${a.ur}» ایک لفظ بھی کافی ہے۔", "तस्वीर दिखाकर पूछिए: “${q.hi}” जवाब: “${a.hi}” एक शब्द भी काफ़ी है।", "tasveer dikha kar poochhiye: \"${q.ro}\" jawaab: \"${a.ro}\" ek lafz bhi kaafi hai.", "Show the picture and ask: \"${q.en}\" The answer: \"${a.en}\" One word is enough."),
                Line("بتائیے کہ یہ کیا ہے۔", "बताइए कि यह क्या है।", "bataaiye ke yeh kya hai.", "Say what this is."), i.line, id, said = a) }
        private fun names(ids: List<String>, turn: Int) = ids.zip(ways(ids, THINGS.map { it.first }, turn)) { id, w -> worded(w) { name(id, it) } }
        private fun talk(id: String, l: Line) = TogetherStep("talk:$id", Doing.TALK,
            Line("پوچھیے: «${l.ur}» جو وہ کہیں، اسی پر آگے بات کیجیے۔", "पूछिए: “${l.hi}” जो वे कहें, उसी पर आगे बात कीजिए।", "poochhiye: \"${l.ro}\" jo vo kahen, usi par aage baat keejiye.", "Ask: \"${l.en}\" Then talk about whatever they say."),
            Line("جتنا کہہ سکیں کہیے۔ ایک لفظ بھی کافی ہے۔", "जितना कह सकें कहिए। एक शब्द भी काफ़ी है।", "jitna keh saken kahiye. ek lafz bhi kaafi hai.", "Say as much as you can. One word is enough."), l, id)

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
        val STRIPS = listOf(
            Strip("guest", "Welcoming a guest", Line("دروازے پر مہمان آیا ہے۔ میزبان کیا کہے گا؟", "दरवाज़े पर मेहमान आया है। घर वाला क्या कहेगा?", "darwaaze par mehmaan aaya hai. mezbaan kya kahega?", "A guest has arrived at the door. What would the host say?")),
            Strip("chai_stall", "At the chai stall", Line("چائے والے سے چائے کیسے مانگیں گے؟", "चाय वाले से चाय कैसे माँगेंगे?", "chaay waale se chaay kaise maangenge?", "How would you ask the chai seller for tea?")),
            Strip("directions", "Asking the way", Line("راستہ پوچھنے والا کیا کہے گا؟", "रास्ता पूछने वाला क्या कहेगा?", "raasta poochhne waala kya kahega?", "What would the person asking for directions say?")),
            Strip("bazaar", "In the market", Line("دکان پر دام کیسے پوچھیں گے؟", "दुकान पर दाम कैसे पूछेंगे?", "dukaan par daam kaise poochhenge?", "How would you ask the price at the shop?")),
            Strip("spill", "Spilling tea", Line("چائے گر گئی ہے۔ اب دونوں کیا کہیں گے؟", "चाय गिर गई है। अब दोनों क्या कहेंगे?", "chaay gir gayi hai. ab donon kya kahenge?", "The tea just spilled. What would both people say?")),
            Strip("borrow", "Borrowing something", Line("پڑوسی سے کچھ مانگتے وقت کیا کہیں گے؟", "पड़ोसी से कुछ माँगते समय क्या कहेंगे?", "padosi se kuchh maangte waqt kya kahenge?", "What would you say when borrowing something from a neighbour?")),
            Strip("auto", "Taking an auto", Line("آٹو والے سے کرایہ اور جگہ کیسے پوچھیں گے؟", "ऑटो वाले से किराया और जगह कैसे पूछेंगे?", "auto waale se kiraaya aur jagah kaise poochhenge?", "How would you ask the auto driver about the destination and fare?")),
            Strip("pharmacy", "At the pharmacy", Line("دوائی کی دکان پر کیا پوچھیں گے؟", "दवाई की दुकान पर क्या पूछेंगे?", "dawaai ki dukaan par kya poochhenge?", "What would you ask at the pharmacy?")),
            Strip("powercut", "When the power goes out", Line("بجلی چلی گئی ہے۔ گھر میں لوگ کیا کہیں گے؟", "बिजली चली गई है। घर में लोग क्या कहेंगे?", "bijli chali gayi hai. ghar mein log kya kahenge?", "The power just went out. What would people at home say?")),
            Strip("rain", "Caught in the rain", Line("اچانک بارش شروع ہو گئی۔ اب کیا کہیں گے؟", "अचानक बारिश शुरू हो गई। अब क्या कहेंगे?", "achaanak baarish shuru ho gayi. ab kya kahenge?", "It suddenly started raining. What would someone say now?")),
            Strip("wrong_order", "The wrong order", Line("غلط کھانا آ گیا ہے۔ نرمی سے کیسے بتائیں گے؟", "ग़लत खाना आ गया है। नरमी से कैसे बताएँगे?", "ghalat khaana aa gaya hai. narmi se kaise bataayenge?", "The wrong food arrived. How would you mention it politely?")),
            Strip("farewell", "Saying goodbye", Line("اب جانے کا وقت ہے۔ الوداع کیسے کہیں گے؟", "अब जाने का समय है। विदा कैसे लेंगे?", "ab jaane ka waqt hai. alvida kaise kahenge?", "It is time to leave. How would you say goodbye?")),
            Strip("late", "Late for work", Line("گھڑی میں نو بج گئے ہیں۔ یہ آدمی اب کیا کہے گا؟", "घड़ी में नौ बज गए हैं। यह आदमी अब क्या कहेगा?", "ghadi mein nau baj gaye hain. yeh aadmi ab kya kahega?", "It is nine already. What would this man say now?")),
            Strip("bus_seat", "Giving up a seat", Line("بس میں دادی کھڑی ہیں۔ یہ لڑکا ان سے کیا کہے گا؟", "बस में दादी खड़ी हैं। यह लड़का उनसे क्या कहेगा?", "bas mein daadi khadi hain. yeh ladka un se kya kahega?", "An old lady is standing on the bus. What would this young man say to her?")),
            Strip("wrong_number", "A wrong number", Line("فون بج رہا ہے۔ یہ عورت فون اٹھا کر کیا کہے گی؟", "फ़ोन बज रहा है। यह औरत फ़ोन उठाकर क्या कहेगी?", "phone baj raha hai. yeh aurat phone utha kar kya kahegi?", "The phone is ringing. What would this woman say when she picks it up?")),
            Strip("lost_key", "Locked out", Line("دروازہ بند ہے اور چابی نہیں مل رہی۔ یہ عورت کیا کہے گی؟", "दरवाज़ा बंद है और चाबी नहीं मिल रही। यह औरत क्या कहेगी?", "darwaaza band hai aur chaabi nahin mil rahi. yeh aurat kya kahegi?", "The door is locked and the key can't be found. What would this woman say?")),
            Strip("ticket", "Buying a train ticket", Line("یہ آدمی ٹرین سے جانا چاہتا ہے۔ ٹکٹ والے سے کیا کہے گا؟", "यह आदमी ट्रेन से जाना चाहता है। टिकट वाले से क्या कहेगा?", "yeh aadmi train se jaana chaahta hai. ticket waale se kya kahega?", "This man wants to go by train. What would he say to the ticket clerk?")),
            Strip("platform", "Which platform?", Line("اس لڑکی کو اپنی گاڑی نہیں مل رہی۔ وہ کس سے کیا پوچھے گی؟", "इस लड़की को अपनी गाड़ी नहीं मिल रही। वह किससे क्या पूछेगी?", "is ladki ko apni gaadi nahin mil rahi. vo kis se kya poochhegi?", "This girl can't find her train. Whom would she ask, and what?")),
            Strip("tailor", "At the tailor's", Line("درزی ناپ لے رہا ہے۔ گاہک اس سے کیا کہے گا؟", "दर्ज़ी नाप ले रहा है। ग्राहक उससे क्या कहेगा?", "darzi naap le raha hai. gaahak us se kya kahega?", "The tailor is taking measurements. What would the customer say to him?")),
            Strip("doctor", "At the doctor's", Line("بچے کی طبیعت ٹھیک نہیں ہے۔ ماں ڈاکٹر کو کیا بتائے گی؟", "बच्चे की तबीयत ठीक नहीं है। माँ डॉक्टर को क्या बताएगी?", "bachche ki tabiyat theek nahin hai. maan doctor ko kya bataayegi?", "The child isn't well. What would the mother tell the doctor?")),
            Strip("barber", "At the barber's", Line("یہ آدمی بال کٹوانے آیا ہے۔ وہ نائی سے کیا کہے گا؟", "यह आदमी बाल कटवाने आया है। वह नाई से क्या कहेगा?", "yeh aadmi baal katwaane aaya hai. vo naai se kya kahega?", "This man has come for a haircut. What would he say to the barber?")),
            Strip("cylinder", "The gas runs out", Line("کھانا پک رہا تھا اور آگ بجھ گئی۔ یہ عورت کیا کہے گی؟", "खाना पक रहा था और आग बुझ गई। यह औरत क्या कहेगी?", "khaana pak raha tha aur aag bujh gayi. yeh aurat kya kahegi?", "The food was cooking and the flame went out. What would this woman say?")),
            Strip("splash", "Water from above", Line("اوپر سے پانی گر گیا۔ دونوں کیا کہیں گے؟", "ऊपर से पानी गिर गया। दोनों क्या कहेंगे?", "oopar se paani gir gaya. donon kya kahenge?", "Water came down from above. What would they both say?")),
            Strip("exam", "The exam", Line("آج لڑکی کا امتحان ہے۔ ماں اس سے کیا کہے گی؟", "आज लड़की का इम्तिहान है। माँ उससे क्या कहेगी?", "aaj ladki ka imtihaan hai. maan us se kya kahegi?", "The girl has an exam today. What would her mother say to her?")),
            Strip("wedding", "At a wedding", Line("آج شادی ہے۔ مہمان دولہا اور دلہن سے کیا کہیں گے؟", "आज शादी है। मेहमान दूल्हा और दुल्हन से क्या कहेंगे?", "aaj shaadi hai. mehmaan doolha aur dulhan se kya kahenge?", "There is a wedding today. What would the guests say to the bride and groom?")),
            Strip("more_food", "Have some more", Line("دادی اور کھانا دے رہی ہیں، مگر پیٹ بھر گیا ہے۔ مہمان کیا کہے گا؟", "दादी और खाना दे रही हैं, मगर पेट भर गया है। मेहमान क्या कहेगा?", "daadi aur khaana de rahi hain, magar pet bhar gaya hai. mehmaan kya kahega?", "The grandmother is serving more, but the guest is full. What would the guest say?")),
            Strip("birthday", "A birthday surprise", Line("آج کسی کی سالگرہ ہے۔ سب مل کر کیا کہیں گے؟", "आज किसी की सालगिरह है। सब मिलकर क्या कहेंगे?", "aaj kisi ki saalgirah hai. sab mil kar kya kahenge?", "It's somebody's birthday today. What would everyone say together?")),
            Strip("new_baby", "A new baby", Line("ایک بچی پیدا ہوئی ہے۔ لوگ اس کی ماں سے کیا کہیں گے؟", "एक बच्ची पैदा हुई है। लोग उसकी माँ से क्या कहेंगे?", "ek bachchi paida hui hai. log us ki maan se kya kahenge?", "A baby girl has been born. What would people say to her mother?")),
            Strip("sick_friend", "Visiting a sick friend", Line("دوست بیمار ہے۔ یہ لڑکا اس سے مل کر کیا کہے گا؟", "दोस्त बीमार है। यह लड़का उससे मिलकर क्या कहेगा?", "dost beemaar hai. yeh ladka us se mil kar kya kahega?", "His friend is ill. What would this boy say when he sees him?")),
            Strip("shoes", "The wrong slippers", Line("یہ آدمی کسی اور کی چپلیں پہن کر جا رہا ہے۔ لوگ کیا کہیں گے؟", "यह आदमी किसी और की चप्पलें पहनकर जा रहा है। लोग क्या कहेंगे?", "yeh aadmi kisi aur ki chappalen pehen kar ja raha hai. log kya kahenge?", "This man is leaving in somebody else's slippers. What would people say?")),
            Strip("slip", "A wet floor", Line("لڑکی گر گئی ہے۔ پاس کھڑا آدمی کیا کہے گا؟", "लड़की गिर गई है। पास खड़ा आदमी क्या कहेगा?", "ladki gir gayi hai. paas khada aadmi kya kahega?", "The girl has fallen. What would the man beside her say?")),
            Strip("heavy_bag", "A heavy load", Line("بوڑھی عورت کا سامان بھاری ہے۔ یہ لڑکا کیا کہے گا؟", "बूढ़ी औरत का सामान भारी है। यह लड़का क्या कहेगा?", "boodhi aurat ka saamaan bhaari hai. yeh ladka kya kahega?", "The old woman's load is heavy. What would this young man say?")),
            Strip("bill", "Who will pay?", Line("دونوں دوست پیسے دینا چاہتے ہیں۔ وہ ایک دوسرے سے کیا کہیں گے؟", "दोनों दोस्त पैसे देना चाहते हैं। वे एक-दूसरे से क्या कहेंगे?", "donon dost paise dena chaahte hain. vo ek-doosre se kya kahenge?", "Both friends want to pay. What would they say to each other?")),
            Strip("dog_scare", "Afraid of a dog", Line("کتا بھونک رہا ہے اور لڑکی ڈر گئی ہے۔ کتے کا مالک کیا کہے گا؟", "कुत्ता भौंक रहा है और लड़की डर गई है। कुत्ते का मालिक क्या कहेगा?", "kutta bhaunk raha hai aur ladki dar gayi hai. kutte ka maalik kya kahega?", "The dog is barking, and the girl is scared. What would the dog's owner say?")),
            Strip("noise", "Too loud at night", Line("رات ہے اور پڑوسی کے گھر سے شور آ رہا ہے۔ یہ آدمی کیا کہے گا؟", "रात है और पड़ोसी के घर से शोर आ रहा है। यह आदमी क्या कहेगा?", "raat hai aur padosi ke ghar se shor aa raha hai. yeh aadmi kya kahega?", "It is night, and there is noise from the neighbour's. What would this man say?")),
            Strip("queue", "Pushing in", Line("یہ آدمی لائن توڑ کر آگے آ گیا۔ پیچھے والی عورت کیا کہے گی؟", "यह आदमी लाइन तोड़कर आगे आ गया। पीछे वाली औरत क्या कहेगी?", "yeh aadmi line tod kar aage aa gaya. peechhe waali aurat kya kahegi?", "This man has pushed in at the front. What would the woman behind say?")),
            Strip("change", "No change", Line("اس آدمی کے پاس صرف بڑا نوٹ ہے۔ دکان والا کیا کہے گا؟", "इस आदमी के पास सिर्फ़ बड़ा नोट है। दुकान वाला क्या कहेगा?", "is aadmi ke paas sirf bada note hai. dukaan waala kya kahega?", "This man only has a big note. What would the shopkeeper say?")),
            Strip("broken_phone", "The broken phone", Line("فون گر کر ٹوٹ گیا ہے۔ یہ لڑکی کیا کہے گی؟", "फ़ोन गिरकर टूट गया है। यह लड़की क्या कहेगी?", "phone gir kar toot gaya hai. yeh ladki kya kahegi?", "The phone has fallen and broken. What would this girl say?")),
            Strip("borrow_pen", "Can I borrow a pen?", Line("لڑکے کا قلم نہیں چل رہا۔ وہ ساتھ والی لڑکی سے کیا کہے گا؟", "लड़के का क़लम नहीं चल रहा। वह साथ वाली लड़की से क्या कहेगा?", "ladke ka qalam nahin chal raha. vo saath waali ladki se kya kahega?", "The boy's pen won't write. What would he say to the girl beside him?")),
            Strip("purse", "The dropped purse", Line("اس عورت کا بٹوا گر گیا ہے۔ لڑکا کیا کہے گا؟", "इस औरत का बटुआ गिर गया है। लड़का क्या कहेगा?", "is aurat ka batua gir gaya hai. ladka kya kahega?", "This woman has dropped her purse. What would the boy say?")),
            Strip("puncture", "A flat tyre", Line("سائیکل کا پہیا خراب ہو گیا ہے۔ یہ آدمی دکان والے سے کیا کہے گا؟", "साइकिल का पहिया ख़राब हो गया है। यह आदमी दुकान वाले से क्या कहेगा?", "cycle ka pahiya kharaab ho gaya hai. yeh aadmi dukaan waale se kya kahega?", "The bicycle has a flat tyre. What would this man say to the repairman?")),
            Strip("too_spicy", "Too spicy!", Line("کھانے میں بہت مرچ ہے۔ یہ لڑکا کیا کہے گا؟", "खाने में बहुत मिर्च है। यह लड़का क्या कहेगा?", "khaane mein bahut mirch hai. yeh ladka kya kahega?", "The food is full of chilli. What would this young man say?")),
            Strip("no_salt", "Something is missing", Line("کھانے میں نمک نہیں ہے، اور ابو نے بہت پیار سے پکایا ہے۔ سب کیا کہیں گے؟", "खाने में नमक नहीं है, और अब्बू ने बहुत प्यार से पकाया है। सब क्या कहेंगे?", "khaane mein namak nahin hai, aur abbu ne bahut pyaar se pakaaya hai. sab kya kahenge?", "There is no salt in the food, and Dad cooked it with so much love. What would they say?")),
            Strip("photo", "Would you take our picture?", Line("ان لوگوں کو سب کی تصویر چاہیے۔ وہ اس آدمی سے کیا کہیں گے؟", "इन लोगों को सबकी तस्वीर चाहिए। वे इस आदमी से क्या कहेंगे?", "in logon ko sab ki tasveer chaahiye. vo is aadmi se kya kahenge?", "These people want a picture with everyone in it. What would they say to this man?")),
            Strip("introduce", "Meet my friend", Line("یہ دونوں پہلی بار مل رہی ہیں۔ وہ کیا کہیں گی؟", "ये दोनों पहली बार मिल रही हैं। वे क्या कहेंगी?", "ye donon pehli baar mil rahi hain. vo kya kahengi?", "These two are meeting for the first time. What would they say?")),
            Strip("old_friend", "After many years", Line("دو پرانے دوست برسوں بعد ملے ہیں۔ وہ کیا کہیں گے؟", "दो पुराने दोस्त बरसों बाद मिले हैं। वे क्या कहेंगे?", "do puraane dost barson baad mile hain. vo kya kahenge?", "Two old friends have met after many years. What would they say?")),
            Strip("too_hot", "It's so hot", Line("کمرے میں بہت گرمی ہے۔ یہ لوگ کیا کہیں گے؟", "कमरे में बहुत गर्मी है। ये लोग क्या कहेंगे?", "kamre mein bahut garmi hai. ye log kya kahenge?", "It is very hot in the room. What would these people say?")),
            Strip("wake_up", "Time to get up", Line("صبح ہو گئی ہے، مگر لڑکا سو رہا ہے۔ ماں کیا کہے گی؟", "सुबह हो गई है, मगर लड़का सो रहा है। माँ क्या कहेगी?", "subah ho gayi hai, magar ladka so raha hai. maan kya kahegi?", "It is morning, but the boy is asleep. What would his mother say?")),
            Strip("homework", "Forgotten homework", Line("لڑکا اپنی کاپی گھر بھول آیا ہے۔ وہ ٹیچر سے کیا کہے گا؟", "लड़का अपनी कॉपी घर भूल आया है। वह टीचर से क्या कहेगा?", "ladka apni kaapi ghar bhool aaya hai. vo teacher se kya kahega?", "The boy has left his notebook at home. What would he say to the teacher?")),
            Strip("washing", "Rain on the washing", Line("بارش آ رہی ہے اور کپڑے باہر ہیں۔ پڑوسن کیا کہے گی؟", "बारिश आ रही है और कपड़े बाहर हैं। पड़ोसन क्या कहेगी?", "baarish aa rahi hai aur kapde baahar hain. padosan kya kahegi?", "Rain is coming, and the washing is outside. What would the neighbour say?")),
            Strip("parcel", "A parcel for next door", Line("یہ پارسل اس عورت کا نہیں ہے۔ وہ کیا کہے گی؟", "यह पार्सल इस औरत का नहीं है। वह क्या कहेगी?", "yeh parcel is aurat ka nahin hai. vo kya kahegi?", "This parcel isn't for this woman. What would she say?")),
            Strip("hawker", "No, thank you", Line("اس عورت کو شال نہیں چاہیے۔ وہ بیچنے والے سے کیا کہے گی؟", "इस औरत को शॉल नहीं चाहिए। वह बेचने वाले से क्या कहेगी?", "is aurat ko shawl nahin chaahiye. vo bechne waale se kya kahegi?", "This woman doesn't want a shawl. What would she say to the seller?")),
            Strip("compliment", "What a lovely kurta", Line("سہیلی نے نیا کرتا پہنا ہے۔ یہ لڑکی کیا کہے گی؟", "सहेली ने नया कुर्ता पहना है। यह लड़की क्या कहेगी?", "saheli ne naya kurta pehna hai. yeh ladki kya kahegi?", "Her friend is wearing a new kurta. What would this girl say?")),
            Strip("quarrel", "It's mine!", Line("دونوں بچے ایک ہی کھلونا چاہتے ہیں۔ وہ کیا کہیں گے؟", "दोनों बच्चे एक ही खिलौना चाहते हैं। वे क्या कहेंगे?", "donon bachche ek hi khilauna chaahte hain. vo kya kahenge?", "Both children want the same toy. What would they say?")),
            Strip("first_day", "First day at school", Line("بچی پہلی بار اسکول آئی ہے اور رو رہی ہے۔ ماں کیا کہے گی؟", "बच्ची पहली बार स्कूल आई है और रो रही है। माँ क्या कहेगी?", "bachchi pehli baar school aayi hai aur ro rahi hai. maan kya kahegi?", "The little girl is at school for the first time, and she is crying. What would her mother say?")),
            Strip("goodnight", "A bedtime story", Line("لڑکے کو نیند نہیں آ رہی۔ وہ دادی سے کیا کہے گا؟", "लड़के को नींद नहीं आ रही। वह दादी से क्या कहेगा?", "ladke ko neend nahin aa rahi. vo daadi se kya kahega?", "The boy can't sleep. What would he say to his grandmother?")),
            Strip("bad_line", "Can you hear me?", Line("فون پر آواز صاف نہیں آ رہی۔ یہ عورت کیا کہے گی؟", "फ़ोन पर आवाज़ साफ़ नहीं आ रही। यह औरत क्या कहेगी?", "phone par aawaaz saaf nahin aa rahi. yeh aurat kya kahegi?", "She can't hear well on the phone. What would this woman say?")),
        )

        private val NEXT_PANEL = Line("پھر کیا ہوا؟ یہاں لوگ کیا کہیں گے؟", "फिर क्या हुआ? यहाँ लोग क्या कहेंगे?", "phir kya hua? yahaan log kya kahenge?", "And then what happened? What would someone say here?")

        /** The everyday situation strip to go on with: first unfinished, else oldest. */
        fun nextStrip(finished: Map<String, Long>): String = (STRIPS.firstOrNull { "$TOGETHER:strip:${it.id}" !in finished } ?: STRIPS.minBy { finished.getValue("$TOGETHER:strip:${it.id}") }).id

        /** A few strips to offer at first: the one [chosen], then those not done together yet, then the rest. */
        fun someStrips(finished: Map<String, Long>, chosen: String, many: Int = 8): List<Strip> =
            STRIPS.sortedBy { if (it.id == chosen) -1L else finished["$TOGETHER:strip:${it.id}"] ?: 0L }.take(many)

        /** A four-panel wordless everyday situation: talk through each panel, then optionally retell with and without the pictures. */
        fun situation(id: String, listenOnly: Boolean = false): Together {
            val strip = STRIPS.first { it.id == id }
            val pages = (1..4).map { "strips/$id-0$it.jpg" }
            val learnerCue = if (listenOnly)
                Line("سنیے کہ مددگار کیا بتا رہے ہیں اور لوگ کیا کہتے ہیں۔ بولنا ضروری نہیں۔", "सुनिए कि मददगार क्या बता रहे हैं और लोग क्या कहते हैं। बोलना ज़रूरी नहीं।", "suniye ke madadgaar kya bata rahe hain aur log kya kehte hain. bolna zaroori nahin.", "Listen as your helper tells what happens and what people say. You needn't speak.")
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
            if (listenOnly) return Together(seeSteps, tale = "strip:$id")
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

        /** The session about what was [chosen]: pictures to point at, things to do, some of the same pictures to name, and two to talk about.
         * Someone who knows [none] of the language meets four pictures first, is asked only about those, and ends with a greeting.
         * [seed] also turns the wording: with a [seed] one higher, every sentence about a picture or a thing to do is another one.
         * When [listenOnly] is true, speaking steps (NAME, TALK) are left out. */
        fun plan(chosen: List<String>, seed: Int, none: Boolean = false, listenOnly: Boolean = false): Together {
            val luck = Random(seed); val things = chosen.take(POINTS).filter { id -> THINGS.any { it.first == id } }; val does = chosen.drop(POINTS).map { id -> COMMANDS.first { it.first == id } }
            if (none) { val four = things.take(4)
                val input = four.map { meet(it, seed) } + points(four.shuffled(luck), seed, luck, four) + commands(does.take(3), seed)
                val output = if (listenOnly) emptyList() else names(four.shuffled(luck).take(NAMES), seed) + HELLOS.map { (q, answer) -> hello(q.first, q.second, answer) }
                return Together(input + output) }
            val input = points(things, seed, luck) + commands(does, seed)
            val output = if (listenOnly) emptyList() else names(things.shuffled(luck).take(NAMES), seed) + SCENES.shuffled(luck).take(TALKS).map { (id, l) -> talk(id, l) }
            return Together(input + output)
        }
    }

    /** Tells [store] what the learner knew, for [Lexicon]. A person beside them saw it, so it counts for more than a guess from a recording. */
    fun keep(store: Store, common: Map<String, Int>) { knew.forEach { Lexicon.shown(store, common, it, 1f) }; notYet.forEach { Lexicon.shown(store, common, it, -1.5f) }; store.finish(TOGETHER); if (tale.isNotEmpty()) store.finish("$TOGETHER:$tale") }
}
/** What a session is called among the things done. */
const val TOGETHER = "together"
