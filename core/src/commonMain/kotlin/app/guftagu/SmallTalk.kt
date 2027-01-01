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
    val QUESTIONS: Map<String, Line> by lazy { SITTINGS.of("small talk").map { it[0] to it.line(1) }.also { l -> check(l.map { it.first }.distinct().size == l.size) }.toMap() }
}
