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
    val PICTURES = listOf(
        // A cow stands in the road, and a dog has the baker's bread.
        BusyPicture("market", listOf(
            Line("گائے کہاں ہے؟", "गाय कहाँ है?", "gaay kahaan hai?", "Where is the cow?"),
            Line("بلی کہاں سو رہی ہے؟", "बिल्ली कहाँ सो रही है?", "billi kahaan so rahi hai?", "Where is the cat sleeping?"),
            Line("غبارے کہاں ہیں؟", "ग़ुब्बारे कहाँ हैं?", "ghubbaare kahaan hain?", "Where are the balloons?"),
            Line("ٹھیلے پر کون سے پھل ہیں؟", "ठेले पर कौन-से फल हैं?", "thele par kaun se phal hain?", "Which fruits are on the cart?"),
            Line("سر پر بوری کون لے جا رہا ہے؟", "सिर पर बोरी कौन ले जा रहा है?", "sar par bori kaun le ja raha hai?", "Who is carrying a sack on his head?"),
            Line("دکان پر کھڑی عورت کیا کہہ رہی ہوگی؟", "दुकान पर खड़ी औरत क्या कह रही होगी?", "dukaan par khari aurat kya keh rahi hogi?", "What might the woman at the shop be saying?"),
            Line("بس کیوں رکی ہوئی ہے؟", "बस क्यों रुकी हुई है?", "bas kyon ruki hui hai?", "Why has the bus stopped?"),
            Line("یہ آدمی کتے کے پیچھے کیوں بھاگ رہا ہے؟", "यह आदमी कुत्ते के पीछे क्यों भाग रहा है?", "yeh aadmi kutte ke peechhe kyon bhaag raha hai?", "Why is this man running after the dog?"),
        )),
        // The milk boils over, and the cat has the fish.
        BusyPicture("kitchen", listOf(
            Line("بلی کہاں بیٹھی ہے؟", "बिल्ली कहाँ बैठी है?", "billi kahaan baithi hai?", "Where is the cat sitting?"),
            Line("کتاب کہاں ہے؟", "किताब कहाँ है?", "kitaab kahaan hai?", "Where is the book?"),
            Line("پیاز کہاں رکھے ہیں؟", "प्याज़ कहाँ रखे हैं?", "pyaaz kahaan rakhe hain?", "Where are the onions?"),
            Line("روٹی کون بنا رہا ہے؟", "रोटी कौन बना रहा है?", "roti kaun bana raha hai?", "Who is making the bread?"),
            Line("اسٹول پر کھڑا لڑکا کیا کرنا چاہتا ہے؟", "स्टूल पर खड़ा लड़का क्या करना चाहता है?", "stool par khara larka kya karna chaahta hai?", "What does the boy on the stool want to do?"),
            Line("بچے نے آٹے کا کیا کیا؟", "बच्चे ने आटे का क्या किया?", "bachche ne aate ka kya kiya?", "What has the baby done with the flour?"),
            Line("باپ کیوں رو رہا ہے؟", "बाप क्यों रो रहा है?", "baap kyon ro raha hai?", "Why is the father crying?"),
            Line("دودھ کیوں ابل کر گر رہا ہے؟", "दूध क्यों उबलकर गिर रहा है?", "doodh kyon ubal kar gir raha hai?", "Why is the milk boiling over?"),
        )),
        // A boy up a tree with his ladder on the ground, and a goat with a shirt.
        BusyPicture("yard", listOf(
            Line("مرغی کہاں ہے؟", "मुर्ग़ी कहाँ है?", "murghi kahaan hai?", "Where is the hen?"),
            Line("بالٹی کہاں ہے؟", "बाल्टी कहाँ है?", "baalti kahaan hai?", "Where is the bucket?"),
            Line("لڑکا کہاں بیٹھا ہے؟", "लड़का कहाँ बैठा है?", "larka kahaan baitha hai?", "Where is the boy sitting?"),
            Line("چارپائی پر کون سو رہا ہے؟", "चारपाई पर कौन सो रहा है?", "chaarpaai par kaun so raha hai?", "Who is asleep on the cot?"),
            Line("رسی کے ساتھ لڑکی کیا کر رہی ہے؟", "रस्सी के साथ लड़की क्या कर रही है?", "rassi ke saath larki kya kar rahi hai?", "What is the girl doing with the rope?"),
            Line("درخت پر کتنے آم ہیں؟", "पेड़ पर कितने आम हैं?", "per par kitne aam hain?", "How many mangoes are on the tree?"),
            Line("لال ساڑی والی عورت کیوں چلا رہی ہے؟", "लाल साड़ी वाली औरत क्यों चिल्ला रही है?", "laal saari waali aurat kyon chilla rahi hai?", "Why is the woman in the red sari shouting?"),
            Line("لڑکا نیچے کیوں نہیں آ سکتا؟", "लड़का नीचे क्यों नहीं आ सकता?", "larka neeche kyon nahin aa sakta?", "Why can't the boy come down?"),
        )),
        // The train is leaving without a man, and a monkey is at somebody's banana.
        BusyPicture("station", listOf(
            Line("گھڑی کہاں ہے؟", "घड़ी कहाँ है?", "ghari kahaan hai?", "Where is the clock?"),
            Line("کتا کہاں سو رہا ہے؟", "कुत्ता कहाँ सो रहा है?", "kutta kahaan so raha hai?", "Where is the dog sleeping?"),
            Line("بندر کہاں بیٹھا ہے؟", "बंदर कहाँ बैठा है?", "bandar kahaan baitha hai?", "Where is the monkey sitting?"),
            Line("چائے کون بیچ رہا ہے؟", "चाय कौन बेच रहा है?", "chaai kaun bech raha hai?", "Who is selling tea?"),
            Line("قلی کے سر پر کتنے بیگ ہیں؟", "क़ुली के सिर पर कितने बैग हैं?", "quli ke sar par kitne baig hain?", "How many bags are on the porter's head?"),
            Line("بندر نے کیا لیا ہے؟", "बंदर ने क्या लिया है?", "bandar ne kya liya hai?", "What has the monkey taken?"),
            Line("یہ آدمی کیوں بھاگ رہا ہے؟", "यह आदमी क्यों भाग रहा है?", "yeh aadmi kyon bhaag raha hai?", "Why is this man running?"),
            Line("چھوٹا لڑکا کیوں رو رہا ہے؟", "छोटा लड़का क्यों रो रहा है?", "chhota larka kyon ro raha hai?", "Why is the little boy crying?"),
        )),
        // The dog has the cricket ball, and an ice cream is on the grass.
        BusyPicture("park", listOf(
            Line("گیند کہاں ہے؟", "गेंद कहाँ है?", "gend kahaan hai?", "Where is the ball?"),
            Line("پتنگ کہاں ہے؟", "पतंग कहाँ है?", "patang kahaan hai?", "Where is the kite?"),
            Line("پانی کہاں ہے؟", "पानी कहाँ है?", "paani kahaan hai?", "Where is the water?"),
            Line("جھولے پر کون بیٹھا ہے؟", "झूले पर कौन बैठा है?", "jhoole par kaun baitha hai?", "Who is on the swing?"),
            Line("بچے کیا کھیل رہے ہیں؟", "बच्चे क्या खेल रहे हैं?", "bachche kya khel rahe hain?", "What are the children playing?"),
            Line("بینچ پر بیٹھے لوگ کیسے لگ رہے ہیں؟", "बेंच पर बैठे लोग कैसे लग रहे हैं?", "bench par baithe log kaise lag rahe hain?", "How do the people on the bench look?"),
            Line("سب کتے کے پیچھے کیوں بھاگ رہے ہیں؟", "सब कुत्ते के पीछे क्यों भाग रहे हैं?", "sab kutte ke peechhe kyon bhaag rahe hain?", "Why is everyone running after the dog?"),
            Line("ہرے کپڑوں والی چھوٹی لڑکی کیوں رو رہی ہے؟", "हरे कपड़ों वाली छोटी लड़की क्यों रो रही है?", "hare kapron waali chhoti larki kyon ro rahi hai?", "Why is the little girl in green crying?"),
        )),
        // All that the teacher hasn't seen.
        BusyPicture("school", listOf(
            Line("کوا کہاں ہے؟", "कौवा कहाँ है?", "kawwa kahaan hai?", "Where is the crow?"),
            Line("بلی کہاں ہے؟", "बिल्ली कहाँ है?", "billi kahaan hai?", "Where is the cat?"),
            Line("دروازہ کہاں ہے؟", "दरवाज़ा कहाँ है?", "darwaaza kahaan hai?", "Where is the door?"),
            Line("کون سو رہا ہے؟", "कौन सो रहा है?", "kaun so raha hai?", "Who is asleep?"),
            Line("ٹیچر بورڈ پر کیا بنا رہی ہیں؟", "टीचर बोर्ड पर क्या बना रही हैं?", "teechar bord par kya bana rahi hain?", "What is the teacher drawing on the board?"),
            Line("کوے کو کون روٹی دے رہا ہے؟", "कौवे को कौन रोटी दे रहा है?", "kawwe ko kaun roti de raha hai?", "Who is giving the crow some bread?"),
            Line("میز پر پانی کیوں ہے؟", "मेज़ पर पानी क्यों है?", "mez par paani kyon hai?", "Why is there water on the table?"),
            Line("یہ لڑکا دیر سے کیوں آیا ہوگا؟", "यह लड़का देर से क्यों आया होगा?", "yeh larka der se kyon aaya hoga?", "Why might this boy have come late?"),
        )),
        // An uncle asleep in all that noise, and somebody under the table.
        BusyPicture("wedding", listOf(
            Line("دلہن کہاں ہے؟", "दुल्हन कहाँ है?", "dulhan kahaan hai?", "Where is the bride?"),
            Line("ڈھول کہاں ہے؟", "ढोल कहाँ है?", "dhol kahaan hai?", "Where is the drum?"),
            Line("بکری کہاں ہے؟", "बकरी कहाँ है?", "bakri kahaan hai?", "Where is the goat?"),
            Line("تصویر کون کھینچ رہا ہے؟", "तस्वीर कौन खींच रहा है?", "tasveer kaun kheench raha hai?", "Who is taking a photo?"),
            Line("کتنے لوگ ناچ رہے ہیں؟", "कितने लोग नाच रहे हैं?", "kitne log naach rahe hain?", "How many people are dancing?"),
            Line("میز کے نیچے لڑکا کیا کر رہا ہے؟", "मेज़ के नीचे लड़का क्या कर रहा है?", "mez ke neeche larka kya kar raha hai?", "What is the boy doing under the table?"),
            Line("دادی کیوں رو رہی ہیں؟", "दादी क्यों रो रही हैं?", "daadi kyon ro rahi hain?", "Why is the grandmother crying?"),
            Line("کرسی پر بیٹھا آدمی کیوں سو گیا؟", "कुर्सी पर बैठा आदमी क्यों सो गया?", "kursi par baitha aadmi kyon so gaya?", "Why has the man on the chair fallen asleep?"),
        )),
        // The needle is ready, and one patient is under the bench.
        BusyPicture("clinic", listOf(
            Line("ڈاکٹر کہاں ہیں؟", "डॉक्टर कहाँ हैं?", "doctor kahaan hain?", "Where is the doctor?"),
            Line("چھوٹا بچہ کہاں بیٹھا ہے؟", "छोटा बच्चा कहाँ बैठा है?", "chhota bachcha kahaan baitha hai?", "Where is the baby sitting?"),
            Line("دوائیں کہاں رکھی ہیں؟", "दवाएँ कहाँ रखी हैं?", "dawaaen kahaan rakhi hain?", "Where are the medicines kept?"),
            Line("کس کے پاؤں پر پٹی ہے؟", "किसके पाँव पर पट्टी है?", "kis ke paaon par patti hai?", "Whose foot has a bandage on it?"),
            Line("ڈاکٹر کے ہاتھ میں کیا ہے؟", "डॉक्टर के हाथ में क्या है?", "doctor ke haath mein kya hai?", "What is in the doctor's hand?"),
            Line("پگڑی والے بابا کو کیا تکلیف ہوگی؟", "पगड़ी वाले बाबा को क्या तकलीफ़ होगी?", "pagri waale baaba ko kya takleef hogi?", "What might be troubling the old man in the turban?"),
            Line("لڑکا بینچ کے نیچے کیوں چھپا ہے؟", "लड़का बेंच के नीचे क्यों छिपा है?", "larka bench ke neeche kyon chhupa hai?", "Why is the boy hiding under the bench?"),
            Line("کاغذ کیوں اڑ رہے ہیں؟", "काग़ज़ क्यों उड़ रहे हैं?", "kaaghaz kyon ur rahe hain?", "Why are the papers flying about?"),
        )),
        // A man in the water, a buffalo that likes it there, and a shoe on a line.
        BusyPicture("river", listOf(
            Line("بھینس کہاں ہے؟", "भैंस कहाँ है?", "bhains kahaan hai?", "Where is the buffalo?"),
            Line("ٹوپی کہاں ہے؟", "टोपी कहाँ है?", "topi kahaan hai?", "Where is the hat?"),
            Line("سائیکل کہاں ہے؟", "साइकिल कहाँ है?", "saikil kahaan hai?", "Where is the bicycle?"),
            Line("بڑی کشتی میں کون کون بیٹھا ہے؟", "बड़ी कश्ती में कौन-कौन बैठा है?", "bari kashti mein kaun kaun baitha hai?", "Who is sitting in the big boat?"),
            Line("لڑکے کو مچھلی کی جگہ کیا ملا؟", "लड़के को मछली की जगह क्या मिला?", "larke ko machhli ki jagah kya mila?", "What did the boy get instead of a fish?"),
            Line("یہ دونوں عورتیں کیا کر رہی ہیں؟", "ये दोनों औरतें क्या कर रही हैं?", "ye donon auraten kya kar rahi hain?", "What are these two women doing?"),
            Line("یہ آدمی پانی میں کیوں گرا ہوگا؟", "यह आदमी पानी में क्यों गिरा होगा?", "yeh aadmi paani mein kyon gira hoga?", "Why might this man have fallen into the water?"),
            Line("بھینس باہر کیوں نہیں آنا چاہتی؟", "भैंस बाहर क्यों नहीं आना चाहती?", "bhains baahar kyon nahin aana chaahti?", "Why doesn't the buffalo want to come out?"),
        )),
        // A tractor in the mud, a goat on the roof, and birds at the grain.
        BusyPicture("village", listOf(
            Line("بکری کہاں کھڑی ہے؟", "बकरी कहाँ खड़ी है?", "bakri kahaan khari hai?", "Where is the goat standing?"),
            Line("کنواں کہاں ہے؟", "कुआँ कहाँ है?", "kuaan kahaan hai?", "Where is the well?"),
            Line("چڑیاں کہاں ہیں؟", "चिड़ियाँ कहाँ हैं?", "chiriyaan kahaan hain?", "Where are the birds?"),
            Line("گائے کا دودھ کون نکال رہا ہے؟", "गाय का दूध कौन निकाल रहा है?", "gaay ka doodh kaun nikaal raha hai?", "Who is milking the cow?"),
            Line("ٹریکٹر کو کتنے لوگ دھکا دے رہے ہیں؟", "ट्रैक्टर को कितने लोग धक्का दे रहे हैं?", "traiktar ko kitne log dhakka de rahe hain?", "How many people are pushing the tractor?"),
            Line("ٹریکٹر پر بیٹھا آدمی کیا کر رہا ہے؟", "ट्रैक्टर पर बैठा आदमी क्या कर रहा है?", "traiktar par baitha aadmi kya kar raha hai?", "What is the man on the tractor doing?"),
            Line("کنویں کے پاس لڑکی کیوں رو رہی ہے؟", "कुएँ के पास लड़की क्यों रो रही है?", "kuen ke paas larki kyon ro rahi hai?", "Why is the girl by the well crying?"),
            Line("ٹریکٹر آگے کیوں نہیں جا رہا؟", "ट्रैक्टर आगे क्यों नहीं जा रहा?", "traiktar aage kyon nahin ja raha?", "Why isn't the tractor moving?"),
        )),
        // Everyone under one awning, and an umbrella for a goat.
        BusyPicture("rain", listOf(
            Line("گاڑی کہاں ہے؟", "गाड़ी कहाँ है?", "gaari kahaan hai?", "Where is the car?"),
            Line("بلی کہاں ہے؟", "बिल्ली कहाँ है?", "billi kahaan hai?", "Where is the cat?"),
            Line("مینڈک کہاں ہے؟", "मेंढक कहाँ है?", "mendhak kahaan hai?", "Where is the frog?"),
            Line("پانی میں کون ناچ رہا ہے؟", "पानी में कौन नाच रहा है?", "paani mein kaun naach raha hai?", "Who is dancing in the water?"),
            Line("لڑکی نے کاغذ سے کیا بنایا ہے؟", "लड़की ने काग़ज़ से क्या बनाया है?", "larki ne kaaghaz se kya banaaya hai?", "What has the girl made out of paper?"),
            Line("دکان میں کیا بک رہا ہے؟", "दुकान में क्या बिक रहा है?", "dukaan mein kya bik raha hai?", "What is being sold in the shop?"),
            Line("سفید کپڑوں والا آدمی کیوں ناراض ہے؟", "सफ़ेद कपड़ों वाला आदमी क्यों नाराज़ है?", "safed kapron waala aadmi kyon naaraaz hai?", "Why is the man in white clothes angry?"),
            Line("بابا چھتری بکری کے اوپر کیوں پکڑے ہوئے ہیں؟", "बाबा छतरी बकरी के ऊपर क्यों पकड़े हुए हैं?", "baaba chhatri bakri ke oopar kyon pakre hue hain?", "Why is the old man holding the umbrella over the goat?"),
        )),
        // A waiter in the air, a fly in the soup, and a secret under the table.
        BusyPicture("cafe", listOf(
            Line("کتا کہاں ہے؟", "कुत्ता कहाँ है?", "kutta kahaan hai?", "Where is the dog?"),
            Line("آگ کہاں جل رہی ہے؟", "आग कहाँ जल रही है?", "aag kahaan jal rahi hai?", "Where is the fire burning?"),
            Line("ٹرک کہاں کھڑا ہے؟", "ट्रक कहाँ खड़ा है?", "trak kahaan khara hai?", "Where is the lorry?"),
            Line("ٹرک میں کون سو رہا ہے؟", "ट्रक में कौन सो रहा है?", "trak mein kaun so raha hai?", "Who is asleep in the lorry?"),
            Line("لڑکا چپکے سے کیا کر رہا ہے؟", "लड़का चुपके से क्या कर रहा है?", "larka chupke se kya kar raha hai?", "What is the boy secretly doing?"),
            Line("داڑھی والے آدمی کے سوپ میں کیا ہے؟", "दाढ़ी वाले आदमी के सूप में क्या है?", "daarhi waale aadmi ke soop mein kya hai?", "What is in the bearded man's soup?"),
            Line("ٹرے والا آدمی کیوں گر گیا؟", "ट्रे वाला आदमी क्यों गिर गया?", "tre waala aadmi kyon gir gaya?", "Why did the man with the tray fall?"),
            Line("دکان دار لال قمیض والے سے کیوں ناراض ہے؟", "दुकानदार लाल क़मीज़ वाले से क्यों नाराज़ है?", "dukaandaar laal qameez waale se kyon naaraaz hai?", "Why is the owner angry with the man in the red shirt?"),
        )),
        // A lost boy, and parents who look the other way.
        BusyPicture("fair", listOf(
            Line("بڑا جھولا کہاں ہے؟", "बड़ा झूला कहाँ है?", "bara jhoola kahaan hai?", "Where is the big wheel?"),
            Line("مٹھائی کہاں مل رہی ہے؟", "मिठाई कहाँ मिल रही है?", "mithaai kahaan mil rahi hai?", "Where are the sweets being sold?"),
            Line("پولیس والا کہاں ہے؟", "पुलिस वाला कहाँ है?", "pulis waala kahaan hai?", "Where is the policeman?"),
            Line("کندھوں پر کون بیٹھا ہے؟", "कंधों पर कौन बैठा है?", "kandhon par kaun baitha hai?", "Who is sitting on somebody's shoulders?"),
            Line("ہوا میں کتنے غبارے ہیں؟", "हवा में कितने ग़ुब्बारे हैं?", "hawa mein kitne ghubbaare hain?", "How many balloons are in the air?"),
            Line("بابا کی داڑھی میں کیا لگا ہے؟", "बाबा की दाढ़ी में क्या लगा है?", "baaba ki daarhi mein kya laga hai?", "What is stuck in the old man's beard?"),
            Line("یہ لڑکا کیوں رو رہا ہے؟", "यह लड़का क्यों रो रहा है?", "yeh larka kyon ro raha hai?", "Why is this boy crying?"),
            Line("غبارے والا کیوں اچھل رہا ہے؟", "ग़ुब्बारे वाला क्यों उछल रहा है?", "ghubbaare waala kyon uchhal raha hai?", "Why is the balloon seller jumping?"),
        )),
        // Kites, a monkey with a shirt, and a kite among the pickles.
        BusyPicture("roofs", listOf(
            Line("سورج کہاں ہے؟", "सूरज कहाँ है?", "sooraj kahaan hai?", "Where is the sun?"),
            Line("بندر کہاں ہے؟", "बंदर कहाँ है?", "bandar kahaan hai?", "Where is the monkey?"),
            Line("اچار کہاں رکھا ہے؟", "अचार कहाँ रखा है?", "achaar kahaan rakha hai?", "Where is the pickle?"),
            Line("پتنگ کون کون اڑا رہا ہے؟", "पतंग कौन-कौन उड़ा रहा है?", "patang kaun kaun ura raha hai?", "Who is flying a kite?"),
            Line("پڑوسنیں ایک دوسرے کو کیا دے رہی ہیں؟", "पड़ोसिनें एक-दूसरे को क्या दे रही हैं?", "parosanen ek doosre ko kya de rahi hain?", "What are the neighbours passing each other?"),
            Line("کھڑکی والے آدمی نے کیا کہا ہوگا؟", "खिड़की वाले आदमी ने क्या कहा होगा?", "khirki waale aadmi ne kya kaha hoga?", "What might the man at the window have said?"),
            Line("لال ساڑی والی عورت بندر سے کیوں ناراض ہے؟", "लाल साड़ी वाली औरत बंदर से क्यों नाराज़ है?", "laal saari waali aurat bandar se kyon naaraaz hai?", "Why is the woman in the red sari angry with the monkey?"),
            Line("دادی کیوں چلا رہی ہیں؟", "दादी क्यों चिल्ला रही हैं?", "daadi kyon chilla rahi hain?", "Why is the grandmother shouting?"),
        )),
        // A sofa too big for its door, and a cat that isn't lost at all.
        BusyPicture("moving", listOf(
            Line("بلی کہاں ہے؟", "बिल्ली कहाँ है?", "billi kahaan hai?", "Where is the cat?"),
            Line("کرسی کہاں رکھی ہے؟", "कुर्सी कहाँ रखी है?", "kursi kahaan rakhi hai?", "Where is the chair?"),
            Line("پودا کہاں ہے؟", "पौधा कहाँ है?", "paudha kahaan hai?", "Where is the plant?"),
            Line("چائے کون لایا ہے؟", "चाय कौन लाया है?", "chaai kaun laaya hai?", "Who has brought tea?"),
            Line("گدے کے اوپر لڑکا کیا کر رہا ہے؟", "गद्दे के ऊपर लड़का क्या कर रहा है?", "gadde ke oopar larka kya kar raha hai?", "What is the boy doing above the mattress?"),
            Line("ڈبے سے کیا کیا گرا ہے؟", "डिब्बे से क्या-क्या गिरा है?", "dibbe se kya kya gira hai?", "What has fallen out of the box?"),
            Line("صوفہ اندر کیوں نہیں جا رہا؟", "सोफ़ा अंदर क्यों नहीं जा रहा?", "sofa andar kyon nahin ja raha?", "Why won't the sofa go in?"),
            Line("چھوٹی لڑکی کیوں رو رہی ہے؟", "छोटी लड़की क्यों रो रही है?", "chhoti larki kyon ro rahi hai?", "Why is the little girl crying?"),
        )),
        // A barber who watches the match, and a tailor who sews himself to a shirt.
        BusyPicture("trades", listOf(
            Line("ٹی وی کہاں ہے؟", "टीवी कहाँ है?", "tee-vee kahaan hai?", "Where is the television?"),
            Line("مرغی کہاں بیٹھی ہے؟", "मुर्ग़ी कहाँ बैठी है?", "murghi kahaan baithi hai?", "Where is the hen sitting?"),
            Line("درزی کہاں ہے؟", "दर्ज़ी कहाँ है?", "darzi kahaan hai?", "Where is the tailor?"),
            Line("سائیکل کون ٹھیک کر رہا ہے؟", "साइकिल कौन ठीक कर रहा है?", "saikil kaun theek kar raha hai?", "Who is mending the bicycle?"),
            Line("موچی کے پاس کتنی چپلیں ہیں؟", "मोची के पास कितनी चप्पलें हैं?", "mochi ke paas kitni chappalen hain?", "How many slippers does the cobbler have?"),
            Line("یہ عورت مٹی سے کیا بنا رہی ہے؟", "यह औरत मिट्टी से क्या बना रही है?", "yeh aurat mitti se kya bana rahi hai?", "What is this woman making out of clay?"),
            Line("نائی نے بال غلط کیوں کاٹے؟", "नाई ने बाल ग़लत क्यों काटे?", "naai ne baal ghalat kyon kaate?", "Why did the barber cut the hair wrong?"),
            Line("سیڑھی پر کھڑا آدمی کیوں ڈر رہا ہے؟", "सीढ़ी पर खड़ा आदमी क्यों डर रहा है?", "seerhi par khara aadmi kyon dar raha hai?", "Why is the man on the ladder frightened?"),
        )),
    )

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
