package app.guftagu

/** What the helper should know, one thing at a time: when a kind of step first comes up. */
val TIPS = mapOf(
    Doing.MEET to Line("وہ یہ لفظ پہلی بار سن رہے ہیں۔ آرام سے، مسکرا کر۔", "वे यह शब्द पहली बार सुन रहे हैं। आराम से, मुस्कुराकर।", "vo yeh lafz pehli baar sun rahe hain. aaraam se, muskura kar.", "They are hearing this word for the first time. Take it easy, with a smile."),
    Doing.POINT to Line("عام رفتار سے بولیے، ایک ایک لفظ توڑ کر نہیں۔ ترجمہ مت کیجیے۔", "आम रफ़्तार से बोलिए, एक-एक शब्द तोड़कर नहीं। अनुवाद मत कीजिए।", "aam raftaar se boliye, ek ek lafz tor kar nahin. tarjuma mat keejiye.", "Speak at a normal speed, not word by word. Don't translate."),
    Doing.DO to Line("انھیں سوچنے کا وقت دیجیے۔ غلطی ہو تو بس دوبارہ کہیے۔", "उन्हें सोचने का समय दीजिए। ग़लती हो तो बस दोबारा कहिए।", "unhen sochne ka waqt deejiye. ghalti ho to bas dobaara kahiye.", "Give them time to think. If they get it wrong, just say it again."),
    Doing.NAME to Line("غلط بولیں تو ٹوکیے مت، بس صحیح لفظ خود بول دیجیے۔", "ग़लत बोलें तो टोकिए मत, बस सही शब्द ख़ुद बोल दीजिए।", "ghalat bolen to tokiye mat, bas sahi lafz khud bol deejiye.", "If they say it wrong, don't stop them. Just say the right word yourself."),
    Doing.TALK to Line("زیادہ سنیے، کم بولیے۔ وہ اٹکیں تو ایک لفظ دے دیجیے۔", "ज़्यादा सुनिए, कम बोलिए। वे अटकें तो एक शब्द दे दीजिए।", "zyaada suniye, kam boliye. vo atken to ek lafz de deejiye.", "Listen more than you speak. If they get stuck, give them one word."),
    Doing.SEE to Line("یہ کہانی آپ دونوں کی ہے، جیسی چاہیں بنائیے۔ کوئی ایک صحیح جواب نہیں۔", "यह कहानी आप दोनों की है, जैसी चाहें बनाइए। कोई एक सही जवाब नहीं।", "yeh kahaani aap donon ki hai, jaisi chaahen banaaiye. koi ek sahi jawaab nahin.", "This story belongs to you both: make of it what you like. There is no one right answer."),
    Doing.TELL to Line("بیچ میں ٹوکیے مت۔ وہ اٹکیں تو ایک لفظ دے دیجیے۔", "बीच में टोकिए मत। वे अटकें तो एक शब्द दे दीजिए।", "beech mein tokiye mat. vo atken to ek lafz de deejiye.", "Don't stop them on the way. If they get stuck, give them one word."),
    Doing.RECALL to Line("پہلے انھیں خود کوشش کرنے دیجیے، پھر اپنا جملہ بتائیے۔", "पहले उन्हें ख़ुद कोशिश करने दीजिए, फिर अपना वाक्य बताइए।", "pehle unhen khud koshish karne deejiye, phir apna jumla bataaiye.", "Let them try first, and then tell them how you would say it."))

/** All else the helper sees. They may know no English, so none of it goes through [tr]. */
object Say {
    val HELLO = Line("السلام علیکم، نمستے! آپ کے ساتھ بیٹھے ہوئے شخص آپ کی زبان سیکھ رہے ہیں۔ آپ کو پڑھانا نہیں ہے، بس باتیں کرنی ہیں۔ ہر بار اوپر لکھا ہوگا کہ کیا کہنا ہے۔",
        "नमस्ते, अस्सलाम अलैकुम! आपके साथ बैठे हुए व्यक्ति आपकी भाषा सीख रहे हैं। आपको पढ़ाना नहीं है, बस बातें करनी हैं। हर बार ऊपर लिखा होगा कि क्या कहना है।",
        "namaste, assalaam alaikum! aap ke saath baithe hue shakhs aap ki zabaan seekh rahe hain. aap ko parhaana nahin hai, bas baaten karni hain. har baar oopar likha hoga ke kya kehna hai.",
        "Hello! The person beside you is learning your language. You don't have to teach, only talk. Each time, the top will say what to say.")
    val HEAR = Line("پڑھنا نہ چاہیں تو اسپیکر دبا کر سن لیجیے:", "पढ़ना न चाहें तो स्पीकर दबाकर सुन लीजिए:", "parhna na chaahen to speaker daba kar sun leejiye:", "If you'd rather not read, tap the speaker and listen:")
    val HELPER = Line("آپ، جو زبان جانتے ہیں", "आप, जो भाषा जानते हैं", "aap, jo zabaan jaante hain", "You, who know the language")
    val TAP = Line("آپ دبائیے: کیا وہ سمجھ گئے؟", "आप दबाइए: क्या वे समझ गए?", "aap dabaaiye: kya vo samajh gaye?", "You tap: did they understand?")
    val YES = Line("ہاں، آ گیا", "हाँ, आ गया", "haan, aa gaya", "Yes, got it"); val NO = Line("ابھی نہیں", "अभी नहीं", "abhi nahin", "Not yet"); val NEXT = Line("آگے", "आगे", "aage", "Next")
    val LISTEN = Line("سنیے", "सुनिए", "suniye", "Listen")
    val THANKS = Line("شکریہ! آپ کے ساتھ دس منٹ بات کرنا کسی کتاب سے بہتر ہے۔ جو لفظ ابھی نہیں آئے، وہ نیچے لکھے ہیں۔ انھیں باتوں باتوں میں پھر کہیے گا۔", "धन्यवाद! आपके साथ दस मिनट बात करना किसी किताब से बेहतर है। जो शब्द अभी नहीं आए, वे नीचे लिखे हैं। उन्हें बातों-बातों में फिर कहिएगा।",
        "shukriya! aap ke saath das minute baat karna kisi kitaab se behtar hai. jo lafz abhi nahin aae, vo neeche likhe hain. unhen baaton baaton mein phir kahiyega.", "Thank you! Ten minutes of talk with you is better than any book. The words that didn't stick are below. Use them again as you chat.")
    val TOLD = Line("شکریہ! یہ کہانی آپ دونوں نے بنائی۔ دو چار دن بعد ان سے پھر سنیے گا۔", "धन्यवाद! यह कहानी आप दोनों ने बनाई। दो-चार दिन बाद उनसे फिर सुनिएगा।", "shukriya! yeh kahaani aap donon ne banaai. do chaar din baad un se phir suniyega.", "Thank you! You two made this story. Ask them for it again in a few days.")
    val RECAP = Line(
        "آخر میں ایک منٹ کا خلاصہ ریکارڈ کر دیجیے — آج کے لفظ یا کہانی عام بول چال میں سنا دیجیے۔",
        "अंत में एक मिनट का सारांश रिकॉर्ड कर दीजिए — आज के शब्द या कहानी आम बोलचाल में सुना दीजिए।",
        "aakhir mein ek minute ka khulaasa record kar deejiye — aaj ke lafz ya kahaani aam bolchaal mein suna deejiye.",
        "At the end, record a one-minute recap — tell today's words or story in everyday speech.",
    )
}
