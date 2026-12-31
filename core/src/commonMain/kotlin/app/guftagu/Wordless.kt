package app.guftagu

/** A story told in pictures alone. [asks] has one entry for each picture: what the helper may ask about it. They are questions, never a script, since the story is the pair's to tell. */
data class WordlessStory(val id: String, val asks: List<Line>) {
    val pages get() = asks.indices.map { "0${it + 1}" }
}

/**
 * Our own picture stories for a learner and a helper, the plainest first. tools/art/wordless draws the pictures (wordless/<id>-01.jpg and on), and says beside each what it has to show.
 * A native speaker hasn't checked the questions yet.
 */
object Wordless {
    val STORIES = listOf(
        // Three cups of tea set out for a father, and none arrives.
        WordlessStory("tray", listOf(
            Line("ماں بیٹی کو کیا دے رہی ہیں؟ یہ چائے کس کے لیے ہوگی؟", "माँ बेटी को क्या दे रही हैं? यह चाय किसके लिए होगी?", "maan beti ko kya de rahi hain? yeh chaai kis ke liye hogi?", "What is the mother giving her daughter? Who might the tea be for?"),
            Line("بینچ پر کون بیٹھا ہے؟ لڑکی کیا کر رہی ہے؟", "बेंच पर कौन बैठा है? लड़की क्या कर रही है?", "bench par kaun baitha hai? larki kya kar rahi hai?", "Who is sitting on the bench? What is the girl doing?"),
            Line("یہ آدمی کیا کام کرتا ہے؟ اب ٹرے میں کتنی چائے ہے؟", "यह आदमी क्या काम करता है? अब ट्रे में कितनी चाय है?", "yeh aadmi kya kaam karta hai? ab tre mein kitni chaai hai?", "What work does this man do? How much tea is on the tray now?"),
            Line("دادی کیسی لگ رہی ہیں؟ اب ٹرے میں کیا بچا ہے؟", "दादी कैसी लग रही हैं? अब ट्रे में क्या बचा है?", "daadi kaisi lag rahi hain? ab tre mein kya bacha hai?", "How does the grandmother look? What is left on the tray now?"),
            Line("باپ کس چیز کا انتظار کر رہا ہے؟ لڑکی کیا سوچ رہی ہے؟", "बाप किस चीज़ का इंतज़ार कर रहा है? लड़की क्या सोच रही है?", "baap kis cheez ka intezaar kar raha hai? larki kya soch rahi hai?", "What is the father waiting for? What is the girl thinking?"),
            Line("اب دونوں مل کر کیا کر رہے ہیں؟ چائے کیسے بنتی ہے؟", "अब दोनों मिलकर क्या कर रहे हैं? चाय कैसे बनती है?", "ab donon mil kar kya kar rahe hain? chaai kaise banti hai?", "What are the two doing together now? How is tea made?"),
        )),
        // A dog takes one slipper, and its owner finds out why.
        WordlessStory("slipper", listOf(
            Line("یہ آدمی کہاں جا رہا ہے؟ دروازے کے باہر کیا رکھا ہے؟", "यह आदमी कहाँ जा रहा है? दरवाज़े के बाहर क्या रखा है?", "yeh aadmi kahaan ja raha hai? darwaaze ke baahar kya rakha hai?", "Where is this man going? What is lying outside the door?"),
            Line("کتے کے منہ میں کیا ہے؟ وہ اسے کہاں لے جا رہا ہے؟", "कुत्ते के मुँह में क्या है? वह उसे कहाँ ले जा रहा है?", "kutte ke munh mein kya hai? vo use kahaan le ja raha hai?", "What is in the dog's mouth? Where is it taking it?"),
            Line("آدمی حیران کیوں ہے؟ وہ کیا کہہ رہا ہے؟", "आदमी हैरान क्यों है? वह क्या कह रहा है?", "aadmi hairaan kyon hai? vo kya keh raha hai?", "Why is the man surprised? What is he saying?"),
            Line("وہ کہاں دیکھ رہا ہے؟ آپ ہوتے تو کہاں ڈھونڈتے؟", "वह कहाँ देख रहा है? आप होते तो कहाँ ढूँढते?", "vo kahaan dekh raha hai? aap hote to kahaan dhoondte?", "Where is he looking? Where would you look?"),
            Line("یہاں کون کون سو رہا ہے؟ چپل کہاں ہے؟", "यहाँ कौन-कौन सो रहा है? चप्पल कहाँ है?", "yahaan kaun kaun so raha hai? chappal kahaan hai?", "Who is asleep here? Where is the slipper?"),
            Line("اب دوسری چپل کہاں ہے؟ آدمی نے ایسا کیوں کیا؟", "अब दूसरी चप्पल कहाँ है? आदमी ने ऐसा क्यों किया?", "ab doosri chappal kahaan hai? aadmi ne aisa kyon kiya?", "Where is the other slipper now? Why did the man do that?"),
        )),
        // A hole in a basket, and a goat behind it.
        WordlessStory("mangoes", listOf(
            Line("لڑکا بازار سے کیا لے رہا ہے؟ ٹوکری کو غور سے دیکھیے، کیا دکھتا ہے؟", "लड़का बाज़ार से क्या ले रहा है? टोकरी को ध्यान से देखिए, क्या दिखता है?", "larka baazaar se kya le raha hai? tokri ko ghaur se dekhiye, kya dikhta hai?", "What is the boy getting at the market? Look closely at the basket: what do you see?"),
            Line("ٹوکری کہاں رکھی ہے؟ نیچے کیا گر رہا ہے؟", "टोकरी कहाँ रखी है? नीचे क्या गिर रहा है?", "tokri kahaan rakhi hai? neeche kya gir raha hai?", "Where is the basket? What is falling down?"),
            Line("لڑکے کے پیچھے کون آ رہا ہے؟ وہ کیا کھا رہی ہے؟", "लड़के के पीछे कौन आ रहा है? वह क्या खा रही है?", "larke ke peechhe kaun aa raha hai? vo kya kha rahi hai?", "Who is coming behind the boy? What is she eating?"),
            Line("بکری اب کیسی لگ رہی ہے؟ ٹوکری میں کتنے آم بچے ہیں؟", "बकरी अब कैसी लग रही है? टोकरी में कितने आम बचे हैं?", "bakri ab kaisi lag rahi hai? tokri mein kitne aam bache hain?", "How does the goat look now? How many mangoes are left in the basket?"),
            Line("دادی حیران کیوں ہیں؟ لڑکا کیا کہہ رہا ہوگا؟", "दादी हैरान क्यों हैं? लड़का क्या कह रहा होगा?", "daadi hairaan kyon hain? larka kya keh raha hoga?", "Why is the grandmother surprised? What might the boy be saying?"),
            Line("دروازے پر کون کھڑا ہے؟ سب ہنس کیوں رہے ہیں؟", "दरवाज़े पर कौन खड़ा है? सब हँस क्यों रहे हैं?", "darwaaze par kaun khara hai? sab hans kyon rahe hain?", "Who is standing at the door? Why is everybody laughing?"),
        )),
        // A kite in a tree, and a monkey who won't give it back.
        WordlessStory("kite", listOf(
            Line("بچے کیا کر رہے ہیں؟ آج ہوا کیسی ہوگی؟", "बच्चे क्या कर रहे हैं? आज हवा कैसी होगी?", "bachche kya kar rahe hain? aaj hawa kaisi hogi?", "What are the children doing? What might the wind be like today?"),
            Line("پتنگ کہاں ہے؟ بچے اب کیا کریں گے؟", "पतंग कहाँ है? बच्चे अब क्या करेंगे?", "patang kahaan hai? bachche ab kya karenge?", "Where is the kite? What will the children do now?"),
            Line("لڑکا کیا کر رہا ہے؟ کیا اس کا ہاتھ وہاں تک پہنچتا ہے؟", "लड़का क्या कर रहा है? क्या उसका हाथ वहाँ तक पहुँचता है?", "larka kya kar raha hai? kya us ka haath wahaan tak pahunchta hai?", "What is the boy doing? Does his hand reach that far?"),
            Line("درخت پر کون بیٹھا ہے؟ اس کے ہاتھ میں کیا ہے؟", "पेड़ पर कौन बैठा है? उसके हाथ में क्या है?", "per par kaun baitha hai? us ke haath mein kya hai?", "Who is sitting in the tree? What is in its hand?"),
            Line("لڑکی کیا دکھا رہی ہے؟ وہ کیا چاہتی ہے؟", "लड़की क्या दिखा रही है? वह क्या चाहती है?", "larki kya dikha rahi hai? vo kya chaahti hai?", "What is the girl holding up? What does she want?"),
            Line("اب پتنگ کہاں ہے؟ بندر کیا کر رہا ہے؟", "अब पतंग कहाँ है? बंदर क्या कर रहा है?", "ab patang kahaan hai? bandar kya kar raha hai?", "Where is the kite now? What is the monkey doing?"),
        )),
        // One umbrella, and more and more people under it.
        WordlessStory("umbrella", listOf(
            Line("موسم کیسا ہے؟ لڑکی کے ہاتھ میں کیا ہے؟", "मौसम कैसा है? लड़की के हाथ में क्या है?", "mausam kaisa hai? larki ke haath mein kya hai?", "What is the weather like? What is in the girl's hand?"),
            Line("درخت کے نیچے کون کھڑا ہے؟ ان کا حال کیسا ہے؟", "पेड़ के नीचे कौन खड़ा है? उनका हाल कैसा है?", "per ke neeche kaun khara hai? un ka haal kaisa hai?", "Who is standing under the tree? How are they doing?"),
            Line("اب چھتری کے نیچے کون کون ہے؟ وہ کیا باتیں کر رہے ہوں گے؟", "अब छतरी के नीचे कौन-कौन है? वे क्या बातें कर रहे होंगे?", "ab chhatri ke neeche kaun kaun hai? vo kya baaten kar rahe honge?", "Who is under the umbrella now? What might they be talking about?"),
            Line("اور کون آ گیا؟ کیا سب کے لیے جگہ ہے؟", "और कौन आ गया? क्या सबके लिए जगह है?", "aur kaun aa gaya? kya sab ke liye jagah hai?", "Who else has come? Is there room for everyone?"),
            Line("لڑکی کہاں ہے؟ وہ خوش کیوں ہے؟", "लड़की कहाँ है? वह ख़ुश क्यों है?", "larki kahaan hai? vo khush kyon hai?", "Where is the girl? Why is she happy?"),
            Line("اب آسمان کیسا ہے؟ سب مل کر کیا کر رہے ہیں؟", "अब आसमान कैसा है? सब मिलकर क्या कर रहे हैं?", "ab aasmaan kaisa hai? sab mil kar kya kar rahe hain?", "What is the sky like now? What are they all doing together?"),
        )),
        // A cow sits down in the road, and nobody can move her.
        WordlessStory("cow", listOf(
            Line("یہ کون سی جگہ ہے؟ گائے کہاں بیٹھی ہے؟", "यह कौन सी जगह है? गाय कहाँ बैठी है?", "yeh kaun si jagah hai? gaai kahaan baithi hai?", "What place is this? Where is the cow sitting?"),
            Line("گائے کے پیچھے کیا کیا کھڑا ہے؟ وہ آگے کیوں نہیں جا رہے؟", "गाय के पीछे क्या-क्या खड़ा है? वे आगे क्यों नहीं जा रहे?", "gaai ke peechhe kya kya khara hai? vo aage kyon nahin ja rahe?", "What is standing behind the cow? Why don't they go on?"),
            Line("ڈرائیور کیا کر رہا ہے؟ گائے کو کیسا لگ رہا ہے؟", "ड्राइवर क्या कर रहा है? गाय को कैसा लग रहा है?", "draaivar kya kar raha hai? gaai ko kaisa lag raha hai?", "What is the driver doing? How does the cow feel about it?"),
            Line("یہ دونوں کیا کر رہے ہیں؟ کیا گائے اٹھے گی؟", "ये दोनों क्या कर रहे हैं? क्या गाय उठेगी?", "ye donon kya kar rahe hain? kya gaai uthegi?", "What are these two doing? Will the cow get up?"),
            Line("لڑکی کیا لائی ہے؟ اب کیا ہوگا؟", "लड़की क्या लाई है? अब क्या होगा?", "larki kya laai hai? ab kya hoga?", "What has the girl brought? What will happen now?"),
            Line("گائے کہاں جا رہی ہے؟ بس کے لوگ کیا کہہ رہے ہوں گے؟", "गाय कहाँ जा रही है? बस के लोग क्या कह रहे होंगे?", "gaai kahaan ja rahi hai? bas ke log kya keh rahe honge?", "Where is the cow going? What might the people on the bus be saying?"),
        )),
        // A man misses the bus, and still gets there first.
        WordlessStory("bus", listOf(
            Line("یہ آدمی کیوں دوڑ رہا ہے؟ وہ کیا چلّا رہا ہے؟", "यह आदमी क्यों दौड़ रहा है? वह क्या चिल्ला रहा है?", "yeh aadmi kyon daur raha hai? vo kya chilla raha hai?", "Why is this man running? What is he shouting?"),
            Line("بس کہاں ہے؟ آدمی کو کیسا لگ رہا ہے؟", "बस कहाँ है? आदमी को कैसा लग रहा है?", "bas kahaan hai? aadmi ko kaisa lag raha hai?", "Where is the bus? How does the man feel?"),
            Line("وہ کس چیز پر بیٹھا ہے؟ موسم کیسا ہے؟", "वह किस चीज़ पर बैठा है? मौसम कैसा है?", "vo kis cheez par baitha hai? mausam kaisa hai?", "What is he sitting on? What is the weather like?"),
            Line("یہ کون آیا؟ دونوں ایک دوسرے سے کیا کہہ رہے ہیں؟", "यह कौन आया? दोनों एक-दूसरे से क्या कह रहे हैं?", "yeh kaun aaya? donon ek doosre se kya keh rahe hain?", "Who has come? What are the two saying to each other?"),
            Line("اب دونوں کیسے جا رہے ہیں؟ آگے کون بیٹھا ہے؟", "अब दोनों कैसे जा रहे हैं? आगे कौन बैठा है?", "ab donon kaise ja rahe hain? aage kaun baitha hai?", "How are the two travelling now? Who is sitting in front?"),
            Line("بس کو کیا ہوا ہے؟ اب پہلے کون پہنچے گا؟", "बस को क्या हुआ है? अब पहले कौन पहुँचेगा?", "bas ko kya hua hai? ab pehle kaun pahunchega?", "What has happened to the bus? Who will get there first now?"),
        )),
        // A girl learns to ride, and takes her grandfather along.
        WordlessStory("cycle", listOf(
            Line("دادا کیا لائے ہیں؟ لڑکی کو کیسا لگ رہا ہے؟", "दादा क्या लाए हैं? लड़की को कैसा लग रहा है?", "daada kya laae hain? larki ko kaisa lag raha hai?", "What has the grandfather brought? How does the girl feel?"),
            Line("لڑکی کیا سیکھ رہی ہے؟ دادا کیا کر رہے ہیں؟", "लड़की क्या सीख रही है? दादा क्या कर रहे हैं?", "larki kya seekh rahi hai? daada kya kar rahe hain?", "What is the girl learning? What is the grandfather doing?"),
            Line("لڑکی کیوں رو رہی ہے؟ دادا کیا کہیں گے؟", "लड़की क्यों रो रही है? दादा क्या कहेंगे?", "larki kyon ro rahi hai? daada kya kahenge?", "Why is the girl crying? What will the grandfather say?"),
            Line("دادا کیا لگا رہے ہیں؟ چوٹ کہاں لگی ہے؟", "दादा क्या लगा रहे हैं? चोट कहाँ लगी है?", "daada kya laga rahe hain? chot kahaan lagi hai?", "What is the grandfather putting on? Where is she hurt?"),
            Line("اب سائیکل کون پکڑ رہا ہے؟ کیا لڑکی کو معلوم ہے؟", "अब साइकिल कौन पकड़ रहा है? क्या लड़की को मालूम है?", "ab saikil kaun pakar raha hai? kya larki ko maaloom hai?", "Who is holding the bicycle now? Does the girl know?"),
            Line("اب پیچھے کون بیٹھا ہے؟ دادا کو ڈر کیوں لگ رہا ہے؟", "अब पीछे कौन बैठा है? दादा को डर क्यों लग रहा है?", "ab peechhe kaun baitha hai? daada ko dar kyon lag raha hai?", "Who is sitting behind now? Why is the grandfather scared?"),
        )),
        // A ball through a window.
        WordlessStory("cricket", listOf(
            Line("بچے کون سا کھیل کھیل رہے ہیں؟ گیند کون پھینک رہا ہے؟", "बच्चे कौन सा खेल खेल रहे हैं? गेंद कौन फेंक रहा है?", "bachche kaun sa khel khel rahe hain? gend kaun phenk raha hai?", "What game are the children playing? Who is throwing the ball?"),
            Line("گیند کہاں گئی؟ بچے کیا کہہ رہے ہیں؟", "गेंद कहाँ गई? बच्चे क्या कह रहे हैं?", "gend kahaan gai? bachche kya keh rahe hain?", "Where has the ball gone? What are the children saying?"),
            Line("کون چھپ رہا ہے؟ کون نہیں چھپ رہا؟", "कौन छिप रहा है? कौन नहीं छिप रहा?", "kaun chhip raha hai? kaun nahin chhip raha?", "Who is hiding? Who isn't hiding?"),
            Line("باہر کون آیا ہے؟ اس کے ہاتھ میں کیا ہے؟", "बाहर कौन आया है? उसके हाथ में क्या है?", "baahar kaun aaya hai? us ke haath mein kya hai?", "Who has come out? What is in his hand?"),
            Line("لڑکا کیا دے رہا ہے؟ وہ آدمی سے کیا کہہ رہا ہے؟", "लड़का क्या दे रहा है? वह आदमी से क्या कह रहा है?", "larka kya de raha hai? vo aadmi se kya keh raha hai?", "What is the boy offering? What is he saying to the man?"),
            Line("اب بلّا کس کے ہاتھ میں ہے؟ آدمی کا غصہ کہاں گیا؟", "अब बल्ला किसके हाथ में है? आदमी का ग़ुस्सा कहाँ गया?", "ab balla kis ke haath mein hai? aadmi ka ghussa kahaan gaya?", "Who has the bat now? Where did the man's anger go?"),
        )),
        // A mango stone, and a lifetime.
        WordlessStory("seed", listOf(
            Line("لڑکی کیا کھا رہی ہے؟ اس کا مزہ کیسا ہوگا؟", "लड़की क्या खा रही है? उसका मज़ा कैसा होगा?", "larki kya kha rahi hai? us ka maza kaisa hoga?", "What is the girl eating? What might it taste like?"),
            Line("وہ مٹی میں کیا رکھ رہی ہے؟ وہ ایسا کیوں کر رہی ہے؟", "वह मिट्टी में क्या रख रही है? वह ऐसा क्यों कर रही है?", "vo mitti mein kya rakh rahi hai? vo aisa kyon kar rahi hai?", "What is she putting in the soil? Why is she doing that?"),
            Line("لڑکی کیا ڈال رہی ہے؟ مٹی میں کچھ نظر آتا ہے؟", "लड़की क्या डाल रही है? मिट्टी में कुछ नज़र आता है?", "larki kya daal rahi hai? mitti mein kuchh nazar aata hai?", "What is the girl pouring? Can you see anything in the soil?"),
            Line("مٹی سے کیا نکلا ہے؟ لڑکی کیا کر رہی ہے؟", "मिट्टी से क्या निकला है? लड़की क्या कर रही है?", "mitti se kya nikla hai? larki kya kar rahi hai?", "What has come up out of the soil? What is the girl doing?"),
            Line("یہ عورت کون ہے؟ کتنے سال گزر گئے ہوں گے؟", "यह औरत कौन है? कितने साल गुज़र गए होंगे?", "yeh aurat kaun hai? kitne saal guzar gae honge?", "Who is this woman? How many years might have passed?"),
            Line("درخت پر کیا لگا ہے؟ یہ دونوں کون ہیں؟", "पेड़ पर क्या लगा है? ये दोनों कौन हैं?", "per par kya laga hai? ye donon kaun hain?", "What is growing on the tree? Who are these two?"),
        )),
        // A man fishes, and catches everything else first.
        WordlessStory("fishing", listOf(
            Line("یہ آدمی کہاں بیٹھا ہے؟ وہ کیا پکڑنا چاہتا ہے؟", "यह आदमी कहाँ बैठा है? वह क्या पकड़ना चाहता है?", "yeh aadmi kahaan baitha hai? vo kya pakarna chaahta hai?", "Where is this man sitting? What does he want to catch?"),
            Line("پانی سے کیا نکلا؟ کیا وہ یہی چاہتا تھا؟", "पानी से क्या निकला? क्या वह यही चाहता था?", "paani se kya nikla? kya vo yahi chaahta tha?", "What came out of the water? Is that what he wanted?"),
            Line("اب کیا نکلا ہے؟ آدمی کو غصہ کیوں آ رہا ہے؟", "अब क्या निकला है? आदमी को ग़ुस्सा क्यों आ रहा है?", "ab kya nikla hai? aadmi ko ghussa kyon aa raha hai?", "What has come out now? Why is the man getting angry?"),
            Line("پانی میں کیا ہو سکتا ہے؟ آدمی کیا کر رہا ہے؟", "पानी में क्या हो सकता है? आदमी क्या कर रहा है?", "paani mein kya ho sakta hai? aadmi kya kar raha hai?", "What could be in the water? What is the man doing?"),
            Line("آدمی کہاں گیا؟ آپ کو کیا نظر آ رہا ہے؟", "आदमी कहाँ गया? आपको क्या नज़र आ रहा है?", "aadmi kahaan gaya? aap ko kya nazar aa raha hai?", "Where did the man go? What can you see?"),
            Line("اس کے سر پر کیا ہے؟ اب وہ کیا کرے گا؟", "उसके सर पर क्या है? अब वह क्या करेगा?", "us ke sar par kya hai? ab vo kya karega?", "What is on his head? What will he do now?"),
        )),
        // A father's first rotis.
        WordlessStory("roti", listOf(
            Line("کھانا کون بنا رہا ہے؟ بچے کیسے لگ رہے ہیں؟", "खाना कौन बना रहा है? बच्चे कैसे लग रहे हैं?", "khaana kaun bana raha hai? bachche kaise lag rahe hain?", "Who is cooking? How do the children look?"),
            Line("روٹی کیسی بنی ہے؟ بچے کیوں ہنس رہے ہیں؟", "रोटी कैसी बनी है? बच्चे क्यों हँस रहे हैं?", "roti kaisi bani hai? bachche kyon hans rahe hain?", "How did the roti turn out? Why are the children laughing?"),
            Line("یہ دھواں کہاں سے آ رہا ہے؟ روٹی کو کیا ہوا؟", "यह धुआँ कहाँ से आ रहा है? रोटी को क्या हुआ?", "yeh dhuaan kahaan se aa raha hai? roti ko kya hua?", "Where is this smoke coming from? What happened to the roti?"),
            Line("کھڑکی پر کون ہے؟ وہ کیا لے جا رہا ہے؟", "खिड़की पर कौन है? वह क्या ले जा रहा है?", "khirki par kaun hai? vo kya le ja raha hai?", "Who is at the window? What is it taking away?"),
            Line("دروازے پر کون آیا ہے؟ وہ کیا لائی ہیں؟", "दरवाज़े पर कौन आया है? वे क्या लाई हैं?", "darwaaze par kaun aaya hai? vo kya laai hain?", "Who has come to the door? What has she brought?"),
            Line("سب کیا کر رہے ہیں؟ باپ نے کیا سیکھا؟", "सब क्या कर रहे हैं? बाप ने क्या सीखा?", "sab kya kar rahe hain? baap ne kya seekha?", "What is everyone doing? What has the father learned?"),
        )),
        // The light goes out, and the evening gets better.
        WordlessStory("lights", listOf(
            Line("گھر میں کون کون ہے؟ وہ کیا کھا رہے ہیں؟", "घर में कौन-कौन है? वे क्या खा रहे हैं?", "ghar mein kaun kaun hai? vo kya kha rahe hain?", "Who is at home? What are they eating?"),
            Line("اچانک کیا ہوا؟ سب کیا کہہ رہے ہوں گے؟", "अचानक क्या हुआ? सब क्या कह रहे होंगे?", "achaanak kya hua? sab kya keh rahe honge?", "What happened all of a sudden? What might everyone be saying?"),
            Line("دادی کے ہاتھ میں کیا ہے؟ بچے اب کیسے ہیں؟", "दादी के हाथ में क्या है? बच्चे अब कैसे हैं?", "daadi ke haath mein kya hai? bachche ab kaise hain?", "What is in the grandmother's hands? How are the children now?"),
            Line("دیوار پر کیا نظر آ رہا ہے؟ دادی یہ کیسے بنا رہی ہیں؟", "दीवार पर क्या नज़र आ रहा है? दादी यह कैसे बना रही हैं?", "deewaar par kya nazar aa raha hai? daadi yeh kaise bana rahi hain?", "What can you see on the wall? How is the grandmother making it?"),
            Line("بچوں نے کون سے جانور بنائے ہیں؟ آپ بھی کوئی بنا سکتے ہیں؟", "बच्चों ने कौन से जानवर बनाए हैं? आप भी कोई बना सकते हैं?", "bachchon ne kaun se jaanwar banaae hain? aap bhi koi bana sakte hain?", "Which animals have the children made? Can you make one too?"),
            Line("لڑکا کیا کر رہا ہے؟ وہ ایسا کیوں کر رہا ہے؟", "लड़का क्या कर रहा है? वह ऐसा क्यों कर रहा है?", "larka kya kar raha hai? vo aisa kyon kar raha hai?", "What is the boy doing? Why is he doing that?"),
        )),
        // A goat eats a letter before it is read.
        WordlessStory("letter", listOf(
            Line("گھر پر کون آیا ہے؟ وہ عورت کو کیا دے رہا ہے؟", "घर पर कौन आया है? वह औरत को क्या दे रहा है?", "ghar par kaun aaya hai? vo aurat ko kya de raha hai?", "Who has come to the house? What is he giving the woman?"),
            Line("خط کہاں رکھا ہے؟ عورت کہاں جا رہی ہے؟", "ख़त कहाँ रखा है? औरत कहाँ जा रही है?", "khat kahaan rakha hai? aurat kahaan ja rahi hai?", "Where is the letter? Where is the woman going?"),
            Line("بکری کیا کر رہی ہے؟ خط میں کیا لکھا ہوگا؟", "बकरी क्या कर रही है? ख़त में क्या लिखा होगा?", "bakri kya kar rahi hai? khat mein kya likha hoga?", "What is the goat doing? What might the letter have said?"),
            Line("عورت اندر سے کیا لائی ہے؟ وہ کیا چلّا رہی ہے؟", "औरत अंदर से क्या लाई है? वह क्या चिल्ला रही है?", "aurat andar se kya laai hai? vo kya chilla rahi hai?", "What has the woman brought from inside? What is she shouting?"),
            Line("عورت کیوں رو رہی ہے؟ دور سے کون آ رہا ہے؟", "औरत क्यों रो रही है? दूर से कौन आ रहा है?", "aurat kyon ro rahi hai? door se kaun aa raha hai?", "Why is the woman crying? Who is coming from far away?"),
            Line("یہ دونوں کون ہیں؟ اب بتائیے، خط میں کیا لکھا تھا؟", "ये दोनों कौन हैं? अब बताइए, ख़त में क्या लिखा था?", "ye donon kaun hain? ab bataaiye, khat mein kya likha tha?", "Who are these two? Now say: what was in the letter?"),
        )),
        // A girl is lost at a fair.
        WordlessStory("fair", listOf(
            Line("یہ لوگ کہاں آئے ہیں؟ یہاں کیا کیا ہے؟", "ये लोग कहाँ आए हैं? यहाँ क्या-क्या है?", "ye log kahaan aae hain? yahaan kya kya hai?", "Where have these people come? What is there here?"),
            Line("لڑکی کیا دیکھ رہی ہے؟ اس کے ماں باپ کہاں ہیں؟", "लड़की क्या देख रही है? उसके माँ-बाप कहाँ हैं?", "larki kya dekh rahi hai? us ke maan baap kahaan hain?", "What is the girl looking at? Where are her parents?"),
            Line("لڑکی کے آس پاس کون ہے؟ وہ کیوں رو رہی ہے؟", "लड़की के आस-पास कौन है? वह क्यों रो रही है?", "larki ke aas paas kaun hai? vo kyon ro rahi hai?", "Who is around the girl? Why is she crying?"),
            Line("لڑکی کہاں بیٹھی ہے؟ غبارے والے نے ایسا کیوں کیا؟", "लड़की कहाँ बैठी है? ग़ुब्बारे वाले ने ऐसा क्यों किया?", "larki kahaan baithi hai? ghubbaare waale ne aisa kyon kiya?", "Where is the girl sitting? Why did the balloon seller do that?"),
            Line("لڑکی کو کون نظر آ رہا ہے؟ ماں باپ کیا کہہ رہے ہیں؟", "लड़की को कौन नज़र आ रहा है? माँ-बाप क्या कह रहे हैं?", "larki ko kaun nazar aa raha hai? maan baap kya keh rahe hain?", "Who can the girl see? What are her parents saying?"),
            Line("اب سب کیسے ہیں؟ لڑکی کے ہاتھ میں کیا ہے؟", "अब सब कैसे हैं? लड़की के हाथ में क्या है?", "ab sab kaise hain? larki ke haath mein kya hai?", "How is everyone now? What is in the girl's hand?"),
        )),
        // A woman looks everywhere for her key.
        WordlessStory("key", listOf(
            Line("یہ عورت کہاں سے آ رہی ہوگی؟ دروازے پر کیا لگا ہے؟", "यह औरत कहाँ से आ रही होगी? दरवाज़े पर क्या लगा है?", "yeh aurat kahaan se aa rahi hogi? darwaaze par kya laga hai?", "Where might this woman be coming from? What is there on the door?"),
            Line("وہ تھیلے میں کیا ڈھونڈ رہی ہے؟ وہ چیز کہاں ہے؟", "वह थैले में क्या ढूँढ रही है? वह चीज़ कहाँ है?", "vo thaile mein kya dhoond rahi hai? vo cheez kahaan hai?", "What is she looking for in the bag? Where is that thing?"),
            Line("زمین پر کیا کیا گرا ہے؟ آپ کے تھیلے میں کیا کیا ہوتا ہے؟", "ज़मीन पर क्या-क्या गिरा है? आपके थैले में क्या-क्या होता है?", "zameen par kya kya gira hai? aap ke thaile mein kya kya hota hai?", "What has fallen on the ground? What do you keep in your bag?"),
            Line("لڑکا کہاں سے اندر جا رہا ہے؟ عورت اس سے کیا کہہ رہی ہے؟", "लड़का कहाँ से अंदर जा रहा है? औरत उससे क्या कह रही है?", "larka kahaan se andar ja raha hai? aurat us se kya keh rahi hai?", "How is the boy getting in? What is the woman saying to him?"),
            Line("لڑکا کیا دکھا رہا ہے؟ عورت کیا سوچ رہی ہے؟", "लड़का क्या दिखा रहा है? औरत क्या सोच रही है?", "larka kya dikha raha hai? aurat kya soch rahi hai?", "What is the boy showing her? What is the woman thinking?"),
            Line("اب دونوں کیا کر رہے ہیں؟ کیا آپ کے ساتھ بھی کبھی ایسا ہوا ہے؟", "अब दोनों क्या कर रहे हैं? क्या आपके साथ भी कभी ऐसा हुआ है?", "ab donon kya kar rahe hain? kya aap ke saath bhi kabhi aisa hua hai?", "What are the two doing now? Has this ever happened to you?"),
        )),
        // A bird nests in a man's bicycle basket.
        WordlessStory("nest", listOf(
            Line("یہ آدمی کہاں جا رہا ہوگا؟ سائیکل کے آگے کیا لگا ہے؟", "यह आदमी कहाँ जा रहा होगा? साइकिल के आगे क्या लगा है?", "yeh aadmi kahaan ja raha hoga? saikil ke aage kya laga hai?", "Where might this man be going? What is there at the front of the bicycle?"),
            Line("ٹوکری میں کون بیٹھا ہے؟ اس کے نیچے کیا ہے؟", "टोकरी में कौन बैठा है? उसके नीचे क्या है?", "tokri mein kaun baitha hai? us ke neeche kya hai?", "Who is sitting in the basket? What is underneath?"),
            Line("آج وہ پیدل کیوں جا رہا ہے؟ اسے کیسا لگ رہا ہے؟", "आज वह पैदल क्यों जा रहा है? उसे कैसा लग रहा है?", "aaj vo paidal kyon ja raha hai? use kaisa lag raha hai?", "Why is he going on foot today? How does he feel?"),
            Line("وہ چھتری کس کے لیے پکڑے کھڑا ہے؟ یہ آدمی کیسا ہے؟", "वह छतरी किसके लिए पकड़े खड़ा है? यह आदमी कैसा है?", "vo chhatri kis ke liye pakre khara hai? yeh aadmi kaisa hai?", "Who is he holding the umbrella for? What kind of man is he?"),
            Line("اب گھونسلے میں کون ہے؟ چڑیا کیا کر رہی ہے؟", "अब घोंसले में कौन है? चिड़िया क्या कर रही है?", "ab ghonsle mein kaun hai? chiriya kya kar rahi hai?", "Who is in the nest now? What is the bird doing?"),
            Line("چڑیاں کہاں جا رہی ہیں؟ آدمی ان سے کیا کہہ رہا ہے؟", "चिड़ियाँ कहाँ जा रही हैं? आदमी उनसे क्या कह रहा है?", "chiriyaan kahaan ja rahi hain? aadmi un se kya keh raha hai?", "Where are the birds going? What is the man saying to them?"),
        )),
        // One shirt, and all that becomes of it.
        WordlessStory("shirt", listOf(
            Line("اس کی قمیض کیسی ہے؟ وہ کہاں جا رہا ہوگا؟", "उसकी क़मीज़ कैसी है? वह कहाँ जा रहा होगा?", "us ki qameez kaisi hai? vo kahaan ja raha hoga?", "What is his shirt like? Where might he be going?"),
            Line("قمیض کو کیا ہوا؟ وہ کس چیز میں پھنس گئی؟", "क़मीज़ को क्या हुआ? वह किस चीज़ में फँस गई?", "qameez ko kya hua? vo kis cheez mein phans gai?", "What happened to the shirt? What did it get caught on?"),
            Line("یہ آدمی کیا کام کرتا ہے؟ وہ بڑی قمیض سے کیا بنا رہا ہے؟", "यह आदमी क्या काम करता है? वह बड़ी क़मीज़ से क्या बना रहा है?", "yeh aadmi kya kaam karta hai? vo bari qameez se kya bana raha hai?", "What work does this man do? What is he making from the big shirt?"),
            Line("قمیض اب کون پہن رہا ہے؟ کچھ سال بعد کیا ہوا؟", "क़मीज़ अब कौन पहन रहा है? कुछ साल बाद क्या हुआ?", "qameez ab kaun pehan raha hai? kuchh saal baad kya hua?", "Who is wearing the shirt now? What happened a few years later?"),
            Line("ماں نے قمیض سے کیا بنایا؟ اس میں کیا رکھیں گے؟", "माँ ने क़मीज़ से क्या बनाया? उसमें क्या रखेंगे?", "maan ne qameez se kya banaaya? us mein kya rakhenge?", "What did the mother make from the shirt? What will they keep in it?"),
            Line("لڑکی کے ہاتھ میں کیا ہے؟ اس کے کپڑے کہاں سے آئے؟", "लड़की के हाथ में क्या है? उसके कपड़े कहाँ से आए?", "larki ke haath mein kya hai? us ke kapre kahaan se aae?", "What is in the girl's hands? Where did its clothes come from?"),
        )),
        // A noisy wedding next door.
        WordlessStory("drum", listOf(
            Line("کیا وقت ہوا ہوگا؟ آدمی کیا کر رہا ہے؟", "क्या समय हुआ होगा? आदमी क्या कर रहा है?", "kya waqt hua hoga? aadmi kya kar raha hai?", "What time might it be? What is the man doing?"),
            Line("آواز کہاں سے آ رہی ہے؟ آدمی کو کیسا لگ رہا ہے؟", "आवाज़ कहाँ से आ रही है? आदमी को कैसा लग रहा है?", "aawaaz kahaan se aa rahi hai? aadmi ko kaisa lag raha hai?", "Where is the sound coming from? How does the man feel?"),
            Line("وہ کس کے دروازے پر کھڑا ہے؟ وہ کیا کہے گا؟", "वह किसके दरवाज़े पर खड़ा है? वह क्या कहेगा?", "vo kis ke darwaaze par khara hai? vo kya kahega?", "Whose door is he standing at? What will he say?"),
            Line("اندر کیا ہو رہا ہے؟ یہ لوگ اس سے کیا کہہ رہے ہیں؟", "अंदर क्या हो रहा है? ये लोग उससे क्या कह रहे हैं?", "andar kya ho raha hai? ye log us se kya keh rahe hain?", "What is going on inside? What are these people saying to him?"),
            Line("اب آدمی کیا کر رہا ہے؟ اس کا غصہ کہاں گیا؟", "अब आदमी क्या कर रहा है? उसका ग़ुस्सा कहाँ गया?", "ab aadmi kya kar raha hai? us ka ghussa kahaan gaya?", "What is the man doing now? Where did his anger go?"),
            Line("اب ڈھول کون بجا رہا ہے؟ کھڑکی میں کون ہے، اور وہ کیا کہہ رہا ہے؟", "अब ढोल कौन बजा रहा है? खिड़की में कौन है, और वह क्या कह रहा है?", "ab dhol kaun baja raha hai? khirki mein kaun hai, aur vo kya keh raha hai?", "Who is playing the drum now? Who is at the window, and what is he saying?"),
        )),
        // Two people with the same case.
        WordlessStory("bags", listOf(
            Line("یہ دونوں کہاں بیٹھے ہیں؟ ان کے بیگ کیسے ہیں؟", "ये दोनों कहाँ बैठे हैं? उनके बैग कैसे हैं?", "ye donon kahaan baithe hain? un ke baig kaise hain?", "Where are these two sitting? What are their bags like?"),
            Line("دونوں کو جلدی کیوں ہے؟ کس نے کس کا بیگ اٹھایا؟", "दोनों को जल्दी क्यों है? किसने किसका बैग उठाया?", "donon ko jaldi kyon hai? kis ne kis ka baig uthaaya?", "Why are they in a hurry? Who picked up whose bag?"),
            Line("بیگ میں سے کیا کیا نکلا؟ عورت کیا سوچ رہی ہے؟", "बैग में से क्या-क्या निकला? औरत क्या सोच रही है?", "baig mein se kya kya nikla? aurat kya soch rahi hai?", "What came out of the bag? What is the woman thinking?"),
            Line("اس کو بیگ میں کیا ملا؟ اب وہ کیا کرے گا؟", "उसको बैग में क्या मिला? अब वह क्या करेगा?", "us ko baig mein kya mila? ab vo kya karega?", "What did he find in the bag? What will he do now?"),
            Line("دونوں کہاں واپس آئے ہیں؟ وہ دوڑ کیوں رہے ہیں؟", "दोनों कहाँ वापस आए हैं? वे दौड़ क्यों रहे हैं?", "donon kahaan waapas aae hain? vo daur kyon rahe hain?", "Where have the two come back to? Why are they running?"),
            Line("اب دونوں کیا کر رہے ہیں؟ وہ کیا باتیں کر رہے ہوں گے؟", "अब दोनों क्या कर रहे हैं? वे क्या बातें कर रहे होंगे?", "ab donon kya kar rahe hain? vo kya baaten kar rahe honge?", "What are the two doing now? What might they be talking about?"),
        )),
    )
}
