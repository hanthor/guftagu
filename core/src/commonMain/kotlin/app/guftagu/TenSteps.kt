package app.guftagu

import kotlin.math.abs
import kotlin.math.roundToInt

/** The way through one recording, from hearing it once to telling it back. The four from [CLEAR] on come again for each part of a long one. */
enum class TenStep(val wire: String, val label: String) {
    CHOOSE("choose", "Choose a recording"),
    LISTEN("listen", "Hear it right through, once"),
    SAY("say", "Say what you think you understood"),
    ANSWER("answer", "Hear how close you were"),
    CLEAR("clear", "Go through it bit by bit"),
    WORDS("words", "Keep the new words"),
    NOTICE("notice", "Notice what you don't know about life here"),
    EXPAND("expand", "Find out more about it"),
    ASK("ask", "Ask whatever else you'd like to know"),
    TELL("tell", "Tell it back");

    val n get() = ordinal + 1
    /** Whether it is done once for every part. */
    val parted get() = this in CLEAR..EXPAND
}

/** What to do at one step, and what can be said along the way. */
class StepHelp(val todo: List<Line>, val say: List<Line>)

/**
 * One recording on its way through the ten steps, by the [id] of its [Clip]. [at] is the day it was begun, and [parts] how many parts it is taken in. [alone] is whether the learner goes through it without a guide.
 * [sum] is what they understood at first and [found] what they made of it afterwards, both in their own words, and [answer] is the recording of what the guide said to that, or "".
 * [unclear], [words] and [life] are the places marked in it: what wasn't clear, new words, and what the learner didn't know about life here. No two have the same number.
 * [days] has the day on which the opening steps were over, and then that of each part.
 */
data class Worked(val id: String, val at: Long, val parts: Int = 1, val alone: Boolean = false, val step: TenStep = TenStep.LISTEN, val sum: String = "", val found: String = "", val answer: String = "",
                  val unclear: List<Moment> = emptyList(), val words: List<Moment> = emptyList(), val life: List<Moment> = emptyList(), val days: List<Long> = emptyList(), val over: Boolean = false) {
    val long get() = parts > 1
    /** How many parts are done, which is also the number of the part it is at, from 0. */
    val part get() = (days.size - 1).coerceIn(0, parts)
    /** How far it has got, to tell which of two is ahead. */
    val reach get() = if (over) Int.MAX_VALUE else part * TenStep.entries.size + step.ordinal
    fun marks(s: TenStep) = when (s) { TenStep.CLEAR -> unclear; TenStep.WORDS -> words; TenStep.NOTICE, TenStep.EXPAND -> life; else -> emptyList() }
    internal fun marks(s: TenStep, l: List<Moment>) = when (s) { TenStep.CLEAR -> copy(unclear = l); TenStep.WORDS -> copy(words = l); TenStep.NOTICE, TenStep.EXPAND -> copy(life = l); else -> this }
}

/**
 * Ten steps through a recording of people talking to each other (docs/spec/phase-5.md, P5-02). A long one is cut into parts of about five minutes: on the first day it is heard whole, then there is a part a day, and on the last day all of it is told back.
 * Each step has one form for a learner with a guide and another for a learner alone. What to do is in core/src/texts/steps.txt.
 */
object TenSteps {
    /** The page with all of them, and before the id of a recording, that one. */
    const val PAGE = "steps"
    /** Before a [round]: the learner says it aloud and is recorded. */
    const val SPEAK = "stepsay"
    /** Before the id of a recording: the guide's answer is recorded. */
    const val REPLY = "stepreply"
    const val TITLE = "Ten steps through a recording"
    const val SUB = "From a first hearing to telling it back, a part a day if it's long"
    /** The file in core/src/texts, which the web version fetches when the page opens. */
    const val TEXTS = "steps.txt"
    /** About how many seconds a part lasts. */
    const val PART = 300f
    /** From so many seconds on a recording from the library is worth ten steps. Anything the learner has of their own is. */
    const val LEAST = 45f
    /** How far from its place a cut between two parts may be moved, in seconds, so as not to fall inside a sentence. */
    private const val SHIFT = 20f
    /** A second tap within this many seconds marks nothing new. */
    private const val NEAR = 1.5f
    private val file by lazy { HeldTexts(TEXTS) }

    fun help(step: TenStep, alone: Boolean): StepHelp = file.of("${if (alone) "alone" else "guide"} ${step.wire}").let { l -> StepHelp(l.filter { it[0] == "do" }.map { it.line(1) }, l.filter { it[0] == "say" }.map { it.line(1) }) }

    /** What is kept as finished once a recording has been told back. */
    fun key(id: String) = "$PAGE:$id"
    fun parts(seconds: Float) = (seconds / PART).roundToInt().coerceAtLeast(1)
    /** From which second to which each part runs. A cut falls between two of the [pieces] the recording is written down in, if there is a gap nearby. */
    fun cuts(seconds: Float, parts: Int, pieces: List<Segment> = emptyList()): List<Pair<Float, Float>> {
        val starts = pieces.drop(1).map { it.start }
        val at = (1 until parts).map { i -> val x = seconds * i / parts; starts.minByOrNull { abs(it - x) }?.takeIf { abs(it - x) <= SHIFT } ?: x }
        return (listOf(0f) + at).zip(at + seconds)
    }

    fun begin(id: String, seconds: Float, store: Store): Worked = store.worked[id]?.takeIf { !it.over } ?: Worked(id, store.day(), parts(seconds), store.settings.alone).also(store::work)

    /** Whether the day's share is done: the whole of a long recording was heard today, or a part gone through. It can be gone on with all the same. */
    fun rests(w: Worked, today: Long) = w.long && !w.over && w.days.lastOrNull() == today && (w.step == TenStep.CLEAR || w.step == TenStep.ASK)
    /** On to the next step, [today]. After the last step of a part comes the first of the next. */
    fun next(w: Worked, today: Long): Worked = when {
        w.over -> w
        w.step == TenStep.TELL -> w.copy(over = true)
        w.step == TenStep.ANSWER -> w.copy(step = TenStep.CLEAR, days = listOf(today))
        w.step == TenStep.EXPAND -> w.copy(days = w.days + today).let { it.copy(step = if (it.part < it.parts) TenStep.CLEAR else TenStep.ASK) }
        else -> w.copy(step = TenStep.entries[w.step.ordinal + 1])
    }
    /** Back to the step before, with everything kept. */
    fun back(w: Worked): Worked = when {
        w.over -> w.copy(over = false)
        w.step <= TenStep.LISTEN -> w
        w.step == TenStep.CLEAR && w.part == 0 -> w.copy(step = TenStep.ANSWER, days = emptyList())
        w.step == TenStep.CLEAR || w.step == TenStep.ASK -> w.copy(step = TenStep.EXPAND, days = w.days.dropLast(1))
        else -> w.copy(step = TenStep.entries[w.step.ordinal - 1])
    }
    /** The same for what is kept in [store]. One that is over counts as finished, and its recording as heard. */
    fun next(id: String, store: Store) { val w = next(store.worked[id] ?: return, store.day()); store.work(w); if (w.over) { store.finish(key(id)); store.finish("clip:$id") } }
    fun back(id: String, store: Store) { store.worked[id]?.let { store.work(back(it)) } }

    /** Marks a place for [step], or puts something down in words where [at] is below 0. */
    fun mark(w: Worked, step: TenStep, at: Float = Moment.NOWHERE, note: String = ""): Worked {
        val l = w.marks(step)
        if (at >= 0 && l.any { it.placed && abs(it.at - at) <= NEAR }) return w
        val n = (w.unclear + w.words + w.life).maxOfOrNull { it.n } ?: 0
        return w.marks(step, (l + Moment(n + 1, at, note.trim())).sortedBy { if (it.placed) it.at else Float.MAX_VALUE })
    }
    fun change(w: Worked, step: TenStep, m: Moment) = w.marks(step, w.marks(step).map { if (it.n == m.n) m else it })
    fun drop(w: Worked, step: TenStep, n: Int) = w.marks(step, w.marks(step).filter { it.n != n })
    /** The marks of [step] that belong to the part from one second [to] another: those in it, and whatever is still open and has no place. */
    fun here(w: Worked, step: TenStep, part: Pair<Float, Float>, last: Boolean) = w.marks(step).filter { if (it.placed) it.at >= part.first && (last || it.at < part.second) else true }
    /** What the learner still wants to find out, which can wait for somebody who knows. */
    fun open(w: Worked) = w.life.count { !it.done }

    // ---- What the learner says aloud: what they understood at first, each part on a later day, and all of it at the end.
    private const val FIRST = "first"
    private const val END = "end"
    /** What [Telling.round] is for what is said at this point of [w]. */
    fun round(w: Worked) = when { w.step == TenStep.SAY || w.step == TenStep.ANSWER -> first(w.id); w.step == TenStep.CLEAR && w.part > 0 -> "$PAGE-${w.part}-${w.id}"; else -> end(w.id) }
    fun first(id: String) = "$PAGE-$FIRST-$id"
    fun end(id: String) = "$PAGE-$END-$id"
    /** The recording that [round] is about, or null if it isn't one of these. */
    fun of(round: String?): String? = round?.takeIf { it.startsWith("$PAGE-") }?.split('-', limit = 3)?.getOrNull(2)
    /** What [round] asks. */
    fun asked(round: String?): Prompt? { val id = of(round) ?: return null
        return Prompt(round!!, when (round) { first(id) -> FIRST_ASK; end(id) -> END_ASK; else -> PART_ASK }, emptySet()) }
    fun last(all: Collection<Telling>, round: String): Telling? = all.filter { it.round == round }.maxByOrNull { it.id }
    private val FIRST_ASK = Line("آپ کو کیا سمجھ آیا؟ کون بول رہا تھا، اور کس بارے میں؟", "आपको क्या समझ आया? कौन बोल रहा था, और किस बारे में?", "aapko kya samajh aaya? kaun bol raha tha, aur kis baare mein?", "What did you understand? Who was talking, and about what?")
    val PART_ASK = Line("پچھلے حصے میں کیا ہوا تھا؟ اپنے لفظوں میں بتائیے۔", "पिछले हिस्से में क्या हुआ था? अपने लफ़्ज़ों में बताइए।", "pichhle hisse mein kya hua tha? apne lafzon mein bataaiye.", "What happened in the last part? Tell it in your own words.")
    private val END_ASK = Line("اب پوری بات شروع سے سنائیے، اپنے لفظوں میں۔", "अब पूरी बात शुरू से सुनाइए, अपने लफ़्ज़ों में।", "ab poori baat shuru se sunaaiye, apne lafzon mein.", "Now tell all of it from the beginning, in your own words.")
    /** What the guide is asked before their answer is recorded. */
    val REPLY_ASK = Line("یہ ریکارڈنگ سنیے۔ پھر آسان لفظوں میں بتائیے کہ اس میں کیا ہو رہا ہے، اور میں نے کیا ٹھیک سمجھا۔", "यह रिकॉर्डिंग सुनिए। फिर आसान लफ़्ज़ों में बताइए कि इसमें क्या हो रहा है, और मैंने क्या ठीक समझा।",
        "yeh recording suniye. phir aasaan lafzon mein bataaiye ke ismein kya ho raha hai, aur main ne kya theek samjha.", "Listen to this recording. Then tell me in easy words what is going on in it, and what I got right.")

    // ---- Which recordings there are to go through.
    /** Those begun and not over whose recording is here: what can go on today leads, and then the latest. */
    fun going(store: Store, has: (String) -> Boolean): List<Worked> = store.worked.values.filter { !it.over && has(it.id) }.sortedWith(compareBy<Worked> { rests(it, store.day()) }.thenByDescending { it.days.lastOrNull() ?: it.at }.thenBy { it.id })
    fun done(store: Store, has: (String) -> Boolean): List<Worked> = store.worked.values.filter { it.over && has(it.id) }.sortedWith(compareByDescending<Worked> { it.days.lastOrNull() ?: it.at }.thenBy { it.id })
    /** One that was left on an earlier day and can go on now, for Today. It is let go after two weeks. */
    fun waiting(store: Store, has: (String) -> Boolean): Worked? = going(store, has).firstOrNull { val d = it.days.lastOrNull() ?: it.at; store.day() - d in 1..14 }?.takeIf { w -> store.passed[key(w.id)] != store.day() }
    /** Whether [s] is somebody talking, and not a single word, a picture story or a talk about another recording. */
    fun fits(s: PrivateStory) = s.newWord == null && s.retold == null && s.discussion == null
    /** What the library has to go through, that hasn't been: people talking to each other first, and of those what is nearest to the learner, as [hard] says. */
    fun offers(clips: List<Clip>, store: Store, hard: (Clip) -> Int): List<Clip> = clips.filter { !it.private && it.seconds >= LEAST && it.id !in store.worked && it.id !in store.away }.map { it to hard(it) }.sortedWith(compareBy({ it.first.roles.size < 2 }, { it.second }, { it.first.id })).map { it.first }
}
