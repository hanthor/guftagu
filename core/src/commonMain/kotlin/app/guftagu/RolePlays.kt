package app.guftagu

/** One of the two people in a role-play. [wants] stays the same; [news] is what only they know, one line for each time it's played. */
data class RolePart(val who: Line, val wants: Line, val news: List<Line>)

/** A situation from daily life for two people. Its cards say what each wants, never what to say. The first of the [parts] is the one a learner has in real life. */
data class RolePlay(val id: String, val phase: Int, val picture: String, val title: Line, val scene: Line, val parts: List<RolePart>) {
    val key get() = "$KIND:$id"

    companion object {
        const val KIND = "role"

        fun readAll(text: String): List<RolePlay> = Content.blocks(text.lines().filterNot { it.startsWith("//") }.joinToString("\n")).map { (h, body) ->
            fun of(mark: Char, lines: List<String>) = lines.filter { it[0] == mark }.map { Content.line(Content.cells(it.drop(1))) }
            val starts = body.indices.filter { body[it][0] == '>' }
            RolePlay(h[0], h[1].toInt(), h[2], Content.line(h.drop(3)), of('@', body).single(), starts.mapIndexed { i, at ->
                val own = body.subList(at, starts.getOrElse(i + 1) { body.size })
                RolePart(of('>', own).single(), of('=', own).single(), of('1', own) + of('2', own))
            }).also { require(it.parts.size == 2 && it.parts.all { p -> p.news.size == TIMES }) { "${it.id} needs two parts, each with something new for both times" } }
        }

        /** How often one situation is played: once in each part. */
        const val TIMES = 2
        // What the helper reads, in their own script.
        val READY = Line("میرا کارڈ دکھائیے", "मेरा कार्ड दिखाइए", "mera card dikhaaiye", "Show my card")
        val SECRET = Line("یہ کارڈ صرف آپ کے لیے ہے۔", "यह कार्ड सिर्फ़ आपके लिए है।", "yeh card sirf aapke liye hai.", "This card is only for you.")
        val BEGIN = Line("چھپائیے اور شروع کیجیے", "छिपाइए और शुरू कीजिए", "chhipaaiye aur shuru keejiye", "Hide it and begin")
        val AGAIN = Line("مددگار کا کارڈ", "मददगार का कार्ड", "madadgaar ka card", "The helper's card")
        val HIDE = Line("چھپائیے", "छिपाइए", "chhipaaiye", "Hide")
    }
}

/** Where two people with one phone are: choosing parts, the learner's card, handing over, the helper's card, talking, and looking at both cards. */
enum class RoleStep { CHOOSE, LEARNER, PASS, HELPER, TALK, AFTER }

/** One sitting with a role-play. [first] is the part, 0 or 1, that the learner has the first time; [time] is 0, then 1 once they've swapped. */
data class RoleRun(val step: RoleStep = RoleStep.CHOOSE, val first: Int = 0, val time: Int = 0) {
    /** Whether both parts have been played. */
    val last get() = time == RolePlay.TIMES - 1
    val over get() = step == RoleStep.AFTER && last

    fun choose(part: Int) = RoleRun(RoleStep.LEARNER, part.coerceIn(0, 1))
    /** What comes next. After the first talk, that is the other part. */
    fun next(): RoleRun = when {
        over -> this
        step == RoleStep.AFTER -> copy(step = RoleStep.LEARNER, time = time + 1)
        else -> copy(step = RoleStep.entries[step.ordinal + 1])
    }
    fun part(play: RolePlay, learner: Boolean) = play.parts[(first + time + if (learner) 0 else 1) % 2]
    /** What a card says: what they want, and what only they know this time. */
    fun card(play: RolePlay, learner: Boolean) = part(play, learner).let { listOf(it.wants, it.news[time]) }

    /** As short text, to be kept while the page is away. */
    fun text() = "${step.name} $first $time"
    companion object {
        fun of(text: String): RoleRun = runCatching { text.split(' ').let { (s, f, t) -> RoleRun(RoleStep.valueOf(s), f.toInt().coerceIn(0, 1), t.toInt().coerceIn(0, 1)) } }.getOrDefault(RoleRun())
    }
}
