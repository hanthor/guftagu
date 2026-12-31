package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.*

/** What somebody told the learner when they asked [ask], an id of [SmallTalk]: a [note] in a few words, a [drawing], or both. [asked] is how often the learner has been asked about it since, the last time on day [last]. */
data class Learned(val ask: String, val day: Long, val note: String = "", val drawing: List<SketchStroke> = emptyList(), val asked: Int = 0, val last: Long = day) {
    val empty get() = note.isBlank() && drawing.isEmpty()
}

/**
 * What the learner has noted about the people they talk to. It is about somebody else, so it isn't part of [Store]: that would take it into backups.
 * Each platform gives it a file of its own on the device, written through [persist].
 */
class SmallNotes(initial: String? = null, private val persist: (String) -> Unit = {}) {
    /** The latest first. */
    var all by mutableStateOf(initial?.let { runCatching { decode(it) }.getOrNull() }.orEmpty()); private set

    /** Keeps [l] in place of an earlier note on the same question. An empty one is not kept. */
    fun keep(l: Learned) = change(listOf(l.copy(note = l.note.trim().take(SmallTalk.LETTERS))).filterNot { it.empty } + all.filter { it.ask != l.ask })
    /** The learner has been asked about it on [day]. */
    fun recalled(ask: String, day: Long) = change(all.map { if (it.ask == ask) it.copy(asked = it.asked + 1, last = day) else it })
    fun forget(ask: String) = change(all.filter { it.ask != ask })
    private fun change(to: List<Learned>) { if (to != all) { all = to; persist(encode(to)) } }

    private companion object {
        fun encode(all: List<Learned>) = JsonArray(all.map { l -> buildJsonObject {
            put("ask", l.ask); put("day", l.day); put("note", l.note); put("asked", l.asked); put("last", l.last)
            if (l.drawing.isNotEmpty()) put("drawing", SketchData.encode(SketchData(strokes = l.drawing)))
        } }).toString()
        fun decode(json: String) = Json.parseToJsonElement(json).jsonArray.map { e -> e.jsonObject.run {
            fun text(key: String) = get(key)?.jsonPrimitive?.content.orEmpty()
            Learned(text("ask"), text("day").toLong(), text("note"), SketchData.decode(text("drawing"))?.strokes.orEmpty(), text("asked").toInt(), text("last").toLong())
        } }
    }
}

/**
 * A few minutes of small talk to open a meeting: a question that hasn't been used before, for each to answer, and then an older one, to see what the learner still knows of what they were told.
 * Which questions were used is in [Store.begun]. That says nothing about anyone, so it goes along in a backup, and none comes twice on a new phone either.
 */
object SmallTalk {
    /** The page with what the learner has noted. */
    const val PAGE = "smalltalk"
    /** The longest a note may be. */
    const val LETTERS = 200
    private const val USED = "small:"
    private const val OWN = "own-"
    /** Days until the learner is asked about a note, from when it was made and from each time they were asked. After that it is left alone. */
    val GAPS = listOf(1, 7, 30)

    private fun used(id: String, store: Store) = USED + id in store.begun
    fun use(id: String, store: Store) = store.begin(USED + id)
    /** The question to open with: the first that hasn't been used. When none is left, the pair thinks of one, and that is new each time. */
    fun next(store: Store): String = QUESTIONS.keys.firstOrNull { !used(it, store) } ?: generateSequence(1) { it + 1 }.map { "$OWN$it" }.first { !used(it, store) }
    /** The question with [id], or null if there is none. */
    fun question(id: String): Line? = QUESTIONS[id] ?: THINK.takeIf { id.startsWith(OWN) }
    /** The note to ask about on [day], the one that has waited longest leading, or null. */
    fun due(notes: List<Learned>, day: Long): Learned? = notes.filter { l -> !l.empty && question(l.ask) != null && l.asked < GAPS.size && day - l.last >= GAPS[l.asked] }.minWithOrNull(compareBy({ it.last }, { it.day }))

    /** What the helper is told to do about the question with [id]: ask it, or, when it comes [again], ask what the learner found out. */
    fun helper(id: String, again: Boolean, listenOnly: Boolean = false): Line? {
        val q = question(id) ?: return null; val own = id.startsWith(OWN)
        return when {
            again && own -> Line("پچھلی بار انھوں نے اپنی طرف سے ایک سوال پوچھا تھا۔ پوچھیے کہ سوال کیا تھا اور جواب میں کیا پتا چلا۔", "पिछली बार इन्होंने अपनी तरफ़ से एक सवाल पूछा था। पूछिए कि सवाल क्या था और जवाब में क्या पता चला।", "pichhli baar inhon ne apni taraf se ek sawaal poochha tha. poochhiye ke sawaal kya tha aur jawaab mein kya pata chala.", "Another day they asked a question of their own. Ask what it was, and what they found out.")
            again -> Line("انھوں نے کسی دن یہ سوال پوچھا تھا: «${q.ur}» اب ان سے پوچھیے کہ جواب کیا ملا تھا۔ جواب آپ کا تھا تو بتائیے کہ ٹھیک یاد ہے یا نہیں۔", "इन्होंने किसी दिन यह सवाल पूछा था: “${q.hi}” अब इनसे पूछिए कि जवाब क्या मिला था। जवाब आपका था तो बताइए कि ठीक याद है या नहीं।", "inhon ne kisi din yeh sawaal poochha tha: \"${q.ro}\" ab in se poochhiye ke jawaab kya mila tha. jawaab aap ka tha to bataaiye ke theek yaad hai ya nahin.", "Another day they asked this: \"${q.en}\" Now ask them what the answer was. If it was yours, say whether they have it right.")
            own -> q
            listenOnly -> Line("پہلے تھوڑی گپ شپ۔ کہیے: «${q.ur}» پھر خود ہی اپنا جواب بتائیے۔ وہ بس سنیں گے۔", "पहले थोड़ी गपशप। कहिए: “${q.hi}” फिर ख़ुद ही अपना जवाब बताइए। वे बस सुनेंगे।", "pehle thodi gapshap. kahiye: \"${q.ro}\" phir khud hi apna jawaab bataaiye. vo bas sunenge.", "First, a little small talk. Say: \"${q.en}\" Then give your own answer. They will only listen.")
            else -> Line("پہلے تھوڑی گپ شپ۔ پوچھیے: «${q.ur}» پھر وہ آپ سے یہی پوچھیں گے۔", "पहले थोड़ी गपशप। पूछिए: “${q.hi}” फिर वे आपसे यही पूछेंगे।", "pehle thodi gapshap. poochhiye: \"${q.ro}\" phir vo aap se yahi poochhenge.", "First, a little small talk. Ask: \"${q.en}\" Then they will ask you the same.")
        }
    }
    /** What the learner is told at the same time. */
    fun learner(again: Boolean, listenOnly: Boolean = false) = when {
        again && listenOnly -> Line("یاد کیجیے کہ جواب کیا ملا تھا، پھر اپنا نوٹ دیکھیے۔ بولنا ضروری نہیں۔", "याद कीजिए कि जवाब क्या मिला था, फिर अपना नोट देखिए। बोलना ज़रूरी नहीं।", "yaad keejiye ke jawaab kya mila tha, phir apna note dekhiye. bolna zaroori nahin.", "Think back to what you were told, then look at your note. You needn't speak.")
        again -> Line("بتائیے کہ آپ کو کیا جواب ملا تھا۔ ایک لفظ بھی کافی ہے۔", "बताइए कि आपको क्या जवाब मिला था। एक शब्द भी काफ़ी है।", "bataaiye ke aap ko kya jawaab mila tha. ek lafz bhi kaafi hai.", "Say what you were told. One word is enough.")
        listenOnly -> Line("سنیے کہ وہ اپنے بارے میں کیا بتاتے ہیں۔ بولنا ضروری نہیں۔", "सुनिए कि वे अपने बारे में क्या बताते हैं। बोलना ज़रूरी नहीं।", "suniye ke vo apne baare mein kya bataate hain. bolna zaroori nahin.", "Listen to what they tell you about themselves. You needn't speak.")
        else -> Line("جواب دیجیے، پھر یہی سوال ان سے پوچھیے۔ ایک لفظ بھی کافی ہے۔", "जवाब दीजिए, फिर यही सवाल उनसे पूछिए। एक शब्द भी काफ़ी है।", "jawaab deejiye, phir yahi sawaal un se poochhiye. ek lafz bhi kaafi hai.", "Answer, then ask them the same question. One word is enough.")
    }

    private val THINK = Line("ایک دوسرے سے کوئی ایسی چھوٹی سی بات پوچھیے جو پہلے کبھی نہیں پوچھی۔", "एक-दूसरे से कोई ऐसी छोटी सी बात पूछिए जो पहले कभी नहीं पूछी।", "ek doosre se koi aisi chhoti si baat poochhiye jo pehle kabhi nahin poochhi.", "Ask each other some small thing you have never asked before.")

    /** Small things that anyone can say about themselves and nobody minds being asked, by id. Those that a word or two will answer come first, and those that want a sentence later. An id is never used again for another question. */
    val QUESTIONS: Map<String, Line> = listOf(
        "tea" to Line("آپ کو چائے زیادہ پسند ہے یا کافی؟", "आपको चाय ज़्यादा पसंद है या कॉफ़ी?", "aap ko chaay zyaada pasand hai ya coffee?", "Do you like tea or coffee better?"),
        "colour" to Line("آپ کا پسندیدہ رنگ کون سا ہے؟", "आपका पसंदीदा रंग कौन सा है?", "aap ka pasandeeda rang kaun sa hai?", "What is your favourite colour?"),
        "fruit" to Line("آپ کو کون سا پھل سب سے زیادہ پسند ہے؟", "आपको कौन सा फल सबसे ज़्यादा पसंद है?", "aap ko kaun sa phal sab se zyaada pasand hai?", "Which fruit do you like most?"),
        "breakfast" to Line("آج آپ نے ناشتے میں کیا کھایا؟", "आज आपने नाश्ते में क्या खाया?", "aaj aap ne naashte mein kya khaaya?", "What did you have for breakfast today?"),
        "early" to Line("آپ صبح کتنے بجے اٹھتے ہیں؟", "आप सुबह कितने बजे उठते हैं?", "aap subah kitne baje uthte hain?", "What time do you get up in the morning?"),
        "sweet" to Line("آپ کو میٹھا زیادہ پسند ہے یا نمکین؟", "आपको मीठा ज़्यादा पसंद है या नमकीन?", "aap ko meetha zyaada pasand hai ya namkeen?", "Do you prefer sweet things or salty ones?"),
        "animal" to Line("آپ کو کون سا جانور اچھا لگتا ہے؟", "आपको कौन सा जानवर अच्छा लगता है?", "aap ko kaun sa jaanwar achchha lagta hai?", "Which animal do you like?"),
        "season" to Line("آپ کو کون سا موسم اچھا لگتا ہے؟", "आपको कौन सा मौसम अच्छा लगता है?", "aap ko kaun sa mausam achchha lagta hai?", "Which season do you like?"),
        "siblings" to Line("آپ کتنے بھائی بہن ہیں؟", "आप कितने भाई-बहन हैं?", "aap kitne bhaai behen hain?", "How many brothers and sisters are you?"),
        "day" to Line("آپ کو ہفتے کا کون سا دن سب سے اچھا لگتا ہے؟", "आपको हफ़्ते का कौन सा दिन सबसे अच्छा लगता है?", "aap ko hafte ka kaun sa din sab se achchha lagta hai?", "Which day of the week do you like best?"),
        "sleep" to Line("آپ رات کو جلدی سوتے ہیں یا دیر سے؟", "आप रात को जल्दी सोते हैं या देर से?", "aap raat ko jaldi sote hain ya der se?", "Do you go to bed early or late?"),
        "town" to Line("آپ کو گاؤں زیادہ پسند ہے یا شہر؟", "आपको गाँव ज़्यादा पसंद है या शहर?", "aap ko gaaon zyaada pasand hai ya shahar?", "Do you like the village or the city better?"),
        "tongues" to Line("آپ کو کون کون سی زبانیں آتی ہیں؟", "आपको कौन-कौन सी भाषाएँ आती हैं?", "aap ko kaun kaun si zabaanen aati hain?", "Which languages do you know?"),
        "walk" to Line("آپ کو پیدل چلنا پسند ہے؟ کہاں؟", "आपको पैदल चलना पसंद है? कहाँ?", "aap ko paidal chalna pasand hai? kahaan?", "Do you like walking? Where?"),
        "songs" to Line("آپ کو کس کے گانے پسند ہیں؟", "आपको किसके गाने पसंद हैं?", "aap ko kis ke gaane pasand hain?", "Whose songs do you like?"),
        "sport" to Line("آپ کو کون سا کھیل دیکھنا پسند ہے؟", "आपको कौन सा खेल देखना पसंद है?", "aap ko kaun sa khel dekhna pasand hai?", "Which sport do you like to watch?"),
        "never" to Line("کون سی چیز آپ بالکل نہیں کھاتے؟", "कौन सी चीज़ आप बिल्कुल नहीं खाते?", "kaun si cheez aap bilkul nahin khaate?", "What do you never eat?"),
        "cook" to Line("آپ کے ہاتھ کا کون سا کھانا سب سے اچھا ہوتا ہے؟", "आपके हाथ का कौन सा खाना सबसे अच्छा होता है?", "aap ke haath ka kaun sa khaana sab se achchha hota hai?", "Which dish do you cook best?"),
        "childhood" to Line("آپ کا بچپن کہاں گزرا؟", "आपका बचपन कहाँ गुज़रा?", "aap ka bachpan kahaan guzra?", "Where did you spend your childhood?"),
        "window" to Line("آپ کی کھڑکی سے کیا دکھائی دیتا ہے؟", "आपकी खिड़की से क्या दिखाई देता है?", "aap ki khirki se kya dikhaai deta hai?", "What can you see from your window?"),
        "bought" to Line("آپ نے پچھلی بار بازار سے کیا خریدا؟", "आपने पिछली बार बाज़ार से क्या ख़रीदा?", "aap ne pichhli baar baazaar se kya khareeda?", "What did you buy the last time you were at the market?"),
        "film" to Line("آپ نے آخری فلم کون سی دیکھی؟", "आपने आख़िरी फ़िल्म कौन सी देखी?", "aap ne aakhiri film kaun si dekhi?", "Which film did you see last?"),
        "first" to Line("صبح اٹھ کر آپ سب سے پہلے کیا کرتے ہیں؟", "सुबह उठकर आप सबसे पहले क्या करते हैं?", "subah uth kar aap sab se pehle kya karte hain?", "What is the first thing you do in the morning?"),
        "evening" to Line("شام کو آپ کا وقت کیسے گزرتا ہے؟", "शाम को आपका समय कैसे गुज़रता है?", "shaam ko aap ka waqt kaise guzarta hai?", "How do you spend your evenings?"),
        "sunday" to Line("پچھلے اتوار کو آپ نے کیا کیا؟", "पिछले इतवार को आपने क्या किया?", "pichhle itwaar ko aap ne kya kiya?", "What did you do last Sunday?"),
        "street" to Line("آپ کی گلی میں کیا کیا ہے؟", "आपकी गली में क्या-क्या है?", "aap ki gali mein kya kya hai?", "What is there in your street?"),
        "call" to Line("آپ سب سے زیادہ فون پر کس سے بات کرتے ہیں؟", "आप सबसे ज़्यादा फ़ोन पर किससे बात करते हैं?", "aap sab se zyaada fon par kis se baat karte hain?", "Who do you talk to most on the phone?"),
        "subject" to Line("اسکول میں آپ کو کون سا مضمون پسند تھا؟", "स्कूल में आपको कौन सा विषय पसंद था?", "school mein aap ko kaun sa mazmoon pasand tha?", "Which subject did you like at school?"),
        "games" to Line("بچپن میں آپ کون سے کھیل کھیلتے تھے؟", "बचपन में आप कौन से खेल खेलते थे?", "bachpan mein aap kaun se khel khelte the?", "What games did you play as a child?"),
        "corner" to Line("گھر میں آپ کی پسندیدہ جگہ کون سی ہے؟", "घर में आपकी पसंदीदा जगह कौन सी है?", "ghar mein aap ki pasandeeda jagah kaun si hai?", "What is your favourite spot at home?"),
        "famous" to Line("آپ کے شہر کا کون سا کھانا مشہور ہے؟", "आपके शहर का कौन सा खाना मशहूर है?", "aap ke shahar ka kaun sa khaana mashhoor hai?", "Which food is your town known for?"),
        "cycle" to Line("آپ کو سائیکل چلانا کس نے سکھایا؟", "आपको साइकिल चलाना किसने सिखाया?", "aap ko saikil chalaana kis ne sikhaaya?", "Who taught you to ride a bicycle?"),
        "plant" to Line("کیا آپ نے کبھی کوئی پودا لگایا ہے؟ کون سا؟", "क्या आपने कभी कोई पौधा लगाया है? कौन सा?", "kya aap ne kabhi koi pauda lagaaya hai? kaun sa?", "Have you ever planted anything? What was it?"),
        "pet" to Line("کیا آپ نے کبھی کوئی جانور پالا ہے؟", "क्या आपने कभी कोई जानवर पाला है?", "kya aap ne kabhi koi jaanwar paala hai?", "Have you ever kept an animal?"),
        "hands" to Line("آپ اپنے ہاتھ سے کیا کیا بنا لیتے ہیں؟", "आप अपने हाथ से क्या-क्या बना लेते हैं?", "aap apne haath se kya kya bana lete hain?", "What can you make with your own hands?"),
        "lately" to Line("آج کل آپ کیا پڑھ یا دیکھ رہے ہیں؟", "आजकल आप क्या पढ़ या देख रहे हैं?", "aaj kal aap kya parh ya dekh rahe hain?", "What are you reading or watching these days?"),
        "holiday" to Line("کل چھٹی ہو تو آپ کیا کریں گے؟", "कल छुट्टी हो तो आप क्या करेंगे?", "kal chhutti ho to aap kya karenge?", "If tomorrow were a day off, what would you do?"),
        "guests" to Line("گھر میں مہمان آئیں تو آپ انھیں کیا کھلاتے ہیں؟", "घर में मेहमान आएँ तो आप उन्हें क्या खिलाते हैं?", "ghar mein mehmaan aaen to aap unhen kya khilaate hain?", "What do you serve when guests come?"),
        "festival" to Line("آپ کو کون سا تہوار سب سے اچھا لگتا ہے؟", "आपको कौन सा त्योहार सबसे अच्छा लगता है?", "aap ko kaun sa tyohaar sab se achchha lagta hai?", "Which festival do you like best?"),
        "rest" to Line("تھکے ہوئے ہوں تو آپ کو کس چیز سے آرام ملتا ہے؟", "थके हुए हों तो आपको किस चीज़ से आराम मिलता है?", "thake hue hon to aap ko kis cheez se aaraam milta hai?", "What helps you rest when you are tired?"),
        "stories" to Line("بچپن میں آپ کو کہانیاں کون سناتا تھا؟", "बचपन में आपको कहानियाँ कौन सुनाता था?", "bachpan mein aap ko kahaaniyaan kaun sunaata tha?", "Who told you stories when you were a child?"),
        "journey" to Line("آپ کا سب سے لمبا سفر کون سا تھا؟", "आपका सबसे लंबा सफ़र कौन सा था?", "aap ka sab se lamba safar kaun sa tha?", "What was your longest journey?"),
        "name" to Line("آپ کا نام کس نے رکھا تھا؟", "आपका नाम किसने रखा था?", "aap ka naam kis ne rakha tha?", "Who chose your name?"),
        "learn" to Line("آپ کون سی نئی چیز سیکھنا چاہتے ہیں؟", "आप कौन सी नई चीज़ सीखना चाहते हैं?", "aap kaun si nayi cheez seekhna chaahte hain?", "What new thing would you like to learn?"),
        "gift" to Line("آپ کو ملا ہوا سب سے اچھا تحفہ کون سا تھا؟", "आपको मिला हुआ सबसे अच्छा तोहफ़ा कौन सा था?", "aap ko mila hua sab se achchha tohfa kaun sa tha?", "What is the best present you were ever given?"),
        "laugh" to Line("آپ کو کس بات پر بہت ہنسی آتی ہے؟", "आपको किस बात पर बहुत हँसी आती है?", "aap ko kis baat par bahut hansi aati hai?", "What makes you laugh a lot?"),
        "teacher" to Line("آپ کو اپنا کون سا استاد سب سے زیادہ یاد ہے؟", "आपको अपना कौन सा अध्यापक सबसे ज़्यादा याद है?", "aap ko apna kaun sa ustaad sab se zyaada yaad hai?", "Which of your teachers do you remember best?"),
        "become" to Line("بچپن میں آپ بڑے ہو کر کیا بننا چاہتے تھے؟", "बचपन में आप बड़े होकर क्या बनना चाहते थे?", "bachpan mein aap bare ho kar kya banna chaahte the?", "As a child, what did you want to be when you grew up?"),
        "fear" to Line("بچپن میں آپ کو کس چیز سے ڈر لگتا تھا؟", "बचपन में आपको किस चीज़ से डर लगता था?", "bachpan mein aap ko kis cheez se dar lagta tha?", "What were you afraid of as a child?"),
        "news" to Line("اس ہفتے کی کوئی اچھی خبر سنائیے، کیا ہوا؟", "इस हफ़्ते की कोई अच्छी ख़बर सुनाइए, क्या हुआ?", "is hafte ki koi achchhi khabar sunaaiye, kya hua?", "Tell me some good news from this week. What happened?"),
        "work" to Line("آپ جو کام کرتے ہیں، اس میں سب سے اچھی بات کیا ہے؟", "आप जो काम करते हैं, उसमें सबसे अच्छी बात क्या है?", "aap jo kaam karte hain, us mein sab se achchhi baat kya hai?", "What is the best thing about the work you do?"),
        "changed" to Line("آپ کا شہر پہلے سے کتنا بدل گیا ہے؟", "आपका शहर पहले से कितना बदल गया है?", "aap ka shahar pehle se kitna badal gaya hai?", "How much has your town changed?"),
        "return" to Line("آپ کس جگہ بار بار جانا چاہتے ہیں؟ کیوں؟", "आप किस जगह बार-बार जाना चाहते हैं? क्यों?", "aap kis jagah baar baar jaana chaahte hain? kyon?", "Which place do you want to go back to again and again? Why?"),
        "oldest" to Line("آپ کے گھر کی سب سے پرانی چیز کون سی ہے؟", "आपके घर की सबसे पुरानी चीज़ कौन सी है?", "aap ke ghar ki sab se puraani cheez kaun si hai?", "What is the oldest thing in your home?"),
        "smell" to Line("کون سی خوشبو آپ کو گھر کی یاد دلاتی ہے؟", "कौन सी ख़ुशबू आपको घर की याद दिलाती है?", "kaun si khushboo aap ko ghar ki yaad dilaati hai?", "Which smell reminds you of home?"),
        "photo" to Line("آپ کی پسندیدہ تصویر میں کون کون ہے؟", "आपकी पसंदीदा तस्वीर में कौन-कौन है?", "aap ki pasandeeda tasveer mein kaun kaun hai?", "Who is in your favourite photo?"),
        "lost" to Line("کیا آپ کی کوئی کھوئی ہوئی چیز کبھی واپس ملی ہے؟", "क्या आपकी कोई खोई हुई चीज़ कभी वापस मिली है?", "kya aap ki koi khoi hui cheez kabhi waapas mili hai?", "Have you ever got back something you had lost?"),
        "habit" to Line("آپ کی کون سی عادت پر گھر والے ہنستے ہیں؟", "आपकी कौन सी आदत पर घर वाले हँसते हैं?", "aap ki kaun si aadat par ghar waale hanste hain?", "Which of your habits does your family laugh about?"),
        "advice" to Line("آپ کو کس کی کون سی بات ہمیشہ یاد رہتی ہے؟", "आपको किसकी कौन सी बात हमेशा याद रहती है?", "aap ko kis ki kaun si baat hamesha yaad rehti hai?", "What did somebody once tell you that you always remember?"),
        "company" to Line("کسی مشہور شخص کے ساتھ چائے پینی ہو تو آپ کس کو چنیں گے؟", "किसी मशहूर शख़्स के साथ चाय पीनी हो तो आप किसको चुनेंगे?", "kisi mashhoor shakhs ke saath chaay peeni ho to aap kis ko chunenge?", "If you could have tea with a famous person, who would you choose?"),
    ).also { l -> check(l.map { it.first }.distinct().size == l.size) }.toMap()
}
