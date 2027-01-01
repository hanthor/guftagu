package app.guftagu

/** One real-life Hindi/Urdu domain in the Phase 6 Needs Matrix ("What do you need most?"). */
data class SprintDomain(val id: String, val title: String, val line: Line)

/** Learner self-rating for a domain; priority = frequency + importance - current comfort. */
data class DomainRating(
    val freq: Int = 3,
    val imp: Int = 3,
    val skill: Int = 2,
) {
    val priority: Int get() = freq.coerceIn(1, 5) + imp.coerceIn(1, 5) - skill.coerceIn(1, 5)
}

/** What the learner said they need most, and their 90-day lifestyle habit note. [gapNote] is from older versions: the next plan of [Weeks] takes it over. */
data class SprintState(
    val ratings: Map<String, DomainRating> = emptyMap(),
    val activeDomain: String = "",
    val gapNote: String = "",
    val habit: String = "",
) {
    val isEmpty: Boolean
        get() = ratings.isEmpty() && activeDomain.isEmpty() && gapNote.isEmpty() && habit.isEmpty()
}

object Sprints {
    const val CHECKIN_DAYS = 90L

    val DOMAINS: List<SprintDomain> = listOf(
        SprintDomain("work", "Work meetings", Line("کام کی میٹنگ اور دفتری بات چیت", "काम की मीटिंग और दफ़्तर की बातचीत", "kaam ki meeting aur daftar ki baatcheet", "Work meetings")),
        SprintDomain("health", "Healthcare & clinic", Line("ڈاکٹر، دوائی اور صحت", "डॉक्टर, दवाई और सेहत", "doctor, dawaai aur sehat", "Healthcare & clinic")),
        SprintDomain("family", "Family banter", Line("گھر والوں اور دوستوں سے گپ شپ", "घर वालों और दोस्तों से गपशप", "ghar waalon aur doston se gapshap", "Family banter")),
        SprintDomain("news", "News & current events", Line("خبریں اور آج کل کے حالات", "ख़बरें और आजकल के हालात", "khabrein aur aajkal ke haalaat", "News & current events")),
        SprintDomain("bazaar", "Bazaar & errands", Line("بازار، خریداری اور روز کے کام", "बाज़ार, ख़रीदारी और रोज़ के काम", "baazaar, khareedaari aur roz ke kaam", "Bazaar & errands")),
        SprintDomain("bureaucracy", "Forms & official calls", Line("کاغذات، بینک اور دفتری فون کال", "काग़ज़ात, बैंक और दफ़्तरी फ़ोन कॉल", "kaaghzaat, bank aur daftari phone call", "Forms & official calls")),
        SprintDomain("stories", "Stories & books", Line("کہانیاں، کتابیں اور لمبے قصے", "कहानियाँ, किताबें और लंबे क़िस्से", "kahaaniyaan, kitaabein aur lambe qisse", "Stories & books")),
        SprintDomain("humor", "Humor & everyday idioms", Line("مذاق، طنز اور عام محاورے", "मज़ाक़, तंज़ और आम मुहावरे", "mazaaq, tanz aur aam muhaavre", "Humor & everyday idioms")),
    )

    fun ranked(state: SprintState): List<Pair<SprintDomain, DomainRating>> =
        DOMAINS.mapIndexed { idx, d -> Triple(idx, d, state.ratings[d.id] ?: DomainRating()) }
            .sortedWith(compareByDescending<Triple<Int, SprintDomain, DomainRating>> { it.third.priority }.thenBy { it.first })
            .map { it.second to it.third }

    fun activeDomain(state: SprintState): SprintDomain =
        DOMAINS.find { it.id == state.activeDomain } ?: ranked(state).first().first

    fun checkinDue(finished: Map<String, Long>, today: Long): Boolean {
        val last = finished["un6:checkin"] ?: return true
        return today - last >= CHECKIN_DAYS
    }
}
