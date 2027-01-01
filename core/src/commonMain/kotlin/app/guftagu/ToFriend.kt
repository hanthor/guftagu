package app.guftagu

/**
 * A story the learner knows, told once more by their guide to somebody who speaks the language. Nothing is made easy this time, and knowing the story carries the learner through it.
 * A recording is one of these when its [PrivateStory.friend] names the first telling. That goes along when it is sent from the guide's own phone.
 */
object ToFriend {
    /** The page with all of them, and before the id of a first telling, the two side by side. */
    const val PAGE = "friend"
    /** After that id: the guide records it on the learner's phone, or on their own, to send. */
    const val HERE = "here"
    const val AWAY = "away"
    const val TITLE = "The same story, told to a friend"
    const val SUB = "Hear your guide tell a story you know the way they'd tell it to anyone"

    /** What is kept as finished, by the id of the first telling, once the learner can follow the other. */
    fun key(first: String) = "$PAGE:$first"
    fun done(first: String, store: Store) = key(first) in store.finished

    /** Every telling to a friend of the story first told in [first], the latest first. */
    fun tellings(stories: Collection<PrivateStory>, first: String) = stories.filter { it.friend == first && it.id != first }.sortedByDescending { it.createdAt }
    /** The first telling of what [s] tells again, or null if [s] isn't one of these or the first is gone. Then it is a recording like any other. */
    fun first(stories: Collection<PrivateStory>, s: PrivateStory) = s.friend.takeIf { it.isNotEmpty() && it != s.id }?.let { f -> stories.find { it.id == f } }
    /** The stories that are here both ways, by their first telling: those still to be followed lead, and then the latest. */
    fun both(stories: Collection<PrivateStory>, store: Store) = stories.mapNotNullTo(LinkedHashSet()) { first(stories, it) }
        .sortedWith(compareBy<PrivateStory> { done(it.id, store) }.thenByDescending { f -> tellings(stories, f.id).first().createdAt })

    /** Whether [s] is a whole story, told by one person. */
    private fun whole(s: PrivateStory) = s.newWord == null && s.discussion == null && s.friend.isEmpty()
    /** The stories a guide could be asked to tell again. What the learner has worked through comes first, and the oldest of that, which is easiest to follow by now. A picture story told three ways is there once. */
    fun old(stories: Collection<PrivateStory>, store: Store): List<PrivateStory> {
        val had = stories.mapTo(HashSet()) { it.friend }
        return stories.filter(::whole).groupBy { s -> s.retold?.let { "set ${it.set}" } ?: s.id }.values.filter { l -> l.none { it.id in had } }.map { l -> l.maxBy { it.retold?.way?.ordinal ?: 0 } }
            .sortedWith(compareBy<PrivateStory> { "clip:${it.id}" !in store.finished }.thenBy { it.createdAt })
    }
    /** What may be the telling to a friend of [first], if it came from another phone or was brought in: the latest first. */
    fun choices(stories: Collection<PrivateStory>, first: String): List<PrivateStory> {
        val had = stories.mapTo(HashSet()) { it.friend }
        return stories.filter { whole(it) && it.retold == null && it.sketch == null && it.id != first && it.id !in had }.sortedByDescending { it.createdAt }
    }

    /** What the recording is called, in the script of the first one's title. */
    fun title(first: PrivateStory) = "${first.title.take(60)} · ${if (first.script == "ur") "دوست کو" else "दोस्त को"}"

    /** What the guide is asked to do. */
    val ASK = Line("یہ کہانی اپنے کسی دوست کو سنائیے، ویسے ہی جیسے آپ ہمیشہ سناتے ہیں۔ میرے لیے کچھ آسان مت کیجیے۔ ریکارڈ کرنے سے پہلے ان سے پوچھ لیجیے۔", "यह कहानी अपने किसी दोस्त को सुनाइए, वैसे ही जैसे आप हमेशा सुनाते हैं। मेरे लिए कुछ आसान मत कीजिए। रिकॉर्ड करने से पहले उनसे पूछ लीजिए।",
        "yeh kahaani apne kisi dost ko sunaaiye, vaise hi jaise aap hamesha sunaate hain. mere liye kuchh aasaan mat keejiye. record karne se pehle unse poochh leejiye.", "Tell this story to a friend of yours, just as you always would. Don't make anything easy for me. Ask them before you record.")
    /** What the learner sends to a guide who isn't there. */
    fun message(first: PrivateStory, ur: Boolean) = "${first.title}\n\n${if (ur) ASK.ur else ASK.hi}"
    /** What to ask the guide once both have been heard. */
    val ASKS = listOf(
        Line("اس بار آپ نے کیا چھوڑ دیا؟", "इस बार आपने क्या छोड़ दिया?", "is baar aapne kya chhod diya?", "What did you leave out this time?"),
        Line("اس بار آپ نے کون سی بات الگ طرح سے کہی؟", "इस बार आपने कौन-सी बात अलग तरह से कही?", "is baar aapne kaun-si baat alag tarah se kahi?", "What did you say differently this time?"),
        Line("یہ حصہ مجھے بہت تیز لگا۔ پھر سے کہیں گے؟", "यह हिस्सा मुझे बहुत तेज़ लगा। फिर से कहेंगे?", "yeh hissa mujhe bahut tez laga. phir se kahenge?", "This part was very fast for me. Will you say it again?"),
        Line("یہ لفظ آپ نے مجھے سناتے ہوئے نہیں کہا تھا۔ اس کا کیا مطلب ہے؟", "यह लफ़्ज़ आपने मुझे सुनाते हुए नहीं कहा था। इसका क्या मतलब है?", "yeh lafz aapne mujhe sunaate hue nahin kaha tha. iska kya matlab hai?", "You didn't use this word when you told it to me. What does it mean?"),
        Line("آپ کے دوست نے بیچ بیچ میں کیا کہا؟", "आपके दोस्त ने बीच-बीच में क्या कहा?", "aapke dost ne beech-beech mein kya kaha?", "What did your friend say along the way?"))
}
