package app.guftagu

/** Three stories from the learner's own life, told again every three months. The first telling beside the latest shows how far they've come, without a score. */
object Life {
    const val REST = 90L
    val STORIES = listOf(
        Prompt("life-child", Line("بچپن کا کوئی قصہ سنائیے جو آپ کو اب تک یاد ہو۔", "बचपन का कोई क़िस्सा सुनाइए जो आपको अब तक याद हो।", "bachpan ka koi qissa sunaaiye jo aapko ab tak yaad ho.", "Tell a story from your childhood that you still remember."), emptySet()),
        Prompt("life-journey", Line("کسی ایسے سفر کا حال سنائیے جو آج بھی یاد آتا ہو۔", "किसी ऐसे सफ़र का हाल सुनाइए जो आज भी याद आता हो।", "kisi aise safar ka haal sunaaiye jo aaj bhi yaad aata ho.", "Tell about a journey you still think of."), emptySet()),
        Prompt("life-person", Line("کسی ایسے انسان کے بارے میں بتائیے جس نے آپ کی زندگی بدل دی۔", "किसी ऐसे इंसान के बारे में बताइए जिसने आपकी ज़िंदगी बदल दी।", "kisi aise insaan ke baare mein bataaiye jisne aapki zindagi badal di.", "Tell about someone who changed your life."), emptySet()))
    fun holds(t: Telling) = STORIES.any { it.id == t.round }

    /** The latest telling of [p], if any. */
    fun last(all: Collection<Telling>, p: Prompt): Telling? = all.filter { it.round == p.id }.maxByOrNull { it.id }
    /** Days until [p] is worth telling again: 0 when it is, or when it hasn't been told. */
    fun wait(all: Collection<Telling>, p: Prompt, today: Long): Long = last(all, p)?.let { (it.day + REST - today).coerceIn(0, REST) } ?: 0
    /** One to tell again today, the longest untold first. One never told is left for the learner to begin. */
    fun due(all: Collection<Telling>, today: Long): Prompt? = STORIES.filter { last(all, it) != null && wait(all, it, today) == 0L }.minByOrNull { last(all, it)!!.day }
}

/** A talk the learner had with a real person, as they noted it afterwards. [ask] is the id of the question that opened it, [fresh] what was new to them, and [next] what to ask another time. */
data class Talk(val id: Int, val day: Long, val ask: String, val fresh: String = "", val next: String = "")

/** Questions that open up somebody's life. After one of them, the learner asks only about what the other person mentions. */
object Asking {
    val OPENERS = listOf(
        "life" to Line("اپنی زندگی کی کہانی سنائیے۔ جہاں سے جی چاہے شروع کیجیے۔", "अपनी ज़िंदगी की कहानी सुनाइए। जहाँ से जी चाहे शुरू कीजिए।", "apni zindagi ki kahaani sunaaiye. jahaan se ji chaahe shuru keejiye.", "Tell me the story of your life. Start wherever you like."),
        "day" to Line("آپ کا ایک عام دن کیسے گزرتا ہے؟ صبح سے بتائیے۔", "आपका एक आम दिन कैसे गुज़रता है? सुबह से बताइए।", "aapka ek aam din kaise guzarta hai? subah se bataaiye.", "How does an ordinary day of yours go? Start from the morning."),
        "street" to Line("بچپن میں آپ کا محلہ کیسا تھا؟", "बचपन में आपका मोहल्ला कैसा था?", "bachpan mein aapka mohalla kaisa tha?", "What was your neighbourhood like in your childhood?"),
        "weddings" to Line("آپ کے خاندان میں شادیاں کیسے ہوتی ہیں؟", "आपके ख़ानदान में शादियाँ कैसे होती हैं?", "aapke khaandaan mein shaadiyaan kaise hoti hain?", "How are weddings done in your family?"),
        "food" to Line("آپ کے گھر میں سب سے اچھی چیز کیا بنتی ہے؟ کیسے بنتی ہے؟", "आपके घर में सबसे अच्छी चीज़ क्या बनती है? कैसे बनती है?", "aapke ghar mein sabse achhi cheez kya banti hai? kaise banti hai?", "What's the best thing made in your home? How is it made?"),
        "work" to Line("آپ نے یہ کام کیسے شروع کیا؟", "आपने यह काम कैसे शुरू किया?", "aapne yeh kaam kaise shuru kiya?", "How did you start doing this work?"),
        "festival" to Line("پچھلا تیوہار آپ کے یہاں کیسے منایا گیا؟", "पिछला त्योहार आपके यहाँ कैसे मनाया गया?", "pichhla tyohaar aapke yahaan kaise manaaya gaya?", "How was the last festival celebrated at your place?"),
        "change" to Line("آپ کے شہر میں سب سے زیادہ کیا بدل گیا ہے؟", "आपके शहर में सबसे ज़्यादा क्या बदल गया है?", "aapke shehr mein sabse zyaada kya badal gaya hai?", "What has changed most in your city?"))
    /** Ways to go on asking about whatever was just said. */
    val MORE = listOf(
        Line("پھر کیا ہوا؟", "फिर क्या हुआ?", "phir kya hua?", "Then what happened?"),
        Line("ذرا اور بتائیے۔", "ज़रा और बताइए।", "zara aur bataaiye.", "Tell me a little more."),
        Line("اس کا کیا مطلب ہوتا ہے؟", "उसका क्या मतलब होता है?", "uska kya matlab hota hai?", "What does that mean?"),
        Line("ایسا کیوں؟", "ऐसा क्यों?", "aisa kyon?", "Why is that?"))
    /** Asked before a recording is made. */
    val MAY_I = Line("کیا میں اسے ریکارڈ کر لوں، تاکہ پھر سے سن سکوں؟", "क्या मैं इसे रिकॉर्ड कर लूँ, ताकि फिर से सुन सकूँ?", "kya main ise record kar loon, taaki phir se sun sakoon?", "May I record this, so that I can listen to it again?")
    /** Sent with the question to someone who answers from another phone. */
    val SEND_ME = Line("اس کا جواب ریکارڈ کر کے مجھے بھیج دیجیے۔ جتنی لمبی بات کرنا چاہیں، کیجیے۔", "इसका जवाब रिकॉर्ड करके मुझे भेज दीजिए। जितनी लंबी बात करना चाहें, कीजिए।", "iska jawaab record karke mujhe bhej deejiye. jitni lambi baat karna chaahein, keejiye.", "Please record your answer and send it to me. Talk for as long as you like.")
    /** Small words that show you're listening, without taking the turn. */
    val HEARING = listOf(
        Line("جی۔", "जी।", "ji.", "Yes, go on."),
        Line("اچھا!", "अच्छा!", "achchha!", "Oh, I see!"),
        Line("پھر؟", "फिर?", "phir?", "And then?"),
        Line("واقعی؟", "वाक़ई?", "waaqai?", "Really?"),
        Line("ارے واہ!", "अरे वाह!", "are waah!", "How lovely!"),
        Line("میں سن {رہا/رہی} ہوں۔", "मैं सुन {रहा/रही} हूँ।", "main sun {raha/rahi} hoon.", "I'm listening."))
    /** For a place in the recording that wasn't clear. */
    val CLEARING = listOf(
        Line("یہاں آپ نے کیا کہا تھا؟", "यहाँ आपने क्या कहा था?", "yahaan aapne kya kaha tha?", "What did you say here?"),
        Line("یہ بات مجھے سمجھ نہیں آئی۔", "यह बात मुझे समझ नहीं आई।", "yeh baat mujhe samajh nahin aai.", "I didn't understand this."),
        Line("اس کا کیا مطلب ہے؟ کوئی مثال دیجیے۔", "इसका क्या मतलब है? कोई मिसाल दीजिए।", "iska kya matlab hai? koi misaal deejiye.", "What does this mean? Give me an example."),
        Line("اب بات سمجھ آ گئی۔", "अब बात समझ आ गई।", "ab baat samajh aa gai.", "Now I understand."))
    /** For something they mentioned in passing. */
    val MENTIONED = listOf(
        Line("آپ نے اس کا ذکر کیا تھا۔ اس کے بارے میں اور بتائیے۔", "आपने इसका ज़िक्र किया था। इसके बारे में और बताइए।", "aapne iska zikr kiya tha. iske baare mein aur bataaiye.", "You mentioned this. Tell me more about it."),
        Line("اس وقت وہاں اور کون تھا؟", "उस वक़्त वहाँ और कौन था?", "us waqt wahaan aur kaun tha?", "Who else was there then?"))
    /** For telling somebody their own story back. */
    val UNDERSTOOD = listOf(
        Line("میں بتاؤں کہ میں کیا {سمجھا/سمجھی}؟", "मैं बताऊँ कि मैं क्या {समझा/समझी}?", "main bataaoon ki main kya {samjha/samjhi}?", "Shall I tell you what I understood?"),
        Line("کیا میں نے ٹھیک سمجھا؟", "क्या मैंने ठीक समझा?", "kya maine theek samjha?", "Did I get it right?"),
        Line("کچھ رہ گیا ہو تو بتائیے۔", "कुछ रह गया हो तो बताइए।", "kuchh reh gaya ho to bataaiye.", "Tell me if I left something out."),
        Line("اپنی کہانی سنانے کا بہت شکریہ۔", "अपनी कहानी सुनाने का बहुत शुक्रिया।", "apni kahaani sunaane ka bahut shukriya.", "Thank you so much for telling me your story."))
}
