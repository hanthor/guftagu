package app.guftagu

/** Phase 3A–4 structured interview, reminiscing, tour, and field-observation guide kinds. */
enum class InterviewKind(val wire: String, val label: String) {
    ROUTINE("routine", "Firsthand routines"),
    REMINISCE("reminisce", "Shared memories"),
    /** A place the learner and the helper both know, and something they can both hold; see [Familiar]. */
    PLACE("place", "Places we both know"),
    THING("thing", "Things around us"),
    WORK("work", "A day in someone's work"),
    GRAND_TOUR("grand_tour", "Grand tour"),
    MINI_TOUR("mini_tour", "Mini tour"),
    LISTS("lists", "Lists of life"),
    OBSERVE("observe", "Observation & gaps");

    companion object {
        fun fromWire(w: String): InterviewKind = entries.find { it.wire == w } ?: GRAND_TOUR
    }
}

/** The sorts of question to ask someone about their work, in the order to ask them. The first gets the whole of it, and each of the rest a smaller part or another side. */
enum class WorkAsk(val wire: String, val label: String, val sub: String) {
    WIDE("wide", "A normal day", "Begin here and let them talk. What seems ordinary to them is new to you."),
    PART("part", "A small part of it", "Pick something they mentioned, and ask only about that."),
    DAY("day", "One real day", "Not what usually happens, but what happened."),
    ROUND("round", "Show me round", "Ask where they work, so that you both see what they mean."),
    MEMORY("memory", "Times to remember", "These come more easily once they know you a little.")
}

/** One structured Phase 3A–4 interview or walk-of-life tour parsed from interviews.txt. */
data class InterviewGuide(
    val id: String,
    val kind: InterviewKind,
    val phase: Int,
    val title: String,
    val line: Line,
    val questions: List<Line>,
    val probes: List<Line>,
    /** Where an everyday event happens. Only a [InterviewKind.ROUTINE] has one. */
    val area: EventArea? = null,
    /** The list it belongs on, if it is about a place or a thing, or the pair put it there themselves; see [Lists]. */
    val list: ListKind? = null,
    /** What sort of question each of [questions] is. Only a [InterviewKind.WORK] has them. */
    val asks: List<WorkAsk> = emptyList(),
    /** Where a place or a thing is found; only those have one. */
    val spot: FamiliarSpot? = null,
    /** The drawing that goes with it, or "". */
    val picture: String = "",
) {
    /** Whether it is gone through in the steps of [Events], rather than asked straight from its page. */
    val stepped get() = kind == InterviewKind.ROUTINE || spot != null
    /** The questions about someone's work, sort by sort. Empty for any other guide. */
    val byAsk: List<Pair<WorkAsk, List<Line>>> get() = asks.zip(questions).groupBy({ it.first }, { it.second }).toList().sortedBy { it.first }
    /** What to ask about whatever they answer. */
    val after: List<Line> get() = when (kind) {
        InterviewKind.ROUTINE -> Events.BETWEEN
        InterviewKind.PLACE, InterviewKind.THING -> Lists.questions(list ?: ListKind.PLACES)
        InterviewKind.WORK -> Interviews.SMALLER + probes
        else -> probes
    }
    /** What to say before the first question. */
    val before: List<Line> get() = if (kind == InterviewKind.WORK) Interviews.BEFORE else emptyList()
}

object Interviews {
    /** To ask someone for their time, and whether they may be recorded. */
    val BEFORE = listOf(
        Line("مجھے آپ کے کام کے بارے میں جاننا ہے۔ تھوڑا وقت ہے؟", "मुझे आपके काम के बारे में जानना है। थोड़ा वक़्त है?", "mujhe aapke kaam ke baare mein jaanna hai. thoda waqt hai?", "I'd like to know about your work. Do you have a little time?"),
        Line("کیا میں اسے ریکارڈ کر لوں، تاکہ بعد میں پھر سن سکوں؟", "क्या मैं इसे रिकॉर्ड कर लूँ, ताकि बाद में फिर सुन सकूँ?", "kya main ise record kar loon, taaki baad mein phir sun sakoon?", "May I record this, so that I can listen again later?"),
    )
    /** Questions that go into a smaller part of whatever was just said. */
    val SMALLER = listOf(
        Line("ابھی آپ نے جو بتایا، بس اسی کے بارے میں اور بتائیے۔", "अभी आपने जो बताया, बस उसी के बारे में और बताइए।", "abhi aapne jo bataaya, bas usi ke baare mein aur bataaiye.", "Tell me more about just what you said."),
        Line("وہ کام شروع سے آخر تک کیسے ہوتا ہے؟", "वह काम शुरू से आख़िर तक कैसे होता है?", "wah kaam shuru se aakhir tak kaise hota hai?", "How is that done, from start to finish?"),
        Line("اس میں سب سے پہلے کیا کرنا ہوتا ہے؟", "उसमें सबसे पहले क्या करना होता है?", "usmein sabse pehle kya karna hota hai?", "What has to be done first?"),
        Line("مجھے یہ بالکل نہیں پتا۔ چھوٹی سے چھوٹی بات بھی بتائیے۔", "मुझे यह बिल्कुल नहीं पता। छोटी से छोटी बात भी बताइए।", "mujhe yeh bilkul nahin pata. chhoti se chhoti baat bhi bataaiye.", "I know nothing about this. Tell me even the smallest thing."),
    )

    fun read(text: String): List<InterviewGuide> = Content.blocks(text).mapNotNull { (h, body) ->
        if (h.size < 7) return@mapNotNull null
        val rows = body.filter { it.startsWith("@") }.map { Content.cells(it.drop(1)) }
        val questions = rows.map { Content.line(it.take(4)) }
        val probes = body.filter { it.startsWith("*") }.map { row ->
            Content.line(Content.cells(row.drop(1)))
        }
        InterviewGuide(
            id = h[0],
            kind = InterviewKind.fromWire(h[1]),
            phase = (h[2].toIntOrNull() ?: 4).coerceIn(3, 4),
            title = h[3],
            line = Line(h[4], h[5], h[6], h[3]),
            questions = questions,
            probes = probes,
            area = if (h[1] == InterviewKind.ROUTINE.wire) EventArea.entries.find { it.wire == h.getOrNull(7) } ?: EventArea.HOME else null,
            asks = if (h[1] == InterviewKind.WORK.wire) rows.map { r -> WorkAsk.entries.first { it.wire == r.getOrNull(4) } } else emptyList(),
            list = when (h[1]) { InterviewKind.PLACE.wire -> ListKind.PLACES; InterviewKind.THING.wire -> ListKind.THINGS; else -> null },
            spot = if (h[1] == InterviewKind.PLACE.wire || h[1] == InterviewKind.THING.wire) FamiliarSpot.entries.first { it.wire == h.getOrNull(7) } else null,
            picture = h.getOrNull(8).orEmpty(),
        )
    }
}
