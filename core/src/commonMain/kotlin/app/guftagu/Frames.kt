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
    /** Where each has its real lines, and how it is found in a line, in either script. */
    private val MARKS = mapOf(
        "form:ne" to (Regex("""(?:^|\s)(?:मैंने|तुमने|उसने|उन्होंने|हमने|आपने|ने)(?:\s|$)""") to
            Regex("""(?:^|\s)(?:نے)(?:\s|$)""")),
        "form:need" to (Regex("""चाहिए|पड़ेगा|पड़ेंग|पड़ता|पड़ती|पड़ते""") to
            Regex("""چاہیے|پڑے\s*گا|پڑیں\s*گے|پڑتا|پڑتی|پڑتے""")),
        "form:can" to (Regex("""सकता|सकती|सकते|पाया|पाई|पाए|पाएगा|पाएँगे""") to
            Regex("""سکتا|سکتی|سکتے|پایا|پائی|پائے|پائے\s*گا|پائیں\s*گے""")),
        "form:do" to (Regex("""(?:कर|लिख|बता|पढ़|देख|रख|भेज|बना)\s*(?:दीजिए|दिया|दूँगा|देंगे|लीजिए|लिया|लूँगा|लेंगे)""") to
            Regex("""(?:کر|لکھ|بتا|پڑھ|دیکھ|رکھ|بھیج|بنا)\s*(?:دیجیے|دیا|دوں\s*گا|دیں\s*گے|لیجیے|لیا|لوں\s*گا|لیں\s*گے)""")),
        "form:used" to (Regex("""(?:ते|ती)\s*(?:थे|थी)""") to
            Regex("""(?:تے|تی)\s*(?:تھے|تھی)""")),
        "form:if" to (Regex("""(?:^|\s)अगर(?:\s|$)""") to
            Regex("""(?:^|\s)اگر(?:\s|$)""")),
        "keep:you" to (Regex("""(?:^|\s)(?:तुम|तू|आप)(?:\s|$)""") to
            Regex("""(?:^|\s)(?:تم|تو|آپ)(?:\s|$)""")),
        "form:hum" to (Regex("""(?:^|\s)(?:हमको|हमने|हमें|हम)(?:\s|$)""") to
            Regex("""(?:^|\s)(?:ہم\s*کو|ہم\s*نے|ہمیں|ہم)(?:\s|$)""")),
    )
    /** What is said about each is in frames.txt: its name, why it is so, and then four lines for each contrast. */
    val ALL: List<GrammarFrame> by lazy {
        val texts = HeldTexts("frames.txt")
        MARKS.map { (route, marks) -> val id = route.substringAfter(':'); val l = texts.of(id).map { it.line(0) }
            GrammarFrame(id, route, l[0], l[1], l.drop(2).chunked(4) { (spoken, prompt, right, foil) -> ContrastItem(spoken, prompt, right, foil) }, marks.first, marks.second) }
    }

    fun of(id: String): GrammarFrame? = ALL.find { it.id == id }

    fun detect(lines: List<Line>): List<GrammarFrame> = ALL.filter { f -> lines.any(f::matches) }
}
