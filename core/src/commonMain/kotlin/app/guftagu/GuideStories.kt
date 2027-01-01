package app.guftagu

/**
 * Stories from the guide's own life, drawn while they were told, as the learner's are in "Sketch a life story". The learner hears one again with its drawing and then tells it back.
 * A recording is one of these when its [SketchData.byGuide] is set, which goes along when it is sent from the guide's phone.
 */
object GuideStories {
    /** The page with all of them, and before the id of one, that one. */
    const val PAGE = "theirs"
    /** Before the id of one: the learner tells it back. */
    const val TELL = "tellguide"
    /** The drawing page, where the guide draws at the learner's side, or on a phone of their own. */
    const val HERE = "sketch:theirs"
    const val AWAY = "sketch:mine"
    const val TITLE = "Your guide's story, in drawings"
    const val SUB = "They draw and tell it. Then you tell it back."

    /** What is kept as finished once one has been told back, which is also [Telling.round] of a recording of that. */
    fun key(id: String) = "$PAGE:$id"
    fun holds(round: String) = round.startsWith("$PAGE:")

    fun mine(s: PrivateStory) = s.sketch?.byGuide == true
    /** All of them: first those not told back yet, and the newest first. */
    fun all(stories: Collection<PrivateStory>, store: Store) = stories.filter(::mine).sortedWith(compareBy<PrivateStory> { done(it.id, store) }.thenByDescending { it.createdAt })
    fun done(id: String, store: Store) = key(id) in store.finished
    /** The story that is told back in [round], if it's still here. */
    fun of(round: String?, stories: Collection<PrivateStory>) = round?.takeIf(::holds)?.let { r -> stories.find { key(it.id) == r && mine(it) } }

    private val ASK = Line("اب یہی کہانی آپ سنائیے۔ ان کے ساتھ کیا ہوا تھا؟", "अब यही कहानी आप सुनाइए। उनके साथ क्या हुआ था?", "ab yahi kahaani aap sunaaiye. unke saath kya hua tha?", "Now you tell the same story. What happened to them?")
    fun prompt(id: String) = Prompt(key(id), ASK, emptySet())
    /** What [round] asks. It doesn't need the recording, which may have been deleted since. */
    fun asked(round: String?): Prompt? = round?.takeIf(::holds)?.let { Prompt(it, ASK, emptySet()) }
    /** The learner's latest telling of it. */
    fun last(all: Collection<Telling>, id: String): Telling? = all.filter { it.round == key(id) }.maxByOrNull { it.id }

    /** What the guide is asked to do. */
    val DRAW = Line("اپنی زندگی کی کوئی بات سنائیے، اور ساتھ ساتھ بنائیے۔ سیدھی سادی لکیریں کافی ہیں۔ آہستہ آہستہ، آسان لفظوں میں۔", "अपनी ज़िंदगी की कोई बात सुनाइए, और साथ-साथ बनाइए। सीधी-सादी लकीरें काफ़ी हैं। धीरे-धीरे, आसान लफ़्ज़ों में।",
        "apni zindagi ki koi baat sunaaiye, aur saath-saath banaaiye. seedhi-saadi lakeerein kaafi hain. dheere-dheere, aasaan lafzon mein.", "Tell something from your life, and draw it as you go. Plain lines are enough. Slowly, in easy words.")
    /** And while the learner tells it back. */
    val HELP = Line("انہیں تصویر دیکھ کر اپنے لفظوں میں سنانے دیجیے۔ اٹکیں تو مدد کیجیے، پر ٹوکیے مت۔", "उन्हें तस्वीर देखकर अपने लफ़्ज़ों में सुनाने दीजिए। अटकें तो मदद कीजिए, पर टोकिए मत।",
        "unhein tasveer dekhkar apne lafzon mein sunaane deejiye. atkein to madad keejiye, par tokiye mat.", "Let them tell it in their own words, looking at the drawing. Help when they're stuck, but don't correct them.")
}
