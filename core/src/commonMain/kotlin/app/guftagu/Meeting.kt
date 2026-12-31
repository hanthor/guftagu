package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.*

/** How near the learner lives to people who speak the language. */
enum class Living(val wire: String, val label: String) {
    AMONG("among", "Where most people speak the language"),
    NEAR("near", "Where some people speak the language"),
    FAR("far", "Where I know nobody who speaks it"),
}

/** Somebody the learner has met: [who] they are, as the learner will remember them, a [note] about them, and what to ask [next]. [day] is when they met. */
data class Met(val id: Int, val day: Long, val who: String, val note: String = "", val next: String = "")

/**
 * The people the learner has met beyond their helper, and how near speakers live. It is about other people, so like [SmallNotes] it isn't part of [Store], which goes into backups.
 * Each platform gives it a file of its own on the device, written through [persist].
 */
class People(initial: String? = null, private val persist: (String) -> Unit = {}) {
    /** The latest met first. */
    var all by mutableStateOf(emptyList<Met>()); private set
    /** Null until the learner has said. */
    var living by mutableStateOf<Living?>(null); private set

    init { initial?.let { runCatching { decode(it) }.getOrNull() }?.let { (l, m) -> living = l; all = m } }

    fun live(where: Living?) { living = where; persist(encode()) }
    /** Keeps [m] in place of what was noted about the same person, or as somebody new if its id is 0. Nobody is kept without a word on who they are. */
    fun keep(m: Met) {
        fun cut(s: String, most: Int) = s.trim().take(most)
        val whole = m.copy(id = if (m.id > 0) m.id else (all.maxOfOrNull { it.id } ?: 0) + 1, who = cut(m.who, Meeting.WHO), note = cut(m.note, Meeting.LETTERS), next = cut(m.next, Meeting.LETTERS))
        if (whole.who.isEmpty()) return
        all = (all.filter { it.id != whole.id } + whole).sortedWith(compareByDescending<Met> { it.day }.thenByDescending { it.id }); persist(encode())
    }
    fun forget(id: Int) { all = all.filter { it.id != id }; persist(encode()) }

    private fun encode() = buildJsonObject {
        living?.let { put("living", it.wire) }
        put("met", JsonArray(all.map { m -> buildJsonObject { put("id", m.id); put("day", m.day); put("who", m.who); put("note", m.note); put("next", m.next) } }))
    }.toString()
    private fun decode(json: String) = Json.parseToJsonElement(json).jsonObject.let { o ->
        Living.entries.find { it.wire == o["living"]?.jsonPrimitive?.content } to o["met"]?.jsonArray.orEmpty().map { e -> e.jsonObject.run {
            fun text(key: String) = get(key)?.jsonPrimitive?.content.orEmpty()
            Met(text("id").toInt(), text("day").toLong(), text("who"), text("note"), text("next"))
        } }
    }
}

/** One way to meet somebody. [todo] is what to do, and [say] something to say when it comes to it. It suits those who live in one of [where]. */
data class MeetingIdea(val id: String, val where: Set<Living>, val todo: Line, val say: Line)

/**
 * Ways to meet people beyond the helper, a few at a time, that suit where the learner lives.
 * Which have been tried is in [Store.begun], and which came up lately in [Store.passed]. That says nothing about anyone, so it goes along in a backup.
 */
object Meeting {
    /** The page with the ideas and the people met. */
    const val PAGE = "meeting"
    /** The page with one person, by id, or 0 for somebody new. */
    const val ONE = "met"
    /** How many ideas are shown at a time. */
    const val AT_ONCE = 3
    /** The longest a note and a name may be. */
    const val LETTERS = 500
    const val WHO = 80
    private const val TRIED = "meet:"

    fun tried(id: String, store: Store) = TRIED + id in store.begun
    fun attempt(id: String, store: Store) { store.begin(TRIED + id); store.pass(TRIED + id) }
    /** Leaves the idea [id], or the question of where they live if it's null, for another time. */
    fun later(id: String?, store: Store) = store.pass(TRIED + (id ?: "where"))

    /**
     * Every idea for someone who lives at [where], those that haven't come up yet first, and then the others, the one from longest ago leading.
     * Who has no helper is told how to look for one, and not what to ask of one.
     */
    fun suited(where: Living, store: Store): List<MeetingIdea> = IDEAS.filter { where in it.where && it.id != if (store.settings.alone) "friend" else "helper" }
        .sortedBy { maxOf(store.begun[TRIED + it.id] ?: Long.MIN_VALUE, store.passed[TRIED + it.id] ?: Long.MIN_VALUE) }

    /** The level from which Today keeps suggesting ways to find people. */
    const val FROM = 3
    /** How many days Today is quiet about it after an idea was tried or left. */
    const val REST = 7
    /** Whether it's time for Today to suggest meeting somebody: about once a week, for good. */
    fun due(store: Store) = store.settings.effectivePhase >= FROM && store.passed.none { (k, d) -> k.startsWith(TRIED) && store.day() - d < REST }
    /** Those of [all] on [turn], counted from 0: a few, then a few others, and round again. None comes twice in one turn. */
    fun <T> few(all: List<T>, turn: Int): List<T> = List(minOf(AT_ONCE, all.size)) { all[(turn * AT_ONCE + it) % all.size] }

    private val A = Living.AMONG; private val N = Living.NEAR; private val F = Living.FAR
    private fun idea(id: String, vararg where: Living, todo: Line, say: Line) = MeetingIdea(id, where.toSet(), todo, say)

    /** The easiest first. An id is never used again for another idea. */
    val IDEAS: List<MeetingIdea> = listOf(
        idea("helper", A, N, todo = Line("کسی بولنے والے سے پوچھیے کہ کیا وہ ہفتے میں آدھا گھنٹہ آپ کے ساتھ بیٹھ سکتے ہیں۔ کیا کرنا ہے، یہ ایپ دونوں کو بتاتی ہے۔", "किसी बोलनेवाले से पूछिए कि क्या वे हफ़्ते में आधा घंटा आपके साथ बैठ सकते हैं। क्या करना है, यह ऐप दोनों को बताता है।", "kisi bolne waale se poochhiye ke kya vo hafte mein aadha ghanta aap ke saath baith sakte hain. kya karna hai, yeh app donon ko bataati hai.", "Ask someone who speaks it to sit with you for half an hour a week. The app tells you both what to do."),
            say = Line("کیا آپ ہفتے میں آدھا گھنٹہ میرے ساتھ بیٹھ سکتے ہیں؟ آپ کو پڑھانا نہیں ہے، بس بات کرنی ہے۔", "क्या आप हफ़्ते में आधा घंटा मेरे साथ बैठ सकते हैं? आपको पढ़ाना नहीं है, बस बात करनी है।", "kya aap hafte mein aadha ghanta mere saath baith sakte hain? aap ko parhaana nahin hai, bas baat karni hai.", "Could you sit with me for half an hour a week? You don't have to teach, only talk.")),
        idea("regular", A, todo = Line("ہر روز ایک ہی وقت پر ایک ہی دکان یا چائے والے کے پاس جائیے۔ جانے پہچانے چہرے سے لوگ خود بات کرتے ہیں۔", "हर रोज़ एक ही समय पर एक ही दुकान या चायवाले के पास जाइए। जाने-पहचाने चेहरे से लोग ख़ुद बात करते हैं।", "har roz ek hi waqt par ek hi dukaan ya chaaywaale ke paas jaaiye. jaane pehchaane chehre se log khud baat karte hain.", "Go to the same shop or tea stall at the same time each day. People talk to a face they know."),
            say = Line("ایک چائے دیجیے۔ آج کام کیسا چل رہا ہے؟", "एक चाय दीजिए। आज काम कैसा चल रहा है?", "ek chaay deejiye. aaj kaam kaisa chal raha hai?", "One tea, please. How is business today?")),
        idea("neighbour", A, N, todo = Line("کوئی پڑوسی فرصت میں نظر آئے تو سلام کیجیے اور بتائیے کہ آپ زبان سیکھ رہے ہیں۔", "कोई पड़ोसी फ़ुर्सत में नज़र आए तो नमस्ते कीजिए और बताइए कि आप भाषा सीख रहे हैं।", "koi parosi fursat mein nazar aae to salaam keejiye aur bataaiye ke aap zabaan seekh rahe hain.", "When a neighbour seems to have a moment, say hello and tell them you're learning."),
            say = Line("میں یہیں پاس میں {رہتا/رہتی} ہوں اور آپ کی زبان سیکھ {رہا/رہی} ہوں۔", "मैं यहीं पास में {रहता/रहती} हूँ और आपकी भाषा सीख {रहा/रही} हूँ।", "main yahin paas mein {rehta/rehti} hoon aur aap ki zabaan seekh {raha/rahi} hoon.", "I live close by, and I'm learning your language.")),
        idea("oldfriend", N, F, todo = Line("جس پرانے دوست یا ساتھی کو یہ زبان آتی ہو، اسے ایک چھوٹا سا صوتی پیغام بھیجیے۔", "जिस पुराने दोस्त या साथी को यह भाषा आती हो, उसे एक छोटा सा वॉइस मैसेज भेजिए।", "jis puraane dost ya saathi ko yeh zabaan aati ho, use ek chhota sa voice message bhejiye.", "Send a short voice message to an old friend or colleague who speaks it."),
            say = Line("بہت دن ہو گئے! آپ کیسے ہیں؟", "बहुत दिन हो गए! आप कैसे हैं?", "bahut din ho gae! aap kaise hain?", "It's been so long! How are you?")),
        idea("friend", A, N, F, todo = Line("اپنے مددگار سے کہیے کہ کسی دوست کو بھی ملاقات میں یا فون پر ساتھ لائیں۔", "अपने मददगार से कहिए कि किसी दोस्त को भी मुलाक़ात में या फ़ोन पर साथ लाएँ।", "apne madadgaar se kahiye ke kisi dost ko bhi mulaaqaat mein ya fon par saath laaen.", "Ask your helper to bring a friend along, to a meeting or a call."),
            say = Line("کیا کبھی آپ کے کسی دوست سے بھی ملاقات ہو سکتی ہے؟", "क्या कभी आपके किसी दोस्त से भी मुलाक़ात हो सकती है?", "kya kabhi aap ke kisi dost se bhi mulaaqaat ho sakti hai?", "Could I meet one of your friends some time?")),
        idea("walk", A, todo = Line("ہر شام ایک ہی راستے پر ٹہلیے، اور جو لوگ باہر بیٹھے ہوں ان سے دو باتیں کیجیے۔", "हर शाम एक ही रास्ते पर टहलिए, और जो लोग बाहर बैठे हों उनसे दो बातें कीजिए।", "har shaam ek hi raaste par tahaliye, aur jo log baahar baithe hon un se do baaten keejiye.", "Walk the same way every evening, and stop for a word with people sitting outside."),
            say = Line("آپ روز یہاں بیٹھتے ہیں؟ میں بھی روز ادھر سے {گزرتا/گزرتی} ہوں۔", "आप रोज़ यहाँ बैठते हैं? मैं भी रोज़ इधर से {गुज़रता/गुज़रती} हूँ।", "aap roz yahaan baithte hain? main bhi roz idhar se {guzarta/guzarti} hoon.", "Do you sit here every day? I come past every day too.")),
        idea("grocer", N, todo = Line("ایسی دکان یا ہوٹل ڈھونڈیے جہاں یہ زبان بولی جاتی ہو، اور وہاں اس وقت جائیے جب بھیڑ نہ ہو۔", "ऐसी दुकान या होटल ढूँढिए जहाँ यह भाषा बोली जाती हो, और वहाँ उस समय जाइए जब भीड़ न हो।", "aisi dukaan ya hotal dhoondhiye jahaan yeh zabaan boli jaati ho, aur vahaan us waqt jaaiye jab bheer na ho.", "Find a grocer or a restaurant where it's spoken, and go when it's quiet."),
            say = Line("اسے گھر پر کیسے پکاتے ہیں؟", "इसे घर पर कैसे पकाते हैं?", "ise ghar par kaise pakaate hain?", "How do you cook this at home?")),
        idea("colleague", N, F, todo = Line("سوچیے کہ کام پر یا پڑھائی میں آپ کے ساتھ کون یہ زبان بولتا ہے۔ انھیں اسی زبان میں سلام کیجیے۔", "सोचिए कि काम पर या पढ़ाई में आपके साथ कौन यह भाषा बोलता है। उन्हें इसी भाषा में नमस्ते कीजिए।", "sochiye ke kaam par ya parhaai mein aap ke saath kaun yeh zabaan bolta hai. unhen isi zabaan mein salaam keejiye.", "Think of someone at work or in your studies who speaks it, and greet them in it."),
            say = Line("کیا آج ہم آپ کی زبان میں بات کریں؟", "क्या आज हम आपकी भाषा में बात करें?", "kya aaj ham aap ki zabaan mein baat karen?", "Shall we talk in your language today?")),
        idea("swap", F, todo = Line("انٹرنیٹ پر کوئی ایسا ساتھی ڈھونڈیے جو آپ کی زبان سیکھنا چاہتا ہو، اور ہر کال آدھی آدھی بانٹ لیجیے۔", "इंटरनेट पर कोई ऐसा साथी ढूँढिए जो आपकी भाषा सीखना चाहता हो, और हर कॉल आधी-आधी बाँट लीजिए।", "internet par koi aisa saathi dhoondhiye jo aap ki zabaan seekhna chaahta ho, aur har call aadhi aadhi baant leejiye.", "Look online for a partner who wants to learn your language, and split each call in half."),
            say = Line("آدھا وقت آپ کی زبان میں، آدھا میری زبان میں۔ ٹھیک ہے؟", "आधा समय आपकी भाषा में, आधा मेरी भाषा में। ठीक है?", "aadha waqt aap ki zabaan mein, aadha meri zabaan mein. theek hai?", "Half the time in your language, half in mine. All right?")),
        idea("weekly", F, todo = Line("کسی ایک شخص کے ساتھ ہر ہفتے ایک ہی وقت پر کال طے کیجیے۔", "किसी एक व्यक्ति के साथ हर हफ़्ते एक ही समय पर कॉल तय कीजिए।", "kisi ek shakhs ke saath har hafte ek hi waqt par call tay keejiye.", "Fix a call with one person at the same time every week."),
            say = Line("کیا ہم ہر ہفتے اسی وقت بات کر سکتے ہیں؟", "क्या हम हर हफ़्ते इसी समय बात कर सकते हैं?", "kya ham har hafte isi waqt baat kar sakte hain?", "Could we talk at this time every week?")),
        idea("weeklygroup", A, N, todo = Line("ایسی جگہ جائیے جہاں لوگ ہر ہفتے مل کر کچھ کرتے ہیں، جیسے کھیل، گانا یا کوئی کلاس۔", "ऐसी जगह जाइए जहाँ लोग हर हफ़्ते मिलकर कुछ करते हैं, जैसे खेल, गाना या कोई क्लास।", "aisi jagah jaaiye jahaan log har hafte mil kar kuchh karte hain, jaise khel, gaana ya koi class.", "Go where people do something together every week, such as a sport, singing or a class."),
            say = Line("کیا میں بھی آپ لوگوں کے ساتھ آ {سکتا/سکتی} ہوں؟", "क्या मैं भी आप लोगों के साथ आ {सकता/सकती} हूँ?", "kya main bhi aap logon ke saath aa {sakta/sakti} hoon?", "May I come along with you too?")),
        idea("community", A, N, todo = Line("کسی میلے، موسیقی کی محفل یا مشاعرے میں جائیے، اور اپنے پاس بیٹھے ہوئے لوگوں سے بات کیجیے۔", "किसी मेले, संगीत की महफ़िल या कवि सम्मेलन में जाइए, और अपने पास बैठे लोगों से बात कीजिए।", "kisi mele, mauseeqi ki mehfil ya mushaaire mein jaaiye, aur apne paas baithe hue logon se baat keejiye.", "Go to a fair, a concert or a poetry evening, and talk to the people beside you."),
            say = Line("کیا آپ یہاں ہر سال آتے ہیں؟", "क्या आप यहाँ हर साल आते हैं?", "kya aap yahaan har saal aate hain?", "Do you come here every year?")),
        idea("onlinegroup", F, todo = Line("اپنے کسی شوق کا ایسا آن لائن گروپ ڈھونڈیے جہاں لوگ یہ زبان لکھتے یا بولتے ہوں۔ ایک ہفتہ دیکھیے، پھر اپنا تعارف کرائیے۔", "अपने किसी शौक़ का ऐसा ऑनलाइन ग्रुप ढूँढिए जहाँ लोग यह भाषा लिखते या बोलते हों। एक हफ़्ता देखिए, फिर अपना परिचय दीजिए।", "apne kisi shauq ka aisa online group dhoondhiye jahaan log yeh zabaan likhte ya bolte hon. ek hafta dekhiye, phir apna taaruf karaaiye.", "Find an online group about something you enjoy where people write or speak it. Look on for a week, then introduce yourself."),
            say = Line("میں یہاں {نیا/نئی} ہوں۔ آپ سب سے مل کر خوشی ہوئی۔", "मैं यहाँ {नया/नई} हूँ। आप सबसे मिलकर ख़ुशी हुई।", "main yahaan {naya/nai} hoon. aap sab se mil kar khushi hui.", "I'm new here. It's good to meet you all.")),
        idea("journey", A, todo = Line("ٹرین یا بس میں ساتھ بیٹھے ہوئے مسافر کو کچھ کھانے کو پیش کیجیے۔", "ट्रेन या बस में साथ बैठे मुसाफ़िर को कुछ खाने को पेश कीजिए।", "train ya bas mein saath baithe hue musaafir ko kuchh khaane ko pesh keejiye.", "On a train or a bus, offer the person beside you something to eat."),
            say = Line("یہ لیجیے۔ آپ کہاں تک جا رہے ہیں؟", "यह लीजिए। आप कहाँ तक जा रहे हैं?", "yeh leejiye. aap kahaan tak ja rahe hain?", "Please have some. How far are you going?")),
        idea("dish", A, N, todo = Line("کسی سے کہیے کہ وہ آپ کو اپنے ہاتھ کا کوئی کھانا بنانا سکھائیں۔ سامان آپ لائیے۔", "किसी से कहिए कि वे आपको अपने हाथ का कोई खाना बनाना सिखाएँ। सामान आप लाइए।", "kisi se kahiye ke vo aap ko apne haath ka koi khaana banaana sikhaaen. saamaan aap laaiye.", "Ask someone to teach you a dish they make well. You bring the ingredients."),
            say = Line("کیا آپ مجھے یہ بنانا سکھائیں گے؟", "क्या आप मुझे यह बनाना सिखाएँगे?", "kya aap mujhe yeh banaana sikhaaenge?", "Would you teach me to make this?")),
        idea("introduced", N, F, todo = Line("اپنے جاننے والوں سے پوچھیے کہ وہ کسی ایسے شخص کو جانتے ہیں جو یہ زبان بولتا ہو۔ پھر انھیں فون کیجیے۔", "अपने जाननेवालों से पूछिए कि क्या वे किसी ऐसे व्यक्ति को जानते हैं जो यह भाषा बोलता हो। फिर उन्हें फ़ोन कीजिए।", "apne jaanne waalon se poochhiye ke kya vo kisi aise shakhs ko jaante hain jo yeh zabaan bolta ho. phir unhen fon keejiye.", "Ask the people you know whether they know a speaker. Then ring that person."),
            say = Line("مجھے آپ کا نمبر ایک دوست سے ملا۔ کیا آپ کے پاس دو منٹ ہیں؟", "मुझे आपका नंबर एक दोस्त से मिला। क्या आपके पास दो मिनट हैं?", "mujhe aap ka nambar ek dost se mila. kya aap ke paas do minute hain?", "A friend gave me your number. Do you have two minutes?")),
        idea("work", A, todo = Line("کسی درزی، کمہار یا باورچی سے پوچھیے کہ کیا آپ تھوڑی دیر ان کا کام دیکھ سکتے ہیں۔", "किसी दर्ज़ी, कुम्हार या रसोइए से पूछिए कि क्या आप थोड़ी देर उनका काम देख सकते हैं।", "kisi darzi, kumhaar ya baawarchi se poochhiye ke kya aap thodi der un ka kaam dekh sakte hain.", "Ask a tailor, a potter or a cook whether you may watch them work for a while."),
            say = Line("کیا میں تھوڑی دیر بیٹھ کر آپ کا کام دیکھ {سکتا/سکتی} ہوں؟", "क्या मैं थोड़ी देर बैठकर आपका काम देख {सकता/सकती} हूँ?", "kya main thodi der baith kar aap ka kaam dekh {sakta/sakti} hoon?", "May I sit and watch you work for a little while?")),
        idea("student", N, todo = Line("کسی کالج یا لائبریری میں پرچہ لگائیے: ایک گھنٹہ آپ کی زبان، ایک گھنٹہ ان کی۔", "किसी कॉलेज या लाइब्रेरी में पर्चा लगाइए: एक घंटा आपकी भाषा, एक घंटा उनकी।", "kisi college ya library mein parcha lagaaiye: ek ghanta aap ki zabaan, ek ghanta un ki.", "Put up a note at a college or a library: an hour of your language for an hour of theirs."),
            say = Line("آپ مجھے اپنی زبان سکھائیے، میں آپ کو اپنی زبان {سکھاؤں گا/سکھاؤں گی}۔", "आप मुझे अपनी भाषा सिखाइए, मैं आपको अपनी भाषा {सिखाऊँगा/सिखाऊँगी}।", "aap mujhe apni zabaan sikhaaiye, main aap ko apni zabaan {sikhaaoonga/sikhaaoongi}.", "You teach me your language, and I'll teach you mine.")),
        idea("teacher", F, todo = Line("آن لائن کسی دوسرے استاد سے ایک دو بار صرف باتیں کیجیے، تاکہ ایک اور آواز کی عادت ہو۔", "ऑनलाइन किसी दूसरे टीचर से एक-दो बार सिर्फ़ बातें कीजिए, ताकि एक और आवाज़ की आदत हो।", "online kisi doosre ustaad se ek do baar sirf baaten keejiye, taake ek aur aawaaz ki aadat ho.", "Take a lesson or two with another teacher online, only to talk, and get used to one more voice."),
            say = Line("آج سبق نہیں، بس باتیں کرتے ہیں۔", "आज पाठ नहीं, बस बातें करते हैं।", "aaj sabaq nahin, bas baaten karte hain.", "No lesson today, let's just talk.")),
        idea("worship", A, N, todo = Line("کسی ایسی عبادت گاہ میں جائیے جہاں مہمانوں کا آنا اچھا سمجھا جاتا ہو، اور بعد میں لوگوں کے ساتھ رکیے۔", "किसी ऐसे मंदिर, गुरुद्वारे या दरगाह में जाइए जहाँ मेहमानों का आना अच्छा माना जाता हो, और बाद में लोगों के साथ रुकिए।", "kisi aisi ibaadatgaah mein jaaiye jahaan mehmaanon ka aana achchha samjha jaata ho, aur baad mein logon ke saath rukiye.", "Visit a place of worship where guests are welcome, and stay on with people afterwards."),
            say = Line("کیا مہمان بھی اندر آ سکتے ہیں؟", "क्या मेहमान भी अंदर आ सकते हैं?", "kya mehmaan bhi andar aa sakte hain?", "May guests come in too?")),
        idea("volunteer", N, todo = Line("ہر ہفتے ایک گھنٹہ ایسی جگہ مدد کیجیے جہاں ملک میں نئے آئے لوگوں کی مدد ہوتی ہے۔", "हर हफ़्ते एक घंटा ऐसी जगह मदद कीजिए जहाँ देश में नए आए लोगों की मदद होती है।", "har hafte ek ghanta aisi jagah madad keejiye jahaan mulk mein nae aae logon ki madad hoti hai.", "Give an hour a week at a place that helps people who are new to the country."),
            say = Line("کیا میں آپ کی کچھ مدد کر {سکتا/سکتی} ہوں؟", "क्या मैं आपकी कुछ मदद कर {सकता/सकती} हूँ?", "kya main aap ki kuchh madad kar {sakta/sakti} hoon?", "Can I help you with anything?")),
        idea("trip", F, todo = Line("مہینے میں ایک بار قریب کے کسی ایسے شہر جائیے جہاں اس زبان والوں کی دکان یا ہوٹل ہو۔", "महीने में एक बार पास के किसी ऐसे शहर जाइए जहाँ इस भाषा वालों की दुकान या होटल हो।", "maheene mein ek baar qareeb ke kisi aise shahar jaaiye jahaan is zabaan waalon ki dukaan ya hotal ho.", "Once a month, go to the nearest town where speakers have a shop or a restaurant."),
            say = Line("میں کافی دور سے {آیا/آئی} ہوں۔ یہاں سب سے اچھا کیا ملتا ہے؟", "मैं काफ़ी दूर से {आया/आई} हूँ। यहाँ सबसे अच्छा क्या मिलता है?", "main kaafi door se {aaya/aai} hoon. yahaan sab se achchha kya milta hai?", "I've come quite a long way. What's the best thing here?")),
        idea("film", F, todo = Line("دور کے کسی دوست کے ساتھ ایک ہی وقت پر ایک ہی فلم دیکھیے، پھر فون پر اس کی بات کیجیے۔", "दूर के किसी दोस्त के साथ एक ही समय पर एक ही फ़िल्म देखिए, फिर फ़ोन पर उसकी बात कीजिए।", "door ke kisi dost ke saath ek hi waqt par ek hi film dekhiye, phir fon par us ki baat keejiye.", "Watch the same film at the same time as a friend far away, then ring and talk about it."),
            say = Line("آپ کو فلم کیسی لگی؟", "आपको फ़िल्म कैसी लगी?", "aap ko film kaisi lagi?", "How did you like the film?")),
        idea("lend", A, todo = Line("جہاں شادی، دعوت یا گھر بدلنے کی تیاری ہو رہی ہو، وہاں ہاتھ بٹائیے۔", "जहाँ शादी, दावत या घर बदलने की तैयारी हो रही हो, वहाँ हाथ बँटाइए।", "jahaan shaadi, daawat ya ghar badalne ki taiyaari ho rahi ho, vahaan haath bataaiye.", "Lend a hand where people are getting ready for a wedding, a big meal or a move."),
            say = Line("کوئی کام ہو تو بتائیے، میں {کر دوں گا/کر دوں گی}۔", "कोई काम हो तो बताइए, मैं {कर दूँगा/कर दूँगी}।", "koi kaam ho to bataaiye, main {kar doonga/kar doongi}.", "If there's anything to do, tell me and I'll do it.")),
        idea("tea", A, N, todo = Line("جس سے دو تین بار بات ہو چکی ہو، اسے چائے پر بلائیے۔", "जिससे दो-तीन बार बात हो चुकी हो, उसे चाय पर बुलाइए।", "jis se do teen baar baat ho chuki ho, use chaay par bulaaiye.", "Invite someone you've talked to two or three times to tea."),
            say = Line("کبھی ہمارے یہاں چائے پر آئیے۔", "कभी हमारे यहाँ चाय पर आइए।", "kabhi hamaare yahaan chaay par aaiye.", "Do come to us for tea some time.")),
        idea("stay", A, todo = Line("پوچھیے کہ کیا آپ کسی خاندان کے ساتھ دو چار دن رہ سکتے ہیں، ہو سکے تو شہر سے باہر۔", "पूछिए कि क्या आप किसी परिवार के साथ दो-चार दिन रह सकते हैं, हो सके तो शहर से बाहर।", "poochhiye ke kya aap kisi khaandaan ke saath do chaar din reh sakte hain, ho sake to shahar se baahar.", "Ask about staying with a family for a few days, away from the city if you can."),
            say = Line("کیا آپ کسی ایسے خاندان کو جانتے ہیں جس کے ساتھ میں کچھ دن رہ سکوں؟", "क्या आप किसी ऐसे परिवार को जानते हैं जिसके साथ मैं कुछ दिन रह सकूँ?", "kya aap kisi aise khaandaan ko jaante hain jis ke saath main kuchh din reh sakoon?", "Do you know a family I could stay with for a few days?")))
}
