package app.guftagu

/**
 * Pure-Kotlin bidirectional script converter (Devanagari <-> Urdu -> Roman) and Dictionary linker
 * for offline nurturer life stories and learner-imported audio transcripts.
 */
object ScriptLink {
    private val DEVA_TOKEN = Regex("[\u0900-\u0963\u0970-\u097F]+|[^\u0900-\u0963\u0970-\u097F]+")
    private val DEVA_WORD = Regex("^[\u0900-\u0963\u0970-\u097F]+$")
    private val UR_TOKEN = Regex("[\u0621-\u06D3\u064B-\u065F\u0670]+|[^\u0621-\u06D3\u064B-\u065F\u0670]+")
    private val UR_WORD = Regex("^[\u0621-\u06D3\u064B-\u065F\u0670]+$")
    private val WS = Regex("\\S+")

    // Everyday Devanagari -> Urdu spellings ported from tools/library/nastaliq.py.
    private val SURE_HI_TO_UR = mapOf(
        "कि" to "کہ", "न" to "نہ", "ना" to "نا", "यह" to "یہ", "ये" to "یہ",
        "वह" to "وہ", "वो" to "وہ", "वे" to "وہ", "है" to "ہے", "हैं" to "ہیں",
        "हूँ" to "ہوں", "हों" to "ہوں", "हो" to "ہو", "में" to "میں", "मैं" to "میں",
        "से" to "سے", "तो" to "تو", "भी" to "بھی", "ही" to "ہی", "और" to "اور",
        "को" to "کو", "का" to "کا", "के" to "کے", "की" to "کی", "ने" to "نے",
        "पर" to "پر", "पे" to "پہ", "छह" to "چھ", "छः" to "چھ", "इन्हों" to "انہوں",
        "उन्हों" to "انہوں", "जिन्हों" to "جنہوں", "रुपए" to "روپے", "रुपये" to "روپے",
        "उन्हें" to "انہیں", "इन्हें" to "انہیں", "दें" to "دیں", "होगा" to "ہوگا",
        "होगी" to "ہوگی", "होंगे" to "ہوں گے", "होंगी" to "ہوں گی", "लीजिए" to "لیجیے",
        "दीजिए" to "دیجیے", "कीजिए" to "کیجیے", "पीजिए" to "پیجیے", "कहिए" to "کہیے",
        "रहिए" to "رہیے", "बताइए" to "بتائیے", "बताईए" to "بتائیے", "आइए" to "آئیے",
        "आईए" to "آئیے", "जाइए" to "جائیے", "जाईए" to "جائیے", "सुनाइए" to "سنائیے",
        "आजकल" to "آج کل", "यानी" to "یعنی", "यानि" to "یعنی", "लगभग" to "لگ بھگ",
        "आसपास" to "آس پاس", "देखभाल" to "دیکھ بھال", "बेहद" to "بے حد", "एकदम" to "ایک دم",
        "सही" to "صحیح", "पता" to "پتا", "सिनेमा" to "سنیما", "स्टेशन" to "اسٹیشن",
        "ज्यादा" to "زیادہ", "ज़्यादा" to "زیادہ", "जगह" to "جگہ", "तरह" to "طرح",
        "वजह" to "وجہ", "हाँ" to "ہاں", "हां" to "ہاں", "जी" to "جی", "गए" to "گئے",
        "गई" to "گئی", "लिए" to "لیے", "चाहिए" to "چاہیے", "कोई" to "کوئی", "हुए" to "ہوئے",
        "हुई" to "ہوئی", "किए" to "کیے", "दिए" to "دیے", "ली" to "لی", "इसीलिए" to "اسی لیے",
        "खरीदा" to "خریدا", "खरीदना" to "خریدنا", "खरीदने" to "خریدنے", "खरीदी" to "خریدی",
        "खरीद" to "خرید", "मोहल्ले" to "محلے", "चाय" to "چائے", "घर" to "گھر",
        "बाजार" to "بازار", "बाज़ार" to "بازار", "स्कूल" to "اسکول", "अच्छा" to "اچھا",
        "अच्छी" to "اچھی", "अच्छे" to "اچھے", "बहुत" to "بہت", "नहीं" to "نہیں",
        "था" to "تھا", "थी" to "تھی", "थे" to "تھے", "हम" to "ہم", "तुम" to "تم",
        "आप" to "آپ", "मेरा" to "میرا", "मेरी" to "میری", "मेरे" to "میرے",
        "हमारा" to "ہمارا", "हमारी" to "ہماری", "हमारे" to "ہمارے", "अपना" to "اپنا",
        "अपनी" to "अपनी", "अपने" to "اپنے", "क्या" to "کیا", "क्यों" to "کیوں",
        "कहाँ" to "کہاں", "कहां" to "کہاں", "कैसे" to "کیسے", "कैसा" to "کیسا", "कैसी" to "कैसी",
        "जब" to "جب", "तब" to "تب", "अब" to "اب", "फिर" to "پھر", "लेकिन" to "لیکن",
        "मगर" to "مگر", "अगर" to "اگر", "क्योंकि" to "کیونکہ", "बात" to "بات",
        "बातचीत" to "بات چیت", "सुबह" to "صبح", "शाम" to "شام", "दिन" to "دن", "रात" to "رات",
        "समय" to "سمے", "वक्त" to "وقت", "वक़्त" to "وقت", "साल" to "سال", "लोग" to "لوگ",
        "आदमी" to "آدمی", "लड़का" to "لڑکا", "लड़की" to "لڑکی", "बच्चे" to "بچے", "दोस्त" to "دوست",
        "माँ" to "ماں", "मां" to "ماں", "पिता" to "پتا", "पापा" to "پاپا", "भाई" to "بھائی", "बहन" to "بہن",
        "पानी" to "پانی", "खाना" to "کھانا", "गया" to "گیا", "गयी" to "گئی", "आया" to "آیا", "आयी" to "آئی",
        "देखा" to "دیکھا", "कहा" to "कहा", "सुना" to "سنا", "मिला" to "ملا", "बना" to "بنا",
    ).mapValues { (k, v) ->
        when (k) {
            "अपनी" -> "اپنی"
            "कैसी" -> "کیسی"
            "कहा" -> "کہا"
            else -> v
        }
    }

    // Everyday Urdu -> Devanagari spellings ported from tools/library/devanagari.py.
    private val FIXED_UR_TO_HI = mapOf(
        "کہ" to "कि", "نہ" to "न", "نا" to "ना", "یہ" to "यह", "وہ" to "वह",
        "میں" to "मैं", "اس" to "उस", "ان" to "उन", "کے" to "के", "کی" to "की",
        "کا" to "का", "کو" to "को", "نے" to "ने", "سے" to "से", "پر" to "पर",
        "پہ" to "पे", "پھر" to "फिर", "فر" to "फिर", "ہے" to "है", "ہیں" to "हैं",
        "ہوں" to "हूँ", "ہو" to "हो", "جی" to "जी", "تو" to "तो", "بھی" to "भी",
        "ہی" to "ही", "اور" to "और", "تھا" to "था", "تھی" to "थी", "تھے" to "थे",
        "نہیں" to "नहीं", "کچھ" to "कुछ", "اسے" to "उसे", "انہیں" to "उन्हें",
        "انھیں" to "उन्हें", "انہوں" to "उन्होंने", "انھوں" to "उन्होंने",
        "صحت" to "सेहत", "ضلع" to "ज़िला", "بہت" to "बहुत", "اچھا" to "अच्छा",
        "اچھی" to "अच्छी", "اچھے" to "अच्छे", "چائے" to "चाय", "گھر" to "घर",
        "بازار" to "बाज़ार", "آدمی" to "आदमी", "کیا" to "क्या", "کیوں" to "क्यों",
        "کہاں" to "कहाँ", "کیسے" to "कैसे", "کیسا" to "कैसा", "کیسی" to "कैसी",
        "وقت" to "वक़्त", "صبح" to "सुबह", "شام" to "शाम", "گیا" to "गया",
        "گئی" to "गई", "گئے" to "गए", "آیا" to "आया", "آئی" to "आई", "آئے" to "आए",
        "ہوا" to "हुआ", "ہوئی" to "हुई", "ہوئے" to "हुए", "لیے" to "लिए",
        "چاہیے" to "चाहिए", "زیادہ" to "ज़्यादा", "صرف" to "सिर्फ़", "مگر" to "मगर",
        "لیکن" to "लेकिन", "اگر" to "अगर", "کیونکہ" to "क्योंकि", "پتا" to "पता",
        "لوگ" to "लोग", "سال" to "साल", "دن" to "दिन", "رات" to "रात",
        "ہم" to "हम", "تم" to "तुम", "آپ" to "आप", "اپنا" to "अपना",
        "اپنی" to "अपनी", "اپنے" to "अपने", "میرا" to "मेरा", "میری" to "मेरी",
        "میرے" to "मेरे", "کوئی" to "कोई", "ایک" to "एक", "دو" to "दो",
        "تین" to "तीन", "لڑکا" to "लड़का", "لڑکی" to "लड़की", "آم" to "आम",
        "خریدا" to "ख़रीदा", "خریدے" to "ख़रीदे", "پانی" to "पानी", "کھانا" to "खाना",
    )

    private val SPLIT_HI = Regex("^(आप|इस|उस|इन|उन|हम|तुम|मुझ|तुझ|किस|किन|जिस|जिन|सब|मैं|इन्हों|उन्हों|जिन्हों)(को|से|का|के|की|में|ने|लिए)$")
    private val FUTURE_HI = Regex("^(.+(?:[ेोूएओऊ]|[ेाूएऊ][ंँ]|एँ|एं|इए|िए))(गा|गे|गी)$")

    private val HI_CONS = mapOf(
        'क' to "ک", 'ख' to "کھ", 'ग' to "گ", 'घ' to "گھ", 'ङ' to "ن",
        'च' to "چ", 'छ' to "چھ", 'ज' to "ج", 'झ' to "جھ", 'ञ' to "ن",
        'ट' to "ٹ", 'ठ' to "ٹھ", 'ड' to "ڈ", 'ढ' to "ڈھ", 'ण' to "ن",
        'त' to "ت", 'थ' to "تھ", 'द' to "د", 'ध' to "دھ", 'न' to "ن",
        'प' to "پ", 'फ' to "پھ", 'ब' to "ب", 'भ' to "بھ", 'म' to "م",
        'य' to "ی", 'र' to "ر", 'ल' to "ل", 'ळ' to "ل", 'व' to "و",
        'श' to "ش", 'ष' to "ش", 'स' to "س", 'ह' to "ہ",
    )
    private val HI_NUKTA = mapOf(
        'क' to "ق", 'ख' to "خ", 'ग' to "غ", 'ज' to "ز", 'फ' to "ف", 'ड' to "ڑ", 'ढ' to "ڑھ",
    )
    private val HI_PRECOMPOSED = mapOf(
        '\u0958' to "क़", '\u0959' to "ख़", '\u095A' to "ग़", '\u095B' to "ज़",
        '\u095C' to "ड़", '\u095D' to "ढ़", '\u095E' to "फ़", '\u095F' to "य़",
    )

    private val UR_CONS = mapOf(
        'ب' to "ब", 'پ' to "प", 'ت' to "त", 'ط' to "त", 'ٹ' to "ट",
        'ث' to "स", 'س' to "स", 'ص' to "स", 'ج' to "ज", 'چ' to "च",
        'ح' to "ह", 'خ' to "ख़", 'د' to "द", 'ڈ' to "ड", 'ذ' to "ज़",
        'ر' to "र", 'ڑ' to "ड़", 'ز' to "ज़", 'ژ' to "ज़", 'ش' to "श",
        'ض' to "ज़", 'ظ' to "ज़", 'ع' to "", 'غ' to "ग़", 'ف' to "फ़",
        'ق' to "क़", 'ک' to "क", 'گ' to "ग", 'ل' to "ल", 'م' to "म",
        'ن' to "न", 'ں' to "ं", 'ہ' to "ह",
    )
    private val UR_ASP = mapOf(
        'ب' to "भ", 'پ' to "फ", 'ت' to "थ", 'ٹ' to "ठ", 'ج' to "झ",
        'چ' to "छ", 'د' to "ध", 'ڈ' to "ढ", 'ک' to "ख", 'گ' to "घ", 'ڑ' to "ढ़",
    )

    private fun expandDeva(s: String): String = buildString(s.length) {
        for (c in s) append(HI_PRECOMPOSED[c] ?: c)
    }

    private fun stripDevaNukta(s: String): String = expandDeva(s).replace("़", "")

    private fun hiWordToUr(word: String, dict: Dictionary?): String {
        val exp = expandDeva(word)
        SURE_HI_TO_UR[exp]?.let { return it }
        SURE_HI_TO_UR[stripDevaNukta(exp)]?.let { return it }

        SPLIT_HI.matchEntire(exp)?.let { m ->
            return hiWordToUr(m.groupValues[1], dict) + " " + hiWordToUr(m.groupValues[2], dict)
        }
        FUTURE_HI.matchEntire(exp)?.let { m ->
            val end = when (m.groupValues[2]) { "गा" -> "گا"; "गे" -> "گے"; else -> "گی" }
            return hiWordToUr(m.groupValues[1], dict) + " " + end
        }
        if (dict != null) {
            val found = dict.find(Line("", exp, "", ""))
            if (found != null) {
                val headHi = Dictionary.hiKey(found.head.line.hi)
                val qHi = Dictionary.hiKey(exp)
                if (headHi == qHi && found.head.line.ur.isNotEmpty()) return found.head.line.ur
                // If an inflected Devanagari form matched and Urdu has same count of forms, prefer headword when exact.
                val matchIdx = found.part.hi.indexOfFirst { Dictionary.hiKey(it) == qHi }
                if (matchIdx >= 0 && matchIdx < found.part.ur.size && found.part.ur[matchIdx].isNotEmpty()) {
                    return found.part.ur[matchIdx]
                }
            }
        }
        return hiWordToUrByRule(exp)
    }

    internal fun hiWordToUrByRule(raw: String): String {
        val w = expandDeva(raw)
        val out = StringBuilder(w.length)
        var i = 0
        while (i < w.length) {
            val c = w[i]
            val next = w.getOrNull(i + 1)
            val last = i == w.length - 1 || (i == w.length - 2 && next == '़')
            val cons = HI_CONS[c]
            when {
                cons != null -> {
                    if (next == '़' && c in HI_NUKTA) {
                        out.append(HI_NUKTA.getValue(c))
                        i++
                    } else {
                        out.append(cons)
                    }
                }
                c == 'अ' -> out.append('ا')
                c == 'आ' -> out.append(if (i == 0) 'آ' else 'ا')
                c == 'इ' -> out.append(if (i == 0) 'ا' else 'ئ')
                c == 'उ' -> out.append(if (i == 0) 'ا' else 'ؤ')
                c == 'ई' -> out.append(if (i == 0) "ای" else "ئی")
                c == 'ए' || c == 'ऐ' -> out.append(
                    when {
                        i == 0 && !last -> "ای"
                        i == 0 -> "اے"
                        last -> "ئے"
                        else -> "ئی"
                    }
                )
                c == 'ऊ' || c == 'ओ' || c == 'औ' -> out.append(if (i == 0) "او" else "ؤ")
                c == 'ा' || c == 'ॉ' -> out.append('ا')
                c == 'ऑ' -> out.append('آ')
                c == 'ी' -> out.append('ی')
                c == 'े' || c == 'ै' -> out.append(if (last) 'ے' else 'ی')
                c == 'ो' || c == 'ौ' || c == 'ू' -> out.append('و')
                c == 'ृ' -> out.append('ر')
                c == 'ं' || c == 'ँ' -> out.append(if (last) 'ں' else 'ن')
                else -> {}
            }
            i++
        }
        return out.toString()
    }

    private fun urWordToHi(word: String, dict: Dictionary?): String {
        val clean = Dictionary.urKey(word)
        FIXED_UR_TO_HI[clean]?.let { return it }
        if (dict != null && clean.isNotEmpty()) {
            val found = dict.find(Line(clean, "", "", ""))
            if (found != null && Dictionary.urKey(found.head.line.ur) == clean && found.head.line.hi.isNotEmpty()) {
                return found.head.line.hi
            }
        }
        return urWordToHiByRule(clean)
    }

    internal fun urWordToHiByRule(raw: String): String {
        val w = Dictionary.urKey(raw)
        val out = StringBuilder(w.length)
        var i = 0
        while (i < w.length) {
            val c = w[i]
            val next = w.getOrNull(i + 1)
            if (next == 'ھ' && c in UR_ASP) {
                out.append(UR_ASP.getValue(c))
                i += 2
                continue
            }
            val prev = out.lastOrNull()
            when (c) {
                'ا', 'آ' -> out.append(if (i == 0) (if (c == 'آ') 'आ' else 'अ') else 'ा')
                'و', 'ؤ' -> out.append(
                    when {
                        i == 0 -> 'व'
                        c == 'ؤ' || prev in listOf('ा', 'ी', 'े') -> 'ओ'
                        else -> 'ो'
                    }
                )
                'ی' -> out.append(
                    when {
                        i == 0 -> 'य'
                        prev in listOf('ा', 'ो', 'े', 'अ') -> 'ई'
                        else -> 'ी'
                    }
                )
                'ے' -> out.append(if (prev in listOf('ा', 'ो', 'ी', 'अ')) 'ए' else 'े')
                else -> out.append(UR_CONS[c].orEmpty())
            }
            i++
        }
        return out.toString()
            .replace(Regex("^अो"), "ओ")
            .replace(Regex("^अ[ीई]"), "ए")
            .replace("ीा", "िया")
            .replace("ोा", "वा")
            .replace("ाी", "ाई")
    }

    fun hiToUr(hi: String, dict: Dictionary? = null): String =
        DEVA_TOKEN.findAll(hi).joinToString("") { m ->
            val t = m.value
            if (DEVA_WORD.matches(t)) hiWordToUr(t, dict)
            else t.replace('-', ' ').replace('।', '۔').replace(',', '،').replace('?', '؟').replace(';', '؛')
        }

    fun urToHi(ur: String, dict: Dictionary? = null): String =
        UR_TOKEN.findAll(ur).joinToString("") { m ->
            val t = m.value
            if (UR_WORD.matches(t)) urWordToHi(t, dict)
            else t.replace('۔', '।').replace('،', ',').replace('؟', '?').replace('؛', ';')
        }

    /** Builds a tri-script segment and packs CTC word start offsets into [Times] beats when aligned. */
    fun buildSegment(
        start: Float,
        end: Float,
        text: String,
        inputScript: String,
        wordStarts: List<Float> = emptyList(),
        dict: Dictionary? = null,
    ): StoryDraftSegment {
        val clean = text.trim()
        val hasUr = clean.any { it in '\u0600'..'\u06FF' }
        val hasHi = clean.any { it in '\u0900'..'\u097F' }
        val urIsPrimary = inputScript == "ur" || (hasUr && !hasHi)
        val ur = if (urIsPrimary) clean else hiToUr(clean, dict)
        val hi = if (urIsPrimary) urToHi(clean, dict) else clean
        val ro = Roman.of(hi)
        val hiWordCount = WS.findAll(hi).count()
        val beats = if (wordStarts.isNotEmpty() && wordStarts.size == hiWordCount) {
            Times.pack(wordStarts.map { (it - 0f).coerceAtLeast(0f) })
        } else ""
        return StoryDraftSegment(start, end.coerceAtLeast(start), ur, hi, ro, beats)
    }

    /** Links every distinct word across [segments] to [dict] headwords and common-word frequency ranks. */
    fun analyze(
        segments: List<StoryDraftSegment>,
        dict: Dictionary?,
        common: Map<String, Int>,
        knownThreshold: Int,
    ): List<LinkedWord> {
        val seen = LinkedHashMap<String, LinkedWord>()
        for (seg in segments) {
            val urWords = Content.words(seg.ur)
            val hiWords = WS.findAll(seg.hi).map { it.value.trim('।', ',', '?', '!', '—', '-', '“', '”', '"', '।') }.filter { it.isNotEmpty() }.toList()
            val aligned = urWords.size == hiWords.size
            for (i in urWords.indices) {
                val urTok = urWords[i]
                val hiTok = if (aligned) hiWords[i] else hiToTokFallback(urTok, dict)
                val key = Dictionary.urKey(urTok)
                if (key.isEmpty() || key in seen) continue
                val found = dict?.find(Line(urTok, hiTok, "", ""))
                val gloss = found?.part?.senses?.firstOrNull { !it.rude }?.text
                    ?: found?.head?.parts?.flatMap { it.senses }?.firstOrNull { !it.rude }?.text
                    ?: ""
                val rank = common[key] ?: common.size
                val isNew = rank >= knownThreshold
                val roTok = found?.head?.line?.ro?.takeIf { Dictionary.urKey(found.head.line.ur) == key && it.isNotEmpty() }
                    ?: Roman.of(hiTok)
                seen[key] = LinkedWord(
                    surface = hiTok.ifBlank { urTok },
                    ur = urTok,
                    hi = hiTok,
                    ro = roTok,
                    headId = found?.head?.id,
                    gloss = gloss,
                    rank = rank,
                    isNew = isNew,
                )
            }
        }
        return seen.values.sortedWith(compareByDescending<LinkedWord> { it.isNew }.thenByDescending { it.rank })
    }

    /** [story] with its other script, its roman and its words filled in, when it came from somewhere that can't do that: the web version sends only what was typed. */
    fun complete(story: PrivateStory, dict: Dictionary?, common: Map<String, Int>, knownThreshold: Int): PrivateStory {
        fun half(s: StoryDraftSegment) = s.beats.isEmpty() && s.ro.isBlank() && s.ur.isBlank() != s.hi.isBlank()
        if (story.linkedWords.isNotEmpty() || story.segments.none(::half)) return story
        val segments = story.segments.map { if (half(it)) buildSegment(it.start, it.end, it.hi.ifBlank { it.ur }, if (it.hi.isBlank()) "ur" else "hi", dict = dict) else it }
        return story.copy(segments = segments, linkedWords = analyze(segments, dict, common, knownThreshold))
    }

    private fun hiToTokFallback(urTok: String, dict: Dictionary?): String = urWordToHi(urTok, dict)
}
