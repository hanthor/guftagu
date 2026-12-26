package app.guftagu

/** One audio-first, meaning-forced contrast item (no textbook fill-in-the-blank clozes). */
data class ContrastItem(
    val spoken: Line,
    val prompt: Line,
    val rightOption: Line,
    val foilOption: Line,
)

/** A high-friction Hindustani construction or pragmatic frame, surfaced in Phase 3+ after comprehension breakdowns or audio flooding. */
data class GrammarFrame(
    val id: String,
    val realRoute: String,
    val title: Line,
    val why: Line,
    val contrasts: List<ContrastItem>,
    private val matchHi: Regex,
    private val matchUr: Regex,
) {
    fun matches(line: Line): Boolean = matchHi.containsMatchIn(line.hi) || matchUr.containsMatchIn(line.ur)
}

/** Eight core Hindustani morphosyntactic & pragmatic frames matched to `real.txt` sets. */
object Frames {
    val ALL: List<GrammarFrame> = listOf(
        GrammarFrame(
            id = "ne",
            realRoute = "form:ne",
            title = Line("نے اور فعل کی مطابقت", "ने और क्रिया का मेल", "ne aur kriya ka mel", "Past-tense 'ne' and verb agreement"),
            why = Line(
                "کچھ کیا ہو تو کرنے والے کے ساتھ «نے» آتا ہے، اور فعل چیز سے ملتا ہے (روٹی کھائی)۔ خود آئے گئے ہوں تو «نے» نہیں آتا (لڑکا آیا)۔",
                "कुछ किया हो तो करने वाले के साथ 'ने' आता है, और क्रिया चीज़ से मिलती है (रोटी खाई)। ख़ुद आए-गए हों तो 'ने' नहीं आता (लड़का आया)।",
                "kuchh kiya ho to karne waale ke saath 'ne' aata hai, aur kriya cheez se milti hai (roti khaai). khud aaye-gaye hon to 'ne' nahin aata (ladka aaya).",
                "With 'ne', the action landed on something and the verb matches that thing (roti khaai). Without 'ne', the verb matches the person who moved (ladka aaya).",
            ),
            contrasts = listOf(
                ContrastItem(
                    spoken = Line("لڑکے نے روٹی کھائی۔", "लड़के ने रोटी खाई।", "ladke ne roti khaai.", "The boy ate the flatbread."),
                    prompt = Line("فعل کس لفظ کے حساب سے بدلا؟", "क्रिया किस शब्द के हिसाब से बदली?", "kriya kis shabd ke hisaab se badli?", "What shaped the verb ending 'khaai'?"),
                    rightOption = Line("روٹی (وہ چیز جو کھائی گئی)", "रोटी (जो चीज़ खाई गई)", "roti (the thing eaten)", "The flatbread (the thing eaten)"),
                    foilOption = Line("لڑکا (کھانے والا)", "लड़का (खाने वाला)", "ladka (the boy)", "The boy (the doer)"),
                ),
                ContrastItem(
                    spoken = Line("لڑکا کل گھر آیا۔", "लड़का कल घर आया।", "ladka kal ghar aaya.", "The boy came home yesterday."),
                    prompt = Line("اس جملے میں کیا ہوا؟", "इस वाक्य में क्या हुआ?", "is vaakya mein kya hua?", "What kind of past action is this?"),
                    rightOption = Line("کوئی خود آیا، کسی چیز پر کام نہیں ہوا", "कोई ख़ुद आया, किसी चीज़ पर काम नहीं हुआ", "koi khud aaya", "Someone moved — no object acted on"),
                    foilOption = Line("اس نے کسی چیز کے ساتھ کچھ کیا", "उसने किसी चीज़ के साथ कुछ किया", "usne kisi cheez par kaam kiya", "He acted upon an object"),
                ),
                ContrastItem(
                    spoken = Line("ماں نے دو آم خریدے۔", "माँ ने दो आम ख़रीदे।", "maa ne do aam khareede.", "Mother bought two mangoes."),
                    prompt = Line("فعل جمع «خریدے» کیوں آیا؟", "क्रिया बहुवचन 'ख़रीदे' क्यों आई?", "kriya 'khareede' kyon aayi?", "Why is the verb plural 'khareede'?"),
                    rightOption = Line("دو آم (ایک سے زیادہ چیزیں)", "दो आम (एक से ज़्यादा चीज़ें)", "do aam (plural object)", "Because of the two mangoes"),
                    foilOption = Line("ماں (جمع احترام)", "माँ (आदर)", "maa (respect)", "Because of Mother"),
                ),
                ContrastItem(
                    spoken = Line("لڑکی صبح بازار گئی۔", "लड़की सुबह बाज़ार गई।", "ladki subah bazaar gayi.", "The girl went to the market in the morning."),
                    prompt = Line("اس میں «نے» کیوں نہیں ہے؟", "इसमें 'ने' क्यों नहीं है?", "ismein 'ne' kyon nahin hai?", "Why is there no 'ne' here?"),
                    rightOption = Line("جانا خود کی حرکت ہے، فعل لڑکی سے ملا", "जाना ख़ुद की हरकत है, क्रिया लड़की से मिली", "jaana khud ki harkat hai", "Going is self-movement; the verb matches the girl"),
                    foilOption = Line("بازار مؤنث ہے", "बाज़ार स्त्रीलिंग है", "bazaar feminine hai", "Because market is feminine"),
                ),
            ),
            matchHi = Regex("""(?:^|\s)(?:मैंने|तुमने|उसने|उन्होंने|हमने|आपने|ने)(?:\s|$)"""),
            matchUr = Regex("""(?:^|\s)(?:نے)(?:\s|$)"""),
        ),
        GrammarFrame(
            id = "need",
            realRoute = "form:need",
            title = Line("چاہیے اور پڑنا", "चाहिए और पड़ना", "chaahiye aur padna", "Should vs. have to"),
            why = Line(
                "«چاہیے» اچھی رائے یا نصیحت ہے۔ «پڑتا ہے / پڑے گا» مجبوری ہے جس کے بغیر کام نہیں چلتا۔",
                "'चाहिए' अच्छी राय या सलाह है। 'पड़ता है / पड़ेगा' मजबूरी है जिसके बिना काम नहीं चलता।",
                "'chaahiye' achhi raay ya salaah hai. 'padta hai / padega' majboori hai.",
                "'chaahiye' means it's a good idea; 'padta hai / padega' means you can't avoid it.",
            ),
            contrasts = listOf(
                ContrastItem(
                    spoken = Line("آپ کو پہلے پیسے دینے پڑیں گے۔", "आपको पहले पैसे देने पड़ेंगे।", "aapko pehle paise dene padenge.", "You'll have to pay first."),
                    prompt = Line("کہنے والے کا مطلب کیا ہے؟", "कहने वाले का मतलब क्या है?", "kehne waale ka matlab kya hai?", "What does the speaker mean?"),
                    rightOption = Line("اس کے بغیر کام نہیں ہوگا (لازمی)", "इसके बिना काम नहीं होगा (अनिवार्य)", "laazmi hai", "It's required — no way around it"),
                    foilOption = Line("یہ صرف ایک مشورہ ہے", "यह सिर्फ़ एक सलाह है", "sirf salaah hai", "It's just a friendly tip"),
                ),
                ContrastItem(
                    spoken = Line("بچوں کو آرام کرنا چاہیے۔", "बच्चों को आराम करना चाहिए।", "bachchon ko aaraam karna chaahiye.", "The children should rest."),
                    prompt = Line("اس جملے کا لہجہ کیسا ہے؟", "इस वाक्य का भाव कैसा है?", "is vaakya ka bhaav kaisa hai?", "What is the tone here?"),
                    rightOption = Line("اچھی بات یا مشورہ", "अच्छी बात या सलाह", "achhi baat ya salaah", "Advice — what would be good"),
                    foilOption = Line("سخت قانون یا مجبوری", "सख़्त नियम या मजबूरी", "sakht majboori", "A strict unavoidable rule"),
                ),
                ContrastItem(
                    spoken = Line("ہمیں روز جلدی اٹھنا پڑتا ہے۔", "हमें रोज़ जल्दी उठना पड़ता है।", "humein roz jaldi uthna padta hai.", "We have to wake up early every day."),
                    prompt = Line("کیا وہ اپنی خوشی سے جلدی اٹھتے ہیں؟", "क्या वे अपनी ख़ुशी से जल्दी उठते हैं?", "kya ve apni khushi se uthte hain?", "Do they wake up early just by choice?"),
                    rightOption = Line("نہیں، کام کی مجبوری ہے", "नहीं, काम की मजबूरी है", "majboori hai", "No — routine/obligation forces it"),
                    foilOption = Line("ہاں، بس ایک اچھی عادت بتائی", "हाँ, बस अच्छी सलाह दी", "achhi salaah hai", "They're just recommending it"),
                ),
                ContrastItem(
                    spoken = Line("اب تک تو آرڈر آ جانا چاہیے تھا۔", "अब तक तो ऑर्डर आ जाना चाहिए था।", "ab tak to order aa jaana chaahiye tha.", "The order should have arrived by now."),
                    prompt = Line("کہنے والا کیا کہہ رہا ہے؟", "कहने वाला क्या कह रहा है?", "kehne waala kya keh raha hai?", "What is the speaker expressing?"),
                    rightOption = Line("توقع تھی پر ابھی ہوا نہیں", "उम्मीद थी पर अभी हुआ नहीं", "ummeed thi par hua nahin", "An expectation that wasn't met yet"),
                    foilOption = Line("آرڈر کل آنا طے ہوا ہے", "ऑर्डर कल आना तय हुआ है", "kal aana tay hai", "It's scheduled to arrive tomorrow"),
                ),
            ),
            matchHi = Regex("""चाहिए|पड़ेगा|पड़ेंग|पड़ता|पड़ती|पड़ते"""),
            matchUr = Regex("""چاہیے|پڑے\s*گا|پڑیں\s*گے|پڑتا|پڑتی|پڑتے"""),
        ),
        GrammarFrame(
            id = "can",
            realRoute = "form:can",
            title = Line("سکنا اور پانا", "सकना और पाना", "sakna aur paana", "Ability vs. managing to"),
            why = Line(
                "«سکنا» طاقت یا اجازت بتاتا ہے۔ «پانا» حالات بتاتا ہے کہ کوشش کر کے ہو پایا یا نہیں (اکثر نفی میں: نہیں ہو پائے گا)۔",
                "'सकना' ताक़त या इजाज़त बताता है। 'पाना' हालात बताता है कि कोशिश के बाद हो पाया या नहीं (अक्सर मना करने में: नहीं हो पाएगा)।",
                "'sakna' taaqat ya ijaazat batata hai. 'paana' haalaat batata hai.",
                "'sakna' states ability or permission; 'paana' expresses whether circumstances let you manage it.",
            ),
            contrasts = listOf(
                ContrastItem(
                    spoken = Line("میں کل ان سے مل نہیں پایا۔", "मैं कल उनसे मिल नहीं पाया।", "main kal unse mil nahin paaya.", "I couldn't manage to meet them yesterday."),
                    prompt = Line("اس سے کیا پتا چلتا ہے؟", "इससे क्या पता चलता है?", "isse kya pata chalta hai?", "What does this imply?"),
                    rightOption = Line("چاہا یا کوشش کی، مگر حالات سے نہ ہوا", "चाहा या कोशिश की, पर हालात से न हुआ", "koshish ki par na hua", "Wanted to / tried, but circumstances blocked it"),
                    foilOption = Line("ملنے کا ہنر نہیں آتا", "मिलने का हुनर नहीं आता", "hunar nahin aata", "Doesn't have the skill to meet"),
                ),
                ContrastItem(
                    spoken = Line("آج شام نہیں ہو پائے گا۔", "आज शाम नहीं हो पाएगा।", "aaj shaam nahin ho paayega.", "It won't be possible this evening."),
                    prompt = Line("یہ جملہ کیسا لگتا ہے؟", "यह वाक्य कैसा लगता है?", "yeh vaakya kaisa lagta hai?", "How does this refusal sound?"),
                    rightOption = Line("نرم انکار، جیسے بات بس میں نہ ہو", "नरम मनाही, जैसे बात बस में न हो", "narm manaahi", "A soft refusal blamed on circumstances"),
                    foilOption = Line("غصے سے صاف انکار", "गुस्से से साफ़ मनाही", "gusse se manaahi", "An angry blunt refusal"),
                ),
                ContrastItem(
                    spoken = Line("کیا میں کل تین بجے آ سکتا ہوں؟", "क्या मैं कल तीन बजे आ सकता हूँ?", "kya main kal teen baje aa sakta hoon?", "May I come at three tomorrow?"),
                    prompt = Line("وہ کیا پوچھ رہا ہے؟", "वह क्या पूछ रहा है?", "woh kya poochh raha hai?", "What is the speaker asking?"),
                    rightOption = Line("اجازت یا موقع ہے یا نہیں", "इजाज़त या सुविधा है या नहीं", "ijaazat poochh raha hai", "Asking permission / whether it's possible"),
                    foilOption = Line("کل کا قصہ سنا رہا ہے", "कल का क़िस्सा सुना रहा है", "kal ka qissa", "Describing what failed yesterday"),
                ),
                ContrastItem(
                    spoken = Line("ابھی بارش میں نکل نہیں پائیں گے۔", "अभी बारिश में निकल नहीं पाएँगे।", "abhi baarish mein nikal nahin paayenge.", "We won't be able to get out in the rain right now."),
                    prompt = Line("کیوں نہیں نکلیں گے؟", "क्यों नहीं निकलेंगे?", "kyon nahin niklenge?", "Why can't they leave?"),
                    rightOption = Line("موسم کے حالات روک رہے ہیں", "मौसम के हालात रोक रहे हैं", "mausam rok raha hai", "Outside circumstances (rain) prevent it"),
                    foilOption = Line("کسی نے اجازت نہیں دی", "किसी ने इजाज़त नहीं दी", "ijaazat nahin di", "Someone refused permission"),
                ),
            ),
            matchHi = Regex("""सकता|सकती|सकते|पाया|पाई|पाए|पाएगा|पाएँगे"""),
            matchUr = Regex("""سکتا|سکتی|سکتے|پایا|پائی|پائے|پائے\s*گا|پائیں\s*گے"""),
        ),
        GrammarFrame(
            id = "do",
            realRoute = "form:do",
            title = Line("دینا اور لینا والے فعل", "देना और लेना वाली क्रियाएँ", "dena aur lena waali kriyaayein", "Outward 'dena' vs. inward 'lena'"),
            why = Line(
                "«دینا» دوسرے کے لیے یا باہر کی طرف کیا گیا کام ہے۔ «لینا» اپنے لیے یا اندر کی طرف کیا گیا کام ہے۔",
                "'देना' किसी और के लिए या बाहर की तरफ़ किया काम है। 'लेना' अपने लिए या अपने पास रखा काम है।",
                "'dena' doosre ke liye kiya kaam hai; 'lena' apne liye kiya kaam hai.",
                "Helper 'dena' sends the action outward (often for someone else); 'lena' brings it inward (for oneself).",
            ),
            contrasts = listOf(
                ContrastItem(
                    spoken = Line("اس نے نمبر لکھ دیا۔", "उसने नंबर लिख दिया।", "usne number likh diya.", "They wrote the number down (for someone)."),
                    prompt = Line("نمبر کس کے فائدے کے لیے لکھا؟", "नंबर किसके लिए लिखा?", "number kiske liye likha?", "Who was the number written for?"),
                    rightOption = Line("کسی دوسرے کے لیے / باہر کی طرف", "किसी और के लिए / दूसरे को दिया", "doosre ke liye", "For someone else (outward)"),
                    foilOption = Line("صرف اپنے پاس رکھنے کے لیے", "सिर्फ़ अपने पास रखने के लिए", "apne liye", "Just to keep for themselves"),
                ),
                ContrastItem(
                    spoken = Line("اس نے نمبر لکھ لیا۔", "उसने नंबर लिख लिया।", "usne number likh liya.", "They jotted the number down (for themselves)."),
                    prompt = Line("اس میں «لیا» کیا بتاتا ہے؟", "इसमें 'लिया' क्या बताता है?", "ismein 'liya' kya batata hai?", "What does 'liya' tell you?"),
                    rightOption = Line("اپنے لیے / اپنے پاس سنبھال لیا", "अपने लिए / अपने पास सँभाल लिया", "apne liye", "For themselves (inward)"),
                    foilOption = Line("دوسرے کو کاغذ دے دیا", "दूसरे को काग़ज़ दे दिया", "doosre ko diya", "Handed it over to someone else"),
                ),
                ContrastItem(
                    spoken = Line("ذرا یہ کتاب پڑھ دیجیے۔", "ज़रा यह किताब पढ़ दीजिए।", "zara yeh kitaab padh deejiye.", "Please read this book (aloud for me)."),
                    prompt = Line("پڑھنا کس کے لیے ہو رہا ہے؟", "पढ़ना किसके लिए हो रहा है?", "padhna kiske liye ho raha hai?", "Who benefits from the reading?"),
                    rightOption = Line("سننے والے کے لیے (مدد)", "सुनने वाले के लिए (मदद)", "madad ke liye", "For the listener (a favour)"),
                    foilOption = Line("خاموشی سے خود کے لیے", "ख़ामोशी से ख़ुद के लिए", "khud ke liye", "Silently for the reader alone"),
                ),
                ContrastItem(
                    spoken = Line("میں نے سب کچھ دیکھ لیا ہے۔", "मैंने सब कुछ देख लिया है।", "maine sab kuchh dekh liya hai.", "I've seen/checked everything already."),
                    prompt = Line("«لیا» سے کیا مطلب نکلا؟", "’लिया’ से क्या भाव आया?", "'liya' se kya bhaav aaya?", "What nuance does 'liya' add?"),
                    rightOption = Line("خود اپنے لیے مکمل دیکھ لیا", "ख़ुद अपने लिए पूरा देख लिया", "poora dekh liya", "Fully taken in / checked for oneself"),
                    foilOption = Line("کسی اور کو دکھایا", "किसी और को दिखाया", "doosre ko dikhaaya", "Showed it to somebody else"),
                ),
            ),
            matchHi = Regex("""(?:कर|लिख|बता|पढ़|देख|रख|भेज|बना)\s*(?:दीजिए|दिया|दूँगा|देंगे|लीजिए|लिया|लूँगा|लेंगे)"""),
            matchUr = Regex("""(?:کر|لکھ|بتا|پڑھ|دیکھ|رکھ|بھیج|بنا)\s*(?:دیجیے|دیا|دوں\s*گا|دیں\s*گے|لیجیے|لیا|لوں\s*گا|لیں\s*گے)"""),
        ),
        GrammarFrame(
            id = "used",
            realRoute = "form:used",
            title = Line("کرتے تھے اور ایک بار کا کام", "करते थे और एक बार का काम", "karte the aur ek baar ka kaam", "Habitual past vs. one-time event"),
            why = Line(
                "«کرتے تھے / جایا کرتے تھے» بار بار کی پرانی عادت ہے۔ سادہ ماضی «گئے / کیا» ایک بار کے کام کے لیے آتا ہے۔",
                "'करते थे / जाया करते थे' बार-बार की पुरानी आदत है। 'गए / किया' एक बार के काम के लिए आता है।",
                "'karte the / jaaya karte the' puraani aadat hai; 'gaye / kiya' ek baar ka kaam hai.",
                "'karte the / jaaya karte the' describes a repeated past habit; 'gaye / kiya' marks a single finished event.",
            ),
            contrasts = listOf(
                ContrastItem(
                    spoken = Line("ہم ندی میں نہایا کرتے تھے۔", "हम नदी में नहाया करते थे।", "hum nadi mein nahaaya karte the.", "We used to bathe in the river."),
                    prompt = Line("یہ کتنی بار ہوا؟", "यह कितनी बार हुआ?", "yeh kitni baar hua?", "How often did this happen?"),
                    rightOption = Line("بار بار، پرانی عادت تھی", "बार-बार, पुरानी आदत थी", "baar-baar, aadat thi", "Many times — an old habit"),
                    foilOption = Line("صرف کل ایک بار", "सिर्फ़ कल एक बार", "sirf ek baar", "Only once, yesterday"),
                ),
                ContrastItem(
                    spoken = Line("کل ہم ندی پر گئے۔", "कल हम नदी पर गए।", "kal hum nadi par gaye.", "Yesterday we went to the river."),
                    prompt = Line("اس سے کیا پتا چلتا ہے؟", "इससे क्या पता चलता है?", "isse kya pata chalta hai?", "What does this tell you?"),
                    rightOption = Line("ایک بار کا واقعہ", "एक बार की घटना", "ek baar ka waqia", "A single completed trip"),
                    foilOption = Line("سالوں کی عادت", "सालों की आदत", "saalon ki aadat", "A habit over many years"),
                ),
                ContrastItem(
                    spoken = Line("کسی زمانے میں خط لکھتے تھے ہم لوگ۔", "किसी ज़माने में ख़त लिखते थे हम लोग।", "kisi zamaane mein khat likhte the hum log.", "In those days we used to write letters."),
                    prompt = Line("خط لکھنا کیسی بات تھی؟", "ख़त लिखना कैसी बात थी?", "khat likhna kaisi baat thi?", "How is letter-writing framed here?"),
                    rightOption = Line("اس وقت کا معمول تھا", "उस समय का रोज़मर्रा का तरीक़ा था", "maamool tha", "It was a regular habit back then"),
                    foilOption = Line("ابھی ایک خط بھیجا", "अभी एक ख़त भेजा", "abhi bheja", "Just sent one letter now"),
                ),
                ContrastItem(
                    spoken = Line("آج میں نے خط لکھا۔", "आज मैंने ख़त लिखा।", "aaj maine khat likha.", "Today I wrote a letter."),
                    prompt = Line("یہ ماضی کی عادت ہے یا آج کا کام؟", "यह पुरानी आदत है या आज का काम?", "aadat hai ya aaj ka kaam?", "Past habit or today's completed act?"),
                    rightOption = Line("آج کا ایک مکمل کام", "आज का एक पूरा काम", "aaj ka kaam", "One completed action today"),
                    foilOption = Line("بچپن کی عادت", "बचपन की आदत", "bachpan ki aadat", "A childhood habit"),
                ),
            ),
            matchHi = Regex("""(?:ते|ती)\s*(?:थे|थी)"""),
            matchUr = Regex("""(?:تے|تی)\s*(?:تھے|تھی)"""),
        ),
        GrammarFrame(
            id = "if",
            realRoute = "form:if",
            title = Line("اگر … تو (اصل اور خیال)", "अगर … तो (असली और ख़याली)", "agar … to", "Real condition vs. counterfactual"),
            why = Line(
                "«اگر آپ آئیں گے تو…» واقعی ہو سکتا ہے۔ «اگر مل جاتا تو اچھا ہوتا» وہ بات ہے جو نہیں ہوئی۔",
                "'अगर आप आएँगे तो…' सच में हो सकता है। 'अगर मिल जाता तो अच्छा होता' वह बात है जो नहीं हुई।",
                "'agar aayenge to' sach mein ho sakta hai; 'mil jaata to hota' nahin hua.",
                "'agar … future … to' is still possible; 'agar … -ta … to … -ta' imagines what didn't happen.",
            ),
            contrasts = listOf(
                ContrastItem(
                    spoken = Line("اگر مل جاتا تو زیادہ اچھا ہوتا۔", "अगर मिल जाता तो ज़्यादा अच्छा होता।", "agar mil jaata to zyaada achha hota.", "If I had got it, it would have been better."),
                    prompt = Line("کیا وہ چیز ملی؟", "क्या वह चीज़ मिली?", "kya woh cheez mili?", "Did they actually get it?"),
                    rightOption = Line("نہیں ملی (صرف خیال)", "नहीं मिली (सिर्फ़ ख़याल)", "nahin mili", "No — it didn't happen"),
                    foilOption = Line("ہاں، کل ضرور ملے گی", "हाँ, कल ज़रूर मिलेगी", "zaroor milegi", "Yes, they'll definitely get it tomorrow"),
                ),
                ContrastItem(
                    spoken = Line("اگر آرڈر کریں گے تو دس دن لگیں گے۔", "अगर ऑर्डर करेंगे तो दस दिन लगेंगे।", "agar order karenge to das din lagenge.", "If you order it, it will take ten days."),
                    prompt = Line("یہ کیسی شرط ہے؟", "यह कैसी शर्त है?", "yeh kaisi shart hai?", "What kind of condition is this?"),
                    rightOption = Line("آگے واقعی ہو سکتا ہے", "आगे सच में हो सकता है", "sach mein ho sakta hai", "A real possibility going forward"),
                    foilOption = Line("جو بات کبھی نہیں ہوئی", "जो बात कभी नहीं हुई", "kabhi nahin hui", "A regret about the past"),
                ),
                ContrastItem(
                    spoken = Line("وقت ہوتا تو ہم بھی چلتے۔", "वक़्त होता तो हम भी चलते।", "waqt hota to hum bhi chalte.", "If we had time, we would come too."),
                    prompt = Line("ان کے پاس وقت ہے کیا؟", "उनके पास वक़्त है क्या?", "unke paas waqt hai kya?", "Do they have time right now?"),
                    rightOption = Line("نہیں، ابھی وقت نہیں ہے", "नहीं, अभी वक़्त नहीं है", "waqt nahin hai", "No — they don't have time"),
                    foilOption = Line("ہاں، ابھی تیار ہو رہے ہیں", "हाँ, अभी तैयार हो रहे हैं", "taiyaar hain", "Yes, they're getting ready now"),
                ),
                ContrastItem(
                    spoken = Line("بارش ہوگی تو گھر پر رہیں گے۔", "बारिश होगी तो घर पर रहेंगे।", "baarish hogi to ghar par rahenge.", "If it rains, we'll stay home."),
                    prompt = Line("یہ کب کی بات ہے؟", "यह कब की बात है?", "yeh kab ki baat hai?", "When is this about?"),
                    rightOption = Line("آنے والا ممکنہ حال", "आने वाला समय", "aane waala samay", "A real upcoming possibility"),
                    foilOption = Line("گزری ہوئی حسرت", "गुज़रा हुआ अफ़सोस", "guzra afsos", "A missed past chance"),
                ),
            ),
            matchHi = Regex("""(?:^|\s)अगर(?:\s|$)"""),
            matchUr = Regex("""(?:^|\s)اگر(?:\s|$)"""),
        ),
        GrammarFrame(
            id = "you",
            realRoute = "keep:you",
            title = Line("آپ، تم اور تو", "आप, तुम और तू", "aap, tum aur too", "Politeness tiers: aap / tum / too"),
            why = Line(
                "بڑوں اور اجنبیوں سے «آپ (-ایے / ہیں)»، دوستوں سے «تم (-او / ہو)»، اور «تو» صرف بہت قریب، دعا یا گانے میں۔",
                "बड़ों और नए लोगों से 'आप (-इए / हैं)', दोस्तों से 'तुम (-ओ / हो)', और 'तू' सिर्फ़ बहुत क़रीब, दुआ या गाने में।",
                "badon se 'aap (-iye)', doston se 'tum (-o)'.",
                "Match verb endings to your closeness: 'aap' (-iye) for elders/strangers, 'tum' (-o) for peers/friends.",
            ),
            contrasts = listOf(
                ContrastItem(
                    spoken = Line("جی، تشریف رکھیے، چائے پیجیے۔", "जी, तशरीफ़ रखिए, चाय पीजिए।", "ji, tashreef rakhiye, chaay peejiye.", "Please have a seat and take some tea."),
                    prompt = Line("یہ کس سے کہا جا رہا ہوگا؟", "यह किससे कहा जा रहा होगा?", "yeh kisse kaha ja raha hoga?", "Who is this most likely said to?"),
                    rightOption = Line("بڑے مہمان یا نئے شخص سے", "बड़े मेहमान या नए व्यक्ति से", "bade mehmaan se", "An elder guest or new acquaintance"),
                    foilOption = Line("بہت چھوٹے بچے یا جگری دوست سے", "बहुत छोटे बच्चे से", "chhote bachche se", "A tiny child or rowdy peer"),
                ),
                ContrastItem(
                    spoken = Line("ارے، اندر آؤ اور بیٹھو!", "अरे, अंदर आओ और बैठो!", "are, andar aao aur baitho!", "Hey, come inside and sit down!"),
                    prompt = Line("اس لہجے میں کیا ہے؟", "इस लहजे में क्या है?", "is lahje mein kya hai?", "What relationship does this signal?"),
                    rightOption = Line("دوستی اور برابری (تم)", "दोस्ती और बराबरी (तुम)", "dosti (tum)", "Warm peer / close friend (tum)"),
                    foilOption = Line("رسمی دفتر کی بات (آپ)", "दफ़्तर की औपचारिक बात (आप)", "rasmi baat", "Formal office respect (aap)"),
                ),
                ContrastItem(
                    spoken = Line("کل آپ کتنے بجے آ سکتی ہیں؟", "कल आप कितने बजे आ सकती हैं?", "kal aap kitne baje aa sakti hain?", "What time can you come tomorrow?"),
                    prompt = Line("مخاطب کون ہے؟", "किससे बात हो रही है?", "kisse baat ho rahi hai?", "Who is being addressed?"),
                    rightOption = Line("ایک خاتون جن سے احترام ہے", "एक महिला जिनसे सम्मान से बात हो", "mahila se sammaan", "A woman addressed respectfully"),
                    foilOption = Line("کوئی چھوٹا لڑکا", "कोई छोटा लड़का", "chhota ladka", "A young boy"),
                ),
                ContrastItem(
                    spoken = Line("تم کل شام کہاں تھے؟", "तुम कल शाम कहाँ थे?", "tum kal shaam kahaan the?", "Where were you yesterday evening?"),
                    prompt = Line("«تم» کس کے لیے درست ہے؟", "‘तुम’ किसके लिए ठीक है?", "tum kiske liye theek hai?", "When is 'tum' natural here?"),
                    rightOption = Line("ہم عمر دوست یا بھائی بہن", "हमउम्र दोस्त या भाई-बहन", "dost ya bhai", "A friend your age or sibling"),
                    foilOption = Line("دفتر کے بڑے افسر", "दफ़्तर के बड़े अफ़सर", "bade afsar", "A senior stranger at an office"),
                ),
            ),
            matchHi = Regex("""(?:^|\s)(?:तुम|तू|आप)(?:\s|$)"""),
            matchUr = Regex("""(?:^|\s)(?:تم|تو|آپ)(?:\s|$)"""),
        ),
        GrammarFrame(
            id = "hum",
            realRoute = "form:hum",
            title = Line("لکھنوی اور مشرقی «ہم»", "लखनवी और पूर्वी 'हम'", "Lakhnavi aur poorvi 'hum'", "Singular 'hum' vs. plural 'hum'"),
            why = Line(
                "لکھنؤ، پوربی یوپی اور بہار میں بہت لوگ ایک شخص کے لیے بھی «ہم / ہم کو» بولتے ہیں۔ سیاق سے پتا چلتا ہے کہ بات ایک کی ہے یا سب کی۔",
                "लखनऊ, पूर्वी यूपी और बिहार में बहुत लोग अकेले अपने लिए भी 'हम / हमको' बोलते हैं। बात से पता चलता है कि एक की बात है या सबकी।",
                "Lucknow aur Bihar mein log akele apne liye bhi 'hum' bolte hain.",
                "In Lucknow, Eastern UP, and Bihar, 'hum' often means 'I' — context tells whether it's singular or a group.",
            ),
            contrasts = listOf(
                ContrastItem(
                    spoken = Line("اچھا، ہم ابھی آتے ہیں، ذرا چائے رکھیے۔", "अच्छा, हम अभी आते हैं, ज़रा चाय रखिए।", "achha, hum abhi aate hain, zara chaay rakhiye.", "All right, I'm coming right now — put the tea on."),
                    prompt = Line("گھر سے نکلنے پر کتنے لوگ آ رہے ہوں گے؟", "कितने लोग आ रहे होंगे?", "kitne log aa rahe honge?", "In Lucknow speech, who is probably speaking?"),
                    rightOption = Line("اکثر ایک ہی شخص (میں کا شائستہ انداز)", "अक्सर एक ही व्यक्ति (लखनवी अंदाज़)", "ek hi vyakti", "Often just one person (warm singular 'hum')"),
                    foilOption = Line("لازماً دس لوگوں کی ٹولی", "ज़्यादा भीड़ ही होगी", "das log", "Guaranteed a group of ten"),
                ),
                ContrastItem(
                    spoken = Line("ہم سب مل کر کل سفر پر جا رہے ہیں۔", "हम सब मिलकर कल सफ़र पर जा रहे हैं।", "hum sab milkar kal safar par ja rahe hain.", "We're all going on a trip together tomorrow."),
                    prompt = Line("یہاں «ہم» کا کیا مطلب ہے؟", "यहाँ 'हम' का क्या मतलब है?", "yahaan 'hum' ka kya matlab hai?", "What does 'hum' mean here?"),
                    rightOption = Line("سب لوگ (جمع)", "सब लोग (बहुवचन)", "sab log", "Everyone together (true plural)"),
                    foilOption = Line("صرف ایک اکیلا آدمی", "सिर्फ़ एक अकेला आदमी", "ek aadmi", "Only one person alone"),
                ),
                ContrastItem(
                    spoken = Line("ہم کو رنگ بھرنے میں دقت ہوتی تھی۔", "हमको रंग भरने में दिक़्क़त होती थी।", "humko rang bharne mein diqqat hoti thi.", "I used to have trouble colouring in."),
                    prompt = Line("دہلی میں اس کی جگہ کیا سننے کو ملے گا؟", "दिल्ली में इसकी जगह क्या सुनेंगे?", "Dilli mein kya sunenge?", "How is this commonly said in Delhi?"),
                    rightOption = Line("مجھے (ایک ہی شخص کی بات)", "मुझे (एक ही व्यक्ति)", "mujhe", "'mujhe' — same singular meaning"),
                    foilOption = Line("ان کو (کسی اور کی بات)", "उनको (किसी और की)", "unko", "'unko' — talking about strangers"),
                ),
                ContrastItem(
                    spoken = Line("چاچا، اب ہم گھر چلتے ہیں، رات ہو گئی۔", "चचा, अब हम घर चलते हैं, रात हो गई।", "chacha, ab hum ghar chalte hain, raat ho gayi.", "Uncle, I'm heading home now, it's getting late."),
                    prompt = Line("یہاں «ہم» کیوں کہا؟", "यहाँ 'हम' क्यों कहा?", "yahaan 'hum' kyon kaha?", "Why did the speaker use 'hum'?"),
                    rightOption = Line("نرم مقامی عادت (اکثر ایک شخص کے لیے)", "नरम बोलचाल की आदत", "narm aadat", "Polite regional habit for 'I'"),
                    foilOption = Line("دکان پر قبضہ جمانے کے لیے", "घमंड दिखाने के लिए", "ghamand", "To act arrogant"),
                ),
            ),
            matchHi = Regex("""(?:^|\s)(?:हमको|हमने|हमें|हम)(?:\s|$)"""),
            matchUr = Regex("""(?:^|\s)(?:ہم\s*کو|ہم\s*نے|ہمیں|ہم)(?:\s|$)"""),
        ),
    )

    fun of(id: String): GrammarFrame? = ALL.find { it.id == id }

    fun detect(lines: List<Line>): List<GrammarFrame> = ALL.filter { f -> lines.any(f::matches) }
}
