package app.guftagu

/** A form the learner tried for and missed. [said] is how they'd say it now, in their own words, or empty when it stopped them while listening. [times] is how often, and [day] when it last happened. */
data class Reach(val form: String, val said: String, val times: Int, val day: Long)

/**
 * Finds the forms of real.txt that a learner reaches for: each line they write as something to say better ([Telling.fixes]) is one they tried to say and couldn't,
 * and so is each sentence that a speaker would put another way ([Telling.said]).
 * Forms from [Frames] that stopped them while listening come after those. Working through a form's real lines settles what came before it.
 */
object Reaches {
    /** The words of [text] with single spaces around each, and with spellings that people mix made the same. */
    private fun plain(text: String): String {
        val out = StringBuilder(" ")
        for (c in text.lowercase()) when (c) {
            in '\u0958'..'\u095f' -> out.append("कखगजडढफय"[c - '\u0958'])
            '\u093c', '\u200b', '\u200c', '\u200d', '\u0651', '\u064b' -> {}
            '\u0901' -> out.append('\u0902')
            '\u064a', '\u0649' -> out.append('ی')
            '\u0643' -> out.append('ک')
            else -> if (c.isLetterOrDigit() || c in '\u0900'..'\u0963' || c in '\u064b'..'\u065f') out.append(c) else if (out.last() != ' ') out.append(' ')
        }
        return if (out.last() == ' ') out.toString() else out.append(' ').toString()
    }

    /** One pattern for each script, all between spaces. */
    private fun form(hi: String, ur: String, ro: String) = listOf(hi, ur, ro).map { Regex(" (?:$it)(?= )") }

    private const val STEMS_HI = "जा|आ|ले|दे|देख|बना|पूछ|सुन|बैठ|मिल|हो|सोच|छोड|खा|पी|उठ|बता|पढ|लिख|घूम|डाल|निकाल|खरीद|सो|नहा|खेल|बोल|कह|पहुंच|लौट|मिला|पका|काट|धो|रख|चल|उतर|चढ|समझ|भर|बुला|पहन|लगा|रुक|भेज"
    private const val STEMS_UR = "جا|آ|لے|دے|دیکھ|بنا|پوچھ|سن|بیٹھ|مل|ہو|سوچ|چھوڑ|کھا|پی|اٹھ|بتا|پڑھ|لکھ|گھوم|ڈال|نکال|خرید|سو|نہا|کھیل|بول|کہہ|پہنچ|لوٹ|ملا|پکا|کاٹ|دھو|رکھ|چل|اتر|چڑھ|سمجھ|بھر|بلا|پہن|لگا|رک|بھیج"
    private const val STEMS_RO = "jaa?|aa?|le|de|dekh|banaa?|poo?chh?|puchh?|sun|baith|mil|ho|soch|chh?od|khaa?|pee|pi|uth|bataa?|padh|likh|ghoo?m|ghum|daa?l|nikaa?l|kharee?d|kharid|so|nahaa?|khel|bol|keh|kah|pahunch|lau?t|kaa?t|dho|rakh|chal|utar|chadh|samajh|bhar|bulaa?|pahan|lagaa?|ruk|bhej"

    /** By the id of the form. "hum" for "I" isn't here, since nothing in one line tells it from "hum" for "we". */
    private val FORMS: Map<String, List<Regex>> = mapOf(
        "ne" to form("(?:मैं|तुम|तू|उस|इस|उन्हों|इन्हों|हम|आप|किस|जिस)?ने", "نے|(?:میں|تم|اس|انہوں|ہم|آپ|کس|جس)نے", "ne|mai?n?ne|mene|usne|isne|unho+n?ne|inho+n?ne|h[au]mne|aapne|tumne|kisne|jisne"),
        "need" to form("चाहि[एय]े?|पड(?:ा|ी|े|ता|ती|ते|ेगा|ेगी|ेंगे|ेंगी)", "چاہی[ےئ]ے?|چاہئے|پڑ(?:ا|ی|ے|تا|تی|تے|یں|ےگا)", "chaa?hiy?ey?|pad(?:a|i|e|ta|ti|te|ega|egi|enge|engi)"),
        "can" to form("सक(?:ता|ती|ते|ा|ी|े|ूं|ूंगा|ूंगी|ेगा|ेगी|ेंगे)|पा(?:या|यी|ई|ए|ये|ता|ती|ते|ऊंगा|ऊंगी|एगा|एगी|एंगे|येगा|येंगे)", "سک(?:تا|تی|تے|ا|ی|ے|وں|یں)|پا(?:یا|ئی|ئے|تا|تی|تے|ؤں|ئیں)", "sak(?:ta|ti|te|a|i|e|oon|un|unga|ungi|oonga|oongi|ega|egi|enge)|paa?(?:ya|yi|ye|ta|ti|te|yega|yegi|yenge|oonga|oongi|unga|ungi|ega|enge)"),
        "do" to form("(?:कर|लिख|बता|पढ|देख|रख|भेज|बना|बुला|समझा|सुना|खोल|दिखा|ला|छोड) (?:दीजि\\S+|दि[यए]\\S*|दी|दो|दूं|दूंगा|दूंगी|दे|देगा|देगी|देंगे|देंगी|देना|लीजि\\S+|लि[यए]\\S*|ली|लो|लूं|लूंगा|लूंगी|लेगा|लेगी|लेंगे|लेंगी|लेना)",
            "(?:کر|لکھ|بتا|پڑھ|دیکھ|رکھ|بھیج|بنا|بلا|سمجھا|سنا|کھول|دکھا|لا|چھوڑ) (?:دیجی\\S+|دیا|دی|دیے|دئے|دو|دوں|دے|دیں|دینا|لیجی\\S+|لیا|لی|لیے|لئے|لو|لوں|لیں|لینا)",
            "(?:kar|likh|bataa?|padh|dekh|rakh|bhej|banaa?|bulaa?|samjhaa?|sunaa?|khol|dikhaa?|laa?|chh?od) (?:d(?:ee|i)jiy?ey?|diy[ae]|di|do|doon|dun|d(?:oo|u)ng[ai]|dega|degi|denge|dena|l(?:ee|i)jiy?ey?|liy[ae]|li|lo|loon|lun|l(?:oo|u)ng[ai]|lega|legi|lenge|lena)"),
        "used" to form("\\S+(?:ता था|ते थे|ती थी|ती थीं)", "\\S+(?:تا تھا|تے تھے|تی تھی|تی تھیں)", "\\S+(?:ta tha|te the|ti thi|ti thin|taa thaa)"),
        "if" to form("अगर|जब (?:\\S+ )+तो", "اگر|جب (?:\\S+ )+تو", "agar|jab (?:\\S+ )+to"),
        "mereko" to form("(?:मेरे|तेरे|अपने) ?को", "(?:میرے|تیرے|اپنے) ?کو", "(?:mere|tere|apne) ?ko"),
        "karke" to form("\\S* ?(?:कर ?के)|(?:$STEMS_HI) ?(?:कर|के)", "\\S* ?(?:کر ?کے)|(?:$STEMS_UR) ?(?:کر|کے)", "\\S* ?(?:kar ?ke)|(?:$STEMS_RO) ?(?:kar|ke)"),
        "waala" to form("\\S*वाल[ाेी]", "\\S*وال[اےی]", "\\S*[wv]aa?l(?:a|aa|e|i|ee)"),
        "lagna" to form("लग(?:ता|ती|ते|ा|ी|े|ेगा|ेगी|ेंगे|ेंगी|ने|ना)|लग (?:रहा|रही|रहे|गया|गई|गए|जा\\S*)", "لگ(?:تا|تی|تے|ا|ی|ے|یں|نے|نا)|لگ (?:رہا|رہی|رہے|گیا|گئی|گئے|جا\\S*)", "lag(?:ta|ti|te|aa?|i|e|ega|egi|enge|engi|ne|na)|lag (?:rah[aie]|gay[aie]|ja\\S*)"),
        "milna" to form("मिल(?:ता|ती|ते|ा|ी|े|ेगा|ेगी|ेंगे|ेंगी|ना)|मिल (?:रहा|रही|रहे|गया|गई|गए|जा\\S*|सक\\S*|पा\\S*)", "مل(?:تا|تی|تے|ا|ی|ے|یں|نا)|مل (?:رہا|رہی|رہے|گیا|گئی|گئے|جا\\S*|سک\\S*|پا\\S*)", "mil(?:ta|ti|te|aa?|i|e|ega|egi|enge|engi|na)|mil (?:rah[aie]|gay[aie]|ja\\S*|sak\\S*|paa\\S*)"),
        "jo" to form("जो|जिस(?:ने|का|के|की|को|से|में|पर|े)?|जिन(?:का|के|की|को|से|में|पर|्हें|्होंने)?", "جو|جس(?:نے|کا|کے|کی|کو|سے|میں|پر|ے)?|جن(?:ہیں|ہوں|کا|کے|کی|کو)?", "jo|jis(?:ne|ka|ke|ki|ko|se|mein|me|par|e)?|jin(?:ka|ke|ki|ko|se|hen|hein|honne)?"),
        "karwaana" to form("(?:कर|बन|सिल|कट|धुल|मंग|बुल|लग|भिज|रख|भर|खुल|दिल|लिख|पक|निकल|छप|बंध|पढ)वा\\S*|करा(?:ना|नी|ने|या|ई|ए|ऊंगा|ऊंगी|एंगे|ता|ती|ते)?", "(?:کر|بن|سل|کٹ|دھل|منگ|بل|لگ|بھج|رکھ|بھر|کھل|دل|لکھ|پک|نکل|چھپ|بندھ|پڑھ)وا\\S*|کرا(?:نا|نی|نے|یا|ئی|ئے|ؤں|ئیں|تا|تی|تے)?", "(?:kar|ban|sil|kat|dhul|mang|bul|lag|bhij|rakh|bhar|khul|dil|likh|pak|nikal|chh?ap|bandh|padh)[wv]aa?\\S*|karaa?(?:na|ni|ne|ya|yi|ye|ta|ti|te|yenge|oonga|oongi)"),
    )

    /** The forms that can be found in what a learner writes. */
    val found: Set<String> get() = FORMS.keys

    /** The forms used in [text], which may be in any script. */
    fun uses(text: String): Set<String> { val p = plain(text); return FORMS.filterValues { l -> l.any { it.containsMatchIn(p) } }.keys }

    private class Miss(val of: Telling, val said: String, val day: Long, val forms: Set<String>)
    /** What [store]'s learner tried for and missed since they last worked through that form, the most often missed first. Only [forms] count. */
    fun of(store: Store, forms: Collection<String>): List<Reach> {
        fun open(form: String, t: Telling, day: Long): Boolean { val done = store.finished["form:$form"] ?: return true; return day > done || day == done && t.round == "form-$form" }
        // A sentence may be gone through long after it was said, and written down as a thing to mend as well; it still counts once.
        val missed = store.told.values.flatMap { t -> (t.fixes.map { Miss(t, it, t.day, uses(it)) } + t.said.filter { it.theirs !in t.fixes }.map { Miss(t, it.theirs, maxOf(t.day, it.day), Sentences.missed(it)) })
            .flatMap { m -> m.forms.filter { it in forms && open(it, t, m.day) }.map { it to m } } }
        val tried = missed.groupBy({ it.first }, { it.second }).map { (form, l) -> val last = l.maxWith(compareBy({ it.of.id }, { it.day })); Reach(form, last.said, l.size, last.day) }
            .sortedWith(compareBy({ -it.times }, { -it.day }, { it.form }))
        val heard = forms.filter { f -> tried.none { it.form == f } }.mapNotNull { f -> store.finished["need-frame:$f"]?.takeIf { it > (store.finished["form:$f"] ?: -1L) }?.let { Reach(f, "", 1, it) } }
        return tried + heard.sortedWith(compareBy({ -it.day }, { it.form }))
    }
}
