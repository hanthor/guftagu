package app.guftagu

/** What the helper reads about new words. They may know no English. */
object NewWordSay {
    val MARK = Line("کوئی نیا لفظ آئے تو تصویر میں اسی جگہ چھو دیجیے۔", "कोई नया शब्द आए तो तस्वीर में उसी जगह छू दीजिए।", "koi naya lafz aae to tasveer mein usi jagah chhoo deejiye.", "When a new word comes up, tap that place in the picture.")
    val ADD = Line("نیا لفظ", "नया शब्द", "naya lafz", "New word")
    val TITLE = Line("آج کے نئے لفظ", "आज के नए शब्द", "aaj ke nae lafz", "Today's new words")
    val SAY = Line("یہ نیا لفظ بولیے، پھر ایک ایسا جملہ جس سے اس کا مطلب سمجھ آ جائے، اور پھر وہی لفظ ایک بار اور۔", "यह नया शब्द बोलिए, फिर एक ऐसा वाक्य जिससे उसका मतलब समझ आ जाए, और फिर वही शब्द एक बार और।",
        "yeh naya lafz boliye, phir ek aisa jumla jis se us ka matlab samajh aa jaae, aur phir vahi lafz ek baar aur.", "Say this new word, then a sentence that shows what it means, and then the word once more.")
    val RECORD = Line("ریکارڈ کیجیے", "रिकॉर्ड कीजिए", "record keejiye", "Record")
    val AGAIN = Line("پھر سے ریکارڈ کیجیے", "फिर से रिकॉर्ड कीजिए", "phir se record keejiye", "Record again")
    val STOP = Line("ریکارڈنگ روکیے", "रिकॉर्डिंग रोकिए", "recording rokiye", "Stop recording")
    val DONE = Line("سب لفظ ریکارڈ ہو گئے۔ شکریہ!", "सब शब्द रिकॉर्ड हो गए। धन्यवाद!", "sab lafz record ho gae. shukriya!", "All the words are recorded. Thank you!")
    val TROUBLE = Line("ریکارڈنگ نہیں ہو سکی۔ پھر سے کوشش کیجیے۔", "रिकॉर्डिंग नहीं हो सकी। फिर से कोशिश कीजिए।", "recording nahin ho saki. phir se koshish keejiye.", "It couldn't be recorded. Please try again.")
}

/** What the helper reads about telling the finished story. They may know no English. */
object RetoldSay {
    val NAME = Line("تصویروں کی کہانی", "तस्वीरों की कहानी", "tasveeron ki kahaani", "The story of the pictures")
    val TITLE = Line("اب پوری کہانی آپ سنائیے، تین بار", "अब पूरी कहानी आप सुनाइए, तीन बार", "ab poori kahaani aap sunaaiye, teen baar", "Now you tell the whole story, three times")
    val PAST = Line("ایسے سنائیے جیسے یہ سب ہو چکا ہے: «وہ گیا، اس نے دیکھا…»", "ऐसे सुनाइए जैसे यह सब हो चुका है: “वह गया, उसने देखा…”", "aise sunaaiye jaise yeh sab ho chuka hai: \"vo gaya, us ne dekha…\"", "Tell it as something that has already happened: \"He went, he saw…\"")
    val HOW = mapOf(
        Way.DETAIL to Line("پہلی بار: ایک ایک تصویر پر رکیے اور وہ سب کچھ بتائیے جس پر آپ دونوں نے بات کی تھی۔", "पहली बार: एक-एक तस्वीर पर रुकिए और वह सब कुछ बताइए जिस पर आप दोनों ने बात की थी।", "pehli baar: ek ek tasveer par rukiye aur vo sab kuchh bataaiye jis par aap donon ne baat ki thi.", "The first time: stop at each picture, and tell everything the two of you talked about."),
        Way.FLOW to Line("دوسری بار: تصویریں دیکھتے ہوئے پوری کہانی بغیر رکے سنائیے، جیسے کسی دوست کو سناتے ہیں۔", "दूसरी बार: तस्वीरें देखते हुए पूरी कहानी बिना रुके सुनाइए, जैसे किसी दोस्त को सुनाते हैं।", "doosri baar: tasveeren dekhte hue poori kahaani baghair ruke sunaaiye, jaise kisi dost ko sunaate hain.", "The second time: look at the pictures and tell the whole story without stopping, as you would to a friend."),
        Way.MEMORY to Line("تیسری بار: تصویریں دیکھے بغیر سنائیے، جیسی کہانی یاد ہو۔ کچھ رہ جائے تو کوئی بات نہیں۔", "तीसरी बार: तस्वीरें देखे बिना सुनाइए, जैसी कहानी याद हो। कुछ रह जाए तो कोई बात नहीं।", "teesri baar: tasveeren dekhe baghair sunaaiye, jaisi kahaani yaad ho. kuchh reh jaae to koi baat nahin.", "The third time: tell it without the pictures, as you remember it. It doesn't matter if you leave something out."))
    val NEXT = Line("اگلی تصویر", "अगली तस्वीर", "agli tasveer", "Next picture")
    val HELD = Line("ریکارڈنگ رکی ہوئی ہے۔ اس تصویر میں کیا کیا ہوا تھا، پہلے مل کر یاد کیجیے۔", "रिकॉर्डिंग रुकी हुई है। इस तस्वीर में क्या-क्या हुआ था, पहले मिलकर याद कीजिए।", "recording ruki hui hai. is tasveer mein kya kya hua tha, pehle mil kar yaad keejiye.", "The recording is on hold. First remember together what happened in this picture.")
    val GO_ON = Line("آگے ریکارڈ کیجیے", "आगे रिकॉर्ड कीजिए", "aage record keejiye", "Carry on recording")
    val END = Line("کہانی پوری ہوئی", "कहानी पूरी हुई", "kahaani poori hui", "The story is finished")
    val HUSH = Line("بند کیجیے", "बंद कीजिए", "band keejiye", "Stop")
    val DONE = Line("تینوں بار کی کہانی ریکارڈ ہو گئی۔ شکریہ! اب ان کی باری ہے: ان سے کہانی سنیے، اور غلطیاں مت گنیے۔", "तीनों बार की कहानी रिकॉर्ड हो गई। धन्यवाद! अब उनकी बारी है: उनसे कहानी सुनिए, और ग़लतियाँ मत गिनिए।", "teenon baar ki kahaani record ho gai. shukriya! ab un ki baari hai: un se kahaani suniye, aur ghaltiyaan mat giniye.", "All three tellings are recorded. Thank you! Now it's their turn: listen to their story, and don't count the mistakes.")
}

/** What the learner's side calls a helper's telling of a picture story. */
const val RETOLD = "A picture story, told in the past"

/** What the helper reads in any session with pictures. */
object SittingSay {
    /** What the helper should know, one thing at a time: when a kind of step first comes up. */
    val TIPS = mapOf(
        Doing.MEET to Line("وہ یہ لفظ پہلی بار سن رہے ہیں۔ آرام سے، مسکرا کر۔", "वे यह शब्द पहली बार सुन रहे हैं। आराम से, मुस्कुराकर।", "vo yeh lafz pehli baar sun rahe hain. aaraam se, muskura kar.", "They are hearing this word for the first time. Take it easy, with a smile."),
        Doing.POINT to Line("عام رفتار سے بولیے، ایک ایک لفظ توڑ کر نہیں۔ ترجمہ مت کیجیے۔", "आम रफ़्तार से बोलिए, एक-एक शब्द तोड़कर नहीं। अनुवाद मत कीजिए।", "aam raftaar se boliye, ek ek lafz tor kar nahin. tarjuma mat keejiye.", "Speak at a normal speed, not word by word. Don't translate."),
        Doing.DO to Line("انھیں سوچنے کا وقت دیجیے۔ غلطی ہو تو بس دوبارہ کہیے۔", "उन्हें सोचने का समय दीजिए। ग़लती हो तो बस दोबारा कहिए।", "unhen sochne ka waqt deejiye. ghalti ho to bas dobaara kahiye.", "Give them time to think. If they get it wrong, just say it again."),
        Doing.NAME to Line("غلط بولیں تو ٹوکیے مت، بس صحیح لفظ خود بول دیجیے۔ تین بار کافی ہے۔", "ग़लत बोलें तो टोकिए मत, बस सही शब्द ख़ुद बोल दीजिए। तीन बार काफ़ी है।", "ghalat bolen to tokiye mat, bas sahi lafz khud bol deejiye. teen baar kaafi hai.", "If they say it wrong, don't stop them. Just say the right word yourself. Three tries are enough."),
        Doing.TALK to Line("زیادہ سنیے، کم بولیے۔ وہ اٹکیں تو ایک لفظ دے دیجیے۔", "ज़्यादा सुनिए, कम बोलिए। वे अटकें तो एक शब्द दे दीजिए।", "zyaada suniye, kam boliye. vo atken to ek lafz de deejiye.", "Listen more than you speak. If they get stuck, give them one word."),
        Doing.SEE to Line("یہ کہانی آپ دونوں کی ہے، جیسی چاہیں بنائیے۔ کوئی ایک صحیح جواب نہیں۔", "यह कहानी आप दोनों की है, जैसी चाहें बनाइए। कोई एक सही जवाब नहीं।", "yeh kahaani aap donon ki hai, jaisi chaahen banaaiye. koi ek sahi jawaab nahin.", "This story belongs to you both: make of it what you like. There is no one right answer."),
        Doing.TELL to Line("بیچ میں ٹوکیے مت۔ وہ اٹکیں تو ایک لفظ دے دیجیے۔", "बीच में टोकिए मत। वे अटकें तो एक शब्द दे दीजिए।", "beech mein tokiye mat. vo atken to ek lafz de deejiye.", "Don't stop them on the way. If they get stuck, give them one word."),
        Doing.RECALL to Line("پہلے انھیں خود کوشش کرنے دیجیے، پھر اپنا جملہ بتائیے۔", "पहले उन्हें ख़ुद कोशिश करने दीजिए, फिर अपना वाक्य बताइए।", "pehle unhen khud koshish karne deejiye, phir apna jumla bataaiye.", "Let them try first, and then tell them how you would say it."))
    val TOLD = Line("شکریہ! یہ کہانی آپ دونوں نے بنائی۔ دو چار دن بعد ان سے پھر سنیے گا۔", "धन्यवाद! यह कहानी आप दोनों ने बनाई। दो-चार दिन बाद उनसे फिर सुनिएगा।", "shukriya! yeh kahaani aap donon ne banaai. do chaar din baad un se phir suniyega.", "Thank you! You two made this story. Ask them for it again in a few days.")
    val RECAP = Line(
        "آخر میں ایک منٹ کا خلاصہ ریکارڈ کر دیجیے — آج کے لفظ یا کہانی عام بول چال میں سنا دیجیے۔",
        "अंत में एक मिनट का सारांश रिकॉर्ड कर दीजिए — आज के शब्द या कहानी आम बोलचाल में सुना दीजिए।",
        "aakhir mein ek minute ka khulaasa record kar deejiye — aaj ke lafz ya kahaani aam bolchaal mein suna deejiye.",
        "At the end, record a one-minute recap — tell today's words or story in everyday speech.",
    )
}
