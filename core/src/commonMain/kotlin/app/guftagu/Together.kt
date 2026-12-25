package app.guftagu

/** One thing to do with somebody beside you: what the [helper] reads and hears, what the [learner] is told, the [word] it rests on, and the drawing to point at, or null for a command. */
data class TogetherStep(val id: String, val helper: Line, val learner: Line, val word: Line, val picture: String? = null)

/**
 * A session for a learner and a helper who share one phone, as set out in docs/practise-with-someone.md. The helper taps whether the learner knew each step;
 * one they didn't comes back once, at the end. Nothing here is saved, and nothing is kept about the helper.
 */
data class Together(private val queue: List<TogetherStep> = FIRST, val knew: List<Line> = emptyList(), val notYet: List<Line> = emptyList()) {
    /** What to do now, or null when the session is over. */
    val step get() = queue.firstOrNull()

    fun tap(known: Boolean): Together {
        val s = step ?: return this
        // Only the first try says whether the word is known.
        val again = s.word in notYet
        return Together(queue.drop(1) + if (!known && !again) listOf(s) else emptyList(),
            if (known && !again) knew + s.word else knew, if (!known && !again) notYet + s.word else notYet)
    }

    companion object {
        private fun point(id: String, word: Line, ur: String, hi: String, ro: String) = TogetherStep(id,
            Line("کہیے: «$ur دکھائیے۔» پھر انتظار کیجیے۔", "कहिए: “$hi दिखाइए।” फिर इंतज़ार कीजिए।", "kahiye: \"$ro dikhaaiye.\" phir intezaar keejiye.", "Say: \"Show me ${word.en}.\" Then wait."),
            Line("سنیے اور تصویر پر اُنگلی رکھیے۔ بولنا ضروری نہیں۔", "सुनिए और तस्वीर पर उँगली रखिए। बोलना ज़रूरी नहीं।", "suniye aur tasveer par ungli rakhiye. bolna zaroori nahin.", "Listen and point at the picture. You needn't speak."),
            word, id)
        private fun command(id: String, word: Line, ur: String, hi: String, ro: String, en: String) = TogetherStep(id,
            Line("کہیے: «$ur۔» ضرورت ہو تو خود کر کے دکھائیے۔", "कहिए: “$hi।” ज़रूरत हो तो ख़ुद करके दिखाइए।", "kahiye: \"$ro.\" zaroorat ho to khud karke dikhaaiye.", "Say: \"$en.\" Show it yourself if you need to."),
            Line("سنیے اور ویسا ہی کیجیے۔ بولنا ضروری نہیں۔", "सुनिए और वैसा ही कीजिए। बोलना ज़रूरी नहीं।", "suniye aur vaisa hi keejiye. bolna zaroori nahin.", "Listen and do it. You needn't speak."),
            word)

        /** The first stage: pointing at pictures and following simple commands. */
        val FIRST = listOf(
            point("chai", Line("چائے", "चाय", "chaai", "the tea"), "چائے", "चाय", "chaai"),
            point("home", Line("گھر", "घर", "ghar", "the house"), "گھر", "घर", "ghar"),
            point("rain", Line("بارش", "बारिश", "baarish", "the rain"), "بارش", "बारिश", "baarish"),
            point("food", Line("کھانا", "खाना", "khaana", "the food"), "کھانا", "खाना", "khaana"),
            point("letter", Line("خط", "ख़त", "khat", "the letter"), "خط", "ख़त", "khat"),
            point("taxi", Line("گاڑی", "गाड़ी", "gaari", "the car"), "گاڑی", "गाड़ी", "gaari"),
            command("stand", Line("اٹھنا", "उठना", "uthna", "to stand up"), "اٹھیے", "उठिए", "uthiye", "Stand up"),
            command("sit", Line("بیٹھنا", "बैठना", "baithna", "to sit down"), "بیٹھیے", "बैठिए", "baithiye", "Sit down"),
            command("hand", Line("ہاتھ", "हाथ", "haath", "a hand"), "اپنا ہاتھ اٹھائیے", "अपना हाथ उठाइए", "apna haath uthaaiye", "Raise your hand"),
            command("eyes", Line("آنکھیں", "आँखें", "aankhen", "eyes"), "آنکھیں بند کیجیے", "आँखें बंद कीजिए", "aankhen band keejiye", "Close your eyes"),
            command("clap", Line("تالی", "ताली", "taali", "a clap"), "تالی بجائیے", "ताली बजाइए", "taali bajaaiye", "Clap your hands"),
            command("door", Line("دروازہ", "दरवाज़ा", "darwaaza", "a door"), "دروازے کی طرف دیکھیے", "दरवाज़े की तरफ़ देखिए", "darwaaze ki taraf dekhiye", "Look at the door"))
    }
}
