package app.guftagu

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.*

/** The parts a week is made of. [about] says what belongs to one, and [pic] is the drawing that stands for it. */
enum class WeekPart(val wire: String, val label: String, val about: String, val pic: String) {
    HOME("home", "At home", "Meals, chores, and whoever you live with", "home"),
    WORK("work", "Work or study", "Colleagues, classes, breaks and lists", "computer"),
    FREE("free", "Free time", "Sport, cooking, outings and hobbies", "bat"),
    FRIENDS("friends", "Friends and family", "The people you see, ring and write to", "friends"),
    FAITH("faith", "Faith and festivals", "Worship, songs and special days, if they're part of your life", "candle"),
    MEDIA("media", "What you watch and hear", "News, music, films and series", "radio"),
}

/** What the learner says about a part of their week: some of it is already lived in the language, it could be, or it's to be left out. */
enum class WeekHow(val wire: String, val label: String, val heading: String) {
    LIVED("lived", "Some of it is in the language already", "Already in the language"),
    COULD("could", "It could be in the language", "Could be in the language"),
    OUT("out", "Leave this part as it is", "Left as it is"),
}

/** One small change the learner has chosen for a [part] of their week: an [idea] of ours by its id, or their [own] words. [kept] once it's an ordinary part of the week, and [note] is how it goes. */
data class WeekChange(val id: Int, val day: Long, val part: WeekPart, val idea: String = "", val own: String = "", val kept: Boolean = false, val note: String = "")

/**
 * What the learner notes about their own week. It tells how they live and what they believe, so like [People] it isn't part of [Store], which goes into backups.
 * Each platform gives it a file of its own on the device, written through [persist]. Nothing here is counted or scored.
 */
class MyWeek(initial: String? = null, private val persist: (String) -> Unit = {}) {
    var how by mutableStateOf(emptyMap<WeekPart, WeekHow>()); private set
    /** The latest chosen first. */
    var changes by mutableStateOf(emptyList<WeekChange>()); private set
    /** The ideas let go of. They come up again, after the others. */
    private var let = emptyList<String>()

    init { initial?.let { runCatching { decode(it) } } }

    val trying get() = changes.filter { !it.kept }
    /** Whether there's room for another. A few small changes at a time are easier to hold on to than many. */
    val room get() = trying.size < Week.AT_ONCE
    fun has(idea: String) = changes.any { it.idea == idea }
    fun parts(how: WeekHow?) = WeekPart.entries.filter { this.how[it] == how }

    fun mark(part: WeekPart, now: WeekHow) { how = how + (part to now); save() }
    /** Takes up one of [Week.IDEAS]. False if there's no room for it, or it has been taken up already. */
    fun choose(idea: WeekIdea, day: Long): Boolean = !has(idea.id) && add(WeekChange(0, day, idea.part, idea.id))
    /** Takes up something the learner thought of. */
    fun choose(part: WeekPart, own: String, day: Long): Boolean = own.isNotBlank() && add(WeekChange(0, day, part, own = own.trim().take(Meeting.LETTERS)))
    private fun add(c: WeekChange): Boolean {
        if (!room) return false
        changes = listOf(c.copy(id = (changes.maxOfOrNull { it.id } ?: 0) + 1)) + changes; let = let - c.idea
        // Trying something there says that it could be lived in the language.
        if (how[c.part] != WeekHow.LIVED) how = how + (c.part to WeekHow.COULD)
        save(); return true
    }
    fun note(id: Int, text: String) = change(id) { it.copy(note = text.trim().take(Meeting.LETTERS)) }
    /** It's an ordinary part of the week now, and so that part is lived in the language. */
    fun keep(id: Int) { changes.find { it.id == id }?.let { how = how + (it.part to WeekHow.LIVED) }; change(id) { it.copy(kept = true) } }
    fun drop(id: Int) { changes.find { it.id == id }?.let { c -> if (c.idea.isNotEmpty()) let = let - c.idea + c.idea }; changes = changes.filter { it.id != id }; save() }
    /** What there is to take up for [part], for someone who lives at [where]: those never let go of first. */
    fun ideas(part: WeekPart, where: Living): List<WeekIdea> = Week.IDEAS.filter { it.part == part && where in it.where && !has(it.id) }.sortedBy { let.indexOf(it.id) }

    private fun change(id: Int, to: (WeekChange) -> WeekChange) { changes = changes.map { if (it.id == id) to(it) else it }; save() }
    private fun save() = persist(buildJsonObject {
        put("how", JsonObject(how.entries.associate { (p, h) -> p.wire to JsonPrimitive(h.wire) }))
        put("changes", JsonArray(changes.map { c -> buildJsonObject { put("id", c.id); put("day", c.day); put("part", c.part.wire); put("idea", c.idea); put("own", c.own); put("kept", c.kept); put("note", c.note) } }))
        put("let", JsonArray(let.map(::JsonPrimitive)))
    }.toString())
    private fun decode(json: String) {
        val o = Json.parseToJsonElement(json).jsonObject
        val hows = o["how"]?.jsonObject.orEmpty().mapNotNull { (p, h) -> (WeekPart.entries.find { it.wire == p } ?: return@mapNotNull null) to (WeekHow.entries.find { it.wire == h.jsonPrimitive.content } ?: return@mapNotNull null) }.toMap()
        val all = o["changes"]?.jsonArray.orEmpty().mapNotNull { e -> e.jsonObject.run {
            fun text(key: String) = get(key)?.jsonPrimitive?.content.orEmpty()
            val c = WeekChange(text("id").toInt(), text("day").toLong(), WeekPart.entries.find { it.wire == text("part") } ?: return@mapNotNull null, text("idea"), text("own"), text("kept") == "true", text("note"))
            // An idea that a later version no longer has can't be shown.
            c.takeIf { it.own.isNotEmpty() || Week.idea(it.idea) != null }
        } }
        how = hows; changes = all; let = o["let"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content }
    }
}

/** One small change to a [part] of the week. [todo] is what to do, and [say] something to say along the way. It suits those who live in one of [where]. */
data class WeekIdea(val id: String, val part: WeekPart, val where: Set<Living>, val todo: Line, val say: Line)

/** Small changes that let an ordinary week be lived in the language, part by part. The learner chooses which, and nothing is scored. */
object Week {
    /** The page with the whole week, or with one part of it by its [WeekPart.wire]. */
    const val PAGE = "week"
    /** The page with one change the learner has chosen, by its id. */
    const val ONE = "change"
    /** How many changes someone tries at a time. */
    const val AT_ONCE = 3

    fun idea(id: String) = IDEAS.find { it.id == id }

    private val A = Living.AMONG; private val N = Living.NEAR; private val F = Living.FAR
    private val HOME = WeekPart.HOME; private val WORK = WeekPart.WORK; private val FREE = WeekPart.FREE
    private val FRIENDS = WeekPart.FRIENDS; private val FAITH = WeekPart.FAITH; private val MEDIA = WeekPart.MEDIA
    private fun idea(id: String, part: WeekPart, vararg where: Living, todo: Line, say: Line) = WeekIdea(id, part, where.toSet(), todo, say)

    /** The easiest first in each part. An id is never used again for another idea. */
    val IDEAS: List<WeekIdea> = listOf(
        idea("home-meal", HOME, A, N, F, todo = Line("ہر روز ایک کھانا ایسا رکھیے جس میں سب بس یہی زبان بولیں۔", "हर रोज़ एक खाना ऐसा रखिए जिसमें सब बस यही भाषा बोलें।", "har roz ek khaana aisa rakhiye jis mein sab bas yahi zabaan bolen.", "Choose one meal a day at which everyone speaks only the language."),
            say = Line("کھانا تیار ہے، سب آ جائیے۔", "खाना तैयार है, सब आ जाइए।", "khaana taiyaar hai, sab aa jaaiye.", "Food's ready, come along everyone.")),
        idea("home-aloud", HOME, A, N, F, todo = Line("کھانا پکاتے یا صفائی کرتے ہوئے، جو کر رہے ہوں اسے بول کر بتائیے۔", "खाना पकाते या सफ़ाई करते हुए, जो कर रहे हों उसे बोलकर बताइए।", "khaana pakaate ya safaai karte hue, jo kar rahe hon use bol kar bataaiye.", "While you cook or tidy up, say aloud what you're doing."),
            say = Line("اب میں پیاز کاٹ {رہا/رہی} ہوں۔", "अब मैं प्याज़ काट {रहा/रही} हूँ।", "ab main pyaaz kaat {raha/rahi} hoon.", "Now I'm chopping the onions.")),
        idea("home-list", HOME, A, N, F, todo = Line("گھر کے سامان کی فہرست اسی زبان میں لکھ کر باورچی خانے میں لگائیے۔", "घर के सामान की सूची इसी भाषा में लिखकर रसोई में लगाइए।", "ghar ke saamaan ki fehrist isi zabaan mein likh kar baawarchi khaane mein lagaaiye.", "Keep the shopping list in the kitchen in the language."),
            say = Line("دودھ ختم ہو گیا ہے، لکھ دیجیے۔", "दूध ख़त्म हो गया है, लिख दीजिए।", "doodh khatm ho gaya hai, likh deejiye.", "The milk has run out, please write it down.")),
        idea("home-door", HOME, A, todo = Line("جو لوگ روز گھر پر یا عمارت میں آتے ہیں، جیسے چوکیدار یا سبزی والے، ان سے دو منٹ بات کیجیے۔", "जो लोग रोज़ घर पर या इमारत में आते हैं, जैसे चौकीदार या सब्ज़ीवाले, उनसे दो मिनट बात कीजिए।", "jo log roz ghar par ya imaarat mein aate hain, jaise chaukidaar ya sabzi waale, un se do minute baat keejiye.", "Talk for two minutes with someone who comes to the house or the building every day, such as the guard or the vegetable seller."),
            say = Line("آج آپ کا دن کیسا رہا؟", "आज आपका दिन कैसा रहा?", "aaj aap ka din kaisa raha?", "How was your day today?")),
        idea("home-guest", HOME, A, N, todo = Line("ہفتے میں ایک بار کسی بولنے والے کو گھر بلائیے، اور جب تک وہ رہیں، یہی زبان بولیے۔", "हफ़्ते में एक बार किसी बोलनेवाले को घर बुलाइए, और जब तक वे रहें, यही भाषा बोलिए।", "hafte mein ek baar kisi bolne waale ko ghar bulaaiye, aur jab tak vo rahen, yahi zabaan boliye.", "Once a week, have a speaker round, and keep to the language until they leave."),
            say = Line("آج ہم گھر میں بس آپ کی زبان بولیں گے۔", "आज हम घर में बस आपकी भाषा बोलेंगे।", "aaj ham ghar mein bas aap ki zabaan bolenge.", "Today we'll speak only your language in the house.")),
        idea("home-dishes", HOME, N, F, todo = Line("برتن دھوتے وقت کسی بولنے والے کو فون کیجیے، ہر ہفتے اسی دن۔", "बर्तन धोते समय किसी बोलनेवाले को फ़ोन कीजिए, हर हफ़्ते उसी दिन।", "bartan dhote waqt kisi bolne waale ko fon keejiye, har hafte usi din.", "Ring a speaker while you wash the dishes, on the same day each week."),
            say = Line("میں برتن دھو {رہا/رہی} ہوں۔ آپ کیا کر رہے ہیں؟", "मैं बर्तन धो {रहा/रही} हूँ। आप क्या कर रहे हैं?", "main bartan dho {raha/rahi} hoon. aap kya kar rahe hain?", "I'm washing the dishes. What are you doing?")),
        idea("work-lunch", WORK, A, N, todo = Line("ہفتے میں ایک دن دوپہر کا کھانا ان کے ساتھ کھائیے جو یہ زبان بولتے ہیں۔", "हफ़्ते में एक दिन दोपहर का खाना उनके साथ खाइए जो यह भाषा बोलते हैं।", "hafte mein ek din dopahar ka khaana un ke saath khaaiye jo yeh zabaan bolte hain.", "Once a week, have lunch with the people who speak it."),
            say = Line("میرے لیے زبان مت بدلیے، میں سمجھ {لوں گا/لوں گی}۔", "मेरे लिए भाषा मत बदलिए, मैं समझ {लूँगा/लूँगी}।", "mere liye zabaan mat badaliye, main samajh {loonga/loongi}.", "Don't change language for me, I'll follow.")),
        idea("work-first", WORK, A, N, todo = Line("کام پر کسی ایک شخص کے ساتھ ہر بات چیت کے پہلے پانچ منٹ اسی زبان میں رکھیے۔", "काम पर किसी एक व्यक्ति के साथ हर बातचीत के पहले पाँच मिनट इसी भाषा में रखिए।", "kaam par kisi ek shakhs ke saath har baatcheet ke pehle paanch minute isi zabaan mein rakhiye.", "With one person at work, keep the first five minutes of every talk in the language."),
            say = Line("کام سے پہلے یہ بتائیے، چھٹی کیسی رہی؟", "काम से पहले यह बताइए, छुट्टी कैसी रही?", "kaam se pehle yeh bataaiye, chhutti kaisi rahi?", "Before we start work, tell me, how was your day off?")),
        idea("work-todo", WORK, A, N, F, todo = Line("دن بھر کے کاموں کی فہرست اسی زبان میں لکھیے۔", "दिन भर के कामों की सूची इसी भाषा में लिखिए।", "din bhar ke kaamon ki fehrist isi zabaan mein likhiye.", "Write your list of things to do for the day in the language."),
            say = Line("آج مجھے تین کام کرنے ہیں۔", "आज मुझे तीन काम करने हैं।", "aaj mujhe teen kaam karne hain.", "I have three things to do today.")),
        idea("work-term", WORK, A, N, F, todo = Line("ہر روز کسی بولنے والے سے اپنے کام کا ایک لفظ پوچھیے، سامنے یا پیغام میں۔", "हर रोज़ किसी बोलनेवाले से अपने काम का एक शब्द पूछिए, सामने या मैसेज में।", "har roz kisi bolne waale se apne kaam ka ek lafz poochhiye, saamne ya paighaam mein.", "Each day, ask a speaker for one word from your work, in person or in a message."),
            say = Line("آپ اپنے کام میں اسے کیا کہتے ہیں؟", "आप अपने काम में इसे क्या कहते हैं?", "aap apne kaam mein ise kya kehte hain?", "What do you call this in your work?")),
        idea("work-sitin", WORK, A, todo = Line("کسی ایسی میٹنگ یا کلاس میں بیٹھیے جو اسی زبان میں ہو، چاہے بس سننے کے لیے۔", "किसी ऐसी मीटिंग या क्लास में बैठिए जो इसी भाषा में हो, चाहे बस सुनने के लिए।", "kisi aisi meeting ya class mein baithiye jo isi zabaan mein ho, chaahe bas sunne ke liye.", "Sit in on a meeting or a class held in the language, even if only to listen."),
            say = Line("کیا میں بس سننے کے لیے بیٹھ {سکتا/سکتی} ہوں؟", "क्या मैं बस सुनने के लिए बैठ {सकता/सकती} हूँ?", "kya main bas sunne ke liye baith {sakta/sakti} hoon?", "May I sit in, just to listen?")),
        idea("work-break", WORK, N, F, todo = Line("کام کے بیچ کا ایک وقفہ اس زبان کی کوئی ریکارڈنگ سننے کے لیے رکھیے۔", "काम के बीच का एक ब्रेक इस भाषा की कोई रिकॉर्डिंग सुनने के लिए रखिए।", "kaam ke beech ka ek waqfa is zabaan ki koi recording sunne ke liye rakhiye.", "Keep one break in the working day for hearing a recording in the language."),
            say = Line("چلیے، پانچ منٹ آرام کرتے ہیں۔", "चलिए, पाँच मिनट आराम करते हैं।", "chaliye, paanch minute aaraam karte hain.", "Come on, let's rest for five minutes.")),
        idea("work-field", WORK, A, N, F, todo = Line("اپنے کام یا پڑھائی کے بارے میں اسی زبان میں کوئی چھوٹی سی چیز پڑھیے یا سنیے۔", "अपने काम या पढ़ाई के बारे में इसी भाषा में कोई छोटी सी चीज़ पढ़िए या सुनिए।", "apne kaam ya parhaai ke baare mein isi zabaan mein koi chhoti si cheez parhiye ya suniye.", "Read or hear something short in the language about your own work or studies."),
            say = Line("میں اسی کے بارے میں پڑھ {رہا/رہی} ہوں۔", "मैं इसी के बारे में पढ़ {रहा/रही} हूँ।", "main isi ke baare mein parh {raha/rahi} hoon.", "I'm reading about just this.")),
        idea("free-sport", FREE, A, N, todo = Line("جو کھیل آپ پہلے سے کھیلتے ہیں، اسے اب ان کے ساتھ کھیلیے جو یہ زبان بولتے ہیں۔", "जो खेल आप पहले से खेलते हैं, उसे अब उनके साथ खेलिए जो यह भाषा बोलते हैं।", "jo khel aap pehle se khelte hain, use ab un ke saath kheliye jo yeh zabaan bolte hain.", "Take a game or a sport you already play, and play it with people who speak the language."),
            say = Line("کیا آپ کو ایک اور کھلاڑی چاہیے؟", "क्या आपको एक और खिलाड़ी चाहिए?", "kya aap ko ek aur khilaari chaahiye?", "Do you need one more player?")),
        idea("free-recipe", FREE, A, N, F, todo = Line("ہفتے میں ایک بار اسی زبان کی کوئی ترکیب پڑھ کر یا دیکھ کر کھانا بنائیے۔", "हफ़्ते में एक बार इसी भाषा की कोई रेसिपी पढ़कर या देखकर खाना बनाइए।", "hafte mein ek baar isi zabaan ki koi tarkeeb parh kar ya dekh kar khaana banaaiye.", "Once a week, cook from a recipe or a video in the language."),
            say = Line("اس میں کتنا نمک ڈالنا ہے؟", "इसमें कितना नमक डालना है?", "is mein kitna namak daalna hai?", "How much salt goes in this?")),
        idea("free-lesson", FREE, A, N, todo = Line("جو کام آپ ہمیشہ سے سیکھنا چاہتے تھے، جیسے گانا یا سلائی، اسے اسی زبان کے استاد سے سیکھیے۔", "जो काम आप हमेशा से सीखना चाहते थे, जैसे गाना या सिलाई, उसे इसी भाषा के उस्ताद से सीखिए।", "jo kaam aap hamesha se seekhna chaahte the, jaise gaana ya silaai, use isi zabaan ke ustaad se seekhiye.", "Learn something you've always wanted to, such as singing or sewing, from someone who teaches it in the language."),
            say = Line("میں شروع سے سیکھنا {چاہتا/چاہتی} ہوں۔", "मैं शुरू से सीखना {चाहता/चाहती} हूँ।", "main shuru se seekhna {chaahta/chaahti} hoon.", "I want to learn from the beginning.")),
        idea("free-errand", FREE, A, N, todo = Line("جو کام آپ اکیلے کرتے ہیں، جیسے بازار جانا، اس میں کسی بولنے والے کو ساتھ لے لیجیے۔", "जो काम आप अकेले करते हैं, जैसे बाज़ार जाना, उसमें किसी बोलनेवाले को साथ ले लीजिए।", "jo kaam aap akele karte hain, jaise baazaar jaana, us mein kisi bolne waale ko saath le leejiye.", "Take a speaker along on something you usually do alone, such as going to the market."),
            say = Line("میں بازار جا {رہا/رہی} ہوں، آپ بھی چلیں گے؟", "मैं बाज़ार जा {रहा/रही} हूँ, आप भी चलेंगे?", "main baazaar ja {raha/rahi} hoon, aap bhi chalenge?", "I'm going to the market, will you come too?")),
        idea("free-hobby", FREE, A, N, F, todo = Line("اپنے شوق کے بارے میں اس زبان میں ڈھونڈیے: کوئی ویڈیو، کوئی صفحہ یا کوئی گروپ۔", "अपने शौक़ के बारे में इस भाषा में ढूँढिए: कोई वीडियो, कोई पेज या कोई ग्रुप।", "apne shauq ke baare mein is zabaan mein dhoondhiye: koi video, koi page ya koi group.", "Look for your hobby in the language: a video, a page or a group."),
            say = Line("یہ کیسے بنتا ہے؟", "यह कैसे बनता है?", "yeh kaise banta hai?", "How is this made?")),
        idea("free-walk", FREE, A, N, F, todo = Line("ٹہلتے وقت اس زبان کی کوئی ریکارڈنگ سنیے، اور پھر جو سمجھ میں آیا وہ خود کو سنائیے۔", "टहलते समय इस भाषा की कोई रिकॉर्डिंग सुनिए, और फिर जो समझ में आया वह ख़ुद को सुनाइए।", "tahalte waqt is zabaan ki koi recording suniye, aur phir jo samajh mein aaya vo khud ko sunaaiye.", "Hear a recording in the language on a walk, then tell yourself what you understood."),
            say = Line("انھوں نے کہا کہ وہ گاؤں میں رہتے تھے۔", "उन्होंने कहा कि वे गाँव में रहते थे।", "unhon ne kaha ke vo gaaon mein rehte the.", "They said they used to live in a village.")),
        idea("friends-one", FRIENDS, A, N, todo = Line("کوئی ایک دوست چنیے جس کے ساتھ آپ بس یہی زبان بولیں گے، اور انھیں بتا دیجیے۔", "कोई एक दोस्त चुनिए जिसके साथ आप बस यही भाषा बोलेंगे, और उन्हें बता दीजिए।", "koi ek dost chuniye jis ke saath aap bas yahi zabaan bolenge, aur unhen bata deejiye.", "Choose one friend with whom you'll speak only the language, and tell them so."),
            say = Line("آج سے ہم بس آپ کی زبان میں بات کریں گے۔", "आज से हम बस आपकी भाषा में बात करेंगे।", "aaj se ham bas aap ki zabaan mein baat karenge.", "From today we'll talk only in your language.")),
        idea("friends-text", FRIENDS, A, N, F, todo = Line("کسی ایک دوست کو اب سے اسی زبان میں لکھیے، چاہے ایک ہی جملہ ہو۔", "किसी एक दोस्त को अब से इसी भाषा में लिखिए, चाहे एक ही वाक्य हो।", "kisi ek dost ko ab se isi zabaan mein likhiye, chaahe ek hi jumla ho.", "From now on, write to one friend in the language, even if it's a single sentence."),
            say = Line("آج آپ کی یاد آئی۔ کیا حال ہے؟", "आज आपकी याद आई। क्या हाल है?", "aaj aap ki yaad aai. kya haal hai?", "I thought of you today. How are things?")),
        idea("friends-along", FRIENDS, A, N, todo = Line("اپنے ملک کے دوستوں کے ساتھ باہر جائیں تو کسی بولنے والے کو بھی بلائیے۔", "अपने देश के दोस्तों के साथ बाहर जाएँ तो किसी बोलनेवाले को भी बुलाइए।", "apne mulk ke doston ke saath baahar jaaen to kisi bolne waale ko bhi bulaaiye.", "When you go out with friends from your own country, ask a speaker along."),
            say = Line("ہم سب کھانے جا رہے ہیں، آپ بھی آئیے۔", "हम सब खाने जा रहे हैं, आप भी आइए।", "ham sab khaane ja rahe hain, aap bhi aaiye.", "We're all going out to eat, do come too.")),
        idea("friends-yes", FRIENDS, A, N, todo = Line("کوئی بلائے تو ہاں کہیے، اور دن ان کے حساب سے گزاریے، اپنے حساب سے نہیں۔", "कोई बुलाए तो हाँ कहिए, और दिन उनके हिसाब से गुज़ारिए, अपने हिसाब से नहीं।", "koi bulaae to haan kahiye, aur din un ke hisaab se guzaariye, apne hisaab se nahin.", "Say yes when somebody invites you, and spend the day their way rather than yours."),
            say = Line("ضرور، میں {آؤں گا/آؤں گی}۔ کیا کچھ لے کر آؤں؟", "ज़रूर, मैं {आऊँगा/आऊँगी}। क्या कुछ लेकर आऊँ?", "zaroor, main {aaoonga/aaoongi}. kya kuchh le kar aaoon?", "Of course I'll come. Shall I bring something?")),
        idea("friends-voice", FRIENDS, N, F, todo = Line("کسی بولنے والے کے ساتھ ہر روز ایک صوتی پیغام کا لین دین کیجیے: کیا دیکھا، کیا کھایا۔", "किसी बोलनेवाले के साथ हर रोज़ एक वॉइस मैसेज का लेन-देन कीजिए: क्या देखा, क्या खाया।", "kisi bolne waale ke saath har roz ek voice message ka len den keejiye: kya dekha, kya khaaya.", "Swap one voice message a day with a speaker: what you saw, what you ate."),
            say = Line("آج میں نے ایک نئی چیز کھائی۔", "आज मैंने एक नई चीज़ खाई।", "aaj main ne ek nai cheez khaai.", "Today I ate something new.")),
        idea("friends-learner", FRIENDS, A, N, F, todo = Line("کسی اور سیکھنے والے کے ساتھ ہر ہفتے آدھا گھنٹہ بس یہی زبان بولیے۔", "किसी और सीखनेवाले के साथ हर हफ़्ते आधा घंटा बस यही भाषा बोलिए।", "kisi aur seekhne waale ke saath har hafte aadha ghanta bas yahi zabaan boliye.", "Speak only the language for half an hour a week with another learner."),
            say = Line("غلطی ہو جائے تو کوئی بات نہیں۔", "ग़लती हो जाए तो कोई बात नहीं।", "ghalti ho jaae to koi baat nahin.", "It doesn't matter if we make mistakes.")),
        idea("friends-ask", FRIENDS, A, N, F, todo = Line("جن سے پچھلی بار بات ہوئی تھی، انھیں فون کیجیے اور ان کی بتائی ہوئی کسی بات کا حال پوچھیے۔", "जिनसे पिछली बार बात हुई थी, उन्हें फ़ोन कीजिए और उनकी बताई हुई किसी बात का हाल पूछिए।", "jin se pichhli baar baat hui thi, unhen fon keejiye aur un ki bataai hui kisi baat ka haal poochhiye.", "Ring the person you last talked to, and ask how something they told you about has turned out."),
            say = Line("آپ نے پچھلی بار جو بتایا تھا، اس کا کیا ہوا؟", "आपने पिछली बार जो बताया था, उसका क्या हुआ?", "aap ne pichhli baar jo bataaya tha, us ka kya hua?", "What happened about what you told me last time?")),
        idea("faith-gather", FAITH, A, N, todo = Line("اگر آپ عبادت کے لیے جاتے ہیں تو مہینے میں ایک بار وہاں جائیے جہاں سب کچھ اسی زبان میں ہو۔", "अगर आप पूजा या प्रार्थना के लिए जाते हैं तो महीने में एक बार वहाँ जाइए जहाँ सब कुछ इसी भाषा में हो।", "agar aap ibaadat ke liye jaate hain to maheene mein ek baar vahaan jaaiye jahaan sab kuchh isi zabaan mein ho.", "If you go to worship, go once a month where it's all in the language."),
            say = Line("یہاں لوگ کس وقت آتے ہیں؟", "यहाँ लोग किस समय आते हैं?", "yahaan log kis waqt aate hain?", "What time do people come here?")),
        idea("faith-verse", FAITH, A, N, F, todo = Line("جو دعا یا گیت آپ کو پہلے سے یاد ہے، اسے اس زبان میں بھی یاد کیجیے۔", "जो दुआ या गीत आपको पहले से याद है, उसे इस भाषा में भी याद कीजिए।", "jo dua ya geet aap ko pehle se yaad hai, use is zabaan mein bhi yaad keejiye.", "Take a prayer or a hymn you know by heart, and learn it in the language too."),
            say = Line("یہ دعا آپ کی زبان میں کیسے پڑھتے ہیں؟", "यह दुआ आपकी भाषा में कैसे पढ़ते हैं?", "yeh dua aap ki zabaan mein kaise parhte hain?", "How do you say this prayer in your language?")),
        idea("faith-festival", FAITH, A, N, F, todo = Line("کسی سے پوچھیے کہ ان کے گھر میں کوئی تہوار کیسے منایا جاتا ہے۔", "किसी से पूछिए कि उनके घर में कोई त्योहार कैसे मनाया जाता है।", "kisi se poochhiye ke un ke ghar mein koi tyohaar kaise manaaya jaata hai.", "Ask somebody how a festival is kept in their home."),
            say = Line("آپ کے گھر میں یہ دن کیسے مناتے ہیں؟", "आपके घर में यह दिन कैसे मनाते हैं?", "aap ke ghar mein yeh din kaise manaate hain?", "How do you celebrate this day in your home?")),
        idea("faith-song", FAITH, A, N, F, todo = Line("ہر ہفتے ایک قوالی، بھجن یا کوئی اور مذہبی گیت سنیے اور اس کا مطلب معلوم کیجیے۔", "हर हफ़्ते एक क़व्वाली, भजन या कोई और धार्मिक गीत सुनिए और उसका मतलब मालूम कीजिए।", "har hafte ek qawwali, bhajan ya koi aur mazhabi geet suniye aur us ka matlab maaloom keejiye.", "Each week, hear a qawwali, a bhajan or another song of faith, and find out what it says."),
            say = Line("اس گیت کا مطلب کیا ہے؟", "इस गीत का मतलब क्या है?", "is geet ka matlab kya hai?", "What does this song mean?")),
        idea("faith-serve", FAITH, A, N, todo = Line("کسی عبادت گاہ میں جہاں سب مل کر کھانا بناتے یا صفائی کرتے ہوں، ہاتھ بٹائیے۔", "किसी मंदिर, गुरुद्वारे या दरगाह में जहाँ सब मिलकर खाना बनाते या सफ़ाई करते हों, हाथ बँटाइए।", "kisi ibaadatgaah mein jahaan sab mil kar khaana banaate ya safaai karte hon, haath bataaiye.", "Help out at a place of worship where people cook or clean together."),
            say = Line("میرے لیے کیا کام ہے؟", "मेरे लिए क्या काम है?", "mere liye kya kaam hai?", "What is there for me to do?")),
        idea("faith-hope", FAITH, A, N, F, todo = Line("کسی بولنے والے دوست سے ہر ہفتے پوچھیے کہ انھیں کس بات سے ہمت ملی، اور اپنی بات بھی بتائیے۔", "किसी बोलनेवाले दोस्त से हर हफ़्ते पूछिए कि उन्हें किस बात से हिम्मत मिली, और अपनी बात भी बताइए।", "kisi bolne waale dost se har hafte poochhiye ke unhen kis baat se himmat mili, aur apni baat bhi bataaiye.", "Each week, ask a friend who speaks it what gave them strength, and tell them what gave you some."),
            say = Line("اس ہفتے آپ کو کس بات سے ہمت ملی؟", "इस हफ़्ते आपको किस बात से हिम्मत मिली?", "is hafte aap ko kis baat se himmat mili?", "What gave you strength this week?")),
        idea("media-news", MEDIA, A, N, F, todo = Line("ہر روز کی خبریں سب سے پہلے اسی زبان میں سنیے، چاہے بس سرخیاں ہوں۔", "हर रोज़ की ख़बरें सबसे पहले इसी भाषा में सुनिए, चाहे बस सुर्ख़ियाँ हों।", "har roz ki khabren sab se pehle isi zabaan mein suniye, chaahe bas surkhiyaan hon.", "Hear the day's news in the language first, even if it's only the headlines."),
            say = Line("آج کی سب سے بڑی خبر کیا ہے؟", "आज की सबसे बड़ी ख़बर क्या है?", "aaj ki sab se bari khabar kya hai?", "What's the biggest news today?")),
        idea("media-songs", MEDIA, A, N, F, todo = Line("کوئی ایک سفر یا کام چنیے جس میں آپ بس اسی زبان کے گانے سنیں گے۔", "कोई एक सफ़र या काम चुनिए जिसमें आप बस इसी भाषा के गाने सुनेंगे।", "koi ek safar ya kaam chuniye jis mein aap bas isi zabaan ke gaane sunenge.", "Choose one journey or chore during which you'll play only songs in the language."),
            say = Line("یہ گانا کس نے گایا ہے؟", "यह गाना किसने गाया है?", "yeh gaana kis ne gaaya hai?", "Who sang this song?")),
        idea("media-series", MEDIA, A, N, F, todo = Line("اس زبان کا کوئی ایک ڈراما چنیے اور ہر شام اس کی ایک قسط دیکھیے۔", "इस भाषा का कोई एक सीरियल चुनिए और हर शाम उसकी एक कड़ी देखिए।", "is zabaan ka koi ek drama chuniye aur har shaam us ki ek qist dekhiye.", "Choose one series in the language, and watch an episode every evening."),
            say = Line("آپ کے خیال میں آگے کیا ہوگا؟", "आपके ख़याल में आगे क्या होगा?", "aap ke khayaal mein aage kya hoga?", "What do you think will happen next?")),
        idea("media-subtitles", MEDIA, A, N, F, todo = Line("فلم کے پہلے دس منٹ سب ٹائٹل کے بغیر دیکھیے، یا سب ٹائٹل اسی زبان میں رکھیے۔", "फ़िल्म के पहले दस मिनट सबटाइटल के बिना देखिए, या सबटाइटल इसी भाषा में रखिए।", "film ke pehle das minute subtitle ke baghair dekhiye, ya subtitle isi zabaan mein rakhiye.", "Watch the first ten minutes of a film without subtitles, or with them in the language."),
            say = Line("ایک منٹ، یہ بات پھر سے سنتے ہیں۔", "एक मिनट, यह बात फिर से सुनते हैं।", "ek minute, yeh baat phir se sunte hain.", "One moment, let's hear that again.")),
        idea("media-match", MEDIA, A, N, todo = Line("میچ، فلم یا ڈراما وہاں دیکھیے جہاں دوسرے لوگ بھی ساتھ دیکھ رہے ہوں۔", "मैच, फ़िल्म या सीरियल वहाँ देखिए जहाँ दूसरे लोग भी साथ देख रहे हों।", "match, film ya drama vahaan dekhiye jahaan doosre log bhi saath dekh rahe hon.", "Watch a match, a film or a series where other people are watching too."),
            say = Line("اب تک کیا ہوا؟", "अब तक क्या हुआ?", "ab tak kya hua?", "What's happened so far?")),
        idea("media-childhood", MEDIA, A, N, F, todo = Line("کسی سے پوچھیے کہ وہ بچپن میں کیا دیکھتے یا سنتے تھے، پھر وہی چیز ڈھونڈ کر دیکھیے۔", "किसी से पूछिए कि वे बचपन में क्या देखते या सुनते थे, फिर वही चीज़ ढूँढकर देखिए।", "kisi se poochhiye ke vo bachpan mein kya dekhte ya sunte the, phir vahi cheez dhoondh kar dekhiye.", "Ask someone what they watched or listened to as a child, then find it and try it yourself."),
            say = Line("بچپن میں آپ کیا دیکھتے تھے؟", "बचपन में आप क्या देखते थे?", "bachpan mein aap kya dekhte the?", "What did you watch as a child?")))
}
